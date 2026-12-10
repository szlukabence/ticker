package dev.ticker.converter.ui.trips

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.ticker.converter.R
import dev.ticker.converter.trips.Category
import dev.ticker.converter.ui.components.NeonPillButton
import dev.ticker.converter.ui.theme.tile

@StringRes
fun Category.label(): Int = when (this) {
    Category.FOOD -> R.string.category_food
    Category.GROCERIES -> R.string.category_groceries
    Category.TRANSPORT -> R.string.category_transport
    Category.LODGING -> R.string.category_lodging
    Category.ACTIVITIES -> R.string.category_activities
    Category.SHOPPING -> R.string.category_shopping
    Category.OTHER -> R.string.category_other
}

/** All seven categories as chips that wrap onto as many lines as they need. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(selected: Category?, onPick: (Category) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { c ->
            val on = c == selected
            NeonPillButton(
                stringResource(c.label()), { onPick(c) },
                modifier = Modifier.tile(active = on).semantics { this.selected = on }, maxLines = 1,
            )
        }
    }
}
