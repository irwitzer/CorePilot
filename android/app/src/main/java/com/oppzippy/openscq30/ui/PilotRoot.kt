@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.preferences.prefersDarkTheme
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionScreen
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionViewModel
import com.oppzippy.openscq30.ui.devicesettings.DeviceSettingsScreen
import com.oppzippy.openscq30.ui.devicesettings.Screen
import com.oppzippy.openscq30.ui.settings.Settings
import com.oppzippy.openscq30.ui.settings.SettingsViewModel
import com.oppzippy.openscq30.ui.theme.ThemeType
import com.oppzippy.openscq30.ui.utils.Loading
import kotlinx.coroutines.launch

@Composable
internal fun pilotPreferences() = LocalContext.current.getSharedPreferences("pilot", 0)

@Composable
internal fun PilotRoot(
    root: OpenSCQ30RootViewModel,
    selection: DeviceSelectionViewModel = hiltViewModel(),
    settings: SettingsViewModel = hiltViewModel(),
) {
    val prefs = pilotPreferences()
    var start by remember { mutableStateOf(startTab(prefs.getString("start", null))) }
    // Restore active navigation on rotation. Changing the default must not jump out of Settings.
    var tab by rememberSaveable { mutableStateOf(start) }
    var violet by remember { mutableStateOf(prefs.getBoolean("violet", false)) }
    val dark = prefersDarkTheme()
    val status by root.connectionStatusFlow.collectAsState()
    val manager by root.deviceSettingsManager.collectAsState()
    val paired by selection.pairedDevices.collectAsState()
    val connected = status as? ConnectionStatus.Connected
    val current = manager?.takeIf { connected?.deviceManager?.address == it.address }
    var detail by remember(current) { mutableStateOf<String?>(null) }
    var openPeers by remember(current) { mutableStateOf(false) }
    var firstLaunch by rememberSaveable { mutableStateOf(true) }
    var hadConnection by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current!!
    val snack = remember { SnackbarHostState() }

    fun choose(device: PairedDevice) {
        firstLaunch = false
        prefs.edit {
            putString("last", device.macAddress)
            if (device.isDemo) putString("demo", device.macAddress) else remove("demo")
        }
        if (tab != PilotTab.Sound) tab = PilotTab.Home
        if (device.macAddress != current?.address) root.selectDevice(device.macAddress)
    }
    fun disconnect() {
        prefs.edit { remove("demo") }
        root.stopDeviceService()
    }
    LaunchedEffect(Unit) { selection.refreshPairedDevices() }
    LaunchedEffect(paired) {
        if (paired == null || !firstLaunch) return@LaunchedEffect
        firstLaunch = false
        // Resume only a previously chosen simulated device. Never initiate a physical pairing here.
        val demo = prefs.getString("demo", null)
        val saved = paired?.firstOrNull { it.isDemo && it.macAddress == demo }
        if (saved != null && tab != PilotTab.Devices && status == ConnectionStatus.Disconnected) {
            root.selectDevice(
                saved.macAddress,
            )
        }
    }
    LaunchedEffect(status) {
        if (connected != null) hadConnection = true
        if (status == ConnectionStatus.Disconnected && hadConnection) {
            tab = PilotTab.Devices
            hadConnection = false
        }
    }
    LaunchedEffect(current) {
        val session = current ?: return@LaunchedEffect
        session.switching.collect { done ->
            if (done?.result == null) return@collect
            session.clearSwitch(done)
            launch {
                val success = done.result == true
                snack.currentSnackbarData?.dismiss()
                val notify = prefs.getBoolean(if (success) "success" else "tones", !success)
                if (notify) launch { playHint(activity.applicationContext, session.address, success) }
                if (success) {
                    val result = snack.showSnackbar(
                        "Verbindung bestätigt",
                        if (done.previous != null) {
                            "Rückgängig"
                        } else {
                            null
                        },
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed && done.previous != null) {
                        session.switchTo(done.previous, done.keep, done.target, prefs.getBoolean("recover", true))
                    }
                } else {
                    snack.showSnackbar(
                        if (done.restored) {
                            "Wechsel fehlgeschlagen · Voriges Gerät verbunden"
                        } else {
                            "Wechsel nicht bestätigt"
                        },
                    )
                }
            }
        }
    }
    BackHandler(enabled = detail != null || tab != PilotTab.Home) {
        if (detail != null) detail = null else tab = PilotTab.Home
    }
    PilotColors(dark, violet) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            Column(Modifier.fillMaxSize().background(base)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val page = detail
                    when {
                        page == "app" -> Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { detail = null }) {
                                    Glyph("back")
                                    Text("Zurück")
                                }
                                Text("App-Einstellungen", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Settings()
                        }

                        page != null && current != null && connected != null -> key(current, page) {
                            val preview = current.model == "SoundcoreA3968" &&
                                paired.orEmpty().any { it.macAddress == current.address && it.isDemo }
                            CompositionLocalProvider(LocalDemoX20 provides preview) {
                                DeviceDetails(current, connected, page) { detail = null }
                            }
                        }

                        tab == PilotTab.Devices -> DeviceSelectionScreen(
                            onDeviceSelected = ::choose,
                            viewModel = selection,
                            activeAddress = current?.address,
                            onActiveRemoved = ::disconnect,
                        )

                        tab == PilotTab.More -> Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Mehr", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            Block {
                                Text("Startansicht", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Strip(startTabs.map { it.title }, startTabs.indexOf(start)) { n ->
                                    start = startTabs[n]
                                    prefs.edit { putString("start", start.name) }
                                }
                                Text("Gilt ab dem nächsten App-Start.", fontSize = 13.sp, color = dim)
                            }
                            if (current != null) {
                                val categories by current.categoryIdsFlow.collectAsState(emptyList())
                                Block {
                                    if ("dualConnections" in
                                        categories
                                    ) {
                                        ActionRow("bt", "Multipoint") {
                                            openPeers = true
                                            tab = PilotTab.Home
                                        }
                                    }
                                    if ("miscellaneous" in
                                        categories
                                    ) {
                                        ActionRow("power", "Energie & Verhalten") { detail = "miscellaneous" }
                                    }
                                    if ("buttonConfiguration" in
                                        categories
                                    ) {
                                        ActionRow("tap", "Tastenbelegung") { detail = "buttonConfiguration" }
                                    }
                                    ActionRow("star", "Schnellprofile") { detail = "profiles" }
                                    ActionRow("bell", "Benachrichtigung") { detail = "notification" }
                                    if ("equalizerImportExport" in
                                        categories
                                    ) {
                                        ActionRow("transfer", "Equalizer-Profile") {
                                            detail =
                                                "equalizerImportExport"
                                        }
                                    }
                                    ActionRow("list", "Gerätefunktionen") { detail = "all" }
                                }
                            }
                            Block {
                                PilotToggle("Dunkles Design", dark) {
                                    settings.setTheme(if (it) ThemeType.Dark else ThemeType.Light)
                                }
                                PilotToggle("Violetter Akzent", violet) {
                                    violet = it
                                    prefs.edit { putBoolean("violet", it) }
                                }
                                ActionRow("gear", "App-Einstellungen") { detail = "app" }
                            }
                            if (current != null) TextButton(onClick = ::disconnect) { Text("Steuerverbindung trennen") }
                        }

                        status is ConnectionStatus.Connecting || (connected != null && current == null) -> Loading()

                        current != null -> key(current, tab) {
                            if (tab == PilotTab.Sound) {
                                PilotSound(current) { detail = it }
                            } else {
                                Dashboard(
                                    current,
                                    paired.orEmpty().any {
                                        it.macAddress == current.address && it.isDemo
                                    },
                                    showPeers = openPeers,
                                    onPeersOpened = { openPeers = false },
                                    onDevices = { tab = PilotTab.Devices },
                                    onOpen = {
                                        if (it ==
                                            "sound"
                                        ) {
                                            tab = PilotTab.Sound
                                        } else {
                                            detail = it
                                        }
                                    },
                                    disconnect = ::disconnect,
                                )
                            }
                        }

                        else -> Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(15.dp),
                        ) {
                            Text(
                                if (tab ==
                                    PilotTab.Home
                                ) {
                                    "Übersicht"
                                } else {
                                    "Klang"
                                },
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            val recent = paired?.find { it.macAddress == prefs.getString("last", null) }
                            Box(Modifier.fillMaxWidth().height(162.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.size(
                                        122.dp,
                                    ).background(
                                        androidx.compose.ui.graphics.Color(0xff061530),
                                        RoundedCornerShape(38.dp),
                                    ),
                                ) {
                                    Image(painterResource(R.drawable.pilot_wave), null, Modifier.fillMaxSize())
                                }
                            }
                            Block {
                                Text(
                                    if (tab ==
                                        PilotTab.Sound
                                    ) {
                                        "Für die Klangeinstellungen ein Gerät verbinden."
                                    } else {
                                        "Verbinde deine Kopfhörer oder deinen Lautsprecher mit CorePilot."
                                    },
                                )
                                if (recent !=
                                    null
                                ) {
                                    ActionRow("phones", translateDeviceModel(recent.model), "Verbinden") {
                                        choose(recent)
                                    }
                                }
                                ActionRow(
                                    "devices",
                                    if (paired.isNullOrEmpty()) "Gerät hinzufügen" else "Meine Geräte",
                                ) {
                                    tab =
                                        PilotTab.Devices
                                }
                                if (paired != null) {
                                    ActionRow("bt", "Sport X20 ausprobieren", "Demo") {
                                        scope.launch {
                                            val model = "SoundcoreA3968"
                                            val existing = paired?.find { it.isDemo && it.model == model }
                                            if (existing != null) {
                                                choose(existing)
                                            } else {
                                                val descriptor =
                                                    selection.listDevices(model, true).firstOrNull() ?: return@launch
                                                val device = PairedDevice(descriptor.macAddress, model, true)
                                                selection.pair(activity, device) { choose(device) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SnackbarHost(snack, Modifier.align(Alignment.BottomCenter))
                }
                TabBar(tab) {
                    firstLaunch = false
                    detail = null
                    tab = it
                }
            }
        }
    }
}

@Composable
internal fun PilotToggle(label: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Switch(checked = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun DeviceDetails(
    manager: DeviceSettingsManager,
    status: ConnectionStatus.Connected,
    page: String,
    back: () -> Unit,
) {
    val initial = when (page) {
        "all" -> null
        "profiles" -> Screen.QuickPresets
        "notification" -> Screen.StatusNotification
        else -> Screen.SettingsCategory(page)
    }
    with(manager) {
        DeviceSettingsScreen(
            connectionStatus = status, onBack = back, initial = initial,
            setSettingValues = ::setSettingValues, allSettingsFlow = allSettingsFlow,
            categoryIdsFlow = categoryIdsFlow, getSettingsInCategoryFlow = ::getSettingsInCategoryFlow,
            quickPresetSlotsFlow = quickPresetSlots, onQuickPresetSlotChange = ::setQuickPresetSlot,
            quickPresetsFlow = quickPresetsFlow, activateQuickPreset = ::activateQuickPreset,
            createQuickPreset = ::createQuickPreset, deleteQuickPreset = ::deleteQuickPreset,
            toggleQuickPresetSetting = ::toggleQuickPresetSetting, featuredSettingSlotsFlow = featuredSettingSlots,
            onFeaturedSettingSlotChange = ::setFeaturedSettingSlot,
            onQuickPresetLoadCurrentSettings = ::createQuickPreset,
            legacyEqualizerProfilesFlow = legacyEqualizerProfilesFlow,
            onMigrateLegacyEqualizerProfile = ::migrateLegacyEqualizerProfile,
        )
    }
}

internal val LocalDemoX20 = androidx.compose.runtime.compositionLocalOf { false }

internal fun batteryPercent(key: String, raw: String?, demo: Boolean): Int? {
    if (demo) {
        when (key) {
            "batteryLevelLeft" -> return 95
            "batteryLevelRight" -> return 90
            "caseBatteryLevel" -> return 75
        }
    }
    val parts = raw?.split("/") ?: return null
    val level = parts.first().toIntOrNull() ?: return null
    val maximum = parts.getOrNull(1)?.toIntOrNull() ?: return null
    return if (maximum > 0 && level in 0..maximum) (level.toLong() * 100 / maximum).toInt() else null
}
