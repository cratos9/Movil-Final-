import uuid
from fastapi import HTTPException, status
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession
from models.enums import TeamRole
from schemas.project import ProjectCreate, ProjectUpdate
from repositories.project_repository import create_project as repo_create_project, get_project_by_id, get_project_by_team_id, get_projects_by_user_id, update_project as repo_update_project, delete_project as repo_delete_project, get_team_by_id, get_active_team_membership

async def validate_team_scrum_master(db: AsyncSession, team_id: uuid.UUID, user_id: uuid.UUID):

    team = await get_team_by_id(db, team_id)
    if not team:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Team not found")

    membership = await get_active_team_membership(db, team_id, user_id)
    if not membership:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="You are not an active member of this team")

    if membership.role != TeamRole.SCRUM_MASTER:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Only the Scrum Master can perform this action")

    return membership


async def validate_team_membership(db: AsyncSession, team_id: uuid.UUID, user_id: uuid.UUID):

    membership = await get_active_team_membership(db, team_id, user_id)
    if not membership:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="You are not an active member of this team")

    return membership


async def create_project(db: AsyncSession, data: ProjectCreate, current_user):
    
    team = await get_team_by_id(db, data.team_id)
    if not team:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Team not found")

    await validate_team_scrum_master(db, data.team_id, current_user)
    
    existing_project = await get_project_by_team_id(db, data.team_id)
    if existing_project:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="This team already has a project")

    try:
        project = await repo_create_project(db=db, team_id=data.team_id, name=data.name, description=data.description, created_by=current_user)
        return project

    except IntegrityError:
        await db.rollback()
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="This team already has a project")


async def get_my_projects(db: AsyncSession, current_user):

    projects = await get_projects_by_user_id(db, current_user)

    return projects


async def get_project(db: AsyncSession, project_id: uuid.UUID, current_user): 
    
    project = await get_project_by_id(db, project_id)
    if not project:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Project not found")

    await validate_team_membership(db, project.team_id, current_user)

    return project


async def update_project(db: AsyncSession, project_id: uuid.UUID, data: ProjectUpdate, current_user):
    
    project = await get_project_by_id(db, project_id)
    if not project:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Project not found")

    await validate_team_scrum_master(db, project.team_id, current_user)

    update_data = data.model_dump(exclude_unset=True)
    if not update_data:
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="No fields provided for update")

    if "name" in update_data and update_data["name"] is None:
        raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Project name cannot be null")

    project = await repo_update_project(db, project, update_data)

    return project



async def delete_project(db: AsyncSession, project_id: uuid.UUID, current_user):

    project = await get_project_by_id(db, project_id)
    if not project:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Project not found")

    await validate_team_scrum_master(db, project.team_id, current_user)
    await repo_delete_project(db, project)

    return None