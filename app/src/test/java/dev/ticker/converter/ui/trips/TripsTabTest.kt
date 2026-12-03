package dev.ticker.converter.ui.trips

import org.junit.Assert.assertEquals
import org.junit.Test

class TripsTabTest {
    @Test fun notLoadedIsLoadingWhateverTheId() {
        assertEquals(TripsTabContent.Loading, tripsTabContent(false, null))
        assertEquals(TripsTabContent.Loading, tripsTabContent(false, "a"))
    }

    @Test fun loadedWithoutActiveTripShowsList() {
        assertEquals(TripsTabContent.List, tripsTabContent(true, null))
    }

    @Test fun loadedWithActiveTripShowsThatTrip() {
        assertEquals(TripsTabContent.Trip("a"), tripsTabContent(true, "a"))
    }
}
