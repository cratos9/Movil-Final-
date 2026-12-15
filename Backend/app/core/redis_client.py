import logging
from redis.asyncio import Redis
from redis.exceptions import RedisError
from core.config import settings

logger = logging.getLogger(__name__)

redis_client = Redis.from_url(settings.redis_url, decode_responses=True, socket_connect_timeout=2, socket_timeout=2, health_check_interval=30,)

async def check_redis_connection() -> bool:
    """Comprueba la conexión con Redis."""
    try:
        return bool(await redis_client.ping())
    except RedisError:
        logger.exception("No fue posible conectar con Redis")
        return False


async def blacklist_token(jti: str, expiration: int) -> None:
    """Agrega el identificador de un JWT a la blacklist hasta su expiración."""
    import time
    ttl = expiration - int(time.time())
    if ttl <= 0:
        return
    await redis_client.set(f"blacklist:{jti}", "revoked", ex=ttl,)


async def is_token_blacklisted(jti: str) -> bool:
    """Comprueba si el identificador de un JWT está revocado."""
    return await redis_client.exists(f"blacklist:{jti}") == 1