package com.gympro.app.utils

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** Single place that applies the app language (resource localization + RTL for Urdu). */
object LanguageManager {
    const val ENGLISH = "en"
    const val URDU = "ur"
    val supported = listOf(ENGLISH, URDU)

    fun normalize(code: String?): String = if (code in supported) code!! else ENGLISH

    fun apply(code: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(normalize(code)))
    }
}
