# ApnaSahara two-minute demo outline

Record the actual app/browser on screen. Use a test device and non-sensitive demo contacts. The web demo uses manually entered demo contacts; it cannot read a phone address book. Do not show real credentials, phone numbers, or personal messages.

Before recording, verify the selected platform's microphone permission, speech/TTS availability, and every action below. Have a screen recording backup if the speech recognizer or network is unreliable. Do not claim a backend response, notification, call, or message was delivered unless you observe that result.

## 0:00–0:20 — Problem and product

Explain that ApnaSahara explores a simpler voice-first interface for older adults. Show the large microphone and clear action controls. Describe the Android app and browser demo as separate implementations.

## 0:20–0:55 — Contact safety and call flow

Use the seeded `Papa (Demo)` contact or a non-sensitive contact configured in the browser directory. Say “पापा को कॉल लगाओ.” Show the exact contact and confirmation. Confirm to open the in-app demo call screen; no call is placed because the demo number is blank. If showing a real dialer handoff, use only a number you entered yourself; ApnaSahara displays that number before confirmation and then presents a `tel:` link. Do not claim the call connected.

## 0:55–1:25 — Reminder

Say “Subah 10 baje dawa ka reminder laga do.” Confirm the parsed date/time, save it, then show the active reminder and next-alarm countdown. Show the date/time form and completed section. In the web demo, describe reminders as browser-local; the page must remain open for due processing and notifications.

## 1:25–1:45 — WhatsApp handoff

Say “भाई को व्हाट्सएप पर हेलो बोलो.” The preview should read “Hi bhai!”; edit it if needed, then confirm. The demo contact has no phone, so show the local conversation marked “Not sent.” Optionally configure a number you control with its country code to show the WhatsApp prefill; stop before the user presses Send. ApnaSahara never sends WhatsApp messages automatically. `Mama (Demo)` and `Mumma (Demo)` are separate contacts.

## 1:45–2:00 — SOS boundary and close

For the web demo, open MADAD! SOS, read the explicit notice, and show configured emergency call links if any. No alert or location is sent. For Android, demonstrate only on a test setup after checking saved test contacts and SMS/location permissions; explain that delivery depends on granted permissions, network/carrier, and configured services. The backend push flow expects registered FCM device tokens; the current Android request supplies saved phone numbers, so do not claim family push delivery from this integration.

Close with the project stack: Kotlin/Jetpack Compose Android app, FastAPI Python backend prototype, and static HTML/CSS/JavaScript web demo. No public deployment URL is currently verified.
