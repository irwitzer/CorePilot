package com.oppzippy.openscq30

import android.app.Application
import com.oppzippy.openscq30.lib.bindings.LanguageIdentifier
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class OpenSCQ30Application : Application() {

    override fun onCreate() {
        super.onCreate()
        val language = getSharedPreferences("pilot", 0).getString("language", null)
        if (language != null && android.os.Build.VERSION.SDK_INT < 33) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(language),
            )
        }
    }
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
