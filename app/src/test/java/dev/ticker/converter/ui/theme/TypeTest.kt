package dev.ticker.converter.ui.theme

import androidx.compose.material3.Typography
import org.junit.Assert.assertEquals
import org.junit.Test

class TypeTest {
    private fun titles(t: Typography) = listOf(t.headlineSmall, t.titleMedium, t.titleSmall)

    @Test fun defaultTitlesUseHeadFamily() =
        titles(tickerTypography(monoTitles = false)).forEach { assertEquals(HeadFamily, it.fontFamily) }

    @Test fun monoTitlesUseMonoFamily() =
        titles(tickerTypography(monoTitles = true)).forEach { assertEquals(MonoFamily, it.fontFamily) }

    @Test fun onlyTheTitleFontChanges() {
        val a = tickerTypography(false)
        val b = tickerTypography(true)
        titles(a).zip(titles(b)).forEach { (x, y) -> assertEquals(x.copy(fontFamily = null), y.copy(fontFamily = null)) }
        assertEquals(
            listOf(a.bodyLarge, a.bodyMedium, a.bodySmall, a.labelSmall, a.labelMedium, a.displayLarge),
            listOf(b.bodyLarge, b.bodyMedium, b.bodySmall, b.labelSmall, b.labelMedium, b.displayLarge),
        )
    }
}
