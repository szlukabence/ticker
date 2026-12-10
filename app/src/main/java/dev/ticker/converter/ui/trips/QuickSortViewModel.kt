package dev.ticker.converter.ui.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ticker.converter.core.math.AmountFormatter
import dev.ticker.converter.core.model.Currency
import dev.ticker.converter.core.model.Payment
import dev.ticker.converter.data.catalog.CurrencyCatalog
import dev.ticker.converter.trips.Category
import dev.ticker.converter.trips.Entry
import dev.ticker.converter.trips.Trip
import dev.ticker.converter.trips.TripMath
import dev.ticker.converter.trips.TripsRepository
import dev.ticker.converter.ui.text.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant

data class SortCardUi(
    val entryId: String,
    val label: UiText,
    /** "42.50 EUR". */
    val original: String,
    /** In the trip's home currency, with its code. */
    val counted: String,
    /** The screen formats it, so it follows the app language. */
    val at: Instant,
    val payment: Payment,
)

data class QuickSortState(
    val card: SortCardUi? = null,
    /** 1-based place of [card] in the run. */
    val position: Int = 0,
    val count: Int = 0,
    val canUndo: Boolean = false,
    val finished: Boolean = false,
    val skipped: Int = 0,
    val loading: Boolean = true,
)

/** Files a trip's uncategorised entries one by one, oldest first, as they were when the run opened. */
class QuickSortViewModel(
    private val trips: TripsRepository,
    private val catalog: CurrencyCatalog,
    private val formatter: AmountFormatter,
    private val tripId: String,
) : ViewModel() {
    /** One answered card: its place in the run, and whether a category was saved (else it was skipped). */
    private data class Step(val index: Int, val picked: Boolean)

    private data class Run(val ids: List<String>, val index: Int = 0, val steps: List<Step> = emptyList())

    private val run = MutableStateFlow<Run?>(null)
    private val _state = MutableStateFlow(QuickSortState())
    val state: StateFlow<QuickSortState> = _state.asStateFlow()

    /** IDs still in the store; an entry deleted elsewhere is passed over. */
    private var present: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            val first = trips.entries(tripId).first()
            run.value = Run(first.filter { it.category == null }.sortedBy { it.at }.map { it.id })
            combine(run.filterNotNull(), trips.entries(tripId), trips.trips) { r, entries, all ->
                build(r, entries, all.firstOrNull { it.id == tripId })
            }.collect { _state.value = it }
        }
    }

    fun onPick(c: Category) {
        val id = _state.value.card?.entryId ?: return
        advance(id, picked = true)
        viewModelScope.launch { trips.setCategory(id, c) }
    }

    fun onSkip() {
        advance(_state.value.card?.entryId ?: return, picked = false)
    }

    fun onUndo() {
        val r = run.value ?: return
        val back = r.steps.indexOfLast { r.ids[it.index] in present }
        if (back < 0) return
        val step = r.steps[back]
        run.value = r.copy(index = step.index, steps = r.steps.take(back))
        if (step.picked) viewModelScope.launch { trips.setCategory(r.ids[step.index], null) }
    }

    private fun advance(id: String, picked: Boolean) = run.update { r ->
        val i = r?.ids?.indexOf(id) ?: return@update r
        r.copy(index = i + 1, steps = r.steps + Step(i, picked))
    }

    private fun build(r: Run, entries: List<Entry>, trip: Trip?): QuickSortState {
        val byId = entries.associateBy { it.id }
        present = byId.keys
        val at = (r.index until r.ids.size).firstOrNull { r.ids[it] in byId }
        val entry = at?.let { byId[r.ids[it]] }
        return QuickSortState(
            card = if (entry != null && trip != null) card(entry, trip) else null,
            position = if (at != null) at + 1 else r.ids.size,
            count = r.ids.size,
            canUndo = r.steps.any { r.ids[it.index] in byId },
            finished = entry == null || trip == null,
            skipped = r.steps.count { !it.picked },
            loading = false,
        )
    }

    private fun money(v: BigDecimal, c: Currency?): String = c?.let { formatter.format(v, it) } ?: v.toPlainString()

    private fun card(e: Entry, trip: Trip) = SortCardUi(
        entryId = e.id,
        label = entryLabel(e),
        original = money(e.amount, catalog.get(e.code)) + " " + e.code,
        counted = money(TripMath.counted(e), catalog.get(trip.homeCode)) + " " + trip.homeCode,
        at = e.at,
        payment = e.payment,
    )
}
