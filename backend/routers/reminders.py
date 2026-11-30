"""Reminder sync and update routes."""

from __future__ import annotations

import uuid
from typing import Any, Optional

from fastapi import APIRouter, HTTPException, status
from pydantic import BaseModel

from models.schemas import ReminderSync
from services.firebase_service import firebase_service

router = APIRouter(prefix="/api/reminders", tags=["Reminders"])


class ReminderUpdateRequest(BaseModel):
    """Partial update fields for a single reminder."""

    title: Optional[str] = None
    description: Optional[str] = None
    type: Optional[str] = None
    date_time: Optional[str] = None
    repeat_type: Optional[str] = None
    is_completed: Optional[bool] = None


@router.post("/sync")
async def sync_reminders(payload: ReminderSync) -> dict[str, Any]:
    """Synchronize a batch of reminders from a user's device."""
    serialized: list[dict[str, Any]] = []
    for item in payload.reminders:
        item_dict = item.model_dump()
        if not item_dict.get("id"):
            item_dict["id"] = str(uuid.uuid4())
        serialized.append(item_dict)

    stored = firebase_service.store_reminders(payload.user_id, serialized)

    # Keep family dashboard reminder counters in sync
    dashboard = dict(firebase_service.get_family_dashboard(payload.user_id))
    dashboard["user_id"] = payload.user_id
    dashboard["reminders_today"] = len(stored)
    dashboard["reminders_completed"] = sum(
        1 for r in stored if r.get("is_completed", False)
    )
    firebase_service.store_family_data(dashboard)

    return {
        "status": "synced",
        "user_id": payload.user_id,
        "count": len(stored),
        "reminders": stored,
    }


@router.get("/{user_id}")
async def get_user_reminders(user_id: str) -> dict[str, Any]:
    """Retrieve all stored reminders for a user."""
    reminders = firebase_service.get_reminders(user_id)
    return {
        "user_id": user_id,
        "count": len(reminders),
        "reminders": reminders,
    }


@router.put("/{reminder_id}")
async def update_reminder(
    reminder_id: str,
    payload: ReminderUpdateRequest,
) -> dict[str, Any]:
    """Update an existing reminder (e.g., mark completed or reschedule)."""
    update_data = payload.model_dump(exclude_none=True)
    if not update_data:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="No update fields provided",
        )

    updated = firebase_service.update_reminder(reminder_id, update_data)
    if updated is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Reminder {reminder_id} not found",
        )

    return {
        "status": "updated",
        "reminder": updated,
    }
