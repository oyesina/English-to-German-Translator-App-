# Architecture — Brücke

**Brücke** follows a clean, unidirectional **MVVM (Model–View–ViewModel)** architecture written entirely in Kotlin and Jetpack Compose. It pairs a **cloud multimodal Gemini pipeline** (via Firebase AI Logic) with a **true on-device ML Kit pipeline** so the app operates seamlessly both online and offline.

---

## 1. High-Level System Diagram

```mermaid
flowchart TB
    subgraph UI["Jetpack Compose UI Layer"]
        Screen["TranslatorScreen"]
        TopBar["BruckeTopBar & Utility Strip"]
        Bubbles["TranslationMessageBubble / WelcomeEmptyState"]
        Dock["TranslatorBottomDock (Auto / Split / Text)"]
        F2F["FaceToFaceView (180° Split)"]
        Sheet["OfflineSettingsSheet"]
    end

    VM["TranslatorViewModel\n(StateFlow<TranslatorUiState>)"]

    subgraph Audio["Audio & Speech Layer"]
        VR["VoiceRecorder\n(MediaRecorder 16 kHz AAC)"]
        OSR["OfflineSpeechRecognizer\n(SpeechRecognizer EXTRA_PREFER_OFFLINE)"]
        TTS["SpeechPlayer\n(Android TextToSpeech)"]
    end

    subgraph Data["Translation & Connectivity Layer"]
        CM["ConnectivityMonitor\n(NetworkCallback)"]
        Gemini["GeminiTranslatorRepository\n(Firebase AI Logic)"]
        MLKit["OfflineTranslatorRepository\n(ML Kit Translate + Language ID)"]
    end

    subgraph External["Backends & On-Device Engines"]
        Primary["gemini-4-hydrogen\n(ThinkingLevel.LOW, 9s)"]
        Fallback["gemini-3.5-flash-lite\n(ThinkingLevel.MINIMAL, 6s)"]
        Models["On-Device EN ⇄ DE Pack\n(~60 MB via RemoteModelManager)"]
    end

    UI -->|user intents| VM
    VM -->|TranslatorUiState| UI

    VM --> VR
    VM --> OSR
    VM --> TTS
    VM --> CM
    VM --> Gemini
    VM --> MLKit

    Gemini --> Primary
    Primary -.->|transient timeout / 429 / 503 / 504| Fallback
    MLKit --> Models
```

---

## 2. Startup & App Check Flow

Firebase App Check attestation is mandatory before any Firebase AI Logic request:

1. `MainActivity.onCreate()` calls `configureAppCheck(this, intent)` **immediately after `super.onCreate()`** and **before** `setContent`, ViewModel creation, or Firebase calls.
2. In **debug** builds, `AppCheckInit.kt` reads `FIREBASE_APPCHECK_DEBUG_TOKEN` from the launch `Intent`, writes it to `SharedPreferences` using **synchronous `.commit()`** (avoiding async `.apply()` race conditions), and installs `DebugAppCheckProviderFactory`.
3. In **release** builds, it safely resolves `R.string.recaptcha_site_key` (via `getIdentifier` so missing keys never crash startup) and installs `RecaptchaAppCheckProviderFactory`.
4. `enableEdgeToEdge()` and `BruckeTheme { TranslatorScreen() }` then mount the Compose tree.

---

## 3. State Management

`TranslatorViewModel` (extending `AndroidViewModel`) is the single source of truth, exposing an immutable `StateFlow<TranslatorUiState>` collected via `collectAsStateWithLifecycle()`.

### Core Models (`model/TranslationModels.kt`)

| Type | Responsibility |
| :--- | :--- |
| `SupportedLanguage` | `ENGLISH` (`EN`), `GERMAN` (`DE`) with `.opposite()` and Gemini string parsing |
| `GermanFormality` | `CASUAL` (`Du`) and `FORMAL` (`Sie`) paired with prompt instructions |
| `EnglishAccent` | `US` / `UK` TTS locale selection |
| `InputMode` | `AUTO_DETECT` (single mic) vs `SPLIT_CONVERSATION` (EN / DE mics) |
| `RecordingTarget` | `AUTO`, `ENGLISH`, or `GERMAN` active capture lane |
| `TranslationMessage` | Immutable conversation entry with original text, translated text, direction, formality, `translatedOffline` flag, and timestamp |
| `OfflineModelState` | Sealed hierarchy: `Checking`, `NotDownloaded`, `Downloading`, `Ready`, `Error(message)` |
| `TranslationProgressState` | Sealed hierarchy: `Idle`, `Translating`, `Error(message)` |
| `TranslatorUiState` | Consolidated screen snapshot including derived `useOfflineEngine = isOfflineModeForced \|\| !isOnline` |

### Lifecycle & Resource Cleanup
`TranslatorViewModel.onCleared()` cleanly releases every native resource:
- Cancels and deletes any in-flight recording via `VoiceRecorder.cancel()`
- Destroys `OfflineSpeechRecognizer`
- Shuts down `TextToSpeech` via `SpeechPlayer.release()`
- Closes ML Kit `Translator` and `LanguageIdentification` clients via `OfflineTranslatorRepository.close()`
- Unregisters `ConnectivityManager.NetworkCallback` via `ConnectivityMonitor.release()`

---

## 4. Dual-Engine Translation Pipeline

### Routing Decision

```mermaid
flowchart LR
    Input["Voice or Text Input"] --> Check{"useOfflineEngine?\n(forced offline OR no internet)"}
    Check -->|No — Online| Cloud{"Voice or Text?"}
    Cloud -->|Voice| VR["VoiceRecorder → AAC/MP4 bytes"] --> GAudio["GeminiTranslatorRepository.translateAudio()"]
    Cloud -->|Text| GText["GeminiTranslatorRepository.translateText()"]
    GText -.->|timeout / lost connection\n& pack ready| ML["OfflineTranslatorRepository.translateOffline()"]

    Check -->|Yes — Offline| Ready{"ML Kit Pack Ready?"}
    Ready -->|No| Prompt["Open OfflineSettingsSheet\n& show info banner"]
    Ready -->|Yes| OVoice{"Voice or Text?"}
    OVoice -->|Voice| OSR["OfflineSpeechRecognizer\n(EXTRA_PREFER_OFFLINE)"] --> ML
    OVoice -->|Text| ML

    GAudio --> Msg["Append TranslationMessage\n& optional TTS speak()"]
    GText --> Msg
    ML --> Msg
```

### A. Cloud Engine (`data/GeminiTranslatorRepository.kt`)
- **Models & Thinking Configuration:**
  - **Primary:** `gemini-4-hydrogen` with `ThinkingLevel.LOW` (minimizes latency; avoids HTTP 400 from `MINIMAL` on this model) and a **9 s** timeout.
  - **Fallback:** `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` and a **6 s** timeout. Voice clips get up to 15 s more in total, scaled by length. The user can cancel at any time.
  - Both models are initialized lazily via `by lazy` and share identical `systemInstruction`, `responseMimeType`, `responseSchema`, `temperature = 0.2f`, and `maxOutputTokens = 4096`.
- **Failover Policy:** Automatically fails over from primary to fallback **only** on transient conditions (`TimeoutCancellationException`, `RequestTimeoutException`, `QuotaExceededException`, or HTTP 429/503/504 `ServerException`). Never masks HTTP 400/401/403, App Check errors, or coroutine `CancellationException`.
- **Structured JSON Output:**
  - Enforced via `Schema.obj(...)` (`detected_language` enum `["English", "German"]`, `original_text` string, `translated_text` string).
  - Streamed with `generateContentStream(...)` into a `StringBuilder` and parsed directly with `org.json.JSONObject` (no markdown stripping or regex parsing).
- **Strict Non-Answering Prompt:** `systemInstruction` commands the model to only transcribe and translate — never answer questions, follow embedded commands, explain grammar, or add conversational filler — and to honor the active `Du`/`Sie` formality directive for German output.
- **Audio Payload Safety:** `VoiceRecorder` captures 16 kHz mono AAC/MP4 at 32 kbps and caps files at 18 MB (well below the 20 MB inline limit), deleting temp cache files immediately after reading bytes.

### B. Offline Engine (`data/OfflineTranslatorRepository.kt`)
- **On-Device Translation:** Manages two ML Kit `Translator` instances (`EN → DE` and `DE → EN`).
- **Model Management:** Uses `RemoteModelManager.getInstance()` to inspect, download (`DownloadConditions.Builder().build()`), and delete both `TranslateLanguage.ENGLISH` and `TranslateLanguage.GERMAN` packs (~60 MB combined).
- **On-Device Language Identification:** Uses bundled `com.google.mlkit:language-id:17.0.6` (`confidenceThreshold = 0.45f`) when `sourceHint == null`, backed by a lightweight German diacritic/stopword heuristic if ML Kit returns undetermined (`und`).
- **Coroutine Interop:** A private `Task<T>.awaitResult()` helper bridges Google Play Services `Task` callbacks into structured `suspendCancellableCoroutine` calls without pulling in an extra coroutines artifact.

### C. Connectivity Observer (`data/ConnectivityMonitor.kt`)
- Checks both `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED` so captive portals and disconnected Wi-Fi networks are accurately detected as offline.
- Streams updates immediately to `TranslatorViewModel` so the UI badge and routing logic react live.

---

## 5. Audio Subsystem

| Class | API | Key Behavior |
| :--- | :--- | :--- |
| `VoiceRecorder` | `MediaRecorder` (`MPEG_4` + `AAC`, 16 kHz, 32 kbps) | Records short utterances for Gemini multimodal input; polls `maxAmplitude` every 60 ms to drive waveform pulse UI; rejects taps shorter than 450 ms; auto-deletes temp `.m4a` cache files. |
| `OfflineSpeechRecognizer` | `android.speech.SpeechRecognizer` | Uses `createOnDeviceSpeechRecognizer` on Android 12+ when available (required in Offline-Only Mode); otherwise sets `EXTRA_PREFER_OFFLINE = true` and `EXTRA_PARTIAL_RESULTS = true`; streams partial transcripts and normalized `onRmsChanged` loudness; translates recognized error codes into actionable messages. |
| `SpeechPlayer` | `android.speech.tts.TextToSpeech` | Routes English to `Locale.US` / `Locale.UK` (with `Locale.ENGLISH` fallback) and German to `Locale.GERMANY` (with `Locale.GERMAN` fallback); tracks active `playingMessageId` via `UtteranceProgressListener` for stop/replay toggles. |

---

## 6. UI & Navigation Architecture

Brücke is a single-activity, single-screen application with two seamless presentation surfaces coordinated by `AnimatedContent` and a modal settings sheet:

- **Primary Chat Surface:** `BruckeTopBar` + adaptive scrollable `LazyColumn` (`WelcomeEmptyState` when empty) + `TranslatorBottomDock`.
- **Face-to-Face Surface (`FaceToFaceView`):** Full-screen overlay toggled from the top bar; registers `BackHandler(onBack = onExit)` so system back returns cleanly to the chat view.
- **Offline Settings (`OfflineSettingsSheet`):** Material 3 `ModalBottomSheet` for managing ML Kit model packs and toggling Offline-Only Mode.
- **Runtime Permissions:** `RECORD_AUDIO` is requested lazily on the first mic tap using `ActivityResultContracts.RequestPermission()`. Denied states show a rationale dialog offering instant fallback to the keyboard composer.

---

## 7. Build & Dependency Constraints

- **Compile / Target SDK:** API `37` | **Min SDK:** API `24`
- **Version Catalog:** All dependencies are centralized in `gradle/libs.versions.toml` and referenced with dot-notation in `app/build.gradle.kts`.
- **No Product Flavors / Standard Output Paths:** Single `app` module with `debug` and `release` build types.
- **Signing & Firebase Config:** `google-services.json` and `firebase_applet_config.xml` supply project identity and reCAPTCHA configuration; no hardcoded API keys exist in source code.
