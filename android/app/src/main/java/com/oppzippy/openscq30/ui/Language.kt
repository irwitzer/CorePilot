package com.oppzippy.openscq30.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import java.util.Locale

internal fun tr(de: String, en: String): String = if (Locale.getDefault().language == "de") de else en

@Composable
internal fun LanguagePicker() {
    val preferences = pilotPreferences()
    Text(tr("Sprache", "Language"), fontWeight = FontWeight.Bold)
    val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
    Strip(listOf("Deutsch", "English"), if (language == "de") 0 else 1) { index ->
        val tag = if (index == 0) "de" else "en"
        preferences.edit { putString("language", tag) }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }
}
