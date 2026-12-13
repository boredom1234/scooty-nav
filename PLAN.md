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
| Navigation mode | Two-wheeler |
| Rollout | One planned ride covering the maneuver matrix |

## Phase status

- [x] Phase 0 app built and installed
- [ ] Phase 0 captures analysed, GO/NO-GO recorded
- [ ] Phase 1 firmware
- [ ] Phase 2 parser
- [ ] Phase 3 BLE link, end to end
- [ ] Phase 4 background hardening
- [ ] Phase 5 installation, release APK
