from sqlalchemy import select

from models import Project, Sprint, TeamMember, Ticket, TicketSprintHistory, User
from models.enums import MembershipStatus, SprintStatus, TicketStatus


async def membresia(db, proyecto, usuario, bloquear):
    consulta = select(TeamMember).join(Project, Project.team_id == TeamMember.team_id).where(
        Project.id == proyecto,
        TeamMember.user_id == usuario,
        TeamMember.status == MembershipStatus.ACTIVE,
    )
    if bloquear:
        consulta = consulta.with_for_update(of=Project)
    return await db.scalar(consulta)


async def proyectos(db, usuario):
    consulta = select(Project.id, Project.name, TeamMember.role).join(
        TeamMember, TeamMember.team_id == Project.team_id
    ).where(
        TeamMember.user_id == usuario, TeamMember.status == MembershipStatus.ACTIVE
    ).order_by(Project.name)
    return (await db.execute(consulta)).mappings().all()


async def listar(db, proyecto):
    consulta = select(Sprint.__table__).where(
        Sprint.project_id == proyecto
    ).order_by(Sprint.start_date.desc())
    ciclos = [dict(fila, ticket_titles=[]) for fila in (await db.execute(consulta)).mappings()]
    if not ciclos:
        return []
    titulos = {ciclo["id"]: ciclo["ticket_titles"] for ciclo in ciclos}
    actuales = select(Ticket.sprint_id, Ticket.id, Ticket.title).where(
        Ticket.project_id == proyecto, Ticket.sprint_id.is_not(None)
    )
    anteriores = select(TicketSprintHistory.old_sprint_id, Ticket.id, Ticket.title).join(
        Ticket, Ticket.id == TicketSprintHistory.ticket_id
    ).join(Sprint, Sprint.id == TicketSprintHistory.old_sprint_id).where(
        Sprint.project_id == proyecto, Ticket.project_id == proyecto,
        Sprint.status == SprintStatus.COMPLETED,
    )
    for ciclo, _, titulo in await db.execute(actuales.union(anteriores).order_by("title")):
        if ciclo in titulos:
            titulos[ciclo].append(titulo)
    return ciclos


async def proyecto_de_sprint(db, identificador):
    return await db.scalar(select(Sprint.project_id).where(Sprint.id == identificador))


async def obtener(db, identificador):
    return await db.get(Sprint, identificador)


async def activo(db, proyecto):
    return await db.scalar(select(Sprint.id).where(
        Sprint.project_id == proyecto, Sprint.status == SprintStatus.ACTIVE
    ))


async def pendientes(db, sprint):
    consulta = select(Ticket).where(
        Ticket.sprint_id == sprint.id,
        Ticket.project_id == sprint.project_id,
        Ticket.status != TicketStatus.DONE,
    ).with_for_update()
    return (await db.scalars(consulta)).all()


async def tarea(db, proyecto, identificador):
    return await db.scalar(select(Ticket).where(
        Ticket.id == identificador, Ticket.project_id == proyecto
    ).with_for_update())


def mover(db, ticket, destino, usuario):
    db.add(TicketSprintHistory(
        ticket_id=ticket.id, old_sprint_id=ticket.sprint_id,
        new_sprint_id=destino, changed_by=usuario,
    ))
    ticket.sprint_id = destino


async def tablero(db, proyecto, equipo):
    personas = select(User.id, User.full_name).join(
        TeamMember, TeamMember.user_id == User.id
    ).where(
        TeamMember.team_id == equipo, TeamMember.status == MembershipStatus.ACTIVE,
        User.is_active.is_(True),
    ).order_by(User.full_name)
    tareas = select(
        Ticket.id, Ticket.title, Ticket.sprint_id, Ticket.priority, Ticket.type, Ticket.status
    ).where(Ticket.project_id == proyecto, Ticket.status != TicketStatus.DONE).order_by(Ticket.title)
    return {
        "members": (await db.execute(personas)).mappings().all(),
        "tickets": (await db.execute(tareas)).mappings().all(),
    }
