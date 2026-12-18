package dev.ticker.converter.core.math

import dev.ticker.converter.core.model.RateSnapshot
import java.math.BigDecimal
import java.math.MathContext

/** Which currency to pay in: the price's, the terminal's, or it makes no difference. */
enum class PayIn { LOCAL, OFFERED, EITHER }

sealed interface OfferVerdict {
    data object Incomplete : OfferVerdict
    data object NoRates : OfferVerdict
    data object NoPair : OfferVerdict
    data object Odd : OfferVerdict
    /** [saves] is in the offer's currency, unrounded, never negative. */
    data class Advice(val pay: PayIn, val saves: BigDecimal, val markupBps: Int) : OfferVerdict
}

/** Judges a card terminal's offer to charge in another currency than the price's. */
object OfferCheck {
    /** Rates are daily, so anything this close to the card's cost is no real difference. */
    private val SAME = BigDecimal("0.005")

    fun evaluate(
        price: BigDecimal?, priceCode: String, offer: BigDecimal?, offerCode: String?, feeBps: Int, snap: RateSnapshot?,
    ): OfferVerdict {
        if (price == null || offer == null || offerCode == null) return OfferVerdict.Incomplete
        if (snap == null) return OfferVerdict.NoRates
        val cost = Converter.convert(price, priceCode, offerCode, snap) ?: return OfferVerdict.NoPair
        if (!Markup.plausible(offer, cost)) return OfferVerdict.Odd
        val card = Fee.apply(cost, feeBps)
        val gap = offer.subtract(card)
        val pay = when {
            gap.abs() <= card.multiply(SAME, MathContext.DECIMAL64) -> PayIn.EITHER
            gap.signum() > 0 -> PayIn.LOCAL
            else -> PayIn.OFFERED
        }
        return OfferVerdict.Advice(pay, gap.abs(), Markup.bps(offer, cost))
    }
}
