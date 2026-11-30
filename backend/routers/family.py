"""Family dashboard & care circle routes."""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Any, Optional

from fastapi import APIRouter
from pydantic import BaseModel

from models.schemas import FamilyConnectRequest, FamilyDashboardResponse
from services.firebase_service import firebase_service
from services.notification_service import notification_service

router = APIRouter(prefix="/api/family", tags=["Family"])


class FamilyStatusUpdateRequest(BaseModel):
    """Payload for updating a user's wellness / activity status."""

    user_id: str
    emergency_status: Optional[str] = None
    last_active: Optional[str] = None
    user_name: Optional[str] = None
    reminders_today: Optional[int] = None
    reminders_completed: Optional[int] = None
    message: Optional[str] = None


@router.get("/dashboard/{user_id}", response_model=FamilyDashboardResponse)
async def get_dashboard(user_id: str) -> FamilyDashboardResponse:
    """Fetch aggregated family dashboard state for an elderly user."""
    dashboard = dict(firebase_service.get_family_dashboard(user_id))

    user = firebase_service.get_user(user_id)
    if user and (not dashboard.get("user_name") or dashboard.get("user_name") == "User"):
        dashboard["user_name"] = user.get("name", "User")

    reminders = firebase_service.get_reminders(user_id)
    if reminders:
        dashboard["reminders_today"] = len(reminders)
        dashboard["reminders_completed"] = sum(
            1 for r in reminders if r.get("is_completed", False)
        )

    return FamilyDashboardResponse(
        user_id=dashboard.get("user_id", user_id),
        user_name=dashboard.get("user_name", "User"),
        last_active=dashboard.get("last_active", datetime.now(timezone.utc).isoformat()),
        reminders_today=dashboard.get("reminders_today", 0),
        reminders_completed=dashboard.get("reminders_completed", 0),
        emergency_status=dashboard.get("emergency_status", "safe"),
        family_members=dashboard.get("family_members", []),
    )


@router.post("/connect")
async def connect_family_member(payload: FamilyConnectRequest) -> dict[str, Any]:
    """Connect a family caregiver to an elderly user's care circle."""
    dashboard = dict(firebase_service.get_family_dashboard(payload.user_id))
    members: list[dict[str, Any]] = list(dashboard.get("family_members", []))

    member_entry = {
        "member_id": payload.family_member_id,
        "relationship": payload.relationship,
        "connected_at": datetime.now(timezone.utc).isoformat(),
    }

    updated = False
    for idx, existing in enumerate(members):
        if existing.get("member_id") == payload.family_member_id:
            members[idx] = member_entry
            updated = True
            break
    if not updated:
        members.append(member_entry)

    dashboard["user_id"] = payload.user_id
    dashboard["family_members"] = members
    firebase_service.store_family_data(dashboard)

    notification_service.send_family_update(
        family_id=payload.user_id,
        update_type="member_joined",
        data={
            "member_id": payload.family_member_id,
            "relationship": payload.relationship,
            "message": f"Family member {payload.family_member_id} ({payload.relationship}) joined.",
        },
    )

    return {
        "status": "connected",
        "user_id": payload.user_id,
        "family_member_id": payload.family_member_id,
        "relationship": payload.relationship,
        "family_members": members,
    }


@router.put("/update-status")
async def update_family_status(payload: FamilyStatusUpdateRequest) -> dict[str, Any]:
    """Update the user's activity, reminder summary, or safety status."""
    dashboard = dict(firebase_service.get_family_dashboard(payload.user_id))
    dashboard["user_id"] = payload.user_id
    dashboard["last_active"] = payload.last_active or datetime.now(timezone.utc).isoformat()

    if payload.emergency_status is not None:
        dashboard["emergency_status"] = payload.emergency_status
    if payload.user_name is not None:
        dashboard["user_name"] = payload.user_name
    if payload.reminders_today is not None:
        dashboard["reminders_today"] = payload.reminders_today
    if payload.reminders_completed is not None:
        dashboard["reminders_completed"] = payload.reminders_completed

    stored = firebase_service.store_family_data(dashboard)

    notification_service.send_family_update(
        family_id=payload.user_id,
        update_type="status_update",
        data={
            "emergency_status": stored.get("emergency_status", "safe"),
            "message": payload.message
            or f"Status updated to {stored.get('emergency_status', 'safe')}",
        },
    )

    return stored


@router.get("/alerts/{family_id}")
async def get_family_alerts(family_id: str) -> dict[str, Any]:
    """Fetch emergency alerts associated with a user / family ID."""
    alerts = list(firebase_service.get_alerts_for_user(family_id))
    seen_ids = {a.get("alert_id") for a in alerts}

    dashboard = firebase_service.get_family_dashboard(family_id)
    for member in dashboard.get("family_members", []):
        member_id = member.get("member_id")
        if member_id:
            for alert in firebase_service.get_alerts_for_user(member_id):
                if alert.get("alert_id") not in seen_ids:
                    alerts.append(alert)
                    seen_ids.add(alert.get("alert_id"))

    return {
        "family_id": family_id,
        "count": len(alerts),
        "alerts": alerts,
    }
