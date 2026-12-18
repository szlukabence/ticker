# Ticker: what your card costs, and checking a terminal's offer (0.7.0): design

Date: 2026-12-18. Status: approved in chat on 2026-12-18.

## Why

Both features answer "what does paying by card abroad really cost me?".

- **Afterwards:** trip entries already store the saved rate and, when the user fills it in, what the bank charged. Nothing compares the two, so the card fee setting stays a guess (2% by default).
- **At the till:** card terminals and ATMs offer to charge in the home currency, usually at a poor rate. Ticker has the rate but can't judge an offer.

## Goals

- A trip with enough bank amounts shows how far above the reference rate the card really was, and can set the card fee to that figure in one tap.
- Typing a terminal's offer tells the user which currency to pay in and roughly how much that saves.
- Convert always uses the current fee and the last payment type, wherever they were changed.

## Non-goals

- A figure across several trips, or per card or per bank.
- Saving checked offers, or adding one to a trip.
- Reading the terminal's screen with the camera.
- Flat fees (an ATM operator's fee, a bank's minimum charge) as their own field.
- Historical rates for backdated entries.

## Anti-goals

- A confident answer the data can't support. Rates are daily, so close calls and odd inputs must say so.
- A change to stored trips: no database, backup or CSV change. Nothing here edits an entry.
- A more crowded Convert header.
- A new library, Gradle plugin or permission.

## Approaches

Where the check opens from (the user picked A):
- **A. An icon in place of Refresh in Convert's header. Chosen.** One tap at the till. Pulling down and opening the app still refresh.
- **B. Inside the card fee sheet.** Rejected: that sheet opens with a long press, so few people would find it.
- **C. A button on the line below the title.** Rejected: it competes with the rate status and the trip's Add button, and is tight in German and Polish.

How the card cost is worked out (designer's call):
- **A. One ratio of sums: all bank charges over all the same amounts at the saved rate. Chosen.** Bigger payments count for more, so rounding on small ones barely matters.
- **B. The average of each payment's own percentage.** Rejected: one coffee would weigh as much as a hotel.

## Design

### 1. "Your card" on the trip screen

```
YOUR CARD
About 2.3% over the rate
From 6 card payments        [Use as my fee]
```

**Which entries count.** All of these must hold:
- paid by `CARD`, with `actualHome` set, and `code` different from the trip's home currency;
- `at` and `rateAt` at most 3 days (72 hours) apart, in either direction. Otherwise the result mostly measures rate movement;
- the entry's own markup is between −20% and +50%. Anything outside is almost certainly a typing slip.

**The figure**
- `sum(actualHome) / sum(amount × rateToHome) − 1`. It uses the raw rate, never `homeAmount`, which may already include a fee.
- Rounded half up to 0.1% and shown with `Fee.label`, like the fee setting.

**What the card shows**

| Entries that count | Shown |
|---|---|
| 0 | no card |
| 1 or 2 | "Add what the bank charged to N more card payments to see what your card costs" |
| 3 or more | the figure and "From N card payments" |

- Wording: "About 2.3% over the rate", "About 0.4% under the rate", or "About the same as the rate" when it rounds to 0.
- It sits under "Where it went" and above the entries.

**"Use as my fee"**
- Sets `feeBps` to the rounded figure and turns `feeOn` on.
- Shown only when the rounded figure is between 0% and 10% (`Fee.MAX_BPS`).
- When the fee is already on at that figure, the text "Set as your card fee" replaces the button. This is also the confirmation after a tap.

### 2. The check sheet

```
CHECK THE OFFER
Price             1,250   CZK
Terminal asks    20,900   HUF

PAY IN CZK
Saves about 755 HUF

Terminal   5.8% over the rate
Your card  2%        [−] [+]

Based on daily rates. Your bank's rate can differ.
```

**Opening it**
- A new icon (a payment card with a tick) takes Refresh's place in Convert's header, described as "Check a terminal's offer". It is hidden while editing the list, like its neighbours.
- It opens a bottom sheet over Convert. Its contents survive rotation. Every opening starts fresh from what Convert shows.

**What it starts with**
- **Price:** Convert's active currency and its typed amount, with a sum already worked out. Blank when that amount is zero, negative or not valid.
- **Terminal's currency:** the active trip's home currency, unless that is the price currency. Otherwise the first other favourite. With neither, the user picks one.
- **Terminal's amount:** blank, with the keyboard focus on it when the price is filled in.
- **Your card:** the saved fee, even when FEE is off on Convert. FEE decides whether conversions include the fee; here the payment is always by card.

**Changing things**
- Both currencies open the existing `CurrencyPicker`, which leaves out the other side's currency.
- Amounts use the phone's number keyboard and `parseAmount`, like the trip fields.
- − and + move the fee by 0.1% and save it as the card fee. They don't turn FEE on or off.

**The answer** updates as the user types. With `cost = price × rate` and `card = cost × (1 + fee)`:

| Case | Shown |
|---|---|
| an amount is missing or not valid | nothing yet |
| no rate for the pair, or no rates at all | "No rate for this pair", or the existing no-rates text |
| the offer is more than 20% under or 50% over `cost` | "Check the amounts": no advice |
| the offer is within 0.5% of `card` | "About the same either way" |
| the offer is above `card` | "Pay in CZK", "Saves about (offer − card) HUF" |
| the offer is below `card` | "Pay in HUF", "Saves about (card − offer) HUF" |

- The "Check the amounts" row also catches a thousands dot read as a decimal point ("20.900" typed for 20 900).
- The terminal's markup is `offer / cost − 1`, rounded and worded as in part 1. It shows in every case that gives advice, including "About the same".
- The result is announced to screen readers when it changes.

### 3. Convert keeps up with settings

`ConvertViewModel` reads the settings once and then works from its own copy, so changes made elsewhere don't reach it. Today that means a payment type last saved as Cash in the entry editor isn't used by the next one-tap Add on Convert.

- Whenever Convert comes back on screen it re-reads `feeOn`, `feeBps` and `lastPayment`. It leaves its other fields alone, because it is the one that changes them.
- A quick series of key presses or fee steps must never jump back to an older value.

### 4. Refresh without the icon

- Pulling down, opening the app and Retry on the no-data banner are unchanged.
- Pulling is hard with a screen reader, so the rate status line gets a "Refresh rates" accessibility action, reusing the `convert_refresh` text.

### 5. Release 0.7.0

- versionName "0.7.0", versionCode 11, ABI codes 110–113, `113.txt` in all 13 fastlane folders, and the F-Droid yml updated as for 0.6.0.
- English changelog: "New: check a card terminal's offer before you pay, and see what your card really cost on a trip."
- The full descriptions gain one line under Convert and one under Trips, in all 13 languages.
- New texts in all 13 languages, under the existing short-and-plain style rule.
- The store screenshots of Convert still show the Refresh icon. Retaking them is left for the F-Droid resubmission.

## Tests (JVM)

- **Card cost:** the weighted figure; each exclusion (cash, home currency, no bank amount, 3 days exactly and just over, a typing slip); 0, 2 and 3 entries; a stored fee doesn't change the result; over, under and zero.
- **Use as my fee:** sets both settings; hidden below 0% and above 10%; the "already set" state.
- **Offer check:** each row of the table, and the edges at 0.5%, −20% and +50%; a 0% fee; currencies with 0 and 2 decimals; the example above gives 5.8% and 755 HUF at 15.8 HUF per CZK.
- **Check sheet view model:** starting values with and without a trip, with the trip's home currency active, with one favourite, and with a sum typed; fee steps are saved and leave FEE alone.
- **Convert:** after a change elsewhere, coming back uses the new fee and payment type; the typed amount and active currency stay.
- **String parity:** the new keys in all 13 languages.

## Calls made by the designer (the user can strike any)

- 3 payments before a figure is shown, and the 3-day limit.
- The −20% to +50% range for typing slips, in both features.
- 0.5% counts as "about the same".
- "Use as my fee" also turns FEE on.
- The check uses the saved fee even when FEE is off, and changing it there changes the saved fee.
- The check is not tied to trips and saves nothing.

## Left to the builder

- The icon's drawing and the exact layout, in the existing Neon style.
- Translations, inside the style rule.

## Check on the phone

Install with `adb install -r`. Trip totals must be unchanged. Open the check with and without an active trip, try the example, and check widths at 360 dp in Hungarian, German and Polish, with the keyboard open. Look at "Your card" on an existing trip; adding bank amounts to the user's entries needs their OK. "Use as my fee" and the fee steps change the saved fee, so note it first and put it back. Reset language and theme to System afterwards.

## Constraints

Same as earlier releases: no new dependencies, permissions or fonts; minSdk 26; money as `BigDecimal`, never `Double`; `adb install -r` only; never uninstall or run connected tests; ask before changing trips on the phone; no commit, tag or push without the user's OK.
