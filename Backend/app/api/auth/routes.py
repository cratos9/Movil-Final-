from fastapi import APIRouter, Depends, Request, status, File, UploadFile
from sqlalchemy.ext.asyncio import AsyncSession
from fastapi.responses import FileResponse
from schemas.auth import ProfileImageResponse
from database.base import get_db
from fastapi.security import HTTPAuthorizationCredentials
from api.dependencies.auth import bearer_scheme
from schemas.auth import UserRegister, UserLogin, LoginUserData, LoginResponse, UserProfileResponse, UserProfileUpdate, RefreshTokenRequest, RefreshTokenResponse, ChangePasswordRequest, PublicUserProfileResponse, ForgotPasswordRequest, ForgotPasswordResponse, ResetPasswordRequest, ResetPasswordResponse
from uuid import UUID
from api.dependencies.auth import get_current_user
from services import auth_service
from core.limiter import limiter
from core.logging import get_logger

router = APIRouter(prefix="/auth", tags=["Authentication"])
logger = get_logger(__name__)

@router.post(
    "/register",
    response_model=LoginUserData,
    status_code=status.HTTP_201_CREATED,
    summary="Registrar nuevo usuario",
    description="Permite registrar un nuevo usuario en el sistema. Se requiere un correo electrónico único y un nombre de usuario único.",
    responses={
        409: {"description": "Correo o username ya registrado"},
        422: {"description": "Datos de entrada inválidos"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def register(request: Request, data: UserRegister, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de registro recibida")
    result = await auth_service.register_user(db, data)
    logger.info("Registro completado correctamente | user_id=%s", result.id)

    return result


@router.post(
    "/login",
    response_model=LoginResponse,
    status_code=status.HTTP_200_OK,
    summary="Iniciar sesión",
    description="Permite a un usuario autenticarse y obtener tokens de acceso y actualización.",
    responses={
        401: {"description": "Credenciales incorrectas"},
        403: {"description": "Cuenta desactivada"},
        422: {"description": "Datos de entrada inválidos"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def login(request: Request, data: UserLogin, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de inicio de sesión recibida")
    result = await auth_service.login_user(db, data)
    logger.info("Inicio de sesión completado | user_id=%s", result.user.id)
    return result

@router.get(
    "/profile",
    response_model=UserProfileResponse,
    status_code=status.HTTP_200_OK,
    summary="Consultar perfil",
    description="Permite consultar el perfil del usuario autenticado.",
    responses={
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("10/minute")
async def get_my_profile(request: Request, current_user=Depends(get_current_user)):
    logger.info("Solicitud de consulta de perfil recibida | user_id=%s", current_user.id)
    return await auth_service.get_profile(current_user)

@router.patch(
    "/update",
    response_model=UserProfileResponse,
    status_code=status.HTTP_200_OK,
    summary="Actualizar perfil",
    description="Permite actualizar el perfil del usuario autenticado.",
    responses={
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        422: {"description": "Datos de entrada inválidos"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def update_my_profile(request: Request, profile_data: UserProfileUpdate, db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de actualización de perfil recibida | user_id=%s", current_user.id)
    data = profile_data.model_dump(exclude_unset=True)
    return await auth_service.update_profile(db, current_user, data)

@router.post(
    "/refresh",
    response_model=RefreshTokenResponse,
    status_code=status.HTTP_200_OK,
    summary="Renovar tokens",
    description="Permite generar nuevos tokens utilizando un refresh token válido.",
    responses={
        401: {"description": "Refresh token inválido, expirado o revocado"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def refresh_tokens(request: Request, data: RefreshTokenRequest, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de renovación de tokens recibida")
    return await auth_service.refresh_access_token(db, data.refresh_token)

@router.delete(
    "/account",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Desactivar cuenta",
    description="Desactiva la cuenta del usuario autenticado y revoca su refresh token.",
    responses={
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("3/minute")
async def deactivate_my_account(request: Request, db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de desactivación de cuenta | user_id=%s", current_user.id)
    await auth_service.deactivate_account(db, current_user)

@router.get(
    "/profile/image",
    response_class=FileResponse,
    status_code=status.HTTP_200_OK,
    summary="Obtener imagen de perfil",
    description="Devuelve la imagen de perfil del usuario autenticado o la imagen predeterminada.",
    responses={
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("20/minute")
async def get_my_profile_picture(request: Request, current_user=Depends(get_current_user)):
    logger.info("Solicitud de imagen de perfil | user_id=%s", current_user.id)
    image_path = await auth_service.get_profile_picture(current_user)
    return FileResponse(path=image_path, media_type="image/png")

@router.post(
    "/profile/image",
    response_model=ProfileImageResponse,
    status_code=status.HTTP_200_OK,
    summary="Actualizar imagen de perfil",
    description="Permite subir una imagen de perfil en formato PNG, JPEG o WEBP.",
    responses={
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        413: {"description": "Imagen demasiado grande"},
        415: {"description": "Formato de imagen no permitido"},
        422: {"description": "Imagen inválida"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def upload_my_profile_picture(request: Request, file: UploadFile = File(...), db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de actualización de imagen de perfil | user_id=%s", current_user.id)
    filename = await auth_service.upload_profile_picture(db, current_user, file)
    return ProfileImageResponse(message="Imagen de perfil actualizada correctamente", image_url="/api/v1/auth/profile/image")

@router.delete(
    "/profile/image",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Eliminar imagen de perfil",
    description="Elimina la imagen personalizada y restaura default.png.",
    responses={
        400: {"description": "El usuario ya utiliza la imagen predeterminada"},
        401: {"description": "Token de autenticación requerido o inválido"},
        403: {"description": "Cuenta desactivada"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("5/minute")
async def delete_my_profile_picture(request: Request, db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de eliminación de imagen de perfil | user_id=%s", current_user.id)
    await auth_service.delete_profile_picture(db, current_user)

@router.patch(
    "/change-password",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Cambiar contraseña",
    description="Permite al usuario autenticado cambiar su contraseña actual y revoca los tokens de acceso y actualización anteriores.",
    responses={
        400: {"description": "La contraseña actual es incorrecta"},
        401: {"description": "Token de autenticación requerido, inválido o revocado"},
        403: {"description": "Cuenta desactivada"},
        422: {"description": "Datos de entrada inválidos"},
        429: {"description": "Demasiadas solicitudes"},
        503: {"description": "Servicio de autenticación temporalmente no disponible"},
    }
)
@limiter.limit("5/minute")
async def change_my_password(request: Request, data: ChangePasswordRequest, credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme), db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de cambio de contraseña | user_id=%s", current_user.id)
    await auth_service.change_password(db, current_user, data.current_password, data.new_password, credentials.credentials)

@router.post(
    "/logout",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Cerrar sesión",
    description="Cierra la sesión del usuario autenticado y revoca su access token actual y su refresh token.",
    responses={
        401: {"description": "Token de autenticación requerido, inválido o revocado"},
        403: {"description": "Cuenta desactivada"},
        429: {"description": "Demasiadas solicitudes"},
        503: {"description": "Servicio de autenticación temporalmente no disponible"},
    }
)
@limiter.limit("10/minute")
async def logout(request: Request, credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme), db: AsyncSession = Depends(get_db), current_user=Depends(get_current_user)):
    logger.info("Solicitud de cierre de sesión | user_id=%s", current_user.id)
    await auth_service.logout_user(db, current_user, credentials.credentials)
    
@router.get(
    "/profile/{user_id}",
    response_model=PublicUserProfileResponse,
    status_code=status.HTTP_200_OK,
    summary="Consultar perfil público",
    description="Permite consultar la información pública de otro usuario mediante su identificador.",
    responses={
        404: {"description": "Usuario no encontrado"},
        422: {"description": "Identificador de usuario inválido"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("20/minute")
async def get_user_public_profile(request: Request, user_id: UUID, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de consulta de perfil público | user_id=%s", user_id)
    return await auth_service.get_public_profile(db, user_id)

@router.get(
    "/profile/image/{user_id}",
    response_class=FileResponse,
    status_code=status.HTTP_200_OK,
    summary="Obtener imagen de perfil de otro usuario",
    description="Devuelve la imagen de perfil de otro usuario o la imagen predeterminada.",
    responses={
        404: {"description": "Usuario no encontrado"},
        422: {"description": "Identificador de usuario inválido"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("30/minute")
async def get_user_profile_picture(request: Request, user_id: UUID, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de imagen de perfil de otro usuario | user_id=%s", user_id)
    image_path = await auth_service.get_user_profile_picture(db, user_id)
    logger.info("Imagen de perfil obtenida correctamente | user_id=%s", user_id)
    return FileResponse(path=image_path, media_type="image/png")

@router.get(
    "/profile/username/{username}",
    response_model=PublicUserProfileResponse,
    status_code=status.HTTP_200_OK,
    summary="Consultar perfil público mediante username",
    description="Permite consultar la información pública de otro usuario mediante su nombre de usuario.",
    responses={
        404: {"description": "Usuario no encontrado"},
        429: {"description": "Demasiadas solicitudes"},
    }
)
@limiter.limit("20/minute")
async def get_user_public_profile_by_username(request: Request, username: str, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de consulta de perfil público mediante username | username=%s", username)

    return await auth_service.get_public_profile_by_username(db, username)

@router.post(
    "/forgot-password",
    response_model=ForgotPasswordResponse,
    status_code=status.HTTP_200_OK,
    summary="Solicitar recuperación de contraseña",
    description="Envía un enlace de recuperación al correo registrado.",
    responses={
        200: {"description": "Solicitud procesada"},
        422: {"description": "Datos inválidos"},
        429: {"description": "Demasiadas solicitudes"}
    }
)
@limiter.limit("3/minute")
async def forgot_password(request: Request, data: ForgotPasswordRequest, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de recuperación de contraseña")

    return await auth_service.forgot_password(db, data.email)

@router.post(
    "/reset-password",
    response_model=ResetPasswordResponse,
    status_code=status.HTTP_200_OK,
    summary="Restablecer contraseña",
    description="Permite cambiar la contraseña mediante un token de recuperación válido.",
    responses={
        200: {"description": "Contraseña restablecida"},
        400: {"description": "Token inválido o expirado"},
        422: {"description": "Datos inválidos"},
        429: {"description": "Demasiadas solicitudes"}
    }
)
@limiter.limit("5/minute")
async def reset_password(request: Request, data: ResetPasswordRequest, db: AsyncSession = Depends(get_db)):
    logger.info("Solicitud de restablecimiento de contraseña")

    return await auth_service.reset_password(db, data.token, data.new_password)