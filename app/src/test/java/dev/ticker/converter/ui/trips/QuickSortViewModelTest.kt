package dev.ticker.converter.ui.trips

import dev.ticker.converter.MainDispatcherRule
import dev.ticker.converter.core.math.AmountFormatter
import dev.ticker.converter.core.model.Payment
import dev.ticker.converter.fakes.FakeTripsStore
import dev.ticker.converter.fakes.MutableClock
import dev.ticker.converter.fakes.testCatalog
import dev.ticker.converter.trips.Category
import dev.ticker.converter.trips.Entry
import dev.ticker.converter.trips.EntrySource
import dev.ticker.converter.trips.RateOrigin
import dev.ticker.converter.trips.Trip
import dev.ticker.converter.trips.TripsRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant

class QuickSortViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val catalog = testCatalog()
    private val formatter = AmountFormatter('.')
    private val start = Instant.parse("2026-11-18T08:00:00Z")
    private val store = FakeTripsStore()
    private val repo = TripsRepository(store, MutableClock(start)) { "id" }

    private fun entry(id: String, hour: Int, category: Category? = null) = Entry(
        id, "t", Instant.parse("2026-11-18T%02d:00:00Z".format(hour)), BigDecimal("100"), "EUR", BigDecimal("400"), start,
        RateOrigin.ECB, 0, BigDecimal("40000.00"), null, Payment.CASH, null, EntrySource.MANUAL, category,
    )

    private suspend fun TestScope.vm(vararg entries: Entry = arrayOf(entry("b", 10), entry("a", 9), entry("done", 8, Category.FOOD))): QuickSortViewModel {
        store.upsertTrip(Trip("t", "Wien", "HUF", start, null, null))
        entries.forEach { store.upsertEntry(it) }
        val vm = QuickSortViewModel(repo, catalog, formatter, "t")
        backgroundScope.launch { vm.state.collect {} }
        testScheduler.runCurrent()
        return vm
    }

    private fun category(id: String) = store.entryMap.value.getValue(id).category

    @Test fun opensOnUncategorisedOldestFirst() = runTest {
        val s = vm().state.value
        assertEquals("a", s.card?.entryId)
        assertEquals(2, s.count)
        assertEquals(1, s.position)
        assertFalse(s.canUndo)
        assertFalse(s.finished)
        assertEquals(formatter.format(BigDecimal("100"), catalog.get("EUR")!!) + " EUR", s.card?.original)
        assertEquals(formatter.format(BigDecimal("40000.00"), catalog.get("HUF")!!) + " HUF", s.card?.counted)
    }

    @Test fun pickSavesAndAdvances() = runTest {
        val vm = vm()
        vm.onPick(Category.TRANSPORT)
        assertEquals(Category.TRANSPORT, category("a"))
        assertEquals("b", vm.state.value.card?.entryId)
        assertEquals(2, vm.state.value.position)
    }

    @Test fun skipAdvancesWithoutSaving() = runTest {
        val vm = vm()
        vm.onSkip()
        assertNull(category("a"))
        assertEquals("b", vm.state.value.card?.entryId)
    }

    @Test fun undoAfterPickClearsIt() = runTest {
        val vm = vm()
        vm.onPick(Category.TRANSPORT)
        vm.onUndo()
        assertNull(category("a"))
        assertEquals("a", vm.state.value.card?.entryId)
        assertEquals(1, vm.state.value.position)
        assertFalse(vm.state.value.canUndo)
    }

    @Test fun undoAfterSkipShowsItAgain() = runTest {
        val vm = vm()
        vm.onSkip()
        val before = store.entryMap.value
        vm.onUndo()
        assertEquals("a", vm.state.value.card?.entryId)
        assertEquals(before, store.entryMap.value)
    }

    @Test fun undoFromEndScreen() = runTest {
        val vm = vm()
        vm.onPick(Category.FOOD)
        vm.onSkip()
        assertTrue(vm.state.value.finished)
        assertEquals(1, vm.state.value.skipped)
        assertTrue(vm.state.value.canUndo)
        vm.onUndo()
        assertFalse(vm.state.value.finished)
        assertEquals("b", vm.state.value.card?.entryId)
    }

    @Test fun entryDeletedMidRunIsSkipped() = runTest {
        val vm = vm()
        store.deleteEntry("b")
        testScheduler.runCurrent()
        vm.onPick(Category.FOOD)
        assertTrue(vm.state.value.finished)
        assertNull(vm.state.value.card)
        assertEquals(0, vm.state.value.skipped)
    }

    @Test fun undoPassesOverADeletedEntry() = runTest {
        val vm = vm(entry("a", 9), entry("b", 10), entry("c", 11))
        vm.onPick(Category.FOOD)
        vm.onPick(Category.FOOD)
        store.deleteEntry("b")
        testScheduler.runCurrent()
        vm.onUndo()
        assertEquals("a", vm.state.value.card?.entryId)
        assertNull(category("a"))
    }

    @Test fun entryAddedMidRunNotPulledIn() = runTest {
        val vm = vm()
        store.upsertEntry(entry("new", 11))
        testScheduler.runCurrent()
        vm.onPick(Category.FOOD)
        vm.onPick(Category.FOOD)
        assertTrue(vm.state.value.finished)
        assertEquals(2, vm.state.value.count)
    }

    @Test fun nothingToSort() = runTest {
        val s = vm(entry("done", 8, Category.FOOD)).state.value
        assertTrue(s.finished)
        assertEquals(0, s.count)
        assertEquals(0, s.skipped)
        assertFalse(s.canUndo)
        assertFalse(s.loading)
    }
}
