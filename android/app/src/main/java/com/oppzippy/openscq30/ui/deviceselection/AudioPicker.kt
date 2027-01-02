package com.oppzippy.openscq30.ui.deviceselection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oppzippy.openscq30.R
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.ui.ActionRow
import com.oppzippy.openscq30.ui.Block
import com.oppzippy.openscq30.ui.Glyph
import com.oppzippy.openscq30.ui.ProductArt
import com.oppzippy.openscq30.ui.blue
import com.oppzippy.openscq30.ui.dim
import com.oppzippy.openscq30.ui.ink
import com.oppzippy.openscq30.ui.isBoomTwo
import com.oppzippy.openscq30.ui.isPilotSpeaker
import com.oppzippy.openscq30.ui.mint
import com.oppzippy.openscq30.ui.productImage
import com.oppzippy.openscq30.ui.tr

internal data class AudioEntry(
    val address: String,
    val name: String,
    val alias: String,
    val model: String?,
    val kind: AudioKind = audioKind(name, false),
) {
    fun artwork(): Int = if (isBoomTwo(name)) {
        R.drawable.boom_two
    } else if (name.trim().equals("ACTON BLUETOOTH", true) || name.trim().equals("ACTON", true) ||
        name.trim().equals("AC TON", true)
    ) {
        R.drawable.marshall_acton
    } else {
        model?.let(::productImage) ?: when (kind) {
            AudioKind.SPEAKER -> R.drawable.generic_speaker
            AudioKind.EARBUDS -> R.drawable.generic_earbuds
            AudioKind.HEADPHONES -> R.drawable.generic_headphones
        }
    }
}

@SuppressLint("MissingPermission")
internal fun bondedAudio(context: Context, connected: Set<String>): List<AudioEntry> = try {
    val models = ModelIndex()
    context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty().mapNotNull { device ->
        val raw = device.name ?: "Bluetooth"
        val audio = device.bluetoothClass?.majorDeviceClass == BluetoothClass.Device.Major.AUDIO_VIDEO ||
            device.uuids.orEmpty().any { it.uuid in audioEndpoints }
        val model = models.match(raw)
        if (!audio && device.address !in connected && model == null &&
            !raw.startsWith("soundcore", true)
        ) {
            return@mapNotNull null
        }
        val alias = if (Build.VERSION.SDK_INT >= 30) device.alias else null
        val speaker = device.bluetoothClass?.deviceClass == BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER
        AudioEntry(device.address, raw, alias?.takeIf { it.isNotBlank() } ?: raw, model, audioKind(raw, speaker))
    }.sortedBy { it.alias.lowercase() }
} catch (_: SecurityException) {
    emptyList()
}

@Composable
internal fun AudioRow(entry: AudioEntry, live: Boolean, saved: Boolean, click: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = click).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProductArt(entry.artwork(), Modifier.width(70.dp).height(48.dp), thumbnail = true)
        Column(Modifier.weight(1f)) {
            Text(entry.alias, fontWeight = FontWeight.SemiBold, color = ink)
            val model = entry.model?.let { translateDeviceModel(it) } ?: entry.name
            if (entry.alias != model) Text(model, fontSize = 13.sp, color = dim)
            Text(
                if (isBoomTwo(entry.name)) {
                    tr("Fernstart und Klangprofile", "Remote power and sound profiles")
                } else if (saved &&
                    live
                ) {
                    tr("Basismodus · Audio verbunden", "Basic mode · Audio connected")
                } else if (saved) {
                    tr("Basismodus · kein Audio", "Basic mode · No audio link")
                } else if (entry.model == null) {
                    tr("Basis · kein Steuerprofil", "Basic · no control profile")
                } else {
                    tr("Modellvorschlag", "Suggested model")
                },
                color = if (entry.model == null) dim else blue,
                fontSize = 12.sp,
            )
            if (!saved) Text("•• " + entry.address.takeLast(5), color = dim, fontSize = 11.sp)
        }
        if (live) Text("●", color = mint)
        Glyph("next", dim, 16)
    }
}

@Composable
internal fun AudioPicker(
    entries: List<AudioEntry>,
    live: Set<String>,
    saved: Set<String>,
    basic: Set<String>,
    onBasic: (AudioEntry) -> Unit,
    onProfile: (AudioEntry, String) -> Unit,
    manual: () -> Unit,
    back: () -> Unit,
) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<AudioEntry?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = back) { Text(tr("Zurück", "Back")) }
            Text(tr("Gerät hinzufügen", "Add device"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (active in listOf(true, false)) {
                val group = entries.filter {
                    (it.address in live) == active && it.address !in saved &&
                        it.address !in basic
                }
                if (group.isNotEmpty() || active) {
                    Block {
                        Text(
                            if (active) {
                                tr(
                                    "Jetzt verbunden",
                                    "Connected now",
                                )
                            } else {
                                tr("Bereits gekoppelt", "Already paired")
                            },
                            fontWeight = FontWeight.Bold,
                        )
                        if (group.isEmpty()) {
                            Text(
                                tr("Kein weiteres Audiogerät verbunden", "No other audio device connected"),
                                color = dim,
                            )
                        }
                        group.forEach { entry ->
                            AudioRow(entry, active, false) {
                                if (isBoomTwo(entry.name)) {
                                    onBasic(entry)
                                } else {
                                    pending =
                                        entry
                                }
                            }
                        }
                    }
                }
            }
        }
        Block(Modifier.testTag("manual-model")) {
            ActionRow("bt", tr("Neues Gerät koppeln", "Pair a new device"), "Android") {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
            ActionRow("list", tr("Modell manuell wählen", "Choose model manually"), go = manual)
        }
    }
    pending?.let { entry ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(entry.alias) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    entry.model?.let { model ->
                        Text(tr("Passt dieses Modell?", "Is this the correct model?"))
                        ActionRow(if (model.isPilotSpeaker()) "speaker" else "phones", translateDeviceModel(model)) {
                            pending =
                                null
                            onProfile(entry, model)
                        }
                    }
                    Text(
                        tr(
                            "Der Basismodus prüft bei aktiver Verbindung bis zu 70 Sekunden lang Bluetooth-Dienste und lesbare Standardwerte. Du kannst jederzeit abbrechen.",
                            "Basic mode checks Bluetooth services and readable standard values for up to 70 seconds when connected. Cancel at any time.",
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    onBasic(entry)
                }) { Text(tr("Speichern und prüfen", "Save and check")) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}
