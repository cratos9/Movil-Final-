from uuid import UUID

from pydantic import AwareDatetime, BaseModel, ConfigDict, Field

from models.enums import TicketStatus


class TimeEntryStart(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)
    description: str | None = Field(default=None, max_length=300)


class TimeEntryCreate(TimeEntryStart):
    reported_minutes: int = Field(strict=True, gt=0, le=1440)


class TimeEntryFinish(TimeEntryStart):
    reported_minutes: int | None = Field(default=None, strict=True, ge=0)


class TimeEntryResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    ticket_id: UUID
    user_id: UUID
    started_at: AwareDatetime
    ended_at: AwareDatetime | None
    elapsed_seconds: int | None
    reported_minutes: int
    description: str | None


class TaskTimeResponse(BaseModel):
    id: UUID
    title: str
    status: TicketStatus
    project: str
    sprint: str | None
    minutes: int
