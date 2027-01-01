package com.oppzippy.openscq30.ui

import android.app.PendingIntent
import android.content.Intent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.oppzippy.openscq30.MainActivity
import com.oppzippy.openscq30.features.preferences.Preferences
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceService
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.ui.theme.OpenSCQ30Theme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CorePilotTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "OwlSwitch"
            state = if (DeviceService.current.value != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OpenSCQ30Theme {
                val manager by DeviceService.current.collectAsState()
                key(manager?.sessionId) { Panel(manager) }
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
        val tick = manager?.watchForChangeNotification?.collectAsState()?.value
        val sources = remember(tick) { runCatching { manager?.sources(prefs) }.getOrNull() }
        val fromAction = intent.hasExtra("session")
        val matching = !fromAction || (
            manager?.sessionId == intent.getStringExtra("session") &&
                sources?.active?.toSet() == intent.getStringArrayExtra("expected")?.toSet()
            )
        var ask by remember { mutableStateOf(intent.getStringExtra("target").takeIf { matching }) }
        var busy by remember { mutableStateOf(false) }
        var message by remember { mutableStateOf<String?>(null) }
        val current = sources?.takeIf { matching && (ask == null || ask in it.targets) }
        fun switch(id: String, keep: String?) {
            if (manager == null || current == null || busy) return
            if (current.ambiguous && keep == null) {
                ask = id
                return
            }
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
                    if (current != null) "Multipoint" else tr("Gerät auswählen", "Choose device"),
                    style = MaterialTheme.typography.headlineSmall,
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
                            Text(
                                prefs.getString("name-${manager.address}", null)
                                    ?: translateDeviceModel(manager.device.model()),
                            )
                            val target = ask
                            if (target != null) {
                                Text(tr("Welche Quelle soll verbunden bleiben?", "Which source should stay connected?"))
                                current.active.filter { current.pin == null || it == current.pin }.forEach { id ->
                                    Choice(current.names.getValue(id), tr("Behalten", "Keep")) { switch(target, id) }
                                }
                            } else {
                                current.order.forEach { id ->
                                    val active = id in current.active
                                    Choice(
                                        current.names.getValue(id),
                                        when {
                                            id == current.pin -> tr("Angepinnt", "Pinned")
                                            active -> tr("Verbunden", "Connected")
                                            else -> tr("Verbinden", "Connect")
                                        },
                                        !active,
                                    ) { switch(id, current.keep) }
                                }
                                if (current.targets.isEmpty()) {
                                    Text(
                                        tr("Keine weiteren sichtbaren Quellen", "No other visible sources"),
                                    )
                                }
                            }
                        }

                        else -> SavedDevices()
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = ::openApp) { Text(tr("App öffnen", "Open app")) }
                    TextButton(onClick = { finish() }) { Text(tr("Schließen", "Close")) }
                }
            }
        }
    }

    @Composable
    private fun SavedDevices() {
        val prefs = pilotPreferences()
        val links = audioLinks()
        var devices by remember { mutableStateOf<Map<String, String>?>(null) }
        val basic = prefs.getStringSet("basic", null).orEmpty()
        LaunchedEffect(Unit) {
            devices = withContext(Dispatchers.IO) {
                val saved = session.get().pairedDevices().filterNot { it.isDemo }
                    .associate { it.macAddress to translateDeviceModel(it.model) }
                basic.associateWith { prefs.getString("basic-$it", null) ?: "Bluetooth" } + saved
            }
        }
        val connect = rememberAudioConnect(links) { address ->
            if (address !in basic) {
                prefs.edit().putString("last", address).apply()
                val persistent = settings.backgroundAutoConnect || prefs.getBoolean("permanent", false)
                val service = Intent(this, DeviceService::class.java)
                    .putExtra(DeviceService.INTENT_EXTRA_MAC_ADDRESS, address)
                    .putExtra(DeviceService.PERSISTENT, persistent)
                if (persistent) startForegroundService(service) else startService(service)
            }
            Toast.makeText(this, tr("Audio verbunden", "Audio connected"), Toast.LENGTH_SHORT).show()
            finish()
        }
        if (devices == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (devices?.isEmpty() ==
            true
        ) {
            Text(tr("Erst ein Gerät in OwlSwitch hinzufügen.", "First add a device in OwlSwitch."))
        }
        devices.orEmpty().forEach { (address, label) ->
            val alias = com.oppzippy.openscq30.ui.deviceselection.androidName(address)
            Choice(
                prefs.getString("name-$address", null) ?: alias ?: label,
                if (address in links.orEmpty()) {
                    tr("Audio verbunden", "Audio connected")
                } else {
                    tr("Verbinden", "Connect")
                },
            ) { connect(address) }
        }
    }

    @Composable
    private fun Choice(name: String, status: String, enabled: Boolean = true, action: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = action).heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            Text(
                status,
                style = MaterialTheme.typography.labelLarge,
                color =
                    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
