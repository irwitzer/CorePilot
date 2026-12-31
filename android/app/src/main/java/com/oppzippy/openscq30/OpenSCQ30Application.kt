package com.oppzippy.openscq30

import android.app.Application
import android.content.Intent
import com.oppzippy.openscq30.features.autoconnect.AutoConnectService
import com.oppzippy.openscq30.features.preferences.Preferences
import com.oppzippy.openscq30.lib.bindings.LanguageIdentifier
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class OpenSCQ30Application : Application() {

    @Inject
    lateinit var preferences: Preferences

    init {
        Native.initialize()
    }

    override fun onCreate() {
        super.onCreate()
        val language = getSharedPreferences("pilot", 0).getString("language", null)
        if (language != null && android.os.Build.VERSION.SDK_INT < 33) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(language),
            )
        }
        initializeI18n(resources.configuration.locales)
        if (preferences.backgroundAutoConnect) {
            startService(Intent(this, AutoConnectService::class.java))
        }
    }
}

internal fun initializeI18n(locales: android.os.LocaleList) {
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
}
