# OMNIX Architecture & System Design

## 1. High-Level Architecture

OMNIX is structured using **MVVM + Clean Repository boundaries** in Kotlin & Jetpack Compose, backed by **Firebase AI Logic** (Gemini + App Check), **Firebase Auth & Firestore**, an offline-capable **Room + DataStore** local persistence layer, and an optional **FastAPI + SQLite** companion server under `/backend/`.

```text
+-----------------------------------------------------------------------+
|                        Android Client (Jetpack Compose)               |
|  MainActivity -> OmnixRoot -> OmnixApp (NavHost: 8 routes)            |
|  Screens: Onboarding | Dashboard | Chat | Voice | Control | Hub       |
|           Notes | MemoryManager | Settings                            |
+-------------------------------+---------------------------------------+
                                | StateFlow / SharedFlow
                                v
+-----------------------------------------------------------------------+
|                         OmnixViewModel                                |
|  Intent Routing: PhoneControlHelper -> OfflineLocalEngine ->          |
|                  SensitiveActionHelper -> ChatRepository / Studios    |
+-------+-----------------------+-----------------------+---------------+
        |                       |                       |
        v                       v                       v
+---------------+    +---------------------+   +------------------------+
| Local Storage |    | Android System APIs |   | Cloud Services         |
| - Room v2     |    | - SpeechRecognizer  |   | - Firebase AI Logic    |
| - DataStore   |    | - TextToSpeech      |   |   (App Check gated)    |
| - MathParser  |    | - CameraManager     |   | - Google Auth          |
| - Converters  |    | - AudioManager      |   | - Firestore Enterprise |
+---------------+    | - NotifListener     |   | - Open-Meteo & FX APIs |
                     | - QuickTileService  |   | - GitHub Releases API  |
                     +---------------------+   +------------------------+
```

---

## 2. Persistence Schemas

### A. Room Database (`OmnixDatabase`, version = 2, `MIGRATION_1_2`)
1. `chat_messages` (`ChatMessageEntity`): `id`, `role` (`"user"` | `"model"`), `text`, `languageCode`, `timestampMillis`.
2. `notes_reminders` (`NoteReminderEntity`): `id`, `title`, `content`, `isReminder`, `reminderAtMillis`, `priority`, `isCompleted`, `createdAtMillis`.
3. `user_memories` (`UserMemoryEntity`): `id`, `category` (`PREFERENCE` | `PERSONAL` | `INSTRUCTION` | `CONTEXT`), `title`, `content`, `isPinned`, `isSensitive`, `syncToCloud`, `cloudDocId`, `createdAtMillis`, `updatedAtMillis`.

### B. Cloud Firestore (`ai-studio-android-omnix-...`)
Strictly owner-gated by `firestore.rules` (zero anonymous access; Google Sign-In required):
- `/users/{userId}` (`CloudUserProfile`): `userId`, `displayName`, `email`, `photoUrl`, `preferredLanguage` (`"en" | "hi"`), `createdAt`, `updatedAt`.
- `/users/{userId}/memories/{memoryId}` (`CloudMemoryItem`): `userId`, `category`, `title`, `content`, `pinned`, `sensitive`, `createdAt`, `updatedAt`.

### C. Companion Backend (`/backend/`, FastAPI + SQLite)
- `users`: `user_id` PK, `tier` (`free` | `pro`), `preferred_language`, `created_at_ms`, `updated_at_ms`.
- `memories`: `id` PK, `user_id` FK, `category`, `title`, `content`, `pinned`, `sensitive`, `created_at_ms`, `updated_at_ms`.
- `daily_usage`: composite PK `(user_id, usage_date)`, `request_count`.

---

## 3. Permissions & Play Policy Compliance

| Permission / Capability | Usage in OMNIX | Policy Approach |
| :--- | :--- | :--- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Gemini AI, Open-Meteo Weather, Exchange Rates, GitHub Releases, Cloud Sync | Normal install-time permission |
| `RECORD_AUDIO` | Foreground Speech-to-Text microphone button / Voice Core | Requested at runtime via `RequestPermission()` |
| `POST_NOTIFICATIONS` | Scheduled reminders & opt-in Quick-Launch notification | Requested at runtime on Android 13+ |
| `RECEIVE_BOOT_COMPLETED` | Reschedules active local alarms on reboot | Standard Work/Alarm scheduling |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Optional Incoming Calls & Messages assistant + direct reply | Explicit system Settings opt-in; no silent capture |
| `BIND_QUICK_SETTINGS_TILE` | System Quick Settings tile to open OMNIX Voice Core | Standard Android TileService |
| Photo & Document selection | Image/PDF understanding in Chat & AI Studio | Zero-permission `PickVisualMedia`, `TakePicturePreview`, `OpenDocument` |
| Calls / SMS / WhatsApp | Dialer (`ACTION_DIAL`), SMS (`ACTION_SENDTO`), WhatsApp (`wa.me` / `ACTION_SEND`) | Confirmation dialog first; zero `CALL_PHONE`/`SEND_SMS`/`READ_CALL_LOG`/`READ_SMS` |
| Installed App Search | Launches installed launcher apps cleanly | Filtered `<queries>` (`ACTION_MAIN` + `CATEGORY_LAUNCHER`); no `QUERY_ALL_PACKAGES` |

---

## 4. Honest Technical Boundaries (Android OS Restrictions)

- **Always-Listening Hotword**: Android reserves low-power hardware DSP hotword engines for system/privileged Google Assistant packages. OMNIX provides **foreground/session Voice Core**, **Continuous Conversation Mode** (auto-relistens after TTS finishes while open), **Quick Settings Tile**, **Home Screen App Shortcuts**, and an opt-in **Quick-Launch Notification**.
- **WhatsApp & Calling**: OMNIX does **not** silently record phone calls, intercept call audio streams, or read encrypted WhatsApp storage. Incoming alerts rely strictly on the user opting into Android's standard `NotificationListenerService`.
- **Offline Currency Rates**: Currency conversion uses live rates from `open.er-api.com` when online and switches to an explicitly labeled `"Offline baseline"` table when offline.

---

## 5. Multi-Platform / iOS Roadmap

1. **Shared Kotlin Multiplatform (`shared/`)**: Extract `MathEvaluator`, `UnitAndCurrencyConverter`, `OfflineLocalEngine`, `AppStrings`, and domain models (`UserMemory`, `NoteReminder`) into a KMP `commonMain` module.
2. **iOS Native Shell (`SwiftUI`)**: Bind `SFSpeechRecognizer` + `AVSpeechSynthesizer` (Voice Core), `ASAuthorizationController` / GoogleSignIn iOS + Firebase iOS SDK, `CallDirectory` / `Intents` (`SiriShortcuts`), and `EventKit` (Calendar/Reminders).
3. **Shared Companion API (`/backend/`)**: Both Android and iOS clients consume `/v1/chat`, `/v1/memories`, and `/v1/entitlements` behind Firebase ID tokens with zero client-embedded secrets.
