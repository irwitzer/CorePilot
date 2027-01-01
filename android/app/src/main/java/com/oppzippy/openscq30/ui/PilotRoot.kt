@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.oppzippy.openscq30.features.preferences.prefersDarkTheme
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionScreen
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionViewModel
import com.oppzippy.openscq30.ui.deviceselection.androidName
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
    var adding by rememberSaveable { mutableStateOf(false) }
    var accent by remember { mutableStateOf(prefs.accent()) }
    val dark = prefersDarkTheme()
    val status by root.connectionStatusFlow.collectAsState()
    val manager by root.deviceSettingsManager.collectAsState()
    val paired by selection.pairedDevices.collectAsState()
    val connected = status as? ConnectionStatus.Connected
    val current = manager?.takeIf { connected?.deviceManager?.address == it.address }
    var detail by remember(current) { mutableStateOf<String?>(null) }
    var openPeers by remember(current) { mutableStateOf(false) }
    var hadConnection by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current!!

    val links = audioLinks()
    val reachable = audioLinks(includeCalls = true).orEmpty()
    val automatic by settings.autoConnect.collectAsState()
    var attempted by rememberSaveable { mutableStateOf<String?>(null) }
    val resumed by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(resumed) {
        if (resumed == androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                settings.archive.weekly()
                kotlinx.coroutines.delay(60_000)
            }
        }
    }
    val failedAddress by DeviceService.lastFailure.collectAsState()
    var manual by remember { mutableStateOf(false) }
    LaunchedEffect(links, paired, automatic, resumed, manual) {
        if (manual) return@LaunchedEffect
        if (!automatic) {
            attempted = null
            return@LaunchedEffect
        }
        if (links == null || resumed != androidx.lifecycle.Lifecycle.State.RESUMED) return@LaunchedEffect
        if (attempted !in links) attempted = null
        val candidates = paired.orEmpty().filter { !it.isDemo && it.macAddress.uppercase() in links }
        val target = candidates.singleOrNull() ?: candidates.find { it.macAddress == prefs.getString("last", null) }
        if (target != null && target.macAddress.uppercase() != attempted &&
            root.connectionStatusFlow.value == ConnectionStatus.Disconnected &&
            !DeviceService.isRunning.value
        ) {
            attempted = target.macAddress.uppercase()
            root.selectDevice(target.macAddress, settings.background || prefs.getBoolean("permanent", false))
        }
    }
    fun choose(device: PairedDevice) {
        if (!device.isDemo) {
            attempted = device.macAddress.uppercase()
            prefs.edit { putString("last", device.macAddress) }
        }
        if (tab != PilotTab.Sound) tab = PilotTab.Home
        if (device.macAddress !=
            current?.address
        ) {
            root.selectDevice(
                device.macAddress,
                settings.background || prefs.getBoolean("permanent", false),
                device.isDemo,
            )
        }
    }
    var selected by remember { mutableStateOf<PairedDevice?>(null) }
    val requestAudio = rememberAudioConnect(links, busy = { manual = it }) { address ->
        selected?.takeIf { it.macAddress.equals(address, true) }?.let(::choose)
    }
    var fallback by rememberSaveable { mutableStateOf<String?>(null) }
    fun select(device: PairedDevice) {
        if (!device.isDemo && failedAddress == device.macAddress && device.macAddress.uppercase() in reachable) {
            fallback = device.macAddress
            return
        }
        if (device.isDemo || device.macAddress.uppercase() in reachable) {
            choose(device)
        } else {
            selected = device
            requestAudio(device.macAddress)
        }
    }
    LaunchedEffect(paired) {
        if (!prefs.contains("show-demo") &&
            (paired.orEmpty().any { !it.isDemo } || !prefs.getStringSet("basic", null).isNullOrEmpty())
        ) {
            prefs.edit { putBoolean("show-demo", false) }
        }
    }
    val devices = paired.orEmpty().filter { !it.isDemo && it.macAddress.uppercase() in reachable }
    val basics = prefs.getStringSet("basic", null).orEmpty().filter { it.uppercase() in reachable }
    val available = devices.map { it.macAddress } + basics
    val cycleOrder = orderedDevices(available, prefs.getString("devices-order", null))
    var basicScreen by rememberSaveable { mutableStateOf<String?>(null) }
    fun carousel(address: String) = DeviceCarousel(cycleOrder, address) { target ->
        fallback = null
        val next = devices.find { it.macAddress == target }
        basicScreen = if (next == null) target else null
        if (next != null) select(next)
        if (target.uppercase() in links.orEmpty() && prefs.getBoolean("follow-output", true)) {
            scope.launch { requestOutput(activity, target) }
        }
    }
    fun disconnect() {
        attempted = current?.address?.uppercase()
        root.stopDeviceService()
    }
    LaunchedEffect(Unit) { selection.refreshPairedDevices() }
    LaunchedEffect(status) {
        if (connected != null) hadConnection = true
        if (status == ConnectionStatus.Disconnected && hadConnection) {
            tab = PilotTab.Home
            hadConnection = false
        }
    }
    LaunchedEffect(current) {
        val session = current ?: return@LaunchedEffect
        session.switching.collect { done ->
            if (done?.result == null) return@collect
            session.clearSwitch(done)
        }
    }
    LaunchedEffect(tab) { if (tab != PilotTab.Devices) adding = false }
    BackHandler(enabled = detail != null || tab != PilotTab.Home) {
        if (detail != null) detail = null else tab = PilotTab.Home
    }
    // Keep the registered model intact. Only the view falls back to Android audio.
    LaunchedEffect(failedAddress) {
        fallback = failedAddress?.takeIf { it == attempted && tab == PilotTab.Home }
    }
    PilotColors(dark, accent) {
        if (basicScreen != null || fallback != null) {
            androidx.compose.runtime.key(basicScreen, fallback) {
                basicScreen?.let { address ->
                    val alias = prefs.getString("basic-$address", null) ?: "Bluetooth"
                    androidx.compose.runtime.key(address) {
                        com.oppzippy.openscq30.ui.deviceselection.BasicDetails(
                            entry = com.oppzippy.openscq30.ui.deviceselection.AudioEntry(address, alias, alias, null),
                            live = address in reachable,
                            close = { basicScreen = null },
                            carousel = carousel(address),
                        )
                    }
                }
                paired.orEmpty().firstOrNull { !it.isDemo && it.macAddress == fallback }?.let { device ->
                    val address = device.macAddress
                    val model = translateDeviceModel(device.model)
                    val alias = androidName(address) ?: model
                    com.oppzippy.openscq30.ui.deviceselection.BasicDetails(
                        entry = com.oppzippy.openscq30.ui.deviceselection.AudioEntry(
                            address,
                            model,
                            alias,
                            device.model,
                        ),
                        live = address.uppercase() in reachable,
                        registered = true,
                        carousel = carousel(address),
                        close = { fallback = null },
                        retry = {
                            fallback = null
                            if (address.uppercase() in reachable) choose(device) else select(device)
                        },
                    )
                }
            }
        }
        if (basicScreen != null ||
            (fallback != null && paired.orEmpty().any { it.macAddress == fallback })
        ) {
            return@PilotColors
        }
        val guard = remember { ExitGuard() }
        CompositionLocalProvider(LocalContentColor provides ink, LocalExitGuard provides guard) {
            Column(Modifier.fillMaxSize().background(base)) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val page = detail
                    when {
                        page == "info" -> com.oppzippy.openscq30.ui.deviceselection.screens.AppInfoScreen {
                            detail = null
                        }

                        page == "app" -> Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { detail = null }) {
                                    Glyph("back")
                                    Text(tr("Zurück", "Back"))
                                }
                                Text(
                                    tr("App-Einstellungen", "App settings"),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                )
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
                            onDeviceSelected = ::select,
                            openAdd = adding,
                            onAddOpened = { adding = false },
                            viewModel = selection,
                            activeAddress = current?.address,
                            onActiveRemoved = ::disconnect,
                        )

                        tab == PilotTab.More -> Column(
                            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    tr("Mehr", "More"),
                                    Modifier.weight(1f),
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                androidx.compose.material3.IconButton(
                                    onClick = { detail = "app" },
                                    modifier = Modifier.semantics {
                                        contentDescription = tr("Einstellungen", "Settings")
                                    },
                                ) { Glyph("gear", mint) }
                                val version = com.oppzippy.openscq30.BuildConfig.VERSION_NAME.removeSuffix(".0")
                                Text(
                                    "OwlSwitch $version",
                                    Modifier.testTag("app-version"),
                                    color = mint,
                                    fontSize = 14.sp,
                                )
                            }
                            Block {
                                Text(tr("Startansicht", "Start screen"), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Strip(startTabs.map { it.title }, startTabs.indexOf(start)) { n ->
                                    start = startTabs[n]
                                    prefs.edit { putString("start", start.name) }
                                }
                                Text(
                                    tr("Gilt ab dem nächsten App-Start.", "Applies the next time you open the app."),
                                    fontSize = 13.sp,
                                    color = dim,
                                )
                            }
                            if (current != null) {
                                val categories by current.categoryIdsFlow.collectAsState(emptyList())
                                DashboardEditor(current, categories)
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
                                        ActionRow("power", tr("Energie & Verhalten", "Power & behavior")) {
                                            detail =
                                                "miscellaneous"
                                        }
                                    }
                                    if ("buttonConfiguration" in
                                        categories
                                    ) {
                                        ActionRow("tap", tr("Tastenbelegung", "Button controls")) {
                                            detail =
                                                "buttonConfiguration"
                                        }
                                    }
                                    ActionRow("star", tr("Schnellprofile", "Quick presets")) { detail = "profiles" }
                                    ActionRow("bell", tr("Benachrichtigung", "Notification")) {
                                        detail = "app"
                                    }
                                    categories.filterNot {
                                        it in setOf(
                                            "dualConnections",
                                            "miscellaneous",
                                            "buttonConfiguration",
                                            "equalizerImportExport",
                                            "equalizer",
                                            "soundModes",
                                        )
                                    }.distinct().forEach { id ->
                                        val label = if (id ==
                                            "deviceInformation"
                                        ) {
                                            tr("Akku & Gerät", "Battery & device")
                                        } else {
                                            com.oppzippy.openscq30.lib.bindings.translateCategoryId(id)
                                        }
                                        ActionRow("info", label) { detail = id }
                                    }
                                }
                            }
                            Block {
                                LanguagePicker()
                                Appearance(dark, accent) {
                                    accent = it
                                    prefs.edit { putString("accent", it.name) }
                                }
                                PilotToggle(tr("Dunkles Design", "Dark mode"), dark) {
                                    settings.setTheme(if (it) ThemeType.Dark else ThemeType.Light)
                                }
                                ActionRow("gear", tr("App-Einstellungen", "App settings")) { detail = "app" }
                            }
                            Block {
                                ActionRow("info", tr("Info, Lizenzen & Danksagung", "About, licenses & credits")) {
                                    detail = "info"
                                }
                            }
                        }

                        status is ConnectionStatus.Connecting || (connected != null && current == null) -> Loading()

                        current != null -> key(current, tab) {
                            if (tab == PilotTab.Sound) {
                                PilotSound(current) { detail = it }
                            } else {
                                Dashboard(
                                    manager = current,
                                    demo = paired.orEmpty().any {
                                        it.macAddress == current.address && it.isDemo
                                    },
                                    callsOnly =
                                        current.address.uppercase() in reachable &&
                                            current.address.uppercase() !in links.orEmpty(),
                                    carousel = carousel(current.address),
                                    audioLinked = links?.contains(current.address.uppercase()),
                                    showPeers = openPeers,
                                    onPeersOpened = { openPeers = false },
                                    onDevices = { tab = PilotTab.Devices },
                                    onOpen = { detail = it },
                                    disconnect = ::disconnect,
                                )
                            }
                        }

                        else -> DisconnectedHome(
                            devices = paired,
                            audio = links.orEmpty(),
                            failed = failedAddress,
                            sound = tab == PilotTab.Sound,
                            connect = ::select,
                            add = {
                                adding = true
                                tab = PilotTab.Devices
                            },
                            demo = {
                                scope.launch {
                                    val model = "SoundcoreA3968"
                                    val existing = paired?.find { it.isDemo && it.model == model }
                                    if (existing != null) {
                                        choose(existing)
                                    } else {
                                        val descriptor = selection.listDevices(
                                            model,
                                            true,
                                        ).firstOrNull() ?: return@launch
                                        val device = PairedDevice(descriptor.macAddress, model, true)
                                        selection.pair(activity, device) { choose(device) }
                                    }
                                }
                            },
                        )
                    }
                }
                TabBar(tab) { next ->
                    val leave: () -> Unit = {
                        adding = false
                        detail = null
                        tab = next
                    }
                    guard.intercept?.invoke(leave) ?: leave()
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
internal fun DeviceDetails(
    manager: DeviceSettingsManager,
    status: ConnectionStatus.Connected,
    page: String,
    back: () -> Unit,
) {
    val initial = when (page) {
        "all" -> null
        "profiles" -> Screen.QuickPresets
        else -> Screen.SettingsCategory(page)
    }
    with(manager) {
        DeviceSettingsScreen(
            connectionStatus = status, onBack = back, initial = initial,
            setSettingValues = ::setSettingValues, allSettingsFlow = allSettingsFlow,
            categoryIdsFlow = categoryIdsFlow, getSettingsInCategoryFlow = ::getSettingsInCategoryFlow,
            quickPresetSlotsFlow = quickPresetSlots, onQuickPresetSlotChange = ::setQuickPresetSlot,
            quickPresetsFlow = quickPresetsFlow, activateQuickPreset = ::activateQuickPreset,
            saveQuickPreset = ::saveQuickPreset, deleteQuickPreset = ::deleteQuickPreset,
            featuredSettingSlotsFlow = featuredSettingSlots,
            onFeaturedSettingSlotChange = ::setFeaturedSettingSlot,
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

internal class ExitGuard {
    var intercept: ((() -> Unit) -> Unit)? = null
}

internal val LocalExitGuard = androidx.compose.runtime.staticCompositionLocalOf<ExitGuard?> { null }
