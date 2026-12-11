from datetime import datetime, timedelta, timezone
from core.config import settings
import hmac
from uuid import UUID
from fastapi import HTTPException, status
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from models.user import User
from repositories import user_repository
from schemas.auth import UserRegister, UserLogin, LoginUserData, LoginResponse, UserProfileResponse, UserProfileUpdate, RefreshTokenResponse
from core.security import hash_password, verify_password, create_access_token, create_refresh_token, hash_refresh_token, decode_token
from core.logging import get_logger

logger = get_logger(__name__)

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
        user_id = UUID(payload.get("sub", ""))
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