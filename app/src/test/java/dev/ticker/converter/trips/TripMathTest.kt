package dev.ticker.converter.trips

import dev.ticker.converter.core.model.Payment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TripMathTest {
    private val bud = ZoneId.of("Europe/Budapest")
    private val ny = ZoneId.of("America/New_York")
    private val start = Instant.parse("2026-11-18T08:00:00Z")

    private fun trip(end: Instant? = null, budget: String? = null) =
        Trip("t", "Trip", "HUF", start, end, budget?.let(::BigDecimal))

    private fun e(id: String, at: String, home: String, actual: String? = null) = Entry(
        id, "t", Instant.parse(at), BigDecimal("1"), "EUR", BigDecimal("1"), start, RateOrigin.ECB, 0,
        BigDecimal(home), actual?.let(::BigDecimal), Payment.CARD, null, EntrySource.CONVERT,
    )

    @Test fun countedPrefersActual() {
        assertEquals(BigDecimal("120.00"), TripMath.counted(e("a", "2026-11-18T10:00:00Z", "100.00", "120.00")))
        assertEquals(BigDecimal("100.00"), TripMath.counted(e("a", "2026-11-18T10:00:00Z", "100.00")))
    }

    @Test fun totalSumsCounted() {
        val es = listOf(e("a", "2026-11-18T10:00:00Z", "100.00"), e("b", "2026-11-18T11:00:00Z", "50.50", "60.00"), e("c", "2026-11-18T12:00:00Z", "0.25"))
        assertEquals(BigDecimal("160.25"), TripMath.total(es))
    }

    @Test fun totalOfNothingIsZero() = assertEquals(0, BigDecimal.ZERO.compareTo(TripMath.total(emptyList())))

    @Test fun byDayNewestFirst() {
        val es = listOf(
            e("a", "2026-11-18T10:00:00Z", "1"), e("b", "2026-11-19T10:00:00Z", "1"), e("c", "2026-11-19T12:00:00Z", "1"),
        )
        val days = TripMath.byDay(es, bud)
        assertEquals(listOf(LocalDate.of(2026, 11, 19), LocalDate.of(2026, 11, 18)), days.map { it.first })
        assertEquals(listOf("c", "b"), days[0].second.map { it.id })
    }

    @Test fun byDayUsesCurrentZone() {
        val a = e("a", "2026-11-18T22:30:00Z", "1")
        val b = e("b", "2026-11-18T23:30:00Z", "1")
        assertEquals(LocalDate.of(2026, 11, 18), TripMath.byDay(listOf(a), ny).single().first)
        assertEquals(LocalDate.of(2026, 11, 18), TripMath.byDay(listOf(a), bud).single().first)
        assertEquals(LocalDate.of(2026, 11, 19), TripMath.byDay(listOf(b), bud).single().first)
        assertEquals(LocalDate.of(2026, 11, 18), TripMath.byDay(listOf(b), ny).single().first)
    }

    @Test fun daysInclusiveMinOne() {
        assertEquals(1, TripMath.days(trip(), LocalDate.of(2026, 11, 18), bud))
        assertEquals(4, TripMath.days(trip(), LocalDate.of(2026, 11, 21), bud))
        assertEquals(1, TripMath.days(trip(), LocalDate.of(2026, 11, 10), bud))
    }

    @Test fun endedTripStopsAtEnd() {
        val t = trip(end = Instant.parse("2026-11-20T10:00:00Z"))
        assertEquals(3, TripMath.days(t, LocalDate.of(2026, 12, 31), bud))
    }

    @Test fun averageRounds() {
        val es = listOf(e("a", "2026-11-18T10:00:00Z", "148920.00"))
        assertEquals(BigDecimal("37230.00"), TripMath.dailyAverage(trip(), es, LocalDate.of(2026, 11, 21), bud, 2))
        val odd = listOf(e("a", "2026-11-18T10:00:00Z", "100.00"))
        assertEquals(BigDecimal("33.33"), TripMath.dailyAverage(trip(), odd, LocalDate.of(2026, 11, 20), bud, 2))
        assertEquals(BigDecimal("33"), TripMath.dailyAverage(trip(), odd, LocalDate.of(2026, 11, 20), bud, 0))
    }

    @Test fun budgetLeftNegativeWhenOver() {
        assertEquals(BigDecimal("-50"), TripMath.budgetLeft(trip(budget = "100"), BigDecimal("150")))
        assertEquals(BigDecimal("40"), TripMath.budgetLeft(trip(budget = "100"), BigDecimal("60")))
    }

    @Test fun fractionClamped() {
        assertEquals(1f, TripMath.budgetFraction(trip(budget = "100"), BigDecimal("150"))!!, 0f)
        assertEquals(0f, TripMath.budgetFraction(trip(budget = "100"), BigDecimal("-5"))!!, 0f)
        assertEquals(0.6f, TripMath.budgetFraction(trip(budget = "100"), BigDecimal("60"))!!, 0.0001f)
    }

    @Test fun noBudgetNull() {
        assertNull(TripMath.budgetLeft(trip(), BigDecimal("5")))
        assertNull(TripMath.budgetFraction(trip(), BigDecimal("5")))
    }

    private fun c(category: Category?, home: String, actual: String? = null) =
        e("x", "2026-11-18T10:00:00Z", home, actual).copy(category = category)

    @Test fun byCategorySumsToTotal() {
        val es = listOf(c(Category.FOOD, "1200.00", "1250.00"), c(Category.FOOD, "300.00"), c(Category.TRANSPORT, "800.00"), c(null, "50.00"))
        val rows = TripMath.byCategory(es)
        assertEquals(
            listOf(
                CategoryShare(Category.FOOD, BigDecimal("1550.00"), 2),
                CategoryShare(Category.TRANSPORT, BigDecimal("800.00"), 1),
                CategoryShare(null, BigDecimal("50.00"), 1),
            ),
            rows,
        )
        assertEquals(0, rows.fold(BigDecimal.ZERO) { a, r -> a + r.total }.compareTo(TripMath.total(es)))
    }

    @Test fun byCategoryTiesFollowEnumOrderUncategorisedLast() {
        val es = listOf(c(null, "100"), c(Category.SHOPPING, "100"), c(Category.FOOD, "100"))
        assertEquals(listOf(Category.FOOD, Category.SHOPPING, null), TripMath.byCategory(es).map { it.category })
    }

    @Test fun byCategoryEmpty() = assertEquals(emptyList<CategoryShare>(), TripMath.byCategory(emptyList()))

    @Test fun percentRounding() {
        fun p(a: Int, b: Int) = TripMath.percent(BigDecimal(a), BigDecimal(b))
        assertEquals(33, p(1, 3))
        assertEquals(67, p(2, 3))
        assertEquals(0, p(1, 1000))
        assertNull(p(1, 0))
    }

    private val rateAt = Instant.parse("2026-11-20T08:00:00Z")

    private fun paid(
        actual: String?, amount: String = "100", home: String = "40000", feeBps: Int = 0,
        code: String = "EUR", payment: Payment = Payment.CARD, at: Instant = rateAt,
    ) = e("x", at.toString(), home, actual).copy(
        amount = BigDecimal(amount), code = code, rateToHome = BigDecimal("400"), rateAt = rateAt,
        feeBps = feeBps, payment = payment,
    )

    private fun cost(es: List<Entry>) = TripMath.cardCost(trip(), es)
    private val three = listOf(paid("40800"), paid("41000"), paid("40960"))
    private val threeDays = 72L * 3600

    @Test fun cardCostComparesSums() = assertEquals(CardCost(3, 230), cost(three))

    @Test fun cardCostWeighsBigPaymentsMore() = assertEquals(
        CardCost(3, 100),
        cost(listOf(paid("4400", amount = "10"), paid("404000", amount = "1000"), paid("404000", amount = "1000"))),
    )

    @Test fun cardCostIgnoresTheSavedFee() {
        val es = List(3) { paid("40800", home = "40800", feeBps = 200) }
        assertEquals(200, cost(es).bps)
    }

    @Test fun cardCostCountsOnlyComparablePayments() {
        val others = listOf(
            paid("40800", payment = Payment.CASH),
            paid("40800", code = "HUF"),
            paid(null),
            paid("40800", at = rateAt.plusSeconds(threeDays + 1)),
            paid("40800", at = rateAt.minusSeconds(threeDays + 1)),
            paid("408000"),
        )
        assertEquals(cost(three), cost(three + others))
    }

    @Test fun cardCostAcceptsExactlyThreeDays() {
        val es = listOf(paid("40800", at = rateAt.plusSeconds(threeDays)), paid("40800", at = rateAt.minusSeconds(threeDays)))
        assertEquals(2, cost(es).count)
    }

    @Test fun cardCostNeedsThree() {
        assertEquals(CardCost(0, null), cost(emptyList()))
        assertEquals(CardCost(2, null), cost(three.take(2)))
    }

    @Test fun cardCostCanBeZeroOrUnder() {
        assertEquals(0, cost(List(3) { paid("40000") }).bps)
        assertEquals(-40, cost(List(3) { paid("39840") }).bps)
    }
}
