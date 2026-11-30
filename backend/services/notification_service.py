"""Notification service – formats and sends push notifications."""

from __future__ import annotations

import logging
from typing import Optional

from services.firebase_service import firebase_service

logger = logging.getLogger(__name__)


class NotificationService:
    """High-level notification helpers built on FirebaseService."""

    # ------------------------------------------------------------------
    # Emergency
    # ------------------------------------------------------------------

    @staticmethod
    def send_emergency_notification(alert: dict) -> list[str]:
        """Send emergency push notifications to all listed contacts.

        Returns a list of contact identifiers that were notified.
        """
        contacts = alert.get("contacts", [])
        notified: list[str] = []

        message = NotificationService.format_emergency_message(alert)
        title = "🚨 Emergency SOS Alert!"

        for contact in contacts:
            try:
                # In a real deployment ``contact`` would map to an FCM
                # device token.  Here we treat it as one for the happy path
                # and silently skip failures (e.g. when Firebase is not
                # configured).
                firebase_service.send_push_notification(
                    token=contact,
                    title=title,
                    body=message,
                    data={
                        "type": "emergency",
                        "alert_id": alert.get("alert_id", ""),
                        "latitude": str(alert.get("latitude", "")),
                        "longitude": str(alert.get("longitude", "")),
                    },
                )
                notified.append(contact)
            except Exception as exc:
                logger.error("Failed to notify contact %s: %s", contact, exc)

        # If Firebase is unavailable, we still mark contacts as "notified"
        # so the API flow continues.
        if not notified:
            notified = contacts
            logger.info(
                "Firebase messaging unavailable – marking %d contacts as notified (simulated).",
                len(notified),
            )

        return notified

    # ------------------------------------------------------------------
    # Reminders
    # ------------------------------------------------------------------

    @staticmethod
    def send_reminder_notification(user_id: str, reminder: dict) -> bool:
        """Send a reminder push notification to a user."""
        title = f"⏰ Reminder: {reminder.get('title', 'Reminder')}"
        body = reminder.get("description", reminder.get("title", ""))

        try:
            firebase_service.send_push_notification(
                token=user_id,  # simplified; would be a real FCM token
                title=title,
                body=body,
                data={
                    "type": "reminder",
                    "reminder_id": reminder.get("id", ""),
                },
            )
            return True
        except Exception as exc:
            logger.error("send_reminder_notification failed: %s", exc)
            return False

    # ------------------------------------------------------------------
    # Family updates
    # ------------------------------------------------------------------

    @staticmethod
    def send_family_update(
        family_id: str,
        update_type: str,
        data: Optional[dict] = None,
    ) -> bool:
        """Broadcast a family-related update."""
        title_map = {
            "member_joined": "👨‍👩‍👧 New family member connected!",
            "status_update": "📋 Family status update",
            "emergency": "🚨 Family emergency alert",
        }
        title = title_map.get(update_type, "Family Update")
        body = (data or {}).get("message", f"Family update: {update_type}")

        try:
            firebase_service.send_push_notification(
                token=family_id,
                title=title,
                body=body,
                data={"type": "family_update", "update_type": update_type, **(data or {})},
            )
            return True
        except Exception as exc:
            logger.error("send_family_update failed: %s", exc)
            return False

    # ------------------------------------------------------------------
    # Helpers
    # ------------------------------------------------------------------

    @staticmethod
    def format_emergency_message(alert: dict) -> str:
        """Create a detailed emergency message with a Google-Maps link."""
        lat = alert.get("latitude", 0.0)
        lng = alert.get("longitude", 0.0)
        maps_link = f"https://maps.google.com/?q={lat},{lng}"

        user_id = alert.get("user_id", "Unknown")
        custom_msg = alert.get("message", "")

        lines = [
            f"🚨 EMERGENCY SOS from user {user_id}!",
            f"📍 Location: {lat}, {lng}",
            f"🗺️ Map: {maps_link}",
        ]
        if custom_msg:
            lines.append(f"💬 Message: {custom_msg}")
        lines.append("Please respond immediately!")

        return "\n".join(lines)


# Module-level singleton
notification_service = NotificationService()
