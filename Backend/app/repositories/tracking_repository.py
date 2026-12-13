from sqlalchemy import func, select

from models import Project, Sprint, TeamMember, Ticket, TicketAssignee, TimeEntry
from models.enums import MembershipStatus, TicketStatus


def asignadas(usuario):
    return select(Ticket).join(
        TicketAssignee, TicketAssignee.ticket_id == Ticket.id
    ).join(Project, Project.id == Ticket.project_id).join(
        TeamMember, TeamMember.team_id == Project.team_id
    ).where(
        TicketAssignee.user_id == usuario,
        TeamMember.user_id == usuario,
        TeamMember.status == MembershipStatus.ACTIVE,
    )


async def tarea(db, usuario, identificador):
    consulta = asignadas(usuario).where(Ticket.id == identificador)
    return await db.scalar(consulta)


async def tareas(db, usuario):
    minutos = select(func.sum(TimeEntry.reported_minutes)).where(
        TimeEntry.ticket_id == Ticket.id,
        TimeEntry.user_id == usuario,
        TimeEntry.ended_at.is_not(None),
    ).scalar_subquery()
    consulta = asignadas(usuario).outerjoin(
        Sprint, Sprint.id == Ticket.sprint_id
    ).where(Ticket.status != TicketStatus.DONE).with_only_columns(
        Ticket.id, Ticket.title, Ticket.status, Project.name.label("project"),
        Sprint.name.label("sprint"), func.coalesce(minutos, 0).label("minutes"),
        maintain_column_froms=True,
    ).order_by(Project.name, Ticket.title, Ticket.id)
    return (await db.execute(consulta)).mappings().all()


async def historial(db, usuario, identificador):
    consulta = select(TimeEntry).where(
        TimeEntry.ticket_id == identificador, TimeEntry.user_id == usuario
    ).order_by(TimeEntry.started_at.desc(), TimeEntry.id)
    return (await db.scalars(consulta)).all()


async def activo(db, usuario):
    return await db.scalar(select(TimeEntry).where(
        TimeEntry.user_id == usuario, TimeEntry.ended_at.is_(None)
    ))


async def bloquear_registro(db, usuario, identificador):
    consulta = select(TimeEntry).where(
        TimeEntry.id == identificador, TimeEntry.user_id == usuario
    ).with_for_update()
    return await db.scalar(consulta)
