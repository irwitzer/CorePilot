package com.oppzippy.openscq30.ui.deviceselection.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.OutputButton
import com.oppzippy.openscq30.ui.PeerDrag
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.AudioRow
import com.oppzippy.openscq30.ui.deviceselection.components.ConnectToDeviceCard
import com.oppzippy.openscq30.ui.deviceselection.components.DeviceLinkRow
import com.oppzippy.openscq30.ui.deviceselection.components.DeviceTitle
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.linkColor
import com.oppzippy.openscq30.ui.orderedDevices
import com.oppzippy.openscq30.ui.reorderSubset
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import com.oppzippy.openscq30.ui.tr
import com.oppzippy.openscq30.ui.utils.Loading
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DeviceListingScreen(
    devices: List<PairedDevice>?,
    entries: List<AudioEntry> = emptyList(),
    basics: List<AudioEntry> = emptyList(),
    live: Set<String> = emptySet(),
    media: Set<String>? = null,
    upgradeBasic: ((AudioEntry) -> Unit)? = null,
    removeBasic: (String) -> Unit = {},
    onBasicSelected: (String) -> Unit = {},
    onRefreshClick: () -> Unit = {},
    onDeviceClick: (PairedDevice) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onUnpair: (PairedDevice) -> Unit = {},
    onAddDeviceClick: () -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    Text(tr("Geräte", "Devices"), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                },
                actions = {
                    OutputButton()
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.settings_24px),
                            contentDescription = stringResource(id = R.string.settings),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddDeviceClick) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = stringResource(id = R.string.add),
                )
            }
        },
        content = { innerPadding ->
            val pullToRefreshState = rememberPullToRefreshState()
            val scope = rememberCoroutineScope()
            PullToRefreshBox(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(vertical = 8.dp, horizontal = 16.dp)
                    .fillMaxSize(),
                isRefreshing = false,
                onRefresh = {
                    onRefreshClick()
                    scope.launch {
                        pullToRefreshState.animateToHidden()
                    }
                },
                state = pullToRefreshState,
            ) {
                // child needs to be scrollable so that pull to refresh works
                if (devices == null) {
                    Loading()
                } else if (devices.isEmpty() && basics.isEmpty()) {
                    CenteredScrollableBox {
                        Block {
                            Text(tr("Noch kein Gerät in OwlSwitch", "No devices in OwlSwitch yet"))
                            ActionRow("plus", tr("Gerät hinzufügen", "Add device"), go = onAddDeviceClick)
                        }
                    }
                } else {
                    DeviceList(
                        devices = devices,
                        media = media,
                        entries = entries, basics = basics, live = live,
                        removeBasic = removeBasic, upgradeBasic = upgradeBasic,
                        modifier = Modifier.fillMaxSize(),
                        onDeviceClick = onDeviceClick,
                        onBasicSelected = onBasicSelected,
                        onUnpair = onUnpair,
                    )
                }
            }
        },
    )
}

@Composable
private fun CenteredScrollableBox(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun DeviceList(
    devices: List<PairedDevice>,
    modifier: Modifier = Modifier,
    entries: List<AudioEntry> = emptyList(),
    basics: List<AudioEntry> = emptyList(),
    live: Set<String> = emptySet(),
    media: Set<String>? = null,
    upgradeBasic: ((AudioEntry) -> Unit)? = null,
    removeBasic: (String) -> Unit = {},
    onBasicSelected: (String) -> Unit = {},
    onDeviceClick: (device: PairedDevice) -> Unit = {},
    onUnpair: (device: PairedDevice) -> Unit = {},
) {
    val revision = com.oppzippy.openscq30.ui.LocalDeviceTab.current.revision
    var details by remember(revision) { mutableStateOf<AudioEntry?>(null) }
    val scroll = rememberScrollState()
    var version by remember { mutableStateOf(0) }
    com.oppzippy.openscq30.ui.DetailMotion(details) { entry ->
        if (entry != null) {
            fun close() {
                details = null
                version++
            }
            val registered = devices.any { it.macAddress == entry.address }
            com.oppzippy.openscq30.ui.deviceselection.BasicDetails(
                entries.find { it.address == entry.address } ?: entry,
                entry.address in live,
                ::close,
                registered = registered,
                upgrade = if (registered) {
                    null
                } else {
                    entries.find { it.address == entry.address && it.model != null }?.let { matched ->
                        upgradeBasic?.let { apply ->
                            {
                                close()
                                apply(matched)
                            }
                        }
                    }
                },
                remove = {
                    val paired = devices.find { it.macAddress == entry.address }
                    if (paired != null) {
                        DeviceService.drop(entry.address)
                        onUnpair(paired)
                    } else {
                        removeBasic(entry.address)
                    }
                    close()
                },
            )
        }

        if (entry != null) return@DetailMotion
        val prefs = com.oppzippy.openscq30.ui.pilotPreferences()
        val bluetooth = LocalBluetooth.current
        val drag = remember { PeerDrag() }
        val addresses = devices.map { it.macAddress } + basics.map { it.address }
        var order by remember(addresses) {
            mutableStateOf(orderedDevices(addresses, prefs.getString("devices-order", null)))
        }
        androidx.compose.runtime.CompositionLocalProvider(com.oppzippy.openscq30.ui.LocalDeviceDrag provides drag) {
            Column(
                modifier.then(drag.edge(scroll)).verticalScroll(scroll).padding(bottom = 84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                order.forEach { id ->
                    key(id, version) {
                        val device = devices.find { it.macAddress == id }
                        val entry = basics.find { it.address == id }
                        val move = drag.handle(id, scroll, false, {}) { to ->
                            order = reorderSubset(order, order, id, to)
                            prefs.edit { putString("devices-order", order.joinToString(",")) }
                        }
                        Box(
                            Modifier.then(
                                drag.item(id, scroll, false, order = order),
                            ).then(move).padding(bottom = 12.dp),
                        ) {
                            if (device != null) {
                                val label = translateDeviceModel(device.model)
                                ConnectToDeviceCard(
                                    modifier = Modifier.clickable {
                                        val held = id in DeviceService.sessions.value
                                        if (device.isDemo || id in live || held) {
                                            onDeviceClick(device)
                                        } else {
                                            bluetooth.toggle(id, false, false)
                                        }
                                    },
                                    model = device.model,
                                    name = entries.find { it.address == id }?.alias ?: label,
                                    macAddress = id,
                                    isDemo = device.isDemo,
                                    connected = id in live,
                                    callsOnly = media != null && id in live && id !in media,
                                    details = { details = AudioEntry(id, label, label, device.model) },
                                )
                            } else if (entry != null) {
                                ConnectToDeviceCard(
                                    modifier = Modifier.clickable {
                                        if (id in live) onBasicSelected(id) else bluetooth.toggle(id, false, false)
                                    },
                                    name = entry.alias,
                                    model = entry.model.orEmpty(),
                                    macAddress = id,
                                    isDemo = false,
                                    connected = id in live,
                                    callsOnly = media != null && id in live && id !in media,
                                    details = { details = entry },
                                    basic = entry,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewDeviceList() {
    OpenSCQ30Theme {
        val devices = ArrayList<PairedDevice>()
        for (i in 1..3) {
            devices.add(PairedDevice("Device #$i", "00:00:$i", isDemo = i % 2 == 0))
        }
        DeviceList(devices)
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewEmptyListingScreen() {
    OpenSCQ30Theme {
        DeviceListingScreen(listOf())
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewDeviceListingScreen() {
    OpenSCQ30Theme {
        val devices = ArrayList<PairedDevice>()
        for (i in 1..10) {
            devices.add(PairedDevice("Device #$i", "00:00:$i", i % 2 == 0))
        }
        DeviceListingScreen(devices)
    }
}
