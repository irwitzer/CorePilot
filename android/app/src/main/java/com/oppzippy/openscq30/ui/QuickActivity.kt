package com.oppzippy.openscq30.ui

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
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
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        ensureNative(this)
        setFinishOnTouchOutside(true)
        setContent {
            OpenSCQ30Theme {
                val manager by DeviceService.current.collectAsState()
                Panel(manager)
            }
        }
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
        LaunchedEffect(saved, links, candidates, output, initial) {
            if (!initial || saved == null || links == null || candidates.isEmpty()) return@LaunchedEffect
            // Wait briefly for the asynchronous route callback, never re-enter after Back.
            if (candidates.size > 1 && output == null) kotlinx.coroutines.delay(450)
            selected = initialSourceDevice(candidates.keys, output)
            initial = false
        }
        val address = when {
            fromAction -> manager?.address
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
        androidx.activity.compose.BackHandler(!fromAction && address != null && candidates.size > 1) {
            selected = null
        }
        val owner by DeviceService.actionSession.collectAsState()
        fun canConfirm(session: String?) = !fromAction || (
            manager != null && manager.sessionId == session && session == intent.getStringExtra("session") &&
                prefs.getBoolean(PEERS, false) && intent.getStringExtra("kind") == PEERS &&
                (manager.demo || manager.address.uppercase() in links.orEmpty()) &&
                sources?.ambiguous == true && intent.getStringExtra("target") in sources.targets &&
                sources.active.toSet() == intent.getStringArrayExtra("expected")?.toSet()
            )
        val matching = canConfirm(owner)
        var ask by remember(manager, matching) { mutableStateOf(intent.getStringExtra("target").takeIf { matching }) }
        var busy by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        val current = sources?.takeIf {
            address != null && address == manager?.address && matching && (ask == null || ask in it.targets)
        }
        var release by remember(manager, current?.active, current?.pin) { mutableStateOf<String?>(null) }
        fun disconnect(id: String, confirmed: Boolean = false) {
            if (fromAction || manager == null || current == null || busy || !current.mayDisconnect(id)) return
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
            busy = true
            message = null
            lifecycleScope.launch {
                val ok = try {
                    manager.disconnectPeer(prefs, id, current.active, confirmed)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
                busy = false
                if (ok) finish() else message = tr("Trennung nicht bestätigt", "Disconnect unconfirmed")
            }
        }
        fun switch(id: String, keep: String?) {
            if (manager == null || current == null || busy || !canConfirm(DeviceService.actionSession.value)) return
            if (getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked) return
            if (current.ambiguous && keep == null) {
                ask = id
                return
            }
            message = null
            busy = true
            lifecycleScope.launch {
                val result = try {
                    manager.runSwitch(prefs, id, current.active, keep).await()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    SwitchResult.FAILED
                }
                busy = false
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
        Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.widthIn(max = 410.dp).fillMaxWidth().padding(20.dp)) {
                Text(
                    "OwlSwitch",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (label != null) "Multipoint · $label" else "Multipoint",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(10.dp))
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    when {
                        busy -> LinearProgressIndicator(Modifier.fillMaxWidth())

                        fromAction && current == null ->
                            Text(
                                tr(
                                    "Quellen haben sich geändert. Bitte neu auswählen.",
                                    "Sources changed. Please select again.",
                                ),
                            )

                        current != null && manager != null -> {
                            val target = ask
                            val last = release
                            if (last != null) {
                                Text(tr("Letzte Verbindung trennen?", "Disconnect the last source?"))
                                Choice(current.names.getValue(last), tr("Trennen", "Disconnect")) {
                                    disconnect(last, true)
                                }
                                TextButton(onClick = { release = null }) { Text(tr("Abbrechen", "Cancel")) }
                            } else if (target != null) {
                                Text(tr("Welche Quelle soll verbunden bleiben?", "Which source should stay connected?"))
                                current.active.filter { current.pin == null || it == current.pin }.forEach { id ->
                                    Choice(current.names.getValue(id), tr("Behalten", "Keep")) { switch(target, id) }
                                }
                            } else {
                                current.displayOrder.forEach { id ->
                                    val active = id in current.active
                                    Choice(
                                        current.names.getValue(id),
                                        when {
                                            active -> tr("Verbunden", "Connected")
                                            id !in current.order -> tr("Nicht gekoppelt", "Not paired")
                                            else -> tr("Verbinden", "Connect")
                                        },
                                        enabled = id in current.targets || current.mayDisconnect(id),
                                        connected = active,
                                        pinned = id == current.pin,
                                    ) {
                                        if (active) disconnect(id) else switch(id, current.keep)
                                    }
                                }
                                if (current.targets.isEmpty()) {
                                    Text(
                                        tr("Keine weiteren sichtbaren Quellen", "No other visible sources"),
                                    )
                                }
                            }
                        }

                        saved == null -> LinearProgressIndicator(Modifier.fillMaxWidth())

                        address != null && failed == address -> {
                            Text(tr("Steuerung nicht verfügbar.", "Controls unavailable."))
                            if (!fromAction) {
                                TextButton(onClick = { retry++ }) { Text(tr("Erneut versuchen", "Retry")) }
                            }
                        }

                        address != null && manager?.address != address ->
                            LinearProgressIndicator(Modifier.fillMaxWidth())

                        initial && candidates.size > 1 -> LinearProgressIndicator()

                        candidates.size > 1 -> {
                            Text(tr("Gerät auswählen", "Choose device"))
                            candidates.forEach { (id, name) ->
                                Choice(
                                    prefs.getString("name-$id", null) ?: androidName(id) ?: name,
                                    "›",
                                    output = id.equals(output, true),
                                ) {
                                    selected = id
                                }
                            }
                        }

                        else -> Text(
                            tr(
                                "Kein Gerät mit steuerbarem Multipoint verbunden.",
                                "No device with controllable multipoint connected.",
                            ),
                        )
                    }
                    if (!busy) message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                val nested = !fromAction && candidates.size > 1 && address != null
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = if (nested) Arrangement.SpaceBetween else Arrangement.Center,
                ) {
                    if (nested) {
                        TextButton(onClick = {
                            selected = null
                            message = null
                            ask = null
                        }, enabled = !busy) {
                            Glyph("back")
                            Text(tr("Zurück", "Back"))
                        }
                    }
                    TextButton(onClick = ::openApp) { Text(tr("App öffnen", "Open app")) }
                }
            }
        }
    }

    @Composable
    private fun Choice(
        name: String,
        status: String,
        enabled: Boolean = true,
        connected: Boolean = false,
        pinned: Boolean = false,
        output: Boolean = false,
        action: () -> Unit,
    ) {
        val description = if (connected && enabled) tr("Verbunden, trennen", "Connected, disconnect") else status
        Row(
            Modifier.fillMaxWidth().then(
                if (connected) Modifier else Modifier.clickable(enabled = enabled, onClick = action),
            ).heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (pinned) Glyph("pin", MaterialTheme.colorScheme.primary, 18)
            Text(
                name,
                Modifier.weight(1f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (output) Glyph("output", mint, 16)
            if (connected) {
                androidx.compose.material3.IconButton(
                    onClick = action,
                    enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = description },
                ) { Glyph("chain", mint, 23) }
            } else {
                Text(
                    status,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                        if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
        }
    }
}
