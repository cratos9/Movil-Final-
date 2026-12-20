from datetime import datetime, timedelta, timezone
from core.config import settings
import hmac
import io
import logging
import hashlib
import secrets
from datetime import datetime, timedelta, timezone
from email.message import EmailMessage
from urllib.parse import urlencode
import aiosmtplib
import uuid
from pathlib import Path
from fastapi import HTTPException, status, UploadFile
from PIL import Image, UnidentifiedImageError
from core.redis_client import blacklist_token
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from models.user import User
from repositories import user_repository
from schemas.auth import UserRegister, UserLogin, LoginUserData, LoginResponse, UserProfileResponse, UserProfileUpdate, RefreshTokenResponse, PublicUserProfileResponse, ForgotPasswordResponse, ResetPasswordResponse
from core.security import hash_password, verify_password, create_access_token, create_refresh_token, hash_refresh_token, decode_token
from core.logging import get_logger

logger = get_logger(__name__)


PROFILE_IMAGE_DIR = Path("static/profile_pictures")
DEFAULT_PROFILE_IMAGE = "default.png"

MAX_IMAGE_SIZE = 5 * 1024 * 1024  
MAX_IMAGE_DIMENSION = 4096
MAX_IMAGE_PIXELS = 16_000_000

def hash_password_reset_token(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()

async def register_user(db: AsyncSession, data: UserRegister) -> LoginUserData:
    """ Registra un nuevo usuario en el sistema. """

    existing_email = await user_repository.get_by_email(db, str(data.email).lower())
    if existing_email:
        logger.warning("Intento de registro con correo ya existente | email=%s", data.email)
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="El correo electrónico ya está registrado")

    existing_username = await user_repository.get_by_username(db, data.username.strip())
    if existing_username:
        logger.warning("Intento de registro con nombre de usuario ya existente | username=%s", data.username)
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="El nombre de usuario ya está registrado")

    user = User(
        username=data.username.strip(),
        email=str(data.email).lower(),
        password_hash=hash_password(data.password),
        full_name=data.full_name.strip(),
        profile_picture="default.png",
    )

    try:
        user = await user_repository.create(db, user)
        await db.commit()
        logger.info("Usuario registrado exitosamente | user_id=%s", user.id)
        return LoginUserData.model_validate(user)
    except IntegrityError:
        await db.rollback()
        logger.error("Error de integridad al registrar usuario | email=%s, username=%s", data.email, data.username)
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="El correo electrónico o nombre de usuario ya existe")
    except Exception:
        await db.rollback()
        logger.exception("Error inesperado al registrar usuario | email=%s, username=%s", data.email, data.username)
        raise


async def login_user(db: AsyncSession, data: UserLogin) -> LoginResponse:
    """ Autentica al usuario y genera sus tokens de acceso. """
    
    user = await user_repository.get_by_email( db, str(data.email).lower())
    if user is None or not verify_password( data.password, user.password_hash):
        logger.warning("Intento de inicio de sesión fallido | email=%s", data.email)
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Correo electrónico o contraseña incorrectos")

    if not user.is_active:
        logger.warning("Intento de inicio de sesión con cuenta desactivada | user_id=%s", user.id)
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="La cuenta se encuentra desactivada")

    access_token, expiration = create_access_token(user.id)
    refresh_token = create_refresh_token(user.id)
    refresh_expiration = datetime.now(timezone.utc) + timedelta(days=settings.refresh_token_expire_days)

    user.refresh_token_hash = hash_refresh_token(refresh_token)
    user.refresh_token_expiry = refresh_expiration

    try:
        await user_repository.update_last_login(db, user)
        await db.commit()
        logger.info("Inicio de sesión exitoso | user_id=%s", user.id)
        return LoginResponse(
            user=LoginUserData.model_validate(user),
            access_token=access_token,
            refresh_token=refresh_token,
            expiration=expiration
        )

    except Exception:
        await db.rollback()
        logger.exception("Error inesperado al iniciar sesión | user_id=%s", user.id)
        raise

async def get_profile(user):
    """ Devuelve el perfil del usuario autenticado. """
    logger.info("Consulta de perfil | user_id=%s", user.id)
    return user

async def update_profile(db: AsyncSession, user, profile_data: dict):
    """ Actualiza el perfil del usuario autenticado. """
    if not profile_data:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="No se proporcionaron datos para actualizar")

    if "full_name" in profile_data and profile_data["full_name"] is None:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="El nombre completo no puede ser nulo")

    try:
        updated_user = await user_repository.update_profile(db, user, profile_data)
        await db.commit()
        logger.info("Perfil actualizado | user_id=%s", user.id)
        return updated_user
    except Exception:
        await db.rollback()
        logger.exception("Error al actualizar perfil | user_id=%s", user.id)
        raise
    
async def refresh_access_token(db: AsyncSession, refresh_token: str):
    """ Renueva el Access Token y el Refresh Token del usuario autenticado. """
    payload = decode_token(refresh_token)
    if payload is None or payload.get("type") != "refresh":
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Refresh token inválido o expirado")

    try:
        user_id = uuid.UUID(payload.get("sub", ""))
    except (ValueError, TypeError):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Refresh token inválido")

    user = await user_repository.get_by_id(db, user_id)
    if user is None or not user.is_active:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Usuario no autorizado")

    if not user.refresh_token_hash or not hmac.compare_digest(user.refresh_token_hash, hash_refresh_token(refresh_token)):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Refresh token revocado o inválido")

    now = datetime.now(timezone.utc)
    if (user.refresh_token_expiry is None or user.refresh_token_expiry <= now):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Refresh token expirado")

    try:
        new_access_token, expiration = create_access_token(user.id)
        new_refresh_token = create_refresh_token(user.id)

        user.refresh_token_hash = hash_refresh_token(new_refresh_token)
        user.refresh_token_expiry = (now + timedelta(days=settings.refresh_token_expire_days))

        await db.commit()
        logger.info("Tokens renovados correctamente | user_id=%s", user.id)

        return RefreshTokenResponse(access_token=new_access_token, refresh_token=new_refresh_token, expiration=expiration)

    except Exception:
        await db.rollback()
        logger.exception("Error al renovar tokens | user_id=%s", user.id)
        raise

async def deactivate_account(db: AsyncSession, user: User) -> None:
    try:
        await user_repository.deactivate_user(db, user)
        await db.commit()
        logger.info("Cuenta desactivada correctamente | user_id=%s", user.id)

    except Exception:
        await db.rollback()
        logger.exception("Error al desactivar cuenta | user_id=%s", user.id)
        raise

async def get_profile_picture(user):
    filename = user.profile_picture or DEFAULT_PROFILE_IMAGE

    if Path(filename).name != filename:
        logger.warning("Nombre de imagen inválido | user_id=%s", user.id)
        filename = DEFAULT_PROFILE_IMAGE

    image_path = PROFILE_IMAGE_DIR / filename

    if not image_path.is_file():
        logger.warning("Imagen de perfil no encontrada | user_id=%s", user.id)
        image_path = PROFILE_IMAGE_DIR / DEFAULT_PROFILE_IMAGE

    if not image_path.is_file():
        logger.error("No se encontró default.png")
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail="La imagen predeterminada no está disponible")

    return image_path

async def upload_profile_picture(db: AsyncSession, user, file: UploadFile):
    
    if not file.content_type or file.content_type not in {"image/png", "image/jpeg", "image/webp"}:
        raise HTTPException(status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE, detail="Formato de imagen no permitido")

    content = await file.read(MAX_IMAGE_SIZE + 1)
    if not content:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="El archivo está vacío")

    if len(content) > MAX_IMAGE_SIZE:
        raise HTTPException(status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, detail="La imagen supera el límite de 5 MB")

    try:
        with Image.open(io.BytesIO(content)) as image:
            if image.format not in {"PNG", "JPEG", "WEBP"}:
                raise HTTPException(status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE, detail="El contenido de la imagen no es compatible")

            width, height = image.size
            if (width > MAX_IMAGE_DIMENSION or height > MAX_IMAGE_DIMENSION or width * height > MAX_IMAGE_PIXELS):
                raise HTTPException(status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE, detail="Las dimensiones de la imagen son demasiado grandes")

            image.load()
            converted_image = image.convert("RGBA" if "A" in image.getbands() else "RGB")
            output = io.BytesIO()
            converted_image.save(output, format="PNG", optimize=True)
            image_bytes = output.getvalue()

    except (UnidentifiedImageError, OSError, Image.DecompressionBombError):
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="El archivo no contiene una imagen válida")

    PROFILE_IMAGE_DIR.mkdir(parents=True, exist_ok=True)

    filename = f"{uuid.uuid4()}.png"
    image_path = PROFILE_IMAGE_DIR / filename
    old_filename = user.profile_picture

    try:
        image_path.write_bytes(image_bytes)
        await user_repository.update_profile_picture(db, user, filename)
        await db.commit()

    except Exception:
        await db.rollback()

        image_path.unlink(missing_ok=True)
        logger.exception("Error al actualizar imagen de perfil | user_id=%s", user.id)
        raise

    if old_filename and old_filename != DEFAULT_PROFILE_IMAGE:
        if Path(old_filename).name == old_filename:
            old_image = PROFILE_IMAGE_DIR / old_filename
            old_image.unlink(missing_ok=True)

    logger.info("Imagen de perfil actualizada | user_id=%s", user.id)

    return filename

async def delete_profile_picture(db: AsyncSession, user):
    
    old_filename = user.profile_picture
    if not old_filename or old_filename == DEFAULT_PROFILE_IMAGE:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="El usuario ya utiliza la imagen predeterminada")

    try:
        await user_repository.update_profile_picture(db, user, DEFAULT_PROFILE_IMAGE)
        await db.commit()

    except Exception:
        await db.rollback()
        logger.exception("Error al restaurar imagen predeterminada | user_id=%s", user.id)
        raise

    if Path(old_filename).name == old_filename:
        old_image = PROFILE_IMAGE_DIR / old_filename
        old_image.unlink(missing_ok=True)

    logger.info("Imagen de perfil restaurada | user_id=%s", user.id)

async def change_password(db: AsyncSession, user: User, current_password: str, new_password: str, access_token: str,) -> None:
    """Cambia la contraseña y revoca la sesión actual."""

    if not verify_password(current_password, user.password_hash):
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="La contraseña actual es incorrecta",)

    payload = decode_token(access_token)
    if (payload is None or payload.get("type") != "access" or not payload.get("jti") or not payload.get("exp")):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Token de acceso inválido",)

    try:
        await blacklist_token(payload["jti"], int(payload["exp"]))
        await user_repository.update_password(db, user, hash_password(new_password),)
        await db.commit()
        logger.info("Contraseña actualizada correctamente | user_id=%s", user.id,)

    except Exception:
        await db.rollback()
        logger.exception("Error al cambiar contraseña | user_id=%s", user.id,)
        raise


async def logout_user( db: AsyncSession, user: User, access_token: str,) -> None:
    """Cierra la sesión y revoca los tokens asociados."""

    payload = decode_token(access_token)
    if (payload is None or payload.get("type") != "access" or not payload.get("jti") or not payload.get("exp")):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Token de acceso inválido",)

    try:
        await blacklist_token(payload["jti"], int(payload["exp"]))
        await user_repository.revoke_refresh_token(db, user)
        await db.commit()
        logger.info("Sesión cerrada correctamente | user_id=%s", user.id,)

    except Exception:
        await db.rollback()
        logger.exception("Error al cerrar sesión | user_id=%s", user.id,)
        raise

async def get_public_profile(db: AsyncSession, user_id: uuid.UUID) -> PublicUserProfileResponse:
    """ Obtiene el perfil público de un usuario por su ID. """
    profile = await user_repository.get_public_profile_by_id(db, user_id)

    if profile is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Usuario no encontrado")

    return PublicUserProfileResponse(
        id=profile["id"],
        username=profile["username"],
        full_name=profile["full_name"],
        profile_picture=f"/api/v1/auth/profile/image/{profile['id']}"
    )

async def get_user_profile_picture(db: AsyncSession, user_id: uuid.UUID) -> Path:
    """ Obtiene la ruta de la imagen de perfil de un usuario por su ID. """

    profile_picture = await user_repository.get_profile_picture_by_user_id(db, user_id)
    logger.info("Imagen obtenida de PostgreSQL | user_id=%s | filename=%s", user_id, profile_picture)
    if profile_picture is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Usuario no encontrado")

    filename = profile_picture or DEFAULT_PROFILE_IMAGE
    if Path(filename).name != filename:
        logger.warning("Nombre de imagen inválido | user_id=%s", user_id)
        filename = DEFAULT_PROFILE_IMAGE

    image_path = PROFILE_IMAGE_DIR / filename

    if not image_path.is_file():
        logger.warning("Imagen de perfil no encontrada | user_id=%s | filename=%s", user_id, filename)
        image_path = PROFILE_IMAGE_DIR / DEFAULT_PROFILE_IMAGE

    if not image_path.is_file():
        logger.error("No se encontró default.png")
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail="La imagen predeterminada no está disponible")

    return image_path

async def get_public_profile_by_username(db: AsyncSession, username: str) -> PublicUserProfileResponse:
    """Obtiene el perfil público de un usuario mediante su username."""

    profile = await user_repository.get_public_profile_by_username(db, username)

    if profile is None:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Usuario no encontrado")

    return PublicUserProfileResponse(
        id=profile["id"],
        username=profile["username"],
        full_name=profile["full_name"],
        profile_picture=f"/api/v1/auth/profile/image/{profile['id']}"
    )

async def send_password_reset_email(email: str, token: str):
    query = urlencode({"token": token})
    reset_url = (f"{settings.password_reset_frontend_url}?{query}")
    message = EmailMessage()
    message["Subject"] = "Recuperación de contraseña"
    message["From"] = (f"{settings.smtp_sender_name} " f"<{settings.smtp_sender_email}>")
    message["To"] = email

    message.set_content(
        f"""
Hola,

Hemos recibido una solicitud para restablecer tu contraseña.

Para continuar, visita el siguiente enlace:

{reset_url}

Este enlace expirará en {settings.password_reset_token_expiration_minutes} minutos.

Si no solicitaste este cambio, puedes ignorar este correo.

Saludos.
{settings.smtp_sender_name}
"""
    )

    message.add_alternative(
        f"""
        <html>
            <body>
                <h2>Recuperación de contraseña</h2>
                <p>Hemos recibido una solicitud para restablecer tu contraseña.</p>
                <p>
                    <a href="{reset_url}">
                        Restablecer contraseña
                    </a>
                </p>
                <p>
                    Este enlace expirará en
                    {settings.password_reset_token_expiration_minutes}
                    minutos.
                </p>
                <p>Si no solicitaste este cambio, ignora este correo.</p>
            </body>
        </html>
        """,
        subtype="html"
    )

    await aiosmtplib.send(
        message,
        hostname=settings.smtp_host,
        port=settings.smtp_port,
        username=settings.smtp_username,
        password=settings.smtp_password,
        start_tls=True
    )

async def forgot_password(db: AsyncSession, email: str) -> ForgotPasswordResponse:

    user = await user_repository.get_by_email_for_password_reset(db, email)

    if user is None:
        return ForgotPasswordResponse(message="Si el correo está registrado, recibirás instrucciones para recuperar tu contraseña.")

    token = secrets.token_urlsafe(32)
    token_hash = hash_password_reset_token(token)
    expires_at = datetime.now(timezone.utc) + timedelta(minutes=settings.password_reset_token_expiration_minutes)

    await user_repository.save_password_reset_token(db, user, token_hash, expires_at)

    try:
        await send_password_reset_email(user.email, token)
    except Exception:
        logger.exception("Error al enviar correo de recuperación | user_id=%s", user.id)
        user.password_reset_token_hash = None
        user.password_reset_token_expires_at = None

        await db.commit()

    return ForgotPasswordResponse(message="Si el correo está registrado, recibirás instrucciones para recuperar tu contraseña.")

async def reset_password(db: AsyncSession, token: str, new_password: str) -> ResetPasswordResponse:

    token_hash = hash_password_reset_token(token)
    user = await user_repository.get_by_password_reset_token(db, token_hash)
    if user is None:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="El token de recuperación es inválido o ha expirado.")

    now = datetime.now(timezone.utc)
    expires_at = user.password_reset_token_expiry
    if expires_at is None or expires_at <= now:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="El token de recuperación es inválido o ha expirado.")
    new_password_hash = hash_password(new_password)
    
    await user_repository.reset_password(db, user, new_password_hash)

    logger.info("Contraseña restablecida correctamente | user_id=%s", user.id)

    return ResetPasswordResponse(message="Tu contraseña ha sido restablecida correctamente.")