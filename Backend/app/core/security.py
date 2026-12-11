import hashlib
import uuid
from datetime import datetime, timedelta, timezone
import jwt
from pwdlib import PasswordHash
from core.config import settings

password_hasher = PasswordHash.recommended()

def hash_password(password: str) -> str:
    """ Genera un hash seguro de la contraseña utilizando Argon2. """
    return password_hasher.hash(password)

def verify_password(password: str, password_hash: str) -> bool:
    """ Verifica una contraseña contra su hash almacenado. """
    return password_hasher.verify(password, password_hash)

def create_access_token(user_id: uuid.UUID) -> tuple[str, int]:
    """ Genera un Access Token JWT y devuelve el token junto con su fecha de expiración en formato Unix timestamp. """
    now = datetime.now(timezone.utc)
    expiration = now + timedelta(minutes=settings.access_token_expire_minutes)

    payload = {
        "sub": str(user_id),
        "type": "access",
        "iat": now,
        "exp": expiration,
        "jti": str(uuid.uuid4()),
        "iss": settings.jwt_issuer,
        "aud": settings.jwt_audience,
    }

    token = jwt.encode(payload, settings.secret_key, algorithm=settings.jwt_algorithm)

    return token, int(expiration.timestamp())

def create_refresh_token(user_id: uuid.UUID) -> str:
    """ Genera un Refresh Token JWT con una duración mayor que el Access Token. """
    now = datetime.now(timezone.utc)

    expiration = now + timedelta(days=settings.refresh_token_expire_days)

    payload = {
        "sub": str(user_id),
        "type": "refresh",
        "iat": now,
        "exp": expiration,
        "jti": str(uuid.uuid4()),
        "iss": settings.jwt_issuer,
        "aud": settings.jwt_audience,
    }

    return jwt.encode(payload, settings.secret_key, algorithm=settings.jwt_algorithm)

def decode_token(token: str) -> dict | None:
    """ Decodifica y valida la firma, expiración, emisor y audiencia de un JWT. Devuelve None si el token es inválido. """
    try:
        return jwt.decode(
            token,
            settings.secret_key,
            algorithms=[settings.jwt_algorithm],
            issuer=settings.jwt_issuer,
            audience=settings.jwt_audience
        )
    except jwt.InvalidTokenError:
        return None

def hash_refresh_token(token: str) -> str:
    """ Genera un hash SHA-256 del Refresh Token para almacenarlo de forma segura en PostgreSQL. """
    return hashlib.sha256(token.encode("utf-8")).hexdigest()