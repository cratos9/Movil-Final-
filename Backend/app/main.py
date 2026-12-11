from contextlib import asynccontextmanager
from fastapi import FastAPI
from slowapi.errors import RateLimitExceeded
from core.limiter import limiter, rate_limit_handler
from core.logging import setup_logging, get_logger
from api.auth.routes import router as api_router

setup_logging()

logger = get_logger(__name__)

@asynccontextmanager
async def lifespan(app: FastAPI):
    logger.info("Iniciando Workflow Automation API")
    yield
    logger.info("Deteniendo Workflow Automation API")


app = FastAPI(
    title="Workflow Automation API",
    description="API para la gestión ágil y automatización de flujos de trabajo.",
    version="1.0.0",
    lifespan=lifespan
)

app.state.limiter = limiter

app.add_exception_handler(RateLimitExceeded, rate_limit_handler)
app.include_router(api_router, prefix="/api/v1")

@app.get("/health", tags=["Health"], summary="Verificar estado de la API")
async def health_check():
    logger.debug("Solicitud de comprobación de salud")
    return {"status": "healthy", "message": "Workflow Automation API funcionando correctamente"}