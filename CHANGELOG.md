# Changelog

All notable changes to this project are documented here.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). The app and firmware are
released together under one tag.

## [Unreleased]

## [1.2.0] - 2026-12-16

### Added

- Optional caller name on the HUD, enabled by a **Caller name** toggle in the app. Caller identity
  comes from call notifications, falling back from contact name to number to `UNKNOWN CALLER`.
- Phone state permission ends cellular caller alerts when the call is answered or idle, and Contacts
  permission resolves notified numbers to saved names.
- The HUD alternates three seconds of caller and three seconds of live navigation while ringing,
  and returns immediately when the call ends.
- Optional `0x0A CALLER` protocol frame for showing or clearing the caller.

### Changed

- Caller names use a smaller bold font so more of the name fits before marquee scrolling.

### Fixed

- Normal cellular calls from Samsung Phone now show the caller screen. Samsung InCallUI posts
  ringing calls as ongoing notifications, which the app previously rejected.

## [1.1.0] - 2026-12-15

### Added

- The HUD top strip shows the phone's current time and battery percentage alongside the remaining
  duration and ETA, including while connected and waiting for navigation.
- The phone sends local time and battery percentage in an optional `0x09 PHONE_STATUS` frame every
  five seconds when either value changes.

### Changed

- Remaining duration in the HUD top strip uses the compact `18m` form to fit the phone status.
- The phone status strip stays visible after navigation ends and is cleared on disconnect or when
  the link goes stale.

## [1.0.1] - 2026-12-14

### Changed

- Hero distance in the app is set in Newsreader, with tabular numerals for distance, ETA and
  remaining distance.
- The HUD screen keeps one filled primary action, giving missing permissions priority over
  connecting.
- Connection errors are shown in the Display card in every state and clear when the link connects.
- Test frames and OTA actions confirm inline; the OTA card states the open network and the
  three-minute window.
- Diagnostics filter and checklist chips meet the 44px touch target, and every switch is a labelled
  row that toggles from anywhere on the target.
- Content is capped at 560px on wide screens, and the loading state names what is being checked.

### Removed

- The unused glyph on `StateView` and single-line truncation of list rows.

## [1.0.0] - 2026-12-14

### Added

- Android app that reads Google Maps guidance from the navigation notification and forwards it to a
  handlebar display over Bluetooth Low Energy.
- Capture mode that records every Maps notification extra, RemoteViews tree and icon for analysis,
  with redacted fixtures from a real phone.
- Parsed guidance: current maneuver, distance, street, ETA and remaining trip distance.
- ESP32-S3 firmware for a 1.8" 128x160 TFT: maneuver arrow, distance, street and ETA, with a marquee
  on every band that overflows.
- 96x96 one-bit maneuver icons taken from Google Maps' own small icon, sent in seven BLE chunks at
  MTU 185 and drawn 1:1.
- Display states: no phone, ready, navigating, rerouting, arrived and stale, plus a calibration grid.
- Display flip setting, stored on both sides and re-sent on every reconnect.
- Light and dark display themes, selectable from the app and stored in NVS.
- Firmware updates over Wi-Fi: the app starts an open access point with a web uploader, the panel
  shows progress and the device restarts after a successful upload.
- Diagnostics tab with test frames for eleven maneuvers, capture toggle, log and capture export.
- CI that type checks the app and runs the unit tests.

### Changed

- One HUD screen for status, connection and permissions instead of four separate screens.
- Event log sits in a fixed-height scrollable viewport, so the screen no longer grows with activity.
- Reconnects use exponential backoff and keep retrying after Bluetooth or permission failures.
- Trip data refreshes every five seconds even when the guidance text is unchanged.
- The Live card returns to its idle state when navigation ends.
- The release APK drops INTERNET, overlay, vibrate and legacy storage permissions.

### Fixed

- Accept the shorter final icon chunk so every arrow renders.
- Icons are compared by content, not only the eight-bit hash, so two different arrows cannot be
  mistaken for one.
- Rerouting and arrival are read from the Maps text instead of staying hard-coded to "navigating".
- Sideloaded installs explain Android's "Allow restricted settings" step and open App info.

### Security

- The release build no longer requests network or storage permissions.
- OTA mode is opt-in, runs an open access point for at most three minutes and only writes the
  inactive firmware slot.

### Notes

- The first OTA-capable firmware must be flashed once over USB with
  `esp32:esp32:esp32s3:PartitionScheme=no_fs`. The default partition table has no OTA slot.
