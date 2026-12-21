import uuid
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from models.project import Project
from models.team import Team, TeamMember
from models.enums import MembershipStatus, TeamRole

async def create_project(db: AsyncSession, team_id: uuid.UUID, name: str, description: str | None, created_by: uuid.UUID):
    
    project = Project(team_id=team_id, name=name, description=description, created_by=created_by)

    db.add(project)

    await db.commit()
    await db.refresh(project)

    return project

async def get_project_by_id(db: AsyncSession, project_id: uuid.UUID):
    
    result = await db.execute(select(Project).where(Project.id == project_id))

    return result.scalar_one_or_none()

async def get_project_by_team_id(db: AsyncSession, team_id: uuid.UUID):
    
    result = await db.execute(select(Project).where(Project.team_id == team_id))

    return result.scalar_one_or_none()

async def get_projects_by_user_id(db: AsyncSession, user_id: uuid.UUID):
    
    result = await db.execute(
        select(Project)
        .join(TeamMember, Project.team_id == TeamMember.team_id)
        .where(TeamMember.user_id == user_id, TeamMember.status == MembershipStatus.ACTIVE)
        .order_by(Project.created_at.desc())
    )

    return result.scalars().all()

async def update_project(db: AsyncSession,project: Project,data: dict):
    
    for field, value in data.items():
        setattr(project, field, value)

    await db.commit()
    await db.refresh(project)

    return project

async def delete_project(db: AsyncSession, project: Project):

    await db.delete(project)
    await db.commit()

async def get_team_by_id(db: AsyncSession, team_id: uuid.UUID):
    result = await db.execute(select(Team).where(Team.id == team_id))

    return result.scalar_one_or_none()

async def get_active_team_membership(db: AsyncSession, team_id: uuid.UUID, user_id: uuid.UUID):
    
    result = await db.execute(
        select(TeamMember).where(
            TeamMember.team_id == team_id,
            TeamMember.user_id == user_id,
            TeamMember.status == MembershipStatus.ACTIVE
        )
    )

    return result.scalar_one_or_none()

async def is_team_scrum_master(db: AsyncSession, team_id: uuid.UUID, user_id: uuid.UUID):
    
    result = await db.execute(
        select(TeamMember.id).where(
            TeamMember.team_id == team_id,
            TeamMember.user_id == user_id,
            TeamMember.role == TeamRole.SCRUM_MASTER,
            TeamMember.status == MembershipStatus.ACTIVE
        )
    )

    return result.scalar_one_or_none() is not None