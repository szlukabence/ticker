# Ticker Trips tab (0.3.1): short design

Date: 2026-12-03. Status: approved in chat on 2026-12-03.

## Why

Convert feels crowded since 0.3.0. Trips isn't always needed, and converting is the app's main job. So Trips moves into its own dock tab. When no trip is running, Convert looks the way it did before Trips existed.

## Approaches

- **A. A Trips tab, and Convert keeps `+ Add` only while a trip is active.** Chosen by the user. Convert stays clean when you're not travelling, and one-tap saving at the till still works when you are.
- **B. A Trips tab, and nothing on Convert.** Rejected: you'd type every expense twice, which undoes the main reason Trips sits on top of the converter.
- **C. Saving hidden behind a long-press on the result.** Rejected: nobody finds it.

## Design

**Dock**
- New `Tab.TRIPS("trips", R.string.tab_trips, TickerIcons.Trips)`. It goes last: Convert, Charts, Camera, Trips.
- The new glyph is a suitcase. It is monochrome, in the same style as the other dock icons.
- The dock grows to four 64 dp slots. That's 286 dp, which fits a 360 dp screen.
- The dock highlights Trips on every Trips screen: the tab root, the all-trips list and `trip/{id}`.

**Trips tab (route `trips`)**
- **With an active trip:** it shows that trip's screen with no Back button. The menu keeps All trips.
- **With no active trip:** it shows the all-trips list with no Back button, and a "Start trip" button that opens the existing trip editor.
- It switches by itself when a trip is started or ended.
- It shows nothing until the active-trip flow has emitted once, so the list doesn't flash before the trip appears.
- **Pushed screens:** `trips/all` (the list, opened from the trip menu) and `trip/{id}` (a past trip, opened from the list) both keep their Back button.
- Backup, restore, CSV and delete are unchanged.

**Convert**
- `TripChip` is removed, along with Convert's trip editor and the `onOpenTrip` parameter.
- The `+ Add` button and the line "Saved to NAME · Undo" stay as they are. They appear only while a trip is active and the amount is above 0.

**Receipt**
- No change. "Add to trip" is already shown only while a trip is active.

**Shortcut**
- A third static shortcut, `trips`, uses the extra `dev.ticker.converter.TAB=trips` and a new `ic_shortcut_trips`.

**Strings**
- New keys in en and hu:

  | Key | en | hu |
  |---|---|---|
  | `tab_trips` | Trips | Utazások |
  | `shortcut_trips_short` | Trips | Utazások |
  | `shortcut_trips_long` | Open your trips | Utazások megnyitása |
  | `trips_start` | Start trip | Utazás indítása |

- The four `trip_chip_*` keys are deleted from both files.

**Release 0.3.1**
- versionCode 7, ABI codes 70–73.
- Changelogs: `en-US/changelogs/73.txt` and `hu-HU/changelogs/73.txt`.
- The fdroid yml gets a 0.3.1 entry.
- en changelog: "Trips moved into its own tab, so Convert is back to just converting. While a trip is running, + Add on Convert still saves with one tap."

## Tests (JVM)

- `Tab.fromLaunchExtra("trips")` returns `TRIPS`.
- The existing test that parses `shortcuts.xml` covers the new shortcut.
- The string parity and no-hardcoded-text tests cover the new keys and the deleted ones.
- The rule for which screen the tab shows is a pure function, `tripsTabContent(loaded: Boolean, activeId: String?)`, which returns `Loading`, `List` or `Trip(id)`, and it is tested.

## Constraints

Same as 0.3.0:
- No new dependencies or permissions.
- Camera stays dark.
- `adb install -r` only.
- No commit, tag or push without the user's OK.

## Left to the builder

- The exact suitcase path.
- Where "Start trip" sits on the list screen. It should match the existing `Add` button on the trip screen.

## Check on the phone

The four-icon dock at 1080 px, Convert with and without an active trip, and the Trips tab in Hungarian.
