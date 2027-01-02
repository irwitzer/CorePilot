package com.oppzippy.openscq30.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.lifecycleScope
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ensureNative
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.bondedAudio
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun openOutput(context: Context) {
    val custom = context.getSharedPreferences("pilot", 0).getBoolean("custom-output", false)
    if (custom && Build.VERSION.SDK_INT >= 30) {
        context.startActivity(Intent(context, OutputActivity::class.java))
    } else {
        chooseOutput(context)
    }
}

// Count media destinations, not the number of endpoints. One phone can expose
// an earpiece, several built-in speakers and a separate calls-only Bluetooth link.
internal fun externalMediaOutput(type: Int) = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_HEARING_AID,
    AudioDeviceInfo.TYPE_BLE_HEARING_AID,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_HDMI,
    AudioDeviceInfo.TYPE_HDMI_ARC,
    AudioDeviceInfo.TYPE_HDMI_EARC,
    AudioDeviceInfo.TYPE_DOCK,
    AudioDeviceInfo.TYPE_DOCK_ANALOG,
    AudioDeviceInfo.TYPE_LINE_ANALOG,
    AudioDeviceInfo.TYPE_LINE_DIGITAL,
    AudioDeviceInfo.TYPE_AUX_LINE,
    -> true

    else -> false
}

class OutputTile : TileService() {
    private var stopMonitoring: (() -> Unit)? = null

    override fun onStartListening() {
        super.onStartListening()
        stopMonitoring?.invoke()
        val audio = getSystemService(AudioManager::class.java)
        val speaker = Icon.createWithResource(this, R.drawable.output_speaker)
        var listening = true
        var bluetooth = false
        var last: Boolean? = null
        fun refresh() {
            if (!listening) return
            val available = bluetooth || audio?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .orEmpty().any { externalMediaOutput(it.type) }
            if (last == available) return
            qsTile?.apply {
                label = getString(R.string.output_tile)
                icon = speaker
                state = if (available) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
                last = available
            }
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
        }
        audio?.registerAudioDeviceCallback(callback, null)
        // Android may omit a connected but unselected headset from its audio ports.
        val monitor = observeAudioLinks(this) { links ->
            bluetooth = !links.isNullOrEmpty()
            refresh()
        }
        stopMonitoring = {
            listening = false
            audio?.unregisterAudioDeviceCallback(callback)
            monitor.stop()
        }
    }

    override fun onStopListening() {
        stopMonitoring?.invoke()
        stopMonitoring = null
        super.onStopListening()
    }

    override fun onDestroy() {
        stopMonitoring?.invoke()
        stopMonitoring = null
        super.onDestroy()
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val launch = Intent(
                this,
                OutputActivity::class.java,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 219, launch, PendingIntent.FLAG_IMMUTABLE))
            } else {
                startActivityAndCollapse(launch)
            }
        }
    }
}

internal fun routeOwner(entries: List<AudioEntry>, name: String): String? =
    entries.singleOrNull { name.isNotBlank() && (it.alias == name || it.name == name) }?.address

private const val LOCAL = "local"

// Only show a choice we can act on. Otherwise delegate before presenting any rows.
internal fun canPickOutput(ids: List<String>, active: String?, direct: Set<String>): Boolean {
    if (active == null || active !in ids) return false
    val alternatives = ids.filterNot { it == active }
    return alternatives.isNotEmpty() && alternatives.all { it in direct }
}

@RequiresApi(34)
private fun MediaRoute2Info.key(entries: List<AudioEntry>): String? = when (type) {
    MediaRoute2Info.TYPE_BUILTIN_SPEAKER -> LOCAL

    MediaRoute2Info.TYPE_BLUETOOTH_A2DP,
    MediaRoute2Info.TYPE_BLE_HEADSET,
    MediaRoute2Info.TYPE_HEARING_AID,
    -> routeOwner(entries, name.toString())

    MediaRoute2Info.TYPE_USB_DEVICE, MediaRoute2Info.TYPE_USB_ACCESSORY, MediaRoute2Info.TYPE_USB_HEADSET,
    MediaRoute2Info.TYPE_WIRED_HEADSET, MediaRoute2Info.TYPE_WIRED_HEADPHONES,
    -> "wired-$id"

    else -> null
}

private data class Routes(
    val selected: String? = null,
    val transfers: Map<String, MediaRoute2Info> = emptyMap(),
    val wired: List<OutputItem> = emptyList(),
)

@RequiresApi(30)
private fun snapshot(router: MediaRouter2, entries: List<AudioEntry>): Routes {
    val controller = router.systemController
    val current = controller.selectedRoutes
    // Android 11–14 exposes local destinations only after route discovery starts.
    // On newer builds prefer the controller's transfer list when supplied.
    val advertised = if (Build.VERSION.SDK_INT >= 35) controller.transferableRoutes else emptyList()
    val available = advertised.filter { it.isSystemRoute }.ifEmpty { router.routes.filter { it.isSystemRoute } }
    fun MediaRoute2Info.outputId(): String? {
        if (Build.VERSION.SDK_INT >= 34) return key(entries)
        // Older SDKs have no public route type. Keep system labels for untyped destinations.
        val label = name.toString()
        return routeOwner(entries, label) ?: "wired-$id".takeIf {
            label.isNotBlank() && entries.none { it.name == label || it.alias == label }
        }
    }
    val targets = available.groupBy { it.outputId() }.mapNotNull { (id, routes) ->
        if (id != null && routes.size == 1) id to routes.single() else null
    }.toMap()
    val wired = (current + available).distinctBy { it.id }.mapNotNull {
        val key = it.outputId() ?: return@mapNotNull null
        if (key.startsWith("wired-")) OutputItem(key, it.name.toString(), "phones") else null
    }
    return Routes(current.singleOrNull()?.outputId(), targets, wired)
}

@AndroidEntryPoint
class OutputActivity : ComponentActivity() {
    private fun canDiscoverOutputs() = Build.VERSION.SDK_INT < 31 ||
        listOf(android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_SCAN).all {
            checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }

    private val requestNearby = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (canDiscoverOutputs()) {
            showPicker()
        } else {
            chooseOutput(this)
            finish()
        }
    }

    override fun onStart() {
        super.onStart()
        com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.visible(javaClass, true)
    }

    override fun onStop() {
        com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.visible(javaClass, false)
        super.onStop()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService.interaction()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        followPortrait(this)
        ensureNative(this)
        setFinishOnTouchOutside(true)
        if (Build.VERSION.SDK_INT >= 31 && !canDiscoverOutputs()) {
            if (savedInstanceState == null) {
                requestNearby.launch(
                    arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT, android.Manifest.permission.BLUETOOTH_SCAN),
                )
            }
        } else {
            showPicker()
        }
    }

    private fun showPicker() {
        setContent {
            ControlCenterTheme { Picker() }
        }
    }

    @Composable
    private fun Picker() {
        val prefs = pilotPreferences()
        val media = audioLinks()
        val links = media.orEmpty()
        val output = rememberOutput(links)
        var entries by remember(links) { mutableStateOf(emptyList<AudioEntry>()) }
        LaunchedEffect(links) {
            entries = withContext(Dispatchers.IO) {
                val connected = bondedAudio(this@OutputActivity, links).associateBy { it.address }
                orderedDevices(links.sorted(), prefs.getString("devices-order", null)).mapNotNull { connected[it] }
            }
        }
        var pending by remember { mutableStateOf<String?>(null) }
        var failed by remember { mutableStateOf<String?>(null) }
        var routes by remember(entries) { mutableStateOf(Routes()) }
        val router = remember {
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching { MediaRouter2.getInstance(this) }.getOrNull()
            } else {
                null
            }
        }
        if (Build.VERSION.SDK_INT >= 30 && router != null) {
            LifecycleResumeEffect(router, entries) {
                fun update() {
                    routes = runCatching { snapshot(router, entries) }.getOrDefault(Routes())
                }
                val callback = object : MediaRouter2.RouteCallback() {
                    override fun onRoutesUpdated(routes: List<MediaRoute2Info>) = update()
                }
                val controller = object : MediaRouter2.ControllerCallback() {
                    override fun onControllerUpdated(controller: MediaRouter2.RoutingController) = update()
                }
                runCatching { router.registerControllerCallback(mainExecutor, controller) }
                val discovery = RouteDiscoveryPreference.Builder(
                    listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO),
                    false,
                ).build()
                val registered = runCatching {
                    router.registerRouteCallback(mainExecutor, callback, discovery)
                }.isSuccess
                update()
                onPauseOrDispose {
                    if (registered) runCatching { router.unregisterRouteCallback(callback) }
                    runCatching { router.unregisterControllerCallback(controller) }
                }
            }
            LifecycleResumeEffect(router, entries, pending) {
                val job = lifecycleScope.launch {
                    // Verify only during a transfer or while discovering the initial controller.
                    val attempts = if (pending == null) 2 else 25
                    repeat(attempts) {
                        delay(if (pending == null) 450 else 175)
                        routes = runCatching { snapshot(router, entries) }.getOrDefault(Routes())
                        if (pending != null && pending == routes.selected) return@launch
                    }
                }
                onPauseOrDispose { job.cancel() }
            }
        }
        // The legacy audio manager can still report the last Bluetooth name after
        // a system transfer. Confirm the selected route from the same controller.
        val active = routes.selected ?: output
        val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
        val local = if (tablet) {
            OutputItem(
                LOCAL,
                tr("Dieses Tablet", "This tablet"),
                "tablet",
            )
        } else {
            OutputItem(LOCAL, tr("Dieses Telefon", "This phone"), "phone")
        }
        val items = entries.map {
            OutputItem(
                it.address,
                prefs.getString("name-${it.address}", null)?.takeIf(String::isNotBlank) ?: it.alias,
                "bt",
                it.artwork(),
            )
        } + routes.wired + listOfNotNull(local.takeIf { Build.VERSION.SDK_INT >= 34 })
        val visible = items.filter { it.id == active || it.id in routes.transfers }
        LaunchedEffect(active, failed) {
            if (active == failed) failed = null
        }
        TransferMonitor(
            pending,
            routes.selected,
            visible.any { it.id == pending },
            confirmed = {
                MediaOutputs.changed()
                finish()
            },
            rejected = {
                failed = it
                pending = null
            },
        )
        fun androidPicker() {
            if (chooseOutput(this)) finish() else failed = LOCAL
        }
        var shown by remember { mutableStateOf(false) }
        val direct = routes.transfers.keys
        val ready = media != null && entries.size == links.size && canPickOutput(items.map { it.id }, active, direct)
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 30) delay(1250)
            if (!shown) {
                chooseOutput(this@OutputActivity)
                finish()
            }
        }
        LaunchedEffect(ready) {
            if (ready) shown = true
        }
        if (!shown) return
        OutputPanel(
            visible,
            active,
            direct,
            pending,
            failed,
            ::androidPicker,
        ) {
            if (pending != null) return@OutputPanel
            val route = routes.transfers[it]
            when {
                it == active -> finish()

                route == null || router == null || Build.VERSION.SDK_INT < 30 -> failed = it

                else -> {
                    failed = null
                    pending = it
                    runCatching { router.transferTo(route) }.onFailure { _ ->
                        pending = null
                        failed = it
                    }
                }
            }
        }
    }
}

// A transfer can temporarily remove its own destination during discovery.
// Give the controller time to confirm it, without blocking the other rows for the full timeout.
@Composable
internal fun TransferMonitor(
    pending: String?,
    selected: String?,
    available: Boolean,
    confirmed: () -> Unit,
    rejected: (String) -> Unit,
) {
    val target = pending ?: return
    val success = selected == target
    var completed by remember(target) { mutableStateOf(false) }
    fun reject() {
        if (completed) return
        completed = true
        rejected(target)
    }
    LaunchedEffect(target, success) {
        if (success) {
            delay(300)
            if (!completed) {
                completed = true
                confirmed()
            }
        } else {
            delay(4500)
            reject()
        }
    }
    LaunchedEffect(target, success, available) {
        if (!success && !available) {
            delay(850)
            reject()
        }
    }
}
