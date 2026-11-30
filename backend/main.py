"""ApnaSahara FastAPI backend entry point."""

from __future__ import annotations

import logging
from typing import Any

import uvicorn
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from config.settings import settings
from routers import auth, emergency, family, reminders, voice
from services.firebase_service import firebase_service

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger(__name__)

app = FastAPI(
    title="ApnaSahara API",
    description="Voice-first AI assistant backend for elderly care and family safety",
    version="1.0.0",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Register API routers
app.include_router(auth.router)
app.include_router(voice.router)
app.include_router(emergency.router)
app.include_router(family.router)
app.include_router(reminders.router)


@app.on_event("startup")
async def on_startup() -> None:
    """Initialize services on application startup."""
    firebase_ready = firebase_service.initialize()
    logger.info(
        "ApnaSahara API started (firebase_ready=%s).",
        firebase_ready,
    )


@app.get("/", tags=["System"])
async def root() -> dict[str, Any]:
    """Return basic API metadata."""
    return {
        "name": "ApnaSahara API",
        "description": "Voice-first AI assistant backend for elderly care",
        "version": "1.0.0",
        "status": "running",
        "docs_url": "/docs",
    }


@app.get("/health", tags=["System"])
@app.get("/api/health", tags=["System"], include_in_schema=False)
async def health_check() -> dict[str, Any]:
    """Health check endpoint for monitoring and readiness probes."""
    firebase_ready = firebase_service.initialize()
    return {
        "status": "healthy",
        "service": "apnasahara-backend",
        "firebase_connected": firebase_ready,
        "version": "1.0.0",
    }


if __name__ == "__main__":
    uvicorn.run(
        "main:app",
        host=settings.BACKEND_HOST,
        port=settings.BACKEND_PORT,
        reload=True,
    )
