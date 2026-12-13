# Scooty Nav HUD

Phone reads Google Maps navigation and drives an ESP32-S3 with a 1.8 inch TFT on the handlebar.

- Build plan (source of truth): [`docs/Scooty Nav HUD Build Plan.md`](docs/Scooty%20Nav%20HUD%20Build%20Plan.md)
- Decisions taken on top of it: [`PLAN.md`](PLAN.md)
- Wire protocol: [`docs/protocol.md`](docs/protocol.md)

## Layout

```
app/                  Expo app (SDK 58) + local Kotlin module
  modules/maps-nav/   Notification listener, capture, BLE link
  src/                Screens and UI
  plugins/            Config plugins (signing)
  credentials/        Keystore - gitignored, back it up
firmware/scooty_hud/  Arduino sketch for the display (Phase 1)
firmware/reference/   Known-good wiring check from the bring-up
docs/                 Plan, protocol, captures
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

## Capturing Maps notifications

1. Install the app, open it, and grant notification access on the Setup tab.
   On Android 13 and newer a sideloaded app needs App info, the three dot menu,
   "Allow restricted settings" before the toggle becomes usable.
2. Ride with Maps navigating. Recording is on by default in debug builds and off in release builds;
   the Status tab shows the record count and the ride checklist.
3. Pull the records:

```powershell
adb pull /sdcard/Android/data/io.github.boredom1234.scootynav/files/captures captures
```

Captures live in app-specific external storage, so `adb pull` works even though release builds are
not debuggable (`run-as` does not).

Shortcut for the permission, if the settings screen misbehaves:

```powershell
adb shell cmd notification allow_listener io.github.boredom1234.scootynav/expo.modules.mapsnav.MapsNavListenerService
```

adb connects over Wi-Fi on this phone. Run `adb devices` and reconnect over TCP if the ride took
the phone out of range.

## Firmware

Phase 1. Dependencies are pinned in `firmware/scooty_hud/sketch.yaml` once the sketch exists.

```powershell
arduino-cli compile --fqbn esp32:esp32:esp32s3 firmware/scooty_hud
arduino-cli upload -p COM3 --fqbn esp32:esp32:esp32s3 firmware/scooty_hud
```
