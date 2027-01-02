package com.oppzippy.openscq30

import android.app.Application
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import com.oppzippy.openscq30.lib.bindings.LanguageIdentifier
import com.oppzippy.openscq30.ui.Artwork
import com.oppzippy.openscq30.ui.LAB
import com.oppzippy.openscq30.ui.LAB_CODEC
import com.oppzippy.openscq30.ui.Sky
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OpenSCQ30Application : Application() {

    override fun onCreate() {
        super.onCreate()
        val pilot = getSharedPreferences("pilot", 0)
        val fresh = initializeDefaults(pilot, getSharedPreferences("preferences", 0))
        val language = pilot.getString("language", null)
        if (fresh && Build.VERSION.SDK_INT >= 33) {
            val manager = getSystemService(android.app.LocaleManager::class.java) ?: return
            if (manager.applicationLocales.isEmpty) {
                manager.applicationLocales = android.os.LocaleList.forLanguageTags(
                    initialLanguage(manager.systemLocales[0].language),
                )
            }
        } else if (Build.VERSION.SDK_INT < 33) {
            val tag = language ?: initialLanguage(resources.configuration.locales[0].language)
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(tag),
            )
        }
    }
}

internal fun initialLanguage(language: String) = if (language == "de") "de" else "en"

// Seed only an empty installation. Older backups and updates keep their implicit defaults.
internal fun initializeDefaults(pilot: SharedPreferences, preferences: SharedPreferences): Boolean {
    if (pilot.all.isNotEmpty() || preferences.all.isNotEmpty()) return false
    preferences.edit { putBoolean("backgroundConnect", true) }
    pilot.edit {
        putString("sky", Sky.Ember.name)
        putString("graphic", Artwork.Stars.name)
        putBoolean(LAB, true)
        putBoolean(LAB_CODEC, true)
        putBoolean("custom-output", true)
        putBoolean("permanent", true)
        // Leave show-demo absent until the first real device or an explicit user choice.
    }
    return true
}

// Android may start this process only to refresh a tile or deliver a boot broadcast.
// Load the native library on the first screen, widget or actual device session.
private var installedLocales: android.os.LocaleList? = null

@Synchronized
internal fun ensureNative(context: android.content.Context) {
    if (installedLocales == null) initializeI18n(context.resources.configuration.locales)
}

@Synchronized
internal fun initializeI18n(locales: android.os.LocaleList) {
    if (locales == installedLocales) return
    Native.initialize()
    val languageIdentifiers = (0..<locales.size()).map { i ->
        val locale = locales[i]
        LanguageIdentifier(
            language = locale.language,
            script = locale.script.ifEmpty { null },
            region = locale.country.ifEmpty { null },
            variants = if (locale.variant.isEmpty()) emptyList() else listOf(locale.variant),
        )
    }
    Native.initializeI18n(languageIdentifiers)
    installedLocales = locales
}
