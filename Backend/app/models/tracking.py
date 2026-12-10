import uuid
from datetime import datetime, timezone
from sqlalchemy import String, Integer, DateTime, ForeignKey, CheckConstraint, Index, text
from sqlalchemy.dialects.postgresql import UUID
from sqlalchemy.orm import Mapped, mapped_column
from app.database.base import Base

def utcnow():
    return datetime.now(timezone.utc)

class TimeEntry(Base):

    __tablename__ = "time_entries"
    __table_args__ = (
        CheckConstraint("ended_at IS NULL OR ended_at > started_at", name="ck_time_entry_end_after_start"),
        CheckConstraint("elapsed_seconds IS NULL OR elapsed_seconds >= 0", name="ck_time_entry_elapsed_nonnegative"),
        CheckConstraint("reported_minutes >= 0", name="ck_time_entry_reported_nonnegative"),
        CheckConstraint("""ended_at IS NULL OR (elapsed_seconds IS NOT NULL AND reported_minutes * 60 <= elapsed_seconds)""", name="ck_time_entry_reported_not_over_elapsed"),
        Index("uq_one_open_timer_per_user", "user_id", unique=True, postgresql_where=text("ended_at IS NULL")),
    )

    id: Mapped[uuid.UUID] = mapped_column(UUID(as_uuid=True), primary_key=True, default=uuid.uuid4)
    ticket_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("tickets.id", ondelete="CASCADE"), nullable=False)
    user_id: Mapped[uuid.UUID] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), nullable=False)

    started_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), nullable=False)
    ended_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    elapsed_seconds: Mapped[int | None] = mapped_column(Integer, nullable=True)
    reported_minutes: Mapped[int] = mapped_column(Integer, default=0, nullable=False)
    description: Mapped[str | None] = mapped_column(String(300), nullable=True)