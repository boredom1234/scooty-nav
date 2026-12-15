# Scooty Nav BLE Protocol v1.3

Single source of truth for the phone to ESP32 wire format. Supersedes Â§6 of the build plan by adding
`HELLO` and `PING` (see `PLAN.md`, amendment A1). Every frame defined in Â§6 keeps its exact bytes.

## Transport

- Service UUID `6c8f0001-7a5b-4c3d-9e21-5b1f0a7d4e10`
- NAV characteristic `6c8f0002-7a5b-4c3d-9e21-5b1f0a7d4e10`, Write and Write Without Response
- Device name `ScootyHUD`
- Phone is GATT central, ESP32 is peripheral
- Phone requests MTU 185. Every frame must fit in MTU minus 3 bytes.
- All integers little-endian. Strings are ASCII, non-ASCII replaced by `?`, not null-terminated.
- Byte 0 of every frame is the type.

## Frames

### `0x01` NAV_STATE

| Field | Type | Notes |
| --- | --- | --- |
| flags | u8 | bit0 navigating, bit1 rerouting, bit2 arrived |
| dist_m | u32 | `0xFFFFFFFF` means unknown |
| icon_id | u8 | 0 means none, otherwise the id of a cached icon |
| street_len | u8 | 0 to 60 |
| street | bytes | street or instruction text |
| dist_text_len | u8 | 0 to 10 |
| dist_text | bytes | distance exactly as Maps shows it, e.g. `300 m` |

Longest possible frame is 79 bytes.

### `0x02` TRIP

| Field | Type | Notes |
| --- | --- | --- |
| remaining_min | u16 | whole minutes |
| remaining_m | u32 | metres |
| eta_hour | u8 | `0xFF` means unknown |
| eta_min | u8 | `0xFF` means unknown |

### `0x03` ICON_CHUNK

| Field | Type | Notes |
| --- | --- | --- |
| icon_id | u8 | 1 to 255, derived from a hash of the bitmap |
| index | u8 | 0-based chunk index |
| total | u8 | total chunk count |
| payload | bytes | slice of the bitmap |

The image is 96x96, 1 bit per pixel, row-major, MSB first, 1 means lit: 1152 bytes.
At MTU 185 a chunk carries 178 bytes, so an icon takes seven chunks.
The phone sends all chunks of a new icon before the NAV_STATE that references it.
The ESP32 caches the last icon and rejects an icon whose chunk count does not add up to 1152 bytes.

### `0x04` CLEAR

No payload. Navigation ended; show the idle screen.

### `0x05` HELLO

| Field | Type | Notes |
| --- | --- | --- |
| protocol_version | u8 | 1 |
| name_len | u8 | 0 to 20 |
| name | bytes | phone name for the status line |

Sent once per connection, before any other frame.

### `0x06` PING

No payload. Sent every 2 s.


### `0x07` SETTINGS

| Field | Type | Notes |
| --- | --- | --- |
| flags | u8 | bit0: display flipped 180 degrees, bit1: light theme |

Sent after `HELLO` and whenever the rider changes orientation or theme in the app. The ESP32 stores
both flags and applies them on the next boot. Unknown bits are ignored.

### `0x08` OTA

| Field | Type | Notes |
| --- | --- | --- |
| action | u8 | 1 = start OTA mode, 0 = cancel |

Starting OTA mode turns on the open `ScootyHUD-OTA` access point and a web uploader at
`http://192.168.4.1`. The device restarts after a successful upload. The access point turns itself
off after three minutes without activity, or on cancel. Navigation frames are ignored while OTA mode
is active.

### `0x09` PHONE_STATUS

| Field | Type | Notes |
| --- | --- | --- |
| hour | u8 | local phone hour, 0 to 23; `0xFF` means unknown |
| minute | u8 | local phone minute, 0 to 59; `0xFF` means unknown |
| battery_percent | u8 | 0 to 100; `0xFF` means unknown |

The phone sends this after `HELLO` and whenever the local hour, minute or battery percentage changes,
checked every 5 s. Hour and minute are either both known or both unknown. Invalid values reject the
whole frame. Older firmware ignores the frame.

### `0x0A` CALLER

| Field | Type | Notes |
| --- | --- | --- |
| name_len | u8 | 0 clears the caller alert; 1 to 60 shows a caller |
| name | bytes | ASCII caller name or number |

Sent only when caller display is enabled in the app. A notification update can replace the name; an
empty name clears the alert. While navigating, the firmware shows the caller for three seconds and
then the live navigation screen for three seconds. Without active guidance it keeps the caller
visible until cleared. Older firmware ignores the frame.

## Rules

- The firmware ignores malformed frames and never crashes.
- The firmware shows `STALE` after 6 s without any frame from the phone.
- If the granted MTU is below 185 the phone truncates `street` and uses smaller icon chunks.
- One GATT write in flight at a time.
- Google Maps emits typographic characters inside its text. Before encoding, the phone folds
  `U+00A0` and `U+202F` to a space, `U+00B7` and `U+2022` to `-`, `U+2013` and `U+2014` to `-`,
  `U+2026` to `.` and curly quotes to their ASCII form. Any remaining non-ASCII character becomes
  `?`, which is what the firmware's built-in font can render.

## Golden frames

```
NAV_STATE, navigating, 300 m, icon 0x2A, "Outer Ring Rd", "300 m"
01 01 2C 01 00 00 2A 0D 4F 75 74 65 72 20 52 69 6E 67 20 52 64 05 33 33 33 20 6D

TRIP, 18 min, 6200 m, ETA 14:35
02 12 00 38 18 00 00 0E 23

ICON_CHUNK, icon 0x2A, chunk 0 of 2, payload AB CD EF
03 2A 00 02 AB CD EF

CLEAR
04

HELLO, version 1, name "Pixel"
05 01 05 50 69 78 65 6C

PING
06

SETTINGS, display flipped
07 01

SETTINGS, light theme
07 02

OTA, start
08 01

OTA, cancel
08 00

PHONE_STATUS, 14:20, 87%
09 0E 14 57

PHONE_STATUS, 14:20, battery unknown
09 0E 14 FF

CALLER, "Rahul"
0A 05 52 61 68 75 6C

CALLER, clear
0A 00
```

## Distance colours

| dist_m | Colour |
| --- | --- |
| 200 or more | green |
| 60 to 199 | amber |
| below 60 | red |
