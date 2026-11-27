# OmniSlate

**OmniSlate** is a native Android tabletop sandbox and peer-to-peer multiplayer card game client built with Jetpack Compose. Play solo goldfishing or 2–4 player matches with an offline Scryfall Oracle card database, multi-format deck import/export, serverless WebRTC multiplayer, and deep visual and tactile customization.

---

## Download

Grab the latest pre-built Android APK from the [GitHub Releases](https://github.com/Pete-19/OmniSlate/releases/latest) page:

1. Download the `OmniSlate-v*.apk` file on your Android device (Android 8.0 / API 26 or newer).
2. Open the downloaded `.apk` and allow installation from your browser/file manager if prompted.
3. Launch **OmniSlate** — on first launch, sync the Scryfall Oracle database from the home screen to enable offline card lookup and deck imports.

---

## Features

### Tabletop Sandbox & Match Engine
- **Full Zone & Card Controls:** Drag, position, tap/untap, flip/transform (DFC), stack, bounce, tuck, exile, and inspect cards across Battlefield, Hand, Library, Graveyard, Exile, and Command Zone.
- **Clean Hand Spread & Inspector:** Focused spread view for your hand and an interactive card inspector with half-and-half split `−` / `+` counter pills for Loyalty, Charge, Stun, Shield, `+1/+1`, and custom counters.
- **Match Utilities:** Mulligan, Scry, Surveil, library search, token search & spawning, lockable mana pool, life & Partner commander damage tracking, dice/coin tools, undo history, and persistent match save/resume.
- **Smooth Loading Feedback:** Animated card-orbit loading indicators for deck parsing, Oracle syncing, and match setup.

### Peer-to-Peer Multiplayer (2–4 Players)
- **Serverless WebRTC Networking:** Direct peer-to-peer state sync over WebRTC DataChannels (`stream-webrtc-android`) with friend codes, host/guest lobby rooms, and multi-player match resume coordination.
- **In-Match Table Communication:** Built-in room chat with top popup notifications, subtle double-pulse haptic nudges on incoming messages, private draw logs, and multiplayer undo rules.

### Deck Builder & Offline Scryfall Oracle DB
- **Offline Card Database:** Streams and indexes Scryfall Oracle bulk data into a local Room database with rich filtering by name, color identity, mana value, type, rules text, and format legality.
- **Multi-Format Import & Export:**
  - Plaintext (MTGA, Moxfield, Archidekt) & URL decklist imports
  - Cockatrice XML (`.cod`)
  - MTGO XML (`.dek`)
  - Magic Workstation (`.mwDeck` / `.dec`)
  - JSON (`.json`) and CSV (`.csv`)
- **Format Validation:** Built-in deck validation for **Commander (EDH)**, **Standard**, **Modern**, **Pioneer**, **Pauper**, **Legacy / Vintage**, **Brawl**, and **Casual / Freeform**.
- **User-Space Deck Backups:** Automatic backup and restore to a user-selected storage folder via Android's Storage Access Framework.

### Themes, Playmats & Tactile Customization
- **Playmat Backdrops & Surface Textures:** Defaults to your active deck's Commander / Cover Card art as the tabletop backdrop, layered with **21 fine-scale procedural surface textures** (LGS Felt, Pebbled Leather, Fine Wood Grain, CRT Scanlines, Carbon Fiber, Linen Canvas, Brushed Metal, Slate Speckle, Diamond Knurl, Dot Matrix, Dragon Scales, and more) with adjustable intensity.
- **Themes & Sleeves:** Built-in themes, custom color picker & palette extraction, per-deck theme profiles, and selectable card sleeve styles.
- **Tactile & Visual Touch Feedback:** Configurable **Haptic Strength** (`15%–100%`), **Tap Ripple Intensity** (`20%–150%`), **6 Tap Ripple Styles** (*Glow Ring*, *Double Wave*, *Spark Burst*, *Arcane Diamond*, *Hex Pulse*, *Soft Bloom*), and an interactive preview pad directly inside Settings.

---

## Tech Stack

| Category | Libraries / Tools |
| --- | --- |
| **Language & UI** | Kotlin `2.2.10`, Jetpack Compose (`2026.02.01` BOM), Material 3 |
| **Build System** | Android Gradle Plugin `9.5.3`, KSP `2.3.14`, Java 11 |
| **Persistence** | AndroidX Room `2.8.5`, SharedPreferences, SAF user backups |
| **Networking & P2P** | Ktor Client `3.1.1` (OkHttp), Stream WebRTC Android `1.3.10`, Kotlinx Serialization `1.8.0` |
| **Image Loading** | Coil 3 (`3.1.0`) with OkHttp network fetcher |
| **Android SDK** | `minSdk 26`, `compileSdk 37`, `targetSdk 37` |

---

## Project Structure

```text
app/src/main/java/com/omnislate/app/
├── MainActivity.kt                  # App entry point, Coil setup, root touch-feedback & loader overlays
├── data/
│   ├── local/                       # Room database (ArenaDatabase, CardDao, OracleCard)
│   ├── network/                     # WebRTC P2P manager, lobby models, signaling codec, resume coordinator
│   ├── persistence/                 # Match persistence, friends repository, user-space deck backup manager
│   └── remote/                      # Scryfall Oracle bulk data syncer
├── domain/
│   └── deck/                        # Multi-format DeckParser, DeckFormatValidator, OracleDbFilter
├── game/
│   └── model/                       # GameModels, GameAction, deterministic GameReducer
└── ui/
    ├── HomeScreen.kt                # Home hub, deck showcase, Settings dialog & feedback preview
    ├── TabletopScreen.kt            # Interactive tabletop playmat, zones, HUD & gestures
    ├── TabletopModals.kt            # Card inspector, hand spread, zone browsers, token/counter modals
    ├── Slice1Screen.kt              # Deck builder & Oracle card browser
    ├── GameRoomScreen.kt            # Active multiplayer room shell
    ├── MultiplayerLobbyScreen.kt    # Host/join lobby & match resume flows
    ├── LobbyRoomComponents.kt       # Reusable lobby, seat, and friend components
    ├── ArenaUiComponents.kt         # Shared components, loaders, chat banners, haptics & tap ripples
    ├── MainViewModel.kt             # Central UI state, settings, deck, and match orchestration
    └── theme/                       # App/tabletop themes, 21 playmat textures, palette extractor & color picker
```

> **Note:** A companion desktop client is maintained on the [`Desktop`](../../tree/Desktop) branch.

---

## Getting Started

### Prerequisites
- **Android Studio** (supporting AGP `9.5.3` and Android SDK 37)
- **JDK 11+** (or Gradle toolchain auto-provisioning)
- An Android device or emulator running **Android 8.0 (API 26)** or higher

### Build & Run
1. Clone the repository:
   ```bash
   git clone https://github.com/Pete-19/OmniSlate.git
   cd OmniSlate
   ```
2. Open the project in Android Studio and run the `:app` configuration, or build from the command line:
   ```bash
   # Ad-free GitHub edition (default flavor)
   ./gradlew :app:assembleGithubDebug
   ./gradlew :app:assembleGithubRelease

   # Play Store edition (AdMob + UMP consent; uses Google test ad IDs in debug)
   ./gradlew :app:assemblePlayDebug
   ./gradlew :app:bundlePlayRelease
   ```
3. Run the unit test suite:
   ```bash
   ./gradlew :app:testGithubDebugUnitTest :app:testPlayDebugUnitTest
   ```

---

## Privacy Policy & License

- **Privacy Policy:** See [PRIVACY.md](PRIVACY.md) for details on local storage, Scryfall & WebRTC requests, and Google Play ad consent.
- **License:** Copyright © 2026 Pete-19 — **All Rights Reserved** (see [LICENSE](LICENSE)). Third-party open-source library notices are available in-app under **Settings → About, Privacy & Licenses**.

## Attribution & Disclaimer

- Card metadata and imagery are fetched from [Scryfall](https://scryfall.com/).
- OmniSlate is an independent, unofficial fan project and is not affiliated with, endorsed, sponsored, or specifically approved by Wizards of the Coast.
