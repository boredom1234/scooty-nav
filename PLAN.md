# Scooty Nav HUD

The build plan is [`docs/Scooty Nav HUD Build Plan.md`](docs/Scooty%20Nav%20HUD%20Build%20Plan.md). It is the
source of truth and is not edited. This file records only the decisions taken on top of it.

## Identifiers

| Item | Value |
| --- | --- |
| Android application ID | `io.github.boredom1234.scootynav` |
| Launcher label | Scooty Nav |
| Expo SDK | 58 |
| Kotlin module package | `expo.modules.mapsnav` |
| BLE device name | `ScootyHUD` |

## Amendments

### A1 - Protocol v1.1

The plan's §6 protocol has no heartbeat and no version. A phone that stays connected but stops sending
leaves frozen guidance on the display, and §7 only handles BLE disconnects. Two frame types are added;
every frame defined in §6 keeps its exact bytes.

- `0x05 HELLO` - `u8 protocol_version`, `u8 name_len`, `name` bytes. Sent once per connection.
- `0x06 PING` - no payload. Sent every 2 s.

The firmware shows `STALE` after 6 s without any frame. See `docs/protocol.md`.

### A2 - Parser built from local evidence only

The phone runs Android 17 (API 37) with Maps 26.49.00. No published capture exists for this
combination, so `NavParser` is written against the fixtures captured on this device and nothing else.

### A3 - Fallback if Phase 0 fails

If the Maps notification proves unreadable, the fallback is an Accessibility-service reader that keeps
Google Maps, not the OSM routing provider.

### A4 - HUD icon resolution and visual redesign

The 48x48 icon was upscaled 2x on the display, which made every diagonal a two-pixel staircase, and
every band cleared itself to black before redrawing, which caused a visible flash per update.
Amended to:

- `ICON_CHUNK` carries a 96x96 1-bit bitmap (1152 bytes, seven chunks at MTU 185) and the firmware
  draws it 1:1. Firmware rejects an icon whose chunk count does not add up to 1152 bytes, so an old
  app cannot paint a truncated arrow.
- Each band (distance, street, trip) renders into its own `GFXcanvas16` and is blitted once.
- FreeSans fonts for distance and street; built-in font for the status and trip strips.
- Fixed chrome: status strip with state and ETA, rounded icon frame, split distance number/unit.

### A5 - Display orientation

The display can be mounted either way up. A `0x07 SETTINGS` frame carries a flipped flag; the firmware
applies `setRotation(2)`, stores the flag in NVS, and the phone re-sends it on every reconnect. The
setting is also stored in the app so both sides always agree.

### A6 - Display theme

The dark palette spends most of the backlight on the background, which is unreadable in daylight. A
second bit in `0x07 SETTINGS` selects a light palette: paper background, ink text and a near-black
arrow. Both themes keep the same layout and the same distance thresholds. The flag is stored in NVS,
re-sent on every reconnect, and exposed as **Light display** in the app. Older firmware ignores the
bit and stays dark.

### A7 - Firmware updates over Wi-Fi

USB flashing needs a cable and a laptop, so the firmware can update itself. A `0x08 OTA` frame starts
an open `ScootyHUD-OTA` access point and a web uploader at `192.168.4.1`; the rider downloads the
`.bin` from a GitHub release, joins the access point and uploads it from the phone browser. The app
only sends the start and cancel commands, so it keeps no network permission. The device writes the
inactive partition and restarts; a failed upload leaves the running firmware untouched. OTA mode
turns itself off after three minutes.

The first OTA-capable build must be flashed once over USB with an OTA partition scheme:
`esp32:esp32:esp32s3:PartitionScheme=no_fs` (2 MB x 2 app slots). The default scheme has a single
1.2 MB app slot and cannot receive an update.

### A8 - Phone clock and battery on the HUD

The display had no current time and the rider could not see the phone battery. The ESP32 has no
wall-clock source, so a `0x09 PHONE_STATUS` frame carries the phone's local hour, minute and battery
percentage. The phone sends it after `HELLO` and whenever either value changes, checked every five
seconds. Unknown values use `0xFF`.

The top strip now shows remaining duration in compact form, current time, battery and ETA. Duration
and ETA anchor the edges, with the clock and battery centred between them. The strip is also shown
while connected and ready, hidden when stale, and cleared on disconnect. Older firmware ignores the
new optional frame; older apps simply do not send it.

### A9 - Optional caller name on the HUD

Riders wanted to see who is calling without looking at the phone, without making the feature
mandatory. An app toggle enables caller alerts. The phone reads call notifications, resolves a
notified number through contacts when possible, and uses `READ_PHONE_STATE` to end cellular calls.
It sends the final ASCII label in a `0x0A CALLER` frame; an empty label clears it.

While navigating, the HUD alternates three seconds of caller and three seconds of live navigation
until the call stops. Outside active guidance the caller stays visible. The alert clears on
answer, idle, notification removal, disconnect, disable, or a 60-second safety timeout. No caller
data is logged.

Samsung's InCallUI posts ringing cellular calls as ongoing (`callType=2`) from
`com.samsung.android.incallui`. Telephony and InCallUI notifications are accepted while the phone
is not off-hook, and `.incallui` packages use the telephony call state for cleanup.

## Decisions

| Decision | Choice |
| --- | --- |
| Order of work | Phase 0 first, then firmware |
| Repo layout | Plan §4 layout in place, `tft_test` kept under `firmware/reference/` |
| Capture export | `adb pull` from app-specific external storage; release builds are not debuggable, so `run-as` cannot be used |
| Fixtures | Structure kept, street and destination text redacted |
| Capture default | ON in debug, OFF in release |
| Kotlin API | Full §8 surface from the start, unimplemented parts stubbed |
| Screens | All three from the start, Device stubbed until Phase 4 |
| INTERNET permission | Stripped at Phase 5 |
| Signing | One project keystore signs debug and release |
| Firmware deps | Pinned in `firmware/scooty_hud/sketch.yaml` |
| Test deps | `junit` and `org.json`, test-scope only, never in the APK |
| Navigation mode | Two-wheeler |
| Rollout | One planned ride covering the maneuver matrix |

## Phase status

- [x] Phase 0 app built and installed
- [ ] Phase 0 captures analysed, GO/NO-GO recorded
- [x] Phase 1 firmware
- [x] Phase 2 parser
- [ ] Phase 3 BLE link, end to end
- [ ] Phase 4 background hardening
- [ ] Phase 5 installation, release APK
