package com.oppzippy.openscq30

import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.ui.Artwork
import com.oppzippy.openscq30.ui.LAB
import com.oppzippy.openscq30.ui.LAB_CODEC
import com.oppzippy.openscq30.ui.LAB_LEARN
import com.oppzippy.openscq30.ui.LAB_PEERS
import com.oppzippy.openscq30.ui.LAB_PRESETS
import com.oppzippy.openscq30.ui.Sky
import com.oppzippy.openscq30.ui.experiment
import com.oppzippy.openscq30.ui.graphic
import com.oppzippy.openscq30.ui.option
import org.junit.Test

class InitialSettingsTest {
    @Test
    fun freshInstallAndLabSwitches() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val pilot = app.getSharedPreferences("test-initial-pilot", 0)
        val prefs = app.getSharedPreferences("test-initial-preferences", 0)
        try {
            check(initializeDefaults(pilot, prefs))
            check(!pilot.contains("show-demo"))
            check(pilot.option("sky", Sky.Ocean) == Sky.Ember && pilot.graphic() == Artwork.Stars)
            check(pilot.getBoolean("custom-output", false) && pilot.getBoolean("permanent", false))
            check(prefs.getBoolean("backgroundConnect", false))
            check(pilot.experiment(LAB_CODEC))
            check(!pilot.experiment(LAB_LEARN) && !pilot.experiment(LAB_PEERS))
            check(!pilot.experiment(LAB_PRESETS))
            pilot.edit().putBoolean(LAB_PRESETS, true).apply()
            check(pilot.experiment(LAB_PRESETS))
            pilot.edit().putBoolean(LAB, false).putBoolean("custom-output", false).apply()
            check(!initializeDefaults(pilot, prefs))
            check(!pilot.experiment(LAB_PRESETS) && !pilot.getBoolean("custom-output", true))
            check(initialLanguage("de") == "de" && initialLanguage("fr") == "en" && initialLanguage("en") == "en")
        } finally {
            pilot.edit().clear().commit()
            prefs.edit().clear().commit()
        }
    }
}
