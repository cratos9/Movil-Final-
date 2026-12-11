from fastapi import Request
from fastapi.responses import JSONResponse
from slowapi import Limiter
from slowapi.util import get_remote_address
from slowapi.errors import RateLimitExceeded
from core.logging import get_logger

logger = get_logger(__name__)
limiter = Limiter(key_func=get_remote_address, default_limits=[])

def rate_limit_handler( request: Request, exc: RateLimitExceeded):
    logger.warning("Rate limit excedido | path=%s | ip=%s", request.url.path, get_remote_address(request))
    return JSONResponse(status_code=429,content={"detail": "Demasiadas solicitudes. Intenta nuevamente más tarde."})