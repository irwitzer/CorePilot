package com.oppzippy.openscq30.ui.devicesettings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.devicesettings.Screen
import com.oppzippy.openscq30.ui.devicesettings.ScreenInfo
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme

@Composable
fun CategorySelectionScreen(screens: List<ScreenInfo>, onNavigation: (Screen) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        items(screens) { screenInfo ->
            val route = screenInfo.baseRoute
            val icon = when (route) {
                Screen.QuickPresets -> "star"

                Screen.StatusNotification -> "bell"

                is Screen.SettingsCategory -> when (route.categoryId) {
                    "deviceInformation" -> "info"
                    "miscellaneous" -> "power"
                    "buttonConfiguration" -> "tap"
                    "soundModes" -> "anc"
                    "equalizer" -> "tune"
                    else -> "sound"
                }

                else -> "transfer"
            }
            Block { ActionRow(icon, screenInfo.name.translated()) { onNavigation(route) } }
        }
    }
}

@Preview
@Composable
private fun PreviewCategorySelectionScreen() {
    OpenSCQ30Theme(dynamicColor = false) {
        CategorySelectionScreen(
            screens = listOf(
                Screen.SettingsCategory("general").screenInfo(),
                Screen.SettingsCategory("equalizer").screenInfo(),
                Screen.SettingsCategory("buttonConfiguration").screenInfo(),
                Screen.QuickPresets.screenInfo,
            ),
            onNavigation = {},
        )
    }
}
