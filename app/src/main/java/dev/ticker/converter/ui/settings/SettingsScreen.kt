package dev.ticker.converter.ui.settings

import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ticker.converter.R
import dev.ticker.converter.core.AppLanguage
import dev.ticker.converter.core.model.ThemeMode
import dev.ticker.converter.ui.about.AboutScreen
import dev.ticker.converter.ui.components.FullScreenDialog
import dev.ticker.converter.ui.components.NeonIconButton
import dev.ticker.converter.ui.theme.TickerColors
import dev.ticker.converter.ui.theme.TickerIcons
import dev.ticker.converter.ui.theme.dotGrid
import dev.ticker.converter.ui.theme.tile
import java.util.Locale

@StringRes
private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

private fun ThemeMode.icon() = when (this) {
    ThemeMode.SYSTEM -> TickerIcons.Auto
    ThemeMode.LIGHT -> TickerIcons.Sun
    ThemeMode.DARK -> TickerIcons.Moon
}

/** The option a saved tag stands for: an exact match first, else the same language (Android may report "de-DE"). */
internal fun selectedTag(current: String?): String? {
    if (current == null) return null
    AppLanguage.options.firstOrNull { it.tag.equals(current, ignoreCase = true) }?.let { return it.tag }
    val lang = Locale.forLanguageTag(current).language
    return AppLanguage.options.firstOrNull { Locale.forLanguageTag(it.tag).language == lang }?.tag
}

/** Language, theme and About on one full-screen page, styled like About. */
@Composable
fun SettingsScreen(theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onClose: () -> Unit) {
    var about by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val activity = LocalActivity.current
    val chosen = remember { selectedTag(AppLanguage.current(context)) }
    val pick: (String?) -> Unit = { tag ->
        if (tag != chosen && activity != null) AppLanguage.set(activity, tag)
    }

    FullScreenDialog(onDismissRequest = onClose) {
        CompositionLocalProvider(LocalContentColor provides TickerColors.Text) {
            Column(Modifier.fillMaxSize().dotGrid().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.weight(1f))
                    NeonIconButton(TickerIcons.Close, stringResource(R.string.common_close), onClose, tint = TickerColors.Text)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Section(stringResource(R.string.settings_language)) {
                        Choice(stringResource(R.string.settings_language_system), chosen == null, null) { pick(null) }
                        AppLanguage.options.forEach { o -> Choice(o.name, chosen == o.tag, null) { pick(o.tag) } }
                    }
                    Section(stringResource(R.string.settings_appearance)) {
                        ThemeMode.entries.forEach { m ->
                            Choice(stringResource(m.label()), m == theme, m.icon()) { if (m != theme) onTheme(m) }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().tile().clickable(role = Role.Button) { about = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(TickerIcons.Info, null, tint = TickerColors.Dim, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
    if (about) AboutScreen { about = false }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().tile().padding(vertical = 10.dp)) {
        Column {
            Text(title, Modifier.padding(start = 16.dp, bottom = 4.dp), color = TickerColors.Dim, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun Choice(label: String, on: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (on) TickerColors.Accent else TickerColors.Dim, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(
            label, Modifier.weight(1f),
            color = if (on) TickerColors.Accent else TickerColors.Text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (on) Icon(TickerIcons.Check, stringResource(R.string.common_selected), tint = TickerColors.Accent, modifier = Modifier.size(18.dp))
    }
}
