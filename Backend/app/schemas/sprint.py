from uuid import UUID

from pydantic import AwareDatetime, BaseModel, ConfigDict, Field

from models.enums import SprintStatus, TeamRole, TicketPriority, TicketStatus, TicketType


class SprintCreate(BaseModel):
    model_config = ConfigDict(str_strip_whitespace=True, extra="forbid")
    name: str = Field(min_length=1, max_length=120)
    goal: str | None = None
    start_date: AwareDatetime
    end_date: AwareDatetime


class SprintUpdate(SprintCreate):
    name: str | None = Field(default=None, min_length=1, max_length=120)
    start_date: AwareDatetime | None = None
    end_date: AwareDatetime | None = None


class SprintResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    project_id: UUID
    name: str
    goal: str | None
    start_date: AwareDatetime
    end_date: AwareDatetime
    status: SprintStatus
    created_by: UUID
    created_at: AwareDatetime
    closed_at: AwareDatetime | None


class SprintSummary(SprintResponse):
    ticket_titles: list[str]


class SprintProject(BaseModel):
    id: UUID
    name: str
    role: TeamRole


class SprintMember(BaseModel):
    id: UUID
    full_name: str


class SprintTicket(BaseModel):
    id: UUID
    title: str
    sprint_id: UUID | None
    priority: TicketPriority
    type: TicketType
    status: TicketStatus


class SprintBoard(BaseModel):
    members: list[SprintMember]
    tickets: list[SprintTicket]
