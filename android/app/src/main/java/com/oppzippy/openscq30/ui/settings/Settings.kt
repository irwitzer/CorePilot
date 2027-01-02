package com.oppzippy.openscq30.ui.settings

import android.content.Intent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.PilotToggle
import com.oppzippy.openscq30.ui.Strip
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.theme.ThemeType
import com.oppzippy.openscq30.ui.tr

@Composable
fun Settings(
    viewModel: SettingsViewModel = hiltViewModel(),
    archiveOpen: Boolean = false,
    openArchive: () -> Unit = {},
) {
    val settingsScroll = rememberScrollState()
    if (archiveOpen) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { ArchivePanel(viewModel.archive) }
        return
    }
    val autoConnect by viewModel.autoConnect.collectAsState()
    val theme by viewModel.theme.collectAsState()
    val dynamicColorEnabled by viewModel.dynamicColorEnabled.collectAsState()
    Settings(
        openArchive = openArchive,
        scroll = settingsScroll,
        autoConnect = autoConnect,
        background = viewModel.background,
        changeBackground = viewModel::setBackground,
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
    openArchive: () -> Unit = {},
    scroll: androidx.compose.foundation.ScrollState = rememberScrollState(),
    autoConnect: Boolean,
    background: Boolean = false,
    changeBackground: (Boolean) -> Unit = {},
    onAutoConnectChange: (Boolean) -> Unit,
    theme: ThemeType?,
    onThemeChange: (ThemeType?) -> Unit,
    dynamicColorEnabled: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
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
            Text(tr("Darstellung", "Appearance"), fontWeight = FontWeight.Bold)
            var showDemo by remember { mutableStateOf(prefs.getBoolean("show-demo", true)) }
            PilotToggle(tr("Demo-Gerät anzeigen", "Show demo device"), showDemo) {
                showDemo = it
                prefs.edit().putBoolean("show-demo", it).apply()
            }
            val themes = listOf(null, ThemeType.Light, ThemeType.Dark)
            Strip(listOf("System", tr("Hell", "Light"), tr("Dunkel", "Dark")), themes.indexOf(theme)) {
                onThemeChange(themes[it])
            }
            if (Build.VERSION.SDK_INT >=
                31
            ) {
                PilotToggle(
                    tr("Systemfarben in Detailansichten", "System colors in detail views"),
                    dynamicColorEnabled,
                    onDynamicColorChange,
                )
            }
        }
        Block {
            ActionRow("save", tr("Sicherung & Wiederherstellung", "Backup & restore"), go = openArchive)
            Text(tr("Lokal und Google Drive", "Local and Google Drive"), color = dim)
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
            theme = null,
            onThemeChange = {},
            dynamicColorEnabled = true,
            onDynamicColorChange = {},
            onCopyLogsUnfiltered = {},
            onCopyLogs = {},
        )
    }
}
