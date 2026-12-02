# OMNIX — Personal AI Assistant (Android)

**Tagline:** *One Intelligence. Every Possibility.*

OMNIX is a native Android application built with **Kotlin** and **Jetpack Compose** featuring a futuristic dark-navy and electric-blue interface, bilingual **English & Hindi** support, live **Gemini AI** streaming chat, on-device **Speech-to-Text** & **Text-to-Speech**, local **Room** notes & reminders with scheduled notifications, one-tap **App URL sharing**, and an in-app **APK** download/save option.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3
- **AI Engine:** Firebase AI Logic (`gemini-3.8-flash` streaming with `gemini-3.5-flash-lite` fallback) & Firebase App Check
- **Local Persistence:** Room Database (Notes, Reminders, Chat History) & Jetpack DataStore (Language, Share URL & Voice/UI preferences)
- **Voice & Notifications:** Android `SpeechRecognizer`, `TextToSpeech`, `AlarmManager` + `NotificationCompat`

---

## Opening & Building in Android Studio

1. **Extract or Clone the Project**
   - Open the root directory in **Android Studio** (Meerkat / Narwhal or newer with AGP 9.1.1 & JDK 17/11).
2. **Firebase Configuration**
   - Firebase client config files (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) are included.
   - If you connect your own Firebase project, replace `app/google-services.json`, register your Android signing SHA-1/SHA-256 fingerprints in the Firebase Console, and deploy `firestore.rules`.
3. **Environment Secrets (Optional)**
   - Signing keystores and `.env` are excluded from exports for security. Copy `.env.example` to `.env` if you add custom build-time properties.
4. **Build Debug APK**
   ```bash
   gradle :app:assembleDebug
   ```
   Or select **Build > Build Bundle(s) / APK(s) > Build APK(s)** in Android Studio.
