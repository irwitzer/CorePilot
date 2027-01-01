package com.oppzippy.openscq30.ui

import android.media.AudioManager
import android.media.MediaRoute2Info
import android.media.MediaRouter2
import android.media.RouteDiscoveryPreference
import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import com.oppzippy.openscq30.ui.deviceselection.isOutput
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun BoomProfiles(manager: DeviceSettingsManager, preset: Setting.SelectSetting) {
    Text(tr("Klangprofil", "Sound profile"), fontWeight = FontWeight.Bold)
    val labels = if (manager.model == "SoundcoreA31B1") {
        listOf(
            preset.setting.localizedOptions.first(),
            tr("Ausgewogen", "Balanced"),
            tr("Höhen", "Treble"),
            "Bass Boost",
            tr("Eigen", "Custom"),
        )
    } else {
        listOf(
            preset.setting.localizedOptions.first(),
            tr("Stimme", "Voice"),
            tr("Höhen", "Treble"),
            tr("Ausgewogen", "Balanced"),
            tr("Eigen", "Custom"),
        )
    }
    preset.setting.options.indices.chunked(3).forEach { group ->
        Strip(group.map { labels[it] }, group.indexOf(preset.setting.options.indexOf(preset.value))) {
            manager.setSettingValues(listOf("boomPreset" to preset.setting.options[group[it]].toValue()))
        }
    }
}

@Composable
internal fun BoomControls(manager: DeviceSettingsManager, categories: List<String>, demo: Boolean, linked: Boolean) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val audio = remember { context.getSystemService(AudioManager::class.java)!! }
    val misc = manager.group("miscellaneous", categories)
    val sound = manager.group("equalizer", categories)
    val volume = (misc["volume"] as? Setting.I32RangeSetting)?.value ?: return
    val playing = (misc["boomPlayback"] as? Setting.ToggleSetting)?.value == true
    val scope = rememberCoroutineScope()
    var taking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var local by remember { mutableStateOf(false) }
    var stale by remember { mutableStateOf(false) }
    LaunchedEffect(note) {
        if (note.isNotEmpty()) {
            delay(6000)
            note = ""
        }
    }
    fun routed() = !demo && linked && audio.isOutput(manager.address, context)
    if (!demo && android.os.Build.VERSION.SDK_INT >= 33) {
        DisposableEffect(manager, context, linked) {
            // Keep the system controller current when Android switches A2DP sinks.
            val router = MediaRouter2.getInstance(context)
            val callback = object : MediaRouter2.RouteCallback() {
                override fun onRoutesUpdated(routes: List<MediaRoute2Info>) {
                    local = routed()
                }
            }
            val preference = RouteDiscoveryPreference.Builder(listOf(MediaRoute2Info.FEATURE_LIVE_AUDIO), false).build()
            router.registerRouteCallback(context.mainExecutor, callback, preference)
            onDispose { router.unregisterRouteCallback(callback) }
        }
    }
    LaunchedEffect(manager, owner, linked) {
        if (demo) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            local = routed()
            while (true) {
                delay(2500)
                local = routed()
                if (!taking) stale = manager.boomState() == null
            }
        }
    }
    Block(Modifier.padding(horizontal = 15.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr("Lautstärke", "Volume"), fontWeight = FontWeight.Bold)
            Text("$volume / 31", color = blue)
        }
        var level by remember(volume) { mutableFloatStateOf(volume.toFloat()) }
        Slider(
            value = level,
            onValueChange = { level = it },
            valueRange = 0f..31f,
            steps = 30,
            onValueChangeFinished = { manager.setSettingValues(listOf("volume" to level.roundToInt().toValue())) },
        )
        val bass = sound["bassUp"] as? Setting.ToggleSetting
        if (bass != null) {
            PilotToggle("BassUp", bass.value) { manager.setSettingValues(listOf("bassUp" to it.toValue())) }
        } else if (manager.model == "SoundcoreA3118" && sound.isNotEmpty()) {
            Text(
                tr("BassUp ist mit eigener EQ-Kurve nicht verfügbar.", "BassUp is unavailable with custom EQ."),
                color = dim,
            )
        }
        (misc["voicePrompt"] as? Setting.ToggleSetting)?.let { voice ->
            PilotToggle(
                if (manager.model ==
                    "SoundcoreA31B1"
                ) {
                    tr("Hinweiston", "Prompt tone")
                } else {
                    tr("Sprachausgabe", "Voice prompts")
                },
                voice.value,
            ) {
                manager.setSettingValues(listOf("voicePrompt" to it.toValue()))
            }
        }
    }
    Block(Modifier.padding(horizontal = 15.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Multipoint · Beta", fontWeight = FontWeight.Bold)
            Text(
                if (stale) {
                    tr("Status offen", "Unconfirmed")
                } else if (playing) {
                    tr("Spielt", "Playing")
                } else {
                    tr("Pausiert", "Paused")
                },
                color = blue,
            )
        }
        val localName = if (context.resources.configuration.smallestScreenWidthDp >= 600) {
            tr("Dieses Tablet", "This tablet")
        } else {
            tr("Dieses Handy", "This phone")
        }
        Text(
            localName + " · " + if (local) {
                tr("Medienausgabe aktiv", "Media output active")
            } else {
                tr("Andere Medienausgabe", "Different output")
            },
            color = dim,
            fontSize = 13.sp,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !taking, onClick = {
                note = ""
                scope.launch {
                    taking = true
                    try {
                        val active = if (demo) playing else manager.boomState()
                        if (active == null) {
                            note = tr("Box antwortet nicht", "Speaker did not respond")
                        } else {
                            manager.setSettingValues(listOf("boomPlayback" to (!active).toValue()))
                        }
                    } finally {
                        taking = false
                    }
                }
            }) { Text(if (playing) "Pause" else "Play") }
            Button(enabled = !taking && !demo, onClick = {
                if (!routed()) {
                    chooseOutput(context)
                    note = tr("Box auswählen, dann hier übernehmen.", "Select speaker, then play here.")
                    return@Button
                }
                scope.launch {
                    taking = true
                    note = ""
                    try {
                        if (!routed()) return@launch
                        val active = manager.boomState()
                        if (active == null) {
                            note = tr("Box antwortet nicht", "Speaker did not respond")
                            return@launch
                        }
                        if (active && audio.isMusicActive) {
                            note = tr("Hier läuft bereits Musik.", "Music is already playing locally.")
                            return@launch
                        }
                        if (active) {
                            var busy = manager.boomState(pause = true)
                            for (attempt in 1..6) {
                                if (busy != true) break
                                delay(450)
                                busy = manager.boomState()
                            }
                            if (busy != false) {
                                note = tr(
                                    "Pause nicht bestätigt. Bitte an der anderen Quelle pausieren.",
                                    "Pause unconfirmed. Pause on the other source.",
                                )
                                return@launch
                            }
                        }
                        if (!routed() || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                            audio.dispatchMediaKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY))
                        }
                        delay(1200)
                        note = if (routed() && audio.isMusicActive && manager.boomState() == true) {
                            tr("Lokale Wiedergabe aktiv", "Local playback active")
                        } else {
                            tr("Bitte Musik in deiner App starten.", "Start music in your player.")
                        }
                    } catch (_: SecurityException) {
                        note = tr("Android hat die Mediensteuerung abgelehnt.", "Media control unavailable.")
                    } finally {
                        taking = false
                    }
                }
            }) {
                Text(
                    if (taking) {
                        "…"
                    } else if (local) {
                        tr("Hier übernehmen", "Play here")
                    } else {
                        tr("Ausgabe wählen", "Select output")
                    },
                )
            }
        }
        if (!demo) OtherSource(manager, taking, { taking = it }, { note = it })
        if (note.isNotEmpty()) Text(note, fontSize = 13.sp, color = dim)
        if (!demo &&
            manager.model == "SoundcoreA3118"
        ) {
            ConfirmSpeakerOff { manager.setSettingValues(listOf("powerOff" to true.toValue())) }
        }
    }
}

@Composable
internal fun ConfirmSpeakerOff(execute: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Glyph("power", blue, 18)
        Text(tr("  Lautsprecher ausschalten", "  Power off speaker"))
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(tr("Motion Boom ausschalten?", "Power off Motion Boom?")) },
            text = {
                Text(
                    tr(
                        "Alle Verbindungen werden getrennt. Zum Einschalten die Taste an der Box drücken.",
                        "All links will disconnect. Use the speaker button to turn it back on.",
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    open = false
                    execute()
                }) { Text(tr("Ausschalten", "Power off")) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(tr("Abbrechen", "Cancel")) } },
        )
    }
}
