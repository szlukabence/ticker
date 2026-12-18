package dev.ticker.converter.ui.text

import dev.ticker.converter.R
import dev.ticker.converter.core.math.Fee
import kotlin.math.abs

/** "About 2.3% over the rate", "… under the rate", or "About the same as the rate" for 0. */
fun markupText(bps: Int): UiText =
    if (bps == 0) UiText.Res(R.string.markup_same)
    else UiText.Res(if (bps > 0) R.string.markup_over else R.string.markup_under, listOf(Fee.label(abs(bps))))
