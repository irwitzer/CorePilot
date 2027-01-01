package com.oppzippy.openscq30

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.ui.Accent
import com.oppzippy.openscq30.ui.Artwork
import com.oppzippy.openscq30.ui.OutputItem
import com.oppzippy.openscq30.ui.OutputPanel
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.Sky
import com.oppzippy.openscq30.ui.artwork
import com.oppzippy.openscq30.ui.tr
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

// Render-only tests can run on a phone without granting any nearby-device permissions.
open class IsolatedUiTest {
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<TestActivity>()
}

@HiltAndroidTest
class VisualScenariosTest : IsolatedUiTest() {
    @Test
    fun renderEveryHeaderBackgroundInBothThemes() {
        composeRule.setContent {
            Column(Modifier.safeDrawingPadding()) {
                for (dark in listOf(true, false)) {
                    for (sky in Sky.entries) {
                        Row {
                            for (style in Artwork.entries) {
                                Box(
                                    Modifier.weight(1f).height(42.dp).clipToBounds()
                                        .background(sky.gradient(dark)).artwork(style, dark, sky),
                                )
                            }
                        }
                    }
                }
            }
        }
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        if (InstrumentationRegistry.getArguments().getString("preview") == "true") {
            composeRule.activity.openFileOutput("backgrounds.png", 0).use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        check(bitmap.width > 0 && bitmap.height > 0)
    }

    @Test
    fun narrowOutputPanelKeepsLastTargetAndSystemActionReachable() {
        val original = Locale.getDefault()
        val german = mutableStateOf(false)
        val clicks = mutableListOf<String>()
        val devices = (1..10).map {
            OutputItem("id$it", "Soundcore Sport X20 · Arbeitsplatz und Wohnzimmer Nummer $it", "bt")
        }
        try {
            Locale.setDefault(Locale.ENGLISH)
            composeRule.setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, 1.4f)) {
                    androidx.compose.runtime.key(german.value) {
                        PilotColors(german.value, Accent.Amber) {
                            Box(Modifier.safeDrawingPadding().width(320.dp).height(530.dp)) {
                                OutputPanel(devices, "id1", devices.map { it.id }.toSet(), null, null, {
                                    clicks.add("system")
                                }) { clicks.add(it) }
                            }
                        }
                    }
                }
            }
            repeat(2) {
                composeRule.onNodeWithText(devices.last().name).performScrollTo().assertIsDisplayed().performClick()
                composeRule.onNodeWithText(
                    tr("In Android öffnen", "Open in Android"),
                ).assertIsDisplayed().performClick()
                composeRule.runOnIdle {
                    Locale.setDefault(Locale.GERMAN)
                    german.value = true
                }
            }
            assertEquals(listOf("id10", "system", "id10", "system"), clicks)
        } finally {
            Locale.setDefault(original)
        }
    }
}
