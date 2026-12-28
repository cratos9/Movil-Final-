from datetime import datetime, timezone

from sqlalchemy import select, update
from sqlalchemy.dialects.postgresql import insert

from models import (DeviceToken, Notification, NotificationPreference, Project, TeamMember,
                    Ticket, TicketAssignee, User)
from models.enums import MembershipStatus


async def activar(db, usuario, token):
    sentencia = insert(DeviceToken).values(token=token, user_id=usuario)
    await db.execute(sentencia.on_conflict_do_update(index_elements=["token"], set_={
        "user_id": usuario, "is_active": True, "updated_at": datetime.now(timezone.utc)
    }))


async def desactivar(db, usuario, token):
    await db.execute(update(DeviceToken).where(
        DeviceToken.user_id == usuario, DeviceToken.token == token
    ).values(is_active=False))


async def dispositivos(db, usuario):
    consulta = select(DeviceToken.token).where(
        DeviceToken.user_id == usuario, DeviceToken.is_active.is_(True)
    )
    return (await db.scalars(consulta)).all()


async def preferencias(db, usuario):
    return await db.scalar(select(NotificationPreference).where(
        NotificationPreference.user_id == usuario
    ))


async def configurar(db, usuario, cambios):
    sentencia = insert(NotificationPreference).values(user_id=usuario, **cambios)
    await db.execute(sentencia.on_conflict_do_update(index_elements=["user_id"], set_={
        **cambios, "updated_at": datetime.now(timezone.utc)
    }))


async def listar(db, usuario, offset):
    consulta = select(Notification).where(Notification.user_id == usuario).order_by(
        Notification.created_at.desc(), Notification.id.desc()
    ).offset(offset).limit(50)
    return (await db.scalars(consulta)).all()


async def obtener(db, usuario, identificador):
    return await db.scalar(select(Notification).where(
        Notification.user_id == usuario, Notification.id == identificador
    ).with_for_update())


async def tarea(db, identificador, bloquear=True):
    return await db.get(Ticket, identificador, with_for_update=bloquear)


async def asignacion(db, ticket, usuario):
    return await db.get(TicketAssignee, (ticket, usuario))


async def integrante(db, proyecto, usuario):
    consulta = select(TeamMember).join(
        Project, Project.team_id == TeamMember.team_id
    ).join(User, User.id == TeamMember.user_id).where(
        Project.id == proyecto, TeamMember.user_id == usuario,
        TeamMember.status == MembershipStatus.ACTIVE, User.is_active.is_(True)
    )
    return await db.scalar(consulta)


async def revisores(db, equipo, usuario, excluir=None):
    consulta = select(User.id, User.full_name).join(
        TeamMember, TeamMember.user_id == User.id
    ).where(
        TeamMember.team_id == equipo,
        TeamMember.status == MembershipStatus.ACTIVE,
        User.is_active.is_(True),
        User.id != usuario,
    ).order_by(User.full_name, User.id)
    if excluir is not None:
        consulta = consulta.where(User.id != excluir)
    return (await db.execute(consulta)).mappings().all()
