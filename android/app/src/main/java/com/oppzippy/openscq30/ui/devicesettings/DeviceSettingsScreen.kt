package com.oppzippy.openscq30.ui.devicesettings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.features.equalizer.storage.LegacyEqualizerProfile
import com.oppzippy.openscq30.features.soundcoredevice.service.ConnectionStatus
import com.oppzippy.openscq30.lib.bindings.translateCategoryId
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.lib.wrapper.QuickPreset
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.Value
import com.oppzippy.openscq30.ui.LAB_PRESETS
import com.oppzippy.openscq30.ui.collectSettings
import com.oppzippy.openscq30.ui.devicesettings.screens.CategorySelectionScreen
import com.oppzippy.openscq30.ui.devicesettings.screens.Disconnected
import com.oppzippy.openscq30.ui.devicesettings.screens.EditQuickPresetPage
import com.oppzippy.openscq30.ui.devicesettings.screens.MigrateLegacyEqualizerProfilesScreen
import com.oppzippy.openscq30.ui.devicesettings.screens.QuickPresetsScreen
import com.oppzippy.openscq30.ui.devicesettings.screens.SettingCategoryScreen
import com.oppzippy.openscq30.ui.devicesettings.screens.StatusNotificationScreen
import com.oppzippy.openscq30.ui.experiment
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.tr
import com.oppzippy.openscq30.ui.utils.Loading
import kotlinx.coroutines.flow.Flow

@Composable
fun DeviceSettingsScreen(
    onBack: () -> Unit = {},
    initial: Screen? = null,
    connectionStatus: ConnectionStatus,
    setSettingValues: (settingValues: List<Pair<String, Value>>) -> Unit,
    allSettingsFlow: Flow<List<Pair<String, Setting>>>,
    categoryIdsFlow: Flow<List<String>>,
    getSettingsInCategoryFlow: (categoryId: String) -> Flow<List<Pair<String, Setting>>>,
    quickPresetSlotsFlow: Flow<List<String?>>,
    onQuickPresetSlotChange: (Int, String?) -> Unit,
    quickPresetsFlow: Flow<List<QuickPreset>>,
    activateQuickPreset: (name: String) -> Unit,
    saveQuickPreset: suspend (QuickPreset) -> Boolean,
    deleteQuickPreset: (name: String) -> Unit,
    featuredSettingSlotsFlow: Flow<List<String?>>,
    onFeaturedSettingSlotChange: (Int, String?) -> Unit,
    legacyEqualizerProfilesFlow: Flow<List<LegacyEqualizerProfile>>,
    onMigrateLegacyEqualizerProfile: (LegacyEqualizerProfile) -> Unit,
) {
    when (connectionStatus) {
        is ConnectionStatus.Connected -> {
            DeviceSettingsNavigationScreen(
                connectionStatus = connectionStatus,
                onBack = onBack,
                initial = initial,
                setSettingValues = setSettingValues,
                allSettingsFlow = allSettingsFlow,
                categoryIdsFlow = categoryIdsFlow,
                getSettingsInCategoryFlow = getSettingsInCategoryFlow,
                quickPresetSlotsFlow = quickPresetSlotsFlow,
                onQuickPresetSlotChange = onQuickPresetSlotChange,
                quickPresetsFlow = quickPresetsFlow,
                activateQuickPreset = activateQuickPreset,
                saveQuickPreset = saveQuickPreset,
                deleteQuickPreset = deleteQuickPreset,
                featuredSettingSlotsFlow = featuredSettingSlotsFlow,
                onFeaturedSettingSlotChange = onFeaturedSettingSlotChange,
                legacyEqualizerProfilesFlow = legacyEqualizerProfilesFlow,
                onMigrateLegacyEqualizerProfile = onMigrateLegacyEqualizerProfile,
            )
        }

        ConnectionStatus.AwaitingConnection -> Loading()

        is ConnectionStatus.Connecting -> Loading()

        ConnectionStatus.Disconnected -> Disconnected()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceSettingsNavigationScreen(
    connectionStatus: ConnectionStatus.Connected,
    onBack: () -> Unit = {},
    initial: Screen? = null,
    setSettingValues: (settingValues: List<Pair<String, Value>>) -> Unit,
    categoryIdsFlow: Flow<List<String>>,
    allSettingsFlow: Flow<List<Pair<String, Setting>>>,
    getSettingsInCategoryFlow: (categoryId: String) -> Flow<List<Pair<String, Setting>>>,
    quickPresetSlotsFlow: Flow<List<String?>>,
    onQuickPresetSlotChange: (Int, String?) -> Unit,
    quickPresetsFlow: Flow<List<QuickPreset>>,
    activateQuickPreset: (name: String) -> Unit,
    saveQuickPreset: suspend (QuickPreset) -> Boolean,
    deleteQuickPreset: (name: String) -> Unit,
    featuredSettingSlotsFlow: Flow<List<String?>>,
    onFeaturedSettingSlotChange: (Int, String?) -> Unit,
    legacyEqualizerProfilesFlow: Flow<List<LegacyEqualizerProfile>>,
    onMigrateLegacyEqualizerProfile: (LegacyEqualizerProfile) -> Unit,
) {
    val categoryIds by categoryIdsFlow.collectSettings()

    val listedScreens: MutableList<ScreenInfo> =
        categoryIds.filterNot {
            it == "dualConnections"
        }.map { Screen.SettingsCategory(it).screenInfo() }.toMutableList()
    val presetsEnabled = pilotPreferences().experiment(LAB_PRESETS)
    if (presetsEnabled) listedScreens.add(Screen.QuickPresets.screenInfo)
    listedScreens.add(Screen.StatusNotification.screenInfo)
    listedScreens.add(Screen.MigrateLegacyEqualizerProfiles.screenInfo)

    // compose navigation does not allow us to use polymorphism with routes, so instead a mapping of
    // class path to route name is kept
    val routeNames = listedScreens.associate {
        Pair(it.baseRoute::class.qualifiedName!!, it.name.translated())
    }

    val guard = com.oppzippy.openscq30.ui.LocalExitGuard.current
    val navController = rememberNavController()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    val backStackEntry = navController.currentBackStackEntryAsState().value
                    if (backStackEntry != null) {
                        val destination = backStackEntry.destination
                        val title = when {
                            destination.hasRoute<Screen.SettingsCategory>() ->
                                when (val id = backStackEntry.toRoute<Screen.SettingsCategory>().categoryId) {
                                    "deviceInformation" -> tr("Akku & Details", "Battery & details")
                                    "miscellaneous" -> tr("Automatik & Töne", "Automation & sounds")
                                    "buttonConfiguration" -> tr("Tastenbelegung", "Button controls")
                                    "soundModes" -> tr("Geräuschsteuerung", "Noise control")
                                    else -> translateCategoryId(id)
                                }

                            destination.hasRoute<Screen.QuickPresets>() -> tr("Schnellprofile", "Quick presets")

                            destination.hasRoute<Screen.StatusNotification>() -> tr("Benachrichtigung", "Notification")

                            destination.hasRoute<Screen.EditQuickPreset>() ->
                                backStackEntry.toRoute<Screen.EditQuickPreset>().name

                            else -> routeNames[destination.route]
                                ?: translateDeviceModel(connectionStatus.deviceManager.device.model())
                        }
                        Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 2)
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            val leave: () -> Unit = {
                                if (navController.previousBackStackEntry ==
                                    null
                                ) {
                                    onBack()
                                } else {
                                    navController.popBackStack()
                                }
                            }
                            guard?.intercept?.invoke(leave) ?: leave()
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back_24px),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = initial?.takeUnless { it == Screen.QuickPresets && !presetsEnabled }
                ?: Screen.ScreenSelection,
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 8.dp),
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
            composable<Screen.ScreenSelection> {
                CategorySelectionScreen(
                    screens = listedScreens,
                    onNavigation = { screen ->
                        navController.navigate(screen) {
                            popUpTo(Screen.ScreenSelection)
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<Screen.SettingsCategory> { backStackEntry ->
                val route = backStackEntry.toRoute<Screen.SettingsCategory>()
                val settings by getSettingsInCategoryFlow(route.categoryId).collectSettings()
                SettingCategoryScreen(
                    manager = connectionStatus.deviceManager,
                    deviceModel = connectionStatus.deviceManager.device.model(),
                    categoryId = route.categoryId,
                    settings = settings,
                    setSettings = setSettingValues,
                )
            }

            composable<Screen.QuickPresets> {
                val quickPresets by quickPresetsFlow.collectAsState(emptyList())
                val settings by allSettingsFlow.collectSettings()
                QuickPresetsScreen(
                    address = connectionStatus.deviceManager.address,
                    settings = settings.toMap(),
                    quickPresets = quickPresets,
                    onActivate = activateQuickPreset,
                    onCreate = { navController.navigate(Screen.EditQuickPreset(it)) },
                    onEdit = { navController.navigate(Screen.EditQuickPreset(it)) },
                    onDelete = deleteQuickPreset,
                )
            }

            composable<Screen.EditQuickPreset> { backStackEntry ->
                val route = backStackEntry.toRoute<Screen.EditQuickPreset>()
                val quickPresets by quickPresetsFlow.collectAsState(emptyList())
                val quickPreset = quickPresets.find { it.name == route.name } ?: QuickPreset(route.name, emptyList())
                val settings by allSettingsFlow.collectSettings()
                EditQuickPresetPage(
                    settings = settings.toMap(),
                    quickPreset = quickPreset,
                    onSave = saveQuickPreset,
                    applyDraft = setSettingValues,
                    close = { navController.popBackStack() },
                )
            }

            composable<Screen.StatusNotification> {
                val settings by allSettingsFlow.collectSettings()
                val featuredSettingSlots by featuredSettingSlotsFlow.collectAsState(emptyList())
                val quickPresets by quickPresetsFlow.collectAsState(emptyList())
                val quickPresetSlots by quickPresetSlotsFlow.collectAsState(emptyList())
                StatusNotificationScreen(
                    settingIds = settings.map { it.first },
                    featuredSettingSlots = featuredSettingSlots,
                    onFeaturedSettingSlotChange = onFeaturedSettingSlotChange,
                    quickPresets = quickPresets.filter { com.oppzippy.openscq30.ui.canActivate(it) }.map { it.name },
                    quickPresetSlots = if (presetsEnabled) quickPresetSlots else emptyList(),
                    onQuickPresetSlotChange = onQuickPresetSlotChange,
                )
            }

            composable<Screen.MigrateLegacyEqualizerProfiles> {
                val legacyEqualizerProfiles by legacyEqualizerProfilesFlow.collectAsState(emptyList())
                MigrateLegacyEqualizerProfilesScreen(
                    legacyEqualizerProfiles = legacyEqualizerProfiles,
                    onMigrateLegacyEqualizerProfile = onMigrateLegacyEqualizerProfile,
                )
            }
        }
    }
}
