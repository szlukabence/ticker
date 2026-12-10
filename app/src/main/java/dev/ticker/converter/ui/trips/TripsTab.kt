package dev.ticker.converter.ui.trips

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ticker.converter.AppContainer
import kotlinx.coroutines.flow.map

/** What the Trips tab root shows. */
sealed interface TripsTabContent {
    data object Loading : TripsTabContent
    data object List : TripsTabContent
    data class Trip(val id: String) : TripsTabContent
}

/** The active trip's screen when there is one, otherwise the list; nothing until the first read has arrived. */
fun tripsTabContent(loaded: Boolean, activeId: String?): TripsTabContent = when {
    !loaded -> TripsTabContent.Loading
    activeId == null -> TripsTabContent.List
    else -> TripsTabContent.Trip(activeId)
}

/** Tab root: follows the active trip, so ending or starting a trip switches the screen in place. */
@Composable
fun TripsTabRoute(container: AppContainer, onOpenTrip: (String) -> Unit, onOpenAll: () -> Unit, onSort: (String) -> Unit) {
    val flow = remember(container) { container.trips.active.map { Pair(true, it?.id) } }
    val (loaded, activeId) = flow.collectAsStateWithLifecycle(Pair(false, null as String?)).value
    when (val c = tripsTabContent(loaded, activeId)) {
        TripsTabContent.Loading -> Box(Modifier.fillMaxSize())
        TripsTabContent.List -> TripsRoute(container, onBack = null, onOpenTrip = onOpenTrip)
        is TripsTabContent.Trip -> TripRoute(container, c.id, onBack = null, onOpenTrips = onOpenAll, onSort = { onSort(c.id) })
    }
}
