# OmniSlate store materials

[Listing draft](listing.md) · [App icon](icon-512x512.png) · [Feature graphic](feature-graphic-1024x500.png)

## Phone screenshots

The [originals](screenshots/) are unedited captures from the Play debug app on a dedicated Android emulator. The [captioned set](captioned/) places each full display below a short headline. Both sets use staged player names and board positions. The four-player table uses four Commander 2017 decks. The combat scene uses two 60-card decks.

| Scene | Original | Captioned | What to look for |
| --- | --- | --- | --- |
| Multiplayer | [01](screenshots/01-commander.jpg) | [01](captioned/01-commander.jpg) | Four players with the local hand collapsed to expose the board |
| Combat | [02](screenshots/02-combat.jpg) | [02](captioned/02-combat.jpg) | Baneslayer Angel blocks Questing Beast and Ajani’s Pridemate blocks Scavenging Ooze |
| Hand | [03](screenshots/03-hand.jpg) | [03](captioned/03-hand.jpg) | Seven cards from Draconic Domination and the touch actions for each |
| Inspector | [04](screenshots/04-inspector.jpg) | [04](captioned/04-inspector.jpg) | The Ur-Dragon’s abilities, targeting, attachments and counters |
| Deck builder | [05](screenshots/05-studio.jpg) | [05](captioned/05-studio.jpg) | The complete 100-card Draconic Domination deck in Details view |
| Customization | [06](screenshots/06-customize.jpg) | [06](captioned/06-customize.jpg) | The in-match playmat picker with Classic Felt selected |

![Four-player Commander table](captioned/01-commander.jpg)

## Publication review

Local drafts only. OmniSlate is unofficial and is independent of Wizards of the Coast. Card images and text belong to their respective owners. Check permission for promotional use before publishing. [Google Play’s intellectual property policy](https://support.google.com/googleplay/android-developer/answer/9888072?hl=en) covers store listings, and [Wizards’ Fan Content Policy](https://company.wizards.com/en/legal/fancontentpolicy) has restrictions on use in games. These captures do not establish permission. Also review the [preview asset guidance](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en) before release.

## Reproduce the captures

The opt-in [Android test](../app/src/androidTest/java/com/omnislate/app/StoreScreenshots.kt) uses the production importer with an in-memory database. The December 14, 2026 Oracle snapshot contained 39,414 cards. The count may change in later snapshots. [StoreMatches](../app/src/androidTest/java/com/omnislate/app/StoreMatches.kt) uses the original Commander 2017 printing IDs from the decklists, including Cultivate #147 and Kindred Discovery #11. Visible combat cards have fixed printing IDs. These choices affect only the store captures. [StoreListing](../app/src/androidTest/java/com/omnislate/app/StoreListing.kt) adds the captions in the test APK. The test reads the four [MTGJSON](https://mtgjson.com/) decks and verifies that each has one commander and 99 other cards. Normal test runs use generated cards offline and save no screenshots.

Use a clean emulator with internet access and no personal data or notifications. The opt-in test captures the whole display. Set `ANDROID_SERIAL` to that emulator and run the following from the project root in Bash with the Android platform tools on PATH.

```bash
set -eu
: "${ANDROID_SERIAL:?Select a dedicated test emulator}"
adb emu avd name
./gradlew :app:assemblePlayDebug :app:assemblePlayDebugAndroidTest
adb install -r -t app/build/outputs/apk/play/debug/app-play-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/play/debug/app-play-debug-androidTest.apk

input=$(mktemp -d)
curl -fsS -A 'OmniSlate/1.0' -H 'Accept: application/json' \
  https://api.scryfall.com/bulk-data/oracle-cards -o "$input/bulk.json"
url=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["jsonl_download_uri"])' "$input/bulk.json")
[[ "$url" == https://data.scryfall.io/oracle-cards/* ]]
curl -fsS -A 'OmniSlate/1.0' "$url" -o "$input/oracle.jsonl.gz"
for deck in DraconicDomination VampiricBloodlust FelineFerocity ArcaneWizardry; do
  curl -fsS -A 'OmniSlate/1.0' "https://mtgjson.com/api/v5/decks/${deck}_C17.json" -o "$input/$deck.json"
done
adb shell run-as com.omnislate.app mkdir -p cache/store-input
for file in oracle.jsonl.gz DraconicDomination.json VampiricBloodlust.json FelineFerocity.json ArcaneWizardry.json; do
  adb shell -T "run-as com.omnislate.app sh -c 'cat > cache/store-input/$file'" < "$input/$file"
done

output=$(mktemp -d)
mkdir -p "$output/screenshots" "$output/captioned"
adb shell wm fixed-to-user-rotation enabled
trap 'adb shell wm fixed-to-user-rotation default; adb shell wm user-rotation free; adb shell wm size reset; adb shell wm density reset' EXIT
adb shell wm size 1080x1920
adb shell settings put system accelerometer_rotation 0
capture_omnislate() {
  local mode=$1 dpi=$2 rotation=$3
  shift 3
  adb shell wm density "$dpi"
  adb shell wm user-rotation lock "$rotation"
  sleep 2
  adb shell am instrument -w -e screenshots "$mode" -e class com.omnislate.app.StoreScreenshots \
    com.omnislate.app.test/androidx.test.runner.AndroidJUnitRunner | tee "$output/$mode-$dpi.log"
  grep -q 'OK (1 test)' "$output/$mode-$dpi.log"
  for shot in "$@"; do
    adb exec-out run-as com.omnislate.app cat "cache/$shot.jpg" > "$output/screenshots/$shot.jpg"
    adb exec-out run-as com.omnislate.app cat "cache/listing-$shot.jpg" > "$output/captioned/$shot.jpg"
  done
}
capture_omnislate table 320 1 01-commander 02-combat 04-inspector 06-customize
capture_omnislate table 232 1 03-hand
capture_omnislate studio 320 0 05-studio
echo "Review both sets of six JPEGs in $output"
```

The hand uses a wider layout at 232 dpi so all seven cards fit across the screen. The other captures use 320 dpi. Review the images for missing art, notifications and orientation before replacing any listing files.
