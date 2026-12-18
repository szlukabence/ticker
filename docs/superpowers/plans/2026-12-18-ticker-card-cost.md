# Card cost and offer check (0.7.0) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A trip shows what the user's card really cost over the reference rate, and a sheet on Convert tells them whether to accept a card terminal's offer.

**Architecture:** Two pure calculations (`TripMath.cardCost`, `OfferCheck.evaluate`) share one `Markup` helper. `TripViewModel` feeds a new card on the trip screen. A new `OfferCheckViewModel` feeds a bottom sheet opened from Convert's header, where its icon replaces Refresh. `ConvertViewModel` re-reads the fee and payment type whenever Convert comes back on screen.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, DataStore, JUnit 4 JVM tests.

**Spec:** `docs/superpowers/specs/2026-12-18-ticker-card-cost-design.md`

## Global Constraints

- No new dependencies, Gradle plugins, permissions or fonts. minSdk 26.
- Money is `BigDecimal`, never `Double`.
- No change to the trips database, its schemas, the backup or the CSV. Nothing here edits an entry.
- Percentages are basis points rounded half up to 10 (0.1%) and shown with `Fee.label`.
- A payment or offer below 80% or above 150% of the reference amount is treated as a typing slip; exactly 80% and 150% are accepted.
- A card cost needs at least 3 payments. `at` and `rateAt` may be at most 72 hours apart.
- An offer within 0.5% of the card's cost, inclusive, is "about the same".
- Every new string goes into `values/strings.xml` and all 12 translations (`hu de fr es it pt-rBR pl nl tr cs ru uk`). Plural forms: pl, cs, ru, uk one/few/many/other; fr, es, it, pt-rBR one/many/other; the others one/other. Style: short and plain, with each language's existing form of "you" and its existing words for the card fee (`fee_card_desc`) and the bank's charge (`trip_bank_tag`).
- Never run `connectedDebugAndroidTest`, never `adb uninstall`, never change phone settings; `adb install -r` only. Ask the user before changing trips on the phone. Reset app language and theme to System after testing.
- Local per-task commits on `main`; never tag or push. The spec and this plan go into the Task 1 commit.
- Full check: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` (lint must report 0 errors).

Paths below shorten `app/src/main/java/dev/ticker/converter` to `MAIN` and `app/src/test/java/dev/ticker/converter` to `TEST`.

## Review Focus

1. **A thousands separator typed into an amount:** `parseAmount` reads "20.900" as 20.9. The user must see "Check the amounts", never advice. Tests in Tasks 1 and 4.
2. **Fee changes racing with Convert's own copy:** quick − / + taps, or typing just as Convert comes back on screen, must never jump back to an older value. Test in Task 2.
3. **Offline for days, then used:** entries saved with rates more than 72 hours old are left out of the card cost, even though the purchase date is correct. Test in Task 1.
4. **Currencies collide:** the trip's home currency is already active on Convert, or Convert has only one favourite. The sheet must not compare a currency with itself or crash; it offers another favourite or asks for one. Tests in Task 4.
5. **Small screen with the keyboard open:** the verdict must be reachable at 360 dp in Hungarian, German and Polish. Phone check in Task 5.

---

### Task 1: The calculations

**Files:**
- Create: `MAIN/core/math/Markup.kt`, `MAIN/core/math/OfferCheck.kt`
- Modify: `MAIN/trips/TripMath.kt`
- Test: create `TEST/core/math/MarkupTest.kt`, `TEST/core/math/OfferCheckTest.kt`; modify `TEST/trips/TripMathTest.kt`

**Interfaces:**
- Consumes: `Converter.convert`, `Fee.apply`.
- Produces:

```kotlin
object Markup {
    /** [actual] against [reference] in basis points, half up to 10 (0.1 %). */
    fun bps(actual: BigDecimal, reference: BigDecimal): Int
    /** False when [actual] is outside 80 %..150 % of [reference], or [reference] is not above 0. */
    fun plausible(actual: BigDecimal, reference: BigDecimal): Boolean
}

enum class PayIn { LOCAL, OFFERED, EITHER }

sealed interface OfferVerdict {
    data object Incomplete : OfferVerdict
    data object NoRates : OfferVerdict
    data object NoPair : OfferVerdict
    data object Odd : OfferVerdict
    /** [saves] is in the offer's currency, unrounded, never negative. */
    data class Advice(val pay: PayIn, val saves: BigDecimal, val markupBps: Int) : OfferVerdict
}

object OfferCheck {
    fun evaluate(price: BigDecimal?, priceCode: String, offer: BigDecimal?, offerCode: String?, feeBps: Int, snap: RateSnapshot?): OfferVerdict
}

// trips/TripMath.kt
/** [count] payments that can be compared; [bps] is null until there are [TripMath.CARD_COST_MIN]. */
data class CardCost(val count: Int, val bps: Int?)
// in object TripMath
const val CARD_COST_MIN = 3
fun cardCost(trip: Trip, es: List<Entry>): CardCost
```

- [ ] **Step 1: Write the failing tests**

`MarkupTest`:
- `roundsToATenthOfAPercent`: `bps(20900, 19750) == 580`; `bps(39840, 40000) == -40`; `bps(40010, 40000) == 0`.
- `plausibleIncludesItsEdges`: reference 40000 → true for 32000 and 60000; false for 31999 and 60001; false for reference 0.

`OfferCheckTest` (a snapshot with `usdPer` HUF = 1, so CZK = 15.8 gives 15.8 HUF per CZK; a second one with CZK = 100):
- `terminalDearerThanTheCard`: 1250 CZK, offer 20900 HUF, fee 200 → `LOCAL`, `saves` compares equal to 755, `markupBps == 580`.
- `edgesOfAboutTheSame`: 100 CZK at 100, fee 200, so the card costs 10200. Offers 10251 and 10149 → `EITHER`; 10252 → `LOCAL` with saves 52; 10148 → `OFFERED` with saves 52.
- `zeroFee`: same price, fee 0, offer 10300 → `LOCAL`, saves 300, `markupBps == 300`.
- `oddOffers`: same price: 8000 and 15000 give `Advice`; 7999 and 15001 → `Odd`.
- `thousandsDotReadAsDecimalIsOdd`: 1250 CZK at 15.8, offer `20.900` → `Odd`.
- `missingInput`: null price, null offer or null `offerCode` → `Incomplete`, also when `snap` is null.
- `noRates`: full input with null `snap` → `NoRates`; a code missing from the snapshot → `NoPair`.

`TripMathTest` (home HUF; 100 EUR at rate 400 is a reference of 40000):
- `cardCostComparesSums`: bank amounts 40800, 41000, 40960 → `CardCost(3, 230)`.
- `cardCostWeighsBigPaymentsMore`: 10 EUR charged 4400 and twice 1000 EUR charged 404000 → `CardCost(3, 100)`.
- `cardCostIgnoresTheSavedFee`: three entries with `feeBps` 200, `homeAmount` 40800 and bank amount 40800 → `bps == 200`.
- `cardCostCountsOnlyComparablePayments`: three good entries plus one each of: cash; code HUF; no bank amount; `at` 72 h + 1 s after `rateAt`; `at` 72 h + 1 s before `rateAt`; bank amount 408000 → `count == 3`, `bps` unchanged from the three alone.
- `cardCostAcceptsExactlyThreeDays`: `at` exactly 72 h after and before `rateAt` both count.
- `cardCostNeedsThree`: none → `CardCost(0, null)`; two → `CardCost(2, null)`.
- `cardCostCanBeZeroOrUnder`: three of 40000 → 0; three of 39840 → −40.

- [ ] **Step 2: Run them and see them fail**
  Run: `./gradlew :app:testDebugUnitTest --tests '*MarkupTest' --tests '*OfferCheckTest' --tests '*TripMathTest'`
  Expected: compile errors (`Markup`, `OfferCheck`, `cardCost` unresolved).

- [ ] **Step 3: Implement.** Use `MathContext.DECIMAL64`. `evaluate` checks in this order: incomplete input, no snapshot, no rate, implausible offer, advice. The card's cost is `Fee.apply(cost, feeBps)`. In `cardCost` the reference is `amount × rateToHome`, and each entry must pass `Markup.plausible` on its own before it is summed.

- [ ] **Step 4: Run them and see them pass.** Same command. Expected: PASS.

- [ ] **Step 5: Commit** (include the spec and this plan)
  Message: `Card cost and offer check: the calculations`

---

### Task 2: Convert keeps up with settings changed elsewhere

**Files:**
- Modify: `MAIN/ui/convert/ConvertViewModel.kt` (`setVisible`, line 162; the unused `visible` flow goes if nothing else reads it)
- Test: `TEST/ui/convert/ConvertViewModelTest.kt`

**Interfaces:**
- Produces: `ConvertViewModel.setVisible(true)` refreshes `feeOn`, `feeBps` and `lastPayment`. `ConvertRoute` already calls it on every resume, including coming back from another tab.

- [ ] **Step 1: Write the failing tests**
  - `comingBackUsesTheLastPayment`: start the VM and a trip, then `settings.update { it.copy(lastPayment = Payment.CASH) }`, `setVisible(false)`, `setVisible(true)`, `onAddToTrip()` → the entry's `payment` is `CASH` and its `feeBps` is 0.
  - `comingBackUsesTheNewFee`: `settings.update { it.copy(feeOn = true, feeBps = 230) }`, `setVisible(true)` → state has `feeOn` and `feeBps == 230`.
  - `comingBackKeepsWhatWasTyped`: type "42" with USD active, then change `expression` and `activeCode` in the repository only, `setVisible(true)` → the state still shows USD and 42.
  - `comingBackNeverUndoesANewerChange`: use a `SettingsRepository` test double whose `update` waits on a `Mutex` the test holds (first in, first out). Call `setVisible(true)`, then `onSetFee(210)`, `onSetFee(220)`, type a digit, then release it. At every emission after `onSetFee(220)`, `feeBps == 220`; the digit is still there; the stored `feeBps` ends at 220.

- [ ] **Step 2: Run them and see them fail**
  Run: `./gradlew :app:testDebugUnitTest --tests '*ConvertViewModelTest'`
  Expected: the first two FAIL with the old payment type and fee. The other two guard the fix and may already pass.

- [ ] **Step 3: Implement.** On `setVisible(true)`, wait for `local` to be loaded. Then read the stored settings through `settings.update { stored -> latest = stored; stored }`: updates run in order, so this read comes after every change Convert has already queued. Copy only the three fields, with `local.compareAndSet(before, …)` where `before` was taken before the read. If that fails, something changed meanwhile, so read again.

- [ ] **Step 4: Run them and see them pass.** Same command. Expected: PASS, including all existing tests in the class.

- [ ] **Step 5: Commit**
  Message: `Convert: use the fee and payment type changed on other screens`

---

### Task 3: "Your card" on the trip screen

**Files:**
- Modify: `MAIN/ui/trips/TripViewModel.kt`, `MAIN/ui/trips/TripScreen.kt` (a card between "Where it went" and the entries)
- Create: `MAIN/ui/text/MarkupText.kt`
- Modify: `app/src/main/res/values/strings.xml` and the 12 translations
- Test: `TEST/ui/trips/TripViewModelTest.kt`; create `TEST/ui/text/MarkupTextTest.kt`

**Interfaces:**
- Consumes: `TripMath.cardCost`, `TripMath.CARD_COST_MIN` (Task 1).
- Produces:

```kotlin
/** "About 2.3% over the rate", "… under the rate", or "About the same as the rate" for 0. */
fun markupText(bps: Int): UiText

enum class FeeAction { NONE, OFFER, SET }
/** [missing] > 0: too few payments yet, and [markup] is null. */
data class CardCostUi(val count: Int, val missing: Int, val markup: UiText?, val feeAction: FeeAction)
// TripUiState gains: val cardCost: CardCostUi? = null   (null when no payment can be compared)
// TripViewModel gains: fun onUseCardFee()
```

**Strings (en):**

| Key | Text |
|---|---|
| `card_cost_label` | YOUR CARD |
| `markup_over` | About %1$s over the rate |
| `markup_under` | About %1$s under the rate |
| `markup_same` | About the same as the rate |
| `card_cost_from` (plural) | From %1$d card payment / From %1$d card payments |
| `card_cost_missing` (plural) | Add what the bank charged to %1$d more card payment to see what your card costs / … %1$d more card payments … |
| `card_cost_use_fee` | Use as my fee |
| `card_cost_fee_set` | Set as your card fee |

Hungarian, as the tone to follow: "A KÁRTYÁD", "Kb. %1$s-kal az árfolyam felett", "Kb. %1$s-kal az árfolyam alatt", "Nagyjából az árfolyamon", "%1$d kártyás fizetés alapján", "Írd be a bank terhelését még %1$d kártyás fizetéshez, hogy lásd, mennyibe kerül a kártyád", "Legyen ez a díjam", "Beállítva kártyadíjnak".

- [ ] **Step 1: Write the failing tests**
  - `MarkupTextTest`: 230 → `Res(markup_over, ["2.3%"])`; −40 → `Res(markup_under, ["0.4%"])`; 0 → `Res(markup_same)`.
  - `TripViewModelTest`, with entries dated within 72 h of the fixture's `rateAt` (its `start`), and the `vm()` helper changed so the test can reach the settings fake:
    - `cardCostHiddenWithoutBankAmounts`: `cardCost == null`.
    - `cardCostSaysHowManyAreMissing`: one comparable payment → `count 1`, `missing 2`, `markup null`, `NONE`.
    - `cardCostShowsTheFigure`: bank amounts 40800, 41000, 40960 → `count 3`, `missing 0`, `markupText(230)`, `OFFER`.
    - `useCardFeeSetsFeeAndTurnsItOn`: from that state, `onUseCardFee()` → settings have `feeBps == 230` and `feeOn`; `feeAction` becomes `SET`; every other setting is unchanged.
    - `sameFeeTurnedOffIsStillOffered`: `feeBps` 230 with `feeOn` false → `OFFER`.
    - `noFeeOfferOutsideTheRange`: −40 → `NONE`; three of 44200 (10.5%) → `NONE`; three of 44000 (10%) → `OFFER`; three of 40000 (0%) → `OFFER`.

- [ ] **Step 2: Run them and see them fail**
  Run: `./gradlew :app:testDebugUnitTest --tests '*TripViewModelTest' --tests '*MarkupTextTest'`
  Expected: compile errors (`cardCost`, `markupText` unresolved).

- [ ] **Step 3: Implement the view model and strings.** `onUseCardFee()` takes the figure from the current entries, not from text, and does nothing unless the action is `OFFER`.

- [ ] **Step 4: Implement the card.** Same tile, label and spacing as `WhereItWent`. The figure is in the body style; "From N card payments" is dim. The button is a `NeonPillButton`; `SET` shows dim text in its place. The text column takes the remaining width and wraps, so the button is never squeezed out.

- [ ] **Step 5: Run the tests and see them pass**
  Run: `./gradlew :app:testDebugUnitTest --tests '*TripViewModelTest' --tests '*MarkupTextTest' --tests 'dev.ticker.converter.i18n.*'`
  Expected: PASS.

- [ ] **Step 6: Commit**
  Message: `Trips: show what your card cost over the rate`

---

### Task 4: The check sheet on Convert

**Files:**
- Create: `MAIN/ui/convert/OfferCheckViewModel.kt`, `MAIN/ui/convert/OfferCheckSheet.kt`
- Modify: `MAIN/ui/convert/ConvertScreen.kt` (the icon, the sheet), `MAIN/ui/convert/ConvertViewModel.kt` (`checkStart`), `MAIN/ui/theme/TickerIcons.kt` (`CardCheck`; `Refresh` stays, because the no-data banner uses it), `MAIN/ui/components/SyncBadge.kt` (optional refresh action)
- Modify: `app/src/main/res/values/strings.xml` and the 12 translations
- Test: create `TEST/ui/convert/OfferCheckViewModelTest.kt`; modify `TEST/ui/convert/ConvertViewModelTest.kt`

**Interfaces:**
- Consumes: `OfferCheck.evaluate`, `OfferVerdict`, `PayIn` (Task 1); `markupText` (Task 3); `parseAmount`; `EditorKeys.next()`; `ConvertViewModel.onSetFee`.
- Produces:

```kotlin
data class CheckStart(val amountText: String, val code: String)
// ConvertViewModel gains: fun checkStart(): CheckStart?   (null before settings load)

data class OfferCheckState(
    val priceText: String, val priceCode: String,
    val offerText: String = "", val offerCode: String? = null,
    val verdict: OfferVerdict = OfferVerdict.Incomplete,
    /** "755 HUF", formatted for the offer's currency; empty without advice or for EITHER. */
    val savesText: String = "",
)

class OfferCheckViewModel(
    rates: RatesRepository, settings: SettingsRepository, trips: TripsRepository,
    catalog: CurrencyCatalog, formatter: AmountFormatter, start: CheckStart,
) : ViewModel() {
    val state: StateFlow<OfferCheckState>
    fun onPrice(text: String); fun onPriceCode(code: String)
    fun onOffer(text: String); fun onOfferCode(code: String)
}

@Composable
fun OfferCheckSheet(vm: OfferCheckViewModel, catalog: CurrencyCatalog, feeBps: Int, onSetFee: (Int) -> Unit, onDismiss: () -> Unit)

// SyncBadge gains: onRefresh: (() -> Unit)? = null
```

The fee has one writer: the sheet's − / + call `ConvertViewModel.onSetFee`, so Convert's own copy stays right. `OfferCheckViewModel` takes the fee from the `settings` flow.

**Strings (en):**

| Key | Text |
|---|---|
| `check_open` | Check a terminal\'s offer |
| `check_title` | CHECK THE OFFER |
| `check_price` | Price |
| `check_offer` | Terminal asks |
| `check_pick` | Currency |
| `check_pay` | Pay in %1$s |
| `check_saves` | Saves about %1$s |
| `check_either` | About the same either way |
| `check_odd` | Check the amounts |
| `check_no_pair` | No rate for this pair |
| `check_terminal` | Terminal |
| `check_card` | Your card |
| `check_note` | Based on daily rates. Your bank\'s rate can differ. |

No rates at all uses the existing `convert_no_internet`. − and + use the existing `fee_lower` and `fee_raise`.

Hungarian, as the tone to follow: "Terminál ajánlatának ellenőrzése", "AJÁNLAT ELLENŐRZÉSE", "Ár", "A terminál ennyit kér", "Pénznem", "Fizess ebben: %1$s", "Kb. %1$s megtakarítás", "Nagyjából mindegy", "Ellenőrizd az összegeket", "Ehhez a párhoz nincs árfolyam", "Terminál", "A kártyád", "Napi árfolyamok alapján. A bankod árfolyama eltérhet."

- [ ] **Step 1: Write the failing tests**
  - `ConvertViewModelTest.checkStartUsesWhatIsTyped`: EUR active. "100" → `CheckStart("100", "EUR")`; "25×4" → "100"; "42.5" with decimal `,` → "42,5"; blank, "0", "5−9" and "5÷0" → amount "".
  - `ConvertViewModelTest.setFeeLeavesTheSwitchAlone`: `feeOn` false, `onSetFee(190)` → stored `feeBps == 190`, `feeOn` false.
  - `OfferCheckViewModelTest`:
    - `offerCurrencyIsTheTripsHome`: active trip with home HUF, start EUR → `offerCode == "HUF"`.
    - `offerCurrencySkipsThePriceCurrency`: trip home HUF, start HUF, favourites HUF, EUR → `"EUR"`.
    - `offerCurrencyWithoutATrip`: favourites EUR, HUF, start EUR → `"HUF"`.
    - `singleFavouriteAsksForACurrency`: favourites EUR only, start EUR, no trip → `offerCode == null`, verdict `Incomplete`, also after typing an offer.
    - `pickedCurrencyIsKept`: `onOfferCode("USD")`, then a trip starts → still `"USD"`.
    - `adviceFollowsTyping`: 100 EUR against HUF with `Fixtures.snapshot` and fee 200: an offer of 1.10 × the converted amount → `Advice` with `LOCAL` and `savesText` equal to the formatted difference plus " HUF"; clearing the offer → `Incomplete` and `""`.
    - `thousandsDotIsOdd`: 100 EUR, offer "40.000" → `Odd`.
    - `usesTheFeeEvenWhenSwitchedOff`: `feeOn` false, `feeBps` 300, an offer at 1.03 × the converted amount → `EITHER`; after `feeBps` becomes 0 → `LOCAL`.
    - `noRates`: no snapshot, both amounts typed → `NoRates`.

- [ ] **Step 2: Run them and see them fail**
  Run: `./gradlew :app:testDebugUnitTest --tests '*OfferCheckViewModelTest' --tests '*ConvertViewModelTest'`
  Expected: compile errors (`OfferCheckViewModel`, `checkStart` unresolved).

- [ ] **Step 3: Implement the view model, `checkStart` and strings.** `checkStart` goes through the existing `keypadText` and swaps in `decimalSeparator`. The starting offer currency is worked out once and only fills an empty `offerCode`. Text the user typed is never reformatted.

- [ ] **Step 4: Implement the sheet**
  - A `ModalBottomSheet` styled like `FeeSheet`, whose content scrolls and has `imePadding()`.
  - Two rows, each a decimal text field and a currency button that opens `CurrencyPicker`, excluding the other side's code. Both amounts are one line.
  - Focus starts on the offer when the price is filled in, else on the price.
  - Under the rows, the verdict: `Incomplete` shows nothing; `Odd`, `NoPair` and `NoRates` show their text in the warning colour; `Advice` shows "Pay in …" large in the accent colour with the saving under it, or `check_either`.
  - The terminal line uses `markupText` and shows with every `Advice`. The card line always shows, with − / + in `Fee.STEP_BPS` steps clamped to 0..`Fee.MAX_BPS`.
  - The verdict block has `liveRegion = LiveRegionMode.Polite`.

- [ ] **Step 5: Wire it into Convert**
  - `TickerIcons.CardCheck` (a card outline with a tick, same stroke as its neighbours) takes Refresh's place, described by `check_open`.
  - The open state is a `rememberSaveable` nullable key from `EditorKeys.next()`; the sheet's view model is keyed with it. So it survives rotation, and each opening starts fresh.
  - `SyncBadge(state.status, onRefresh = vm::onRefresh)` adds a custom accessibility action labelled `convert_refresh`. Nothing visible changes.

- [ ] **Step 6: Run the tests and see them pass**
  Run: `./gradlew :app:testDebugUnitTest --tests '*OfferCheckViewModelTest' --tests '*ConvertViewModelTest' --tests 'dev.ticker.converter.i18n.*'`
  Expected: PASS.

- [ ] **Step 7: Commit**
  Message: `Convert: check a card terminal's offer (takes the Refresh icon's place)`

---

### Task 5: Release 0.7.0

**Files:**
- Modify: `app/build.gradle.kts` (versionCode 11, versionName "0.7.0")
- Create: `fastlane/metadata/android/<each of the 13 folders>/changelogs/113.txt`
- Modify: `fastlane/metadata/android/<each>/full_description.txt`
- Modify: `docs/fdroid/io.github.szlukabence.ticker.yml` (a 0.7.0 block for codes 110–113 like the 0.6.0 one, `commit: COMMIT_HASH`; `CurrentVersion: 0.7.0`, `CurrentVersionCode: 113`)

- [ ] **Step 1: Texts**, translated into the other 12 listings:
  - en `113.txt`: "New: check a card terminal's offer before you pay, and see what your card really cost on a trip."
  - hu `113.txt`: "Új: fizetés előtt ellenőrizheted a kártyaterminál ajánlatát, és láthatod, mennyibe került valójában a kártyád egy úton."
  - Convert list, after the card fee item: "<li>Check a card terminal's offer: see whether to pay in the local currency or your own.</li>"
  - Trips list, after the "Correct an entry" item: "<li>See what your card really cost over the reference rate.</li>"
  - Every `113.txt` under 500 characters and every full description under 4000.

- [ ] **Step 2: Version and recipe** as listed above.

- [ ] **Step 3: Full check**
  Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
  Expected: all green, lint 0 errors. `git diff 294cc78 -- app/schemas` is empty.

- [ ] **Step 4: Phone check** (ask the user first; note the trip totals, the saved fee and whether FEE is on)
  - `adb install -r app/build/outputs/apk/debug/app-debug.apk` (`adb mdns services` finds the phone; the user gives port and pairing code). Trip totals are unchanged.
  - Open the check with and without an active trip. A dear offer, a close one and one typed with a thousands dot each give the right answer. Rotate with amounts typed: they stay.
  - With the keyboard open, the verdict can be reached. Check widths in Hungarian, German and Polish: the sheet, Convert's header and the trip card.
  - Pull to refresh still works.
  - Look at "Your card" on an existing trip. Add bank amounts or tap "Use as my fee" only with the user's OK.
  - Put the saved fee and the FEE switch back, then set language to System default and theme to System.

- [ ] **Step 5: Commit** (no tag, no push)
  Message: `Ticker 0.7.0`
