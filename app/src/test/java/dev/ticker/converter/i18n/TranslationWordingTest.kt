package dev.ticker.converter.i18n

import dev.ticker.converter.testutil.StringsXml
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationWordingTest {
    private fun strings(lang: String) = StringsXml.load("src/main/res/values-$lang/strings.xml").strings

    // With a longer button, "Wszystkie" no longer fits beside it on a narrow phone and breaks mid-word.
    @Test fun polishNewTripButtonLeavesRoomForTheTitle() = assertEquals("Nowa", strings("pl")["trips_start"])

    // "Çeviri" is a translation of text; a currency conversion is "çevirme".
    @Test fun turkishNeverCallsAConversionATranslation() {
        val listing = File("../fastlane/metadata/android/tr-TR/full_description.txt").readText()
        val word = Regex("(?<!\\p{L})Çeviri(?!\\p{L})")
        val bad = strings("tr").filterValues { word.containsMatchIn(it) }.keys
        assertTrue("strings: $bad", bad.isEmpty())
        assertTrue("store listing says Çeviri", !word.containsMatchIn(listing))
    }
}
