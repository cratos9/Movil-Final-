from datetime import datetime, timezone

from fastapi import HTTPException

from models import Sprint
from models.enums import SprintStatus, TeamRole, TicketStatus
from repositories import sprint_repository as repositorio


async def autorizar(db, proyecto, usuario, gestionar=False):
    miembro = await repositorio.membresia(db, proyecto, usuario, gestionar)
    if not miembro or (gestionar and miembro.role != TeamRole.SCRUM_MASTER):
        raise HTTPException(403, "Sin permisos para este proyecto")
    return miembro


def validar(sprint):
    if not sprint.name or not sprint.start_date or not sprint.end_date:
        raise HTTPException(422, "El nombre y ambas fechas son obligatorios")
    if sprint.end_date <= sprint.start_date:
        raise HTTPException(422, "El fin debe ser posterior al inicio")


async def obtener(db, usuario, identificador, gestionar=False):
    proyecto = await repositorio.proyecto_de_sprint(db, identificador)
    if not proyecto:
        raise HTTPException(404, "Sprint inexistente")
    await autorizar(db, proyecto, usuario, gestionar)
    sprint = await repositorio.obtener(db, identificador)
    if not sprint:
        raise HTTPException(404, "Sprint inexistente")
    if gestionar and sprint.status in (SprintStatus.COMPLETED, SprintStatus.CANCELLED):
        raise HTTPException(409, "El sprint ya está cerrado")
    return sprint


async def proyectos(db, usuario):
    return await repositorio.proyectos(db, usuario)


async def tablero(db, usuario, proyecto):
    miembro = await autorizar(db, proyecto, usuario)
    return await repositorio.tablero(db, proyecto, miembro.team_id)


async def listar(db, usuario, proyecto):
    await autorizar(db, proyecto, usuario)
    return await repositorio.listar(db, proyecto)


async def crear(db, usuario, proyecto, datos):
    await autorizar(db, proyecto, usuario, gestionar=True)
    sprint = Sprint(project_id=proyecto, created_by=usuario, **datos.model_dump())
    validar(sprint)
    db.add(sprint)
    await db.commit()
    return sprint


async def editar(db, usuario, identificador, datos):
    sprint = await obtener(db, usuario, identificador, gestionar=True)
    for campo, valor in datos.model_dump(exclude_unset=True).items():
        setattr(sprint, campo, valor)
    validar(sprint)
    await db.commit()
    return sprint


async def iniciar(db, usuario, identificador):
    sprint = await obtener(db, usuario, identificador, gestionar=True)
    if await repositorio.activo(db, sprint.project_id):
        raise HTTPException(409, "Ya hay un sprint activo en este proyecto")
    sprint.status = SprintStatus.ACTIVE
    await db.commit()
    return sprint


async def cerrar(db, usuario, identificador):
    sprint = await obtener(db, usuario, identificador, gestionar=True)
    if sprint.status != SprintStatus.ACTIVE:
        raise HTTPException(409, "El sprint debe estar activo")
    for ticket in await repositorio.pendientes(db, sprint):
        repositorio.mover(db, ticket, None, usuario)
    sprint.status = SprintStatus.COMPLETED
    sprint.closed_at = datetime.now(timezone.utc)
    await db.commit()
    return sprint


async def incorporar(db, usuario, identificador, ticket_id):
    sprint = await obtener(db, usuario, identificador, gestionar=True)
    ticket = await repositorio.tarea(db, sprint.project_id, ticket_id)
    if not ticket:
        raise HTTPException(404, "La tarea no pertenece a este proyecto")
    if ticket.status == TicketStatus.DONE or ticket.sprint_id is not None:
        raise HTTPException(409, "Selecciona una tarea pendiente del backlog")
    repositorio.mover(db, ticket, identificador, usuario)
    await db.commit()
    return {"sprint_id": identificador}


async def devolver(db, usuario, identificador, ticket_id):
    sprint = await obtener(db, usuario, identificador, gestionar=True)
    ticket = await repositorio.tarea(db, sprint.project_id, ticket_id)
    if not ticket or ticket.sprint_id != identificador:
        raise HTTPException(404, "La tarea no pertenece a este sprint")
    if ticket.status == TicketStatus.DONE:
        raise HTTPException(409, "La tarea ya está terminada")
    repositorio.mover(db, ticket, None, usuario)
    await db.commit()
    return {"sprint_id": None}
