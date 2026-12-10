from enum import Enum

class TeamRole(str, Enum):
    SCRUM_MASTER = "scrum_master"
    DEVELOPER = "developer"

class MembershipStatus(str, Enum):
    ACTIVE = "active"
    LEFT = "left"
    REMOVED = "removed"

class InvitationStatus(str, Enum):
    PENDING = "pending"
    ACCEPTED = "accepted"
    REJECTED = "rejected"

class SprintStatus(str, Enum):
    PLANNED = "planned"
    ACTIVE = "active"
    COMPLETED = "completed"
    CANCELLED = "cancelled"

class TicketType(str, Enum):
    USER_STORY = "user_story"
    TASK = "task"
    BUG = "bug"

class TicketStatus(str, Enum):
    TO_DO = "to_do"
    DOING = "doing"
    CODE_REVIEW = "code_review"
    DONE = "done"

class TicketPriority(str, Enum):
    LOW = "low"
    MEDIUM = "medium"
    HIGH = "high"
    CRITICAL = "critical"

class AutomationType(str, Enum):
    DUE_SOON = "due_soon"
    OVERDUE = "overdue"
    AUTO_STATUS = "auto_status"
    CRITICAL_BUG = "critical_bug"
    CODE_REVIEW = "code_review"

class ExecutionStatus(str, Enum):
    SUCCESS = "success"
    FAILED = "failed"
    SKIPPED = "skipped"

class NotificationType(str, Enum):
    CRITICAL_BUG = "critical_bug"
    CODE_REVIEW = "code_review"
    TICKET_ASSIGNED = "ticket_assigned"
    TICKET_DUE = "ticket_due"
    TICKET_OVERDUE = "ticket_overdue"
    TICKET_STARTS = "ticket_starts"
    STATUS_CHANGED = "status_changed"
    DAILY_DIGEST = "daily_digest"

class DevicePlatform(str, Enum):
    ANDROID = "android"