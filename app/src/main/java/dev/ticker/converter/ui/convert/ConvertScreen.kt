package dev.ticker.converter.ui.convert

import dev.ticker.converter.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import dev.ticker.converter.ui.settings.SettingsScreen
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.ticker.converter.AppContainer
import dev.ticker.converter.core.model.SyncStatus
import dev.ticker.converter.ui.components.CurrencyPicker
import dev.ticker.converter.ui.components.CurrencyRow
import dev.ticker.converter.ui.components.Keypad
import dev.ticker.converter.ui.components.SyncBadge
import dev.ticker.converter.core.math.Fee
import dev.ticker.converter.ui.components.FeeChip
import dev.ticker.converter.ui.components.FeeSheet
import dev.ticker.converter.ui.components.NeonIconButton
import dev.ticker.converter.ui.components.NeonPillButton
import dev.ticker.converter.ui.theme.TickerColors
import dev.ticker.converter.ui.theme.TickerIcons
import dev.ticker.converter.ui.theme.tile
import dev.ticker.converter.trips.Reason
import dev.ticker.converter.ui.trips.EditorKeys
import dev.ticker.converter.ui.trips.SavedLine
import dev.ticker.converter.ui.trips.TripAddButton
import androidx.compose.ui.text.style.TextOverflow
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun ConvertRoute(container: AppContainer) {
    val vm: ConvertViewModel = viewModel {
        ConvertViewModel(
            container.rates, container.settings, container.catalog,
            container.formatter, container.handoff.flow, container.decimalSeparator,
            container.trips, container.clock,
        )
    }
    LifecycleResumeEffect(vm) {
        vm.setVisible(true)
        onPauseOrDispose { vm.setVisible(false) }
    }
    val state by vm.state.collectAsStateWithLifecycle()
    ConvertScreen(state, vm, container)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConvertScreen(state: ConvertUiState, vm: ConvertViewModel, container: AppContainer) {
    var picking by remember { mutableStateOf(false) }
    var feeSheet by remember { mutableStateOf(false) }
    // The open terminal check's ViewModel key; a new one per opening, the same one across rotation.
    var checkKey by rememberSaveable { mutableStateOf<Int?>(null) }
    // Saveable: Settings is still open after a language change recreates the activity.
    var settings by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            // The title gives way first (ellipsis), so the gear, the only way into Settings, never gets squeezed out.
            Text(
                stringResource(R.string.convert_title), Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (state.editing) {
                NeonPillButton(stringResource(R.string.convert_done), vm::onToggleEdit, Modifier.padding(end = 4.dp))
            } else {
                FeeChip(state.feeOn, state.feeBps, vm::onToggleFee, { feeSheet = true }, Modifier.padding(end = 4.dp))
                NeonIconButton(TickerIcons.Edit, stringResource(R.string.convert_edit), vm::onToggleEdit)
                NeonIconButton(TickerIcons.CardCheck, stringResource(R.string.check_open), { checkKey = EditorKeys.next() })
                NeonIconButton(TickerIcons.Settings, stringResource(R.string.settings_open), { settings = true })
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                SyncBadge(state.status, onRefresh = vm::onRefresh)
                if (state.feeOn) {
                    Text(
                        "  ·  " + stringResource(R.string.incl_fee, Fee.label(state.feeBps)), color = TickerColors.Dim,
                        style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!state.editing) {
                if (state.trip != null && state.addBlocked != Reason.ZERO_AMOUNT) {
                    TripAddButton(state.addBlocked, vm::onAddToTrip)
                }
            }
        }
        SavedLine(state.saved, vm::onUndoAdd, Modifier.padding(bottom = 4.dp))

        val listState = rememberLazyListState()
        val reorder = rememberReorderableLazyListState(listState) { from, to -> vm.onMove(from.key as String, to.key as String) }
        PullToRefreshBox(
            isRefreshing = state.status == SyncStatus.Syncing && state.loaded,
            onRefresh = vm::onRefresh,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.status == SyncStatus.NoData) {
                    item(key = "nodata") { NoDataBanner(vm::onRefresh) }
                }
                items(state.rows, key = { it.currency.code }) { row ->
                    ReorderableItem(reorder, key = row.currency.code, enabled = state.editing) {
                        val active = row.currency.code == state.activeCode
                        CurrencyRow(
                            currency = row.currency,
                            amount = row.amount,
                            expression = if (active) state.expressionDisplay else null,
                            changePct = row.changePct,
                            active = active,
                            missing = row.missing,
                            editing = state.editing,
                            onClick = { vm.onRowTapped(row.currency.code) },
                            onRemove = { vm.onRemove(row.currency.code) },
                            dragHandle = Modifier.draggableHandle(),
                            canRemove = state.rows.size > 1,
                        )
                    }
                }
                if (state.editing) {
                    item(key = "add") {
                        Row(
                            Modifier.fillMaxWidth().height(54.dp).tile().clickable { picking = true }.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(TickerIcons.Plus, contentDescription = null, tint = TickerColors.Accent)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.convert_add), color = TickerColors.Accent, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        if (!state.editing) {
            Keypad(state.decimalLabel, vm::onKey)
        }
    }
    if (settings) {
        SettingsScreen(state.theme, vm::onTheme) { settings = false }
    }
    if (feeSheet) {
        FeeSheet(state.feeBps, vm::onSetFee) { feeSheet = false }
    }
    checkKey?.takeIf { state.loaded }?.let { key ->
        val check: OfferCheckViewModel = viewModel(key = "check-$key") {
            OfferCheckViewModel(
                container.rates, container.settings, container.trips, container.catalog, container.formatter,
                checkNotNull(vm.checkStart()),
            )
        }
        OfferCheckSheet(check, container.catalog, state.feeBps, vm::onSetFee) { checkKey = null }
    }
    if (picking) {
        CurrencyPicker(
            catalog = container.catalog,
            exclude = state.rows.map { it.currency.code }.toSet(),
            onPick = { vm.onAdd(it); picking = false },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun NoDataBanner(onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().tile().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.convert_no_internet), color = TickerColors.Warning, style = MaterialTheme.typography.bodyMedium)
        NeonPillButton(stringResource(R.string.common_retry), onRetry, icon = TickerIcons.Refresh)
    }
}
