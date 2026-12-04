package dev.ticker.converter.core

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

data class LanguageOption(val tag: String, val name: String)

/**
 * The language Ticker's text is in. Android 13+ has a per-app language of its own, which this reads and
 * writes. On Android 8 to 12 the choice is saved here and applied by wrapping the app's and the activity's
 * base context. Never touches [Locale.setDefault]: numbers keep following [systemLocale].
 */
object AppLanguage {
    val options: List<LanguageOption> = listOf(
        LanguageOption("en", "English"),
        LanguageOption("hu", "Magyar"),
        LanguageOption("de", "Deutsch"),
        LanguageOption("fr", "Français"),
        LanguageOption("es", "Español"),
        LanguageOption("it", "Italiano"),
        LanguageOption("pt-BR", "Português (Brasil)"),
    )

    private const val PREFS = "ticker_language"
    private const val KEY = "tag"

    /** The saved tag on Android 8 to 12 (null = System default), read once before any screen is drawn. */
    @Volatile private var saved: String? = null
    @Volatile private var loaded = false

    private fun load(context: Context): String? {
        if (!loaded) {
            saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            loaded = true
        }
        return saved
    }

    private val platform get() = Build.VERSION.SDK_INT >= 33

    /** Called first in `TickerApp.onCreate`: carries a choice made on Android 12 over once after an upgrade to 13+. */
    fun init(context: Context) {
        val tag = load(context)
        if (!platform) return
        val lm = context.getSystemService(LocaleManager::class.java) ?: return
        if (shouldMigrate(tag, lm.applicationLocales.toLanguageTags())) {
            lm.applicationLocales = LocaleList.forLanguageTags(tag)
        }
        if (tag != null) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
            saved = null
        }
    }

    /** The chosen tag; null means System default. */
    fun current(context: Context): String? =
        if (platform) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales
                ?.toLanguageTags()?.takeIf { it.isNotEmpty() }
        } else {
            load(context)
        }

    fun set(activity: Activity, tag: String?) {
        if (platform) {
            // Android recreates the activity on its own.
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.forLanguageTags(tag ?: "")
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
            saved = tag
            loaded = true
            activity.recreate()
        }
    }

    /** For `attachBaseContext`: on Android 8 to 12 with a saved choice, a context whose resources use it. */
    fun wrap(base: Context): Context {
        if (platform) return base
        val tag = load(base) ?: return base
        // Only the locale: copying the whole configuration would freeze day/night, font scale and density.
        val config = Configuration()
        config.setLocales(LocaleList(textLocale(tag, Locale.getDefault())))
        return base.createConfigurationContext(config)
    }

    /** The locale for text, dates and currency names. */
    fun locale(): Locale = if (platform) Locale.getDefault() else textLocale(saved, Locale.getDefault())

    fun textLocale(tag: String?, fallback: Locale): Locale = tag?.let(Locale::forLanguageTag) ?: fallback

    fun shouldMigrate(saved: String?, platformTags: String): Boolean = saved != null && platformTags.isEmpty()
}

fun appLocale(): Locale = AppLanguage.locale()

/**
 * Remembers the language a screen was built in. Android saves the activity's state only after a language
 * change has taken effect, so the saved value must be this one, not the language at save time.
 */
class LanguageStamp(private val current: () -> String) {
    private var built: String = ""

    /** True when the activity was recreated in a different language than its saved state was built in. */
    fun onCreate(saved: String?): Boolean {
        built = current()
        return saved != null && saved != built
    }

    fun toSave(): String = built
}
