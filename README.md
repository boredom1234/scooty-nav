# Scooty Nav HUD

Phone reads Google Maps navigation and drives an ESP32-S3 with a 1.8 inch TFT on the handlebar.

- Build plan (source of truth): [`docs/Scooty Nav HUD Build Plan.md`](docs/Scooty%20Nav%20HUD%20Build%20Plan.md)
- Decisions taken on top of it: [`PLAN.md`](PLAN.md)
- Wire protocol: [`docs/protocol.md`](docs/protocol.md)
- Phase 0 evidence: [`docs/captures/FINDINGS.md`](docs/captures/FINDINGS.md)

## Layout

```
app/                   Expo app (SDK 58) + local Kotlin module
  modules/maps-nav/    Parser, protocol encoder, BLE link, capture, tests, fixtures
  src/                 Screens, UI primitives, theme
  plugins/             Config plugins (signing)
  credentials/         Keystore - gitignored, back it up
firmware/scooty_hud/   BLE peripheral, frame parser, HUD renderer
firmware/reference/    Known-good wiring check from the bring-up
tools/                 Capture redaction and a PC-side BLE smoke test
docs/                  Plan, protocol, findings
```

## Building the app

```powershell
cd app
npm install
npx expo prebuild -p android --no-install
cd android
.\gradlew.bat :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

`prebuild` regenerates `android/`, which is gitignored. The `plugins/withSigning` plugin copies
`credentials/scootynav.keystore` into the generated project as `debug.keystore`, so debug and
release builds share one signature. Never reinstall with a different key: Android forces an
uninstall and the notification-access grant is lost.

## Tests

```powershell
cd app
npx tsc --noEmit
cd android
.\gradlew.bat :maps-nav:testDebugUnitTest
```

Fixtures in `app/modules/maps-nav/fixtures/` are redacted captures of real Google Maps
notifications. Regenerate them from a fresh capture set:

```powershell
node tools\redact-captures.mjs <captures-dir> app\modules\maps-nav\fixtures
```

## Firmware

```powershell
arduino-cli compile --fqbn esp32:esp32:esp32s3 firmware/scooty_hud
arduino-cli upload  -p COM3 --fqbn esp32:esp32:esp32s3 firmware/scooty_hud
arduino-cli monitor -p COM3 --config baudrate=115200
```

Dependencies are pinned in `firmware/scooty_hud/sketch.yaml`.

Serial commands while the monitor is open:

```
T L 300m Outer Ring Rd    simulate navigation
X                         simulate reroute
A                         simulate arrival
C                         clear back to ready
Q                         simulate a disconnect
```

## Testing the BLE link without the phone

```powershell
pip install bleak
python tools\ble-smoke.py --clear
```

The script scans for `ScootyHUD`, writes a real icon, NAV_STATE and TRIP frame, and holds the
display so you can see the arrow, distance and street.

## Captures and logs

Both live in app-specific external storage, which `adb pull` can read even though release builds
are not debuggable:

```powershell
adb pull /sdcard/Android/data/io.github.boredom1234.scootynav/files/captures captures
adb pull /sdcard/Android/data/io.github.boredom1234.scootynav/files/logs
```

The Logs tab shows the same events in-app and prints the exact commands.

Shortcut for the notification permission, if the settings screen misbehaves:

```powershell
adb shell cmd notification allow_listener io.github.boredom1234.scootynav/expo.modules.mapsnav.MapsNavListenerService
```
