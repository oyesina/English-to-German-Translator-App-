<div align="center">

<img src="app/src/main/res/drawable/app_icon_foreground_1797861819967.jpg" alt="Brücke app icon" width="96" height="96" />

# Brücke

**Live bidirectional English ⇄ German conversation translator for Android.**  
Built with Kotlin, Jetpack Compose, Material 3, Firebase AI Logic (Gemini), and on-device Google ML Kit.

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24-102A43)](https://apilevels.com)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-37-0F766E)](https://apilevels.com)

<br />

<img src="app/src/main/res/drawable/img_bridge_welcome_1797861836258.jpg" alt="Brücke face-to-face conversation illustration" width="640" />

</div>

---

## Overview

**Brücke** (*German for "bridge"*) is a mobile-first Android interpreter designed for real-time, back-and-forth conversations between English and German speakers. It combines cloud-grade conversational translation (with **Du / Sie** formality control) and **true on-device offline translation** so conversations never stall when signal drops.

- **Architecture deep dive:** [ARCHITECTURE.md](ARCHITECTURE.md)
- **Visual language & UI system:** [DESIGN.md](DESIGN.md)

---

## Key Features

### Two-Way Conversation Flow
- **Auto-Detect Mode:** One large tactile microphone button listens, automatically identifies whether English or German was spoken, and translates into the other language.
- **Split Conversation Mode:** Two side-by-side color-coded buttons (**Speak English** / **Deutsch sprechen**) for fast turn-taking between two people.
- **Typing Fallback:** Inline keyboard composer for silent environments or quick edits, with optional source language hints.
- **Starter Phrases:** Tappable sample phrases on the welcome screen let you test EN ⇄ DE translation immediately.

### True Hybrid Cloud + Offline Translation
- **Cloud Engine (Default Online):** Powered by **Firebase AI Logic** (`gemini-4-hydrogen` with automatic split-timeout failover to `gemini-3.5-flash-lite`). Transcribes raw 16 kHz AAC/MP4 audio directly and returns strict structured JSON (`detected_language`, `original_text`, `translated_text`) without answering questions or adding conversational filler.
- **Offline Engine (True On-Device):** Powered by **Google ML Kit Translate (`17.0.3`)**, bundled **ML Kit Language Identification (`17.0.6`)**, and Android's on-device `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE`). Works without an internet connection once the English ⇄ German model pack (~60 MB) is downloaded.
- **Automatic Switching & Manual Override:** Real-time `ConnectivityManager.NetworkCallback` monitoring automatically shifts to offline mode when disconnected, and an **Offline-Only Mode** toggle in the Offline Translation sheet lets you force on-device operation anytime.
- **Clear Provenance Badges:** Cloud German translations display `Du` or `Sie` formality chips; on-device translations display an `On-device` badge.

### Audio & Speech Playback
- **Automatic Text-to-Speech (TTS):** Reads translations aloud via Android `TextToSpeech` using `en-US` / `en-GB` (toggleable in the top bar) or `de-DE`.
- **Replay & Auto-Speak Toggle:** Every bubble includes a one-tap speaker replay/stop button and copy button, plus a global mute toggle for quiet rooms.
- **Live Amplitude & Transcripts:** Pulsing waveform rings respond to real microphone loudness; offline dictation streams live partial captions above the dock.

### Face-to-Face / Flip Screen Mode
- Splits the screen horizontally into two balanced halves separated by shared controls.
- The **top half (German)** rotates **180°** so the person sitting across the table reads right-side up with their own mic button.
- The **bottom half (English)** stays upright for you, with quick access to **Du / Sie**, replay, exit, and clear controls.

### Formality & Session Controls
- **German Formality Toggle (`Du` | `Sie`):** Switches between casual and formal German in Cloud (Gemini) mode.
- **Clear Conversation:** Confirmation-gated session reset that stops active audio capture and TTS playback.
- **Responsive Layout:** Edge-to-edge rendering with `widthIn(max = 680.dp)` centering for foldables and tablets.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.4.21` |
| **UI Toolkit** | Jetpack Compose + Material 3 (Compose BOM `2026.06.01`) |
| **Typography** | Locally bundled Google Fonts: `Outfit` & `Plus Jakarta Sans` |
| **Architecture** | MVVM (`AndroidViewModel` + `StateFlow` + unidirectional UI events) |
| **Cloud AI** | Firebase AI Logic (`firebase-bom:35.1.0`), `gemini-4-hydrogen` → `gemini-3.5-flash-lite` |
| **App Attestation** | Firebase App Check (Debug provider in debug builds, reCAPTCHA Enterprise in release) |
| **Offline Translation** | Google ML Kit Translate `17.0.3` + Remote Model Manager |
| **Offline Language ID** | Google ML Kit Language Identification `17.0.6` (bundled) |
| **Audio Capture** | `MediaRecorder` (16 kHz mono AAC/MP4) & Android `SpeechRecognizer` (offline-preferred) |
| **Speech Output** | Android `TextToSpeech` (`en-US`, `en-GB`, `de-DE`) |
| **Connectivity** | `ConnectivityManager.NetworkCallback` |

---

## Project Structure

```text
app/src/main/
├── AndroidManifest.xml                  # INTERNET, ACCESS_NETWORK_STATE, RECORD_AUDIO & TTS/Speech queries
├── res/
│   ├── drawable/                        # Adaptive icon layers & welcome illustration
│   ├── font/                            # Locally bundled outfit.ttf & plus_jakarta_sans.ttf
│   ├── mipmap-*/                        # Density-specific square & circular launcher icons
│   └── values/                          # Localized strings, themes, firebase_applet_config.xml
└── java/com/example/
    ├── AppCheckInit.kt                  # Firebase App Check setup (runs before Compose/ViewModels)
    ├── MainActivity.kt                  # Edge-to-edge host activity
    ├── audio/
    │   ├── OfflineSpeechRecognizer.kt   # On-device SpeechRecognizer with live partial transcripts
    │   ├── SpeechPlayer.kt              # TextToSpeech playback (EN-US/EN-UK, DE-DE)
    │   └── VoiceRecorder.kt             # 16 kHz AAC/MP4 recorder with live amplitude metering
    ├── data/
    │   ├── ConnectivityMonitor.kt       # Real-time validated internet observer
    │   ├── GeminiTranslatorRepository.kt# Firebase AI Logic structured-JSON translator + failover
    │   └── OfflineTranslatorRepository.kt# ML Kit EN⇄DE translator, model pack manager & language ID
    ├── model/
    │   └── TranslationModels.kt         # Domain models, enums & TranslatorUiState
    └── ui/
        ├── TranslatorScreen.kt          # Root adaptive screen, permission launcher & dialogs
        ├── TranslatorViewModel.kt       # Orchestrates cloud/offline engines, audio & UI state
        ├── components/
        │   ├── FaceToFaceView.kt        # 180° split table-top interpreter UI
        │   ├── MessageBubble.kt         # Color-coded bubbles, translating dots & empty state
        │   ├── OfflineSheet.kt          # Modal bottom sheet for offline toggle & pack downloads
        │   └── TopBarAndControls.kt     # Top bar, Du/Sie toggle & Auto/Split recording dock
        └── theme/
            ├── Color.kt                 # Brand, channel & surface tokens
            ├── Theme.kt                 # Light/dark BruckeTheme & LocalBruckeColors
            └── Type.kt                  # Outfit & Plus Jakarta Sans typography scale
```

---

## Getting Started

### Prerequisites
- Android Studio with JDK 11+
- Android SDK targeting API **37** (`minSdk 24`)
- A Firebase project configured with **Firebase AI Logic** and **App Check** (no client-side `GEMINI_API_KEY` is required)

### Build & Run
1. Clone this repository and open it in Android Studio.
2. Ensure `app/google-services.json` matches your Firebase project and package ID (`com.aistudio.brucketranslator.xqvmpk`).
3. Ensure `app/src/main/res/values/firebase_applet_config.xml` contains your `recaptcha_site_key` for release builds.
4. Sync Gradle and run on a device or emulator:
   ```bash
   ./gradlew assembleDebug
   ```
5. Grant **Microphone** permission when prompted to use voice input, or tap the keyboard button to type.
6. *(Optional — Offline Use)* Tap the **Cloud / Offline** pill in the top bar while online and download the **English ⇄ German Pack** (~60 MB). For offline voice dictation, install English and German offline speech recognition packs in Android system settings.

### Release Notes & Known Limitations
- **German Formality (`Du` / `Sie`)** is enforced natively in **Cloud (Gemini)** mode. On-device ML Kit translations use standard neutral German phrasing.
- **Offline Auto-Detect** uses bundled ML Kit Language ID and works best for full sentences; for very short 1–2 word utterances offline, use **Split** mode (`Speak English` / `Deutsch sprechen`).
- **Offline Speech Input** relies on the device's system `RecognitionService` having offline EN/DE packs installed; typing fallback always works offline once the ML Kit pack is downloaded.
- **Conversation Storage** is intentionally session-scoped (in-memory) so private conversations disappear immediately when cleared or closed.

---

## Permissions

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | Cloud translation via Firebase AI Logic and one-time ML Kit language pack downloads |
| `ACCESS_NETWORK_STATE` | Real-time online/offline detection for automatic engine switching |
| `RECORD_AUDIO` | Voice capture for speech translation (requested at runtime with graceful keyboard fallback) |

---

## Security

- No client-side Gemini API key is embedded in the APK or `.env` files.
- All cloud inference is routed through **Firebase AI Logic** guarded by **Firebase App Check**.
- Debug builds use `DebugAppCheckProviderFactory` (synchronously committed via `SharedPreferences.commit()` before UI creation); release builds use `RecaptchaAppCheckProviderFactory`.
- Recorded audio clips live only in app cache temporarily during capture and are deleted immediately after bytes are read.
- Leaving the app stops recording and discards the clip; nothing is sent from the background.
- In Offline-Only Mode, Android 12+ uses the strict on-device speech recognizer, and voice is turned off if the phone has none. Before Android 12, offline recognition can only be requested, so the app shows a warning.
- Error messages and release logs never include conversation text.
