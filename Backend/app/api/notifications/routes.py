from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, BackgroundTasks, Depends, Query
from sqlalchemy.ext.asyncio import AsyncSession

from api.dependencies.auth import get_current_user
from database.base import get_db
from models import User
from schemas.notification import DeviceRegistration, NotificationPreferences, NotificationResponse, ReviewerResponse
from services import notification_service as servicio

router = APIRouter(tags=["Notifications"])
DB = Annotated[AsyncSession, Depends(get_db)]
Usuario = Annotated[User, Depends(get_current_user)]


@router.post("/devices/fcm-token", summary="Registrar dispositivo para avisos push")
async def activar(datos: DeviceRegistration, db: DB, usuario: Usuario):
    return await servicio.dispositivo(db, usuario.id, datos.token, True)


@router.delete("/devices/fcm-token", summary="Desactivar avisos en el dispositivo")
async def desactivar(datos: DeviceRegistration, db: DB, usuario: Usuario):
    return await servicio.dispositivo(db, usuario.id, datos.token, False)


@router.get("/notifications", summary="Consultar mi bandeja de avisos")
async def listar(db: DB, usuario: Usuario, offset: int = Query(0, ge=0)) -> list[NotificationResponse]:
    return await servicio.listar(db, usuario.id, offset)


@router.patch("/notifications/{notification_id}/read", summary="Marcar aviso como leído")
async def leer(notification_id: UUID, db: DB, usuario: Usuario) -> NotificationResponse:
    return await servicio.leer(db, usuario.id, notification_id)


@router.get("/users/me/notification-preferences", summary="Consultar preferencias de avisos")
async def preferencias(db: DB, usuario: Usuario) -> NotificationPreferences:
    return await servicio.preferencias(db, usuario.id)


@router.patch("/users/me/notification-preferences", summary="Actualizar preferencias de avisos")
async def configurar(datos: NotificationPreferences, db: DB, usuario: Usuario) -> NotificationPreferences:
    return await servicio.configurar(db, usuario.id, datos)


@router.post("/notifications/tickets/{ticket_id}/critical/{user_id}", summary="Asignar bug crítico y avisar")
async def asignar_bug(ticket_id: UUID, user_id: UUID, db: DB, usuario: Usuario, tareas: BackgroundTasks):
    return await servicio.asignar_bug(db, tareas, ticket_id, usuario.id, user_id)


@router.get("/notifications/tickets/{ticket_id}/reviewers", summary="Consultar integrantes disponibles para revisión")
async def revisores(ticket_id: UUID, db: DB, usuario: Usuario) -> list[ReviewerResponse]:
    return await servicio.revisores(db, ticket_id, usuario.id)


@router.post("/notifications/tickets/{ticket_id}/review/{user_id}", summary="Solicitar revisión de código")
async def revisar(ticket_id: UUID, user_id: UUID, db: DB, usuario: Usuario, tareas: BackgroundTasks):
    return await servicio.revisar(db, tareas, ticket_id, usuario.id, user_id)
