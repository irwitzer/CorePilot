@file:Suppress("DEPRECATION")
@file:android.annotation.SuppressLint("MissingPermission")

package com.oppzippy.openscq30.ui.deviceselection

import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.BoomReading
import com.oppzippy.openscq30.ui.BoomTwoPanel
import com.oppzippy.openscq30.ui.CellReading
import com.oppzippy.openscq30.ui.ChargeSummary
import com.oppzippy.openscq30.ui.DeviceCarousel
import com.oppzippy.openscq30.ui.DeviceDots
import com.oppzippy.openscq30.ui.DeviceFacts
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.LinkButton
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.OutputButton
import com.oppzippy.openscq30.ui.ProductArt
import com.oppzippy.openscq30.ui.base
import com.oppzippy.openscq30.ui.cycle
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.isBoomTwo
import com.oppzippy.openscq30.ui.linkColor
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.rememberAudioConnect
import com.oppzippy.openscq30.ui.systemBattery
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun BasicDetails(
    entry: AudioEntry,
    live: Boolean,
    close: () -> Unit,
    upgrade: (() -> Unit)? = null,
    registered: Boolean = false,
    carousel: DeviceCarousel? = null,
    retry: (() -> Unit)? = null,
    remove: (() -> Unit)? = null,
    embedded: Boolean = false,
    known: BoomReading? = null,
) {
    val context = LocalContext.current
    val prefs = pilotPreferences()
    val audio = remember(live) { if (live) context.getSystemService(AudioManager::class.java) else null }
    val address = entry.address
    // Every entry point already observes this device. A second set of Bluetooth
    // profile proxies here costs a bind on every open and may briefly disagree.

    var name by remember(address) { mutableStateOf(prefs.getString("name-$address", null)) }
    val alias = androidName(address) ?: entry.alias
    var editing by androidx.compose.runtime.saveable.rememberSaveable(address) { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var output by remember(address, live) { mutableStateOf(false) }
    var playing by remember(address, live) { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleStartEffect(address, live) {
        val job = if (audio != null) {
            kotlinx.coroutines.CoroutineScope(Dispatchers.Main.immediate).launch {
                while (isActive) {
                    output = live && audio.isOutput(address, context)
                    playing = output && audio.isMusicActive
                    delay(1200)
                }
            }
        } else {
            null
        }
        onStopOrDispose { job?.cancel() }
    }
    if (!embedded) androidx.activity.compose.BackHandler(onBack = close)
    val ue = isBoomTwo(entry.name)
    val reading by androidx.compose.runtime.produceState(known, address, live, known) {
        value = known ?: if (ue) com.oppzippy.openscq30.ui.BoomTwo(context, address).power() else null
    }
    val battery = reading?.battery ?: if (live) systemBattery(address) else null
    Surface(Modifier.fillMaxSize(), color = base) {
        Column(
            (if (embedded) Modifier else Modifier.safeDrawingPadding().padding(horizontal = 12.dp))
                .verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!embedded) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = close,
                        modifier = Modifier.semantics {
                            contentDescription =
                                tr("Zurück", "Back")
                        },
                    ) {
                        Glyph("back")
                    }
                    Text(tr("Akku & Details", "Battery & details"), style = MaterialTheme.typography.titleLarge)
                }
            }
            if (battery != null && battery in 0..100) {
                ChargeSummary(
                    entry.model.orEmpty(),
                    listOf(CellReading("batteryLevel", battery, "$battery %", null)),
                    entry.artwork(),
                )
            }
            Block {
                Row(Modifier.fillMaxWidth().cycle(carousel), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name ?: alias, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (live) {
                                tr("Bluetooth verbunden", "Bluetooth connected")
                            } else {
                                tr("Nicht verbunden", "Disconnected")
                            },
                            color = dim,
                        )
                    }
                    if (battery ==
                        null
                    ) {
                        ProductArt(
                            entry.artwork(),
                            Modifier.height(54.dp).then(Modifier.weight(.5f)),
                            thumbnail = true,
                        )
                    }
                    DeviceDots(carousel)
                }
                if (!registered &&
                    !ue
                ) {
                    Text(
                        tr("Basismodus · Android verwaltet die Kopplung.", "Basic mode · Android manages pairing."),
                        color = dim,
                    )
                }
            }
            reading?.firmware?.let { DeviceFacts(listOf("firmwareVersion" to it)) }
            if (retry != null) {
                Text(
                    if (live) {
                        tr(
                            "Die Modellsteuerung antwortet nicht. Falls eine andere App oder ein zweites Gerät die Steuerung nutzt, beende sie dort. Bluetooth kann verbunden bleiben.",
                            "Model controls are unavailable. If another app or device is controlling this product, close its controls. Bluetooth can stay connected.",
                        )
                    } else {
                        tr("Die Steuerung ist nicht erreichbar.", "Controls unavailable.")
                    },
                )
                Button(onClick = retry) { Text(tr("Steuerung erneut versuchen", "Retry controls")) }
            }
            if (upgrade != null) {
                Button(onClick = upgrade) { Text(tr("Modellsteuerung einrichten", "Enable model controls")) }
            }
            if (live) {
                com.oppzippy.openscq30.ui.AudioCodec(address)
            }
            if (!registered && !isBoomTwo(entry.name)) CapabilityPanel(address, live, label = entry.name)
            Block {
                if (live) {
                    Text(
                        if (output) {
                            tr("Android-Medienausgabe aktiv", "Android media output active")
                        } else {
                            tr("Medienausgabe nicht eindeutig zugeordnet", "Media route not confirmed")
                        },
                    )
                }
                if (output && audio != null) {
                    Text(
                        if (playing) {
                            tr(
                                "Wiedergabe aktiv",
                                "Playing",
                            )
                        } else {
                            tr("Keine aktive Musik", "No music playing")
                        },
                    )
                    Row {
                        OutlinedButton(onClick = {
                            if (live && audio.isOutput(address, context)) {
                                runCatching {
                                    for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                                        audio.dispatchMediaKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                                    }
                                }
                            }
                        }) { Text("Play / Pause") }
                    }
                }
                if (!embedded) TextButton(onClick = { editing = true }) { Text(tr("Anzeigename", "Display name")) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinkButton(address, live, dashboard = carousel != null)
                    if (live) OutputButton(address)
                }
                LocalBluetooth.current.message(address)?.let { Text(it, color = linkColor(address)) }
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) {
                    Text(tr("Bluetooth-Einstellungen", "Bluetooth settings"))
                }
                if (remove != null) {
                    TextButton(onClick = {
                        deleting = true
                    }) { Text(tr("Aus OwlSwitch entfernen", "Remove from OwlSwitch")) }
                }
            }
        }
    }
    if (editing) {
        com.oppzippy.openscq30.ui.DisplayNameDialog(
            address = address,
            peer = null,
            initialName = name ?: alias,
            initialIcon = "bt",
            demo = false,
            dismiss = { editing = false },
            changed = { name = prefs.getString("name-$address", null) },
        )
    }
    if (deleting &&
        remove != null
    ) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(name ?: alias) },
            text = {
                Text(
                    tr(
                        "Gerät, Einstellungen und Schnellprofile aus OwlSwitch löschen? Die Android-Kopplung bleibt erhalten.",
                        "Remove the device, settings and presets from OwlSwitch? Android pairing is preserved.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AudioCache(context, address).clear()
                    prefs.edit().remove("name-$address").apply()
                    remove()
                }) { Text(tr("Entfernen", "Remove")) }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}
