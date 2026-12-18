package dev.ticker.converter.core.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class MarkupTest {
    private fun bps(a: Int, r: Int) = Markup.bps(BigDecimal(a), BigDecimal(r))
    private fun plausible(a: Int, r: Int) = Markup.plausible(BigDecimal(a), BigDecimal(r))

    @Test fun roundsToATenthOfAPercent() {
        assertEquals(580, bps(20900, 19750))
        assertEquals(-40, bps(39840, 40000))
        assertEquals(0, bps(40010, 40000))
    }

    @Test fun plausibleIncludesItsEdges() {
        assertTrue(plausible(32000, 40000))
        assertTrue(plausible(60000, 40000))
        assertFalse(plausible(31999, 40000))
        assertFalse(plausible(60001, 40000))
        assertFalse(plausible(100, 0))
    }
}
