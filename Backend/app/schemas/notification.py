from uuid import UUID

from pydantic import AwareDatetime, BaseModel, ConfigDict, Field

from models.enums import NotificationType


class DeviceRegistration(BaseModel):
    model_config = ConfigDict(extra="forbid")
    token: str = Field(min_length=20, max_length=4096, pattern=r"^\S+$")


class NotificationPreferences(BaseModel):
    model_config = ConfigDict(extra="forbid", from_attributes=True, strict=True)
    push_critical_bug: bool = True
    push_code_review: bool = True


class NotificationResponse(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    ticket_id: UUID | None
    type: NotificationType
    title: str
    message: str
    read_at: AwareDatetime | None
    created_at: AwareDatetime


class ReviewerResponse(BaseModel):
    id: UUID
    full_name: str
