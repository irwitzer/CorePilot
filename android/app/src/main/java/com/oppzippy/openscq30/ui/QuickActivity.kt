package com.oppzippy.openscq30.ui

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.oppzippy.openscq30.MainActivity
import com.oppzippy.openscq30.ensureNative
import com.oppzippy.openscq30.features.preferences.Preferences
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.features.soundcoredevice.service.PEERS
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.ui.deviceselection.androidName
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CorePilotTile : TileService() {
    private var monitor: LinkMonitor? = null

    override fun onStartListening() {
        super.onStartListening()
        monitor?.stop()
        val prefs = getSharedPreferences("pilot", MODE_PRIVATE)
        monitor = observeAudioLinks(this) { links ->
            val manager = DeviceService.current.value
            val ready = runCatching { manager?.sources(prefs) != null }.getOrDefault(false)
            val available = controlCandidates(links.orEmpty(), DeviceService.sessions.value)
            val capable = (ready && manager?.address?.uppercase() in available) ||
                prefs.getStringSet("multipoint-candidates", null).orEmpty().any { id ->
                    sourceAvailable(id, available, manager?.address, ready) {
                        prefs.getBoolean("peers-ready-$it", true)
                    }
                }
            qsTile?.apply {
                label = "OwlSwitch"
                icon = Icon.createWithResource(this@CorePilotTile, com.oppzippy.openscq30.R.drawable.tile_owl_switch)
                state = if (capable) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        monitor?.stop()
        monitor = null
        super.onDestroy()
    }

    override fun onStopListening() {
        monitor?.stop()
        monitor = null
        super.onStopListening()
    }

    // PendingIntent support was added in API 34. API 26–33 require the legacy overload.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        unlockAndRun {
            val launch = Intent(this, QuickActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(this, 218, launch, PendingIntent.FLAG_IMMUTABLE),
                )
            } else {
                startActivityAndCollapse(launch)
            }
        }
    }
}

@AndroidEntryPoint
class QuickActivity : ComponentActivity() {
    @Inject lateinit var session: dagger.Lazy<OpenScq30Session>

    @Inject lateinit var settings: Preferences

    override fun onStart() {
        super.onStart()
        DeviceService.visible(javaClass, true)
    }

    override fun onStop() {
        DeviceService.visible(javaClass, false)
        super.onStop()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        DeviceService.interaction()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        followPortrait(this)
        ensureNative(this)
        setContent {
            ControlCenterTheme {
                val requested = intent.getStringExtra("session")
                val manager = if (requested == null) {
                    DeviceService.current.collectAsState().value
                } else {
                    DeviceService.sessions.collectAsState().value.values.firstOrNull { it.sessionId == requested }
                }
                Panel(manager)
            }
        }
        // Keep the Android window stable while the inner card changes pages. Resizing
        // a floating window per frame can leave a second copy of the footer on OEMs.
        window.setLayout(MATCH_PARENT, MATCH_PARENT)
        window.setWindowAnimations(com.oppzippy.openscq30.R.style.MultipointMotion)
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    @Composable
    private fun Panel(manager: DeviceConnectionManager?) {
        val prefs = pilotPreferences()
        val fromAction = intent.hasExtra("session")
        val links = audioLinks()
        val tick = manager?.watchForChangeNotification?.collectAsState()?.value
        val sources = remember(manager, tick) { runCatching { manager?.sources(prefs) }.getOrNull() }
        var saved by remember { mutableStateOf<Map<String, String>?>(null) }
        var selected by remember { mutableStateOf<String?>(null) }
        val failed by DeviceService.lastFailure.collectAsState()
        LaunchedEffect(Unit) {
            saved = withContext(Dispatchers.IO) {
                session.get().pairedDevices()
                    .filterNot { it.isDemo }
                    .associate { it.macAddress to it.model }
            }
        }
        val sessions by DeviceService.sessions.collectAsState()
        val available = controlCandidates(links.orEmpty(), sessions)
        val candidates = sourceCandidates(saved.orEmpty(), available, manager?.address, sources != null) {
            prefs.getBoolean("peers-ready-$it", true)
        }.mapValues { translateDeviceModel(it.value) }
        val output = rememberOutput(links.orEmpty())
        var initial by remember { mutableStateOf(!fromAction) }
        var discoveryExpired by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(400)
            discoveryExpired = true
        }
        val discovering = !fromAction && (saved == null || (links == null && !discoveryExpired))
        LaunchedEffect(discovering, candidates, output, initial) {
            if (!initial || discovering) return@LaunchedEffect
            // Give the route callback one short head start when two headsets are available.
            if (candidates.size > 1 && output == null) kotlinx.coroutines.delay(150)
            selected = initialSourceDevice(candidates.keys, output)
            initial = false
        }
        val address = when {
            fromAction -> manager?.address
            initial -> null
            selected in candidates -> selected
            else -> candidates.keys.singleOrNull()
        }
        val label = address?.let {
            prefs.getString("name-$it", null) ?: androidName(it) ?: candidates[it]
                ?: saved?.get(it)?.let(::translateDeviceModel)
        }
        var retry by remember(address) { mutableStateOf(0) }
        LaunchedEffect(address, retry) {
            if (address != null) DeviceService.interaction(address)
            if (fromAction || address == null || address == manager?.address || (address == failed && retry == 0)) {
                return@LaunchedEffect
            }
            prefs.edit().putString("last", address).apply()
            val persistent = settings.backgroundAutoConnect || prefs.getBoolean("permanent", false)
            val service = Intent(this@QuickActivity, DeviceService::class.java)
                .putExtra(DeviceService.INTENT_EXTRA_MAC_ADDRESS, address)
            DeviceService.startFromUi(this@QuickActivity, service, persistent)
        }
        val owner by DeviceService.actionSession.collectAsState()
        fun canConfirm(session: String?) = !fromAction || (
            manager != null && manager.sessionId == session && session == intent.getStringExtra("session") &&
                prefs.getBoolean(PEERS, false) && intent.getStringExtra("kind") == PEERS &&
                sessions[manager.address] === manager &&
                sources?.ambiguous == true && intent.getStringExtra("target") in sources.targets &&
                sources.active.toSet() == intent.getStringArrayExtra("expected")?.toSet()
            )
        val matching = canConfirm(owner)
        var ask by remember(manager, matching) { mutableStateOf(intent.getStringExtra("target").takeIf { matching }) }
        var pendingSource by remember { mutableStateOf<String?>(null) }
        val busy = pendingSource != null
        var message by remember { mutableStateOf<String?>(null) }
        val current = sources?.takeIf {
            address != null && address == manager?.address && matching && (ask == null || ask in it.targets)
        }
        var release by remember(manager, current?.active, current?.pin) { mutableStateOf<String?>(null) }
        fun disconnect(id: String, confirmed: Boolean = false) {
            if (fromAction || manager == null || current == null || pendingSource != null ||
                !current.mayDisconnect(id)
            ) {
                return
            }
            if (manager !== DeviceService.current.value ||
                getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked
            ) {
                return
            }
            if (!confirmed && current.active.size == 1 && prefs.getBoolean("warn-last", true)) {
                release = id
                return
            }
            release = null
            pendingSource = id
            message = null
            lifecycleScope.launch {
                val ok = try {
                    manager.disconnectPeer(prefs, id, current.active, confirmed)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
                pendingSource = null
                if (ok) finish() else message = tr("Trennung nicht bestätigt", "Disconnect unconfirmed")
            }
        }
        fun switch(id: String, keep: String?) {
            if (manager == null || current == null || pendingSource != null ||
                !canConfirm(DeviceService.actionSession.value)
            ) {
                return
            }
            if (fromAction && !DeviceService.acceptsSession(manager.sessionId)) return
            if (getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked) return
            if (current.ambiguous && keep == null) {
                ask = id
                return
            }
            message = null
            pendingSource = if (ask != null) keep ?: id else id
            lifecycleScope.launch {
                val result = try {
                    manager.runSwitch(prefs, id, current.active, keep).await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    SwitchResult.FAILED
                }
                pendingSource = null
                if (result == SwitchResult.CONNECTED) {
                    finish()
                } else {
                    ask = null
                    message = if (result == SwitchResult.RESTORED) {
                        tr("Vorherige Verbindung wiederhergestellt", "Previous connection restored")
                    } else {
                        tr("Wechsel nicht bestätigt", "Switch unconfirmed")
                    }
                }
            }
        }
        val book = remember(prefs, manager?.demo) { SourceBook(prefs, manager?.demo == true) }
        val nested = !fromAction && candidates.size > 1 && address != null
        fun back() {
            if (pendingSource != null) return
            when {
                release != null -> release = null
                ask != null && !fromAction -> ask = null
                else -> selected = null
            }
            message = null
        }
        val confirming = release != null || ask != null
        androidx.activity.compose.BackHandler(!fromAction && (nested || confirming)) { back() }
        val awaitingSession = !fromAction && address != null && address != failed && address != manager?.address
        var timedOut by remember(address, retry, awaitingSession) { mutableStateOf(false) }
        LaunchedEffect(address, retry, awaitingSession) {
            if (awaitingSession) {
                kotlinx.coroutines.delay(10_000)
                timedOut = true
            }
        }
        val loading = initial || (awaitingSession && !timedOut) || (busy && current == null)
        val page = Triple(address, ask, release)
        MultipointFrame(page, loading, dismiss = { finish() }) {
            ControlCenterPanel(
                brand = "OwlSwitch",
                title = "Multipoint",
                device = label,
                page = page,
                footer = {
                    if (confirming) {
                        TextButton(onClick = { if (fromAction) finish() else back() }, enabled = !busy) {
                            Text(tr("Abbrechen", "Cancel"))
                        }
                    } else if (nested) {
                        TextButton(onClick = ::back, enabled = !busy) {
                            Glyph("back", MaterialTheme.colorScheme.primary)
                            Text(tr("Zurück", "Back"))
                        }
                    }
                    TextButton(onClick = ::openApp) { Text(tr("App öffnen", "Open app")) }
                },
            ) {
                when {
                    fromAction && current == null -> PanelMessage(
                        tr(
                            "Quellen haben sich geändert. Bitte neu auswählen.",
                            "Sources changed. Please select again.",
                        ),
                    )

                    current != null && manager != null -> {
                        val target = ask
                        val last = release
                        if (last != null) {
                            PanelMessage(tr("Letzte Verbindung trennen?", "Disconnect the last source?"))
                            val name = current.names.getValue(last)
                            SourceDecision(
                                name,
                                sourceIcon(name, book.icon(last)),
                                tr("Trennen", "Disconnect"),
                                busy,
                                pendingSource == last,
                            ) {
                                disconnect(last, true)
                            }
                        } else if (target != null) {
                            PanelMessage(
                                tr("Welche Quelle soll verbunden bleiben?", "Which source should stay connected?"),
                            )
                            current.active.filter { current.pin == null || it == current.pin }.forEach { id ->
                                val name = current.names.getValue(id)
                                SourceDecision(
                                    name,
                                    sourceIcon(name, book.icon(id)),
                                    tr("Behalten", "Keep"),
                                    busy,
                                    pendingSource == id,
                                ) {
                                    switch(target, id)
                                }
                            }
                        } else {
                            current.displayOrder.forEach { id ->
                                val name = current.names.getValue(id)
                                MultipointSourceRow(
                                    name = name,
                                    icon = sourceIcon(name, book.icon(id)),
                                    connected = id in current.active,
                                    paired = id in current.order,
                                    pinned = id == current.pin,
                                    busy = busy,
                                    pending = pendingSource == id,
                                ) {
                                    if (id in current.active) disconnect(id) else switch(id, current.keep)
                                }
                            }
                            if (current.targets.isEmpty()) {
                                PanelMessage(tr("Keine weiteren sichtbaren Quellen", "No other visible sources"))
                            }
                        }
                    }

                    address != null && (failed == address || timedOut) -> {
                        PanelMessage(tr("Steuerung nicht verfügbar.", "Controls unavailable."))
                        if (!fromAction) {
                            TextButton(onClick = { retry++ }) { Text(tr("Erneut versuchen", "Retry")) }
                        }
                    }

                    candidates.size > 1 -> {
                        PanelMessage(tr("Gerät auswählen", "Choose device"))
                        candidates.forEach { (id, name) ->
                            val routed = id.equals(output, true)
                            ControlCenterRow(
                                name = prefs.getString("name-$id", null) ?: androidName(id) ?: name,
                                icon = "phones",
                                image = saved?.get(id)?.let(::productImage),
                                highlighted = routed,
                                status = if (routed) tr("Aktive Ausgabe", "Active output") else null,
                                onClick = { selected = id },
                            ) {
                                if (routed) Glyph("output", mint, 20) else Glyph("next", dim, 17)
                            }
                        }
                    }

                    else -> PanelMessage(
                        tr(
                            "Kein Gerät mit steuerbarem Multipoint verbunden.",
                            "No device with controllable multipoint connected.",
                        ),
                    )
                }
                if (!busy) message?.let { Text(it, Modifier.padding(10.dp), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun PanelMessage(message: String) {
    Text(message, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = dim)
}

@Composable
private fun SourceDecision(
    name: String,
    icon: String,
    decision: String,
    busy: Boolean,
    pending: Boolean,
    action: () -> Unit,
) {
    ControlCenterRow(name, icon, false, status = decision, actionLabel = decision, enabled = !busy, onClick = action) {
        if (pending) SourceProgress() else Glyph("next", mint, 17)
    }
}

@Composable
private fun SourceProgress() {
    CircularProgressIndicator(Modifier.size(28.dp), color = mint, strokeWidth = 2.dp)
}

@Composable
internal fun MultipointSourceRow(
    name: String,
    icon: String,
    connected: Boolean,
    paired: Boolean,
    pinned: Boolean,
    busy: Boolean = false,
    pending: Boolean = false,
    action: () -> Unit,
) {
    val connect = tr("Verbinden", "Connect")
    val disconnect = tr("Trennen", "Disconnect")
    ControlCenterRow(
        name = name,
        icon = icon,
        highlighted = connected,
        pinned = pinned,
        muted = !paired,
        status = when {
            pinned -> tr("Verbunden · Angepinnt", "Connected · Pinned")
            connected -> tr("Verbunden", "Connected")
            !paired -> tr("Nicht gekoppelt", "Not paired")
            else -> null
        },
        enabled = !busy,
        actionLabel = connect,
        onClick = action.takeIf { paired && !connected },
    ) {
        when {
            pending -> SourceProgress()

            pinned -> Glyph("chain", mint, 23)

            connected -> androidx.compose.material3.IconButton(
                onClick = action,
                enabled = !busy,
                modifier = Modifier.semantics { contentDescription = "$name · $disconnect" },
            ) { Glyph("chain", mint, 23) }

            paired -> Glyph("unlinked", ink, 23)

            else -> Unit
        }
    }
}
