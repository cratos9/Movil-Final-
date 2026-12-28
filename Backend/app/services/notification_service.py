from datetime import datetime, timezone

from fastapi import HTTPException

from integations.firebase import enviar
from models import Notification, TicketAssignee, TicketHistory
from models.enums import NotificationType, TeamRole, TicketPriority, TicketStatus, TicketType
from repositories import notification_repository as repositorio
from schemas.notification import NotificationPreferences


async def dispositivo(db, usuario, token, activo):
    if activo:
        await repositorio.activar(db, usuario, token)
    else:
        await repositorio.desactivar(db, usuario, token)
    await db.commit()
    return {"active": activo}


async def preferencias(db, usuario):
    return await repositorio.preferencias(db, usuario) or NotificationPreferences()


async def configurar(db, usuario, datos):
    await repositorio.configurar(db, usuario, datos.model_dump(exclude_unset=True))
    await db.commit()
    return await preferencias(db, usuario)


async def listar(db, usuario, offset):
    return await repositorio.listar(db, usuario, offset)


async def leer(db, usuario, identificador):
    aviso = await repositorio.obtener(db, usuario, identificador)
    if not aviso:
        raise HTTPException(404, "Aviso inexistente")
    aviso.read_at = aviso.read_at or datetime.now(timezone.utc)
    await db.commit()
    return aviso


async def avisar(db, tareas, ticket, destinatario, tipo):
    """Guarda el aviso con el cambio del ticket y programa la entrega después de la respuesta."""
    critico = tipo == NotificationType.CRITICAL_BUG
    aviso = Notification(
        user_id=destinatario, ticket_id=ticket.id, type=tipo, message=ticket.title,
        title="Bug crítico asignado" if critico else "Revisión de código solicitada",
    )
    db.add(aviso)
    await db.flush()
    opciones = await preferencias(db, destinatario)
    habilitado = opciones.push_critical_bug if critico else opciones.push_code_review
    if habilitado:
        tokens = await repositorio.dispositivos(db, destinatario)
        if tokens:
            tareas.add_task(enviar, tokens, tipo.value, aviso.id, destinatario)


async def verificar(db, identificador, usuario, destino):
    ticket = await repositorio.tarea(db, identificador)
    if not ticket:
        raise HTTPException(404, "Tarea inexistente")
    origen = await repositorio.integrante(db, ticket.project_id, usuario)
    if not origen or not await repositorio.integrante(db, ticket.project_id, destino):
        raise HTTPException(403, "Se requieren integrantes activos del mismo equipo")
    return ticket, origen.role


async def asignar_bug(db, tareas, identificador, usuario, destino):
    ticket, rol = await verificar(db, identificador, usuario, destino)
    if rol != TeamRole.SCRUM_MASTER:
        raise HTTPException(403, "Se requiere el rol de Scrum Master")
    if (ticket.type != TicketType.BUG or ticket.priority != TicketPriority.CRITICAL
            or ticket.status == TicketStatus.DONE):
        raise HTTPException(409, "Se requiere un bug crítico pendiente")
    if await repositorio.asignacion(db, identificador, destino):
        raise HTTPException(409, "El bug ya está asignado a esta persona")
    db.add(TicketAssignee(ticket_id=identificador, user_id=destino, assigned_by=usuario))
    await avisar(db, tareas, ticket, destino, NotificationType.CRITICAL_BUG)
    await db.commit()
    return {"assigned": True}


async def revisores(db, identificador, usuario):
    ticket = await repositorio.tarea(db, identificador, bloquear=False)
    if not ticket:
        raise HTTPException(404, "Tarea inexistente")
    miembro = await repositorio.integrante(db, ticket.project_id, usuario)
    if not miembro or not await repositorio.asignacion(db, identificador, usuario):
        raise HTTPException(403, "La tarea debe estar asignada a un integrante activo")
    if ticket.status == TicketStatus.DONE:
        raise HTTPException(409, "La tarea ya está terminada")
    excluir = ticket.reviewer_user_id if ticket.status == TicketStatus.CODE_REVIEW else None
    return await repositorio.revisores(db, miembro.team_id, usuario, excluir)


async def revisar(db, tareas, identificador, usuario, destino):
    ticket, _ = await verificar(db, identificador, usuario, destino)
    if not await repositorio.asignacion(db, identificador, usuario):
        raise HTTPException(403, "La tarea debe estar asignada a esta cuenta")
    if usuario == destino or ticket.status == TicketStatus.DONE:
        raise HTTPException(409, "Selecciona a otro integrante y una tarea pendiente")
    if ticket.status == TicketStatus.CODE_REVIEW and ticket.reviewer_user_id == destino:
        raise HTTPException(409, "Ya se solicitó esta revisión")
    db.add(TicketHistory(ticket_id=ticket.id, user_id=usuario, old_status=ticket.status,
                         new_status=TicketStatus.CODE_REVIEW))
    ticket.status = TicketStatus.CODE_REVIEW
    ticket.reviewer_user_id = destino
    await avisar(db, tareas, ticket, destino, NotificationType.CODE_REVIEW)
    await db.commit()
    return {"status": ticket.status}
