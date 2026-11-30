"""Emergency SOS routes – trigger alerts, acknowledge, check status, and track location."""

from __future__ import annotations

from typing import Any

from fastapi import APIRouter, HTTPException, status
from pydantic import BaseModel

from models.schemas import (
    EmergencyAcknowledge,
    EmergencyAlert,
    EmergencyAlertResponse,
)
from services.firebase_service import firebase_service
from services.notification_service import notification_service

router = APIRouter(prefix="/api/emergency", tags=["Emergency"])


class LocationUpdateRequest(BaseModel):
    """Payload for streaming live GPS coordinates during an active SOS."""

    alert_id: str
    latitude: float
    longitude: float
    user_id: str = ""


@router.post("/sos", response_model=EmergencyAlertResponse)
async def trigger_sos(alert: EmergencyAlert) -> EmergencyAlertResponse:
    """Trigger an emergency SOS alert, store it, and notify emergency contacts."""
    stored_alert = firebase_service.store_emergency_alert(alert.model_dump())

    # Update the user's family dashboard status to indicate an active emergency
    dashboard = firebase_service.get_family_dashboard(alert.user_id)
    dashboard["emergency_status"] = "sos"
    dashboard["last_active"] = stored_alert["timestamp"]
    firebase_service.store_family_data(dashboard)

    contacts_notified = notification_service.send_emergency_notification(stored_alert)

    return EmergencyAlertResponse(
        alert_id=stored_alert["alert_id"],
        status=stored_alert["status"],
        contacts_notified=contacts_notified,
        location_shared=bool(alert.latitude or alert.longitude),
        timestamp=stored_alert["timestamp"],
    )


@router.put("/acknowledge/{alert_id}")
async def acknowledge_sos(
    alert_id: str,
    payload: EmergencyAcknowledge,
) -> dict[str, Any]:
    """Acknowledge an active emergency alert."""
    updated = firebase_service.acknowledge_alert(alert_id, payload.model_dump())
    if updated is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Emergency alert {alert_id} not found",
        )

    user_id = updated.get("user_id")
    if user_id:
        dashboard = firebase_service.get_family_dashboard(user_id)
        dashboard["emergency_status"] = "acknowledged"
        firebase_service.store_family_data(dashboard)

    return updated


@router.get("/status/{alert_id}")
async def get_sos_status(alert_id: str) -> dict[str, Any]:
    """Retrieve the current status and location history of an SOS alert."""
    alert = firebase_service.get_alert(alert_id)
    if alert is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Emergency alert {alert_id} not found",
        )
    return alert


@router.post("/location")
async def update_sos_location(payload: LocationUpdateRequest) -> dict[str, Any]:
    """Append a live location coordinate to an active emergency alert."""
    updated = firebase_service.update_alert_location(
        alert_id=payload.alert_id,
        latitude=payload.latitude,
        longitude=payload.longitude,
    )
    if updated is None:
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail=f"Emergency alert {payload.alert_id} not found",
        )
    return {
        "status": "location_updated",
        "alert_id": payload.alert_id,
        "latitude": payload.latitude,
        "longitude": payload.longitude,
        "location_history": updated.get("location_history", []),
    }
