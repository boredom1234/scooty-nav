# Scooty Nav

A handlebar display for Google Maps navigation.

An Android app reads the live guidance from Google Maps and sends it over Bluetooth Low Energy to a
small ESP32-S3 screen. The phone can stay in a pocket with the screen off; the display shows the next
turn, the distance, the street name, the ETA, the current time and the phone battery. An optional
caller screen shows who is calling while the phone rings.

```
Google Maps notification
        │
        ▼
Android app (Kotlin)                ESP32-S3 firmware
parse → encode → BLE write  ──────▶  decode → 128x160 TFT
```

## Hardware

| Part | Detail |
| --- | --- |
| Board | ESP32-S3 DevKit (8 MB PSRAM) |
| Display | 1.8" ST7735, 128x160 IPS TFT |
| Connection | Bluetooth Low Energy |

Wiring, display to ESP32-S3:

| Display | ESP32-S3 |
| --- | --- |
| VCC | 3V3 |
| GND | GND |
| SCL / SCK | GPIO 12 |
| SDA / MOSI | GPIO 11 |
| CS | GPIO 10 |
| DC / A0 | GPIO 9 |
| RESET | GPIO 8 |
| LED | 3V3 |

The panel is initialised with `INITR_BLACKTAB`.

## What it shows

```
 2..12    18m     14:20 87%        14:35      trip time, phone status, arrival
16..112   ◀ 96 px arrow                        next maneuver
115..139  300 m                                distance to the turn
140..152  Outer Ring Rd                        street, scrolls if long
```

- The arrow comes from Google Maps itself, so roundabouts, merges and forks are all covered.
- The display can be mounted either way up; the **Upside down** switch on the HUD screen flips it and
  the setting is remembered by both the phone and the display.
- The top strip shows the phone's current time and battery alongside the trip duration and ETA,
  including while connected and waiting for navigation. It clears when the link is stale or gone.
- With **Caller name** enabled in the app, an incoming call shows the caller name or number. During
  navigation it alternates three seconds of caller with three seconds of live guidance, so the route
  stays visible. Works with Samsung Phone cellular calls and call-style VoIP notifications. This
  optional feature asks for Phone state and Contacts permissions when enabled.
- Anything wider than the screen scrolls instead of being cut off.
- The display shows `NO PHONE`, `READY`, `REROUTING`, `ARRIVED` and `STALE` as its own states.

## Repository

```
app/                  Expo app with a local Kotlin module
  modules/maps-nav/   notification listener, parser, protocol, BLE link
  src/                screens, components, theme
firmware/scooty_hud/  ESP32 firmware: BLE server and renderer
firmware/reference/   wiring test sketch used during bring-up
tools/                capture redaction and a PC BLE smoke test
docs/                 build plan, protocol, findings
```

## Android app

Requirements: Node 20+, JDK 17, Android SDK with platform-tools, `adb`.

```powershell
cd app
npm install
npx expo prebuild -p android --no-install
cd android
.\gradlew.bat :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

Install `app-release.apk` from `app\android\app\build\outputs\apk\release\`.

On first launch, grant three permissions from the HUD screen:

1. Notification access — lets the app read Google Maps guidance.
2. Bluetooth — lets it talk to the display.
3. Battery exemption — keeps the link alive while riding.

Android blocks notification access for sideloaded apps. If the toggle is greyed out, open App info,
tap the three dot menu, choose **Allow restricted settings**, then try again.

## Firmware

```powershell
arduino-cli compile --fqbn esp32:esp32:esp32s3:PartitionScheme=no_fs firmware/scooty_hud
arduino-cli upload  -p COM3 --fqbn esp32:esp32:esp32s3:PartitionScheme=no_fs firmware/scooty_hud
arduino-cli monitor -p COM3 --config baudrate=115200
```

The `no_fs` scheme gives two 2 MB app slots. It must be flashed once over USB; after that the device
can update itself over Wi-Fi.

### Firmware updates over Wi-Fi

1. Download the `.bin` from the GitHub releases page, before joining the HUD network.
2. In the app, open **Diagnostics → Firmware update** and tap **Enable OTA mode**.
3. Join `ScootyHUD-OTA` on the phone and open `http://192.168.4.1`.
4. Choose the `.bin` and upload. The HUD restarts when it finishes.

The access point is open and turns itself off after three minutes. Turn mobile data off if the page
does not load.

Library versions are pinned in `firmware/scooty_hud/sketch.yaml`.

Serial commands, for testing without the phone:

| Command | Effect |
| --- | --- |
| `T L 300m Outer Ring Rd` | simulate navigation |
| `T SL 120m Main Rd` | slight left (`SL`, `SR`, `L`, `R`, `XL`, `XR`, `U`, `O`) |
| `X` | reroute |
| `A` | arrived |
| `C` | back to ready |
| `P 14:20 87` | simulate phone clock and battery |
| `R Rahul` | simulate caller; `R` alone clears |
| `G` | calibration grid |
| `Q` | simulate a disconnect |

## Bluetooth protocol

Service `6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10`, characteristic
`6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10`, device name `ScootyHUD`.

Frame types: `NAV_STATE`, `TRIP`, `ICON_CHUNK`, `CLEAR`, `HELLO`, `PING`, `SETTINGS`, `OTA`,
`PHONE_STATUS`, `CALLER`. The full byte layout and golden frames are in
[`docs/protocol.md`](docs/protocol.md).

## Diagnostics

The app has a Diagnostics tab with the last 300 log events, capture controls, the test frames and the
exact `adb` commands.

```powershell
adb pull /sdcard/Android/data/io.github.boredom1234.scootynav/files/logs
adb pull /sdcard/Android/data/io.github.boredom1234.scootynav/files/captures
```

To test the display without the phone, `tools/ble-smoke.py` writes a real icon and navigation frame
over Bluetooth:

```powershell
pip install bleak
python tools\ble-smoke.py --hold 5
```

## Tests and checks

```powershell
cd app
npx tsc --noEmit
cd android
.\gradlew.bat :maps-nav:testDebugUnitTest
```

Parser and protocol tests run against redacted fixtures captured from a real phone. To regenerate
them from a fresh capture set:

```powershell
node tools\redact-captures.mjs <captures-dir> app\modules\maps-nav\fixtures
```

## Status

Working end to end on a Galaxy S24 with Google Maps 26.49 and an ESP32-S3:

- live parsing of the Maps navigation notification
- BLE link with automatic reconnect
- 96x96 maneuver icons
- all display states and the serial simulator

Still to do: a full 20 km ride test, background hardening on Samsung, and the enclosure and power
for the scooty.
