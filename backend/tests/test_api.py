"""Integration and unit tests for the ApnaSahara FastAPI backend."""

from __future__ import annotations

import sys
from pathlib import Path

# Ensure backend root is importable regardless of pytest working directory
BACKEND_DIR = Path(__file__).resolve().parent.parent
if str(BACKEND_DIR) not in sys.path:
    sys.path.insert(0, str(BACKEND_DIR))

from fastapi.testclient import TestClient

from main import app
from services.ai_service import AIService
from services.firebase_service import firebase_service

client = TestClient(app)


def test_health() -> None:
    """GET /health returns healthy status."""
    response = client.get("/health")
    assert response.status_code == 200
    data = response.json()
    assert data["status"] == "healthy"
    assert "version" in data


def test_root() -> None:
    """GET / returns application info."""
    response = client.get("/")
    assert response.status_code == 200
    data = response.json()
    assert data["name"] == "ApnaSahara API"
    assert data["status"] == "running"


def test_voice_process_hindi() -> None:
    """POST /api/voice/process classifies Hindi Devanagari input accurately."""
    response = client.post(
        "/api/voice/process",
        json={
            "text": "बेटे को फ़ोन करो",
            "language": "hi",
            "user_id": "elder_1",
        },
    )
    assert response.status_code == 200
    data = response.json()
    assert data["intent"] == "MAKE_CALL"
    assert data["requires_confirmation"] is True
    assert data["action"] is not None
    assert data["action"]["type"] == "call"
    assert len(data["response_text"]) > 0


def test_voice_process_english() -> None:
    """POST /api/voice/process classifies English reminder input."""
    response = client.post(
        "/api/voice/process",
        json={
            "text": "Set a medicine reminder for 8 pm",
            "language": "en",
            "user_id": "elder_1",
        },
    )
    assert response.status_code == 200
    data = response.json()
    assert data["intent"] == "SET_REMINDER"
    assert data["action"]["type"] == "set_reminder"
    assert data["requires_confirmation"] is True
    assert "does not save alarms" in data["response_text"]


def test_voice_action_responses_do_not_claim_external_actions_were_performed() -> None:
    for text in (
        "Call Neha",
        "Send WhatsApp to Neha",
        "Emergency SOS",
        "Open YouTube",
        "Set a medicine reminder for 8 pm",
    ):
        response = client.post(
            "/api/voice/process",
            json={"text": text, "language": "en", "user_id": "demo-user"},
        )
        assert response.status_code == 200
        data = response.json()
        assert data["requires_confirmation"] is True
        assert data["action"] is not None
        assert not any(phrase in data["response_text"].lower() for phrase in (
            "calling now", "sending message", "sending sos", "notifying your family now",
            "reminder set", "opening youtube"
        ))


def test_emergency_sos(monkeypatch) -> None:
    """Emergency SOS lifecycle: trigger -> status -> location -> acknowledge."""
    monkeypatch.setattr(firebase_service, "send_push_notification", lambda **_: None)
    sos_payload = {
        "user_id": "elder_sos_1",
        "latitude": 28.6139,
        "longitude": 77.2090,
        "contacts": ["family_token_1", "family_token_2"],
        "timestamp": "2026-11-29T08:00:00Z",
        "message": "Need help urgently",
    }
    sos_res = client.post("/api/emergency/sos", json=sos_payload)
    assert sos_res.status_code == 200
    sos_data = sos_res.json()
    alert_id = sos_data["alert_id"]
    assert sos_data["status"] == "active"
    assert sos_data["location_shared"] is True
    assert sos_data["contacts_notified"] == []

    # Check status
    status_res = client.get(f"/api/emergency/status/{alert_id}")
    assert status_res.status_code == 200
    assert status_res.json()["alert_id"] == alert_id

    # Update live location
    loc_res = client.post(
        "/api/emergency/location",
        json={
            "alert_id": alert_id,
            "latitude": 28.6145,
            "longitude": 77.2095,
            "user_id": "elder_sos_1",
        },
    )
    assert loc_res.status_code == 200
    assert len(loc_res.json()["location_history"]) == 2

    # Acknowledge alert
    ack_res = client.put(
        f"/api/emergency/acknowledge/{alert_id}",
        json={
            "alert_id": alert_id,
            "acknowledger_id": "son_1",
            "acknowledger_name": "Rahul",
        },
    )
    assert ack_res.status_code == 200
    ack_data = ack_res.json()
    assert ack_data["status"] == "acknowledged"
    assert len(ack_data["acknowledged_by"]) == 1


def test_emergency_sos_reports_only_confirmed_pushes(monkeypatch) -> None:
    """The API must not label failed push attempts as delivered contacts."""
    monkeypatch.setattr(firebase_service, "send_push_notification", lambda **_: "message-id")
    response = client.post(
        "/api/emergency/sos",
        json={
            "user_id": "elder_sos_delivery_test",
            "latitude": 28.6,
            "longitude": 77.2,
            "contacts": ["device-token-test"],
            "timestamp": "2026-11-29T08:00:00Z",
            "message": "Test alert",
        },
    )
    assert response.status_code == 200
    assert response.json()["contacts_notified"] == ["device-token-test"]


def test_language_detection() -> None:
    """AIService.detect_language distinguishes Hindi, English, and Hinglish."""
    assert AIService.detect_language("मुझे दवाई याद दिलाओ") == "hi"
    assert AIService.detect_language("Call my daughter right now") == "en"
    assert AIService.detect_language("Rahul ko कॉल करो please") == "hinglish"


def test_auth_register_login_and_me() -> None:
    """Auth flow: register -> login -> GET /api/auth/me."""
    user_payload = {
        "email": "asha.devi@example.com",
        "password": "StrongPassword123!",
        "name": "Asha Devi",
        "phone": "+919876543210",
        "language": "hi",
    }
    reg_res = client.post("/api/auth/register", json=user_payload)
    assert reg_res.status_code == 201
    reg_data = reg_res.json()
    assert reg_data["email"] == user_payload["email"]
    assert "id" in reg_data

    login_res = client.post(
        "/api/auth/login",
        json={"email": user_payload["email"], "password": user_payload["password"]},
    )
    assert login_res.status_code == 200
    token = login_res.json()["access_token"]
    assert token

    me_res = client.get(
        "/api/auth/me",
        headers={"Authorization": f"Bearer {token}"},
    )
    assert me_res.status_code == 200
    assert me_res.json()["name"] == "Asha Devi"


def test_family_connect_dashboard_and_alerts() -> None:
    """Family flow: connect -> update status -> dashboard -> alerts."""
    connect_res = client.post(
        "/api/family/connect",
        json={
            "user_id": "elder_fam_1",
            "family_member_id": "caregiver_1",
            "relationship": "daughter",
        },
    )
    assert connect_res.status_code == 200
    assert connect_res.json()["status"] == "connected"

    update_res = client.put(
        "/api/family/update-status",
        json={
            "user_id": "elder_fam_1",
            "user_name": "Kamla Ji",
            "emergency_status": "safe",
            "message": "Morning walk completed",
        },
    )
    assert update_res.status_code == 200
    assert update_res.json()["user_name"] == "Kamla Ji"

    dash_res = client.get("/api/family/dashboard/elder_fam_1")
    assert dash_res.status_code == 200
    dash_data = dash_res.json()
    assert dash_data["user_id"] == "elder_fam_1"
    assert len(dash_data["family_members"]) == 1

    alerts_res = client.get("/api/family/alerts/elder_fam_1")
    assert alerts_res.status_code == 200
    assert alerts_res.json()["family_id"] == "elder_fam_1"


def test_reminders_sync_get_and_update() -> None:
    """Reminders flow: sync -> get -> update."""
    sync_res = client.post(
        "/api/reminders/sync",
        json={
            "user_id": "elder_rem_1",
            "reminders": [
                {
                    "id": "rem_101",
                    "title": "Blood Pressure Tablet",
                    "description": "Take after breakfast",
                    "type": "medicine",
                    "date_time": "2026-11-29T09:00:00Z",
                    "repeat_type": "daily",
                    "is_completed": False,
                }
            ],
        },
    )
    assert sync_res.status_code == 200
    assert sync_res.json()["count"] == 1

    get_res = client.get("/api/reminders/elder_rem_1")
    assert get_res.status_code == 200
    assert get_res.json()["reminders"][0]["title"] == "Blood Pressure Tablet"

    put_res = client.put(
        "/api/reminders/rem_101",
        json={"is_completed": True},
    )
    assert put_res.status_code == 200
    assert put_res.json()["reminder"]["is_completed"] is True


def test_voice_websocket_stream() -> None:
    """WebSocket /api/voice/stream processes incoming voice JSON."""
    with client.websocket_connect("/api/voice/stream") as websocket:
        websocket.send_json({"text": "WhatsApp kholo", "language": "hi"})
        data = websocket.receive_json()
        assert data["intent"] == "OPEN_APP"
        assert data["entities"]["app"] == "WhatsApp"
