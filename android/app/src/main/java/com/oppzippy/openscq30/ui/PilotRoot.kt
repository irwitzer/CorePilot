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
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionScreen
import com.oppzippy.openscq30.ui.deviceselection.DeviceSelectionViewModel
import com.oppzippy.openscq30.ui.deviceselection.androidName
import com.oppzippy.openscq30.ui.deviceselection.isOutput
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
    val taps = remember { ControlTaps() }
    val deviceTab = remember { DeviceTab() }
    val doubleTapMs = androidx.compose.ui.platform.LocalViewConfiguration.current.doubleTapTimeoutMillis
    var adding by rememberSaveable { mutableStateOf(false) }
    var accent by remember { mutableStateOf(prefs.accent()) }
    val dark = prefersDarkTheme()
    val status by root.connectionStatusFlow.collectAsState()
    val manager by root.deviceSettingsManager.collectAsState()
    val paired by selection.pairedDevices.collectAsState()
    val connected = status as? ConnectionStatus.Connected
    val current = manager?.takeIf { connected?.deviceManager?.address == it.address }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(current) {
        if (detail !in listOf(null, "app", "archive", "info")) detail = null
    }
    var openPeers by remember(current) { mutableStateOf(false) }
    var hadConnection by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current!!

    val profiles = rememberProfiles()
    val links = profiles.media
    val reachable = profiles.reachable.orEmpty()
    val scroll = remember { ControlsScroll() }
    var retained by rememberSaveable { mutableStateOf<String?>(null) }
    var basicScreen by rememberSaveable { mutableStateOf<String?>(null) }
    var fallback by rememberSaveable { mutableStateOf<String?>(null) }
    val automatic by settings.autoConnect.collectAsState()
    var attempted by rememberSaveable { mutableStateOf<String?>(null) }
    val resumed by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(settings.archive) {
        if (settings.archive.scheduled) settings.archive.syncSchedules()
    }
    LaunchedEffect(resumed) {
        if (resumed == androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (settings.archive.scheduled) settings.archive.weekly()
        }
    }
    val failedAddress by DeviceService.lastFailure.collectAsState()
    val sessions by DeviceService.sessions.collectAsState()
    val released by DeviceService.releasedControls.collectAsState()
    var ticket by root.takeoverTicket
    val rejected by DeviceService.rejectedTakeover.collectAsState()
    val retrying = ticket != 0L && ticket != rejected
    var lost by rememberSaveable { mutableStateOf<String?>(null) }
    fun choose(device: PairedDevice, takeover: Boolean = false, stayInList: Boolean = false) {
        if (takeover && ticket != 0L && ticket != rejected) return
        ticket = if (takeover) System.nanoTime() else 0L
        if (!takeover) DeviceService.takeControls(device.macAddress)
        retained = device.macAddress.takeIf { takeover }
        lost = null
        fallback = null
        basicScreen = null
        if (!device.isDemo) {
            attempted = device.macAddress.uppercase()
            prefs.edit { putString("last", device.macAddress) }
        }
        if (!stayInList && tab != PilotTab.Sound) tab = PilotTab.Home
        // The device list may still hold the dashboard that was open when it was entered.
        // Compare with the live service after a control was acquired without leaving the list.
        if (device.macAddress != DeviceService.current.value?.address) {
            root.selectDevice(
                device.macAddress,
                settings.background || prefs.getBoolean("permanent", false),
                device.isDemo,
                takeover = ticket,
            )
        }
    }
    val actions = rememberBluetoothActions(profiles) { request ->
        val address = request.address
        if (request.disconnect) {
            DeviceService.drop(address)
            if (request.openControls && tab == PilotTab.Home &&
                (current == null || current.address == address || fallback == address || basicScreen == address)
            ) {
                retained = address
                fallback = null
                basicScreen = null
            }
        } else if (request.openControls && tab == PilotTab.Home) {
            val saved = paired.orEmpty().find { it.macAddress == address && !it.isDemo }
            if (saved != null && address.uppercase() in released) {
                retained = address
            } else if (saved != null) {
                choose(saved)
            } else {
                retained = null
                basicScreen = address
            }
        }
    }
    var manual by remember { mutableStateOf(false) }
    val requestAudio = rememberAudioConnect(profiles.reachable, busy = { manual = it }) { address ->
        paired.orEmpty().find { it.macAddress.equals(address, true) }?.let {
            if (address.uppercase() in released) retained = it.macAddress else choose(it)
        }
    }
    val working = manual || actions.pending != null || retrying
    LaunchedEffect(ticket) {
        if (ticket != 0L) {
            val started = ticket
            kotlinx.coroutines.delay(20_000)
            if (ticket == started && current?.address != retained) {
                val connecting = root.connectionStatusFlow.value as? ConnectionStatus.Connecting
                if (connecting != null && connecting.macAddress == retained) DeviceService.drop(connecting.macAddress)
                lost = retained
                ticket = 0L
            }
        }
    }
    LaunchedEffect(ticket, current, rejected) {
        val target = retained ?: return@LaunchedEffect
        if (ticket == 0L) return@LaunchedEffect
        if (current?.address == target) {
            DeviceService.takeControls(target)
            ticket = 0L
            retained = null
        } else if (ticket == rejected) {
            lost = target
            ticket = 0L
        }
    }
    LaunchedEffect(lost) {
        if (lost != null) {
            kotlinx.coroutines.delay(1800)
            lost = null
        }
    }
    LaunchedEffect(links, paired, automatic, resumed, working, retained) {
        if (working || retained != null || tab == PilotTab.Devices) return@LaunchedEffect
        if (!automatic) {
            attempted = null
            return@LaunchedEffect
        }
        if (links == null || resumed != androidx.lifecycle.Lifecycle.State.RESUMED) return@LaunchedEffect
        if (attempted !in links) attempted = null
        val candidates = paired.orEmpty().filter {
            !it.isDemo && it.macAddress.uppercase() !in released &&
                it.macAddress.uppercase() in links
        }
        val target = candidates.singleOrNull() ?: candidates.find { it.macAddress == prefs.getString("last", null) }
        if (target != null && target.macAddress.uppercase() != attempted &&
            root.connectionStatusFlow.value == ConnectionStatus.Disconnected &&
            !DeviceService.isRunning.value
        ) {
            attempted = target.macAddress.uppercase()
            root.selectDevice(target.macAddress, settings.background || prefs.getBoolean("permanent", false))
        }
    }
    fun select(device: PairedDevice) {
        if (working) return
        retained = null
        val held = device.macAddress in DeviceService.sessions.value
        val releasedHere = device.macAddress.uppercase() in DeviceService.releasedControls.value
        if (!device.isDemo && !held && (DeviceService.lastFailure.value == device.macAddress || releasedHere) &&
            device.macAddress.uppercase() in reachable
        ) {
            tab = PilotTab.Home
            fallback = device.macAddress
            return
        }
        if (device.isDemo || held || device.macAddress.uppercase() in reachable) {
            choose(device)
        } else {
            requestAudio(device.macAddress)
        }
    }
    LaunchedEffect(paired) {
        paired?.let { saved ->
            val candidates = saved.filter { !it.isDemo && it.model in sourceModels }.map { it.macAddress }.toSet()
            prefs.edit { putStringSet("multipoint-candidates", candidates) }
        }
        if (!prefs.contains("show-demo") &&
            (paired.orEmpty().any { !it.isDemo } || !prefs.getStringSet("basic", null).isNullOrEmpty())
        ) {
            prefs.edit { putBoolean("show-demo", false) }
        }
    }
    val devices = paired.orEmpty().filter {
        !it.isDemo && (it.macAddress.uppercase() in reachable || it.macAddress in sessions)
    }
    val basics = prefs.getStringSet("basic", null).orEmpty().filter {
        it.uppercase() in reachable ||
            isBoomTwo(prefs.getString("basic-$it", null))
    }
    val available = devices.map { it.macAddress } + basics
    val previews = rememberPreview(
        available,
        devices.mapNotNull { productImage(it.model) } + basics.map { address ->
            val name = prefs.getString("basic-$address", null).orEmpty()
            AudioEntry(address, name, name, null).artwork()
        },
    )

    // Use the service's address as the only pending destination. A fast failure
    // can skip an intermediate Connecting emission altogether.
    fun showBasic(address: String) {
        if (working) return
        retained = null
        fallback = null
        basicScreen = address
        tab = PilotTab.Home
    }
    fun carousel(address: String): DeviceCarousel {
        val order = orderedDevices(available + address, prefs.getString("devices-order", null))
        return DeviceCarousel(order, address) { target ->
            if (!working) {
                previews.start(target)
                fallback = null
                retained = null
                val next = devices.find { it.macAddress == target }
                basicScreen = if (next == null) target else null
                if (next != null) select(next)
            }
        }
    }
    fun disconnect() {
        if (tab != PilotTab.Devices && current != null &&
            paired.orEmpty().any { !it.isDemo && it.macAddress == current.address }
        ) {
            DeviceService.releaseControls(current.address)
            retained = current.address
            tab = PilotTab.Home
        }
        attempted = current?.address?.uppercase()
        current?.let { DeviceService.drop(it.address) } ?: root.stopDeviceService()
    }
    LaunchedEffect(Unit) { selection.refreshPairedDevices() }
    var previousControls by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(status) {
        if (connected != null) {
            hadConnection = true
            previousControls = connected.deviceManager.address
        }
        if (status == ConnectionStatus.Disconnected && hadConnection) {
            if (tab == PilotTab.Home && retained == null && fallback == null && basicScreen == null) {
                retained = (failedAddress ?: previousControls)?.takeIf { id ->
                    id.uppercase() in reachable && paired.orEmpty().any { !it.isDemo && it.macAddress == id }
                }
            }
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
    LaunchedEffect(tab, retrying) {
        if (tab != PilotTab.Devices) adding = false
        if (tab != PilotTab.Home && !retrying) retained = null
    }
    BackHandler(enabled = detail != null || tab != PilotTab.Home) {
        if (detail == "archive") {
            detail = "app"
        } else if (detail != null) {
            detail = null
        } else {
            tab = PilotTab.Home
        }
    }
    // Keep the registered model intact. Only the view falls back to Android audio.
    LaunchedEffect(failedAddress) {
        fallback = failedAddress?.takeIf {
            it == attempted && tab == PilotTab.Home && retained == null && it in reachable
        }
    }
    val opening = (status as? ConnectionStatus.Connecting)?.macAddress
        ?: connected?.deviceManager?.address?.takeIf { current == null }
    val lostSession = previousControls?.takeIf { id ->
        hadConnection && status == ConnectionStatus.Disconnected && id.uppercase() in reachable
    }
    val limited = retained ?: basicScreen ?: fallback ?: opening?.takeIf { it.uppercase() in reachable }
        ?: lostSession
    val monitorOutput = tab == PilotTab.Home || tab == PilotTab.Devices
    val output = rememberOutput(if (monitorOutput) links.orEmpty() else emptySet())
    PilotColors(dark, accent) {
        val guard = remember { ExitGuard() }
        CompositionLocalProvider(
            LocalContentColor provides ink,
            LocalDeviceTab provides deviceTab,
            LocalExitGuard provides guard,
            LocalControlsScroll provides scroll,
            LocalPreview provides previews,
            LocalProfiles provides profiles,
            LocalBluetooth provides actions,
            LocalCardControls provides { id ->
                val saved = paired.orEmpty().firstOrNull { !it.isDemo && it.macAddress == id }
                val ready = id in sessions
                if (saved != null) {
                    ControlLink(
                        modelReady = ready,
                        // A paired RFCOMM device can answer even when both Android audio slots are full.
                        canRequest = true,
                        opening = opening == id,
                        retrying = retrying && retained == id,
                        retryFailed = lost == id,
                        enabled = !working && opening == null,
                        toggleControls = {
                            if (ready) {
                                DeviceService.releaseControls(id)
                                DeviceService.drop(id)
                            } else {
                                choose(saved, takeover = true, stayInList = true)
                            }
                        },
                    )
                }
            },
            LocalOutput provides output,
        ) {
            Column(Modifier.fillMaxSize().background(base)) {
                Box(Modifier.weight(1f).fillMaxWidth().swipeHost(scroll)) {
                    PageMotion(tab, detail) { screen, page ->
                        when {
                            page == "info" -> com.oppzippy.openscq30.ui.deviceselection.screens.AppInfoScreen {
                                detail = null
                            }

                            page == "app" || page == "archive" -> Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { detail = if (page == "archive") "app" else null }) {
                                        Glyph("back")
                                        Text(tr("Zurück", "Back"))
                                    }
                                    Text(
                                        if (page == "archive") {
                                            tr("Sicherung & Wiederherstellung", "Backup & restore")
                                        } else {
                                            tr("App-Einstellungen", "App settings")
                                        },
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Settings(archiveOpen = page == "archive", openArchive = { detail = "archive" })
                            }

                            page != null && current != null && connected != null -> key(current, page) {
                                val preview = current.model == "SoundcoreA3968" &&
                                    paired.orEmpty().any { it.macAddress == current.address && it.isDemo }
                                CompositionLocalProvider(LocalDemoX20 provides preview) {
                                    DeviceDetails(current, connected, page) { detail = null }
                                }
                            }

                            screen == PilotTab.Devices -> DeviceSelectionScreen(
                                onDeviceSelected = { select(it) },
                                onBasicSelected = ::showBasic,
                                openAdd = adding,
                                onAddOpened = { adding = false },
                                viewModel = selection,
                                activeAddress = current?.address,
                                onActiveRemoved = ::disconnect,
                            )

                            screen == PilotTab.More -> Column(
                                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(
                                        tr("Mehr", "More"),
                                        Modifier.align(Alignment.CenterStart),
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        owlSwitchLabel,
                                        Modifier.testTag("app-version").padding(horizontal = 78.dp),
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        color = mint,
                                        fontSize = 14.sp,
                                    )
                                    androidx.compose.material3.IconButton(
                                        onClick = { detail = "app" },
                                        modifier = Modifier.align(Alignment.CenterEnd).semantics {
                                            contentDescription = tr("Einstellungen", "Settings")
                                        },
                                    ) { Glyph("gear", mint) }
                                }
                                Block {
                                    Text(
                                        tr("Startansicht", "Start screen"),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                    )
                                    Strip(startTabs.map { it.title }, startTabs.indexOf(start)) { n ->
                                        start = startTabs[n]
                                        prefs.edit { putString("start", start.name) }
                                    }
                                    Text(
                                        tr(
                                            "Gilt ab dem nächsten App-Start.",
                                            "Applies the next time you open the app.",
                                        ),
                                        fontSize = 13.sp,
                                        color = dim,
                                    )
                                }
                                if (current != null) {
                                    val categories by current.categoryIdsFlow.collectSettings()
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
                                            val label = if (id == "deviceInformation") {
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

                            screen == PilotTab.Home && limited != null -> {
                                val address = limited
                                val saved = paired.orEmpty().find { it.macAddress == address }
                                val label = saved?.model?.let { translateDeviceModel(it) }
                                    ?: prefs.getString("basic-$address", null) ?: "Bluetooth"
                                val cached = previews.titles[address].takeIf { address == opening && !retrying }
                                val alias = cached ?: androidName(address) ?: label
                                val entry = AudioEntry(
                                    address,
                                    label,
                                    alias,
                                    saved?.model,
                                )
                                key(address) {
                                    LimitedControls(
                                        entry,
                                        carousel(address),
                                        live = address.uppercase() in reachable,
                                        released = address.uppercase() in released,
                                        retry = saved?.let { { choose(it, takeover = true) } },
                                        opening = address == opening && retained == null,
                                        retrying = retrying && retained == address,
                                        retryFailed = lost == address,
                                    ) {
                                        basicScreen = null
                                        fallback = null
                                        if (!retrying) retained = null
                                        tab = PilotTab.Devices
                                    }
                                }
                            }

                            status is ConnectionStatus.Connecting || (connected != null && current == null) -> Loading()

                            current != null -> key(current, screen) {
                                if (screen == PilotTab.Sound) {
                                    PilotSound(current) { detail = it }
                                } else {
                                    val demo = paired.orEmpty().any {
                                        it.macAddress == current.address && it.isDemo
                                    }
                                    Dashboard(
                                        manager = current,
                                        connection = requireNotNull(connected),
                                        demo = demo,
                                        callsOnly =
                                            current.address.uppercase() in reachable &&
                                                current.address.uppercase() !in links.orEmpty(),
                                        carousel = if (demo) null else carousel(current.address),
                                        audioLinked = links?.contains(current.address.uppercase()),
                                        showPeers = openPeers,
                                        onPeersOpened = { openPeers = false },
                                        onOpen = { detail = it },
                                        disconnect = ::disconnect,
                                    )
                                }
                            }

                            else -> DisconnectedHome(
                                devices = paired,
                                audio = links.orEmpty(),
                                reachable = reachable,
                                failed = failedAddress,
                                sound = screen == PilotTab.Sound,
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
                }
                TabBar(tab) { next ->
                    val jump = next == PilotTab.Home && taps.press(
                        android.os.SystemClock.uptimeMillis(),
                        tab != PilotTab.Home,
                        doubleTapMs,
                    )
                    if (next != PilotTab.Home) taps.reset()
                    val leave: () -> Unit = {
                        if (next != PilotTab.Home) {
                            if (!retrying) retained = null
                            fallback = null
                            basicScreen = null
                        }
                        adding = false
                        detail = null
                        if (tab == next && (next == PilotTab.Devices || next == PilotTab.Home)) {
                            deviceTab.reselect()
                        }
                        tab = next
                        if (jump && !working) {
                            val audio = activity.getSystemService(android.media.AudioManager::class.java)
                            val target = available.distinct().singleOrNull {
                                it.uppercase() in links.orEmpty() && audio?.isOutput(it, activity) == true
                            }
                            if (target != null) {
                                val device = devices.find { it.macAddress == target }
                                if (device != null) select(device) else showBasic(target)
                            }
                        }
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

internal class ControlTaps {
    private var deadline = -1L
    fun reset() {
        deadline = -1L
    }
    fun press(now: Long, entering: Boolean, doubleTapMs: Long): Boolean {
        if (!entering && now <= deadline) {
            reset()
            return true
        }
        deadline = now + if (entering) 1000L else doubleTapMs
        return false
    }
}

internal class DeviceTab {
    var revision by androidx.compose.runtime.mutableIntStateOf(0)
        private set
    fun reselect() {
        revision++
    }
}

internal val LocalDeviceTab = androidx.compose.runtime.staticCompositionLocalOf { DeviceTab() }
