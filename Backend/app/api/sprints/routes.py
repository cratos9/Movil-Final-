from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from api.dependencies.auth import get_current_user
from database.base import get_db
from models import User
from schemas.sprint import SprintBoard, SprintCreate, SprintProject, SprintResponse, SprintSummary, SprintUpdate
from services import sprint_service as servicio

router = APIRouter(tags=["Sprints"])
DB = Annotated[AsyncSession, Depends(get_db)]
Usuario = Annotated[User, Depends(get_current_user)]


@router.get("/users/me/sprint-projects", summary="Consultar mis proyectos")
async def proyectos(db: DB, usuario: Usuario) -> list[SprintProject]:
    return await servicio.proyectos(db, usuario.id)


@router.get("/projects/{project_id}/sprint-board", summary="Consultar integrantes y tareas abiertas")
async def tablero(project_id: UUID, db: DB, usuario: Usuario) -> SprintBoard:
    return await servicio.tablero(db, usuario.id, project_id)


@router.get("/projects/{project_id}/sprints", summary="Listar sprints del proyecto")
async def listar(project_id: UUID, db: DB, usuario: Usuario) -> list[SprintSummary]:
    return await servicio.listar(db, usuario.id, project_id)


@router.post("/projects/{project_id}/sprints", status_code=201, summary="Planificar sprint")
async def crear(project_id: UUID, datos: SprintCreate, db: DB, usuario: Usuario) -> SprintResponse:
    return await servicio.crear(db, usuario.id, project_id, datos)


@router.get("/sprints/{sprint_id}", summary="Consultar sprint")
async def detalle(sprint_id: UUID, db: DB, usuario: Usuario) -> SprintResponse:
    return await servicio.obtener(db, usuario.id, sprint_id)


@router.patch("/sprints/{sprint_id}", summary="Editar sprint")
async def editar(sprint_id: UUID, datos: SprintUpdate, db: DB, usuario: Usuario) -> SprintResponse:
    return await servicio.editar(db, usuario.id, sprint_id, datos)


@router.post("/sprints/{sprint_id}/start", summary="Iniciar sprint")
async def iniciar(sprint_id: UUID, db: DB, usuario: Usuario) -> SprintResponse:
    return await servicio.iniciar(db, usuario.id, sprint_id)


@router.post("/sprints/{sprint_id}/close", summary="Cerrar sprint y devolver pendientes al backlog")
async def cerrar(sprint_id: UUID, db: DB, usuario: Usuario) -> SprintResponse:
    return await servicio.cerrar(db, usuario.id, sprint_id)


@router.put("/sprints/{sprint_id}/tickets/{ticket_id}", summary="Incorporar tarea del backlog")
async def incorporar(sprint_id: UUID, ticket_id: UUID, db: DB, usuario: Usuario) -> dict[str, UUID]:
    return await servicio.incorporar(db, usuario.id, sprint_id, ticket_id)


@router.delete("/sprints/{sprint_id}/tickets/{ticket_id}", summary="Devolver tarea pendiente al backlog")
async def devolver(sprint_id: UUID, ticket_id: UUID, db: DB, usuario: Usuario) -> dict[str, UUID | None]:
    return await servicio.devolver(db, usuario.id, sprint_id, ticket_id)
