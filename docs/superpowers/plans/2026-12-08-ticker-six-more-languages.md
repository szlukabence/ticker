# Ticker: six more languages (0.5.0) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ticker ships in Polish, Dutch, Turkish, Czech, Russian and Ukrainian, with titles drawn in JetBrains Mono in Russian and Ukrainian, and is released as 0.5.0.

**Architecture:** The 0.4.0 language machinery (`AppLanguage`, `appLocale()`, `CurrencyCatalog`'s localised languages, `localeFilters`) gets six more entries, plus six new `values-*` folders. A `bool` resource `mono_titles` (`false` by default, `true` in `values-ru` and `values-uk`) tells `TickerTheme` to build its typography with `MonoFamily` for the three title styles. It follows exactly the language the strings come from.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3 `Typography`), Android resources, JUnit (JVM tests: `./gradlew :app:testDebugUnitTest`, run from the repo root).

**Spec:** `/home/szlukabence/Work/currency-converter/docs/superpowers/specs/2026-12-08-ticker-six-more-languages-design.md`

## Global Constraints

- No new dependencies, permissions or font files.
- Never call `Locale.setDefault`. Numbers keep following `systemLocale()`.
- New language tags: `pl`, `nl`, `tr`, `cs`, `ru`, `uk`. Resource folders: `values-pl`, `values-nl`, `values-tr`, `values-cs`, `values-ru`, `values-uk`.
- Own-language names, exactly: Polski, Nederlands, Türkçe, Čeština, Русский, Українська. They come after Português (Brasil), in that order.
- Plural forms: pl, cs, ru, uk need `one`, `few`, `many`, `other`. nl, tr need `one`, `other`.
- Translation style: short and plain like en/hu; one form of "you" per language, as common Android apps in that language use it, kept throughout.
- Phone: `adb install -r` only. Ask the user before creating a test trip, running connectedDebugAndroidTest or `adb uninstall`. After phone testing set the app back to System default language and System theme.
- The commit steps below are local per-task commits, as in 0.4.0. Never tag or push.
- The spec and this plan are uncommitted: include them in the Task 1 commit.

## Review Focus

1. "System default" on a phone whose language is Russian or Ukrainian: Ticker shows Russian/Ukrainian text **and** mono titles. This must hold both on Android 13+ and on the Android 8–12 wrapped-context path; check that `TickerTheme` reads the flag from the activity's resources, not the application's.
2. Widths at 360 dp with mono titles in Russian and Ukrainian, and with long Polish and Czech words: the Convert header (fee chip, Edit, Refresh, gear), `+ Add`, the four dock labels, the Trips buttons, Settings and About titles. Nothing is cut off.
3. Plural words pick the right form for counts 1, 2, 5, 11, 21, 22 and 25 in Russian, Ukrainian, Polish and Czech. Lint reports no missing quantity.
4. Turkish capitals: labels written in capitals use `İ` and `I` correctly. Currency search finds "İsviçre Frangı" from "isviçre" (a test pins this).
5. Switching from Russian to a Latin-script language in Settings brings Space Grotesk titles back straight away, and vice versa, with no stale typography after the recreate.

---

### Task 1: Mono titles for Russian and Ukrainian

**Files:**
- Create: `app/src/main/res/values/bools.xml`, `app/src/main/res/values-ru/bools.xml`, `app/src/main/res/values-uk/bools.xml`
- Modify: `app/src/main/java/dev/ticker/converter/ui/theme/Type.kt`, `app/src/main/java/dev/ticker/converter/ui/theme/Theme.kt:54-59`
- Modify: `app/src/test/java/dev/ticker/converter/testutil/StringsXml.kt`
- Test: `app/src/test/java/dev/ticker/converter/ui/theme/TypeTest.kt`, `app/src/test/java/dev/ticker/converter/i18n/MonoTitlesFlagTest.kt`

**Interfaces:**
- Produces: `fun tickerTypography(monoTitles: Boolean): Typography` in `Type.kt` (it replaces `val TickerTypography`); resource `R.bool.mono_titles`; test helper `StringsXml.loadBools(path: String): Map<String, Boolean>` (missing file = empty map).

- [ ] **Step 1: Write the failing tests**

```kotlin
// TypeTest.kt
class TypeTest {
    private fun titles(t: Typography) = listOf(t.headlineSmall, t.titleMedium, t.titleSmall)

    @Test fun defaultTitlesUseHeadFamily() =
        titles(tickerTypography(monoTitles = false)).forEach { assertEquals(HeadFamily, it.fontFamily) }

    @Test fun monoTitlesUseMonoFamily() =
        titles(tickerTypography(monoTitles = true)).forEach { assertEquals(MonoFamily, it.fontFamily) }

    @Test fun onlyTheTitleFontChanges() {
        val a = tickerTypography(false); val b = tickerTypography(true)
        titles(a).zip(titles(b)).forEach { (x, y) -> assertEquals(x.copy(fontFamily = null), y.copy(fontFamily = null)) }
        assertEquals(listOf(a.bodyLarge, a.bodyMedium, a.bodySmall, a.labelSmall, a.labelMedium, a.displayLarge),
            listOf(b.bodyLarge, b.bodyMedium, b.bodySmall, b.labelSmall, b.labelMedium, b.displayLarge))
    }
}

// MonoTitlesFlagTest.kt: every values* folder under src/main/res
class MonoTitlesFlagTest {
    @Test fun monoTitlesOnlyInRussianAndUkrainian() {
        val dirs = File("src/main/res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!
        val on = dirs.filter { StringsXml.loadBools("${it.path}/bools.xml")["mono_titles"] == true }.map { it.name }.toSet()
        assertEquals(setOf("values-ru", "values-uk"), on)
        assertEquals(false, StringsXml.loadBools("src/main/res/values/bools.xml")["mono_titles"])
    }
}
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*TypeTest' --tests '*MonoTitlesFlagTest'`
Expected: compile failure (`tickerTypography` and `loadBools` unresolved).

- [ ] **Step 3: Implement**

- `StringsXml.loadBools`: same DOM parse as `load`, collecting `<bool name="…">true|false</bool>`.
- `bools.xml`: `mono_titles` is `false` in `values`, `true` in `values-ru` and `values-uk`.
- `tickerTypography(monoTitles)`: today's `TickerTypography` with `fontFamily = if (monoTitles) MonoFamily else HeadFamily` on `headlineSmall`, `titleMedium` and `titleSmall`. Everything else is unchanged. Delete `val TickerTypography`.
- `TickerTheme`: `val mono = LocalContext.current.resources.getBoolean(R.bool.mono_titles)`, then `typography = remember(mono) { tickerTypography(mono) }`. `LocalContext` is the activity, whose base context is the wrapped one on Android 8–12, so the flag follows the shown language.
- `CurrencyRow`'s glyph keeps `HeadFamily` (spec: a symbol, not language text).

- [ ] **Step 4: Run them to see them pass**

Run: `./gradlew :app:testDebugUnitTest`
Expected: BUILD SUCCESSFUL, all tests pass. If `Font(resId, …)` cannot be built in a JVM test, rule and ledger it. A fallback is to compare via a `titleFamily(monoTitles)` helper that `tickerTypography` uses.

- [ ] **Step 5: Commit**

```bash
git add docs/superpowers/specs/2026-12-08-ticker-six-more-languages-design.md docs/superpowers/plans/2026-12-08-ticker-six-more-languages.md app/src/main/res/values*/bools.xml app/src/main/java/dev/ticker/converter/ui/theme app/src/test
git commit -m "Theme: titles in JetBrains Mono where the text is Russian or Ukrainian"
```

### Task 2: Six translations and a language-neutral About note

**Files:**
- Create: `app/src/main/res/values-{pl,nl,tr,cs,ru,uk}/strings.xml`
- Modify: `about_translations` in `app/src/main/res/values*/strings.xml` (all seven existing)
- Modify: `app/src/test/java/dev/ticker/converter/i18n/StringParityTest.kt`

**Interfaces:**
- Consumes: `StringsXml.load` (unchanged).
- Produces: twelve translation folders that later tasks list in `localeFilters`.

- [ ] **Step 1: Write the failing tests**

In `StringParityTest`, the `translations` list becomes `listOf("hu", "de", "fr", "es", "it", "pt-rBR", "pl", "nl", "tr", "cs", "ru", "uk")`. Add:

```kotlin
private val forms = mapOf(
    "pl" to setOf("one", "few", "many", "other"), "cs" to setOf("one", "few", "many", "other"),
    "ru" to setOf("one", "few", "many", "other"), "uk" to setOf("one", "few", "many", "other"),
    "fr" to setOf("one", "many", "other"), "es" to setOf("one", "many", "other"),
    "it" to setOf("one", "many", "other"), "pt-rBR" to setOf("one", "many", "other"),
)

@Test fun pluralsHaveTheFormsTheLanguageNeeds() {
    val bad = forms.flatMap { (lang, need) ->
        translations.getValue(lang).plurals.filterValues { !it.keys.containsAll(need) }.keys.map { "$lang:$it" }
    }
    assertTrue("plurals missing forms: $bad", bad.isEmpty())
}

@Test fun aboutNoteNamesNoLanguage() = assertEquals(
    "Texts in languages other than English and Hungarian were drafted with machine translation. Corrections are welcome on GitHub.",
    en.strings["about_translations"])
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*StringParityTest'`
Expected: FAIL. `everyLanguageHasEveryKey` reports every key missing in pl, nl, tr, cs, ru and uk, and `aboutNoteNamesNoLanguage` fails on the old wording.

- [ ] **Step 3: Write the translations**

- `about_translations`, en: the exact text in the test. hu: "Az angolon és a magyaron kívüli nyelvek szövegei gépi fordítással készültek. A javításokat szívesen fogadjuk a GitHubon." de, fr, es, it, pt-BR: the same meaning in their existing style.
- Six new `strings.xml` files, translated from `values/strings.xml` key by key. Keep every placeholder, escape apostrophes (`\'`), keep `translatable="false"` keys out (as the existing folders do), and keep "GNU General Public License" in English.
- Labels that are all capitals in English (e.g. `settings_title`) are written in capitals; Turkish uses `İ`/`I` correctly.
- The tight spots: the Convert header, `+ Add`, dock labels, Trips buttons. Prefer the shortest common word.

- [ ] **Step 4: Run tests and lint**

Run: `./gradlew :app:testDebugUnitTest :app:lintDebug`
Expected: BUILD SUCCESSFUL. The lint report (`app/build/reports/lint-results-debug.txt` or `.html`) has no `MissingQuantity`, `MissingTranslation` or `ExtraTranslation` for the six languages.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/res app/src/test
git commit -m "Translations: Polish, Dutch, Turkish, Czech, Russian and Ukrainian (drafted); About note names no languages"
```

### Task 3: Offer the six languages

**Files:**
- Modify: `app/src/main/java/dev/ticker/converter/core/AppLanguage.kt:19-27`, `app/src/main/java/dev/ticker/converter/data/catalog/CurrencyCatalog.kt:100`, `app/build.gradle.kts:15`
- Test: `app/src/test/java/dev/ticker/converter/core/AppLanguageTest.kt`, `app/src/test/java/dev/ticker/converter/data/catalog/CurrencyCatalogTest.kt`

**Interfaces:**
- Consumes: the folders from Task 2.
- Produces: `AppLanguage.options` with thirteen entries.

- [ ] **Step 1: Write the failing tests**

- `AppLanguageTest`: rename `optionsAreTheSevenInOrder` to `optionsAreTheThirteenInOrder`. Its expected list is today's seven followed by `"pl" to "Polski", "nl" to "Nederlands", "tr" to "Türkçe", "cs" to "Čeština", "ru" to "Русский", "uk" to "Українська"`.
- `CurrencyCatalogTest`: add `fiat("CHF", "Swiss Franc")` to the `localized` helper's list. Then add:

```kotlin
private val thirteen = setOf("hu", "de", "fr", "es", "it", "pt", "pl", "nl", "tr", "cs", "ru", "uk")

@Test fun russianNamesWhenLanguageIsRussian() {
    val name = localized(thirteen) { Locale.forLanguageTag("ru") }.get("USD")!!.name
    assertTrue(name, "доллар" in name.lowercase())
}

@Test fun turkishSearchIgnoresDottedI() {
    val c = localized(thirteen) { Locale.forLanguageTag("tr") }
    assertTrue(c.get("CHF")!!.name, c.get("CHF")!!.name.startsWith("İ"))
    assertTrue(c.search("isviçre").any { it.code == "CHF" })
}

@Test fun appCatalogLocalisesAllThirteen() =
    assertEquals(thirteen, CurrencyCatalog.LOCALIZED_LANGUAGES)
```

`CurrencyCatalog.LOCALIZED_LANGUAGES` is a new `val` in the companion object. `fromAssets` passes it instead of the inline `setOf(...)`.

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*AppLanguageTest' --tests '*CurrencyCatalogTest'`
Expected: the options test fails on the size, and `LOCALIZED_LANGUAGES` does not compile. The Russian and Turkish tests already pass once the file compiles: they exercise `java.util.Currency`, and they are regression pins.

- [ ] **Step 3: Implement**

- Append the six `LanguageOption`s.
- Add `LOCALIZED_LANGUAGES` and use it in `fromAssets`.
- `localeFilters += listOf("en", "hu", "de", "fr", "es", "it", "pt-rBR", "pl", "nl", "tr", "cs", "ru", "uk")`.

- [ ] **Step 4: Run the suite and a build**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL. `aapt2 dump xmltree` on the APK's generated `res/xml/_generated_res_locale_config.xml` lists all thirteen locales (or check `app/build/generated/res/localeConfig/`).

- [ ] **Step 5: Commit**

```bash
git add app/build.gradle.kts app/src/main/java app/src/test
git commit -m "Language: offer Polish, Dutch, Turkish, Czech, Russian and Ukrainian"
```

### Task 4: Release 0.5.0

**Files:**
- Create: `fastlane/metadata/android/{pl-PL,nl-NL,tr-TR,cs-CZ,ru-RU,uk}/{title,short_description,full_description}.txt` and `changelogs/93.txt`. Check the folder names against F-Droid's supported locales (Ukrainian may need `uk-UA`), and rule if any differ.
- Create: `changelogs/93.txt` in the seven existing listings.
- Modify: the "Available in …" line of all seven existing `full_description.txt`; `app/build.gradle.kts` (`versionCode = 9`, `versionName = "0.5.0"`); `docs/fdroid/io.github.szlukabence.ticker.yml`

- [ ] **Step 1: Listings and changelogs**

- en `93.txt`: "New languages: Polish, Dutch, Turkish, Czech, Russian and Ukrainian."
- hu `93.txt`: "Új nyelvek: lengyel, holland, török, cseh, orosz és ukrán."
- The other eleven `93.txt` say the same in their language.
- en "Available in" line: "Available in English, Hungarian, German, French, Spanish, Italian, Brazilian Portuguese, Polish, Dutch, Turkish, Czech, Russian and Ukrainian; pick the language in Settings." The other six existing listings get the same change in their language. The new listings are translations of the updated en-US texts.
- `title.txt` stays "Ticker" in every language. Each `short_description.txt` is at most 80 characters.

- [ ] **Step 2: Version and F-Droid recipe**

- `versionCode = 9`, `versionName = "0.5.0"`.
- The yml gets four `0.5.0` blocks after the 0.4.0 ones, copying their shape: versionCode 90–93 for `armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, each with `commit: COMMIT_HASH`. Set `CurrentVersion: 0.5.0` and `CurrentVersionCode: 93`.

- [ ] **Step 3: Full check**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` and `wc -c fastlane/metadata/android/*/short_description.txt`
Expected: BUILD SUCCESSFUL, no new lint errors, every short description ≤80 characters.

- [ ] **Step 4: Phone check**

`adb install -r` the debug APK. In Settings, switch to each new language and look at the screens listed in the spec's "Check on the phone": Russian and Ukrainian (mono titles), Polish and Czech (long words), Turkish and Dutch. Then switch back to English and confirm Space Grotesk titles return. Ask the user before creating any test trip. Afterwards set Language to System default and Appearance to System. Report what you saw, with screenshots of anything cut off.

- [ ] **Step 5: Commit**

```bash
git add app/build.gradle.kts docs/fdroid fastlane
git commit -m "Ticker 0.5.0"
```

No tag, no push: the user does both after the final review.
