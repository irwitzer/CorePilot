package com.oppzippy.openscq30

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.DisconnectedHome
import com.oppzippy.openscq30.ui.PilotColors
import com.oppzippy.openscq30.ui.PilotTab
import com.oppzippy.openscq30.ui.TabBar
import com.oppzippy.openscq30.ui.ink
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Assert.assertEquals
import org.junit.Test

@HiltAndroidTest
class DisconnectedHomeTest : EmptyActivityTestBase() {
    @Test fun savedDevicesConnectIndependently() {
        val x20 = PairedDevice("test-1", "SoundcoreA3968", false)
        val speaker = PairedDevice("test-2", "SoundcoreA3116", false)
        val demo = PairedDevice("test-3", "SoundcoreA3028", true)
        val selected = mutableListOf<PairedDevice>()
        composeRule.setContent {
            PilotColors(false, com.oppzippy.openscq30.ui.Accent.Petrol) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    Column(Modifier.safeDrawingPadding()) {
                        Box(Modifier.weight(1f)) {
                            DisconnectedHome(listOf(x20, speaker, demo), false, { selected.add(it) }, {}, {})
                        }
                        TabBar(PilotTab.Home) {}
                    }
                }
            }
        }
        if (InstrumentationRegistry.getArguments().getString("preview") == "true") {
            val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
            composeRule.activity.openFileOutput("saved.png", 0).use {
                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        composeRule.onNodeWithText("Sport X20").performClick()
        composeRule.onNodeWithText("Motion+").performClick()
        assertEquals(listOf(x20, speaker), selected)
    }
}
