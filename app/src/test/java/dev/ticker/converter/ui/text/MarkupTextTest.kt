package dev.ticker.converter.ui.text

import dev.ticker.converter.R
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkupTextTest {
    @Test fun overUnderAndSame() {
        assertEquals(UiText.Res(R.string.markup_over, listOf("2.3%")), markupText(230))
        assertEquals(UiText.Res(R.string.markup_under, listOf("0.4%")), markupText(-40))
        assertEquals(UiText.Res(R.string.markup_same), markupText(0))
    }
}
