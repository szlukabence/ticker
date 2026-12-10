package dev.ticker.converter.trips.data

import dev.ticker.converter.core.model.Payment
import dev.ticker.converter.trips.Category
import dev.ticker.converter.trips.Entry
import dev.ticker.converter.trips.EntrySource
import dev.ticker.converter.trips.RateOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant

class EntryMappingTest {
    private val t0 = Instant.parse("2026-11-18T08:00:00Z")
    private val entry = Entry(
        "e", "t", t0, BigDecimal("42.50"), "EUR", BigDecimal("396.02"), t0, RateOrigin.ECB, 0,
        BigDecimal("16831.00"), null, Payment.CARD, null, EntrySource.CONVERT, Category.GROCERIES,
    )

    @Test fun categoryRoundTrips() {
        assertEquals("GROCERIES", entry.toEntity().category)
        assertEquals(entry, entry.toEntity().toEntry())
    }

    @Test fun unknownStoredKeyReadsAsNull() {
        assertNull(entry.toEntity().copy(category = "PETS").toEntry().category)
        assertNull(entry.toEntity().copy(category = null).toEntry().category)
    }
}
