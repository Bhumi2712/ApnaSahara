# ApnaSahara Test Cases

Manual QA checklist for intended platform behavior. These cases are not a record of tests already executed. Automated coverage is limited to the test files present in `android/app/src/test/`, `backend/tests/`, and `web-demo/tests/`; device/network outcomes require a real test environment.

---

## Test Summary

| Category | Test IDs | Count |
|---|---|---|
| Multilingual Voice Commands | `TC-V01` – `TC-V08` | 8 |
| Safety Pipeline (Confirm / Deny / Change) | `TC-S01` – `TC-S04` | 4 |
| Third-Party App Integrations | `TC-I01` – `TC-I04` | 4 |
| Emergency SOS & Family Connect | `TC-E01` – `TC-E05` | 5 |
| Medicine & Appointment Reminders | `TC-R01` – `TC-R04` | 4 |
| Error Handling & Offline Resilience | `TC-X01` – `TC-X04` | 4 |
| **Total** | | **29** |

---

## 1. Multilingual Voice Commands (Hindi / English / Hinglish)

### `TC-V01`: Hindi Call Command (Devanagari)
- **Input**: `"नेहा को कॉल करो"`
- **Preconditions**: Contact `"Neha"` exists; `RECORD_AUDIO` granted.
- **Expected Result**:
  - Detected language: `HINDI` (`"hi"`).
  - Classified intent: `MAKE_CALL`.
  - Extracted entities: `{"name": "Neha"}` (or `"नेहा"`).
  - `requiresConfirmation = true`.
  - TTS asks confirmation in Hindi before initiating call.

### `TC-V02`: English Call Command
- **Input**: `"Call Rahul"`
- **Preconditions**: Contact `"Rahul"` exists.
- **Expected Result**:
  - Detected language: `ENGLISH` (`"en"`).
  - Classified intent: `MAKE_CALL`.
  - Extracted entities: `{"name": "Rahul"}`.
  - TTS asks confirmation in English: `"Okay, calling Rahul now."` / confirmation prompt.

### `TC-V03`: Hinglish Call Command (Code-Mixed)
- **Input**: `"Betay ko phone karo"`
- **Preconditions**: Microphone active.
- **Expected Result**:
  - Detected language: `HINGLISH` or `ENGLISH` (ASCII Hindi words).
  - Classified intent: `MAKE_CALL`.
  - Extracted target entity: `"Betay"`.
  - Prompts user for confirmation before dialing.

### `TC-V04`: Hinglish WhatsApp / SMS Message Command
- **Input**: `"Neha ko WhatsApp message bhejo ki main ghar pahunch gayi"`
- **Preconditions**: WhatsApp installed or SMS fallback available.
- **Expected Result**:
  - Classified intent: `SEND_MESSAGE`.
  - Extracted recipient: `"Neha"`.
  - `requiresConfirmation = true`.
  - Confirms recipient and message before opening WhatsApp/SMS intent.

### `TC-V05`: Hindi Medicine Reminder Command
- **Input**: `"सुबह 8 बजे दवाई की याद दिलाओ"`
- **Preconditions**: Reminder service initialized.
- **Expected Result**:
  - Detected language: `HINDI` (`"hi"`).
  - Classified intent: `SET_REMINDER`.
  - Extracted `time` (`"8 बजे"`).
  - Creates a `MEDICINE` reminder and announces confirmation in Hindi.

### `TC-V06`: Hinglish Medicine Reminder with Medicine Name
- **Input**: `"Subah 8 baje dawai BP ki yaad dilao"`
- **Preconditions**: Backend or on-device NLP active.
- **Expected Result**:
  - Classified intent: `SET_REMINDER`.
  - Extracted entities include `time = "8 baje"`, `medicine = "bp"`, `detail = "bp"`.
  - Action payload `type = "set_reminder"` returned.

### `TC-V07`: Open App Command (Hindi & English)
- **Input**: `"YouTube kholo"` / `"Open Camera"`
- **Preconditions**: Target app installed on device.
- **Expected Result**:
  - Classified intent: `OPEN_APP`.
  - Extracted `app = "YouTube"` / `"Camera"`.
  - Opens app via package launch intent (after confirmation if enabled).

### `TC-V08`: General Knowledge / Fallback Question
- **Input**: `"Aaj ka mausam kaisa hai?"`
- **Preconditions**: Network available and `LLM_API_KEY` configured (or offline fallback).
- **Expected Result**:
  - Classified intent: `ASK_QUESTION` / `GENERAL`.
  - If LLM configured, `POST /api/voice/process` calls `ai_service.call_llm` and returns a helpful response; otherwise returns polite prompt to repeat/ask another way.

---

## 2. Safety Pipeline (Confirm / Deny / Repeat / Change)

### `TC-S01`: Confirm Pending Action (`"Haan"` / `"Yes"`)
- **Preconditions**: `ActionProposal(intent=MAKE_CALL, status=PENDING)` is active after `"Neha ko call karo"`.
- **Input**: `"Haan"` (or `"हाँ"`, `"Yes"`, `"Theek hai"`, `"Bilkul"`).
- **Expected Result**:
  - Intent classified as `CONFIRM`.
  - Proposal transitions `PENDING` → `CONFIRMED` → `EXECUTED`.
  - After matching a unique contact and explicit confirmation, `HomeViewModel.executeAction` opens the phone call/dialer flow.

### `TC-S02`: Deny Pending Action (`"Nahi"` / `"Cancel"`)
- **Preconditions**: `ActionProposal(intent=SEND_MESSAGE, status=PENDING)` is active.
- **Input**: `"Nahi"` (or `"नहीं"`, `"No"`, `"Ruko"`, `"Cancel"`).
- **Expected Result**:
  - Intent classified as `DENY` or `CANCEL`.
  - Proposal transitions to `DENIED` and is cleared.
  - No message or call is sent; TTS confirms cancellation (*"ठीक है, रद्द कर दिया।"*).

### `TC-S03`: Repeat Prompt (`"Dobara"` / `"Repeat"`)
- **Preconditions**: Pending confirmation prompt was just spoken.
- **Input**: `"Dobara bolo"` / `"Repeat"`.
- **Expected Result**:
  - Intent classified as `REPEAT`.
  - Pending `ActionProposal` remains `PENDING`.
  - TTS repeats the confirmation question clearly.

### `TC-S04`: Change Parameter Mid-Confirmation (`"Change"`)
- **Preconditions**: Pending `MAKE_CALL` proposal for `"Neha"`.
- **Input**: `"Change"` / `"Neha nahi, Rahul"`.
- **Expected Result**:
  - Intent classified as `CHANGE` (or updated target).
  - Previous proposal is replaced/updated without dialing `"Neha"`.

---

## 3. Third-Party App Integrations

### `TC-I01`: Native Phone Call Execution
- **Preconditions**: `CALL_PHONE` permission granted; contact `"Neha"` has phone `+919876543210`.
- **Steps**: Trigger call command → Confirm with `"Haan"`.
- **Expected Result**: Android `Intent.ACTION_CALL` (or `ACTION_DIAL` fallback if `CALL_PHONE` denied) launches with `tel:+919876543210`.

### `TC-I02`: WhatsApp Prefilled Message + Guided Handoff
- **Preconditions**: WhatsApp (`com.whatsapp`) installed.
- **Steps**: Say `"Neha ko WhatsApp bhejo ki main aa rahi hoon"` → Confirm.
- **Expected Result**:
  - Launches WhatsApp via deep link (`https://wa.me/...` or `ACTION_SEND`) with prefilled text.
  - TTS instructs user aloud: *"WhatsApp khul gaya hai, ab Send button dabaiye."*
  - Does NOT attempt unauthorized accessibility clicking.

### `TC-I03`: App Launch When Package Is Missing
- **Preconditions**: Target app (e.g., WhatsApp) is NOT installed on emulator/device.
- **Steps**: Tap Quick Action "Open WhatsApp" or say `"WhatsApp kholo"`.
- **Expected Result**: App does not crash; displays friendly toast/TTS message (`"WhatsApp is not installed on this phone"`).

### `TC-I04`: Guided Handoff for Restricted Social Apps
- **Preconditions**: User says `"Facebook kholo"`.
- **Steps**: Confirm launch.
- **Expected Result**: Opens Facebook app via launch intent if installed without attempting to read private feed/messages or post automatically.

---

## 4. Emergency SOS & Family Connect

### `TC-E01`: Voice-Activated Emergency SOS (`"Madad karo!"`)
- **Input**: `"Madad karo!"` / `"Emergency!"` / `"बचाओ"`
- **Preconditions**: At least one active emergency contact saved.
- **Expected Result**:
  - Intent classified as `EMERGENCY_SOS` with high confidence.
  - Shows a spoken SOS confirmation prompt and does not send SMS/API requests before the user explicitly confirms. After confirmation, the voice flow starts SOS directly; it is distinct from the SOS screen's button countdown.

### `TC-E02`: Cancel SOS Within 5-Second Countdown
- **Preconditions**: SOS countdown at 3 seconds remaining.
- **Steps**: Tap **Cancel SOS** button (or say `"Cancel"` / `"Nahi"`).
- **Expected Result**:
  - Countdown stops immediately.
  - No `POST /api/emergency/sos` request or SMS alert is sent.
  - Family dashboard status remains `"safe"`.

### `TC-E03`: Complete SOS Dispatch & GPS Link Generation
- **Preconditions**: SOS countdown reaches `0`; device location `(28.6139, 77.2090)`.
- **Expected Result**:
  - `SOSForegroundService` starts.
  - If backend is reachable, `POST /api/emergency/sos` returns an alert record. This confirms backend acceptance only, not family delivery.
  - Family dashboard `emergency_status` becomes `"sos"`.
  - The backend notification body includes a map link when a valid location is supplied. FCM delivery requires Firebase Admin configuration and valid registered device tokens.

### `TC-E04`: Family Caregiver Acknowledges SOS Alert
- **Preconditions**: Active `alert_id` exists (`status = "active"`).
- **Steps**: Family member calls `PUT /api/emergency/acknowledge/{alert_id}` with `acknowledger_id` and `acknowledger_name`.
- **Expected Result**:
  - Returns `200 OK` with `status = "acknowledged"` and `acknowledged_by` populated.
  - `GET /api/family/dashboard/{user_id}` reflects `emergency_status = "acknowledged"`.

### `TC-E05`: Live Location Streaming & Family Connection
- **Steps**:
  1. Connect family member via `POST /api/family/connect`.
  2. Stream updated coordinates via `POST /api/emergency/location`.
  3. Fetch alerts via `GET /api/family/alerts/{family_id}`.
- **Expected Result**:
  - Caregiver appears in `family_members`.
  - `location_history` appends new `(latitude, longitude, timestamp)` entries.
  - Alerts endpoint returns all active/acknowledged alerts for the care circle.

---

## 5. Medicine & Appointment Reminders

### `TC-R01`: Create & Persist Reminder Offline in Room
- **Steps**: Add `"Morning BP Tablet"` (`MEDICINE`, `08:00 AM`, `DAILY`) on Reminders screen.
- **Expected Result**:
  - Inserted into Room `reminders` table via `ReminderDao.insert`.
  - Appears immediately in `getUpcomingReminders` / `getActiveReminders` Flow.
  - Survives app restart.

### `TC-R02`: Alarm Broadcast & Spoken TTS Announcement
- **Preconditions**: Reminder alarm fires via `ReminderBroadcastReceiver`.
- **Expected Result**:
  - High-priority notification displays on `CHANNEL_REMINDERS` (`ApnaSaharaApp`).
  - TTS speaks reminder title aloud in user's preferred language.

### `TC-R03`: Alarm Rescheduling After Device Reboot
- **Preconditions**: Active future reminders exist in Room DB.
- **Steps**: Reboot device (`ACTION_BOOT_COMPLETED` delivered to `BootReceiver`).
- **Expected Result**: `BootReceiver` reads active reminders from Room and re-registers exact alarms.

### `TC-R04`: Cloud Reminder Sync & Partial Update
- **Steps**:
  1. `POST /api/reminders/sync` with 2 reminders (1 completed, 1 pending).
  2. `GET /api/family/dashboard/{user_id}`.
  3. `PUT /api/reminders/{reminder_id}` with `{"is_completed": true}`.
- **Expected Result**:
  - Sync returns `count = 2`.
  - Family dashboard reports `reminders_today = 2`, `reminders_completed = 1`.
  - `PUT` updates `is_completed` to `true`.

---

## 6. Error Handling & Offline Resilience

### `TC-X01`: Empty or Unintelligible Speech Input
- **Input**: `""` or `"asdfghjkl 12345"`
- **Expected Result**:
  - On-device `VoiceCommandProcessor` returns `ASK_QUESTION` / unknown fallback with low confidence (`<= 0.3f`), never crashing or triggering an action.
  - WebSocket `/api/voice/stream` returns `{"error": "Empty transcript"}` for blank input.

### `TC-X02`: Microphone Permission Denied
- **Preconditions**: User denies `RECORD_AUDIO` during `PermissionSetupDestination`.
- **Expected Result**:
  - Permission row stays `"Pending"`.
  - Tapping Mic prompts politely to grant microphone permission without throwing `SecurityException`.

### `TC-X03`: Backend Offline / Network Timeout During Voice & SOS
- **Preconditions**: Backend server stopped or airplane mode enabled.
- **Expected Result**:
  - Local `IntentClassifier` and Room database handle calls, reminders, and SOS countdown normally.
  - SOS still attempts permitted SMS to saved contacts and reports when no delivery is confirmed. The current service does not automatically dial the priority contact.

### `TC-X04`: Invalid Auth Token & Non-Existent Resource Errors
- **Steps**:
  1. Call `GET /api/auth/me` without header or with tampered JWT.
  2. Call `GET /api/emergency/status/non-existent-id`.
  3. Call `PUT /api/reminders/rem-001` with empty JSON `{}`.
- **Expected Result**:
  - `GET /api/auth/me` returns `401 Unauthorized`.
  - `GET /api/emergency/status/...` returns `404 Not Found`.
  - `PUT /api/reminders/...` returns `400 Bad Request` (`"No update fields provided"`).
