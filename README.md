# OMNIX — Ultimate AI Personal Phone Assistant

**Tagline:** *One Intelligence. Every Possibility.*

OMNIX is a production-structured bilingual (**English & हिन्दी**) Android Personal Phone Assistant built with **Kotlin & Jetpack Compose (Material 3)**, powered by **Firebase AI Logic** (Gemini + App Check), **Google Sign-In + Firestore Cloud Sync**, **Room + DataStore** offline storage, multimodal **Image & Document AI Studio**, **Voice Core**, **Smart Phone Control**, **Personal Memory Vault**, and an optional **FastAPI Companion Backend** (`/backend/`).

---

## Core Capabilities

- **OMNIX AI Brain**: Streaming bilingual Gemini 3.8 Flash (with 3.5 Flash Lite fallback), personal memory context injection, conversation history search, and multimodal image/camera/PDF analysis.
- **Voice Core & Dual Activation**: Speech-to-Text (`SpeechRecognizer` + fallback activity), customizable TTS voice/speed/volume, barge-in interruption, continuous conversation mode, Android **Quick Settings Tile**, **App Shortcuts** (Chat / Voice / Control), and opt-in **Quick-Launch Notification**.
- **Offline + Online Intelligence**: Auto/Online/Offline network modes, offline expression/scientific math evaluator (`%`, `sqrt`, `sin/cos/tan`, `log`, `^`), offline & live currency converter, unit converter, Open-Meteo live weather, local notes/reminders, device diagnostics, and launchable app search.
- **Long-Term Personal Memory Vault**: User-approved `Preference`, `Personal`, `Instruction`, and `Context` memories with pin, edit, delete, clear-all, JSON data export, and explicit permission prompts before storing sensitive details.
- **Calling, WhatsApp & Phone Control**: Contact picker, AI reply & message drafting, confirmation-gated Dialer / SMS / WhatsApp launchers, incoming notification listener assistant, flashlight, media/ring sliders, mute toggle, system shortcuts, and installed app launcher.
- **Theme, Account & Privacy**: Light & Dark modes with 4 accent palettes, Google Sign-In (`CredentialManager`), zero-trust owner-scoped Firestore rules, usage quota tracking, and complete local+cloud data deletion.

---

## Project Structure

- `/app/` — Native Android Kotlin + Jetpack Compose application (`com.aistudio.omnix.qzxvkp`).
- `/backend/` — Modular Python FastAPI + SQLite companion API (`/health`, `/v1/chat`, `/v1/memories`, `/v1/entitlements`).
- `/firestore.rules`, `/firebase-blueprint.json`, `/firestore.test.js` — Firestore schema & emulator-tested security rules.
- `/ARCHITECTURE.md` — Detailed system architecture, schemas, Play Policy permissions matrix, OS limitations, and iOS KMP roadmap.

---

## Building & Testing

### Android App
```bash
# Compile Debug APK
gradle :app:assembleDebug

# Run Android JVM unit tests
gradle :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --tests "com.example.Omnix*"
```
*(Signing keystores and `.env` secrets are never stored in plain source; configure CI secrets or AI Studio Secrets panel.)*

### Firestore Security Rules
```bash
npx firebase emulators:start --only firestore
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```

### FastAPI Companion Backend (`/backend/`)
```bash
cd backend
cp .env.example .env
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8080

# Run backend unit tests (zero external deps required)
python3 -m unittest discover -s backend/tests -v
```
