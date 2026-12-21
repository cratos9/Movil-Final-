from fastapi import APIRouter
from api.auth.routes import router as auth_router
from api.sprints.routes import router as sprints
from api.tracking.routes import router as tracking
from api.notifications.routes import router as notifications
from api.projects.routes import router as projects_router

router = APIRouter()
router.include_router(auth_router)
router.include_router(sprints)
router.include_router(tracking)
router.include_router(notifications)
router.include_router(projects_router)