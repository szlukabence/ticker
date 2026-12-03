# Ticker Trips tab (0.3.1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move Trips out of Convert into a fourth dock tab. Convert keeps only `+ Add` while a trip is active.

**Architecture:**
- `Tab` gets a `TRIPS` entry. Since the dock draws `Tab.entries`, it grows to four slots by itself.
- A pure `Tab.forRoute` maps every Trips route to the Trips tab, so the dock stays highlighted on pushed Trips screens.
- The tab root `TripsTabRoute` chooses between the active trip's screen and the trips list, using a pure `tripsTabContent` function.
- The Convert chip and Convert's trip editor are deleted. The editor moves to the trips list as "Start trip".

**Tech Stack:** Kotlin, Compose, Navigation Compose, plain JVM tests (JUnit, no Robolectric).

**Spec:** `docs/superpowers/specs/2026-12-03-ticker-trips-tab-design.md`

## Global Constraints

- No new library dependencies, no new Gradle plugins, no new permissions.
- Unit tests are plain JVM tests. Run them with `./gradlew :app:testDebugUnitTest` from the repo root. Tests resolve files relative to `app/`.
- Every new user-facing string goes in both `values/strings.xml` and `values-hu/strings.xml`. The `StringParityTest` and `NoHardcodedTextTest` tests enforce this.
- The Camera tab stays dark (`dark = appDark || current == Tab.CAMERA` is unchanged).
- Release 0.3.1: versionCode 7, ABI codes 70–73, changelogs `en-US/changelogs/73.txt` and `hu-HU/changelogs/73.txt`, plus the fdroid recipe yml.
- No commit, tag or push without the user's OK. The commit steps below are local per-task commits, as in the 0.3.0 build. Never tag or push.
- Phone: `adb install -r` only. Never uninstall, never run connected tests, never change phone settings. After testing, set the in-app theme back to System and the app language back to the default. Create test trips only with the user's OK.

## Review Focus

1. **Tapping the Trips tab while a pushed Trips screen is open** (`trips/all` or `trip/{id}`) returns to the Trips root. It must not stack another root or do nothing. Task 2 adds this rule to `select` and checks it on the phone.
2. **Ending the active trip on the tab root** switches the root to the list in place, with no crash and no empty screen. Starting a trip from the list switches it to that trip.
3. **Deleting the active trip from `trips/all`** while the root shows it: Back returns to the root, which now shows the list.
4. **The `trips` launch shortcut while Ticker is already open** (`onNewIntent`) switches to the Trips tab without a second activity.
5. **Convert with an active trip and an amount of 0** shows nothing about Trips. With an amount above 0 it shows only `+ Add`. The Hungarian `+ Hozzáadás` fits beside the sync badge at 1080 px.

---

### Task 1: Trips tab entry, route mapping and shortcut

**Files:**
- Modify: `app/src/main/java/dev/ticker/converter/ui/components/BottomBar.kt` (the `Tab` enum)
- Modify: `app/src/main/java/dev/ticker/converter/ui/theme/TickerIcons.kt`
- Modify: `app/src/main/res/xml/shortcuts.xml`
- Create: `app/src/main/res/drawable/ic_shortcut_trips.xml`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-hu/strings.xml`
- Test: `app/src/test/java/dev/ticker/converter/ui/nav/LaunchTabTest.kt`

**Interfaces:**
- Produces: `Tab.TRIPS` (route `"trips"`, label `R.string.tab_trips`, icon `TickerIcons.Trips`), declared after `CAMERA`.
- Produces: `Tab.forRoute(route: String?): Tab` in `Tab.Companion`. The routes `"trips"`, `"trips/all"` and `"trip/{id}"` map to `TRIPS`. Any other route maps to the tab with that route. `null` and unknown routes map to `CONVERT`.

- [ ] **Step 1: Write the failing tests** in `LaunchTabTest`:
  - `tripsExtraMaps`: `assertEquals(Tab.TRIPS, Tab.fromLaunchExtra("trips"))`
  - `forRouteMapsTripsScreens`:
    - `Tab.forRoute("trips")`, `Tab.forRoute("trips/all")` and `Tab.forRoute("trip/{id}")` are all `TRIPS`.
    - `Tab.forRoute("charts")` is `CHARTS`, `Tab.forRoute("camera")` is `CAMERA`, `Tab.forRoute("convert")` is `CONVERT`.
    - `Tab.forRoute(null)` and `Tab.forRoute("bogus")` are `CONVERT`.
  - Change `shortcutsXmlTabsAreReal` to expect `listOf("scan", "charts", "trips")` and `3` extras.

- [ ] **Step 2: Run them and watch them fail.**
  Run: `./gradlew :app:testDebugUnitTest --tests 'dev.ticker.converter.ui.nav.LaunchTabTest'`
  Expected: compile FAIL on `Tab.TRIPS` and `Tab.forRoute`.

- [ ] **Step 3: Implement the changes.**
  - **Icon:** add `TickerIcons.Trips = icon("Trips", "M4 8h16v11H4z", "M9 8V5h6v3", "M4 13h16")`, a suitcase in the same stroke style.
  - **Tab:** add `TRIPS` and `forRoute`.
  - **Shortcut:** add the `trips` shortcut to `shortcuts.xml`, copying the `charts` block. Use the extra value `trips`, the icon `@drawable/ic_shortcut_trips` and the labels `@string/shortcut_trips_short` / `@string/shortcut_trips_long`.
  - **Shortcut icon:** create `ic_shortcut_trips.xml`, copying the structure of `ic_shortcut_charts.xml` with the suitcase's three paths.
  - **Strings**, in both files:

    | Key | en | hu |
    |---|---|---|
    | `tab_trips` | Trips | Utazások |
    | `shortcut_trips_short` | Trips | Utazások |
    | `shortcut_trips_long` | Open your trips | Utazások megnyitása |

  The `"trips"` route already exists in `TickerNavHost`, so the new dock slot works immediately.

- [ ] **Step 4: Run the tests and watch them pass.**
  Run: `./gradlew :app:testDebugUnitTest --tests 'dev.ticker.converter.ui.nav.LaunchTabTest' --tests '*StringParityTest' --tests '*NoHardcodedTextTest'`
  Expected: PASS.

- [ ] **Step 5: Commit.** `git commit -m "Trips tab: dock entry, route mapping, launch shortcut"`

### Task 2: Trips tab root and navigation

**Files:**
- Create: `app/src/main/java/dev/ticker/converter/ui/trips/TripsTab.kt`
- Modify: `app/src/main/java/dev/ticker/converter/ui/trips/TripScreen.kt`
- Modify: `app/src/main/java/dev/ticker/converter/ui/trips/TripsScreen.kt`
- Modify: `app/src/main/java/dev/ticker/converter/ui/nav/TickerNavHost.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-hu/strings.xml`
- Test: `app/src/test/java/dev/ticker/converter/ui/trips/TripsTabTest.kt`

**Interfaces:**
- Consumes: `Tab.TRIPS` and `Tab.forRoute` from Task 1, and `TripsRepository.active: Flow<Trip?>`.
- Produces:
  - `sealed interface TripsTabContent { data object Loading; data object List; data class Trip(val id: String) }`
  - `fun tripsTabContent(loaded: Boolean, activeId: String?): TripsTabContent`
  - `@Composable fun TripsTabRoute(container: AppContainer, onOpenTrip: (String) -> Unit, onOpenAll: () -> Unit)`
- Changed signatures:
  - `TripRoute(container, tripId, onBack: (() -> Unit)?, onOpenTrips: () -> Unit)`
  - `TripsRoute(container, onBack: (() -> Unit)?, onOpenTrip: (String) -> Unit)`
  - When `onBack` is null, the Back button is not drawn.

- [ ] **Step 1: Write the failing test** `TripsTabTest`:
  - `tripsTabContent(false, null)` and `tripsTabContent(false, "a")` are `Loading`.
  - `tripsTabContent(true, null)` is `List`.
  - `tripsTabContent(true, "a")` is `Trip("a")`.

- [ ] **Step 2: Run it and watch it fail.**
  Run: `./gradlew :app:testDebugUnitTest --tests 'dev.ticker.converter.ui.trips.TripsTabTest'`
  Expected: compile FAIL.

- [ ] **Step 3: Implement `TripsTab.kt`.**
  - **Reading the active trip:** `TripsTabRoute` collects `container.trips.active.map { it?.id }` with `collectAsStateWithLifecycle`. Use an initial value that marks the flow as not loaded yet, for example a private sentinel or a `Pair(loaded, id)`.
  - **Choosing the screen:**
    - `Loading` draws an empty `Box(Modifier.fillMaxSize())`.
    - `List` draws `TripsRoute(container, onBack = null, onOpenTrip)`.
    - `Trip(id)` draws `TripRoute(container, id, onBack = null, onOpenTrips = onOpenAll)`.
  - Ending or starting a trip switches the root on its own, because it follows `active`.

- [ ] **Step 4: Make Back optional** in `TripScreen.kt` and `TripsScreen.kt`. Draw the Back `NeonIconButton` only when `onBack != null`. Keep a 4 dp start padding when it's absent so the title doesn't touch the edge.

- [ ] **Step 5: Add "Start trip" to the trips list** (`TripsScreen.kt`).
  - Add a `NeonPillButton(stringResource(R.string.trips_start), …, icon = TickerIcons.Plus, maxLines = 1, compact = true)` in the header row before the menu, in the same place as `Add` on the trip screen.
  - It opens `TripEditorDialog`. Move the block from `ConvertScreen.kt:176-181` here: the `tripEditorSeq` counter, and `viewModel(key = "trip-editor-$seq")` with `TripEditorViewModel(container.trips, container.catalog, container.catalog.defaultFavorites(systemLocale()).first(), null)`.
  - Show the button in every state. When a trip is already active, the editor's existing "End NAME and start" path handles it.
  - New string `trips_start`: en "Start trip", hu "Utazás indítása".

- [ ] **Step 6: Update `TickerNavHost.kt`.**
  - **Current tab:** `current = Tab.forRoute(entry?.destination?.route)`.
  - **Routes:**
    - `composable(Tab.TRIPS.route) { TripsTabRoute(container, onOpenTrip = { nav.navigate("trip/$it") }, onOpenAll = { nav.navigate("trips/all") { launchSingleTop = true } }) }`
    - `composable("trips/all") { TripsRoute(container, onBack = { nav.popBackStack() }, onOpenTrip = { nav.navigate("trip/$it") }) }`
    - `trip/{id}` keeps `onBack = { nav.popBackStack() }`, and its `onOpenTrips` navigates to `"trips/all"` with `launchSingleTop = true`.
    - Delete the old `composable("trips")` that had a Back button. The tab root replaces it.
  - **`select`:** when `tab == current && tab == Tab.TRIPS`, call `nav.popBackStack(Tab.TRIPS.route, inclusive = false)` and return. Otherwise keep the existing navigate block.
  - **Convert:** `ConvertRoute`'s `onOpenTrip` lambda stays wired until Task 3 removes it.

- [ ] **Step 7: Run the tests and watch them pass.**
  Run: `./gradlew :app:testDebugUnitTest`
  Expected: PASS (the whole suite).

- [ ] **Step 8: Commit.** `git commit -m "Trips tab: root picks the active trip or the list; Start trip on the list"`

### Task 3: Clean up Convert

**Files:**
- Modify: `app/src/main/java/dev/ticker/converter/ui/convert/ConvertScreen.kt`
- Modify: `app/src/main/java/dev/ticker/converter/ui/trips/TripChip.kt`
- Modify: `app/src/main/java/dev/ticker/converter/ui/nav/TickerNavHost.kt`
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-hu/strings.xml`

**Interfaces:**
- Changed signature: `ConvertRoute(container: AppContainer)`. The `onOpenTrip` parameter is removed.
- Kept: `TripChipUi`, which `ConvertUiState.trip` and the view-model tests use, plus `TripAddButton` and `SavedLine`.

- [ ] **Step 1: Strip Trips from `ConvertScreen.kt`.**
  - Delete the `TripChip(...)` call (line 116), the `tripEditorOpen` and `tripEditorSeq` state, the `TripEditorDialog` block, the `onOpenTrip` parameter, and the imports they leave unused.
  - Keep `if (!state.editing && state.trip != null && state.addBlocked != Reason.ZERO_AMOUNT) TripAddButton(...)` and `SavedLine` as they are.

- [ ] **Step 2: Delete dead code.**
  - Delete the `TripChip` composable from `TripChip.kt`. The file keeps `TripChipUi`, `TripAddButton` and `SavedLine`.
  - Delete `trip_chip_new`, `trip_chip_active`, `trip_chip_new_desc` and `trip_chip_open_desc` from both strings files.
  - In `TickerNavHost.kt`, call `ConvertRoute(container)`.

- [ ] **Step 3: Check that nothing else uses them.**
  Run: `grep -rn "TripChip(\|trip_chip_\|onOpenTrip = { nav" app/src`
  Expected: no output.

- [ ] **Step 4: Run the tests.**
  Run: `./gradlew :app:testDebugUnitTest`
  Expected: PASS. The parity test confirms the four keys are gone from both files.

- [ ] **Step 5: Commit.** `git commit -m "Convert: drop the trip chip; + Add stays while a trip is active"`

### Task 4: Release 0.3.1 and phone check

**Files:**
- Modify: `app/build.gradle.kts` (`versionCode = 7`, `versionName = "0.3.1"`)
- Create: `fastlane/metadata/android/en-US/changelogs/73.txt`, `fastlane/metadata/android/hu-HU/changelogs/73.txt`
- Modify: `docs/fdroid/io.github.szlukabence.ticker.yml`

- [ ] **Step 1: Write the changelogs.**
  - en: `Trips moved into its own tab, so Convert is back to just converting. While a trip is running, + Add on Convert still saves with one tap.`
  - hu: `Az utazások saját lapra kerültek, így az Átváltás újra csak az átváltásról szól. Amíg egy utazás tart, az Átváltás lapon a + Hozzáadás továbbra is egy koppintással ment.`

- [ ] **Step 2: Update the yml.** Add four `0.3.1` build blocks (versionCode 70–73, `commit: COMMIT_HASH`, ABI gradleprops copied from the 0.3.0 blocks). Set `CurrentVersion: 0.3.1` and `CurrentVersionCode: 73`.

- [ ] **Step 3: Build and test.**
  Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
  Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Check on the phone.** Install with `~/Android/Sdk/platform-tools/adb install -r` (the wireless adb device), then check:
  - **The dock:** all four icons, in both Hungarian and English.
  - **Convert:** with no trip, it shows nothing about Trips. With an active trip, `+ Add` appears only above 0 and fits on the row.
  - **The Trips tab with no trip:** it shows the list and "Start trip".
  - **The Trips tab with a trip:** it opens the trip directly.
  - Review Focus items 1–4.

  Ask the user before creating a test trip. Afterwards, set the theme back to System and the language back to the default.

- [ ] **Step 5: Commit.** `git commit -m "Ticker 0.3.1"`. Do not tag and do not push: the user decides.
