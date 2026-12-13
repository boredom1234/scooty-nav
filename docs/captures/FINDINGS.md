# Phase 0 findings

Status: preliminary. 28 usable records from one short two-wheeler navigation. The full ride covering
every manoeuvre has not run yet.

## Environment

| Item | Value |
| --- | --- |
| Phone | Samsung Galaxy S24 (SM-S921E), Android 17 / API 37 |
| Google Maps | 26.49.00.1032234246 |
| Locale | en-IN |

## The navigation notification

One Maps notification carries the whole guidance and is trivially identifiable:

| Property | Value |
| --- | --- |
| `key` | `0\|com.google.android.apps.maps\|1\|null\|10297` |
| `groupKey` | `0\|com.google.android.apps.maps\|g:navigation_status_notification_group` |
| `category` | `navigation` |
| `channelId` | `1_foreground_1` |
| `isOngoing` | true, `isClearable` false |
| `template` | `android.app.Notification$ProgressStyle` |
| `flags` | 262506 |

`category == navigation` together with a `groupKey` ending in `navigation_status_notification_group`
is the stable identifier. Titles change constantly, so never key on them.

## Where each field lives

| NavSnapshot field | Source | Example |
| --- | --- | --- |
| full instruction | `android.title` | `260 m • Turn right onto Devarachikkanahalli Rd` |
| distText | `android.ongoingActivityNoti.primaryInfo` | `260 m` |
| street | `android.ongoingActivityNoti.secondaryInfo` | `towards 10th Cross Rd` |
| eta | `android.subText` | `Arrive 5:43 pm` |
| icon | `notification.smallIcon` | manoeuvre arrow, 126x126, white on transparent |

`android.title` embeds the distance again, separated by `•  `, so the parser strips the prefix that
matches `primaryInfo` to recover the bare instruction.

## The arrow is the small icon, and it changes per manoeuvre

Three distinct glyphs in 28 records:

- straight-ahead arrow (17 records)
- right-turn arrow (10 records)
- up triangle, seen on the transient `Starting navigation.` record

`largeIcon`, `android.largeIcon`, `chipIcon`, `nowbarIcon` and `secondIcon` all render blank.
`android.progressTrackerIcon` is a blue circle with a white triangle: the position marker, not the
manoeuvre arrow. Do not use it.

## Update cadence

Gaps between records: mostly 1.0 s, occasional 0.1-0.7 s bursts, and one 53.9 s gap while waiting at
a light with the instruction unchanged. Well inside the plan's 5 s budget.

## Things that are not what the plan expected

- **No RemoteViews.** `contentView` is null and no RemoteViews were attached. There is no view tree to
  scrape. §2 D1's fallback is unnecessary; the extras are fully populated.
- **`android.progressSegments` is not per-turn data.** It is the traffic-coloured progress bar:
  each segment is `{length, colorInt, id, semanticStyle}` with lengths like 1390 / 238 / 590.
  `android.progressMax` is total route length in metres and `android.progress` is metres travelled,
  which is only useful for a progress bar later.
- **`actions` holds one entry:** `Exit navigation`. No per-manoeuvre icons there.

## Encoding traps

Maps uses non-breaking spaces and bullets inside strings:

- `260\u00A0m` (U+00A0 before the unit)
- `5:43\u202Fpm` (U+202F narrow no-break space before am/pm)
- `•  ` (U+2022) between distance and instruction

Protocol v1.1 is ASCII-only, so the phone must normalise these to plain spaces and `-` before
encoding, or the display shows replacement characters.

## Still open

- Left turns, slight and sharp turns, U-turns, roundabouts, merge and fork.
- Rerouting and arrival states.
- Two-wheeler mode versus car mode differences.
- Behaviour with the screen off and the app in the background.
- Whether `android.subText` disappears on some manoeuvres.
