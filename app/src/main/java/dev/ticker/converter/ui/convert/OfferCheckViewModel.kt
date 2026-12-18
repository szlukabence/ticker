package dev.ticker.converter.ui.convert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ticker.converter.core.math.AmountFormatter
import dev.ticker.converter.core.math.OfferCheck
import dev.ticker.converter.core.math.OfferVerdict
import dev.ticker.converter.core.math.PayIn
import dev.ticker.converter.core.model.CurrencyKind
import dev.ticker.converter.core.model.RateSnapshot
import dev.ticker.converter.core.model.Settings
import dev.ticker.converter.data.catalog.CurrencyCatalog
import dev.ticker.converter.data.local.SettingsRepository
import dev.ticker.converter.data.repo.RatesRepository
import dev.ticker.converter.trips.TripsRepository
import dev.ticker.converter.ui.trips.parseAmount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the check sheet opens with: Convert's active amount and currency. */
data class CheckStart(val amountText: String, val code: String)

data class OfferCheckState(
    val priceText: String,
    val priceCode: String,
    val offerText: String = "",
    val offerCode: String? = null,
    val verdict: OfferVerdict = OfferVerdict.Incomplete,
    /** "755 HUF", formatted for the offer's currency; empty without advice or for EITHER. */
    val savesText: String = "",
)

/** One opening of the terminal check. Nothing here is saved; the fee is read, and written by Convert. */
class OfferCheckViewModel(
    rates: RatesRepository,
    settings: SettingsRepository,
    trips: TripsRepository,
    private val catalog: CurrencyCatalog,
    private val formatter: AmountFormatter,
    start: CheckStart,
) : ViewModel() {

    /** What the user has typed and picked; verdict and saving are worked out from it in [state]. */
    private val input = MutableStateFlow(OfferCheckState(start.amountText, start.code))

    // Collected only while the sheet is up, so closed sheets don't go on following rates and settings.
    val state: StateFlow<OfferCheckState> =
        combine(input, rates.snapshot, settings.settings.map<Settings, Int?> { it.feeBps }.onStart { emit(null) }, ::judged)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), input.value)

    init {
        // The terminal offers the home currency: the trip's, else the first favourite that isn't the price's.
        viewModelScope.launch {
            val price = input.value.priceCode
            val home = trips.active.first()?.homeCode?.takeIf { it != price }
            val code = home ?: settings.settings.first().favorites.firstOrNull { it != price }
            input.update { if (it.offerCode == null) it.copy(offerCode = code) else it }
        }
    }

    fun onPrice(text: String) = input.update { it.copy(priceText = text) }
    fun onPriceCode(code: String) = input.update { it.copy(priceCode = code) }
    fun onOffer(text: String) = input.update { it.copy(offerText = text) }
    fun onOfferCode(code: String) = input.update { it.copy(offerCode = code) }

    /** More digits after the separator than the currency has: most likely a thousands separator. */
    private fun tooPrecise(text: String, code: String?): Boolean {
        val currency = code?.let { catalog.get(it) } ?: return false
        if (currency.kind == CurrencyKind.CRYPTO) return false
        val typed = text.filterNot { it.isWhitespace() }
        val at = typed.indexOfLast { it == '.' || it == ',' }
        return at >= 0 && typed.length - at - 1 > currency.decimals
    }

    private fun judged(s: OfferCheckState, snap: RateSnapshot?, feeBps: Int?): OfferCheckState {
        // No verdict before the saved fee is known: one worked out at 0 % could be wrong.
        if (feeBps == null) return s
        var verdict = OfferCheck.evaluate(
            parseAmount(s.priceText), s.priceCode, parseAmount(s.offerText), s.offerCode, feeBps, snap,
        )
        // Thousands dots in both amounts keep their ratio, so the range check can't see them.
        if (verdict is OfferVerdict.Advice && (tooPrecise(s.priceText, s.priceCode) || tooPrecise(s.offerText, s.offerCode))) {
            verdict = OfferVerdict.Odd
        }
        val saves = (verdict as? OfferVerdict.Advice)?.takeIf { it.pay != PayIn.EITHER }?.saves
        val currency = s.offerCode?.let { catalog.get(it) }
        return s.copy(
            verdict = verdict,
            savesText = if (saves != null && currency != null) formatter.format(saves, currency) + " " + currency.code else "",
        )
    }
}
