package dev.ticker.converter.ui.convert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.ticker.converter.R
import dev.ticker.converter.core.math.Fee
import dev.ticker.converter.core.math.OfferVerdict
import dev.ticker.converter.core.math.PayIn
import dev.ticker.converter.data.catalog.CurrencyCatalog
import dev.ticker.converter.ui.components.CurrencyPicker
import dev.ticker.converter.ui.components.NeonIconButton
import dev.ticker.converter.ui.components.NeonPillButton
import dev.ticker.converter.ui.text.markupText
import dev.ticker.converter.ui.text.resolve
import dev.ticker.converter.ui.theme.Neon
import dev.ticker.converter.ui.theme.TickerColors
import dev.ticker.converter.ui.theme.TickerIcons

private enum class Side { PRICE, OFFER }

/** Should a card terminal's offer be accepted? Both amounts in, the answer under them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferCheckSheet(vm: OfferCheckViewModel, catalog: CurrencyCatalog, feeBps: Int, onSetFee: (Int) -> Unit, onDismiss: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf<Side?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TickerColors.Surface,
    ) {
        val priceFocus = remember { FocusRequester() }
        val offerFocus = remember { FocusRequester() }
        // Saved, so rebuilding the screen puts the cursor back in the field it was in.
        var focused by rememberSaveable { mutableStateOf(if (vm.state.value.priceText.isEmpty()) Side.PRICE else Side.OFFER) }
        LaunchedEffect(Unit) { (if (focused == Side.PRICE) priceFocus else offerFocus).requestFocus() }
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.check_title), style = MaterialTheme.typography.labelSmall, color = TickerColors.Dim, letterSpacing = 1.5.sp)
            AmountRow(state.priceText, vm::onPrice, stringResource(R.string.check_price), state.priceCode, priceFocus, { focused = Side.PRICE }) { picking = Side.PRICE }
            AmountRow(state.offerText, vm::onOffer, stringResource(R.string.check_offer), state.offerCode, offerFocus, { focused = Side.OFFER }) { picking = Side.OFFER }
            Verdict(state, feeBps, onSetFee)
            Text(stringResource(R.string.check_note), style = MaterialTheme.typography.bodySmall, color = TickerColors.Dim)
        }
    }
    picking?.let { side ->
        CurrencyPicker(
            catalog = catalog,
            exclude = setOfNotNull(if (side == Side.PRICE) state.offerCode else state.priceCode),
            onPick = {
                if (side == Side.PRICE) vm.onPriceCode(it) else vm.onOfferCode(it)
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun AmountRow(
    value: String, onChange: (String) -> Unit, label: String, code: String?, focus: FocusRequester, onFocus: () -> Unit, onPick: () -> Unit,
) {
    // The field holds its own text and cursor, and saves both: a String field puts the cursor at the start when rebuilt.
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = field, onValueChange = { field = it; onChange(it.text) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            label = { Text(label, color = TickerColors.Dim) },
            textStyle = MaterialTheme.typography.bodyMedium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = TickerColors.Accent.copy(alpha = 0.7f), unfocusedBorderColor = Neon.TileBorder,
                cursorColor = TickerColors.Accent, focusedContainerColor = Neon.Tile, unfocusedContainerColor = Neon.Tile,
            ),
            modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged { if (it.isFocused) onFocus() },
        )
        NeonPillButton(code ?: stringResource(R.string.check_pick), onPick, Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

@Composable
private fun Verdict(state: OfferCheckState, feeBps: Int, onSetFee: (Int) -> Unit) {
    val verdict = state.verdict
    Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        when (verdict) {
            OfferVerdict.Incomplete -> Unit
            OfferVerdict.Odd -> Warning(R.string.check_odd)
            OfferVerdict.NoPair -> Warning(R.string.check_no_pair)
            OfferVerdict.NoRates -> Warning(R.string.convert_no_internet)
            is OfferVerdict.Advice -> if (verdict.pay == PayIn.EITHER) {
                Text(stringResource(R.string.check_either), style = MaterialTheme.typography.headlineSmall, color = TickerColors.Accent)
            } else {
                val code = if (verdict.pay == PayIn.LOCAL) state.priceCode else state.offerCode.orEmpty()
                Text(stringResource(R.string.check_pay, code), style = MaterialTheme.typography.headlineSmall, color = TickerColors.Accent)
                Text(stringResource(R.string.check_saves, state.savesText), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (verdict is OfferVerdict.Advice) {
        Row {
            Text(stringResource(R.string.check_terminal), Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = TickerColors.Dim)
            Text(markupText(verdict.markupBps).resolve(), style = MaterialTheme.typography.bodyMedium)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.check_card), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = TickerColors.Dim)
        Text(Fee.label(feeBps), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
        NeonIconButton(
            TickerIcons.Minus, stringResource(R.string.fee_lower), { onSetFee((feeBps - Fee.STEP_BPS).coerceAtLeast(0)) },
            tint = TickerColors.Accent, background = Neon.Tile,
        )
        NeonIconButton(
            TickerIcons.Plus, stringResource(R.string.fee_raise), { onSetFee((feeBps + Fee.STEP_BPS).coerceAtMost(Fee.MAX_BPS)) },
            Modifier.padding(start = 8.dp), tint = TickerColors.Accent, background = Neon.Tile,
        )
    }
}

@Composable
private fun Warning(text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = TickerColors.Warning)
}
