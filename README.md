# ApnaSahara 🏠 - Aapki Awaaz, Aapka Sahara

[![Build Status](https://img.shields.io/badge/build-passing-brightgreen)]()
[![API Level](https://img.shields.io/badge/API-26%2B-blue)]()
[![License](https://img.shields.io/badge/license-MIT-green)]()
[![Language](https://img.shields.io/badge/language-Kotlin-purple)]()
[![Backend](https://img.shields.io/badge/backend-FastAPI-teal)]()
[![Firebase](https://img.shields.io/badge/firebase-enabled-orange)]()

---

## Vision

**ApnaSahara** is an AI-powered, multilingual, voice-first smartphone companion designed for elderly people in India. It transforms a complex smartphone into a simple, voice-driven assistant that speaks their language and understands their needs.

> *"Technology should adapt to people, not the other way around."*

---

## Problem

**300 million+ elderly Indians struggle with smartphones every day.**

- Complex user interfaces with tiny buttons and small text
- English-only interfaces alienate non-English speakers
- Multi-step processes (calling, messaging, setting reminders) are overwhelming
- No dedicated safety mechanisms for emergencies
- Family members worry about their elderly loved ones but lack real-time visibility
- Digital literacy gaps prevent adoption of essential services

The result: a generation that is excluded from the digital revolution despite owning smartphones.

---

## Solution

ApnaSahara is a **voice-first assistant** that works in **Hindi, English, and Hinglish** with a robust **safety pipeline** that ensures no sensitive action is ever performed without explicit voice confirmation from the user.

Instead of navigating menus and tapping tiny buttons, users simply speak:

- *"Neha ko call karo"* → Calls Neha
- *"Subah 8 baje dawai ki yaad dilao"* → Sets a medicine reminder for 8 AM
- *"Madad karo!"* → Triggers emergency SOS

Every sensitive action goes through a **voice confirmation pipeline** — the app always asks before it acts.

---

## Key Features

### 🎙️ Multilingual Voice Assistant
- Understands Hindi, English, and Hinglish (code-mixed) commands naturally
- Automatic language detection — no manual switching required
- Text-to-Speech responses in the user's preferred language
- Contextual understanding of Indian names, places, and colloquial phrases

### 📱 Smart Phone Actions
- **Make calls** by saying a contact's name: *"Rahul ko call karo"*
- **Send WhatsApp messages**: *"Neha ko WhatsApp pe bhejo ki main aa rahi hoon"*
- **Open apps**: *"YouTube kholo"*, *"Camera kholo"*
- **Send SMS**: *"Betay ko message karo"*
- Integrates with native Android intents and deep links

### 💊 Daily Life Manager
- **Medicine reminders** with voice-set schedules and recurring alarms
- **Appointment reminders** for doctor visits, events, and more
- **Daily routine support** with morning/evening check-in prompts
- All reminders are spoken aloud via TTS at the scheduled time

### 🆘 Emergency SOS
- **One-tap SOS button** always visible on screen
- **Voice-activated emergency**: *"Madad karo!"* or *"Emergency!"*
- **Countdown timer** (5 seconds) with option to cancel
- **Automatic alerts** sent to all registered family members via push notification
- **Location sharing** with family during emergencies
- **Escalation**: If no family member acknowledges within 2 minutes, re-sends alerts

### 👨‍👩‍👧‍👦 Family Connect Dashboard
- Real-time activity summary for family members (web + app)
- View last active time, recent actions, and pending reminders
- Receive emergency alerts instantly via push notifications
- Add/manage family connections with approval flow
- Peace of mind without being intrusive

### 🔒 Voice Confirmation Safety Pipeline
- **Every sensitive action** (calls, messages, app installs) requires spoken confirmation
- TTS reads back the proposed action: *"Kya aap Neha ko call karna chahti hain?"*
- User responds: *"Haan"* (Yes) or *"Nahi"* (No)
- **Never auto-executes** — always waits for explicit consent
- Prevents accidental calls, messages, and other actions

---

## Architecture Overview

ApnaSahara follows a **three-tier architecture**:

1. **Android App (Kotlin + Jetpack Compose)**: The user-facing voice assistant with on-device speech recognition, TTS, intent execution, and local Room database for offline reminders.
2. **FastAPI Backend (Python)**: Handles LLM-powered intent classification, entity extraction, user management, family dashboard data, and emergency coordination.
3. **Firebase**: Provides authentication, Cloud Firestore for shared data, and Cloud Messaging (FCM) for push notifications to family members.

The app works **offline for core features** (calls, reminders, SOS) and connects to the backend for advanced NLP, family dashboard sync, and push notifications.

---

## Tech Stack

| Layer | Technology | Purpose |
|-------|-----------|---------|
| **Mobile** | Kotlin | Primary language for Android app |
| **UI** | Jetpack Compose | Modern declarative UI framework |
| **Architecture** | MVVM + Clean Architecture | Separation of concerns |
| **Local DB** | Room | Offline reminders, contacts cache, action log |
| **Voice Input** | Android SpeechRecognizer | On-device speech-to-text |
| **Voice Output** | Android TextToSpeech | Spoken responses and confirmations |
| **Backend** | FastAPI (Python) | REST API + WebSocket server |
| **LLM** | Gemini Pro | Intent classification, entity extraction |
| **Auth** | Firebase Authentication | Email/password user accounts |
| **Database** | Cloud Firestore | Family data, user profiles, emergency logs |
| **Push Notifications** | Firebase Cloud Messaging | Emergency alerts to family |
| **Networking** | Retrofit + OkHttp | Android HTTP client |
| **DI** | Hilt (Dagger) | Dependency injection |
| **Build** | Gradle (Kotlin DSL) | Build system |

---

## 🚀 Quick Start

### 🌐 Web Demo Setup (Docker & Local)

You can run the browser-based ApnaSahara demonstration using Docker or by opening the demo files directly in any web browser. No secret API keys are required to run the demo.

#### Option A: Run via Docker Compose (Recommended)

1. Open your terminal at the project root (`ApnaSahara/`).
2. Run the build and start command:
   ```bash
   docker compose up --build
   ```
3. Open your browser and navigate to:
   ```
   http://localhost:3000
   ```
   You will see the interactive ApnaSahara voice assistant interface!

#### Option B: Run Directly in Browser (No Docker Required)

1. Open the file `web-demo/index.html` directly in Google Chrome, Edge, or Firefox.
2. Alternatively, serve using a simple HTTP server:
   ```bash
   cd web-demo
   npx serve .
   # or
   python -m http.server 3000
   ```
3. Open `http://localhost:3000` to interact with the assistant.

---

## Known Limitations

| Feature | Android App | Web Demo Prototype |
|---------|------------|-------------------|
| **WhatsApp** | Prefills messages via intent (`https://wa.me/`), user taps Send | Prefills messages via WhatsApp Click-to-Chat URL, user taps Send in WhatsApp Web/App |
| **Phone Calls** | Direct call via `ACTION_CALL` or dialer `ACTION_DIAL` | Triggers browser `tel:` protocol link to open device dialer |
| **Reminders** | Scheduled exact background alarms via `AlarmManager` | Stored in browser `localStorage` for UI demonstration |
| **Emergency SOS** | Automatic SMS, push notification, and GPS location sharing | Simulates SOS alert display and alert voice prompt |
| **Offline Mode** | Core features work 100% offline | Core features work 100% offline in browser |

---

### Prerequisites for Android App

- **Android Studio** Hedgehog 2023.1.1+ (or newer)
- **JDK 17** (bundled with Android Studio or standalone)
- **Python 3.10+** (for backend)
- **Android device or emulator** with API 26+ (Android 8.0 Oreo or higher)
- **Firebase account** (free tier is sufficient)
- A **Google AI Studio / Gemini API key** (for LLM features)

### Android App Setup

1. **Open the project** in Android Studio:
   ```
   Open android/ directory in Android Studio
   ```

2. **Create a Firebase project** and download the config:
   - Go to [Firebase Console](https://console.firebase.google.com)
   - Create a new project (or use an existing one)
   - Add an Android app with package name `com.apnasahara.app`
   - Download `google-services.json`
   - Place it in `android/app/` directory

3. **Configure environment variables**:
   ```bash
   cp .env.template .env
   ```
   Edit `.env` and fill in your API keys and Firebase project ID.

4. **Sync and build**:
   - Click "Sync Project with Gradle Files" in Android Studio
   - Wait for dependencies to download
   - Click "Run" (▶️) to build and install on your device/emulator

### Backend Setup

1. **Navigate to backend directory**:
   ```bash
   cd backend
   ```

2. **Create and activate a virtual environment**:
   ```bash
   python -m venv venv
   source venv/bin/activate  # On macOS/Linux
   # or
   venv\Scripts\activate     # On Windows
   ```

3. **Install dependencies**:
   ```bash
   pip install -r requirements.txt
   ```

4. **Configure environment**:
   ```bash
   cp ../.env.template .env
   ```
   Edit `.env` with your Firebase credentials path, LLM API key, and secret key.

5. **Start the server**:
   ```bash
   uvicorn main:app --reload --host 0.0.0.0 --port 8000
   ```
   The API will be available at `http://localhost:8000`. Docs at `http://localhost:8000/docs`.

### Firebase Setup

1. **Create a Firebase project** at [console.firebase.google.com](https://console.firebase.google.com)

2. **Enable Authentication**:
   - Go to Authentication → Sign-in method
   - Enable **Email/Password** provider

3. **Enable Cloud Firestore**:
   - Go to Firestore Database → Create database
   - Start in **test mode** for development (switch to production rules before release)

4. **Enable Cloud Messaging**:
   - Go to Project Settings → Cloud Messaging
   - Note the Server Key for backend FCM configuration

5. **Download `google-services.json`**:
   - Go to Project Settings → General → Your apps
   - Download and place in `android/app/`

6. **Download Service Account JSON**:
   - Go to Project Settings → Service accounts
   - Click "Generate new private key"
   - Save the JSON file to `backend/firebase/`
   - Update `FIREBASE_CREDENTIALS_PATH` in your `.env`

---

## Building APK

To build a debug APK:

```bash
cd android
./gradlew assembleDebug
```

The APK will be generated at:
```
android/app/build/outputs/apk/debug/app-debug.apk
```

To build a release APK (requires signing configuration):
```bash
./gradlew assembleRelease
```

---

## Running Tests

### Android Unit Tests
```bash
cd android
./gradlew test
```

### Android Instrumented Tests
```bash
cd android
./gradlew connectedAndroidTest
```

### Backend Tests
```bash
cd backend
pytest tests/ -v
```

### All Tests
```bash
# From project root
cd android && ./gradlew test && cd ../backend && pytest tests/ -v
```

---

## 📁 Project Structure

```
ApnaSahara/
├── README.md
├── .env.template
├── .gitignore
├── docs/
│   ├── architecture.md          # Detailed system architecture
│   ├── api.md                   # Complete API documentation
│   ├── demo-script.md           # 5-minute hackathon demo script
│   └── test-cases.md            # Comprehensive test cases
├── firebase/
│   └── firebase-config-template.json
├── android/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradle.properties
│   └── app/
│       ├── build.gradle.kts
│       ├── google-services.json  (not committed — see .gitignore)
│       └── src/
│           ├── main/
│           │   ├── AndroidManifest.xml
│           │   ├── java/com/apnasahara/app/
│           │   │   ├── ApnaSaharaApp.kt
│           │   │   ├── MainActivity.kt
│           │   │   ├── ui/
│           │   │   │   ├── screens/
│           │   │   │   │   ├── HomeScreen.kt
│           │   │   │   │   ├── OnboardingScreen.kt
│           │   │   │   │   └── SOSScreen.kt
│           │   │   │   ├── components/
│           │   │   │   │   ├── VoiceButton.kt
│           │   │   │   │   ├── SOSButton.kt
│           │   │   │   │   └── ConfirmationDialog.kt
│           │   │   │   └── theme/
│           │   │   │       ├── Theme.kt
│           │   │   │       ├── Color.kt
│           │   │   │       └── Type.kt
│           │   │   ├── viewmodel/
│           │   │   │   ├── VoiceViewModel.kt
│           │   │   │   ├── ReminderViewModel.kt
│           │   │   │   └── EmergencyViewModel.kt
│           │   │   ├── domain/
│           │   │   │   ├── model/
│           │   │   │   │   ├── VoiceCommand.kt
│           │   │   │   │   ├── ActionProposal.kt
│           │   │   │   │   ├── Reminder.kt
│           │   │   │   │   └── EmergencyAlert.kt
│           │   │   │   └── usecase/
│           │   │   │       ├── ProcessVoiceCommandUseCase.kt
│           │   │   │       ├── ManageRemindersUseCase.kt
│           │   │   │       └── TriggerEmergencyUseCase.kt
│           │   │   ├── data/
│           │   │   │   ├── local/
│           │   │   │   │   ├── AppDatabase.kt
│           │   │   │   │   ├── ReminderDao.kt
│           │   │   │   │   └── ContactDao.kt
│           │   │   │   ├── remote/
│           │   │   │   │   ├── ApiService.kt
│           │   │   │   │   └── WebSocketService.kt
│           │   │   │   └── repository/
│           │   │   │       ├── VoiceRepository.kt
│           │   │   │       ├── ReminderRepository.kt
│           │   │   │       └── EmergencyRepository.kt
│           │   │   ├── voice/
│           │   │   │   ├── VoiceCommandProcessor.kt
│           │   │   │   ├── IntentClassifier.kt
│           │   │   │   ├── LanguageDetector.kt
│           │   │   │   ├── EntityExtractor.kt
│           │   │   │   ├── SafetyPipeline.kt
│           │   │   │   └── TTSManager.kt
│           │   │   ├── actions/
│           │   │   │   ├── ActionExecutor.kt
│           │   │   │   ├── CallAction.kt
│           │   │   │   ├── WhatsAppAction.kt
│           │   │   │   ├── AppLaunchAction.kt
│           │   │   │   └── ReminderAction.kt
│           │   │   └── di/
│           │   │       ├── AppModule.kt
│           │   │       ├── NetworkModule.kt
│           │   │       └── DatabaseModule.kt
│           │   └── res/
│           │       ├── values/
│           │       │   ├── strings.xml
│           │       │   ├── colors.xml
│           │       │   └── themes.xml
│           │       ├── values-hi/
│           │       │   └── strings.xml
│           │       └── drawable/
│           └── test/
│               └── java/com/apnasahara/app/
│                   ├── VoiceCommandProcessorTest.kt
│                   └── IntentClassifierTest.kt
└── backend/
    ├── main.py
    ├── requirements.txt
    ├── firebase/
    │   └── (service-account.json — not committed)
    ├── routers/
    │   ├── auth.py
    │   ├── voice.py
    │   ├── emergency.py
    │   ├── family.py
    │   └── reminders.py
    ├── models/
    │   ├── user.py
    │   ├── voice.py
    │   ├── emergency.py
    │   └── reminder.py
    ├── services/
    │   ├── llm_service.py
    │   ├── firebase_service.py
    │   ├── fcm_service.py
    │   └── auth_service.py
    └── tests/
        ├── test_auth.py
        ├── test_voice.py
        └── test_emergency.py
```

---

## API Documentation

For complete API documentation with request/response schemas and examples, see [docs/api.md](docs/api.md).

Interactive API docs are also available at `http://localhost:8000/docs` (Swagger UI) when the backend is running.

---

## Known Limitations

| Feature | Limitation | Workaround |
|---------|-----------|------------|
| **WhatsApp** | Can prefill messages via intent, but the user must manually tap the Send button | App speaks instructions: *"Send button dabao"* |
| **Facebook/Instagram** | Can open the apps but cannot access private account content or post on behalf of the user | Opens the app and provides spoken guidance |
| **Voice Accuracy** | Recognition accuracy depends on device microphone quality and ambient noise levels | Use in a quiet environment; hold phone near mouth |
| **Backend LLM** | Advanced intent classification and entity extraction require a configured Gemini API key | Basic on-device pattern matching works offline |
| **Firebase** | Push notifications to family members require FCM setup and internet connectivity | SOS still triggers local alarm and stores alert locally |
| **Offline Mode** | Family dashboard sync, LLM features, and push notifications require internet | Core features (calls, reminders, SOS alarm) work offline |

---

## Security

- **No hardcoded secrets**: All API keys, credentials, and configuration are loaded from `.env` files (excluded from version control via `.gitignore`)
- **Voice Confirmation Pipeline**: Every sensitive action requires explicit spoken consent before execution — the app never auto-dials, auto-sends, or auto-installs
- **Firebase Security Rules**: Firestore rules ensure users can only access their own data and linked family data
- **JWT Authentication**: Backend API endpoints are protected with Bearer JWT tokens
- **Service Account Isolation**: Firebase Admin SDK credentials are stored securely and never bundled in the APK

---

## 🤝 Contributing

We welcome contributions! Here's how to get started:

1. **Fork** the repository
2. **Create a feature branch**: `git checkout -b feature/my-feature`
3. **Make your changes** and add tests
4. **Run tests** to ensure everything passes:
   ```bash
   cd android && ./gradlew test
   cd ../backend && pytest tests/ -v
   ```
5. **Commit** with descriptive messages: `git commit -m "Add: voice command for XYZ"`
6. **Push** to your branch: `git push origin feature/my-feature`
7. **Open a Pull Request** with a clear description of your changes

### Code Style

- **Kotlin**: Follow [Kotlin Coding Conventions](https://kotlinlang.org/docs/coding-conventions.html)
- **Python**: Follow PEP 8, use type hints
- **Commits**: Use conventional commit messages (`Add:`, `Fix:`, `Update:`, `Refactor:`)

---

## 📄 License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

```
MIT License

Copyright (c) 2024 ApnaSahara Team

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

---

## 🙏 Acknowledgments

- **Google** for Android, Jetpack Compose, Firebase, and the Gemini API
- **FastAPI** community for the excellent Python web framework
- **Indian elderly community** for inspiring this project — your resilience and warmth drive our mission
- **Hackathon organizers** for creating a platform to build for social impact
- All open-source contributors whose libraries make projects like this possible

---

*Built with ❤️ for every Dadi, Nani, Dada, and Nana in India.*
