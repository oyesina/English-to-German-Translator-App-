# Design System — Brücke

This document defines the visual language, spatial system, typography, color semantics, motion rules, and accessibility standards for **Brücke**, the bidirectional English ⇄ German live conversation translator.

---

## 1. Design Intent & Aesthetic Direction

**Brücke** avoids sterile utility-translator aesthetics in favor of a **warm editorial European café aesthetic** — crisp, calm, readable at arm's length across a table, and unmistakably distinct between English and German speakers.

Core principles:
1. **Instant Spatial Ownership:** English and German utterances occupy opposite horizontal sides and distinct hue families so two people scanning the screen never confuse who said what.
2. **Translation First, Source Second:** The translated phrase is rendered as the visual hero (`Outfit` SemiBold, `19 sp` in chat / `28 sp` in Face-to-Face) so the listener reads it immediately; the original transcription sits quietly beneath a tinted hairline divider.
3. **Zero Ambiguity on Engine State:** Users can always tell at a glance whether translation runs on **Cloud** (Gemini with `Du`/`Sie` formality) or **Offline** (on-device ML Kit).
4. **Legible Across a Table:** Face-to-Face mode treats the phone itself as a shared physical bridge by rotating the partner half `180°` with generous contrast and breathing room.

---

## 2. Brand Identity & Assets

- **App Icon:** Interlocking curved speech-wave arcs — **warm amber-gold (`#F5B73B`)** and **seafoam-teal (`#2EC4B6`)** — meeting around an ivory center pulse dot on a solid **Baltic Navy (`#102A43`)** background.
  - Adaptive icon foreground lives inside the **66 dp** safe zone (`ic_launcher_foreground.xml`).
  - Matching inline mini-emblem (two interlocking bordered rings) anchors the top bar beside the wordmark.
- **Empty-State Illustration:** Minimalist Scandinavian/Bauhaus flat vector artwork (`img_bridge_welcome_1797861836258.jpg`) showing two people seated across a café table linked by amber and teal speech ribbons on warm alabaster (`#F6F4EF`).

---

## 3. Color System

Defined centrally in `ui/theme/Color.kt` and exposed through Material 3 `colorScheme` plus `BruckeTheme.colors` (`LocalBruckeColors`). Dynamic wallpaper colors are intentionally disabled so the English/German semantic pairing always stays predictable and legible.

### Core Surfaces & Neutrals

| Token | Light Mode | Dark Mode | Usage |
| :--- | :--- | :--- | :--- |
| `background` | `#F6F4EF` (Alabaster Canvas) | `#0B1928` (Deep Slate) | Full-screen canvas behind chat & welcome state |
| `surface` / `dockSurface` | `#FFFFFEFB` (Warm White) | `#13263B` (Deep Slate Surface) | Top bar, recording dock, bottom sheets, chips |
| `surfaceVariant` | `#ECE8DF` (Warm Stone) | `#1B3450` (Deep Slate Elevated) | Segmented controls, pill tracks, accent badge |
| `primary` | `#102A43` (Baltic Navy) | `#2EC4B6` (Teal Bright) | Auto-Detect mic button, primary CTAs |
| `outline` / `divider` | `#DCD6C9` (Hairline Light) | `#28425E` (Hairline Dark) | Subtle 1 dp borders & dividers |
| `onBackground` | `#102A43` (Ink Primary) | `#F0F4F8` | Primary headings & body ink |
| `onSurfaceVariant` | `#486581` (Ink Secondary) | `#BCCCDC` | Secondary labels & icons |
| `mutedInk` | `#627D98` | `#9FB3C8` | Timestamps, hints, disabled states |

### Dual-Language Semantic Channels

| Channel | Role | Light Value | Dark Value |
| :--- | :--- | :--- | :--- |
| **English (`EN`)** | Accent / Button | `#0F766E` (English Teal) | `#2EC4B6` (Teal Bright) |
| **English (`EN`)** | Bubble Surface | `#E5F6F4` | `#12373A` |
| **English (`EN`)** | Bubble Border | `#BCE6E1` | `#1F5D61` |
| **English (`EN`)** | On-Bubble Text | `#0A3D39` | `#D8F7F3` |
| **German (`DE`)** | Accent | `#B45309` (German Amber) | `#F5B73B` (Amber Bright) |
| **German (`DE`)** | Button Fill | `#F5B73B` (Ink `#102A43`) | `#F5B73B` (Ink `#0B1928`) |
| **German (`DE`)** | Bubble Surface | `#FDF2DA` | `#3A2910` |
| **German (`DE`)** | Bubble Border | `#F3D598` | `#6E4E1B` |
| **German (`DE`)** | On-Bubble Text | `#4B2806` | `#FFEFC7` |

### System Feedback

| Token | Light | Dark | Usage |
| :--- | :--- | :--- | :--- |
| `recordingActive` | `#DC4C3E` (Pulse Coral) | `#FF7A6D` | Active listening mic button, pulse halo, timer dot |
| `recordingContainer` | `#FCE8E6` | `#4B1E1A` | Recording feedback tint |
| `error` | `#BA1A1A` | `#FFB4AB` | Validation, network & model pack errors |

---

## 4. Typography

Fonts are bundled locally in `app/src/main/res/font/` (`outfit.ttf` and `plus_jakarta_sans.ttf`) to ensure reliable offline rendering without runtime font downloads.

- **Display & Translations — `Outfit`**  
  Geometric, warm, open counters that stay crisp at large sizes across a table.
- **UI Chrome, Controls & Original Transcripts — `Plus Jakarta Sans`**  
  Highly legible humanist sans-serif for compact metadata chips, labels, and body copy.

| Style | Font | Weight | Size / Line Height | Primary Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displaySmall` | Outfit | SemiBold | `32 sp / 38 sp` | Reserved display titles |
| `headlineMedium` | Outfit | SemiBold | `26 sp / 32 sp` | Face-to-Face hero translation (`28 sp / 34 sp` active) |
| `headlineSmall` | Outfit | SemiBold | `22 sp / 28 sp` | Welcome screen heading |
| `titleLarge` | Outfit | Bold | `20 sp / 26 sp` | Top bar wordmark & chat bubble translation (`19 sp / 25 sp`) |
| `titleMedium` | Outfit | SemiBold | `17 sp / 23 sp` | Sub-headings |
| `bodyLarge` | Plus Jakarta Sans | Normal | `16 sp / 23 sp` | Composer input & primary copy |
| `bodyMedium` | Plus Jakarta Sans | Normal | `14 sp / 20 sp` | Original source phrase, sample chips, sheet copy |
| `labelLarge` | Plus Jakarta Sans | SemiBold | `14 sp / 18 sp` | Mic buttons, segmented controls, action labels |
| `labelMedium` | Plus Jakarta Sans | SemiBold | `12 sp / 16 sp` | Direction badges (`EN → DE`), status pills |
| `labelSmall` | Plus Jakarta Sans | Medium | `11 sp / 14 sp` | Timestamps, formality chip (`Du`/`Sie`), `On-device` badge |

---

## 5. Layout, Spacing & Adaptive Behavior

- **Grid:** Built on an **8 dp** base spacing rhythm (`4 dp` tight, `8 dp` compact, `12–16 dp` standard gutter, `20–24 dp` section breathing room).
- **Edge-to-Edge:** `enableEdgeToEdge()` is active with explicit `statusBarsPadding()`, `navigationBarsPadding()`, and `imePadding()` applied to chrome and overlays so controls never clip behind notches, gesture bars, or the soft keyboard.
- **Large-Screen Restraint:** Conversation history, banners, and empty state sit inside `BoxWithConstraints` constrained to `Modifier.widthIn(max = 680.dp)` centered horizontally for tablets and unfolded foldables.

---

## 6. Component Specifications

### Top Bar (`BruckeTopBar`)
- **Primary Row:** Interlocking ring mark + `Brücke` (`EN ⇄ DE`), animated **`Du | Sie` pill toggle**, **Face-to-Face flip icon**, and **Clear conversation icon** (dimmed/disabled when empty).
- **Utility Strip:** Left-aligned **`Cloud` / `Offline` status pill** (opens `OfflineSettingsSheet`, appends `!` when offline pack is missing); right-aligned **`EN·US` / `EN·UK` accent toggle** and **Auto-Speak mute icon**.

### Translation Message Bubbles (`TranslationMessageBubble`)
- **Alignment & Corners:**
  - English source → **Start (left)** aligned, teal tint, sharp bottom-start tail corner (`6 dp`, others `20 dp`).
  - German source → **End (right)** aligned, amber tint, sharp bottom-end tail corner (`6 dp`, others `20 dp`).
- **Width:** `widthIn(min = 210.dp, max = 340.dp)` with `fillMaxWidth(0.88f)`.
- **Internal Anatomy:**
  1. Metadata row: colored dot + `EN → DE` / `DE → EN` + (`Du`/`Sie` chip in Cloud mode **or** `On-device` chip in Offline mode) + `HH:mm` timestamp + Copy & Replay/Stop actions.
  2. Translated phrase (`Outfit`, high contrast).
  3. Subtle `1 dp` tinted horizontal divider.
  4. Original source phrase (`Plus Jakarta Sans`, `76%` opacity).

### Bottom Recording Dock (`TranslatorBottomDock`)
- **Mode Switcher:** Segmented pill toggling **Auto** and **Split**.
- **Auto Mode:** Centered `64 dp` circular mic button inside an `86 dp` pulsing amplitude ring (halo echoes English teal when idle, expands with Pulse Coral while recording).
- **Split Mode:** Side-by-side `66 dp`-tall rounded buttons (`20 dp` radius): **Speak English** (teal) and **Deutsch sprechen** (amber).
- **Live Feedback Strip:** Expandable caption bar renders real-time partial transcripts during offline dictation; recording timer shows when capturing raw audio via `MediaRecorder`.
- **Keyboard Fallback:** Expandable `OutlinedTextField` composer (`Send` IME action) slides cleanly above the mode row.

### Face-to-Face Mode (`FaceToFaceView`)
- **Top Half (`weight(1f)`):** German partner pane rotated **`180°`** (`graphicsLayer { rotationZ = 180f }`), warm amber wash, `statusBarsPadding()` applied at the physical top before rotation so the camera notch never obscures content.
- **Center Bridge Bar:** Exit flip icon, `Face-to-Face` label, shared `Du | Sie` pill, and Clear button.
- **Bottom Half (`weight(1f)`):** Upright English user pane, teal wash, `navigationBarsPadding()` at the physical bottom.

### Offline Settings Sheet (`OfflineSettingsSheet`)
- Material 3 `ModalBottomSheet` (`skipPartiallyExpanded = true`, `28 dp` top corners).
- Displays live connectivity status, **Offline-Only Mode** switch, **English ⇄ German Pack** card (`Checking`, `Not downloaded`, `Downloading`, `Ready`, `Error`) with Download/Remove buttons, and transparent notes covering neutral German phrasing and system offline speech packs.

---

## 7. Motion & Micro-Interactions

- **Screen Switch (`Chat ↔ Face-to-Face`):** Crossfade via `AnimatedContent`.
- **Formality Pill (`Du | Sie`):** Spring-driven thumb slide (`Spring.StiffnessMediumLow`).
- **Recording Ring:** Amplitude-coupled spring scale (`1f + amplitude * 0.22f` in Auto mode; `1f + amplitude * 0.05f` in Split mode).
- **State Colors:** Smooth `animateColorAsState` transitions across mic buttons, replay icon fills, and mode tabs.
- **Translating Indicator:** Staggered three-dot infinite opacity wave colored English Teal → Baltic Navy → German Amber.
- **Banners & Composer:** `expandVertically() + fadeIn()` / `shrinkVertically() + fadeOut()`.

---

## 8. Accessibility & Testability

- **Minimum Touch Targets:** Every interactive control — including compact badges, `Du | Sie`, `EN·US`, `Cloud/Offline`, sample chips, replay, copy, and clear buttons — preserves a **48 × 48 dp** hit target using unsized Material `IconButton`s or `Modifier.minimumInteractiveComponentSize()` placed before visual sizing and click modifiers.
- **Content Descriptions:** All icon buttons, status pills, mode icons, and the welcome illustration provide meaningful localized `contentDescription` strings (`strings.xml`).
- **Semantic Test Tags:** All key interactive controls declare deterministic `snake_case` `Modifier.testTag(...)` identifiers (e.g., `auto_mic_button`, `speak_english_button`, `speak_german_button`, `formality_toggle`, `flip_screen_button`, `offline_settings_button`, `offline_only_switch`, `download_offline_pack_button`, `f2f_german_mic_button`, `f2f_english_mic_button`).
- **Dynamic Type:** All text sizes use `sp` so system font scaling works naturally without clipped bubbles or buttons.
