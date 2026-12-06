# OmniSlate Privacy Policy

**Effective Date:** December 5, 2026  
**Developer:** Pete-19 (OmniSlate)  
**App Package:** `com.omnislate.app`

OmniSlate is a tabletop card game sandbox designed to keep your decks, settings, and match data on your own device. This Privacy Policy explains what information is stored locally, what third-party services the app connects to, and how the **Google Play Edition** differs from the **GitHub Edition**.

---

## 1. Information Stored Locally on Your Device

OmniSlate does **not** require an account and does **not** operate a central user-data server. The following data is stored locally on your device:
- Saved decks, custom themes, playmat preferences, and app settings
- Saved solo and multiplayer match snapshots
- Local friend codes and display names you choose to save
- Offline Scryfall Oracle card database (Room SQLite) and cached card imagery (up to 250 MB)
- Cached preconstructed deck catalog, set-name lookup map, and recently viewed/imported precon decklists (stored locally to enable fast browsing and re-imports)
- Optional user-selected deck backup files written to a folder you explicitly grant via Android's Storage Access Framework (SAF)

You can clear cached images inside **Settings → Storage & Cache**, or delete all local app data at any time via Android's system **App Info → Storage → Clear storage**.

---

## 2. Third-Party Network Services Used by Core Features

To provide card lookup, deck importing, and peer-to-peer play, the app makes network requests directly from your device to:

- **Scryfall (`api.scryfall.com`, `cards.scryfall.io`):** Used when you sync the offline Oracle card database, look up set names for the Precon Deck Importer, search tokens, or fetch card artwork (including commander/spotlight art crops). Scryfall receives standard network request metadata (such as your IP address and `User-Agent: OmniSlate/1.0`) governed by [Scryfall's Privacy Policy](https://scryfall.com/docs/privacy).
- **MTGJSON (`mtgjson.com`):** Used when you open the Precon Deck Importer to download the public preconstructed deck index (`DeckList.json`) and individual preconstructed decklists (`decks/*.json`) when browsing visible deck boxes, previewing details, or importing a deck. No account or personal user data is sent; standard HTTP request metadata (such as your IP address and `User-Agent`) is received by [MTGJSON](https://mtgjson.com/) and its hosting CDN.
- **External Decklist URLs (Optional):** If you manually paste a public deck URL (e.g., Moxfield or Archidekt) to import a deck, your device fetches that URL directly.
- **Peer-to-Peer Multiplayer (WebRTC):** 2–4 player matches use WebRTC DataChannels (`stream-webrtc-android`) and standard STUN/ICE servers to negotiate direct peer-to-peer connections between players. Match state, player display names, and in-match chat messages are exchanged directly between match participants and are not stored on an OmniSlate server.

---

## 3. Advertising & Consent (Google Play Edition Only)

OmniSlate is distributed in two editions:

### GitHub Edition (Ad-Free)
- Contains **no advertising SDKs**, **no analytics SDKs**, and does **not** request the Android Advertising ID (`AD_ID`) permission.

### Google Play Edition (Ad-Supported)
- Uses **Google AdMob (`Google Mobile Ads SDK`)** to display non-intrusive banner advertisements on menu screens (active tabletop matches remain ad-free) and **Google User Messaging Platform (UMP)** to manage regional privacy consent (GDPR, EEA, UK, and applicable US state privacy laws).
- When displaying ads, Google and its advertising partners may automatically collect and process:
  - **Android Advertising ID (`AD_ID`)** and other device/app identifiers
  - **IP address** (used to estimate general/approximate location and prevent fraud)
  - **Device information & diagnostics** (such as OS version, screen size, crash/performance telemetry)
  - **Ad interaction data** (impressions, clicks, frequency capping)
- Data collected by Google AdMob is governed by [Google's Privacy Policy](https://policies.google.com/privacy) and [How Google uses information from sites or apps that use our services](https://policies.google.com/technologies/partner-sites).

### Managing Your Ad Privacy Choices
- **In-App Consent Form:** In regions where privacy options are required, open **Settings → About, Privacy & Licenses → Manage Ad Privacy Options** to update or withdraw ad personalization consent at any time.
- **Android System Settings:** You can reset or delete your Android Advertising ID at any time under **Android Settings → Privacy / Google → Ads**.

---

## 4. Children's Privacy

OmniSlate is not directed to children under the age of 13 (or the minimum age required to consent to data processing in your country/region). We do not knowingly collect personal information from children.

---

## 5. Changes to This Policy

We may update this Privacy Policy as features or distribution requirements change. Updates will be posted on this page with a revised Effective Date.

---

## 6. Contact

If you have questions or privacy requests regarding OmniSlate, please open an issue on the official repository:  
https://github.com/Pete-19/OmniSlate/issues
