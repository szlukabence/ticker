# Ticker Settings and five new languages (0.4.0): design

Date: 2026-12-04. Status: approved in chat on 2026-12-04.

## Why

Ticker should reach more people on F-Droid, and most of F-Droid's non-English users read German, French, Spanish, Italian or Portuguese. People also need a way to pick Ticker's language inside the app: today it only follows Android's per-app language setting, which exists only on Android 13 and newer. Meanwhile the Convert header carries two controls (theme and About) that don't belong to converting. A Settings page gives the language picker, the theme switch and About one home, and clears the header.

## Goals

- Five new languages: German (`de`), French (`fr`), Spanish (`es`), Italian (`it`) and Brazilian Portuguese (`pt-BR`). The user accepts drafted (machine-written) translations.
- A Settings page with Language, Appearance and About.
- The language can be picked inside the app on every supported Android version (8 and newer).
- The F-Droid store listing in the five new languages too (builder's proposal, see "Calls made by the designer").

## Non-goals

- More languages beyond these five. Polish, Russian, Ukrainian, Chinese and Japanese may come in a later release.
- Right-to-left languages.
- New settings beyond language and theme. The fee already has its own sheet. The dark theme is already pure black, so no extra "true black" option is needed.
- A translation platform such as Weblate.

## Anti-goals

- Number format must keep following the phone's region, not the chosen language (as `SystemLocale` already does for Hungarian).
- No new library or permission.
- No text that is cut off or overflows in German or French on a 360 dp-wide screen.

## Approaches (Android 8 to 12, which have no per-app language setting)

- **A. A small built-in switch.** Chosen by the user. Ticker saves the chosen language itself and applies it to its own screens. No new library. Known gap: on those older phones the widget and the Quick Settings tile stay in the phone's language.
- **B. The AndroidX AppCompat library.** Rejected: a new dependency, plus switching the main activity and its theme to AppCompat, and the widget and tile still stay in the phone's language on older phones.
- **C. Hide the language row on Android 8 to 12.** Rejected: F-Droid users more often have older phones and custom ROMs, which works against the reason for this release.

## Design

**Convert header**
- The theme button (`ThemeButton`) and the About button are removed. One gear button opens Settings.
- The header goes from fee chip, Edit, Refresh, theme, About to fee chip, Edit, Refresh, Settings.

**Settings page**
- Full screen, in the same style as the About page (`FullScreenDialog`). Back closes it.
- **Language:** "System default" first, then each language under its own name: English, Magyar, Deutsch, Français, Español, Italiano, Português (Brasil). The current choice has the same check mark the theme menu uses today. Picking a language applies it straight away.
- **Appearance:** System, Light, Dark. The same three choices and the same saved setting as today's theme menu. Camera stays dark.
- **About:** one row that opens the existing About page.

**How the language is applied**
- One small component, `AppLanguage`, owns the choice. A null tag means "System default".
- **Android 13 and newer:** it reads and writes Android's own per-app language (`LocaleManager.applicationLocales`). The choice in Settings and the one in the phone's settings are the same value. Android recreates the screen on its own when it changes.
- **Android 8 to 12:** the tag is saved in a small SharedPreferences file, because it has to be read synchronously before any screen is drawn. `MainActivity` (and `TickerApp`, so text built from the app context follows too) wraps its base context with that locale, and the activity is recreated after a change.
- It must not call `Locale.setDefault`. `SystemLocale` and number formatting keep using the phone's own locale on every version.
- **Currency names** come from `CurrencyCatalog`, which currently reads `Locale.getDefault()` and only localises for `hu`. Its locale source becomes the app's text language (from `AppLanguage`), and its localised languages become `hu, de, fr, es, it, pt`. Otherwise currency names would stay in the phone's language on Android 8 to 12.
- `localeFilters` in `app/build.gradle.kts` gains the five languages, so `generateLocaleConfig` lists them for Android's own language screen. Brazilian Portuguese uses the folder `values-pt-rBR`; the builder checks which spelling `localeFilters` needs.
- `AppLanguage` is a plain value read at call time, not something observed. A change always recreates the screen, and anything that resolves text or names reads it again then.
- **After a change:** the Settings page stays open after the recreation (its open flag is saveable). ViewModels survive the recreation, so none of them may keep currency names or other text resolved in the old language: they re-read them. The widget is asked to redraw, so on Android 13+ it shows the new language at once.
- **Upgrading from Android 12 to 13:** on the first start on 13+, if the SharedPreferences tag is set and Android's per-app language is empty, the tag is copied into Android's setting once and then cleared.
- **Dates** (for example trip dates and month names) follow the app's text language on every version, as they already do on Android 13+. Numbers keep the phone's region.
- `pt-BR` counts as `pt` for currency names (the catalog checks the language part). The names come from Android's own `java.util.Currency` data.
- Changing language is only possible from Settings, where no trip editor is open, so no unsaved draft is at risk.

**Translations**
- New folders: `values-de`, `values-fr`, `values-es`, `values-it`, `values-pt-rBR`, each with every key in `values/strings.xml` and every plural with the quantity forms that language needs (lint must not report a missing quantity).
- Style: short and plain, matching the English and Hungarian tone. Use the formal or informal "you" the way common Android apps in that language do (German: informal "du" is fine for a small utility; the builder picks one style per language and keeps it).
- The tight spots are the ones Hungarian already showed: the Convert header, `+ Add` on Convert, the dock labels, and the Trips buttons.

**About**
- A line in About (all languages): translations other than English and Hungarian were drafted with a machine and corrections are welcome on GitHub. (Builder's proposal, see below.)

**Store listing**
- `fastlane/metadata/android/` gets `de-DE`, `fr-FR`, `es-ES`, `it-IT` and `pt-BR`, each with `title.txt`, `short_description.txt`, `full_description.txt` and `changelogs/83.txt`. Screenshots stay as they are. The `en-US` listing is the source to translate; `hu-HU` only gets its `83.txt`.

**Release 0.4.0**
- versionCode 8, ABI codes 80–83, changelogs `83.txt` in every listing language, and a 0.4.0 entry in the F-Droid yml.
- en changelog: "Settings page: pick Ticker's language right in the app, switch between light and dark, and find About. New languages: German, French, Spanish, Italian and Brazilian Portuguese."

## Tests (JVM)

- The string parity test covers all seven languages: same keys, same placeholders and same plural keys.
- The no-hardcoded-text test stays green.
- The language list: the seven entries, their tags and their own-language names, as plain data.
- `CurrencyCatalog` gives German names for a few codes when the language source says `de`, while number formatting keeps the phone locale.

## Calls made by the designer (the user can strike any)

- The machine-drafted note in About: honest about the quality and invites fixes.
- The translated store listings: the F-Droid page is where new users decide, so it matters more for reach than the app's own text.
- Picking a language applies it at once, with no confirm step.
- Dates follow the app's language; numbers follow the phone's region.
- A language saved on Android 12 carries over once when the phone upgrades to 13.
- Long-lived screens re-read names and text after a language change; the widget redraws.

## Left to the builder

- The gear glyph, drawn in the same style as the other `TickerIcons`.
- The exact Settings layout, matching the About page.
- The translation wording, inside the style rule above.

## Check on the phone

Settings in each of the seven languages on the user's phone, the Convert header and dock in German and French, switching language and theme back and forth, and "System default" returning to the phone's language. Afterwards set the app back to System default and the theme back to System.

## Constraints

Same as earlier releases: no new dependencies or permissions, `adb install -r` only, no commit, tag or push without the user's OK.
