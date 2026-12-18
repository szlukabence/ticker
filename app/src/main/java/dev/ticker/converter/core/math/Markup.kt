package dev.ticker.converter.core.math

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** How far a real amount is from the same amount at the reference rate. */
object Markup {
    private val LOW = BigDecimal("0.8")
    private val HIGH = BigDecimal("1.5")

    /** [actual] against [reference] in basis points, half up to 10 (0.1 %). */
    fun bps(actual: BigDecimal, reference: BigDecimal): Int =
        actual.subtract(reference).movePointRight(4)
            .divide(reference, MathContext.DECIMAL64)
            .movePointLeft(1).setScale(0, RoundingMode.HALF_UP)
            .toInt() * 10

    /** False when [actual] is outside 80 %..150 % of [reference], or [reference] is not above 0. */
    fun plausible(actual: BigDecimal, reference: BigDecimal): Boolean =
        reference.signum() > 0 && actual >= reference * LOW && actual <= reference * HIGH
}
