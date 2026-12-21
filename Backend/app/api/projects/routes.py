import uuid
from fastapi import APIRouter, Depends, status, Response, Request
from sqlalchemy.ext.asyncio import AsyncSession
from database.base import get_db
from api.dependencies.auth import get_current_user
from schemas.project import ProjectCreate, ProjectUpdate, ProjectResponse
from services.project_service import create_project, get_my_projects, get_project, update_project, delete_project
from core.limiter import limiter
from core.logging import get_logger

router = APIRouter(prefix="/projects", tags=["Projects"])
logger = get_logger(__name__)

@router.post(
    "",
    response_model=ProjectResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Crear un proyecto",
    description="Crea un nuevo proyecto para un equipo específico. Solo el Scrum Master del equipo puede crear un proyecto. Cada equipo solo puede tener un proyecto.",
    responses={
        403: {"description": "El usuario no es miembro activo o no es el Scrum Master del equipo"},
        404: {"description": "Equipo no encontrado"},
        409: {"description": "El equipo ya tiene un proyecto"},
        429: {"description": "Demasiadas solicitudes. Por favor, inténtelo de nuevo más tarde."}
    }
)
@limiter.limit("5/minute")
async def create_project_endpoint(request: Request, data: ProjectCreate, db: AsyncSession = Depends(get_db), current_user: uuid.UUID = Depends(get_current_user)):
    logger.info(f"Creating project for user: {current_user}")
    resultado = await create_project(db, data, current_user)
    logger.info(f"Project created successfully for user: {current_user}, project_id: {resultado.id}")
    return resultado

@router.get(
    "",
    response_model=list[ProjectResponse],
    status_code=status.HTTP_200_OK,
    summary="Obtener mis proyectos",
    description="Obtiene todos los proyectos asociados al usuario autenticado. Solo se devuelven los proyectos de los equipos en los que el usuario es miembro activo.",
    responses={
        429: {"description": "Demasiadas solicitudes. Por favor, inténtelo de nuevo más tarde."}
    }
)
@limiter.limit("10/minute")
async def get_my_projects_endpoint(request: Request, db: AsyncSession = Depends(get_db), current_user: uuid.UUID = Depends(get_current_user)):
    logger.info(f"Retrieving projects for user: {current_user}")
    resultado = await get_my_projects(db, current_user)
    logger.info(f"Retrieved {len(resultado)} projects for user: {current_user}")
    return resultado

@router.get(
    "/{project_id}",
    response_model=ProjectResponse,
    status_code=status.HTTP_200_OK,
    summary="Obtener un proyecto",
    description="Obtiene la información de un proyecto específico. El usuario debe ser miembro activo del equipo al que pertenece el proyecto.",
    responses={
        403: {"description": "El usuario no es miembro activo del equipo"},
        404: {"description": "Proyecto no encontrado"},
        429: {"description": "Demasiadas solicitudes. Por favor, inténtelo de nuevo más tarde."}
    }
)
@limiter.limit("15/minute")
async def get_project_endpoint(request: Request, project_id: uuid.UUID, db: AsyncSession = Depends(get_db), current_user: uuid.UUID = Depends(get_current_user)):
    logger.info(f"Retrieving project: {project_id} for user: {current_user}")
    resultado = await get_project(db, project_id, current_user)
    logger.info(f"Project retrieved successfully: {project_id} for user: {current_user}")
    return resultado

@router.patch(
    "/{project_id}",
    response_model=ProjectResponse,
    status_code=status.HTTP_200_OK,
    summary="Actualizar un proyecto",
    description="Actualiza el nombre o la descripción de un proyecto. Solo el Scrum Master activo del equipo puede realizar esta operación.",
    responses={
        403: {"description": "El usuario no es el Scrum Master activo del equipo"},
        404: {"description": "Proyecto no encontrado"},
        422: {"description": "Los datos enviados no son válidos"},
        429: {"description": "Demasiadas solicitudes. Por favor, inténtelo de nuevo más tarde."}
    }
)
@limiter.limit("10/minute")
async def update_project_endpoint(request: Request, project_id: uuid.UUID, data: ProjectUpdate, db: AsyncSession = Depends(get_db), current_user: uuid.UUID = Depends(get_current_user)):
    logger.info(f"Updating project: {project_id} by user: {current_user}")
    resultado = await update_project(db, project_id, data, current_user)
    logger.info(f"Project updated successfully: {project_id} by user: {current_user}")
    return resultado

@router.delete(
    "/{project_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    response_class=Response,
    summary="Eliminar un proyecto",
    description="Elimina un proyecto específico. Solo el Scrum Master activo del equipo puede realizar esta operación. La respuesta será 204 No Content cuando la eliminación sea exitosa.",
    responses={
        403: {"description": "El usuario no es el Scrum Master activo del equipo"},
        404: {"description": "Proyecto no encontrado"},
        429: {"description": "Demasiadas solicitudes. Por favor, inténtelo de nuevo más tarde."}
    }
)
@limiter.limit("5/minute")
async def delete_project_endpoint(request: Request, project_id: uuid.UUID, db: AsyncSession = Depends(get_db), current_user: uuid.UUID = Depends(get_current_user)):
    logger.info(f"Deleting project: {project_id} by user: {current_user}")
    await delete_project(db, project_id, current_user)
    logger.info(f"Project deleted successfully: {project_id} by user: {current_user}")
    return Response(status_code=status.HTTP_204_NO_CONTENT)