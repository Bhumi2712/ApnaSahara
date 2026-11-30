# ApnaSahara architecture

ApnaSahara is a repository containing three related prototypes: a native Android app, a FastAPI backend, and an independent static browser demo. They do not currently share all runtime state or features. In particular, the browser demo stores manual contacts/reminders locally, and the backend is not the browser demo's source of truth.

## Android app

- **Entry point:** `android/app/src/main/java/com/apnasahara/app/MainActivity.kt`; the application class creates notification channels.
- **UI:** Kotlin and Jetpack Compose. Navigation, screens, reusable UI components, and theme are under `ui/`.
- **State and domain:** screen ViewModels coordinate command processing, reminders, contacts, permissions, and UI state. Domain data classes are under `domain/model/`; this project does not currently contain the previously documented `domain/usecase` layer.
- **Voice:** Android `SpeechRecognizer` and `TextToSpeech`; the selected recognizer locale and TTS locale are handled separately. Recognition/command understanding should be demonstrated only for supported device locales and tested commands.
- **Actions:** contact resolution and number verification precede call/WhatsApp confirmation; WhatsApp opens a prefilled user-controlled handoff. Calls and SMS depend on Android runtime permissions/device support.
- **Reminders:** Room stores local reminders; `ReminderScheduler`, receivers, and `ReminderRingingService` provide Android alarm/notification behavior, including boot rescheduling. Background delivery must be verified on target Android versions and device settings.
- **SOS:** the SOS screen has a cancellable countdown. Voice-triggered SOS now requires explicit confirmation in the conversation flow. `SOSService` attempts backend and SMS delivery according to available permissions/configuration and reports confirmed delivery separately from an active SOS.
- **Networking:** Retrofit/OkHttp uses `BuildConfig.API_BASE_URL`, configurable via `APNASAHARA_API_BASE_URL`; emulator default is `http://10.0.2.2:8000/api/`. Release request/response body logging is disabled.
- **Local data:** Room/Preferences are device-local. Firebase Android dependencies are declared, but that alone does not establish a working Firebase auth/push integration.

## FastAPI backend

`backend/main.py` creates the FastAPI application, configures CORS from `CORS_ORIGINS`, registers routers, and provides `/health` and `/api/health`. Routes are under `backend/routers/`; configuration and adapters live under `backend/config/` and `backend/services/`.

- `/api/voice/process` classifies a transcript and returns a proposed action plus confirmation metadata. It does not itself place calls, send WhatsApp messages, or trigger Android SOS. The optional model call is an OpenAI-compatible Chat Completions request, not Gemini's native API.
- `/api/auth/*` implements a small backend JWT/password flow. Only `/api/auth/me` uses its JWT dependency. Family, reminder, and emergency routes do not currently authenticate/authorize resource ownership.
- `FirebaseService` uses Firestore/FCM when its Admin SDK initializes. Otherwise it falls back to process-local memory; that data is neither durable nor shared across replicas.
- SOS `contacts` are interpreted as FCM device tokens by the backend. The current Android client sends saved phone numbers, so real push delivery requires token registration and mapping that are not implemented here. `contacts_notified` now contains only contacts for which the Firebase SDK returns a successful message ID; this still does not prove a person received or read the alert.
- The backend's reminder update operation scans Firestore reminder documents or the memory fallback. It is separate from Android Room alarms.

## Browser demo

`web-demo/index.html`, `style.css`, and `app.js` implement a standalone, phone-sized browser demonstration. `assistant-core.js` classifies intent and extracts recipients, messages, and reminder date/time before contact lookup. `contact-matcher.js` and `confirmation.js` enforce conservative matching and explicit confirmation. `contact-store.js` seeds five demo contacts once without overwriting existing browser entries; it migrates the separate Mumma entry into older directories without restoring contacts the user deleted. The browser cannot access the phone's native address book. Calls show the saved number before confirmation and expose a `tel:` link only for user-configured numbers; otherwise they use an in-app demo screen. WhatsApp prepares an editable message preview, requires a configured international number and confirmation, and leaves Send to the user; contacts without numbers create a local conversation preview. SOS shows instructions and configured emergency dialer links, without claiming that an alert or location was sent.

`reminder-store.js` persists dated reminders in browser localStorage, blocks duplicate title/time entries, preserves old time-only records for review, and moves due entries to completed once. The UI supports voice/manual creation, edit, delete, clear, a next-reminder countdown, in-page notices, optional sound, and browser notifications. Due checks run only while the page executes; localStorage is not a background alarm service.

The Nginx image copies each browser module and installs `nginx.conf`, which proxies `/api/` to a Compose service named `backend`. The browser demo's contacts, conversation previews, and reminders remain local and are not synchronized with the backend. Its core demo flows therefore work without a backend account, but browser-to-backend persistence and Firebase persistence are not implemented or verified here. The backend reminder routes currently lack authentication/ownership checks, so wiring private browser data to them needs an identity and authorization design first.

## Docker topology

`docker-compose.yml` defines `backend` and `web-demo` on the default Compose network. The backend exposes port 8000, has a health check at `/health`, and the web container waits for it to become healthy. The web UI is exposed on port 3000; Nginx forwards API paths to `backend:8000`. Docker images use `.dockerignore` files to exclude credentials, local environments, caches, and tests. No persistent database volume is configured.

## Configuration and security boundaries

- `.env.example` documents development variables. `.env`, Firebase credentials, `google-services.json`, `local.properties`, signing keys, dumps, and generated output are excluded by `.gitignore`.
- Production backend mode requires a non-placeholder `SECRET_KEY` at least 32 characters long. `CORS_ORIGINS` must list exact deployed origins.
- Firebase Admin credentials must be provided to the backend through a secure runtime mount/workload identity; they are not part of the Docker image by default.
- The committed Firebase configuration template is illustrative, not deployable security rules. Admin SDK access bypasses Firestore client rules.
- Do not expose this backend to real user data until endpoint authentication, per-user authorization, rate limiting, persistent storage, and operational safeguards are in place.

## Runtime limitations

Device speech/TTS locale availability varies. Android alarms depend on notification/exact-alarm permissions and OEM background policies. Android SMS/call behavior requires real-device testing. Firebase, FCM and external model behavior require configured services. Docker images, Compose networking, and deployment are not considered verified until run in their target environment.
