package dev.ticker.converter.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    @Test fun optionsAreTheThirteenInOrder() = assertEquals(
        listOf("en" to "English", "hu" to "Magyar", "de" to "Deutsch", "fr" to "Français",
            "es" to "Español", "it" to "Italiano", "pt-BR" to "Português (Brasil)",
            "pl" to "Polski", "nl" to "Nederlands", "tr" to "Türkçe", "cs" to "Čeština", "ru" to "Русский", "uk" to "Українська"),
        AppLanguage.options.map { it.tag to it.name })

    @Test fun textLocaleUsesTag() = assertEquals(Locale.forLanguageTag("pt-BR"), AppLanguage.textLocale("pt-BR", Locale.US))

    @Test fun textLocaleFallsBackWhenSystemDefault() = assertEquals(Locale.US, AppLanguage.textLocale(null, Locale.US))

    @Test fun migratesOnlyWhenPlatformEmpty() {
        assertTrue(AppLanguage.shouldMigrate("de", ""))
        assertFalse(AppLanguage.shouldMigrate("de", "fr"))
        assertFalse(AppLanguage.shouldMigrate(null, ""))
    }
}
