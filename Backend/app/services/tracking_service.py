from datetime import datetime, timedelta, timezone

from fastapi import HTTPException
from sqlalchemy.exc import IntegrityError

from models import TimeEntry
from models.enums import TicketStatus
from repositories import tracking_repository as repositorio


async def verificar(db, usuario, identificador, registrar=True):
    tarea = await repositorio.tarea(db, usuario, identificador)
    if tarea is None:
        raise HTTPException(403, "Se requiere una tarea asignada y una membresía activa")
    if registrar and tarea.status == TicketStatus.DONE:
        raise HTTPException(409, "La tarea ya está terminada")


async def tareas(db, usuario):
    return await repositorio.tareas(db, usuario)


async def activo(db, usuario):
    return await repositorio.activo(db, usuario)


async def historial(db, usuario, identificador):
    await verificar(db, usuario, identificador, registrar=False)
    return await repositorio.historial(db, usuario, identificador)


async def registrar(db, usuario, identificador, datos):
    await verificar(db, usuario, identificador)
    fin = datetime.now(timezone.utc)
    duracion = timedelta(minutes=datos.reported_minutes)
    entrada = TimeEntry(
        ticket_id=identificador, user_id=usuario, started_at=fin - duracion,
        ended_at=fin, elapsed_seconds=int(duracion.total_seconds()), **datos.model_dump()
    )
    db.add(entrada)
    await db.commit()
    return entrada


async def iniciar(db, usuario, identificador, datos):
    await verificar(db, usuario, identificador)
    entrada = TimeEntry(
        ticket_id=identificador, user_id=usuario, started_at=datetime.now(timezone.utc),
        description=datos.description if datos else None,
    )
    db.add(entrada)
    try:
        await db.commit()
    except IntegrityError as error:
        await db.rollback()
        if getattr(error.orig, "sqlstate", None) != "23505":
            raise
        raise HTTPException(409, "Ya existe un cronómetro activo para esta cuenta") from error
    return entrada


async def detener(db, usuario, identificador, datos):
    entrada = await repositorio.bloquear_registro(db, usuario, identificador)
    if entrada is None:
        raise HTTPException(404, "Registro inexistente")
    if entrada.ended_at is not None:
        raise HTTPException(409, "El cronómetro ya se detuvo")
    fin = datetime.now(timezone.utc)
    segundos = int((fin - entrada.started_at).total_seconds())
    minutos = segundos // 60
    if datos and datos.reported_minutes is not None:
        minutos = datos.reported_minutes
    if fin <= entrada.started_at or minutos * 60 > segundos:
        raise HTTPException(422, "Los minutos reportados superan el tiempo transcurrido")
    entrada.ended_at = fin
    entrada.elapsed_seconds = segundos
    entrada.reported_minutes = minutos
    if datos and "description" in datos.model_fields_set:
        entrada.description = datos.description
    await db.commit()
    return entrada
