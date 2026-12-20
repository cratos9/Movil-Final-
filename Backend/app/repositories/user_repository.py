from uuid import UUID
from datetime import datetime, timezone
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from models.user import User

async def get_by_email(db: AsyncSession, email: str) -> User | None:
    result = await db.execute(select(User).where(User.email == email))
    return result.scalar_one_or_none()

async def get_by_username(db: AsyncSession, username: str) -> User | None:
    result = await db.execute(select(User).where(User.username == username))
    return result.scalar_one_or_none()

async def get_by_id(db: AsyncSession, user_id: UUID) -> User | None:
    result = await db.execute(select(User).where(User.id == user_id))
    return result.scalar_one_or_none()

async def update_profile(db: AsyncSession, user: User, profile_data: dict) -> User:
    for field, value in profile_data.items():
        setattr(user, field, value)

    await db.flush()
    await db.refresh(user)

    return user

async def create(db: AsyncSession, user: User) -> User:

    db.add(user)

    await db.flush()
    await db.refresh(user)

    return user


async def update_last_login(db: AsyncSession, user: User) -> User:

    user.last_login = datetime.now(timezone.utc)

    await db.flush()
    await db.refresh(user)

    return user

async def deactivate_user(db: AsyncSession, user: User) -> User:
    user.is_active = False
    user.refresh_token_hash = None
    user.refresh_token_expiry = None

    await db.flush()
    await db.refresh(user)

    return user

async def update_profile_picture(db: AsyncSession, user: User, filename: str) -> User:
    user.profile_picture = filename

    await db.flush()
    await db.refresh(user)

    return user

async def update_password(db: AsyncSession, user: User, password_hash: str) -> User:
    user.password_hash = password_hash
    user.refresh_token_hash = None
    user.refresh_token_expiry = None

    await db.flush()
    await db.refresh(user)

    return user


async def revoke_refresh_token(db: AsyncSession, user: User) -> User:
    user.refresh_token_hash = None
    user.refresh_token_expiry = None

    await db.flush()
    await db.refresh(user)

    return user

async def get_public_profile_by_id(db: AsyncSession, user_id: UUID):
    result = await db.execute(select(User.id, User.username, User.full_name, User.profile_picture).where(User.id == user_id, User.is_active.is_(True)))

    return result.mappings().one_or_none()


async def get_profile_picture_by_user_id(db: AsyncSession, user_id: UUID):
    result = await db.execute(select(User.profile_picture).where(User.id == user_id, User.is_active.is_(True)))

    return result.scalar_one_or_none()

async def get_public_profile_by_username(db: AsyncSession, username: str):
    result = await db.execute(select(User.id, User.username, User.full_name, User.profile_picture).where(User.username == username, User.is_active.is_(True)))

    return result.mappings().one_or_none()

async def get_by_email_for_password_reset(db: AsyncSession, email: str):
    result = await db.execute(select(User).where(User.email == email, User.is_active.is_(True)))

    return result.scalar_one_or_none()

async def get_by_password_reset_token(db: AsyncSession, token_hash: str):
    result = await db.execute(select(User).where(User.password_reset_token_hash == token_hash, User.is_active.is_(True)))

    return result.scalar_one_or_none()

async def save_password_reset_token(db: AsyncSession, user: User, token_hash: str, expires_at: datetime):
    user.password_reset_token_hash = token_hash
    user.password_reset_token_expiry = expires_at

    await db.commit()
    await db.refresh(user)

    return user

async def reset_password(db: AsyncSession, user: User, new_password_hash: str):
    user.password_hash = new_password_hash

    user.password_reset_token_hash = None
    user.password_reset_token_expiry = None

    user.refresh_token_hash = None

    await db.commit()
    await db.refresh(user)

    return user