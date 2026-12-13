# Scooty Nav HUD: Build Plan

*Android + Expo app, ESP32-S3, 1.8 inch TFT. Prepared 13 Dec 2026. Give this whole document to any coding agent.*

## 0. How agents should use this document

- Read sections 1 to 4 fully, then work on ONE phase at a time (section 5). Stop at the phase's acceptance criteria, report results, and wait for the human.
- Never invent Google Maps view IDs, resource names or notification fields from memory. Phase 0 captures real data from the real phone, and everything later depends on it.
- Keep dependencies minimal (section 10). Ask before adding any package.
- Expo docs are available as Markdown: append .md to any docs.expo.dev URL. Treat the docs, not training memory, as the source of truth. Expo SDK 58 (released 15 Oct 2026, React Native 0.88) is the current SDK at the time of writing.
- Install the Expo agent skills first (section 13).
- Human-only inputs are listed in section 14. If one is missing, ask once, then continue with the stated default.

## 1. Goal and scope

Goal: while the rider navigates with Google Maps on an Android phone, a small ESP32-S3 with a 1.8 inch color TFT on the scooty handlebar shows the next turn in real time: a big maneuver arrow, distance to the turn, street name and ETA. The phone can stay in a pocket or bag with the screen off.

In scope (v1)

- Android companion app built with Expo (development build, TypeScript UI, Kotlin native module).
- ESP32-S3 firmware (Arduino, NimBLE) that receives data over BLE and draws it.
- Personal use, sideloaded APK.

Out of scope (v1)

- Real map tiles (the notification carries no route geometry and the display is only 128x160).
- iPhone support (iOS does not let apps read other apps' notifications).
- Own routing engine, voice, Play Store release.

Assumptions (confirm with the human)

- A1: Android phone, Android 12 or newer.
- A2: Navigation runs in the Google Maps app. The phone screen may be off.
- A3: Hardware already verified with the test sketch: ESP32-S3 + ST7735 128x160 SPI TFT. Pins: SCK 12, SDA (MOSI) 11, CS 10, A0 (DC) 9, RESET 8, LED to 3.3V, VCC 3.3V. The INITR\_BLACKTAB init worked.
- A4: Distances in m/km, street names mostly English.

## 2. Key decisions and the evidence behind them

D1. Data source = the Google Maps navigation notification.

- Google has no public live-navigation API. The Directions API returns only a static route, so reading the ongoing Maps notification is the established workaround.
- It is proven: GMapsParser (Kotlin, LGPL-3.0) parses Maps notifications into distance, direction text, ETA and the arrow icon. A 2026 open-source Pebble app (tested on a Pixel 10 Pro) and a smart-glasses HUD app (tested on Android 15) use the same approach.
- Risks: Maps draws the notification with custom RemoteViews, so standard notification extras may be empty. One public attempt failed on exactly this, and a community thread reports turn text missing on some devices. Google is also rolling out Android Live Updates for Maps, which could change the notification. One project noted that already-running sessions may update only about once a minute. Therefore Phase 0 is a go/no-go spike.

D2. Expo development build, not Expo Go. A notification listener and BLE are custom native code. Use Continuous Native Generation with a local Expo module in modules/ (npx create-expo-module@latest --local), written in Kotlin and autolinked.

D3. Native core, JS shell. The path Maps notification -> parse -> encode -> BLE write runs entirely in Kotlin inside the listener process. JS only does setup UI, device selection, status and debugging. Reason: the phone will sit in a pocket with the screen off, and a JS-driven pipeline (headless JS tasks) is the first thing Android throttles or kills. Native code also uses less battery.

D4. BLE topology: phone = central (GATT client), ESP32 = peripheral (GATT server) with one custom service. Use NimBLE-Arduino on the ESP32 (lighter than the default stack, and the stock Arduino BLE library has had ESP32-S3 compile problems on some core versions). Phone writes use Write Without Response.

D5. Send the arrow as a bitmap, not a classification. Downsample Google's own arrow icon to 48x48, 1 bit per pixel (288 bytes) and send it only when it changes. The ESP32 draws it at 2x. This is language-proof and covers roundabouts, merges and new maneuver types with no lookup table. The Pebble project does the same and treats the icon as the most robust signal.

D6. Lightweight by rule: no router, no UI kit, no state library, arm64 only, R8 shrinking, no analytics, no network (section 10).

D7. Future fallback (not v1): a second data provider using OpenStreetMap routing (OSRM, Valhalla or the Ola Maps API) plus GPS, behind the same NavSnapshot interface. This would also enable iPhone. No live traffic.

## 3. Architecture

```
Google Maps (navigating)
   | ongoing notification (custom RemoteViews)
   v
MapsNavListenerService (Kotlin NotificationListenerService)
   | parse -> NavSnapshot {state, distText, distM, street, eta, remaining, iconBitmap}
   v
NavBridge (dedupe + throttle) -> Protocol.kt (encoder)
   | frames
   v
BleLink (Kotlin GATT central, auto-reconnect, one write in flight)
   | BLE Write Without Response
   v
ESP32-S3 (NimBLE server) -> state machine -> ST7735 TFT

Expo JS UI <-> MapsNavModule (functions + events): setup, device pick, status, test frames, debug capture
```

## 4. Repository layout

```
scooty-nav/
  PLAN.md
  app/                      Expo project (blank TypeScript template)
    app.json  index.ts  App.tsx  src/screens/  src/native.ts
    modules/maps-nav/
      android/src/main/AndroidManifest.xml
      android/src/main/java/expo/modules/mapsnav/
        MapsNavModule.kt  MapsNavListenerService.kt  NavParser.kt
        NavSnapshot.kt  Protocol.kt  BleLink.kt  NavBridge.kt  Prefs.kt
      android/src/test/     JUnit: Protocol + parser fixtures
      src/index.ts          typed JS API
      fixtures/             sanitized dumps from Phase 0
  firmware/scooty_hud/scooty_hud.ino
  docs/protocol.md  docs/captures/
```

## 5. Phases (each ends with acceptance criteria)

### Phase 0: Notification spike (go/no-go). The most important phase.

Tasks

1. Scaffold the Expo project (SDK 58, blank TypeScript template), add the local module, get a dev build running on the phone with npx expo run:android.
2. Implement a NotificationListenerService filtered to package com.google.android.apps.maps. For every posted or updated Maps notification write one JSON record: timestamp, id/tag/groupKey/flags/category, every extras key with its type and string value, which RemoteViews exist (content, big, heads-up) with layout IDs, the full inflated view tree (class, resource entry name, text, content description, visibility), and every Bitmap or Icon (size, plus a PNG saved to files).
3. Debug screen in the app: capture on/off, record count, button to export the capture folder as a zip. No network.
4. Human captures navigation: straight, left, right, slight and sharp turns, U-turn, roundabout exits, merge/fork, keep left/right, arrival, rerouting, two-wheeler mode if available, and 2 minutes with the screen off.
5. Analyse which fields give (a) distance to next turn, (b) instruction or street, (c) ETA and remaining trip, (d) arrow icon. Measure update cadence in seconds.

Acceptance and gate

- GO if (a), (b) and (d) are readable reliably and updates arrive at least every \~5 s, or on every distance change near a turn.
- Sanitized fixtures committed to modules/maps-nav/fixtures. A short findings note written to docs/captures/FINDINGS.md.
- NO-GO: stop and report. Options: an Accessibility-service reader (heavier permission) or promote D7 (OSM provider) to v1.

Note: Android 13+ blocks notification access for sideloaded APKs until the user opens App info, taps the three-dot menu and chooses Allow restricted settings. The Setup screen must explain this.

### Phase 1: ESP32 firmware

Extend the working tft\_test sketch.

- NimBLE-Arduino server: advertise name ScootyHUD with the service UUID from section 6, accept Write Without Response, support a larger MTU, re-advertise on disconnect.
- Frame parser per section 6: bounds-checked, ignores unknown types.
- UI per section 7. Redraw only what changed. Render the icon into a 96x96 GFXcanvas16 and blit once to avoid flicker.
- USB serial simulator: typed commands such as 'T L 300m Outer Ring Rd' inject frames so the UI can be tuned without a phone.

Acceptance: every UI state reachable via the serial simulator and via hand-made hex frames written from nRF Connect; no flicker; reconnect works after the phone toggles Bluetooth; one hour running with stable free heap.

### Phase 2: Native parser

- Implement NavParser from the Phase 0 fixtures. Output NavSnapshot. Convert the icon to 48x48 1-bit: composite alpha onto black, scale, threshold on luminance, invert if the measured polarity requires it.
- JUnit tests run against all fixtures. The parser must never throw; unknown fields become null.
- Derive state: navigating, rerouting, arrived, not navigating (notification removed).
- Debug screen shows parsed values and the icon preview live.

Acceptance: all fixtures produce the expected snapshots, the icon preview looks right for every captured maneuver, unit tests pass. Reuse the approach of GMapsParser; if its code is copied keep the LGPL-3.0 notice.

### Phase 3: BLE link and end to end

- Protocol.kt encoder with unit tests using the golden bytes in docs/protocol.md.
- BleLink: scan by service UUID, remember the device address, connect with autoConnect, request MTU 185, discover the service, single-write queue (Android allows one GATT operation at a time), backoff reconnect, handle Bluetooth off and on.
- NavBridge: listener -> encoder -> link. NAV\_STATE on change (max 4 per second), TRIP at most every 5 s, CLEAR when the Maps navigation notification disappears.
- JS: Device screen (scan, select, forget, link state) and Status screen (live preview, send test frames).

Acceptance: start Maps navigation; the ESP32 shows the correct arrow, distance and street within 1 s of each Maps update; ending navigation clears the display; swiping the app away does not stop forwarding.

### Phase 4: Background hardening

- Add a foreground service (type connectedDevice) started when navigation starts and stopped when it ends, but only if testing shows the listener alone is not enough. Record the evidence.
- Setup checklist screen: notification access (with restricted-settings help), Bluetooth permission, battery optimization exemption, OEM auto-start tips for the phone brand.
- Handle listener unbinding with requestRebind.
- Soak test: 60 minutes with the screen off.

Acceptance: 60-minute session with zero missed turns and automatic reconnect after deliberately walking out of range and back.

### Phase 5: Scooty installation (human with agent guidance)

- Power from the scooty battery through a fused 12V to 5V buck converter with a common ground. Do not power the ESP32 from the phone.
- Waterproof, vibration-damped enclosure with a sun shade.
- Glance-only UI. No interaction while riding.

Acceptance: a 20 km real ride with correct guidance.

### Phase 6 (optional)

OSM provider (D7), brightness and night mode over BLE, GPS speed.

## 6. BLE protocol v1 (single source of truth; keep docs/protocol.md identical)

Service UUID: 6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10 NAV characteristic (Write and Write Without Response): 6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10 Device name: ScootyHUD. All integers are little-endian. Strings are ASCII (non-ASCII replaced by '?') and not null-terminated. Byte 0 of every frame is the type.

- 0x01 NAV\_STATE: u8 flags (bit0 navigating, bit1 rerouting, bit2 arrived), u32 dist\_m (0xFFFFFFFF = unknown), u8 icon\_id (0 = none), u8 street\_len, street bytes (max 60), u8 dist\_text\_len, dist\_text bytes (max 10, exactly as Maps shows it, such as '300 m').
- 0x02 TRIP: u16 remaining\_min, u32 remaining\_m, u8 eta\_hour, u8 eta\_min (0xFF = unknown).
- 0x03 ICON\_CHUNK: u8 icon\_id, u8 index, u8 total, then payload bytes. The reassembled image is 48x48, 1 bit per pixel, row-major, MSB first, 1 = lit, 288 bytes. icon\_id is 1 to 255, derived from a hash of the bitmap. The ESP32 caches the last icon.
- 0x04 CLEAR: no payload. Navigation ended; show the idle screen.

Rules: the phone sends ICON\_CHUNK frames before the NAV\_STATE that references a new icon\_id. Every frame must fit in MTU minus 3 bytes (request MTU 185; if less is granted, truncate the street name and use smaller icon chunks). The ESP32 ignores malformed frames and must never crash.

## 7. ESP32 firmware spec

- Libraries: Adafruit GFX, Adafruit ST7735 and ST7789, NimBLE-Arduino. Board: ESP32S3 Dev Module.
- Portrait 128x160 layout: icon area y 4 to 100 (96x96 at x 16), distance at y 104 (text size 3), street at y 132 (size 1, scroll if wider than 124 px), ETA and remaining at y 148 (size 1).
- Colors: arrow green; amber when dist\_m is below 200; red when below 60. Rerouting shows amber REROUTING. Arrived shows ARRIVED.
- States: NO\_PHONE (BLE disconnected, show Connect phone), IDLE (connected, not navigating, show Ready), NAV, REROUTE, ARRIVED. Never show stale data: after a BLE disconnect switch to NO\_PHONE within 3 s.
- BLE callbacks only copy frames into a queue. All drawing happens in loop(). Never block.
- The built-in font is ASCII only, so Kannada or Hindi street names will not render in v1.

## 8. Android native module spec (maps-nav)

Components (Kotlin, package expo.modules.mapsnav):

- MapsNavListenerService: NotificationListenerService. Reads only notifications from com.google.android.apps.maps and discards everything else immediately. Never log or store other apps' content. Removal of the nav notification emits CLEAR.
- NavSnapshot, Protocol.kt (pure Kotlin, JUnit tested), BleLink.kt, NavBridge.kt, Prefs (SharedPreferences: selected device address, capture on/off).
- MapsNavModule.kt (Expo Modules API) exposes the functions and events below.

Manifest (module android/src/main/AndroidManifest.xml, merged by autolinking; verify in the built manifest, otherwise add a config plugin with withAndroidManifest):

- service MapsNavListenerService, exported, with permission android.permission.BIND\_NOTIFICATION\_LISTENER\_SERVICE and an intent filter for android.service.notification.NotificationListenerService.
- uses-permission BLUETOOTH\_SCAN (with neverForLocation) and BLUETOOTH\_CONNECT. Legacy BLUETOOTH permissions and ACCESS\_FINE\_LOCATION with maxSdkVersion 30 only if minSdk requires them.
- uses-feature android.hardware.bluetooth\_le.
- Phase 4 only: FOREGROUND\_SERVICE, FOREGROUND\_SERVICE\_CONNECTED\_DEVICE, REQUEST\_IGNORE\_BATTERY\_OPTIMIZATIONS.

Typed JS API (src/index.ts):

- Functions: getSetupState(), openNotificationAccessSettings(), openAppInfo(), requestBatteryExemption(), startScan(), stopScan(), selectDevice(address), forgetDevice(), sendTestFrame(kind), setCapture(enabled), exportCapture().
- Events: onScanResult, onLinkState (disconnected, scanning, connecting, connected), onNavState (parsed snapshot), onError.
- Native code must not depend on the JS runtime being alive.

## 9. JS app spec (keep it tiny)

Blank TypeScript template, no expo-router, no navigation library. Three screens switched by one useState: Setup (checklist with ticks), Device (scan, select, forget, link state), Status (live preview of parsed data, test frames, capture toggle and export). Plain StyleSheet, system fonts, dark theme only, no images except the app icon.

## 10. Lightweight rules and build config

- Allowed dependencies: expo, react, react-native, expo-build-properties, expo-dev-client (dev only) and the local module. Anything else needs human approval.
- expo-build-properties, android section: buildArchs set to arm64-v8a only, enableMinifyInReleaseBuilds true, enableShrinkResourcesInReleaseBuilds true, enablePngCrunchInReleaseBuilds true. Leave bundle compression off for faster start.
- Hermes is the default engine. The New Architecture is always on in this React Native version; do not try to disable it.
- Consider blocking android.permission.INTERNET in release builds because the app never uses the network. Verify that the release build still launches.
- Record the release APK size after Phase 0 and after Phase 4. Debug capture code must sit behind the capture toggle.
- Build locally: npx expo prebuild -p android, npx expo run:android for development, npx expo run:android --variant release for the personal release APK, signed with a locally generated keystore. EAS cloud builds are not needed.

## 11. Testing strategy

- JUnit tests for Protocol and the parser fixtures run on the computer with no phone.
- The firmware serial simulator and nRF Connect cover the UI before any phone work.
- Golden bytes: the same hex frames appear in docs/protocol.md, the Kotlin tests and the firmware simulator.
- Field checklist per phase: light and dark Maps theme, tunnel or GPS loss, reroute, Bluetooth toggle, phone reboot, app swiped away, battery saver on.

## 12. Risks and mitigations

- Maps changes its notification (Live Updates rollout, app update): isolate parsing in NavParser.kt, keep fixtures per Maps version, and show a parser-mismatch screen on the ESP32 instead of wrong data.
- Android kills background work: native-only pipeline, foreground-service fallback, battery exemption, OEM tips.
- Sideload restrictions: document the Allow restricted settings step in the Setup screen.
- Sunlight readability: shade, full backlight, high-contrast colors. Consider a brighter display later.
- Safety: glance-only UI, never require interaction while moving.
- Licensing: GMapsParser is LGPL-3.0. Keep attribution if code is copied.
- Privacy: the listener ignores everything except Maps and the app uses no network.

## 13. Agent setup: skills and tools

Install the official Expo skills in the project root:

- Any agent: npx skills@latest add expo/skills --skill '\*' (the CLI asks which agent to install into)
- Claude Code: claude plugin install expo@claude-plugins-official
- Codex: codex plugin add expo@openai-curated
- Update later with: npx skills@latest update

Most useful for this project: expo-module (writing Kotlin Expo modules, events, config plugins, autolinking) is essential. expo-project-structure helps with folder layout. Keep the SDK-upgrade skill for later. Skip expo-ui, expo-native-ui and the paid EAS service skills in v1, because the UI is tiny and builds are local.

Tooling: Node LTS, JDK 17, Android SDK (Android Studio or command line), adb (use adb logcat for listener debugging), the nRF Connect mobile app, Arduino IDE 2 or PlatformIO. Run npx expo-doctor after setup.

Master prompt per phase: 'You are building the Scooty Nav HUD described in PLAN.md. Execute only Phase N. Follow sections 6 to 10 exactly. Do not add dependencies without asking. When the acceptance criteria are met, stop and report what you verified, what you could not verify, and the APK size.'

## 14. Inputs needed from the human

- Confirm the phone is Android (not iPhone), plus its model and Android version.
- Maps language setting, and whether Maps offers two-wheeler mode on this phone.
- Confirm the ESP32 pin map in A3 and have a data-capable USB cable.
- About 30 minutes of real navigation for the Phase 0 captures.

## 15. Definition of done

- A 20 km ride with the phone in a pocket and the screen off shows correct turns on the TFT with no manual intervention.
- Reconnects automatically after Bluetooth toggles and app restarts.
- Release APK is arm64-only and its size is recorded. Only the approved dependencies are used.
- docs/protocol.md, fixtures and unit tests are committed and pass.

## References

- GMapsParser (Maps notification parser, Kotlin): https://github.com/3v1n0/GMapsParser
- Pebble Maps Nav (Android notification to watch, 2026): https://github.com/konsumer/pebble-map-android
- Maps HUD for Frame glasses: https://github.com/CitizenOneX/gmaps\_nav\_hud\_frame
- Expo SDK 58 changelog: https://expo.dev/changelog/sdk-58
- Expo skills: https://docs.expo.dev/skills/ and https://github.com/expo/skills
- Creating a local Expo module: https://docs.expo.dev/more/create-expo-module/
- Expo build properties: https://docs.expo.dev/versions/latest/sdk/build-properties/
- NimBLE-Arduino: https://github.com/h2zero/NimBLE-Arduino
