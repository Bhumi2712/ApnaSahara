# ApnaSahara

**Aapki Awaaz, Aapka Sahara** — an accessibility-focused Android assistant and browser demonstration for voice-driven everyday tasks. The repository contains three separate parts: a native Android app, a FastAPI prototype backend, and a static browser demo. Features are not all connected to one shared production service; see [current limitations](#known-limitations).

## Project structure

```text
.
├── android/                 Kotlin + Jetpack Compose Android application
├── backend/                 FastAPI API, in-memory fallback, Firebase adapter
├── web-demo/                Static HTML/CSS/JavaScript browser demonstration
├── docs/                    Architecture, API, tests and demo notes
├── firebase/                Credential/configuration template only
├── .env.example             Safe development environment template
├── docker-compose.yml       Local backend and web-demo containers
└── .github/workflows/       Android debug APK workflow
```

## Current capabilities

- **Android:** Kotlin, Jetpack Compose, MVVM-style ViewModels, Room, DataStore, Android `SpeechRecognizer`/TextToSpeech, contact matching, call handoff, WhatsApp Click-to-Chat handoff, reminders/alarms, and SOS flow.
- **Browser demo:** static HTML/CSS/JavaScript with browser speech APIs where supported, a persistent local demo contact directory, confirmed call/WhatsApp handoffs, a local conversation preview when a contact has no configured number, and persistent browser reminders. SOS shows instructions and user-configured emergency dialer links; it does not send an alert or location.
- **Backend:** FastAPI routes for voice processing, registration/login, family records, reminders, and emergency alerts. Firebase Admin is optional; without it, the service uses process-local in-memory data. The optional language-model client currently expects an OpenAI-compatible Chat Completions API format; Gemini's native API is not implemented.

The Android app's core reminders are local. WhatsApp messages are never sent automatically. The web demo's contacts are not the device address book, and its contacts, conversation previews, and reminders stay in that browser's local storage. Android language choices request speech/TTS locales; command understanding is strongest in Hindi, Hinglish, and English, and is not a claim of complete support for every listed locale.

## Technology stack

| Part | Technologies |
| --- | --- |
| Android | Kotlin, Android Gradle Plugin, Gradle, Jetpack Compose, Room, DataStore, Retrofit/OkHttp, Android speech/TTS, Firebase Android SDK dependencies |
| Backend | Python 3.11 container, FastAPI, Pydantic Settings, Uvicorn, Firebase Admin SDK, HTTPX, JWT/password hashing libraries |
| Web demo | HTML, CSS, browser JavaScript and Web Speech/Notification APIs; no package manager dependencies |
| Local orchestration | Docker Compose, Nginx, Docker |

## Run the browser demo without Docker

The quickest local preview is to serve the static directory:

```powershell
cd web-demo
node serve.cjs
```

Open `http://localhost:3000`; stop the server with Ctrl+C. This uses Node's built-in HTTP server and adds no package dependency. The contact panel starts with five explicitly marked demo contacts, including separate `Mama (Demo)` and `Mumma (Demo)` records; you can edit or delete them and add your own local entries. Hindi, Hinglish, and English text commands are parsed locally. Browser speech recognition uses the selected Hindi or English locale (saved for later visits); browser engines may not recognize mixed-language speech reliably in one utterance. The assistant reply voice follows the detected command language where speech synthesis supports it. A configured call number is shown before confirmation, then a `tel:` link opens the phone dialer; no call is claimed or placed by ApnaSahara itself. WhatsApp handoff requires a user-entered number with its `+` country code, confirmation, an editable message preview, and a user click to open the `wa.me` link. You must press Send in WhatsApp. Without a number, only an in-browser demo preview is stored. Reminder voice commands ask for missing title/date/time details; manual reminders use the browser date/time picker. Grant notification permission to receive notices while the page is running.

Browser reminders and notifications cannot run after the browser/page is closed or suspended. They are not Android alarms or a background push service. Legacy browser reminders that stored only a time are retained and shown for date/time review instead of guessing a schedule.

## Run backend and web demo with Docker

Requirements: Docker Engine/Desktop with the Compose plugin.

```powershell
Copy-Item .env.example .env
# Set a unique local SECRET_KEY before using authentication endpoints.
docker compose config
docker compose up --build
```

Open the demo at `http://localhost:3000`; backend docs are at `http://localhost:8000/docs`, health is `http://localhost:8000/health`. Nginx proxies `/api/` requests to the Compose service named `backend`. The current browser demo primarily uses local browser state and does not synchronize its contacts/reminders with the backend. Compose waits for backend health before starting the web container.

To stop the containers, run `docker compose down`. No database volume is configured: in-memory backend data is lost when its process/container restarts. Configure and mount Firebase credentials separately if persistent Firestore/FCM integration is needed. Never put a service-account JSON in the repository.

### Environment variables

Copy `.env.example` to `.env`; `.env` is ignored by Git. Values below are development placeholders, not credentials.

| Variable | Use |
| --- | --- |
| `APP_ENV` | Use `development` locally; production mode requires a unique `SECRET_KEY` of at least 32 characters. |
| `SECRET_KEY` | Signs backend JWTs. Supply a private random value through the host's secret manager in production. |
| `CORS_ORIGINS` | Comma-separated exact browser origins, including scheme and port. Replace local origins with deployed HTTPS origins. |
| `BACKEND_HOST`, `BACKEND_PORT` | Uvicorn bind address and port. Compose sets these for the container. |
| `FIREBASE_PROJECT_ID` | Optional Firebase project ID. |
| `FIREBASE_CREDENTIALS_PATH` | Optional path visible inside the backend container to a mounted Firebase Admin service-account file. |
| `LLM_API_KEY`, `LLM_API_URL`, `LLM_MODEL` | Optional OpenAI-compatible chat endpoint configuration. Do not use a Gemini native endpoint with the current request format. |

For Android, set `APNASAHARA_API_BASE_URL` as a Gradle project property or environment variable. The emulator default is `http://10.0.2.2:8000/api/`; use the backend's reachable HTTPS URL for a physical device or deployment. Keep the trailing slash. Local HTTP exceptions are limited to loopback/emulator addresses in Android network security configuration.

## Backend local setup

Requirements: Python 3.11+ and pip. No Python package installation was performed as part of repository preparation.

```powershell
cd backend
Copy-Item ..\.env.example .env
python -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
uvicorn main:app --reload --host 127.0.0.1 --port 8000
```

The backend loads `.env` from its working directory. Set a non-placeholder development `SECRET_KEY` in `backend/.env` before testing authentication. `.env` files are ignored by Git.

## Android setup and build

Requirements: Android SDK Platform 34, Build Tools 34.0.0, JDK 17, and a genuine Firebase Android configuration for package `com.apnasahara.app.debug` when using the configured Google Services Gradle plugin. Android Studio is optional if the SDK and JDK are installed separately.

1. Open `android/` in Android Studio or use the Gradle wrapper.
2. Place the genuine Firebase Console file at `android/app/google-services.json` for local builds. It is ignored and must not be committed. The GitHub Actions workflow instead requires repository secret `ANDROID_GOOGLE_SERVICES_JSON_BASE64`.
3. Build from the repository root:

   ```powershell
   .\android\gradlew.bat -p android assembleDebug
   ```

   Or from `android/`: `.\gradlew.bat assembleDebug`.
4. For another backend URL, pass `-PAPNASAHARA_API_BASE_URL=https://your-backend.example/api/` (must end in `/`).

Expected debug APK: `android/app/build/outputs/apk/debug/app-debug.apk`. Debug uses application ID `com.apnasahara.app.debug`; release uses `com.apnasahara.app`. The committed GitHub Actions workflow builds only the debug APK and uploads it as an Actions artifact; it does not publish a release.

## API endpoints

Interactive OpenAPI docs are available at `/docs` while the backend runs. See [docs/api.md](docs/api.md) for routes and payload notes. The Android API client uses `/api/` as its base path. The API currently has no authentication enforcement on family, reminder, or SOS resource routes; do not expose it as a production service with real personal data until authorization and ownership checks are implemented.

## Tests and validation

```powershell
node --check web-demo/app.js
node --check web-demo/assistant-core.js
node --check web-demo/contact-matcher.js
node --check web-demo/contact-store.js
node --check web-demo/confirmation.js
node --check web-demo/reminder-store.js
node --check web-demo/serve.cjs
node --test web-demo/tests/*.test.cjs

cd backend
python -m pytest tests/ -v

cd ..
.\android\gradlew.bat -p android testDebugUnitTest
docker compose config
```

Android build/tests require the Android SDK. Backend tests require the project Python dependencies. Docker validation requires Docker Compose. These commands describe checks to run; results are not implied by this README.

## Demo and screenshots

- Demo flow: [docs/demo-script.md](docs/demo-script.md). Confirm each Android capability on the actual device before presenting it.
- Screenshots/video: **Not yet added.** Add real captures after recording; do not present the browser SOS instructions as a delivered alert.

## Known limitations and deployment

- There is no verified public deployment URL in this repository.
- Docker images/Compose were not runtime-tested in the current environment.
- Backend memory fallback is ephemeral. Firebase configuration is optional for startup, not optional for persistent cloud data or real FCM delivery.
- SOS backend accepts contact strings as notification tokens; the Android client currently supplies saved phone numbers. A real push deployment needs device-token registration and mapping. SMS delivery depends on Android permissions/carrier/device and must be confirmed on a device.
- Backend JWT is not a substitute for route authorization; several data routes currently accept caller-supplied user IDs without ownership checks.
- The browser demo is a prototype. Reminders require the page to be running; notification permission controls system notifications, while in-page status also updates. Demo contact numbers are blank unless the user configures them.
- Android runtime behavior, Android-specific tests, and device permissions need device/emulator validation.
- Repository has no `LICENSE` file despite previous README text; add one only after the project owner confirms licensing.

## Contributing

Contributions are welcome. Please keep credentials, `.env`, `android/local.properties`, Firebase configuration, keystores, and generated artifacts out of commits. Run the relevant tests and describe checks actually performed in pull requests.
