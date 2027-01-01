package com.oppzippy.openscq30.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.media.AudioAttributes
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.ensureNative
import com.oppzippy.openscq30.features.preferences.prefersDarkTheme
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.bondedAudio
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun openOutput(context: Context) {
    val custom = context.getSharedPreferences("pilot", 0).getBoolean("custom-output", false)
    if (custom && Build.VERSION.SDK_INT >= 35) {
        context.startActivity(Intent(context, OutputActivity::class.java))
    } else {
        chooseOutput(context)
    }
}

class OutputTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = getString(R.string.output_tile)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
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

@RequiresApi(34)
private fun snapshot(router: MediaRouter2, entries: List<AudioEntry>): Routes {
    val controller = router.systemController
    val current = controller.selectedRoutes
    val available = if (Build.VERSION.SDK_INT >= 35) controller.transferableRoutes else emptyList()
    val targets = available.filter { it.isSystemRoute }.groupBy { it.key(entries) }.mapNotNull { (id, routes) ->
        if (id != null && routes.size == 1) id to routes.single() else null
    }.toMap()
    val wired = (current + available).distinctBy { it.id }.mapNotNull {
        val key = it.key(entries) ?: return@mapNotNull null
        if (key.startsWith("wired-")) OutputItem(key, it.name.toString(), "phones") else null
    }
    return Routes(current.singleOrNull()?.key(entries), targets, wired)
}

@AndroidEntryPoint
class OutputActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureNative(this)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        setFinishOnTouchOutside(true)
        setContent {
            OpenSCQ30Theme {
                PilotColors(prefersDarkTheme(), pilotPreferences().accent()) { Picker() }
            }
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
            if (Build.VERSION.SDK_INT >=
                34
            ) {
                runCatching { MediaRouter2.getInstance(this) }.getOrNull()
            } else {
                null
            }
        }
        if (Build.VERSION.SDK_INT >= 34 && router != null) {
            LifecycleResumeEffect(router, entries) {
                fun update() {
                    routes = runCatching { snapshot(router, entries) }.getOrDefault(Routes())
                }
                val callback = object : MediaRouter2.RouteCallback() {
                    override fun onRoutesUpdated(routes: List<MediaRoute2Info>) = update()
                }
                val discovery = RouteDiscoveryPreference.Builder(
                    listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO),
                    false,
                ).build()
                val registered = runCatching {
                    router.registerRouteCallback(mainExecutor, callback, discovery)
                }.isSuccess
                update()
                onPauseOrDispose { if (registered) runCatching { router.unregisterRouteCallback(callback) } }
            }
            LaunchedEffect(pending, entries) {
                while (pending != null) {
                    delay(200)
                    routes = runCatching { snapshot(router, entries) }.getOrDefault(Routes())
                }
            }
        }
        // The system controller may represent the entire phone as one default route.
        // Confirm the built-in speaker separately, including on Android 13.
        var localActive by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        if (Build.VERSION.SDK_INT >= 33) {
            LifecycleResumeEffect(pending) {
                val audio = getSystemService(AudioManager::class.java)
                val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
                val monitor = scope.launch {
                    while (true) {
                        localActive = runCatching {
                            audio.mode == AudioManager.MODE_NORMAL &&
                                audio.getAudioDevicesForAttributes(media).singleOrNull()?.type ==
                                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        }.getOrDefault(false)
                        delay(if (pending == null) 1800 else 250)
                    }
                }
                onPauseOrDispose { monitor.cancel() }
            }
        }
        val active = output ?: routes.selected ?: LOCAL.takeIf { localActive }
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
        } + routes.wired + local
        LaunchedEffect(active) {
            if (active == failed) failed = null
        }
        LaunchedEffect(pending) {
            val target = pending ?: return@LaunchedEffect
            delay(4500)
            failed = target
            pending = null
        }
        LaunchedEffect(active, pending) {
            if (pending != null && active == pending) {
                delay(300)
                finish()
            }
        }
        fun androidPicker() {
            if (chooseOutput(this)) finish() else failed = LOCAL
        }
        var shown by remember { mutableStateOf(false) }
        val direct = routes.transfers.keys
        val ready = media != null && entries.size == links.size && canPickOutput(items.map { it.id }, active, direct)
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 35) delay(700)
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
            items.filter {
                it.id == active || it.id in direct
            },
            active,
            direct,
            pending,
            failed,
            ::androidPicker,
        ) {
            val route = routes.transfers[it]
            when {
                it == active -> finish()

                route == null || router == null || Build.VERSION.SDK_INT < 35 -> failed = it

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
