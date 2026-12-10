package dev.ticker.converter.ui.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.ticker.converter.AppContainer
import dev.ticker.converter.R
import dev.ticker.converter.core.model.Payment
import dev.ticker.converter.ui.components.NeonIconButton
import dev.ticker.converter.ui.components.NeonPillButton
import dev.ticker.converter.ui.text.resolve
import dev.ticker.converter.ui.theme.MonoFamily
import dev.ticker.converter.ui.theme.Neon
import dev.ticker.converter.ui.theme.TickerColors
import dev.ticker.converter.ui.theme.TickerIcons
import dev.ticker.converter.ui.theme.tile
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun QuickSortRoute(container: AppContainer, tripId: String, onBack: () -> Unit) {
    val vm: QuickSortViewModel = viewModel { QuickSortViewModel(container.trips, container.catalog, container.formatter, tripId) }
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            NeonIconButton(TickerIcons.Back, stringResource(R.string.trip_back), onBack, tint = TickerColors.Text)
            Text(
                stringResource(R.string.sort_title), Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (state.loading) return@Column
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val card = state.card
            if (card != null) {
                SortCard(card)
                Text(
                    stringResource(R.string.sort_progress, state.position, state.count), color = TickerColors.Dim,
                    style = MaterialTheme.typography.labelMedium,
                )
                CategoryChips(selected = null, onPick = vm::onPick)
            } else {
                Text(
                    if (state.skipped == 0) stringResource(R.string.sort_all_sorted)
                    else pluralStringResource(R.plurals.sort_skipped, state.skipped, state.skipped),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.canUndo) NeonPillButton(stringResource(R.string.trip_undo), vm::onUndo)
            Spacer(Modifier.weight(1f).width(8.dp))
            if (state.finished) NeonPillButton(stringResource(R.string.sort_done), onBack)
            else NeonPillButton(stringResource(R.string.sort_skip), vm::onSkip)
        }
    }
}

@Composable
private fun SortCard(card: SortCardUi) {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", locale) }
    val payment = stringResource(if (card.payment == Payment.CARD) R.string.trip_payment_card else R.string.trip_payment_cash)
    Column(Modifier.fillMaxWidth().tile(active = true).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(card.label.resolve(), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            card.original,
            style = TextStyle(fontFamily = MonoFamily, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = TickerColors.Accent).merge(Neon.glowText()),
        )
        Text(card.counted, style = TextStyle(fontFamily = MonoFamily, fontSize = 16.sp))
        Text(
            format.format(card.at.atZone(ZoneId.systemDefault())) + " · " + payment,
            color = TickerColors.Dim, style = MaterialTheme.typography.labelMedium,
        )
    }
}
