# ApnaSahara API

FastAPI app is in `backend/main.py`. Local OpenAPI/Swagger UI: `http://localhost:8000/docs`; OpenAPI JSON: `/openapi.json`. Health checks: `GET /health` and Android-compatible `GET /api/health`.

The Android Retrofit base URL includes `/api/`. The API does not currently enforce authentication/ownership on the family, emergency, or reminder routes. Do not use it with real personal data or expose it publicly until authorization is added. Firebase Admin is optional; without valid credentials, backend data is process-local and not durable.

## Routes

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/` | Basic API metadata |
| GET | `/health`, `/api/health` | Process/Firebase readiness information |
| POST | `/api/auth/register` | Create a user record |
| POST | `/api/auth/login` | Return a bearer JWT |
| GET | `/api/auth/me` | Return authenticated user; requires bearer JWT |
| POST | `/api/voice/process` | Classify transcribed text, extract simple entities, return suggested action and confirmation flag |
| POST | `/api/voice/response` | Generate a response for intent/text inputs |
| WebSocket | `/api/voice/stream` | Process JSON text messages as a voice-stream prototype |
| POST | `/api/emergency/sos` | Store SOS record and attempt FCM notifications for supplied device tokens |
| PUT | `/api/emergency/acknowledge/{alert_id}` | Acknowledge an SOS |
| GET | `/api/emergency/status/{alert_id}` | Read SOS status and location history |
| POST | `/api/emergency/location` | Append a location update |
| GET | `/api/family/dashboard/{user_id}` | Read aggregate family status |
| POST | `/api/family/connect` | Add/update a family member link |
| PUT | `/api/family/update-status` | Update family status fields |
| GET | `/api/family/alerts/{family_id}` | List alerts for a user and linked member IDs |
| POST | `/api/reminders/sync` | Replace/sync a user's reminder collection |
| GET | `/api/reminders/{user_id}` | Return `{user_id, count, reminders}` |
| PUT | `/api/reminders/{reminder_id}` | Update a reminder in Firestore or in-memory development storage |

There is no registered `/api/notifications/send` route despite a matching Android Retrofit declaration. The current Android app does not invoke that method.

## Example: voice processing

```http
POST /api/voice/process
Content-Type: application/json
```

```json
{
  "text": "Call my daughter",
  "language": "en",
  "user_id": "demo-user"
}
```

The response includes `intent`, `entities`, `response_text`, `action`, `confidence`, and `requires_confirmation`. This endpoint suggests an action; it does not execute a phone call or send a message. Classification is keyword based. The optional LLM fallback runs only for a general/unknown intent and expects an OpenAI-compatible Chat Completions API URL.

## Example: SOS

```http
POST /api/emergency/sos
Content-Type: application/json
```

```json
{
  "user_id": "demo-user",
  "latitude": 28.6139,
  "longitude": 77.2090,
  "contacts": ["FCM_DEVICE_TOKEN_PLACEHOLDER"],
  "timestamp": "2026-01-01T12:00:00Z",
  "message": "Need assistance"
}
```

`contacts_notified` contains only identifiers for which Firebase Admin returned a successful message ID. The backend expects FCM registration tokens, not phone numbers. Firebase must be configured and delivery must be tested on real devices. A successful FCM acceptance is not proof that a person viewed the alert.

## Example: reminders

`POST /api/reminders/sync` accepts `{ "user_id": "...", "reminders": [...] }`. `GET /api/reminders/{user_id}` returns a wrapper object, not a raw list. Existing storage is a simple Firebase document or in-memory collection and is separate from Android's local Room alarm schedule. Updating a reminder scans the Firestore reminder documents to locate its ID.

## Production requirements

- Set `APP_ENV=production`, a private random `SECRET_KEY` (32+ characters), and exact comma-separated HTTPS `CORS_ORIGINS` using the hosting platform's secret/config facility.
- Configure Firebase Admin credentials through a secure mounted secret or workload identity; never commit the service account file.
- Add per-user authorization/ownership checks to all data routes before public use.
- Add persistent storage and migrate reminder update logic before relying on cloud reminders.
- Configure rate limiting, input policy, TLS termination, backups, and operational monitoring before production use.
