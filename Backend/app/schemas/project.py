import uuid
from datetime import datetime
from pydantic import BaseModel, ConfigDict, Field

class ProjectCreate(BaseModel):

    team_id: uuid.UUID
    name: str = Field(min_length=3, max_length=150)
    description: str | None = Field(default=None, max_length=5000)

class ProjectUpdate(BaseModel):

    name: str | None = Field(default=None, min_length=3, max_length=150)
    description: str | None = Field(default=None, max_length=5000)

class ProjectResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    
    id: uuid.UUID
    team_id: uuid.UUID
    name: str
    description: str | None
    created_by: uuid.UUID
    created_at: datetime