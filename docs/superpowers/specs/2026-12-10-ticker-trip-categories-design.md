# Ticker: trip categories (0.6.0): design

Date: 2026-12-10. Status: approved in chat on 2026-12-10.

## Why

After a trip, the user wants to see where the money went. Today a trip shows its total, daily average, budget and entries by day, but nothing groups spending by kind. Categories were listed out of scope in the Trips design (2026-11-23) and are the first trip extra picked.

## Goals

- Every trip entry can carry one category from a fixed list of seven.
- A finished (or running) trip shows a "Where it went" breakdown: each category's amount in the home currency and its share.
- Sorting a trip's entries afterwards is quick: a quick-sort run with one tap per entry.
- Adding stays one tap: entries saved from Convert and receipts arrive uncategorised.

## Non-goals

- Categories the user names, renames or deletes (the user chose the fixed list; the stored key leaves room for custom ones later).
- Guessing a category (from the note, the receipt or the shop).
- Filtering the entry list by category, per-category budgets, charts beyond the bars in the card.
- Picking a category at the moment of a one-tap Add on Convert or a receipt's "Add to trip".

## Anti-goals

- Losing or corrupting existing trips on the upgrade. This is the trips database's first schema change and the user's real trips are on the phone.
- A breakdown that doesn't add up to the trip's total.
- A busier everyday trip screen: the entry rows stay as they are.
- A new library, Gradle plugin or permission.

## Approaches

- **A. A nullable `category` column on `entry` holding a fixed key, added by Room's auto-migration 1 → 2.** Chosen: the smallest change that fits a fixed list.
- **B. A `category` table with IDs.** Rejected: it only pays off for user-named categories, which the user ruled out.
- **C. The category inside the note text.** Rejected: it garbles notes and the CSV.

Sorting UI (the user picked the quick-sort run):
- One at a time from the entry editor: nothing new, but three taps per entry. Kept as a secondary path.
- **Quick-sort run: chosen.** One small screen, one tap per entry.
- Chips on every entry row: rejected, it crowds the trip screen at 360 dp.

## Design

**The list**
- `enum class Category { FOOD, GROCERIES, TRANSPORT, LODGING, ACTIVITIES, SHOPPING, OTHER }`, in that order everywhere (chip rows, the breakdown's ties).
- English names: Food & drink, Groceries, Transport, Lodging, Activities, Shopping, Other. Translated in all 13 languages under the 0.4.0 style rule (short and plain). Each name has to fit a chip at 360 dp.
- "Uncategorised" (no category) is not a member of the list and is never stored as `OTHER`.

**Storage**
- `Entry` gains `category: Category? = null`; `EntryEntity` gains `category: String?` holding the enum name. An unknown stored value reads as null (never a crash), so a later version can add keys.
- `TripsDatabase` goes to version 2 with `autoMigrations = [AutoMigration(from = 1, to = 2)]`. Still no destructive fallback. `app/schemas/.../2.json` is generated and committed; `1.json` stays unchanged.
- `TripDao` gains a single-column update for the quick-sort and editor, e.g. `UPDATE entry SET category = :category WHERE id = :id`, exposed through `TripsStore.setCategory(id: String, category: Category?)`. `FakeTripsStore` implements it.

**Logic (pure, JVM-tested)**
- `TripMath.byCategory(entries): List<CategoryShare>`: one row per category that has entries plus one for uncategorised, each with the counted total (sum of `TripMath.counted`), entry count and share of the trip total. Biggest amount first; ties in the enum order, uncategorised last on ties. The amounts sum exactly to `TripMath.total`. Shares are for display only; the bar uses them, the text shows the money.
- Share when the trip total is 0 (all entries zero or none): no breakdown card.

**Trip screen: "Where it went" card**
- Under the summary card, shown when the trip has at least one entry.
- One row per category with entries: name, a thin bar of its share, the amount in the home currency (formatted like the summary) and the percentage, plainly rounded to whole numbers; a share above 0 that rounds to 0 shows "<1%". The money adds up exactly; the percentages may sum to 99 or 101.
- When some entries have no category, a last row "N uncategorised" with their amount, and a "Sort" button that opens the quick-sort run. When everything is sorted the row is gone.
- If no entry has a category yet, the card shows just the uncategorised row with "Sort", so the feature is discoverable.

**Quick-sort run**
- Route `trip/{id}/sort`, outside the dock like `trip/{id}` (the dock keeps its Trips highlight; add the route to `BottomBar`'s Trips set). Back returns to the trip screen.
- Steps through the trip's uncategorised entries, oldest first, as they were when the run opened (an entry added meanwhile is not pulled in).
- Each step shows one card: the note or the default label the trip screen uses, the original amount and code, the counted home amount, the date and time, card or cash. Below it, the seven category chips and a Skip button, plus "3 of 12".
- A chip tap saves that category and moves to the next entry. Skip moves on without saving. Undo goes back one step and clears what that step set (or re-shows a skipped entry); it can be tapped repeatedly back to the first entry of the run, is hidden on the first step, and is available from the end screen.
- Each card reads the entry fresh from the store. An entry deleted elsewhere during the run is skipped silently.
- At the end: "All sorted" (or "N skipped") and a Done button back to the trip screen. Running it again only shows what is still uncategorised.

**Entry editor and manual Add**
- Both are `EntryEditorDialog` / `EntryEditorViewModel` (new when `isNew`). Both get a "Category" chip row (single choice; tapping the selected chip clears it). The editor shows the entry's current category. Saved with the rest of the entry.

**CSV**
- New last column `category` with the enum key (`FOOD`, …) or empty. Header: `…,payment,source,category`. Appending keeps existing column positions for anyone's spreadsheet.

**Backup**
- `VERSION` stays 1. Each entry gains an optional `category` field with the enum key, omitted or null when uncategorised. 0.5.0 already decodes with `ignoreUnknownKeys`, so it restores new files, without categories.
- Decoding an unknown key gives null. A restore still never overwrites: an older backup can't clear categories set since.

**Release 0.6.0**
- versionName "0.6.0", versionCode 10, ABI codes 100–103, changelogs `103.txt` in all 13 fastlane folders, a 0.6.0 block in the F-Droid yml with `COMMIT_HASH` placeholders, `CurrentVersionCode: 103`.
- en changelog: "New: trip categories. Sort a trip's spending into seven categories with a quick one-tap run, and see where the money went." Translated in the other twelve listings; the full descriptions' Trips line gains categories.

## Tests (JVM)

- `TripMath.byCategory`: sums equal `TripMath.total` to the minor unit (including entries with `actualHome`), ordering, ties, uncategorised row, empty trip.
- Mapping: `Entry` ↔ `EntryEntity` keeps the category; an unknown stored string reads as null.
- Schema: `2.json` has `entry.category` as a nullable TEXT column and the same other columns as `1.json`; the database class declares the 1 → 2 auto-migration. (Room's own migration test runs on a device and would wipe the app, so it is not used.)
- Backup: round trip keeps categories; a version-1 file without the field decodes to null; a file with an unknown key decodes to null; merge never overwrites.
- CSV: header ends in `category`; values are keys or empty.
- Quick-sort view model: order, chip saves and advances, Skip, Undo of a set and of a skip, end state, entries added mid-run not pulled in.
- Entry editor: picking, clearing and saving a category.
- String parity: the new keys in all 13 languages.

## Calls made by the designer (the user can strike any)

- The seven categories and their order.
- The receipt's "Add to trip" stays uncategorised; no guessing.
- CSV uses English keys, as `payment` and `source` do, and appends the column at the end.
- The backup keeps version 1 with an optional field, so 0.5.0 can still restore.
- The breakdown card appears even before anything is sorted, showing just "N uncategorised · Sort".
- Quick-sort Undo is a stack within the run, hidden on the first step, available from the end screen.
- Percentages are plainly rounded, with "<1%" for slivers; only the money must add up exactly.
- The entry rows on the trip screen don't show the category; it shows in the card, the editor and the CSV.

## Left to the builder

- Translations of the category names and new labels, inside the style rule.
- Exact layout of the card and the quick-sort screen, in the existing Neon style and theme.

## Check on the phone

Before installing, the user makes a backup from All trips. Then `adb install -r`: existing trips open with all entries uncategorised and the totals unchanged. Run a quick-sort on a trip (only with the user's OK, since it changes their data, or on a test trip the user agrees to), check the card adds up, the CSV column, and Hungarian and Polish widths at 360 dp. Reset language and theme to System afterwards.

## Constraints

Same as earlier releases: no new dependencies, permissions or fonts; minSdk 26; money as `BigDecimal`, never `Double`; `adb install -r` only; never uninstall or run connected tests; ask before creating test trips; no commit, tag or push without the user's OK.
