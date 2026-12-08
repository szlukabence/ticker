package dev.ticker.converter.i18n

import dev.ticker.converter.testutil.StringsXml
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonoTitlesFlagTest {
    private val dirs = File("src/main/res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }!!
    private fun flag(dir: String) = StringsXml.loadBools("src/main/res/$dir/bools.xml")["mono_titles"]

    @Test fun monoTitlesOnlyInRussianAndUkrainian() {
        assertEquals(setOf("values-ru", "values-uk"), dirs.filter { flag(it.name) == true }.map { it.name }.toSet())
        assertEquals(false, flag("values"))
    }

    // Android takes a resource missing from the first language from a later one, so a German app on a Russian phone
    // would get the Russian flag unless every language sets its own. With the flag in exactly the folders that have
    // strings, it resolves the same way the texts do (no values-en: English comes from values/ for both).
    @Test fun everyLanguageSetsTheFlagItself() {
        val languages = dirs.filter { File(it, "strings.xml").exists() }.map { it.name }
        val unset = languages.filter { flag(it) == null }
        assertTrue("mono_titles not set in $unset", unset.isEmpty())
    }
}
