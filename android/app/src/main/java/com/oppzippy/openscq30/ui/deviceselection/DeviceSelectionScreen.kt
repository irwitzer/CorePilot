@file:OptIn(ExperimentalMaterial3Api::class)

package com.oppzippy.openscq30.ui.deviceselection

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.wrapper.ConnectionDescriptor
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.ui.deviceselection.screens.AppInfoScreen
import com.oppzippy.openscq30.ui.deviceselection.screens.DeviceListingScreen
import com.oppzippy.openscq30.ui.deviceselection.screens.SelectDeviceForPairingScreen
import com.oppzippy.openscq30.ui.deviceselection.screens.SelectModelForPairingScreen
import com.oppzippy.openscq30.ui.isBoomTwo
import com.oppzippy.openscq30.ui.settings.SettingsPage
import com.oppzippy.openscq30.ui.utils.PermissionCheck
import kotlinx.serialization.Serializable

@Composable
fun DeviceSelectionScreen(
    onDeviceSelected: (device: PairedDevice) -> Unit,
    onBasicSelected: (String) -> Unit,
    viewModel: DeviceSelectionViewModel = hiltViewModel(),
    activeAddress: String? = null,
    onActiveRemoved: () -> Unit = {},
    openAdd: Boolean = false,
    onAddOpened: () -> Unit = {},
) {
    val bluetoothPermission = if (Build.VERSION.SDK_INT >= 31) {
        Manifest.permission.BLUETOOTH_CONNECT
    } else {
        Manifest.permission.BLUETOOTH
    }

    val navController = rememberNavController()

    val needsLocationPermission = Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.R

    PermissionCheck(
        permission = bluetoothPermission,
        prompt = stringResource(R.string.bluetooth_permission_is_required),
    ) {
        if (needsLocationPermission) {
            PermissionCheck(
                permission = Manifest.permission.ACCESS_FINE_LOCATION,
                prompt = stringResource(R.string.location_permission_is_required),
            ) {
                DeviceSelectionContent(
                    navController,
                    viewModel,
                    onDeviceSelected,
                    onBasicSelected,
                    activeAddress,
                    onActiveRemoved,
                    openAdd,
                    onAddOpened,
                )
            }
        } else {
            DeviceSelectionContent(
                navController,
                viewModel,
                onDeviceSelected,
                onBasicSelected,
                activeAddress,
                onActiveRemoved,
                openAdd,
                onAddOpened,
            )
        }
    }
}

@Composable
private fun DeviceSelectionContent(
    navController: NavHostController,
    viewModel: DeviceSelectionViewModel,
    onDeviceSelected: (device: PairedDevice) -> Unit,
    onBasicSelected: (String) -> Unit,
    activeAddress: String?,
    onActiveRemoved: () -> Unit,
    openAdd: Boolean,
    onAddOpened: () -> Unit,
) {
    // The navigation graph outlives individual Bluetooth sessions.
    val select by androidx.compose.runtime.rememberUpdatedState(onDeviceSelected)
    val selectBasic by androidx.compose.runtime.rememberUpdatedState(onBasicSelected)
    val active by androidx.compose.runtime.rememberUpdatedState(activeAddress)
    val removeActive by androidx.compose.runtime.rememberUpdatedState(onActiveRemoved)
    LaunchedEffect(openAdd) {
        if (openAdd) {
            navController.navigate(Screen.AddAudio) { launchSingleTop = true }
            onAddOpened()
        }
    }
    LaunchedEffect(viewModel) { viewModel.refreshPairedDevices() }
    var refresh by remember { mutableStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = com.oppzippy.openscq30.ui.pilotPreferences()
    var basic by remember { mutableStateOf(prefs.getStringSet("basic", emptySet()).orEmpty().toSet()) }
    val revision = com.oppzippy.openscq30.ui.LocalDeviceTab.current.revision
    var addedBasic by remember(revision) { mutableStateOf<AudioEntry?>(null) }
    val initialRevision = remember { revision }
    LaunchedEffect(revision) {
        if (revision != initialRevision) navController.popBackStack<Screen.Connect>(false)
    }
    fun saveBasic(next: Set<String>) {
        if (next.isNotEmpty() && !prefs.contains("show-demo")) prefs.edit().putBoolean("show-demo", false).apply()
        basic = next
        prefs.edit().putStringSet("basic", next).apply()
    }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    androidx.compose.runtime.DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                refresh++
            }
        }
        val filter = android.content.IntentFilter(android.bluetooth.BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        if (android.os.Build.VERSION.SDK_INT >=
            30
        ) {
            filter.addAction(android.bluetooth.BluetoothDevice.ACTION_ALIAS_CHANGED)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    val profiles = com.oppzippy.openscq30.ui.LocalProfiles.current
    val live = profiles.reachable.orEmpty()
    val media = profiles.media
    val paired by viewModel.pairedDevices.collectAsState()
    val saved = paired.orEmpty().filterNot { it.isDemo }.map { it.macAddress }.toSet()
    val entries by androidx.compose.runtime.produceState(emptyList<AudioEntry>(), refresh, live) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { bondedAudio(context, live) }
    }
    val basics = (basic - saved).map { address ->
        entries.find { it.address == address }
            ?: (prefs.getString("basic-$address", null) ?: "Bluetooth").let { AudioEntry(address, it, it, null) }
    }
    addedBasic?.let { entry ->
        BasicDetails(
            entries.find { it.address == entry.address } ?: entry,
            entry.address in live,
            close = {
                addedBasic = null
                refresh++
            },
            remove = {
                saveBasic(basic - entry.address)
                forgetDevice(context, entry.address)
                addedBasic = null
            },
        )
    }
    if (addedBasic != null) return
    NavHost(
        navController = navController,
        startDestination = Screen.Connect,
        enterTransition = {
            com.oppzippy.openscq30.ui.pageEnter(1)
        },
        exitTransition = {
            com.oppzippy.openscq30.ui.pageExit(1)
        },
        popEnterTransition = {
            com.oppzippy.openscq30.ui.pageEnter(-1)
        },
        popExitTransition = {
            com.oppzippy.openscq30.ui.pageExit(-1)
        },
    ) {
        composable<Screen.AddAudio> {
            val activity = LocalActivity.current!!
            LaunchedEffect(Unit) { refresh++ }
            AudioPicker(entries, live, saved, basic, onBasic = { entry ->
                prefs.edit().putString(
                    "basic-${entry.address}",
                    if (isBoomTwo(entry.name)) entry.name else entry.alias,
                ).apply()
                if (!isBoomTwo(entry.name)) AudioCache(context, entry.address).schedule()
                saveBasic(basic + entry.address)
                addedBasic = entry
                navController.popBackStack<Screen.Connect>(false)
            }, onProfile = { entry, model ->
                val device = PairedDevice(entry.address, model, false)
                viewModel.pair(activity, device) {
                    navController.popBackStack<Screen.Connect>(false)
                    select(device)
                }
            }, manual = {
                navController.navigate(Screen.SelectModelForPairing)
            }, back = { navController.popBackStack() })
        }
        composable<Screen.Connect> {
            val activity = LocalActivity.current!!
            DeviceListingScreen(
                media = media,
                devices = paired?.filter {
                    !it.isDemo ||
                        prefs.getBoolean("show-demo", saved.isEmpty() && basic.isEmpty())
                },
                entries = entries,
                basics = basics,
                live = live,
                upgradeBasic = { entry ->
                    val device = PairedDevice(entry.address, requireNotNull(entry.model), false)
                    viewModel.pair(activity, device) {
                        AudioCache(context, entry.address).clear()
                        saveBasic(basic - entry.address)
                        prefs.edit().remove("basic-${entry.address}").apply()
                        select(device)
                    }
                },
                removeBasic = {
                    AudioCache(context, it).clear()
                    saveBasic(basic - it)
                    forgetDevice(context, it)
                },
                onDeviceClick = { select(it) },
                onBasicSelected = { selectBasic(it) },
                onUnpair = {
                    if (it.macAddress == active) removeActive()
                    AudioCache(context, it.macAddress).clear()
                    prefs.edit().remove("peers-ready-${it.macAddress}").apply()
                    viewModel.unpair(activity, it)
                },
                onAddDeviceClick = { navController.navigate(Screen.AddAudio) },
                onRefreshClick = {
                    refresh++
                    viewModel.refreshPairedDevices()
                },
                onSettingsClick = { navController.navigate(Screen.Settings) },
            )
        }

        composable<Screen.SelectDeviceForPairing> { backStackEntry ->
            val screen = backStackEntry.toRoute<Screen.SelectDeviceForPairing>()
            val activity = LocalActivity.current!!

            var isDemoMode by remember { mutableStateOf(false) }
            val devices = remember(isDemoMode, screen.model) { mutableStateOf<List<ConnectionDescriptor>?>(null) }
            LaunchedEffect(screen.model, isDemoMode) {
                devices.value = viewModel.listDevices(screen.model, isDemoMode)
            }

            val devicesValue = devices.value?.filter { descriptor ->
                isDemoMode ||
                    entries.any {
                        it.address == descriptor.macAddress && (it.model == null || it.model == screen.model)
                    }
            }?.map { descriptor ->
                val match = entries.find { it.address == descriptor.macAddress }
                if (isDemoMode ||
                    match == null
                ) {
                    descriptor
                } else {
                    ConnectionDescriptor(match.alias, descriptor.macAddress)
                }
            }
            SelectDeviceForPairingScreen(
                model = screen.model,
                showDemo = prefs.getBoolean("show-demo", saved.isEmpty() && basic.isEmpty()),
                isDemoMode = isDemoMode,
                devices = devicesValue,
                connected = if (isDemoMode) emptySet() else live,
                onDemoModeChange = { isDemoMode = it },
                onDescriptorSelected = {
                    viewModel.pair(
                        activity = activity,
                        pairedDevice = PairedDevice(
                            macAddress = it.macAddress,
                            model = screen.model,
                            isDemo = isDemoMode,
                        ),
                        onPaired = {
                            navController.popBackStack<Screen.Connect>(false)
                            if (!isDemoMode) {
                                AudioCache(context, it.macAddress).clear()
                                saveBasic(basic - it.macAddress)
                                prefs.edit().remove("basic-${it.macAddress}").apply()
                                onDeviceSelected(PairedDevice(it.macAddress, screen.model, false))
                            }
                        },
                    )
                },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable<Screen.SelectModelForPairing> {
            SelectModelForPairingScreen(
                onModelSelected = { navController.navigate(Screen.SelectDeviceForPairing(it)) },
                onBackClick = { navController.popBackStack() },
            )
        }

        composable<Screen.Info> {
            AppInfoScreen(onBackClick = { navController.popBackStack() })
        }

        composable<Screen.Settings> {
            SettingsPage(onBackClick = { navController.popBackStack() })
        }
    }
}

@Serializable
private sealed class Screen {
    @Serializable
    data object Connect : Screen()

    @Serializable
    data object AddAudio : Screen()

    @Serializable
    data object SelectModelForPairing : Screen()

    @Serializable
    data class SelectDeviceForPairing(val model: String) : Screen()

    @Serializable
    data object Info : Screen()

    @Serializable
    data object Settings : Screen()
}

internal fun forgetDevice(context: android.content.Context, address: String) {
    AudioCache(context, address).clear()
    val prefs = context.getSharedPreferences("pilot", 0)
    val edit = prefs.edit()
    prefs.all.keys.filter { com.oppzippy.openscq30.ui.settings.deviceOwner(it) == address.uppercase() }
        .forEach { edit.remove(it) }
    if (prefs.getString("last", null) == address) edit.remove("last")
    val history = prefs.getString("recent-devices", null).orEmpty().split(",") - address
    edit.putString("recent-devices", history.joinToString(","))
    val ordered = prefs.getString("devices-order", null).orEmpty().split(",") - address
    edit.putString("devices-order", ordered.joinToString(",")).apply()
}
