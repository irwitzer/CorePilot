package com.oppzippy.openscq30.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.LanguagePicker
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.Strip
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.startTab
import com.oppzippy.openscq30.ui.startTabs
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.theme.ThemeType
import com.oppzippy.openscq30.ui.tr

@Composable
fun Settings(viewModel: SettingsViewModel = hiltViewModel(), archiveOpen: Boolean = false) {
    val settingsScroll = rememberScrollState()
    if (archiveOpen) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { ArchivePanel(viewModel.archive) }
        return
    }
    val autoConnect by viewModel.autoConnect.collectAsState()
    Settings(
        scroll = settingsScroll,
        autoConnect = autoConnect,
        background = viewModel.background,
        changeBackground = viewModel::setBackground,
        onAutoConnectChange = { viewModel.setAutoConnect(it) },
        onCopyLogs = { viewModel.copyLogs() },
        onCopyLogsUnfiltered = { viewModel.copyLogsUnfiltered() },
    )
}

@Composable
private fun Settings(
    scroll: androidx.compose.foundation.ScrollState = rememberScrollState(),
    autoConnect: Boolean,
    background: Boolean = false,
    changeBackground: (Boolean) -> Unit = {},
    onAutoConnectChange: (Boolean) -> Unit,
    onCopyLogs: () -> Unit,
    onCopyLogsUnfiltered: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = pilotPreferences()
    var permanent by remember { mutableStateOf(prefs.getBoolean("permanent", false)) }
    var bg by remember(background) { mutableStateOf(background) }
    fun updateService(show: Boolean) {
        if (DeviceService.isRunning.value) {
            context.startService(Intent(context, DeviceService::class.java).putExtra(DeviceService.PERSISTENT, show))
        }
    }
    Column(
        Modifier
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        var start by remember { mutableStateOf(startTab(prefs.getString("start", null))) }
        var demo by remember { mutableStateOf(prefs.getBoolean("show-demo", true)) }
        Block {
            Text(tr("Startansicht", "Start screen"), fontWeight = FontWeight.Bold)
            Strip(startTabs.map { it.title }, startTabs.indexOf(start)) {
                start = startTabs[it]
                prefs.edit { putString("start", start.name) }
            }
            Text(
                tr("Gilt ab dem nächsten App-Start.", "Applies the next time you open the app."),
                color = dim,
                fontSize = 13.sp,
            )
            LanguagePicker()
            PilotToggle(tr("Demo-Gerät anzeigen", "Show demo device"), demo) {
                demo = it
                prefs.edit { putBoolean("show-demo", it) }
            }
        }
        Block {
            Text(tr("Verbindung", "Connection"), fontWeight = FontWeight.Bold)
            PilotToggle(tr("Automatisch verbinden", "Auto-connect"), autoConnect) {
                onAutoConnectChange(it)
                if (!it) {
                    bg = false
                    updateService(permanent)
                }
            }
            if (autoConnect) {
                val enabled = androidx.compose.runtime.remember(background) {
                    androidx.compose.runtime.mutableStateOf(background)
                }
                PilotToggle(tr("Auch im Hintergrund verbinden", "Connect in background"), enabled.value) {
                    enabled.value = it
                    bg = it
                    changeBackground(it)
                    updateService(permanent || it)
                }
            }
            Text(
                tr(
                    "Öffnet die Steuerung für gespeicherte Geräte mit Bluetooth-Audio.",
                    "Opens controls for saved devices connected via Bluetooth audio.",
                ),
                color = dim,
            )
        }
        Block {
            var boot by remember { mutableStateOf(prefs.getBoolean("boot", false)) }
            PilotToggle(tr("Beim Gerätestart verbinden", "Connect after restart"), boot) {
                boot = it
                prefs.edit().putBoolean("boot", it).apply()
            }
            Text(
                if (bg) {
                    tr(
                        "Startet die Hintergrundverbindung nach einem Neustart.",
                        "Starts background connections after reboot.",
                    )
                } else {
                    tr("Erfordert „Auch im Hintergrund verbinden“.", "Requires Connect in background.")
                },
                color = dim,
            )
        }
        ControlReleaseSetting()
        QuickSettings(bg, permanent) {
            permanent = it
            updateService(it || bg)
        }
        Block {
            Text(tr("Diagnose", "Diagnostics"), fontWeight = FontWeight.Bold)
            ActionRow("list", tr("App-Protokoll kopieren", "Copy app log"), go = onCopyLogs)
            ActionRow("info", tr("Ungefilterte Logs kopieren", "Copy unfiltered logs"), go = onCopyLogsUnfiltered)
            Text(
                tr(
                    "Ungefilterte Protokolle können Gerätenamen und Bluetooth-Adressen enthalten.",
                    "Unfiltered logs may include device names and Bluetooth addresses.",
                ),
                color = dim,
            )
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
            onCopyLogsUnfiltered = {},
            onCopyLogs = {},
        )
    }
}
