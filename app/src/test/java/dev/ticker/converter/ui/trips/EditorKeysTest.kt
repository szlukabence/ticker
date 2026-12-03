package dev.ticker.converter.ui.trips

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorKeysTest {
    @Test fun everyOpenGetsAKeyThatNeverRepeats() {
        val keys = List(1000) { EditorKeys.next() }
        assertEquals(1000, keys.toSet().size)
    }
}
