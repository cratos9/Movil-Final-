from fastapi import APIRouter, Depends, Request, status
from sqlalchemy.ext.asyncio import AsyncSession
from database.base import get_db
from schemas.auth import UserRegister, UserLogin, LoginUserData, LoginResponse, UserProfileResponse, UserProfileUpdate, RefreshTokenRequest, RefreshTokenResponse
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