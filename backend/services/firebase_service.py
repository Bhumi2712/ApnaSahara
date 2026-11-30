"""Firebase service – Firestore CRUD and Cloud Messaging helpers.

Falls back to in-memory storage when Firebase is not configured so the rest
of the backend can still run (dev / test mode).
"""

from __future__ import annotations

import logging
import uuid
from datetime import datetime, timezone
from typing import Any, Optional

logger = logging.getLogger(__name__)

# ---------------------------------------------------------------------------
# Lazy Firebase imports – we don't crash if the SDK isn't configured.
# ---------------------------------------------------------------------------
_firebase_app = None
_firestore_client = None
_messaging = None
_firebase_initialized = False

# In-memory fallback stores
_mem_users: dict[str, dict] = {}
_mem_alerts: dict[str, dict] = {}
_mem_family: dict[str, dict] = {}
_mem_reminders: dict[str, list[dict]] = {}


def _now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()


class FirebaseService:
    """Thin wrapper around Firebase Admin SDK with graceful fallback."""

    # ------------------------------------------------------------------
    # Initialization
    # ------------------------------------------------------------------

    @staticmethod
    def initialize() -> bool:
        """Attempt to initialise the Firebase Admin SDK.

        Returns ``True`` if Firebase is ready, ``False`` if we fell back
        to in-memory mode.
        """
        global _firebase_app, _firestore_client, _messaging, _firebase_initialized

        if _firebase_initialized:
            return _firebase_app is not None

        try:
            import firebase_admin
            from firebase_admin import credentials, firestore, messaging

            from config.settings import settings

            if settings.FIREBASE_CREDENTIALS_PATH:
                cred = credentials.Certificate(settings.FIREBASE_CREDENTIALS_PATH)
                _firebase_app = firebase_admin.initialize_app(cred, {
                    "projectId": settings.FIREBASE_PROJECT_ID,
                })
            else:
                # Try Application Default Credentials
                _firebase_app = firebase_admin.initialize_app()

            _firestore_client = firestore.client()
            _messaging = messaging
            _firebase_initialized = True
            logger.info("Firebase initialised successfully.")
            return True

        except Exception as exc:
            logger.warning(
                "Firebase not configured – using in-memory fallback. Error: %s", exc
            )
            _firebase_initialized = True
            return False

    # ------------------------------------------------------------------
    # Users
    # ------------------------------------------------------------------

    @staticmethod
    def create_user(user_data: dict) -> dict:
        """Persist a new user document and return it with a generated id."""
        user_id = str(uuid.uuid4())
        user_doc = {
            "id": user_id,
            "email": user_data.get("email", ""),
            "name": user_data.get("name", ""),
            "phone": user_data.get("phone", ""),
            "language": user_data.get("language", "hi"),
            "password_hash": user_data.get("password_hash", ""),
            "created_at": _now_iso(),
        }

        if _firestore_client is not None:
            try:
                _firestore_client.collection("users").document(user_id).set(user_doc)
            except Exception as exc:
                logger.error("Firestore create_user failed: %s", exc)
                _mem_users[user_id] = user_doc
        else:
            _mem_users[user_id] = user_doc

        return user_doc

    @staticmethod
    def get_user(user_id: str) -> Optional[dict]:
        if _firestore_client is not None:
            try:
                doc = _firestore_client.collection("users").document(user_id).get()
                if doc.exists:
                    return doc.to_dict()
            except Exception as exc:
                logger.error("Firestore get_user failed: %s", exc)
        return _mem_users.get(user_id)

    @staticmethod
    def get_user_by_email(email: str) -> Optional[dict]:
        if _firestore_client is not None:
            try:
                docs = (
                    _firestore_client.collection("users")
                    .where("email", "==", email)
                    .limit(1)
                    .stream()
                )
                for doc in docs:
                    return doc.to_dict()
            except Exception as exc:
                logger.error("Firestore get_user_by_email failed: %s", exc)

        # In-memory fallback
        for user in _mem_users.values():
            if user.get("email") == email:
                return user
        return None

    # ------------------------------------------------------------------
    # Emergency Alerts
    # ------------------------------------------------------------------

    @staticmethod
    def store_emergency_alert(alert: dict) -> dict:
        alert_id = str(uuid.uuid4())
        alert_doc = {
            "alert_id": alert_id,
            "user_id": alert.get("user_id", ""),
            "latitude": alert.get("latitude", 0.0),
            "longitude": alert.get("longitude", 0.0),
            "contacts": alert.get("contacts", []),
            "message": alert.get("message", ""),
            "timestamp": alert.get("timestamp", _now_iso()),
            "status": "active",
            "acknowledged_by": [],
            "location_history": [
                {
                    "latitude": alert.get("latitude", 0.0),
                    "longitude": alert.get("longitude", 0.0),
                    "timestamp": alert.get("timestamp", _now_iso()),
                }
            ],
        }

        if _firestore_client is not None:
            try:
                _firestore_client.collection("emergency_alerts").document(alert_id).set(alert_doc)
            except Exception as exc:
                logger.error("Firestore store_emergency_alert failed: %s", exc)
                _mem_alerts[alert_id] = alert_doc
        else:
            _mem_alerts[alert_id] = alert_doc

        return alert_doc

    @staticmethod
    def get_alert(alert_id: str) -> Optional[dict]:
        if _firestore_client is not None:
            try:
                doc = _firestore_client.collection("emergency_alerts").document(alert_id).get()
                if doc.exists:
                    return doc.to_dict()
            except Exception as exc:
                logger.error("Firestore get_alert failed: %s", exc)
        return _mem_alerts.get(alert_id)

    @staticmethod
    def get_alerts_for_user(user_id: str) -> list[dict]:
        alerts: list[dict] = []
        if _firestore_client is not None:
            try:
                docs = (
                    _firestore_client.collection("emergency_alerts")
                    .where("user_id", "==", user_id)
                    .stream()
                )
                for doc in docs:
                    alerts.append(doc.to_dict())
                return alerts
            except Exception as exc:
                logger.error("Firestore get_alerts_for_user failed: %s", exc)

        # In-memory fallback
        for alert in _mem_alerts.values():
            if alert.get("user_id") == user_id:
                alerts.append(alert)
        return alerts

    @staticmethod
    def acknowledge_alert(alert_id: str, acknowledger: dict) -> Optional[dict]:
        ack_entry = {
            "acknowledger_id": acknowledger.get("acknowledger_id", ""),
            "acknowledger_name": acknowledger.get("acknowledger_name", ""),
            "timestamp": _now_iso(),
        }

        if _firestore_client is not None:
            try:
                from google.cloud.firestore_v1 import ArrayUnion

                ref = _firestore_client.collection("emergency_alerts").document(alert_id)
                ref.update({
                    "acknowledged_by": ArrayUnion([ack_entry]),
                    "status": "acknowledged",
                })
                return ref.get().to_dict()
            except Exception as exc:
                logger.error("Firestore acknowledge_alert failed: %s", exc)

        # In-memory fallback
        alert = _mem_alerts.get(alert_id)
        if alert:
            alert.setdefault("acknowledged_by", []).append(ack_entry)
            alert["status"] = "acknowledged"
            return alert
        return None

    @staticmethod
    def update_alert_location(alert_id: str, latitude: float, longitude: float) -> Optional[dict]:
        location_entry = {
            "latitude": latitude,
            "longitude": longitude,
            "timestamp": _now_iso(),
        }

        if _firestore_client is not None:
            try:
                from google.cloud.firestore_v1 import ArrayUnion

                ref = _firestore_client.collection("emergency_alerts").document(alert_id)
                ref.update({"location_history": ArrayUnion([location_entry])})
                return ref.get().to_dict()
            except Exception as exc:
                logger.error("Firestore update_alert_location failed: %s", exc)

        alert = _mem_alerts.get(alert_id)
        if alert:
            alert.setdefault("location_history", []).append(location_entry)
            return alert
        return None

    # ------------------------------------------------------------------
    # Push Notifications
    # ------------------------------------------------------------------

    @staticmethod
    def send_push_notification(
        token: str,
        title: str,
        body: str,
        data: Optional[dict] = None,
    ) -> Optional[str]:
        if _messaging is None:
            logger.warning("Firebase messaging not available – skipping push.")
            return None

        try:
            message = _messaging.Message(
                notification=_messaging.Notification(title=title, body=body),
                data={k: str(v) for k, v in (data or {}).items()},
                token=token,
            )
            response = _messaging.send(message)
            logger.info("Push notification sent: %s", response)
            return response
        except Exception as exc:
            logger.error("send_push_notification failed: %s", exc)
            return None

    # ------------------------------------------------------------------
    # Family
    # ------------------------------------------------------------------

    @staticmethod
    def store_family_data(family_data: dict) -> dict:
        family_id = family_data.get("user_id", str(uuid.uuid4()))

        if _firestore_client is not None:
            try:
                _firestore_client.collection("families").document(family_id).set(
                    family_data, merge=True
                )
            except Exception as exc:
                logger.error("Firestore store_family_data failed: %s", exc)
                _mem_family[family_id] = family_data
        else:
            _mem_family[family_id] = family_data

        return family_data

    @staticmethod
    def get_family_dashboard(user_id: str) -> dict:
        if _firestore_client is not None:
            try:
                doc = _firestore_client.collection("families").document(user_id).get()
                if doc.exists:
                    return doc.to_dict()
            except Exception as exc:
                logger.error("Firestore get_family_dashboard failed: %s", exc)

        return _mem_family.get(user_id, {
            "user_id": user_id,
            "user_name": "User",
            "last_active": _now_iso(),
            "reminders_today": 0,
            "reminders_completed": 0,
            "emergency_status": "safe",
            "family_members": [],
        })

    # ------------------------------------------------------------------
    # Reminders
    # ------------------------------------------------------------------

    @staticmethod
    def store_reminders(user_id: str, reminders: list[dict]) -> list[dict]:
        if _firestore_client is not None:
            try:
                ref = _firestore_client.collection("reminders").document(user_id)
                ref.set({"user_id": user_id, "reminders": reminders}, merge=True)
            except Exception as exc:
                logger.error("Firestore store_reminders failed: %s", exc)
                _mem_reminders[user_id] = reminders
        else:
            _mem_reminders[user_id] = reminders
        return reminders

    @staticmethod
    def get_reminders(user_id: str) -> list[dict]:
        if _firestore_client is not None:
            try:
                doc = _firestore_client.collection("reminders").document(user_id).get()
                if doc.exists:
                    return doc.to_dict().get("reminders", [])
            except Exception as exc:
                logger.error("Firestore get_reminders failed: %s", exc)
        return _mem_reminders.get(user_id, [])

    @staticmethod
    def update_reminder(reminder_id: str, update_data: dict) -> Optional[dict]:
        """Update a reminder in Firestore or the in-memory development store."""
        if _firestore_client is not None:
            try:
                for document in _firestore_client.collection("reminders").stream():
                    document_data = document.to_dict() or {}
                    reminders = list(document_data.get("reminders", []))
                    for index, reminder in enumerate(reminders):
                        if reminder.get("id") == reminder_id:
                            updated = {**reminder, **update_data}
                            reminders[index] = updated
                            document.reference.set({"reminders": reminders}, merge=True)
                            return updated
            except Exception as exc:
                logger.error("Firestore update_reminder failed: %s", exc)

        for user_id, reminders in _mem_reminders.items():
            for reminder in reminders:
                if reminder.get("id") == reminder_id:
                    reminder.update(update_data)
                    return reminder
        return None


# Module-level singleton
firebase_service = FirebaseService()
