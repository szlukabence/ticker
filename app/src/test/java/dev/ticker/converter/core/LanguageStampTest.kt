package dev.ticker.converter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageStampTest {
    @Test fun savesTheLanguageTheScreenWasBuiltIn() {
        var now = "de"
        val stamp = LanguageStamp { now }
        assertFalse(stamp.onCreate(null))
        now = "fr" // Settings changed it; Android saves state only after the change took effect
        assertEquals("de", stamp.toSave())
    }

    @Test fun recreatedInAnotherLanguageDropsViewModels() {
        var now = "fr"
        assertTrue(LanguageStamp { now }.onCreate("de"))
    }

    @Test fun sameLanguageKeepsViewModels() = assertFalse(LanguageStamp { "de" }.onCreate("de"))
}
