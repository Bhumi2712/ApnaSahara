# ApnaSahara two-minute demo outline

Record the actual app/browser on screen. Use a test device and non-sensitive demo contacts. The web demo uses manually entered demo contacts; it cannot read a phone address book. Do not show real credentials, phone numbers, or personal messages.

Before recording, verify the selected platform's microphone permission, speech/TTS availability, and every action below. Have a screen recording backup if the speech recognizer or network is unreliable. Do not claim a backend response, notification, call, or message was delivered unless you observe that result.

## 0:00–0:20 — Problem and product

Explain that ApnaSahara explores a simpler voice-first interface for older adults. Show the large microphone and clear action controls. Describe the Android app and browser demo as separate implementations.

## 0:20–0:55 — Contact safety and call flow

Use a test contact configured in the Android app or the browser demo's manual contact list. Ask to call that person. Show the selected contact and confirmation prompt. Say “No” once to demonstrate cancellation, then repeat and explicitly confirm if the test device is safe to call. Stop after observing the actual dialer/call handoff. Do not claim the call connected unless it did.

## 0:55–1:25 — Reminder

Create a reminder with a future date and time, confirm it, and show it in the reminder list. On Android, describe the local Room/AlarmManager implementation; verify notification and ringing behavior separately on the recording device. In the web demo, describe the reminder as browser-local and dependent on the page/browser notification permission.

## 1:25–1:45 — WhatsApp handoff

Propose a message to the same test contact, read back the recipient/message, and explicitly confirm opening WhatsApp. Show the prefilled chat and stop before pressing Send. ApnaSahara does not send WhatsApp messages automatically.

## 1:45–2:00 — SOS boundary and close

For the web demo, show the explicit SOS simulation message: no real alert, SMS, or location was sent. For Android, demonstrate only on a test setup after checking saved test contacts and SMS/location permissions; explain that delivery depends on granted permissions, network/carrier, and configured services. The backend push flow expects registered FCM device tokens; the current Android request supplies saved phone numbers, so do not claim family push delivery from this integration.

Close with the project stack: Kotlin/Jetpack Compose Android app, FastAPI Python backend prototype, and static HTML/CSS/JavaScript web demo. No public deployment URL is currently verified.
