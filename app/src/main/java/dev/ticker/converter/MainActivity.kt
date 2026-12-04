package dev.ticker.converter

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.ticker.converter.core.AppLanguage
import dev.ticker.converter.core.LanguageStamp
import dev.ticker.converter.core.appLocale
import dev.ticker.converter.ui.components.Tab
import dev.ticker.converter.ui.nav.LaunchRequest
import dev.ticker.converter.ui.nav.TickerNavHost
import dev.ticker.converter.ui.theme.rememberDarkTheme

class MainActivity : ComponentActivity() {
    private var launch by mutableStateOf<LaunchRequest?>(null)
    private val language = LanguageStamp { appLocale().toLanguageTag() }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recreated in another language: ViewModels survive recreation and would keep text and currency
        // names resolved in the old one, so drop them and let every screen build fresh ones.
        if (language.onCreate(savedInstanceState?.getString(KEY_LANG))) viewModelStore.clear()
        enableEdgeToEdge()
        if (savedInstanceState == null) request(intent)
        val container = (application as TickerApp).container
        setContent {
            TickerNavHost(container, appDark = rememberDarkTheme(container.settings), activity = this, launchTab = launch)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_LANG, language.toSave())
    }

    // launchMode=singleTop: a shortcut tapped while Ticker is open lands here instead of making a second copy.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        request(intent)
    }

    /** Intents without a tab extra (a plain launcher tap) leave the current tab alone. */
    private fun request(intent: Intent?) {
        val extra = intent?.getStringExtra(EXTRA_TAB) ?: return
        launch = LaunchRequest(Tab.fromLaunchExtra(extra), (launch?.seq ?: 0) + 1)
    }

    companion object {
        const val EXTRA_TAB = "dev.ticker.converter.TAB"
        private const val KEY_LANG = "ticker.lang"
    }
}
