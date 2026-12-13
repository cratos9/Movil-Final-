from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from api.dependencies.auth import get_current_user
from database.base import get_db
from models import User
from schemas.tracking import (
    TaskTimeResponse, TimeEntryCreate, TimeEntryFinish, TimeEntryResponse, TimeEntryStart,
)
from services import tracking_service as servicio

router = APIRouter(tags=["Time Tracking"])
DB = Annotated[AsyncSession, Depends(get_db)]
Usuario = Annotated[User, Depends(get_current_user)]


@router.get("/users/me/time-entries/tasks", summary="Consultar tareas asignadas y minutos registrados")
async def tareas(db: DB, usuario: Usuario) -> list[TaskTimeResponse]:
    return await servicio.tareas(db, usuario.id)


@router.get("/users/me/time-entries/active", summary="Consultar el cronómetro activo")
async def activo(db: DB, usuario: Usuario) -> TimeEntryResponse | None:
    return await servicio.activo(db, usuario.id)


@router.get("/tickets/{ticket_id}/time-entries", summary="Consultar mi historial de tiempo por tarea")
async def historial(ticket_id: UUID, db: DB, usuario: Usuario) -> list[TimeEntryResponse]:
    return await servicio.historial(db, usuario.id, ticket_id)


@router.post("/tickets/{ticket_id}/time-entries", status_code=201, summary="Registrar minutos trabajados")
async def registrar(ticket_id: UUID, datos: TimeEntryCreate, db: DB, usuario: Usuario) -> TimeEntryResponse:
    return await servicio.registrar(db, usuario.id, ticket_id, datos)


@router.post("/tickets/{ticket_id}/time-entries/start", status_code=201, summary="Iniciar cronómetro")
async def iniciar(
    ticket_id: UUID, db: DB, usuario: Usuario, datos: TimeEntryStart | None = None
) -> TimeEntryResponse:
    return await servicio.iniciar(db, usuario.id, ticket_id, datos)


@router.post("/time-entries/{entry_id}/finish", summary="Detener cronómetro y guardar tiempo")
async def detener(
    entry_id: UUID, db: DB, usuario: Usuario, datos: TimeEntryFinish | None = None
) -> TimeEntryResponse:
    return await servicio.detener(db, usuario.id, entry_id, datos)
