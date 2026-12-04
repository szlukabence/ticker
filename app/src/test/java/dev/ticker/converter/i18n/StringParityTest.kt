package dev.ticker.converter.i18n

import dev.ticker.converter.testutil.StringsXml
import dev.ticker.converter.testutil.placeholders
import org.junit.Assert.assertTrue
import org.junit.Test

class StringParityTest {
    private val en = StringsXml.load("src/main/res/values/strings.xml")

    /** Every translation, by its resource-folder qualifier (values-<qualifier>). */
    private val translations = listOf("hu", "de", "fr", "es", "it", "pt-rBR")
        .associateWith { StringsXml.load("src/main/res/values-$it/strings.xml") }

    @Test fun everyLanguageHasEveryKey() {
        val bad = translations.mapNotNull { (lang, t) ->
            val missing = (en.strings.keys - t.strings.keys) + (en.plurals.keys - t.plurals.keys)
            val extra = (t.strings.keys - en.strings.keys) + (t.plurals.keys - en.plurals.keys)
            if (missing.isEmpty() && extra.isEmpty()) null else "missing in $lang: $missing; extra in $lang: $extra"
        }
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    @Test fun placeholdersMatch() {
        val bad = translations.flatMap { (lang, t) ->
            (en.strings.filter { (k, v) -> t.strings[k]?.let { placeholders(it) != placeholders(v) } == true }.keys +
                en.plurals.filter { (k, v) -> v["other"]?.let { o -> t.plurals[k]?.get("other")?.let { placeholders(it) != placeholders(o) } } == true }.keys)
                .map { "$lang:$it" }
        }
        assertTrue("placeholder mismatch: $bad", bad.isEmpty())
    }

    @Test fun noEmptyValues() {
        val bad = translations.flatMap { (lang, t) ->
            (t.strings.filterValues { it.isBlank() }.keys + t.plurals.filterValues { p -> p.values.any { it.isBlank() } }.keys)
                .map { "$lang:$it" }
        }
        assertTrue("empty values: $bad", bad.isEmpty())
    }

    @Test fun pluralsHaveOneAndOther() {
        val bad = (listOf("en" to en) + translations.toList()).flatMap { (n, r) ->
            r.plurals.filterValues { !it.keys.containsAll(listOf("one", "other")) }.keys.map { "$n:$it" }
        }
        assertTrue("plurals missing one/other: $bad", bad.isEmpty())
    }
}
