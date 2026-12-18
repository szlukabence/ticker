package dev.ticker.converter.trips

import dev.ticker.converter.core.math.Markup
import dev.ticker.converter.core.model.Payment
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One slice of a trip's spending; [category] is null for entries not sorted yet. */
data class CategoryShare(val category: Category?, val total: BigDecimal, val count: Int)

/** [count] payments that can be compared; [bps] is null until there are [TripMath.CARD_COST_MIN]. */
data class CardCost(val count: Int, val bps: Int?)

object TripMath {
    const val CARD_COST_MIN = 3
    private val MAX_RATE_GAP = Duration.ofHours(72)

    /**
     * What the card really cost over the reference rate: all bank charges against all the same amounts
     * at the saved rate, so big payments weigh more. Entries that can't be compared are left out.
     */
    fun cardCost(trip: Trip, es: List<Entry>): CardCost {
        var count = 0
        var charged = BigDecimal.ZERO
        var reference = BigDecimal.ZERO
        for (e in es) {
            val bank = e.actualHome ?: continue
            if (e.payment != Payment.CARD || e.code == trip.homeCode) continue
            if (Duration.between(e.rateAt, e.at).abs() > MAX_RATE_GAP) continue
            val atRate = e.amount.multiply(e.rateToHome, MathContext.DECIMAL64)
            if (!Markup.plausible(bank, atRate)) continue
            count++
            charged += bank
            reference += atRate
        }
        return CardCost(count, if (count < CARD_COST_MIN) null else Markup.bps(charged, reference))
    }

    /** What the entry counts as: the bank's real charge when known, else the saved estimate. */
    fun counted(e: Entry): BigDecimal = e.actualHome ?: e.homeAmount

    /** A sum of the counted (already rounded) amounts, never a rounded sum of raw values. */
    fun total(es: List<Entry>): BigDecimal = es.fold(BigDecimal.ZERO) { acc, e -> acc + counted(e) }

    /** Biggest first; ties in the [Category] order, unsorted last. The totals add up to [total]. */
    fun byCategory(es: List<Entry>): List<CategoryShare> =
        es.groupBy { it.category }
            .map { (c, list) -> CategoryShare(c, total(list), list.size) }
            .sortedWith(compareByDescending<CategoryShare> { it.total }.thenBy { it.category?.ordinal ?: Category.entries.size })

    /** [part] of [total] in whole percent; null when the total is 0. */
    fun percent(part: BigDecimal, total: BigDecimal): Int? =
        if (total.signum() == 0) null else part.movePointRight(2).divide(total, 0, RoundingMode.HALF_UP).toInt()

    /** Days newest first, entries newest first inside a day. Days are cut in [zone], the phone's current zone. */
    fun byDay(es: List<Entry>, zone: ZoneId): List<Pair<LocalDate, List<Entry>>> =
        es.groupBy { it.at.atZone(zone).toLocalDate() }
            .map { (d, list) -> d to list.sortedByDescending { it.at } }
            .sortedByDescending { it.first }

    /** Days from the start to today (or to the end of an ended trip), inclusive, at least 1. */
    fun days(trip: Trip, today: LocalDate, zone: ZoneId): Int {
        val first = trip.startedAt.atZone(zone).toLocalDate()
        val last = trip.endedAt?.atZone(zone)?.toLocalDate() ?: today
        return (ChronoUnit.DAYS.between(first, last) + 1).toInt().coerceAtLeast(1)
    }

    fun dailyAverage(trip: Trip, es: List<Entry>, today: LocalDate, zone: ZoneId, homeDecimals: Int): BigDecimal =
        total(es).divide(BigDecimal(days(trip, today, zone)), homeDecimals, RoundingMode.HALF_UP)

    /** Null without a budget; negative when over it. */
    fun budgetLeft(trip: Trip, total: BigDecimal): BigDecimal? = trip.budgetHome?.subtract(total)

    /** Share of the budget spent, clamped to 0..1 for the bar. */
    fun budgetFraction(trip: Trip, total: BigDecimal): Float? {
        val b = trip.budgetHome?.takeIf { it.signum() > 0 } ?: return null
        return total.divide(b, 4, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    }
}
