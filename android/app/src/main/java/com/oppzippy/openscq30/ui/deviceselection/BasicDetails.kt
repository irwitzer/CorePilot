@file:Suppress("DEPRECATION")
@file:android.annotation.SuppressLint("MissingPermission")

package com.oppzippy.openscq30.ui.deviceselection

import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import android.view.KeyEvent
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oppzippy.openscq30.ui.BoomTwoPanel
import com.oppzippy.openscq30.ui.DeviceCarousel
import com.oppzippy.openscq30.ui.DeviceDots
import com.oppzippy.openscq30.ui.LinkButton
import com.oppzippy.openscq30.ui.LocalBluetooth
import com.oppzippy.openscq30.ui.OutputButton
import com.oppzippy.openscq30.ui.cycle
import com.oppzippy.openscq30.ui.isBoomTwo
import com.oppzippy.openscq30.ui.linkColor
import com.oppzippy.openscq30.ui.pilotPreferences
import com.oppzippy.openscq30.ui.rememberAudioConnect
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
) {
    val context = LocalContext.current
    val prefs = pilotPreferences()
    val audio = remember(live) { if (live) context.getSystemService(AudioManager::class.java) else null }
    val address = entry.address
    // Every entry point already observes this device. A second set of Bluetooth
    // profile proxies here costs a bind on every open and may briefly disagree.

    var name by remember { mutableStateOf(prefs.getString("name-$address", null)) }
    var editing by remember { mutableStateOf(false) }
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
    androidx.activity.compose.BackHandler(onBack = close)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = close, modifier = Modifier.align(Alignment.Start)) {
                Text(tr("‹ Zurück", "‹ Back"))
            }
            ProductArt(entry.artwork(), Modifier.fillMaxWidth().height(126.dp).cycle(carousel))
            DeviceDots(carousel)
            Text(name ?: entry.alias, style = MaterialTheme.typography.headlineSmall)
            Text(
                if (live) {
                    tr(
                        "Bluetooth verbunden",
                        "Bluetooth connected",
                    )
                } else {
                    tr("Nicht verbunden", "Disconnected")
                },
            )
            if (isBoomTwo(
                    entry.name,
                )
            ) {
                BoomTwoPanel(
                    address,
                    live,
                )
            } else {
                Text(tr("Basismodus · Android verwaltet die Kopplung.", "Basic mode · Android manages pairing."))
            }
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
                if (!isBoomTwo(entry.name)) {
                    com.oppzippy.openscq30.ui.systemBattery(address)?.let {
                        Text(tr("Akku", "Battery") + " · $it %")
                    }
                }
                com.oppzippy.openscq30.ui.AudioCodec(address)
            }
            if (!registered && !isBoomTwo(entry.name)) CapabilityPanel(address, live, label = entry.name)
            HorizontalDivider()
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
            TextButton(onClick = { editing = true }) { Text(tr("Anzeigename", "Display name")) }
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
    if (editing) {
        var input by remember { mutableStateOf(name ?: entry.alias) }
        fun save(value: String?) {
            prefs.edit().putString("name-$address", value).apply()
            name = value
            editing = false
        }
        AlertDialog(
            onDismissRequest = { editing = false },
            text = {
                Column {
                    OutlinedTextField(input, { input = it.take(36) }, singleLine = true)
                    TextButton(onClick = { save(null) }) { Text(tr("Android-Namen verwenden", "Use Android name")) }
                    AndroidAliasButton(address, input) { save(null) }
                }
            },
            confirmButton = {
                TextButton(enabled = input.isNotBlank(), onClick = {
                    save(input.trim())
                }) { Text(tr("Speichern", "Save")) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
    if (deleting &&
        remove != null
    ) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(name ?: entry.alias) },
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

// Decode product photographs away from the first UI frame. Reserve the exact
// image area so the title, buttons and swipe target stay in place as it arrives.
@Composable
private fun ProductArt(id: Int, modifier: Modifier) {
    if (id == com.oppzippy.openscq30.R.drawable.boom_two) {
        Image(painterResource(id), null, modifier)
        return
    }
    val resources = androidx.compose.ui.platform.LocalResources.current
    val art by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, id, resources) {
        value = kotlinx.coroutines.withContext(Dispatchers.IO) {
            android.graphics.BitmapFactory.decodeResource(resources, id)?.asImageBitmap()
        }
    }
    androidx.compose.foundation.layout.Box(modifier, contentAlignment = Alignment.Center) {
        val image = art
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize())
        } else {
            com.oppzippy.openscq30.ui.Glyph("bt", size = 40)
        }
    }
}
