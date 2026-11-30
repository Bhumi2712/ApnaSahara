# ApnaSahara — 5-Minute Hackathon Demo Script

**Tagline**: *Aapki Awaaz, Aapka Sahara* (Your Voice, Your Support)  
**Total Duration**: 5:00 minutes (4:15 live presentation + 0:45 Q&A buffer)  
**Target Audience**: Hackathon judges, healthcare/accessibility mentors, and engineering reviewers.

---

## Pre-Demo Checklist (T-10 Minutes)

- [ ] Backend running locally (`uvicorn main:app --host 0.0.0.0 --port 8000`) and `/health` returns `"status": "healthy"`
- [ ] Android device/emulator connected, screen mirrored (scrcpy / Vysor), volume at **80%+** so judges hear Hindi/English TTS clearly
- [ ] Test contacts pre-loaded in `emergency_contacts`: **Neha** (Daughter), **Rahul** (Son)
- [ ] Sample medicine reminder pre-loaded: *"Morning BP Tablet — 08:00 AM"*
- [ ] Swagger UI open in a browser tab (`http://localhost:8000/docs`) + Family Dashboard JSON endpoint ready
- [ ] **Backup Plan Ready**: Pre-recorded 90-second screen capture video + `curl` demo terminal tab open in case of Wi-Fi/mic hiccups

---

## Minute-by-Minute Script

### [0:00 – 0:45] The Hook & Problem Statement (45s)

**Screen**: Title slide / ApnaSahara Splash & Home Screen on mirrored phone.

**Talking Points**:
> "Namaste judges! Meet Kamla Devi — my grandmother, and one of **300 million+ elderly Indians** who own a smartphone but struggle to use it every day.
>
> Imagine wanting to call your daughter, remember your 8 AM blood pressure pill, or send a WhatsApp message — but every screen is in tiny English text, buried behind 5 menus, and one wrong tap opens an ad or dials a stranger.
>
> That's why we built **ApnaSahara — *Aapki Awaaz, Aapka Sahara***: a multilingual, voice-first AI companion in **Hindi, English, and Hinglish**, built with a strict **Voice Safety Pipeline** so the phone *never* acts without asking first."

---

### [0:45 – 1:45] Demo 1: Hinglish Voice Call + Safety Confirmation Pipeline (60s)

**Screen**: ApnaSahara **Home Screen** (big circular Mic button, large bilingual cards).

**Actions & Talking Points**:
1. **Tap the large Mic button**.
   > "Notice the UI: giant high-contrast buttons, bilingual Hindi + English labels, zero clutter."
2. **Speak clearly**: *"Neha ko call karo"*
   - Point out automatic Hinglish detection (`HINGLISH` / `MAKE_CALL`, entity `name = "Neha"`).
   - **Wait for TTS readback**: *"Kya aap Neha ko call karna chahti hain?"*
   > "Watch what happens here — **this is our Safety Pipeline**. For elderly users, accidental voice triggers are dangerous. ApnaSahara *never* auto-dials. It reads back the proposed action and waits for explicit voice confirmation."
3. **Demonstrate Deny first** (optional if fast, or confirm directly):
   - Say *"Nahi"* → App cancels cleanly: *"Theek hai, radd kar diya."*
   - Or say *"Haan"* → App opens the phone dialer / places the call to Neha!
   > "One 'Haan' and the native Android call intent fires immediately."

---

### [1:45 – 2:35] Demo 2: Medicine Reminder + Guided App Handoff (50s)

**Screen**: Home Screen → Reminders Screen.

**Actions & Talking Points**:
1. **Tap Mic and speak**: *"Subah 8 baje dawai BP ki yaad dilao"*
   - App classifies `SET_REMINDER`, extracts `time = "8 baje"`, `medicine = "bp"`.
   - Confirm → Reminder appears in the **Reminders** tab and persists offline in **Room DB** (`reminders` table), while syncing to `/api/reminders/sync`.
   > "Even without internet, Android `AlarmManager` + `BootReceiver` guarantees the phone speaks her medicine reminder aloud at 8 AM — and survives phone reboots."
2. **Show Guided Handoff (WhatsApp / YouTube)**:
   - Speak *"YouTube kholo"* (or tap Quick Action **Open WhatsApp**).
   > "Instead of fragile screen-scraping or violating privacy, we use a 4-tier Android integration model: native intents, deep links, Share Sheet, and **guided voice handoff** — opening WhatsApp pre-filled and telling Dadi aloud: *'Ab neela Send button dabaiye'*."

---

### [2:35 – 3:35] Demo 3: Emergency SOS & Family Connect Dashboard (60s)

**Screen**: Home Screen / SOS Tab + Browser showing `/api/family/dashboard/{user_id}` or `/api/family/alerts/{family_id}`.

**Actions & Talking Points**:
1. **Trigger SOS** — Either tap the red **SOS** button or say *"Madad karo!"*
   > "In an emergency, Dadi shouldn't have to unlock menus. One tap on the persistent red SOS button — or simply saying *'Madad karo!'* — starts a **5-second countdown** with vibration and a big Cancel button in case of an accidental press."
2. **Let countdown finish** (or show the active SOS alert):
   - `SOSForegroundService` captures GPS coordinates and sends `POST /api/emergency/sos`.
   - Switch briefly to the terminal / Swagger / Family Dashboard view and refresh `GET /api/family/dashboard/{user_id}` and `GET /api/family/alerts/{family_id}`:
   > "Instantly, her family receives an FCM push notification with a live **Google Maps link**, `emergency_status` flips to `sos`, and the backend logs continuous GPS updates via `/api/emergency/location`. Once her son Rahul taps Acknowledge (`PUT /api/emergency/acknowledge/{alert_id}`), everyone in the care circle sees it's handled."

---

### [3:35 – 4:15] Architecture & Closing Impact (40s)

**Screen**: Architecture summary slide or `docs/architecture.md` diagram.

**Talking Points**:
> "Under the hood, ApnaSahara combines:
> - **Kotlin + Jetpack Compose** (MVVM + Room offline storage + on-device STT/TTS)
> - **FastAPI + Gemini Pro fallback** for Hindi/English/Hinglish NLP & WebSocket voice streaming
> - **Firebase Auth, Firestore & FCM** for real-time family peace of mind
> - **Unit & API test suites** covering multilingual voice classification, safety confirmation, and SOS flows.
>
> With ApnaSahara, 300 million seniors don't have to learn technology — technology finally speaks to them. Thank you! We're ready for questions."

---

## Contingency & Backup Plan

| Failure Mode | Immediate Fallback Action |
|---|---|
| **Venue Wi-Fi drops / Backend unreachable** | Point out offline-first design! On-device `IntentClassifier`, Room reminders, native phone call/SMS intents, and local SOS alarm all work **100% offline**. Switch terminal to local `localhost:8000` (runs in-memory without Firebase network). |
| **Ambient noise breaks live SpeechRecognizer** | Use the **Voice Input text box / quick command simulator** or send pre-written Hindi/Hinglish payloads directly via Swagger UI (`http://localhost:8000/docs` → `POST /api/voice/process`) to demonstrate live NLP + TTS output. |
| **Emulator audio / TTS muted on projector** | Show the **Chat Bubble transcript** on screen alongside the live TTS text, and narrate the spoken confirmation prompt. |
| **Device/Emulator freezes** | Play the pre-recorded 90-second backup video stored locally on the presenter laptop while explaining each layer live. |
| **Firebase credentials missing on demo machine** | No blocker — `FirebaseService` automatically falls back to in-memory storage and simulated FCM logging so all API endpoints return `200 OK` cleanly. |
