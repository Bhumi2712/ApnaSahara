"""Pydantic models / schemas for ApnaSahara API."""

from __future__ import annotations

from datetime import datetime
from typing import Optional

from pydantic import BaseModel, EmailStr, Field


# ---------------------------------------------------------------------------
# Auth
# ---------------------------------------------------------------------------

class UserCreate(BaseModel):
    """Payload for user registration."""

    email: str
    password: str
    name: str
    phone: str
    language: str = "hi"


class UserResponse(BaseModel):
    """Public representation of a user."""

    id: str
    email: str
    name: str
    phone: str
    language: str
    created_at: str


class UserLogin(BaseModel):
    """Payload for user login."""

    email: str
    password: str


class TokenResponse(BaseModel):
    """JWT token wrapper."""

    access_token: str
    token_type: str = "bearer"


# ---------------------------------------------------------------------------
# Emergency
# ---------------------------------------------------------------------------

class EmergencyAlert(BaseModel):
    """Incoming SOS alert from a user."""

    user_id: str
    latitude: float
    longitude: float
    contacts: list[str]
    timestamp: str
    message: str = ""


class EmergencyAlertResponse(BaseModel):
    """Response after an SOS alert is processed."""

    alert_id: str
    status: str
    contacts_notified: list[str]
    location_shared: bool
    timestamp: str


class EmergencyAcknowledge(BaseModel):
    """Payload when someone acknowledges an alert."""

    alert_id: str
    acknowledger_id: str
    acknowledger_name: str


# ---------------------------------------------------------------------------
# Family
# ---------------------------------------------------------------------------

class FamilyDashboardResponse(BaseModel):
    """Aggregated family dashboard data."""

    user_id: str
    user_name: str
    last_active: str
    reminders_today: int = 0
    reminders_completed: int = 0
    emergency_status: str = "safe"
    family_members: list = []


class FamilyConnectRequest(BaseModel):
    """Connect two family members."""

    user_id: str
    family_member_id: str
    relationship: str


# ---------------------------------------------------------------------------
# Voice / AI
# ---------------------------------------------------------------------------

class VoiceProcessRequest(BaseModel):
    """Incoming voice/text processing request."""

    text: str
    language: str = "hi"
    user_id: str = ""
    context: Optional[dict] = None


class VoiceProcessResponse(BaseModel):
    """Result of the voice/text AI pipeline."""

    intent: str
    entities: dict = {}
    response_text: str
    action: Optional[dict] = None
    confidence: float = 1.0
    requires_confirmation: bool = False


# ---------------------------------------------------------------------------
# Reminders
# ---------------------------------------------------------------------------

class ReminderItem(BaseModel):
    """Single reminder entry."""

    id: str = ""
    title: str
    description: str = ""
    type: str = "general"
    date_time: str = ""
    repeat_type: str = "none"
    is_completed: bool = False


class ReminderSync(BaseModel):
    """Batch sync of reminders from device."""

    user_id: str
    reminders: list[ReminderItem] = []


# ---------------------------------------------------------------------------
# Notifications
# ---------------------------------------------------------------------------

class NotificationRequest(BaseModel):
    """Generic push-notification payload."""

    user_id: str
    title: str
    body: str
    type: str = "general"
    data: Optional[dict] = None
