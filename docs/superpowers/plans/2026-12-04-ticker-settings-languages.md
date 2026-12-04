# Ticker Settings and five new languages (0.4.0) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A Settings page (language, theme, About) replaces the theme and About buttons on Convert, the language can be picked in the app on Android 8+, and Ticker ships in German, French, Spanish, Italian and Brazilian Portuguese.

**Architecture:** A new `core/AppLanguage.kt` owns the chosen language: Android's per-app language (`LocaleManager`) on API 33+, a SharedPreferences tag plus a wrapped base context on API 26–32. Text, dates and currency names follow `appLocale()`; numbers keep following `systemLocale()`. `MainActivity` drops its ViewModels when it is recreated in a different language, so no screen keeps text from the old one. The Settings page is a `FullScreenDialog` like About.

**Tech Stack:** Kotlin, Jetpack Compose, Navigation Compose, DataStore, Glance, JUnit (JVM tests: `./gradlew :app:testDebugUnitTest`, run from the repo root).

**Spec:** `/home/szlukabence/Work/currency-converter/docs/superpowers/specs/2026-12-04-ticker-settings-languages-design.md`

## Global Constraints

- No new dependencies or permissions.
- Never call `Locale.setDefault`. Numbers and the default currency use `systemLocale()` (phone region) on every Android version.
- Language tags: `en`, `hu`, `de`, `fr`, `es`, `it`, `pt-BR`; null = System default. Resource folders: `values-de`, `values-fr`, `values-es`, `values-it`, `values-pt-rBR`.
- Own-language names, exactly: English, Magyar, Deutsch, Français, Español, Italiano, Português (Brasil).
- Camera stays dark.
- Phone: `adb install -r` only. Ask the user before running connectedDebugAndroidTest or `adb uninstall`. After phone testing set the app back to System default language and System theme.
- The commit steps below are local per-task commits, as in the 0.3.x builds. Never tag or push.
- The spec and this plan are uncommitted: include them in the Task 1 commit.

## Review Focus

1. Changing language while a trip screen or the all-trips list is open (pushed nav entries): no crash, the screen comes back in the new language with its back stack intact.
2. Changing language in Android's own settings (API 33+) while Ticker is in the background: on return, currency names, trip dates and the widget are in the new language.
3. Android 8–12 path (an emulator or a 12 phone if available, else code reading): the choice survives killing the app, "System default" returns to the phone's language, and numbers keep the phone's decimal separator in every language.
4. German and French on a 360 dp-wide screen: Convert header (fee chip, Edit, Refresh, gear), `+ Add`, the four dock labels, the Trips buttons and the Settings rows have no cut-off text.
5. Plurals: lint reports no missing quantity for fr, es, it, pt-BR (CLDR gives them a `many` form).

---

### Task 1: The language mechanism

**Files:**
- Create: `app/src/main/java/dev/ticker/converter/core/AppLanguage.kt`
- Modify: `app/src/main/java/dev/ticker/converter/TickerApp.kt`, `MainActivity.kt`, `AppContainer.kt`, `data/catalog/CurrencyCatalog.kt` (`fromAssets`), `ui/trips/TripsViewModel.kt:99`, `ui/trips/EntryEditorViewModel.kt:175`
- Test: `app/src/test/java/dev/ticker/converter/core/AppLanguageTest.kt`, `app/src/test/java/dev/ticker/converter/data/catalog/CurrencyCatalogTest.kt`

**Interfaces:**
- Produces (in `AppLanguage.kt`):
  - `data class LanguageOption(val tag: String, val name: String)`
  - `object AppLanguage {`
    - `val options: List<LanguageOption>` — the seven, in the order of Global Constraints.
    - `fun init(context: Context)` — called from `TickerApp.onCreate` before `AppContainer`; does the 12→13 migration.
    - `fun current(context: Context): String?` — chosen tag, null = System default.
    - `fun set(activity: Activity, tag: String?)` — API 33+: `LocaleManager.applicationLocales = LocaleList.forLanguageTags(tag ?: "")`; API 26–32: save the tag, then `activity.recreate()`.
    - `fun wrap(base: Context): Context` — API 26–32 with a saved tag: `base.createConfigurationContext` with that locale; otherwise `base`.
    - `fun locale(): Locale` — API 33+: `Locale.getDefault()`; API 26–32: `textLocale(savedTag, Locale.getDefault())`.
    - pure, JVM-testable: `fun textLocale(tag: String?, fallback: Locale): Locale` and `fun shouldMigrate(saved: String?, platformTags: String): Boolean` (true only when `saved` is non-null and `platformTags` is empty).
  - `}` plus top-level `fun appLocale(): Locale = AppLanguage.locale()`
  - SharedPreferences file `ticker_language`, key `tag`. Read synchronously (it is needed in `attachBaseContext`).
- `CurrencyCatalog.fromAssets` passes `localizedLanguages = setOf("hu", "de", "fr", "es", "it", "pt")` and `locale = ::appLocale`.

- [ ] **Step 1: Write the failing tests**

`AppLanguageTest`:
```kotlin
@Test fun optionsAreTheSevenInOrder() = assertEquals(
    listOf("en" to "English", "hu" to "Magyar", "de" to "Deutsch", "fr" to "Français",
        "es" to "Español", "it" to "Italiano", "pt-BR" to "Português (Brasil)"),
    AppLanguage.options.map { it.tag to it.name })
@Test fun textLocaleUsesTag() = assertEquals(Locale.forLanguageTag("pt-BR"), AppLanguage.textLocale("pt-BR", Locale.US))
@Test fun textLocaleFallsBackWhenSystemDefault() = assertEquals(Locale.US, AppLanguage.textLocale(null, Locale.US))
@Test fun migratesOnlyWhenPlatformEmpty() {
    assertTrue(AppLanguage.shouldMigrate("de", ""))
    assertFalse(AppLanguage.shouldMigrate("de", "fr"))
    assertFalse(AppLanguage.shouldMigrate(null, ""))
}
```
`CurrencyCatalogTest` (the `localized` helper gains a `languages` parameter defaulting to `setOf("hu")`):
```kotlin
@Test fun germanNamesWhenLanguageIsGerman() {
    val c = localized(setOf("hu", "de", "fr", "es", "it", "pt")) { Locale.forLanguageTag("de-DE") }
    assertTrue(c.get("USD")!!.name, "dollar" in c.get("USD")!!.name.lowercase())
    assertNotEquals("US Dollar", c.get("USD")!!.name)
}
@Test fun brazilianPortugueseCountsAsPt() {
    val c = localized(setOf("pt")) { Locale.forLanguageTag("pt-BR") }
    assertNotEquals("US Dollar", c.get("USD")!!.name)
}
```

- [ ] **Step 2: Run them and watch them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*AppLanguageTest' --tests '*CurrencyCatalogTest'`
Expected: compile failure (`AppLanguage` unresolved, `localized` has no languages parameter).

- [ ] **Step 3: Implement `AppLanguage.kt` and the catalog wiring**

`SDK_INT >= 33` branches use `context.getSystemService(LocaleManager::class.java)`. Migration in `init`: on 33+, if `shouldMigrate(saved, lm.applicationLocales.toLanguageTags())`, set the platform value from `saved`, then remove the pref.

- [ ] **Step 4: Run the tests and watch them pass**

Run: same command as Step 2. Expected: PASS.

- [ ] **Step 5: Wire the app**

- `TickerApp`: `override fun attachBaseContext(base: Context) = super.attachBaseContext(AppLanguage.wrap(base))`; `AppLanguage.init(this)` first in `onCreate`; `override fun onConfigurationChanged(...)` launches `TickerWidget().updateAll(this)` in `container.appScope` (wrapped in `runCatching`), so the widget redraws after any language change, including one made in Android's settings.
- `MainActivity`: the same `attachBaseContext` override. In `onCreate`, after `super.onCreate` and before `setContent`: if `savedInstanceState?.getString(KEY_LANG)` is non-null and differs from `appLocale().toLanguageTag()`, call `viewModelStore.clear()`. Save `appLocale().toLanguageTag()` under `KEY_LANG = "ticker.lang"` in `onSaveInstanceState`. This is how ViewModels stop holding old-language names (spec: "they re-read them").
- Dates: `TripsViewModel.kt:99` and `EntryEditorViewModel.kt:175` use `appLocale()` (spec: dates follow the text language).

- [ ] **Step 6: Full suite and build**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 7: Commit**

```bash
git add docs/superpowers/specs/2026-12-04-ticker-settings-languages-design.md docs/superpowers/plans/2026-12-04-ticker-settings-languages.md app/src
git commit -m "Language: AppLanguage picks the text language on every Android version"
```

---

### Task 2: Settings page and the Convert header

**Files:**
- Create: `app/src/main/java/dev/ticker/converter/ui/settings/SettingsScreen.kt`
- Delete: `app/src/main/java/dev/ticker/converter/ui/components/ThemeMenu.kt` (move `ThemeMode.label()` / `ThemeMode.icon()` into `SettingsScreen.kt`)
- Modify: `ui/convert/ConvertScreen.kt:81-93,166-167`, `ui/about/AboutScreen.kt` (translations line), `ui/theme/TickerIcons.kt` (gear), `res/values/strings.xml`, `res/values-hu/strings.xml`
- Test: covered by `StringParityTest` and `NoHardcodedTextTest`

**Interfaces:**
- Consumes: `AppLanguage.options`, `AppLanguage.current(context)`, `AppLanguage.set(activity, tag)` from Task 1.
- Produces: `@Composable fun SettingsScreen(theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onClose: () -> Unit)`; `TickerIcons.Settings`.

Strings (en / hu). `convert_about` is renamed to `settings_about`; `theme_button` is deleted:

| Key | en | hu |
|---|---|---|
| `settings_title` | SETTINGS | BEÁLLÍTÁSOK |
| `settings_open` | Settings | Beállítások |
| `settings_language` | LANGUAGE | NYELV |
| `settings_language_system` | System default | Rendszer szerint |
| `settings_appearance` | APPEARANCE | MEGJELENÉS |
| `settings_about` | About Ticker | A Tickerről |
| `about_translations` | The German, French, Spanish, Italian and Portuguese texts were drafted with machine translation. Corrections are welcome on GitHub. | A német, francia, spanyol, olasz és portugál szövegek gépi fordítással készültek. A javításokat szívesen fogadjuk a GitHubon. |

- [ ] **Step 1: Write the failing test**

Add the strings to `values/strings.xml` only (with `theme_button` deleted and `convert_about` renamed there).

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*StringParityTest'`
Expected: FAIL, `missing in hu: [settings_title, ...]` and `extra in hu: [theme_button, convert_about]`.

- [ ] **Step 3: Implement**

- Hungarian strings as in the table.
- `SettingsScreen`: `FullScreenDialog`, header like `AboutScreen` (title + Close). Sections LANGUAGE (System default, then `AppLanguage.options` by `name`), APPEARANCE (System, Light, Dark with their existing icons), and one row `settings_about` that shows `AboutScreen` (state `rememberSaveable`). The selected row has the accent colour and `TickerIcons.Check` with `common_selected`, as the theme menu had. Tapping a language calls `AppLanguage.set(activity, tag)` (the current Activity, from `LocalActivity` if the activity-compose version has it, else unwrapped from `LocalContext`); tapping the selected one does nothing.
- Convert header: remove `ThemeButton` and the Info button; add `NeonIconButton(TickerIcons.Settings, stringResource(R.string.settings_open), { settings = true })`. `settings` is `rememberSaveable`, so Settings is still open after the language recreation.
- `TickerIcons.Settings`: a gear in the `icon(...)` style (the builder draws the path).
- `about_translations` as a `Body` line in About's licence/legal section.

- [ ] **Step 4: Run the tests and watch them pass**

Run: `./gradlew :app:testDebugUnitTest`
Expected: PASS (parity and no-hardcoded-text included).

- [ ] **Step 5: Commit**

```bash
git add app/src
git commit -m "Settings: language, theme and About on one page; gear replaces theme and About on Convert"
```

---

### Task 3: Five translations

**Files:**
- Create: `app/src/main/res/values-de/strings.xml`, `values-fr/strings.xml`, `values-es/strings.xml`, `values-it/strings.xml`, `values-pt-rBR/strings.xml`
- Modify: `app/build.gradle.kts:15` (`localeFilters`), `app/src/test/java/dev/ticker/converter/i18n/StringParityTest.kt`

**Interfaces:**
- Consumes: every key in `values/strings.xml` after Task 2.

- [ ] **Step 1: Write the failing test**

Generalise `StringParityTest` over `mapOf("hu" to ..., "de" to ..., "fr" to ..., "es" to ..., "it" to ..., "pt-rBR" to ...)` (folder `values-$it`): every key and plural present, no extras, placeholders equal, no blank values, every plural has `one` and `other`. Failure messages name the language.

- [ ] **Step 2: Run it and watch it fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*StringParityTest'`
Expected: FAIL (the five files don't exist).

- [ ] **Step 3: Draft the five files**

Plain and short like the English. One form of address per language, kept throughout (de: du; fr: vous; es: tú; it: tu; pt-BR: você). Same XML comments/sections as `values/strings.xml`. Escape `'` as `\'` (fr and it need it often). Keep the GPL notice (`about_legal`) faithful: translate meaning, keep "GNU General Public License" in English. Plurals: add `many` for fr, es, it, pt-BR (same text as `other`).

`localeFilters += listOf("en", "hu", "de", "fr", "es", "it", "pt-rBR")`; if the build rejects that spelling, use the one it accepts and ledger the ruling.

- [ ] **Step 4: Run tests, build, lint**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
Expected: all pass; the lint report has no `MissingQuantity`, `MissingTranslation`, `ExtraTranslation` or `StringFormatInvalid` issues.

- [ ] **Step 5: Commit**

```bash
git add app/build.gradle.kts app/src
git commit -m "Translations: German, French, Spanish, Italian and Brazilian Portuguese (drafted)"
```

---

### Task 4: Store listings and release 0.4.0

**Files:**
- Create: `fastlane/metadata/android/{de-DE,fr-FR,es-ES,it-IT,pt-BR}/{title.txt,short_description.txt,full_description.txt,changelogs/83.txt}`, `fastlane/metadata/android/{en-US,hu-HU}/changelogs/83.txt`
- Modify: `app/build.gradle.kts:22-23`, `docs/fdroid/io.github.szlukabence.ticker.yml`

- [ ] **Step 1: Version and yml**

versionCode 8, versionName "0.4.0". Copy the four 0.3.1 build blocks in the yml as 0.4.0 with codes 80–83 (`commit: COMMIT_HASH`); `CurrentVersion: 0.4.0`, `CurrentVersionCode: 83`.

- [ ] **Step 2: Listings and changelogs**

Translate `en-US` title, short and full description into the five folders (short description at most 80 characters; check with `wc -m`). `title.txt` stays "Ticker".
- en `83.txt`: "Settings page: pick Ticker's language right in the app, switch between light and dark, and find About. New languages: German, French, Spanish, Italian and Brazilian Portuguese."
- hu `83.txt`: "Beállítások oldal: a Ticker nyelve közvetlenül az appban választható, itt váltható a világos és sötét téma, és itt található a Névjegy. Új nyelvek: német, francia, spanyol, olasz és brazíliai portugál."
- The five new ones: translations of the en text.

- [ ] **Step 3: Full verification**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 4: Phone check**

`adb install -r` the debug APK. Check: Settings in all seven languages; Convert header and dock in German and French; switching language with a trip screen open (Review Focus 1); theme switching; System default returns to the phone language. Ask the user before creating any test trip. Afterwards set language to System default and theme to System.

- [ ] **Step 5: Commit**

```bash
git add app/build.gradle.kts docs/fdroid fastlane
git commit -m "Ticker 0.4.0"
```
No tag, no push.
