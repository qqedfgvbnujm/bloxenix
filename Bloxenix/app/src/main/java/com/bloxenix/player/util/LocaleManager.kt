package com.bloxenix.player.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleManager {

    private const val PREFS_NAME = "bloxenix_locale_prefs"
    private const val KEY_LANGUAGE_CODE = "language_code"

    private val languageCodeMap = mapOf(
        "English" to "en",
        "Русский" to "ru",
        "Español" to "es",
        "Français" to "fr",
        "Deutsch" to "de",
        "日本語" to "ja"
    )

    fun saveLanguage(context: Context, displayName: String) {
        val code = languageCodeMap[displayName] ?: "en"
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE_CODE, code).apply()
    }

    fun getSavedLanguageCode(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_CODE, "en") ?: "en"
    }

    fun wrapContext(context: Context): Context {
        val code = getSavedLanguageCode(context)
        val locale = Locale(code)
        Locale.setDefault(locale)

        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}