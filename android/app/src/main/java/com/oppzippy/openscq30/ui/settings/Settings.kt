package com.oppzippy.openscq30.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.FeedbackSettings
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.Strip
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.theme.ThemeType

@Composable
fun Settings(viewModel: SettingsViewModel = hiltViewModel()) {
    val autoConnect by viewModel.autoConnect.collectAsState()
    val theme by viewModel.theme.collectAsState()
    val dynamicColorEnabled by viewModel.dynamicColorEnabled.collectAsState()
    Settings(
        autoConnect = autoConnect,
        onAutoConnectChange = { viewModel.setAutoConnect(it) },
        theme = theme,
        onThemeChange = { viewModel.setTheme(it) },
        dynamicColorEnabled = dynamicColorEnabled,
        onDynamicColorChange = { viewModel.setDynamicColor(it) },
        onCopyLogs = { viewModel.copyLogs() },
        onCopyLogsUnfiltered = { viewModel.copyLogsUnfiltered() },
    )
}

@Composable
private fun Settings(
    autoConnect: Boolean,
    onAutoConnectChange: (Boolean) -> Unit,
    theme: ThemeType?,
    onThemeChange: (ThemeType?) -> Unit,
    dynamicColorEnabled: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    onCopyLogs: () -> Unit,
    onCopyLogsUnfiltered: () -> Unit,
) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Block {
            Text("Verbindung", fontWeight = FontWeight.Bold)
            PilotToggle("Automatisch verbinden", autoConnect, onAutoConnectChange)
            FeedbackSettings()
        }
        Block {
            Text("Darstellung", fontWeight = FontWeight.Bold)
            val themes = listOf(null, ThemeType.Light, ThemeType.Dark)
            Strip(listOf("System", "Hell", "Dunkel"), themes.indexOf(theme)) { onThemeChange(themes[it]) }
            if (Build.VERSION.SDK_INT >=
                31
            ) {
                PilotToggle("Systemfarben in Detailansichten", dynamicColorEnabled, onDynamicColorChange)
            }
        }
        Block {
            Text("Diagnose", fontWeight = FontWeight.Bold)
            ActionRow("list", "App-Protokoll kopieren", go = onCopyLogs)
            ActionRow("info", "Ungefilterte Logs kopieren", go = onCopyLogsUnfiltered)
            Text("Ungefilterte Protokolle können Gerätenamen und Bluetooth-Adressen enthalten.", color = dim)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewSettings() {
    OpenSCQ30Theme {
        Settings(
            autoConnect = false,
            onAutoConnectChange = {},
            theme = null,
            onThemeChange = {},
            dynamicColorEnabled = true,
            onDynamicColorChange = {},
            onCopyLogsUnfiltered = {},
            onCopyLogs = {},
        )
    }
}
