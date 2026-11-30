# ApnaSahara API Documentation

Complete REST and WebSocket API reference for the **ApnaSahara** FastAPI backend (`v1.0.0`).

---

## Table of Contents

- [Base URL & Interactive Docs](#base-url--interactive-docs)
- [Authentication](#authentication)
- [Error Handling](#error-handling)
- [System Endpoints](#system-endpoints)
  - [GET /](#get-)
  - [GET /health](#get-health)
- [Auth Endpoints (`/api/auth`)](#auth-endpoints-apiauth)
  - [POST /api/auth/register](#post-apiauthregister)
  - [POST /api/auth/login](#post-apiauthlogin)
  - [GET /api/auth/me](#get-apiauthme)
- [Voice & AI Endpoints (`/api/voice`)](#voice--ai-endpoints-apivoice)
  - [POST /api/voice/process](#post-apivoiceprocess)
  - [POST /api/voice/response](#post-apivoiceresponse)
  - [WebSocket /api/voice/stream](#websocket-apivoicestream)
- [Emergency SOS Endpoints (`/api/emergency`)](#emergency-sos-endpoints-apiemergency)
  - [POST /api/emergency/sos](#post-apiemergencysos)
  - [PUT /api/emergency/acknowledge/{alert_id}](#put-apiemergencyacknowledgealert_id)
  - [GET /api/emergency/status/{alert_id}](#get-apiemergencystatusalert_id)
  - [POST /api/emergency/location](#post-apiemergencylocation)
- [Family Connect Endpoints (`/api/family`)](#family-connect-endpoints-apifamily)
  - [GET /api/family/dashboard/{user_id}](#get-apifamilydashboarduser_id)
  - [POST /api/family/connect](#post-apifamilyconnect)
  - [PUT /api/family/update-status](#put-apifamilyupdate-status)
  - [GET /api/family/alerts/{family_id}](#get-apifamilyalertsfamily_id)
- [Reminder Endpoints (`/api/reminders`)](#reminder-endpoints-apireminders)
  - [POST /api/reminders/sync](#post-apireminderssync)
  - [GET /api/reminders/{user_id}](#get-apiremindersuser_id)
  - [PUT /api/reminders/{reminder_id}](#put-apiremindersreminder_id)
- [Schema Reference](#schema-reference)

---

## Base URL & Interactive Docs

| Environment | Base URL | Notes |
|---|---|---|
| Local Development | `http://localhost:8000` | Default FastAPI Uvicorn server |
| Android Emulator | `http://10.0.2.2:8000` | Emulator host loopback alias |
| Swagger UI | `http://localhost:8000/docs` | Interactive OpenAPI explorer |
| ReDoc | `http://localhost:8000/redoc` | Alternative API specification view |

All JSON endpoints expect and return `Content-Type: application/json`.

---

## Authentication

Authentication uses **Bearer JWT tokens** signed with `HS256` (default expiration: `1440` minutes / 24 hours).

1. Register an account via `POST /api/auth/register`.
2. Obtain an access token via `POST /api/auth/login`.
3. Include the token in the `Authorization` header for protected endpoints:

```http
Authorization: Bearer <access_token>
```

---

## Error Handling

Standard HTTP status codes are returned on failure alongside a JSON error payload:

```json
{
  "detail": "Human-readable error description"
}
```

| Status Code | Meaning |
|---|---|
| `200 OK` | Request succeeded |
| `201 Created` | Resource created successfully |
| `400 Bad Request` | Validation/business rule error (e.g., duplicate email, empty update payload) |
| `401 Unauthorized` | Missing, expired, or invalid JWT credentials |
| `404 Not Found` | Requested alert or reminder ID does not exist |
| `422 Unprocessable Entity` | Request body failed Pydantic schema validation |

---

## System Endpoints

### GET `/`

Returns basic API metadata and availability status.

- **Auth required**: No
- **Response (`200 OK`)**:

```json
{
  "name": "ApnaSahara API",
  "description": "Voice-first AI assistant backend for elderly care",
  "version": "1.0.0",
  "status": "running",
  "docs_url": "/docs"
}
```

---

### GET `/health`

Health and readiness probe reporting whether Firebase Admin SDK initialized or fell back to in-memory mode.

- **Auth required**: No
- **Response (`200 OK`)**:

```json
{
  "status": "healthy",
  "service": "apnasahara-backend",
  "firebase_connected": true,
  "version": "1.0.0"
}
```

---

## Auth Endpoints (`/api/auth`)

### POST `/api/auth/register`

Register a new elderly user or family caregiver account.

- **Auth required**: No
- **Request Body (`UserCreate`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `email` | `string` | Yes | — | Unique email address |
| `password` | `string` | Yes | — | Plaintext password (hashed with bcrypt before storage) |
| `name` | `string` | Yes | — | Full display name |
| `phone` | `string` | Yes | — | Phone number (e.g. `+919876543210`) |
| `language` | `string` | No | `"hi"` | Preferred language (`"hi"`, `"en"`, `"hinglish"`) |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "email": "kamla.devi@example.com",
    "password": "StrongPassword123!",
    "name": "Kamla Devi",
    "phone": "+919876543210",
    "language": "hi"
  }'
```

- **Response (`201 Created`, `UserResponse`)**:

```json
{
  "id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "email": "kamla.devi@example.com",
  "name": "Kamla Devi",
  "phone": "+919876543210",
  "language": "hi",
  "created_at": "2026-11-29T08:45:12.345678+00:00"
}
```

- **Error Responses**:
  - `400 Bad Request`: `{"detail": "Email is already registered"}`

---

### POST `/api/auth/login`

Authenticate a user with email and password and receive a JWT access token.

- **Auth required**: No
- **Request Body (`UserLogin`)**:

| Field | Type | Required | Description |
|---|---|---|---|
| `email` | `string` | Yes | Registered email address |
| `password` | `string` | Yes | Account password |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "kamla.devi@example.com",
    "password": "StrongPassword123!"
  }'
```

- **Response (`200 OK`, `TokenResponse`)**:

```json
{
  "access_token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "token_type": "bearer"
}
```

- **Error Responses**:
  - `401 Unauthorized`: `{"detail": "Invalid email or password"}`

---

### GET `/api/auth/me`

Return the profile of the currently authenticated user.

- **Auth required**: Yes (`Bearer <access_token>`)
- **Example Request**:

```bash
curl -X GET http://localhost:8000/api/auth/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

- **Response (`200 OK`, `UserResponse`)**:

```json
{
  "id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "email": "kamla.devi@example.com",
  "name": "Kamla Devi",
  "phone": "+919876543210",
  "language": "hi",
  "created_at": "2026-11-29T08:45:12.345678+00:00"
}
```

- **Error Responses**:
  - `401 Unauthorized`: `{"detail": "Could not validate credentials"}`

---

## Voice & AI Endpoints (`/api/voice`)

### POST `/api/voice/process`

Process a transcribed voice or text command through language detection, intent classification, entity extraction, action proposal construction, and optional LLM fallback (when intent resolves to `GENERAL`).

- **Auth required**: No
- **Request Body (`VoiceProcessRequest`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `text` | `string` | Yes | — | Transcribed speech or user query |
| `language` | `string` | No | `"hi"` | Preferred/fallback language (`"hi"`, `"en"`, `"hinglish"`) |
| `user_id` | `string` | No | `""` | User identifier for context |
| `context` | `object \| null` | No | `null` | Optional conversational context (e.g., pending action) |

- **Supported Intents**:
  `MAKE_CALL`, `SEND_MESSAGE`, `SET_REMINDER`, `EMERGENCY`, `OPEN_APP`, `CONFIRM`, `DENY`, `REPEAT`, `GENERAL`

- **Example Request (Hinglish Call)**:

```bash
curl -X POST http://localhost:8000/api/voice/process \
  -H "Content-Type: application/json" \
  -d '{
    "text": "Neha ko call karo",
    "language": "hinglish",
    "user_id": "user-123"
  }'
```

- **Response (`200 OK`, `VoiceProcessResponse`)**:

```json
{
  "intent": "MAKE_CALL",
  "entities": {
    "name": "Neha"
  },
  "response_text": "ठीक है, Neha को कॉल कर रहा हूँ।",
  "action": {
    "type": "call",
    "target": "Neha"
  },
  "confidence": 0.56,
  "requires_confirmation": true
}
```

- **Example Request (Medicine Reminder)**:

```bash
curl -X POST http://localhost:8000/api/voice/process \
  -H "Content-Type: application/json" \
  -d '{
    "text": "Subah 8 baje dawai BP ki yaad dilao",
    "language": "hi",
    "user_id": "user-123"
  }'
```

- **Response (`200 OK`)**:

```json
{
  "intent": "SET_REMINDER",
  "entities": {
    "time": "8 baje",
    "medicine": "bp",
    "detail": "bp"
  },
  "response_text": "रिमाइंडर सेट कर दिया – bp।",
  "action": {
    "type": "set_reminder",
    "detail": "bp",
    "time": "8 baje",
    "date": null
  },
  "confidence": 0.3,
  "requires_confirmation": false
}
```

---

### POST `/api/voice/response`

Generate a localized response string for a known intent, confirmation state (`confirmed: true/false`), or raw prompt (with optional LLM generation).

- **Auth required**: No
- **Request Body (`VoiceResponseRequest`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `intent` | `string` | No | `"GENERAL"` | Intent identifier |
| `entities` | `object` | No | `{}` | Extracted entities (`name`, `app`, `detail`) |
| `language` | `string` | No | `"hi"` | Target response language (`"hi"`, `"hinglish"`, `"en"`) |
| `confirmed` | `boolean \| null` | No | `null` | `true` confirms action, `false` converts to `DENY` |
| `text` | `string \| null` | No | `null` | Optional text prompt for processing or LLM |
| `use_llm` | `boolean` | No | `false` | If `true` and `text` is provided, calls configured LLM |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/voice/response \
  -H "Content-Type: application/json" \
  -d '{
    "intent": "MAKE_CALL",
    "entities": {"name": "Neha"},
    "language": "en",
    "confirmed": true
  }'
```

- **Response (`200 OK`)**:

```json
{
  "intent": "MAKE_CALL",
  "entities": {
    "name": "Neha"
  },
  "response_text": "Okay, calling Neha now.",
  "language": "en"
}
```

---

### WebSocket `/api/voice/stream`

Bidirectional WebSocket stream for real-time voice transcript processing.

- **URL**: `ws://localhost:8000/api/voice/stream`
- **Client Message Formats**:
  - **JSON string** (recommended):
    ```json
    {
      "text": "YouTube kholo",
      "language": "hinglish",
      "context": {}
    }
    ```
  - **Plain text**: Treated directly as `text` with default `language="hi"`.
- **Server Response**:
  - On valid non-empty transcript, returns the same JSON object as `VoiceProcessResponse`:
    ```json
    {
      "intent": "OPEN_APP",
      "entities": {"app": "YouTube"},
      "response_text": "YouTube खोल रहा हूँ।",
      "action": {"type": "open_app", "app": "YouTube"},
      "confidence": 0.38,
      "requires_confirmation": false
    }
    ```
  - On empty transcript:
    ```json
    {
      "error": "Empty transcript"
    }
    ```

---

## Emergency SOS Endpoints (`/api/emergency`)

### POST `/api/emergency/sos`

Trigger an emergency SOS alert. Persists the alert, updates the user's family dashboard `emergency_status` to `"sos"`, and dispatches FCM push notifications with a Google Maps coordinate link to all registered emergency contacts.

- **Auth required**: No
- **Request Body (`EmergencyAlert`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `user_id` | `string` | Yes | — | Elderly user's unique ID |
| `latitude` | `number (float)` | Yes | — | Current GPS latitude |
| `longitude` | `number (float)` | Yes | — | Current GPS longitude |
| `contacts` | `string[]` | Yes | — | List of contact FCM tokens or identifiers |
| `timestamp` | `string` | Yes | — | ISO-8601 timestamp string |
| `message` | `string` | No | `""` | Optional custom SOS message |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/emergency/sos \
  -H "Content-Type: application/json" \
  -d '{
    "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
    "latitude": 28.6139,
    "longitude": 77.2090,
    "contacts": ["fcm_token_son_01", "fcm_token_daughter_02"],
    "timestamp": "2026-11-29T08:50:00Z",
    "message": "Mujhe madad chahiye!"
  }'
```

- **Response (`200 OK`, `EmergencyAlertResponse`)**:

```json
{
  "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
  "status": "active",
  "contacts_notified": ["fcm_token_son_01", "fcm_token_daughter_02"],
  "location_shared": true,
  "timestamp": "2026-11-29T08:50:00Z"
}
```

---

### PUT `/api/emergency/acknowledge/{alert_id}`

Acknowledge an active emergency alert from a family member's device. Updates the alert `status` to `"acknowledged"`, appends the acknowledger to `acknowledged_by`, and updates the family dashboard `emergency_status` to `"acknowledged"`.

- **Auth required**: No
- **Path Parameters**:
  - `alert_id` (`string`, required): Alert UUID returned by `/api/emergency/sos`.
- **Request Body (`EmergencyAcknowledge`)**:

| Field | Type | Required | Description |
|---|---|---|---|
| `alert_id` | `string` | Yes | Alert UUID |
| `acknowledger_id` | `string` | Yes | Family member's user ID |
| `acknowledger_name` | `string` | Yes | Display name of the responder |

- **Example Request**:

```bash
curl -X PUT http://localhost:8000/api/emergency/acknowledge/a1b2c3d4-5678-90ab-cdef-1234567890ab \
  -H "Content-Type: application/json" \
  -d '{
    "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
    "acknowledger_id": "family-member-01",
    "acknowledger_name": "Rahul Sharma"
  }'
```

- **Response (`200 OK`)**:

```json
{
  "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
  "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "latitude": 28.6139,
  "longitude": 77.2090,
  "contacts": ["fcm_token_son_01", "fcm_token_daughter_02"],
  "message": "Mujhe madad chahiye!",
  "timestamp": "2026-11-29T08:50:00Z",
  "status": "acknowledged",
  "acknowledged_by": [
    {
      "acknowledger_id": "family-member-01",
      "acknowledger_name": "Rahul Sharma",
      "timestamp": "2026-11-29T08:50:45.123456+00:00"
    }
  ],
  "location_history": [
    {
      "latitude": 28.6139,
      "longitude": 77.2090,
      "timestamp": "2026-11-29T08:50:00Z"
    }
  ]
}
```

- **Error Responses**:
  - `404 Not Found`: `{"detail": "Emergency alert <alert_id> not found"}`

---

### GET `/api/emergency/status/{alert_id}`

Retrieve the full status, acknowledgments, and GPS location history of an emergency alert.

- **Auth required**: No
- **Path Parameters**:
  - `alert_id` (`string`, required): Alert UUID.
- **Example Request**:

```bash
curl -X GET http://localhost:8000/api/emergency/status/a1b2c3d4-5678-90ab-cdef-1234567890ab
```

- **Response (`200 OK`)**: Full alert document (same shape as `PUT /api/emergency/acknowledge/{alert_id}`).
- **Error Responses**:
  - `404 Not Found`: `{"detail": "Emergency alert <alert_id> not found"}`

---

### POST `/api/emergency/location`

Append live GPS coordinates to an active SOS alert's `location_history` array.

- **Auth required**: No
- **Request Body (`LocationUpdateRequest`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `alert_id` | `string` | Yes | — | Active alert UUID |
| `latitude` | `number (float)` | Yes | — | Updated GPS latitude |
| `longitude` | `number (float)` | Yes | — | Updated GPS longitude |
| `user_id` | `string` | No | `""` | User identifier |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/emergency/location \
  -H "Content-Type: application/json" \
  -d '{
    "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
    "latitude": 28.6145,
    "longitude": 77.2098,
    "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f"
  }'
```

- **Response (`200 OK`)**:

```json
{
  "status": "location_updated",
  "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
  "latitude": 28.6145,
  "longitude": 77.2098,
  "location_history": [
    {
      "latitude": 28.6139,
      "longitude": 77.2090,
      "timestamp": "2026-11-29T08:50:00Z"
    },
    {
      "latitude": 28.6145,
      "longitude": 77.2098,
      "timestamp": "2026-11-29T08:51:10.000000+00:00"
    }
  ]
}
```

- **Error Responses**:
  - `404 Not Found`: `{"detail": "Emergency alert <alert_id> not found"}`

---

## Family Connect Endpoints (`/api/family`)

### GET `/api/family/dashboard/{user_id}`

Fetch aggregated dashboard status for an elderly user, including display name, last active timestamp, reminder counts, current emergency status (`"safe"`, `"sos"`, `"acknowledged"`), and connected family members.

- **Auth required**: No
- **Path Parameters**:
  - `user_id` (`string`, required): Elderly user ID.
- **Example Request**:

```bash
curl -X GET http://localhost:8000/api/family/dashboard/b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f
```

- **Response (`200 OK`, `FamilyDashboardResponse`)**:

```json
{
  "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "user_name": "Kamla Devi",
  "last_active": "2026-11-29T08:48:00+00:00",
  "reminders_today": 3,
  "reminders_completed": 1,
  "emergency_status": "safe",
  "family_members": [
    {
      "member_id": "family-member-01",
      "relationship": "Son",
      "connected_at": "2026-11-29T08:30:00+00:00"
    }
  ]
}
```

---

### POST `/api/family/connect`

Connect or update a family caregiver in an elderly user's care circle and send a `member_joined` notification.

- **Auth required**: No
- **Request Body (`FamilyConnectRequest`)**:

| Field | Type | Required | Description |
|---|---|---|---|
| `user_id` | `string` | Yes | Elderly user ID |
| `family_member_id` | `string` | Yes | Family caregiver ID or identifier |
| `relationship` | `string` | Yes | Relationship label (e.g., `"Son"`, `"Daughter"`, `"Doctor"`) |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/family/connect \
  -H "Content-Type: application/json" \
  -d '{
    "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
    "family_member_id": "family-member-01",
    "relationship": "Son"
  }'
```

- **Response (`200 OK`)**:

```json
{
  "status": "connected",
  "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "family_member_id": "family-member-01",
  "relationship": "Son",
  "family_members": [
    {
      "member_id": "family-member-01",
      "relationship": "Son",
      "connected_at": "2026-11-29T08:30:00+00:00"
    }
  ]
}
```

---

### PUT `/api/family/update-status`

Update an elderly user's last active timestamp, safety status, or reminder metrics and broadcast a `status_update` notification to family.

- **Auth required**: No
- **Request Body (`FamilyStatusUpdateRequest`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `user_id` | `string` | Yes | — | Elderly user ID |
| `emergency_status` | `string \| null` | No | `null` | e.g., `"safe"`, `"sos"`, `"acknowledged"` |
| `last_active` | `string \| null` | No | current UTC ISO time | ISO-8601 timestamp |
| `user_name` | `string \| null` | No | `null` | Display name override |
| `reminders_today` | `integer \| null` | No | `null` | Total reminders count |
| `reminders_completed` | `integer \| null` | No | `null` | Completed reminders count |
| `message` | `string \| null` | No | `null` | Custom notification message |

- **Example Request**:

```bash
curl -X PUT http://localhost:8000/api/family/update-status \
  -H "Content-Type: application/json" \
  -d '{
    "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
    "emergency_status": "safe",
    "message": "Morning check-in completed"
  }'
```

- **Response (`200 OK`)**: Updated family dashboard object.

---

### GET `/api/family/alerts/{family_id}`

Fetch all emergency alerts associated with a user ID and all connected members in their family circle.

- **Auth required**: No
- **Path Parameters**:
  - `family_id` (`string`, required): User or family ID.
- **Example Request**:

```bash
curl -X GET http://localhost:8000/api/family/alerts/b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f
```

- **Response (`200 OK`)**:

```json
{
  "family_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "count": 1,
  "alerts": [
    {
      "alert_id": "a1b2c3d4-5678-90ab-cdef-1234567890ab",
      "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
      "latitude": 28.6139,
      "longitude": 77.2090,
      "contacts": ["fcm_token_son_01"],
      "message": "Mujhe madad chahiye!",
      "timestamp": "2026-11-29T08:50:00Z",
      "status": "active",
      "acknowledged_by": [],
      "location_history": []
    }
  ]
}
```

---

## Reminder Endpoints (`/api/reminders`)

### POST `/api/reminders/sync`

Synchronize a batch of reminders from the Android Room database to the cloud and update the family dashboard's `reminders_today` and `reminders_completed` counters.

- **Auth required**: No
- **Request Body (`ReminderSync`)**:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `user_id` | `string` | Yes | — | Elderly user ID |
| `reminders` | `ReminderItem[]` | No | `[]` | Array of reminder objects |

Each `ReminderItem`:

| Field | Type | Required | Default | Description |
|---|---|---|---|---|
| `id` | `string` | No | generated UUID | Reminder ID |
| `title` | `string` | Yes | — | Reminder title (e.g., `"BP Medicine"`) |
| `description` | `string` | No | `""` | Additional instructions |
| `type` | `string` | No | `"general"` | e.g., `"medicine"`, `"appointment"`, `"daily_task"` |
| `date_time` | `string` | No | `""` | Scheduled ISO timestamp or time string |
| `repeat_type` | `string` | No | `"none"` | e.g., `"none"`, `"daily"`, `"weekly"` |
| `is_completed` | `boolean` | No | `false` | Completion state |

- **Example Request**:

```bash
curl -X POST http://localhost:8000/api/reminders/sync \
  -H "Content-Type: application/json" \
  -d '{
    "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
    "reminders": [
      {
        "id": "rem-001",
        "title": "Morning BP Tablet",
        "description": "Take 1 tablet after breakfast",
        "type": "medicine",
        "date_time": "2026-11-30T08:00:00+05:30",
        "repeat_type": "daily",
        "is_completed": false
      }
    ]
  }'
```

- **Response (`200 OK`)**:

```json
{
  "status": "synced",
  "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "count": 1,
  "reminders": [
    {
      "id": "rem-001",
      "title": "Morning BP Tablet",
      "description": "Take 1 tablet after breakfast",
      "type": "medicine",
      "date_time": "2026-11-30T08:00:00+05:30",
      "repeat_type": "daily",
      "is_completed": false
    }
  ]
}
```

---

### GET `/api/reminders/{user_id}`

Retrieve all synchronized reminders for a given user.

- **Auth required**: No
- **Path Parameters**:
  - `user_id` (`string`, required): User ID.
- **Example Request**:

```bash
curl -X GET http://localhost:8000/api/reminders/b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f
```

- **Response (`200 OK`)**:

```json
{
  "user_id": "b7c4d3e2-4f90-4a1e-8c9a-1f3b2c4d5e6f",
  "count": 1,
  "reminders": [
    {
      "id": "rem-001",
      "title": "Morning BP Tablet",
      "description": "Take 1 tablet after breakfast",
      "type": "medicine",
      "date_time": "2026-11-30T08:00:00+05:30",
      "repeat_type": "daily",
      "is_completed": false
    }
  ]
}
```

---

### PUT `/api/reminders/{reminder_id}`

Partially update an existing reminder (e.g., mark it completed or update its scheduled time).

- **Auth required**: No
- **Path Parameters**:
  - `reminder_id` (`string`, required): Reminder ID.
- **Request Body (`ReminderUpdateRequest`)**: Any subset of `title`, `description`, `type`, `date_time`, `repeat_type`, `is_completed`.
- **Example Request**:

```bash
curl -X PUT http://localhost:8000/api/reminders/rem-001 \
  -H "Content-Type: application/json" \
  -d '{
    "is_completed": true
  }'
```

- **Response (`200 OK`)**:

```json
{
  "status": "updated",
  "reminder": {
    "id": "rem-001",
    "title": "Morning BP Tablet",
    "description": "Take 1 tablet after breakfast",
    "type": "medicine",
    "date_time": "2026-11-30T08:00:00+05:30",
    "repeat_type": "daily",
    "is_completed": true
  }
}
```

- **Error Responses**:
  - `400 Bad Request`: `{"detail": "No update fields provided"}`
  - `404 Not Found`: `{"detail": "Reminder <reminder_id> not found"}`

---

## Schema Reference

All Pydantic request/response models are defined in `backend/models/schemas.py` and router-local modules:

| Schema | Location | Used By |
|---|---|---|
| `UserCreate` | `models/schemas.py` | `POST /api/auth/register` |
| `UserResponse` | `models/schemas.py` | `POST /api/auth/register`, `GET /api/auth/me` |
| `UserLogin` | `models/schemas.py` | `POST /api/auth/login` |
| `TokenResponse` | `models/schemas.py` | `POST /api/auth/login` |
| `VoiceProcessRequest` | `models/schemas.py` | `POST /api/voice/process` |
| `VoiceProcessResponse` | `models/schemas.py` | `POST /api/voice/process`, `WS /api/voice/stream` |
| `VoiceResponseRequest` | `routers/voice.py` | `POST /api/voice/response` |
| `EmergencyAlert` | `models/schemas.py` | `POST /api/emergency/sos` |
| `EmergencyAlertResponse` | `models/schemas.py` | `POST /api/emergency/sos` |
| `EmergencyAcknowledge` | `models/schemas.py` | `PUT /api/emergency/acknowledge/{alert_id}` |
| `LocationUpdateRequest` | `routers/emergency.py` | `POST /api/emergency/location` |
| `FamilyDashboardResponse` | `models/schemas.py` | `GET /api/family/dashboard/{user_id}` |
| `FamilyConnectRequest` | `models/schemas.py` | `POST /api/family/connect` |
| `FamilyStatusUpdateRequest` | `routers/family.py` | `PUT /api/family/update-status` |
| `ReminderItem` | `models/schemas.py` | `POST /api/reminders/sync`, `GET /api/reminders/{user_id}` |
| `ReminderSync` | `models/schemas.py` | `POST /api/reminders/sync` |
| `ReminderUpdateRequest` | `routers/reminders.py` | `PUT /api/reminders/{reminder_id}` |
| `NotificationRequest` | `models/schemas.py` | Internal FCM notification payload |
