package com.example.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object LocaleHelper {
    private const val PREFS_NAME = "moonight_lang_prefs"
    private const val KEY_LANGUAGE = "app_language"

    const val LANG_INDONESIAN = "id"
    const val LANG_ENGLISH = "en"

    fun getPersistedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, LANG_INDONESIAN) ?: LANG_INDONESIAN
    }

    fun persistLanguage(context: Context, languageCode: String): String {
        val normalized = normalizeLanguage(languageCode)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, normalized)
            .commit()
        return normalized
    }

    fun normalizeLanguage(languageCode: String): String {
        return if (languageCode == LANG_ENGLISH) LANG_ENGLISH else LANG_INDONESIAN
    }

    fun resolveLocale(languageCode: String): Locale {
        return if (languageCode == LANG_ENGLISH) {
            Locale.ENGLISH
        } else {
            Locale("id", "ID")
        }
    }

    fun wrapContext(base: Context): Context {
        val lang = getPersistedLanguage(base)
        return wrapWithLanguage(base, lang)
    }

    fun wrapWithLanguage(base: Context, languageCode: String): Context {
        val locale = resolveLocale(normalizeLanguage(languageCode))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
