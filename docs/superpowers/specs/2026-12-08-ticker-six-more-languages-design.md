# Ticker: six more languages (0.5.0): short design

Date: 2026-12-08. Status: approved in chat on 2026-12-08.

## Why

Same reason as 0.4.0: reach more people on F-Droid. These six languages rank high among F-Droid's translation languages. Russian and Ukrainian carry the biggest audiences of the six.

## Goals

- Polish (`pl`), Dutch (`nl`), Turkish (`tr`), Czech (`cs`), Russian (`ru`) and Ukrainian (`uk`), drafted with machine translation (accepted by the user for 0.4.0, same here).
- Titles stay readable and look finished in Russian and Ukrainian.
- F-Droid store listing in the six languages.

## Non-goals

- Chinese, Japanese and any right-to-left language (later, if ever: they need a font decision of their own).
- A translation platform such as Weblate.
- Cyrillic trip names typed by a user in a Latin-script language. These already fall back to the system font today and stay that way.

## Anti-goals

- No new font file, library or permission.
- Numbers keep following the phone's region (unchanged `SystemLocale` behaviour).
- No text cut off or overflowing at 360 dp in any of the six languages.

## Approaches (Cyrillic titles; Space Grotesk has no Cyrillic letters)

- **A. Titles in JetBrains Mono for Russian and Ukrainian.** Chosen by the user. No new file, fits the ticker look, but wider. The phone check covers widths.
- **B. A Cyrillic grotesk such as Manrope.** Rejected: about 200 KB and a font credit for two languages. It remains the fallback if A looks wrong on the phone.
- **C. Android's own fallback.** Rejected: titles mixing two fonts look unfinished.

## Design

**Languages**
- Resource folders `values-pl`, `values-nl`, `values-tr`, `values-cs`, `values-ru`, `values-uk`. Each has every key in `values/strings.xml`, and every plural has the quantity forms that language needs. Polish, Czech, Russian and Ukrainian have `one`, `few`, `many` and `other`; Dutch and Turkish have `one` and `other`. Lint must not report a missing quantity.
- `localeFilters` gains `pl, nl, tr, cs, ru, uk`.
- `AppLanguage.options` adds them after Português (Brasil), each under its own name: Polski, Nederlands, Türkçe, Čeština, Русский, Українська.
- `CurrencyCatalog`'s localised languages gain the same six codes.
- Style: as in 0.4.0. Short and plain. One form of "you" per language, picked the way common Android apps in that language do, and kept throughout.
- Turkish: the code's case changes act only on currency codes and use Kotlin's locale-neutral `uppercase()`, so the dotted/dotless i trap does not apply. Capitalised UI labels are written in capitals in the translation itself, with the right Turkish letters (`İ`, `I`).

**Cyrillic titles**
- The title styles (`headlineSmall`, `titleMedium`, `titleSmall`) use JetBrains Mono instead of Space Grotesk when the text shown is Russian or Ukrainian.
- The switch is a resource, not a language check in code: a `bool` resource that is `false` by default and `true` in `values-ru` and `values-uk`. It therefore follows exactly the language the strings come from, whether picked in Settings, set in Android's settings, or inherited from a Russian or Ukrainian phone on "System default".
- `TickerTypography` becomes a function of that flag, and the theme reads the flag from the current resources. Everything else in the typography stays as it is (sizes, weights, the 3 sp letter spacing on `headlineSmall`).
- The currency symbol in `CurrencyRow` keeps Space Grotesk: it is a symbol, not language text.

**About**
- `about_translations` no longer lists languages: "Texts in languages other than English and Hungarian were drafted with machine translation. Corrections are welcome on GitHub." It is updated in all thirteen languages, so the note never needs touching again.

**Store listing**
- `fastlane/metadata/android/` gets the six languages, each with `title.txt`, `short_description.txt` (≤80 characters), `full_description.txt` and `changelogs/93.txt`, translated from `en-US`. Folder names follow F-Droid's locale list (the builder checks, e.g. `pl-PL`, `nl-NL`, `tr-TR`, `cs-CZ`, `ru-RU` and `uk` or `uk-UA`). The existing seven listings get only `93.txt`.

**Release 0.5.0**
- versionCode 9, ABI codes 90–93, changelogs `93.txt`, a 0.5.0 block in the F-Droid yml with `COMMIT_HASH` placeholders, `CurrentVersionCode: 93`.
- en changelog: "New languages: Polish, Dutch, Turkish, Czech, Russian and Ukrainian."

## Tests (JVM)

- String parity covers all thirteen languages: same keys, same placeholders, same plural keys.
- The language list: thirteen entries with their tags and own-language names.
- `CurrencyCatalog` gives Russian names for a few codes when the language source says `ru`.
- The title-font flag: `true` only in `values-ru` and `values-uk` (a resource-file test, like the parity test).

## Calls made by the designer (the user can strike any)

- The title font switches through a resource flag, so "System default" on a Russian phone gets it too.
- The About note stops listing languages.
- The new languages are appended to the picker after the existing ones rather than re-sorting the list.

## Left to the builder

- Translation wording, inside the style rule.
- The exact fastlane folder names, checked against F-Droid.

## Check on the phone

Russian and Ukrainian: Convert header, Settings, About, Trips list and a trip screen at the phone's width, titles in mono and nothing cut off. Polish and Czech: the same screens (long words). Turkish and Dutch: Settings and Convert. Then set the app back to System default and the theme back to System.

## Constraints

Same as earlier releases: no new dependencies, permissions or fonts. `adb install -r` only. Ask before creating test trips on the phone. No commit, tag or push without the user's OK.
