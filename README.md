# OmniSlate

**OmniSlate** is a native Android tabletop sandbox and peer-to-peer multiplayer card game client built with Jetpack Compose. Play solo goldfishing or 2–4 player matches with an offline Scryfall Oracle card database, multi-format deck import/export, serverless WebRTC multiplayer, and deep visual and tactile customization.

---

## Download

Grab the latest pre-built Android APK from the [GitHub Releases](https://github.com/Pete-19/OmniSlate/releases/latest) page:

1. Download the `OmniSlate-v*.apk` file on your Android device (Android 8.0 / API 26 or newer).
2. Open the downloaded `.apk` and allow installation from your browser/file manager if prompted.
3. Launch **OmniSlate**. The first launch automatically downloads and indexes the Scryfall Oracle catalog. The home checklist shows when cards are ready for offline searches and deck imports. To retry, open **Cards & DB** and tap **Sync Now**.

---

## Features

### Tabletop Sandbox & Match Engine
- **Practice controls** — Tap the target icon on Home or choose **Practice controls** from the Quick Tour or **Controls & Help**. Pick **Card gestures**, **Phases & targeting**, **Mana & stack**, or **Life totals**. Each topic opens on a prepared tabletop. Tap **Topics** to switch at any time, or **Repeat** to run through the same controls again. Practice leaves decks, drafts and saved matches unchanged.
- **Synced practice cards** — The exercises use six cards from the local Oracle database. If sync is still running, leave the prompt open to start automatically. After sync, practice works offline with card details in place of uncached art. Tap the cards icon or hold a highlighted card to read its Oracle text.
- **Full Zone & Card Controls:** Drag, position, tap/untap, flip/transform (DFC), stack, bounce, tuck, exile, and inspect cards across Battlefield, Hand, Library, Graveyard, Exile, and Command Zone.
- **Clean Hand Spread & Inspector:** Focused spread view for your hand and an interactive card inspector with half-and-half split `−` / `+` counter pills for Loyalty, Charge, Stun, Shield, `+1/+1`, and custom counters.
- **Match Utilities:** Mulligan, Scry, Surveil, library search, token search & spawning, lockable mana pool, life & Partner commander damage tracking, dice/coin tools, undo history, and persistent match save/resume.
- **Smooth Loading Feedback:** Animated card-orbit loading indicators for deck parsing, Oracle syncing, and match setup.

### Peer-to-Peer Multiplayer (2–4 Players)
- **Connection feedback** — If the host is away or a move goes unconfirmed for 2.5 seconds, the turn timer temporarily shows **SYNC…**. The board retries automatically. Tap the badge as usual for the existing action log.
- **Move recovery** — Guests see their taps immediately. The app sends moves in order and retries with the same ID. A rejected move rolls back. Undo becomes available again when the host catches up. If 32 actions are pending, **WAIT** means new moves are paused until the host replies.
- **Serverless WebRTC Networking:** Direct peer-to-peer state sync over WebRTC DataChannels (`stream-webrtc-android`) with friend codes, host/guest lobby rooms, and multi-player match resume coordination.
- **In-Match Table Communication:** Built-in room chat with top popup notifications, subtle double-pulse haptic nudges on incoming messages, private draw logs, and multiplayer undo rules.

### Deck Builder & Offline Scryfall Oracle DB
- **Offline deck art** — Equip a deck, expand **Test Deck Options** on the Active Deck card, and select **Offline Deck Art → Download**. Confirm to cache unique Scryfall images for resolved cards, including selected printings, sideboard cards and reverse faces. Keep the app open until the download finishes. You can cancel or retry partial downloads. Images share a 250 MB cache and can be evicted. **Settings → Storage & Cache** stops any current batch and clears the image cache.
- **Missing images** — Local card details remain visible while artwork loads or if it fails. Hold a face-up card to inspect it. Hidden cards stay concealed.
- **Offline card database** — The app downloads a compressed catalog to temporary cache storage, then imports it in a single Room transaction. Interrupted updates leave the previous catalog and search index available. Refreshes skip unchanged cards and preserve open drafts and sideboard swaps.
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
│   └── remote/                      # Scryfall downloads, OracleCardImporter and precon data
├── domain/
│   └── deck/                        # Multi-format DeckParser, DeckFormatValidator, OracleDbFilter
├── game/
│   └── model/                       # GameModels, GameAction, deterministic GameReducer
└── ui/
    ├── MainViewModel.kt             # Activity-scoped dependencies, startup and theme coordination
    ├── SettingsStore.kt             # SharedPreferences, custom themes and playmat files
    ├── OracleCatalog.kt             # Update checks, sync state and offline card count
    ├── CatalogSearch.kt             # On-demand DB Search and current result page
    ├── LoadingController.kt         # Shared progress overlay and operation priority
    ├── HomeScreen.kt                # Home hub
    ├── home/                        # Deck showcase, saved decks and settings dialogs
    ├── DeckBuilderScreen.kt         # Deck studio and card browser entry point
    ├── deck/                        # Editor, library, imports, backups, precons and their controls
    ├── TabletopScreen.kt            # Board layout, gestures and overlay coordination
    ├── tabletop/                    # Hand, lanes, HUD, inspector, dialogs and lifecycle effects
    ├── practice/                    # Tabletop control topics, Oracle card lookup and gesture highlights
    ├── session/                     # Game session, lobby, friends, board sync and match setup
    ├── GameRoomScreen.kt            # Active multiplayer room shell
    ├── MultiplayerLobbyScreen.kt    # Host/join lobby & match resume flows
    ├── LobbyRoomComponents.kt       # Reusable lobby, seat, and friend components
    ├── ArenaUiComponents.kt         # Navigation, sections, selectors and status pills
    └── theme/                       # App/tabletop themes, 21 playmat textures, palette extractor & color picker
```

> **Note:** A companion desktop client is maintained on the [`Desktop`](../../tree/Desktop) branch.

### State ownership

`MainViewModel` creates the controllers once per activity lifecycle and supplies their coroutine scope. Screens observe their state flows. Returning from the lobby or rotating the screen keeps the same draft and match. Temporary dialogs and targeting selections stay in the tabletop composition.

- `DeckEditor` owns the draft. `DeckLibrary` coordinates the equipped deck, saved decks and session sideboard. Changes to the equipped deck refresh the room summary through a callback.
- `GameSession` coordinates navigation, WebRTC callbacks, invites, resume and match launch. `LobbyController` handles seats, readiness, chat and deck summaries. `MatchController` handles the active board, clock, undo and saves.
- `PendingGuestActions` keeps unacknowledged actions in send order. Guests replay them over the host snapshot for display and save the authoritative board.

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
4. Run the catalog, navigation, guided practice and solo-match checks on a clean Android emulator:
   ```bash
   ./gradlew :app:connectedGithubDebugAndroidTest
   ```
   The catalog tests use synthetic data and an isolated Room database. The practice tests import fixture cards into an in-memory database. They cover sync availability, topic selection, gestures, both stack actions, replay, activity recreation, and preservation of existing game state. The solo match test checks that the live timer advances without replacing the board, then verifies undo, save and resume. It skips installations with existing saves because starting a new solo game replaces the solo save.

---

## Reporting a problem

Open **Settings → Report a bug**. Edit the local draft, which starts with the app version, edition, Android version and three prompts. **Copy report** copies it to the system clipboard. **Open GitHub** opens a blank issue. Paste the report and review it before submitting. Issues are public. The app never attaches game logs, decklists, invites or player identifiers to reports.

## Testing and store materials

The reconnect stress tests simulate dropped messages, missed acknowledgements and delayed retries with the production codec, game reducer and per-seat queues. The Android [peer session test](app/src/androidTest/java/com/omnislate/app/PeerSessionTest.kt) connects two native WebRTC endpoints on one device, exchanges a lobby snapshot and a life change, and rejoins the same seat with a fresh endpoint. It uses manual signaling without a friend identity or external ICE servers. It skips when no network interface is active. Live network handoffs still need verification on separate devices. Android tests use an intercepted image request and a temporary cache to verify offline reads.

See [Play Store materials](play-store-assets/README.md) for the listing draft, phone screenshots and instructions for reproducing the staged captures.

## Privacy Policy & License

- **Privacy Policy:** See [PRIVACY.md](PRIVACY.md) for details on local storage, Scryfall & WebRTC requests, and Google Play ad consent.
- **License:** Copyright © 2026 Pete-19 — **All Rights Reserved** (see [LICENSE](LICENSE)). Third-party open-source library notices are available in-app under **Settings → About, Privacy & Licenses**.

## Attribution & Disclaimer

- Card metadata and imagery are fetched from [Scryfall](https://scryfall.com/).
- OmniSlate is an independent, unofficial fan project and is not affiliated with, endorsed, sponsored, or specifically approved by Wizards of the Coast.
