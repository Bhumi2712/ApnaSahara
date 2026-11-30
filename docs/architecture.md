# ApnaSahara System Architecture

This document describes the end-to-end architecture of **ApnaSahara**, covering the mobile client, cloud backend, Firebase persistence/messaging layer, voice command pipeline, safety confirmation model, third-party integration tiers, emergency SOS workflow, database schemas, and security model.

---

## 1. System Overview

ApnaSahara follows a **three-tier hybrid architecture** designed to work reliably for elderly users even when internet connectivity is intermittent:

1. **Android Client (Kotlin + Jetpack Compose)**: Runs on-device speech recognition (`SpeechRecognizer`), text-to-speech (`TextToSpeech`), offline intent classification, safety confirmation prompts, native Android intent execution, alarm scheduling, and Room local persistence.
2. **FastAPI Backend (Python)**: Provides REST and WebSocket endpoints for advanced multilingual NLP/LLM fallback, JWT authentication, emergency alert coordination, reminder cloud synchronization, and Family Connect dashboard aggregation.
3. **Firebase Cloud Platform**: Stores cloud user profiles, emergency alerts, family care circles, and synced reminders in Cloud Firestore, and dispatches real-time push alerts via Firebase Cloud Messaging (FCM).

```
+------------------------------------------------------------------------------+
|                          ELDERLY USER DEVICE (Android)                       |
|                                                                              |
|  +-----------------------+    +----------------------+    +---------------+  |
|  | Jetpack Compose UI    |--->| VoiceCommandProcessor|--->| SafetyPipeline|  |
|  | (Home, SOS, Reminders)|    | (STT + Lang + Intent)|    | (Voice Confirm|  |
|  +-----------------------+    +----------------------+    +---------------+  |
|             |                            |                        |          |
|             v                            v                        v          |
|  +-----------------------+    +----------------------+    +---------------+  |
|  | Room Database (Local) |    | Retrofit / OkHttp    |    | ActionExecutor|  |
|  | - reminders           |    | - /api/voice/process |    | - CALL_PHONE  |  |
|  | - emergency_contacts  |    | - /api/emergency/sos |    | - WhatsApp    |  |
|  | - chat_messages       |    | - /api/reminders/sync|    | - App Launch  |  |
|  +-----------------------+    +----------------------+    +---------------+  |
+------------------------------------------|-----------------------------------+
                                           | HTTPS / WSS
                                           v
+------------------------------------------------------------------------------+
|                         FASTAPI BACKEND (Python 3.10+)                       |
|                                                                              |
|  +--------------+  +--------------+  +----------------+  +----------------+  |
|  | Auth Router  |  | Voice Router |  | Emergency Rtr  |  | Family/Rem Rtr |  |
|  | /api/auth/*  |  | /api/voice/* |  | /api/emergency |  | /api/family/*  |  |
|  +--------------+  +--------------+  +----------------+  +----------------+  |
|         |                 |                   |                   |          |
|         v                 v                   v                   v          |
|  +--------------+  +--------------+  +------------------------------------+  |
|  | AuthService  |  | AIService    |  | FirebaseService & NotificationSvc  |  |
|  | (JWT/bcrypt) |  | (NLP + LLM)  |  | (Firestore CRUD + FCM Dispatch)    |  |
|  +--------------+  +--------------+  +------------------------------------+  |
+------------------------------------------|-----------------------------------+
                                           | Firebase Admin SDK
                                           v
+------------------------------------------------------------------------------+
|                           FIREBASE CLOUD PLATFORM                            |
|                                                                              |
|  +------------------------+  +---------------------+  +-------------------+  |
|  | Cloud Firestore        |  | Firebase Cloud      |  | Firebase Auth     |  |
|  | - users                |  | Messaging (FCM)     |  | (Identity Layer)  |  |
|  | - emergency_alerts     |  | - SOS Alerts        |  +-------------------+  |
|  | - families             |  | - Family Updates    |                         |
|  | - reminders            |  +---------------------+                         |
|  +------------------------+                                                  |
+------------------------------------------------------------------------------+
                                           | Push Notifications
                                           v
+------------------------------------------------------------------------------+
|                       FAMILY CAREGIVER DEVICES / DASHBOARD                   |
|   Receives instant SOS alerts with GPS link, checks daily wellness & meds    |
+------------------------------------------------------------------------------+
```

---

## 2. Android MVVM + Clean Architecture Layers

The Android application (`com.apnasahara.app`) separates UI, domain rules, data sources, and device services into distinct layers:

### Layer Breakdown

| Layer | Package | Responsibilities |
|---|---|---|
| **Presentation (UI)** | `ui.screens`, `ui.components`, `ui.navigation`, `ui.theme` | Accessible Jetpack Compose screens (large typography, high-contrast colors, bilingual labels), bottom navigation, SOS countdown UI, and confirmation cards. |
| **ViewModel / State** | `ui.viewmodel` / state holders | Holds `StateFlow` UI state, orchestrates use cases/services, handles lifecycle-safe coroutines. |
| **Domain** | `domain.model`, `domain.usecase` | Pure Kotlin models (`VoiceCommand`, `UserIntent`, `Language`, `ActionProposal`, `ActionStatus`, `Reminder`, `EmergencyContact`, `FamilyMember`, `UserPreferences`, `ChatMessage`) and business use cases. |
| **Services** | `service.voice`, `service.intent`, `service.tts`, `service.sos`, `service.integration`, `service.notification` | Speech-to-text capture, on-device `IntentClassifier`, `VoiceCommandProcessor`, `TTSManager`, `SafetyPipeline`, `SOSForegroundService`, and native app/intent launchers. |
| **Data** | `data.local`, `data.remote`, `data.repository` | Room database (`ApnaSaharaDatabase`), DAOs, Retrofit `ApiService`, DataStore preferences, and repositories mediating local vs. remote sync. |
| **Receivers & Utils** | `receiver`, `util` | `ReminderBroadcastReceiver`, `BootReceiver` (reschedules alarms after reboot), `Constants`, and context extension helpers. |

### Dependency Flow

```
UI (Compose) ──▶ ViewModel ──▶ Domain / Services ──▶ Repositories ──▶ Room / Retrofit
```

UI components never talk directly to Room DAOs or Retrofit; they observe immutable state from ViewModels and emit user intents (mic tap, confirmation response, SOS press).

---

## 3. Voice Command Pipeline

ApnaSahara processes every spoken or typed input through a deterministic multi-stage pipeline before any device action occurs:

```
[Microphone / Text Input]
          │
          ▼
1. Speech-to-Text (Android SpeechRecognizer, hi-IN / en-IN)
          │
          ▼
2. Language Detection (Devanagari ratio vs ASCII vs mixed -> HINDI / ENGLISH / HINGLISH)
          │
          ▼
3. Intent Classification (On-device keyword/pattern scoring -> backend /api/voice/process fallback)
   Intents: MAKE_CALL | SEND_MESSAGE | OPEN_APP | SET_REMINDER |
            EMERGENCY_SOS | ASK_QUESTION | CONFIRM | DENY | REPEAT | CHANGE | CANCEL
          │
          ▼
4. Entity Extraction (Contact name, app alias, time/date, medicine name, message text)
          │
          ▼
5. Safety Pipeline Gate
   ├── Low-risk / non-destructive (e.g., ASK_QUESTION, REPEAT) -> Speak response
   └── Sensitive action (MAKE_CALL, SEND_MESSAGE, EMERGENCY_SOS, OPEN_APP, SET_REMINDER)
          │
          ▼
6. Voice Confirmation Prompt (TTS asks in user's language, e.g. "Kya aap Neha ko call karein?")
          │
     ┌────┴────────────────┐
     ▼                     ▼
  CONFIRM ("Haan/Yes")   DENY / CANCEL ("Nahi/Ruko")
     │                     │
     ▼                     ▼
  ActionExecutor         Abort & clear pending ActionProposal
  (Android Intent / SOS)
```

### Language Detection Heuristics

Both the Android processor and backend `AIService.detect_language` classify utterances into:
- **HINDI (`hi`)**: Devanagari character ratio `> 0.6` (e.g., `"नेहा को कॉल करो"`).
- **ENGLISH (`en`)**: Devanagari character ratio `< 0.1` with pure English keywords (e.g., `"Call Neha"`).
- **HINGLISH (`hinglish`)**: Romanized Hindi + English code-mixing (e.g., `"Neha ko call karo"`, `"Subah 8 baje dawai ki yaad dilao"`).

---

## 4. Safety Pipeline Description

Elderly users frequently experience accidental taps or misheard speech recognition. ApnaSahara enforces a **never-auto-execute** policy via `ActionProposal` and the Safety Pipeline:

1. **Proposal Creation**: Every classified sensitive command creates an `ActionProposal` with `status = ActionStatus.PENDING` and `requiresConfirmation = true`.
2. **Spoken Readback**: `TTSManager` reads back the exact target and parameters in plain Hindi or English (e.g., *"Kya main Neha ko call karoon?"*).
3. **Explicit Consent**: The microphone opens for a confirmation turn:
   - **Confirm (`CONFIRM`)**: `"haan"`, `"yes"`, `"theek"`, `"bilkul"`, `"ok"`, `"हाँ"` → Transitions `ActionStatus.PENDING` → `CONFIRMED` → executes action → `EXECUTED`.
   - **Deny (`DENY` / `CANCEL`)**: `"nahi"`, `"no"`, `"mat"`, `"ruko"`, `"cancel"`, `"नहीं"` → Transitions to `DENIED` and clears the pending proposal.
   - **Modify (`CHANGE`)**: Allows the user to correct the contact name, time, or message before confirming.
   - **Repeat (`REPEAT`)**: Re-speaks the confirmation prompt without altering state.
4. **Emergency Override Countdown**: For `EMERGENCY_SOS`, instead of blocking on a dialog, ApnaSahara triggers a **5-second audible/visual countdown** with a prominent **Cancel** option so accidental triggers can be aborted while genuine emergencies dispatch rapidly even if the user cannot speak again.

---

## 5. Third-Party Integration Tiers

Android security restrictions prevent silent third-party app control without Accessibility abuse. ApnaSahara uses four clean, policy-compliant integration tiers:

| Tier | Mechanism | Apps / Capabilities | User Experience |
|---|---|---|---|
| **Tier 1: Native Android Intents** | Direct system intents (`ACTION_CALL`, `ACTION_DIAL`, `ACTION_SENDTO`, `AlarmManager`) | Phone calls, SMS, local medicine/appointment alarms | Executes immediately after voice confirmation with full native OS reliability. |
| **Tier 2: Deep Links & Package Launch** | `PackageManager.getLaunchIntentForPackage` & `https://wa.me/` / `whatsapp://send` URIs | WhatsApp prefilled chat, YouTube, Camera, Gallery, Chrome, Google Maps, Settings | Opens the exact target screen or pre-fills recipient and message text. |
| **Tier 3: Android Share Sheet** | `Intent.ACTION_SEND` | Sharing health updates, photos, or location snippets to installed messaging apps | Hands structured content to the user's chosen app safely. |
| **Tier 4: Guided Voice Handoff** | Package launch + spoken TTS instruction | WhatsApp Send button tap, Facebook/Instagram browsing, third-party portals | Opens the app and speaks step-by-step guidance (e.g., *"WhatsApp khul gaya hai, ab Send button dabaiye"*) without scraping private accounts. |

---

## 6. Emergency SOS Flow

ApnaSahara provides both **one-tap SOS** (`SOSButton`) and **voice-activated SOS** (*"Madad karo!"*, *"Help!"*, *"Emergency!"*, *"Bachao!"*):

```
[SOS Triggered: Voice or One-Tap]
          │
          ▼
[5-Second Countdown + Vibration + Spoken Warning]
          │
     ┌────┴─────────────────────┐
     │ User taps Cancel /       │ Countdown completes
     │ says "Nahi / Cancel"     │
     ▼                          ▼
[Aborted Safely]      [Start SOSForegroundService]
                                │
          ┌─────────────────────┼─────────────────────┐
          ▼                     ▼                     ▼
  [Fetch GPS Location]  [Query EmergencyContactDao] [POST /api/emergency/sos]
          │                     │                     │
          │                     ▼                     ▼
          │             [Fallback SMS / Call     [Store in Firestore +
          │              if offline]              Dispatch FCM Push to Family
          │                                       with Google Maps URL]
          └─────────────────────┼─────────────────────┘
                                ▼
                    [Live Location Streaming]
                    POST /api/emergency/location
                                │
                                ▼
                    [Family Member Acknowledges]
                    PUT /api/emergency/acknowledge/{alert_id}
                    (Status: "active" -> "acknowledged")
```

### Offline Resilience
If the backend is unreachable during an emergency, the Android client still:
- Sounds the local alarm and activates `SOSForegroundService`.
- Sends fallback SMS messages (`SEND_SMS`) containing the last known GPS coordinates to priority contacts from Room (`emergency_contacts`).
- Initiates a call to the Priority #1 emergency contact if configured.

---

## 7. Database Schema

### A. Android Room Database (`apna_sahara_database`, Version 1)

Defined in `ApnaSaharaDatabase.kt`:

#### Table: `reminders` (`ReminderEntity`)
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `Long` | Primary Key (autoGenerate) | Unique local reminder ID |
| `title` | `String` | NOT NULL | Reminder title (e.g., `"BP Medicine"`) |
| `description` | `String` | NOT NULL | Dosage or appointment notes |
| `type` | `String` | NOT NULL | `MEDICINE`, `APPOINTMENT`, `DAILY_TASK`, `CUSTOM` |
| `dateTime` | `Long` | NOT NULL | Epoch milliseconds of scheduled trigger |
| `repeatType` | `String` | NOT NULL | `ONCE`, `DAILY`, `WEEKLY` |
| `isCompleted` | `Boolean` | Default `false` | Completion flag |
| `isActive` | `Boolean` | Default `true` | Active alarm status |
| `createdAt` | `Long` | NOT NULL | Creation epoch timestamp |

#### Table: `emergency_contacts` (`EmergencyContactEntity`)
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `Long` | Primary Key (autoGenerate) | Unique contact ID |
| `name` | `String` | NOT NULL | Contact display name |
| `phoneNumber` | `String` | NOT NULL | Dialable phone number |
| `relationship` | `String` | NOT NULL | e.g., `"Son"`, `"Daughter"`, `"Doctor"` |
| `priority` | `Int` | NOT NULL | Escalation priority (`1` = highest) |
| `isActive` | `Boolean` | Default `true` | Included in SOS broadcasts |

#### Table: `chat_messages` (`ChatMessageEntity`)
| Column | Type | Constraints | Description |
|---|---|---|---|
| `id` | `Long` | Primary Key (autoGenerate) | Message ID |
| `text` | `String` | NOT NULL | Transcript or assistant reply |
| `isUser` | `Boolean` | NOT NULL | `true` for user utterance, `false` for assistant |
| `timestamp` | `Long` | NOT NULL | Epoch timestamp |
| `language` | `String` | Default `"hi"` | `"hi"`, `"en"`, `"hinglish"` |

### B. Cloud Firestore Collections

Managed by `backend/services/firebase_service.py` (with automatic in-memory fallback when Firebase credentials are not configured):

| Collection | Document ID | Key Fields |
|---|---|---|
| `users` | `user_id` (UUID) | `id`, `email`, `name`, `phone`, `language`, `password_hash`, `created_at` |
| `emergency_alerts` | `alert_id` (UUID) | `alert_id`, `user_id`, `latitude`, `longitude`, `contacts`, `message`, `timestamp`, `status`, `acknowledged_by[]`, `location_history[]` |
| `families` | `user_id` | `user_id`, `user_name`, `last_active`, `reminders_today`, `reminders_completed`, `emergency_status`, `family_members[]` |
| `reminders` | `user_id` | `user_id`, `reminders[]` (`id`, `title`, `description`, `type`, `date_time`, `repeat_type`, `is_completed`) |

---

## 8. Security Model

| Control | Implementation |
|---|---|
| **Secret Management** | All API keys, JWT secrets, and Firebase credential paths are stored in `.env` and excluded via `.gitignore`. Only `.env.template` and `firebase-config-template.json` are committed. |
| **Password Hashing** | Passwords are hashed using `passlib` (`bcrypt`) before persistence; plaintext passwords are never stored or returned in API responses. |
| **JWT Authentication** | `AuthService` signs tokens with `HS256` and `SECRET_KEY` (24-hour default TTL) and validates Bearer tokens via FastAPI `OAuth2PasswordBearer`. |
| **Firestore Access Control** | Security rules restrict `users` and `reminders` documents to the owning `request.auth.uid`, and scope `families` and `emergency_alerts` updates to the owner and linked family members. |
| **Least-Privilege Android Permissions** | Dangerous permissions (`RECORD_AUDIO`, `ACCESS_FINE_LOCATION`, `CALL_PHONE`, `SEND_SMS`, `POST_NOTIFICATIONS`) are requested transparently during onboarding with clear Hindi/English explanations. |
| **Action Safety Pipeline** | Sensitive device actions cannot execute silently; voice readback and explicit confirmation protect elderly users from misrecognition or accidental taps. |
| **Service Account Isolation** | The Firebase Admin SDK `service-account.json` resides exclusively on the backend and is never packaged inside the Android APK. |
