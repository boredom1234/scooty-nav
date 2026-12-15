# AGENTS.md

Guide for anyone — human or agent — changing this repository.

## What this project is

An Android app reads Google Maps navigation from the phone's notification and sends it over BLE to an
ESP32-S3 that drives a 128x160 TFT on a scooty handlebar.

```
Notification listener → parser → protocol encoder → BLE → firmware parser → TFT
```

## Read before changing anything

1. [`PLAN.md`](PLAN.md) — the decisions taken beyond the original plan.
2. [`docs/protocol.md`](docs/protocol.md) — the wire format and golden frames.
3. [`docs/clean-ui-ux-guide.md`](docs/clean-ui-ux-guide.md) — the design rules for the app.
4. [`docs/captures/FINDINGS.md`](docs/captures/FINDINGS.md) — what Google Maps actually sends.

`docs/Scooty Nav HUD Build Plan.md` is the original brief. **Do not edit it.**

## Rules

- No new dependency without asking. The allowed app dependencies are Expo, React Native,
  `expo-build-properties`, `expo-dev-client` and the local module. Test-only JUnit and org.json are fine.
- Keep files under ~300 lines. If a file grows past that, split it by responsibility.
- Prefer simple code over clever code. No comments unless the reason is not obvious.
- Delete code you replace. No dead branches, no unused constants.
- One commit per logical milestone, only after it builds. Push only when the human asks for it.
- The app and the firmware are versioned together by the protocol. Changing one side means changing
  both, plus `docs/protocol.md`.

## Repository map

```
app/
  App.tsx                     two tabs: HUD and Diagnostics
  src/theme.ts                colour, type, spacing, radius tokens
  src/ui.tsx                  Screen, Card, Button, Pill, Row, ToggleRow, StateView
  src/screens/                HudScreen, DiagnosticsScreen
  src/components/             HudPreviewCard, ConnectCard, PermissionsCard, DiagnosticsCard
  modules/maps-nav/
    src/index.ts              typed JS API and event types
    android/…/MapsNavListenerService.kt   reads Maps notifications
    android/…/NavParser.kt    notification extras → NavSnapshot
    android/…/NavText.kt      distance, ETA and ASCII helpers
    android/…/Protocol.kt     frame encoder
    android/…/PhoneStatus.kt  phone clock and battery reader
    android/…/CallNotification.kt  call notification parsing
    android/…/CallerLabel.kt  caller display label fallback
    android/…/ContactResolver.kt  notified number to contact name lookup
    android/…/CallAlerts.kt   caller alerts and phone state lifecycle
    android/…/BleLink.kt      scan, connect, queued writes, reconnect
    android/…/NavBridge.kt    dedupe, throttle, HELLO, PING, icon chunks
    android/…/NavController.kt  singleton wiring the pieces together
    android/…/NavLog.kt       ring buffer + rolling file
    android/…/CaptureRecorder.kt  raw notification dumps for analysis
    fixtures/                 redacted real captures used by tests
firmware/scooty_hud/
  scooty_hud.ino              BLE setup, frame queue, serial commands
  protocol.h/.cpp             bounds-checked frame parser
  hud.h/.cpp                  layout, marquee, icons, states
  ota.h/.cpp                  Wi-Fi access point and web updater
  version.h                   firmware version string
  test_glyphs.h/.cpp          dev-only maneuver glyphs for the simulator
tools/                        redact-captures.mjs, ble-smoke.py
CHANGELOG.md                  release notes, Keep a Changelog format
.github/workflows/app.yml     app type check, unit tests, APK artifact
.github/workflows/firmware.yml  firmware compile, .bin artifact
```

## App

Data flow lives entirely in Kotlin; the JS UI only reads state and sends commands.

- `MapsNavListenerService` filters to `com.google.android.apps.maps`, captures when enabled, parses,
  and forwards to `NavController`.
- `NavController` owns `Prefs`, `BleLink` and `NavBridge`. It is a singleton because the listener
  service and the UI run in the same process.
- `NavBridge` dedupes by content, caps `NAV_STATE` at 4 per second, sends `TRIP` every 5 s, `PING`
  every 2 s, and sends icon chunks before the state that references them.
- `BleLink` serialises writes: one acknowledged write in flight, then `onCharacteristicWrite` pumps
  the next. Reconnects use a single cancellable timer with backoff.
- Events reach JS through `NavEvents` and `sendEvent`. The module must keep working when JS is dead.

UI rules: use tokens from `theme.ts`, primitives from `ui.tsx`, never a one-off colour or radius.
Every screen needs its idle, loading, empty, error and missing-prerequisite states.

Build and verify:

```powershell
cd app
npx tsc --noEmit
cd android
.\gradlew.bat :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

## Firmware

- Board `esp32:esp32:esp32s3`, libraries pinned in `sketch.yaml`.
- `scooty_hud.ino` owns BLE and the frame queue; `hud.cpp` owns every pixel.
- BLE callbacks only copy frames into a FreeRTOS queue. All drawing happens in `loop()`.
- Layout constants live at the top of `hud.cpp`: top row, icon box, hero band, street band.
- Every text band scrolls when it does not fit. Never shrink a font to make something fit.
- Icons are 96x96, 1 bit per pixel, 1152 bytes, sent as seven chunks. The final chunk is shorter; the
  parser must accept that.
- `test_glyphs.cpp` builds the dev-only glyphs used by the serial simulator and the app test frames.
  Real navigation icons come from Google Maps as bitmaps.

```powershell
arduino-cli compile --fqbn esp32:esp32:esp32s3:PartitionScheme=no_fs firmware/scooty_hud
arduino-cli upload  -p COM3 --fqbn esp32:esp32:esp32s3:PartitionScheme=no_fs firmware/scooty_hud
arduino-cli monitor -p COM3 --config baudrate=115200
```

## Protocol changes

1. Edit `docs/protocol.md` first, including a golden frame.
2. Update `Protocol.kt` and `protocol.cpp` in the same commit.
3. Bump the version byte in `HELLO` for breaking changes.
4. Add or update a test in `app/modules/maps-nav/android/src/test/`.

## Versioning and releases

One SemVer tag covers both sides: `vMAJOR.MINOR.PATCH`.

- App version: `app/app.json` `expo.version`, with `expo.android.versionCode` increasing by one on
  every release and never reused. Keep `app/package.json` on the same version.
- Firmware version: `firmware/scooty_hud/version.h`, equal to the tag.
- `CHANGELOG.md` follows Keep a Changelog. Add entries under `[Unreleased]` while working, then move
  them into the new version and date when releasing.
- MAJOR for a breaking change, MINOR for a feature, PATCH for a fix. The `HELLO` version byte still
  changes only for breaking wire changes.

Release checklist:

```powershell
cd app
npx tsc --noEmit
npx expo prebuild -p android --no-install
cd android
.\gradlew.bat :app:assembleRelease

cd ..\..
arduino-cli compile --fqbn esp32:esp32:esp32s3:PartitionScheme=no_fs --output-dir dist firmware/scooty_hud

gh release create vX.Y.Z --verify-tag --title vX.Y.Z --notes-file release-notes.md dist\scootynav-X.Y.Z.apk dist\scooty_hud-X.Y.Z.bin
```

The OTA `.bin` must be built with `PartitionScheme=no_fs`; the default scheme cannot receive it.

Continuous integration follows the same split and only builds what changed:

- `app/**` runs the type check, unit tests and `assembleRelease`, then uploads
  `scootynav-<sha>.apk` (kept 14 days).
- `firmware/**` compiles with `PartitionScheme=no_fs` and uploads `scooty_hud-<sha>.bin` (kept 14 days).
- Both run on pushes to `main`, pull requests and `v*` tags. Publishing a release stays manual.
- The APK is signed with the keystore in the `ANDROID_KEYSTORE_BASE64` secret. When the secret is
  missing (forks), the workflow falls back to a throwaway key so the build still verifies.
- Releases must be signed with the project keystore, `app/credentials/scootynav.keystore`, which is
  what the secret holds. A local `~/.gradle/gradle.properties` that sets `android.injected.signing.*`
  signs local builds with that other key instead, and passing the same values with `-P` breaks the
  expo-constants Gradle script. Build normally, then re-sign with `apksigner` from the Android SDK
  build-tools before installing or releasing:
  `apksigner sign --ks app/credentials/scootynav.keystore --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out signed.apk app-release.apk`.
  Two keys cannot update over each other.

## Common tasks

**Move or resize a band.** Change the constants at the top of `hud.cpp` only. Bands are
`kTopY/kTopHeight`, `kIconY`, `kDistanceY/kDistanceHeight`, `kStreetY/kStreetHeight`.

**Add a maneuver glyph.** Add a `kGlyph…` id in `test_glyphs.h`, draw it in `buildTestGlyph`, and add
the matching frame in `TestFrames.kt` plus a button in `DiagnosticsCard.tsx`.

**Debug a wrong icon.** Watch the serial log: `icon 0xNN ready` means all chunks arrived,
`icon chunk mismatch` means a chunk was rejected. On the phone, the Diagnostics tab shows whether the
frame was sent and with how many chunks.

**Debug a layout problem.** Send `G` over serial to draw the calibration grid, then photograph the
panel. All 160 rows are visible; a blank band means a drawing bug, not a cropped screen.

**Change text.** Protocol strings are ASCII only. `NavText.normalizeAscii` folds curly quotes,
non-breaking spaces and bullets before encoding.

## Before calling it done

- `npx tsc --noEmit` passes.
- Firmware compiles with no warnings.
- The app runs, connects, and every state is reachable.
- The change works with both the serial simulator and real Google Maps.
- `docs/protocol.md` matches the code.
- App UI changes follow `docs/clean-ui-ux-guide.md`: tokens only, one filled primary action per
  screen, 44px touch targets, labelled controls and designed states.
