package dev.ticker.converter.ui.convert

import dev.ticker.converter.MainDispatcherRule
import dev.ticker.converter.core.math.AmountFormatter
import dev.ticker.converter.core.math.Converter
import dev.ticker.converter.core.math.Fee
import dev.ticker.converter.core.math.OfferVerdict
import dev.ticker.converter.core.math.PayIn
import dev.ticker.converter.core.model.Settings
import dev.ticker.converter.data.local.SettingsRepository
import dev.ticker.converter.data.repo.RatesRepository
import dev.ticker.converter.fakes.FakeEcb
import dev.ticker.converter.fakes.FakeFawaz
import dev.ticker.converter.fakes.FakeSettingsRepository
import dev.ticker.converter.fakes.FakeTripsStore
import dev.ticker.converter.fakes.InMemorySnapshotStore
import dev.ticker.converter.fakes.MutableClock
import dev.ticker.converter.fakes.testCatalog
import dev.ticker.converter.fixtures.Fixtures
import dev.ticker.converter.trips.TripsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class OfferCheckViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val catalog = testCatalog()
    private val formatter = AmountFormatter('.')
    private val tripRepo = TripsRepository(FakeTripsStore(), MutableClock(Fixtures.T0)) { "trip" }

    private fun settings(vararg favorites: String = arrayOf("EUR", "HUF", "USD"), on: Boolean = false, bps: Int = 200) =
        FakeSettingsRepository(Settings(favorites = favorites.toList(), initialized = true, feeOn = on, feeBps = bps))

    private suspend fun TestScope.vm(
        price: String = "100",
        code: String = "EUR",
        settings: FakeSettingsRepository = settings(),
        snapshot: Boolean = true,
    ): OfferCheckViewModel {
        val store = InMemorySnapshotStore(if (snapshot) Fixtures.snapshot else null)
        val rates = RatesRepository(FakeEcb(), FakeFawaz(), store, catalog, MutableClock(Fixtures.T0), main.dispatcher)
        rates.loadCached()
        val vm = OfferCheckViewModel(rates, settings, tripRepo, catalog, formatter, CheckStart(price, code))
        backgroundScope.launch { vm.state.collect {} }
        testScheduler.advanceUntilIdle()
        return vm
    }

    private val hufFor100Eur = Converter.convert(BigDecimal(100), "EUR", "HUF", Fixtures.snapshot)!!
    /** As typed: forints have two decimals. */
    private fun times(factor: String) = (hufFor100Eur * BigDecimal(factor)).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
    private fun OfferCheckViewModel.advice() = state.value.verdict as OfferVerdict.Advice

    @Test fun offerCurrencyIsTheTripsHome() = runTest {
        tripRepo.start("Wien", "HUF", null)
        assertEquals("HUF", vm(settings = settings("EUR", "USD", "HUF")).state.value.offerCode)
    }

    @Test fun offerCurrencySkipsThePriceCurrency() = runTest {
        tripRepo.start("Wien", "HUF", null)
        assertEquals("EUR", vm(code = "HUF", settings = settings("HUF", "EUR")).state.value.offerCode)
    }

    @Test fun offerCurrencyWithoutATrip() = runTest {
        assertEquals("HUF", vm(settings = settings("EUR", "HUF")).state.value.offerCode)
    }

    @Test fun singleFavouriteAsksForACurrency() = runTest {
        val vm = vm(settings = settings("EUR"))
        assertNull(vm.state.value.offerCode)
        vm.onOffer("110")
        assertEquals(OfferVerdict.Incomplete, vm.state.value.verdict)
    }

    @Test fun pickedCurrencyIsKept() = runTest {
        val vm = vm()
        vm.onOfferCode("USD")
        tripRepo.start("Wien", "HUF", null)
        testScheduler.advanceUntilIdle()
        assertEquals("USD", vm.state.value.offerCode)
    }

    @Test fun adviceFollowsTyping() = runTest {
        val vm = vm()
        vm.onOffer(times("1.10"))
        val card = Fee.apply(hufFor100Eur, 200)
        val saves = BigDecimal(times("1.10")) - card
        assertEquals(PayIn.LOCAL, vm.advice().pay)
        assertEquals(formatter.format(saves, Fixtures.HUF) + " HUF", vm.state.value.savesText)
        vm.onOffer("")
        assertEquals(OfferVerdict.Incomplete, vm.state.value.verdict)
        assertEquals("", vm.state.value.savesText)
    }

    @Test fun thousandsDotIsOdd() = runTest {
        val vm = vm()
        vm.onOffer("40.000")
        assertEquals(OfferVerdict.Odd, vm.state.value.verdict)
    }

    @Test fun usesTheFeeEvenWhenSwitchedOff() = runTest {
        val s = settings(on = false, bps = 300)
        val vm = vm(settings = s)
        vm.onOffer(times("1.03"))
        assertEquals(PayIn.EITHER, vm.advice().pay)
        assertEquals("", vm.state.value.savesText)
        s.update { it.copy(feeBps = 0) }
        testScheduler.advanceUntilIdle()
        assertEquals(PayIn.LOCAL, vm.advice().pay)
    }

    @Test fun noRates() = runTest {
        val vm = vm(snapshot = false)
        vm.onOffer("40000")
        assertEquals(OfferVerdict.NoRates, vm.state.value.verdict)
    }

    /** "1.250" and "20.900" keep their ratio, so only the decimals give the thousands dots away. */
    @Test fun thousandsDotInBothAmountsIsOdd() = runTest {
        val vm = vm(price = "1.000")
        vm.onOffer("%.3f".format(java.util.Locale.ROOT, hufFor100Eur.toDouble() * 1.1 / 100))
        assertEquals(OfferVerdict.Odd, vm.state.value.verdict)
        assertEquals("", vm.state.value.savesText)
    }

    @Test fun decimalsTheCurrencyHasAreFine() = runTest {
        val vm = vm(price = "100,00")
        vm.onOffer(times("1.10"))
        assertEquals(PayIn.LOCAL, vm.advice().pay)
    }

    @Test fun stopsListeningOnceTheSheetIsGone() = runTest {
        val s = settings()
        val rates = RatesRepository(FakeEcb(), FakeFawaz(), InMemorySnapshotStore(Fixtures.snapshot), catalog, MutableClock(Fixtures.T0), main.dispatcher)
        rates.loadCached()
        val vm = OfferCheckViewModel(rates, s, tripRepo, catalog, formatter, CheckStart("100", "EUR"))
        val sheet = launch { vm.state.collect {} }
        testScheduler.advanceUntilIdle()
        sheet.cancel()
        testScheduler.advanceTimeBy(5_001)
        testScheduler.runCurrent()
        assertEquals(0, s.state.subscriptionCount.value)
    }

    @Test fun noAdviceBeforeTheSavedFeeIsKnown() = runTest {
        val stored = settings()
        val gate = CompletableDeferred<Unit>()
        val slow = object : SettingsRepository by stored {
            override val settings = flow { gate.await(); emitAll(stored.settings) }
        }
        val rates = RatesRepository(FakeEcb(), FakeFawaz(), InMemorySnapshotStore(Fixtures.snapshot), catalog, MutableClock(Fixtures.T0), main.dispatcher)
        rates.loadCached()
        val vm = OfferCheckViewModel(rates, slow, tripRepo, catalog, formatter, CheckStart("100", "EUR"))
        backgroundScope.launch { vm.state.collect {} }
        vm.onOfferCode("HUF")
        vm.onOffer(times("1.10"))
        testScheduler.advanceUntilIdle()
        assertEquals(times("1.10"), vm.state.value.offerText)
        assertEquals(OfferVerdict.Incomplete, vm.state.value.verdict)
        gate.complete(Unit)
        testScheduler.advanceUntilIdle()
        assertEquals(PayIn.LOCAL, vm.advice().pay)
    }
}
