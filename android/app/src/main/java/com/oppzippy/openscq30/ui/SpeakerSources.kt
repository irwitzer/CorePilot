package com.oppzippy.openscq30.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaRouter2
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.oppzippy.openscq30.BuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun String.isPilotSpeaker() = this == "SoundcoreA3118" || this == "SoundcoreA31B1"

internal fun chooseOutput(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 34 && runCatching {
            MediaRouter2.getInstance(context).showSystemOutputSwitcher()
        }.getOrDefault(false)
    ) {
        return true
    }
    return runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }.isSuccess
}

// Debug helper polls via an already authorized ADB connection. No listening network port.
// A play request is single-use, short-lived and scoped to the visible device and host.
private class Desktop(val model: String, val lifecycle: Lifecycle) : BroadcastReceiver() {
    var name by mutableStateOf("")
    var playing by mutableStateOf(false)
    var seen = 0L
    var requestHost = ""
    var request = 0L
    var sent = 0L
    var result: Boolean? = null
    fun visible() = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    fun ready() = name.isNotEmpty() && visible() && SystemClock.elapsedRealtime() - seen < 5000
    override fun onReceive(context: Context, intent: Intent) {
        if (!isOrderedBroadcast || !visible() || intent.getStringExtra("model") != model) return
        val host = intent.getStringExtra("host") ?: return
        if (!host.matches(Regex("[a-zA-Z0-9._-]{1,48}")) || (ready() && host != name)) return
        val now = SystemClock.elapsedRealtime()
        name = host
        seen = now
        playing = intent.getBooleanExtra("playing", false)
        if (sent != 0L && intent.getStringExtra("ack") == sent.toString()) {
            result = intent.getBooleanExtra("ok", false)
            sent = 0L
        }
        if (host == requestHost && !playing && request != 0L && now - request < 4000) {
            sent = request
            request = 0L
            resultData = "play-$sent"
        } else {
            resultData = "ready"
        }
    }
}

@Composable
internal fun OtherSource(
    manager: DeviceSettingsManager,
    taking: Boolean,
    setTaking: (Boolean) -> Unit,
    report: (String) -> Unit,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val prefs = pilotPreferences()
    val key = "speaker-source-" + manager.address
    var alias by remember(key) { mutableStateOf(prefs.getString(key, "").orEmpty()) }
    var editing by remember { mutableStateOf(false) }
    val pc = remember(manager, owner) { Desktop(manager.model, owner.lifecycle) }
    val scope = rememberCoroutineScope()
    var online by remember(pc) { mutableStateOf(false) }
    if (BuildConfig.BUILD_TYPE == "debug" && Build.VERSION.SDK_INT >= 33) {
        DisposableEffect(pc, context) {
            context.registerReceiver(
                pc,
                IntentFilter(context.packageName + ".SPEAKER_POLL"),
                "android.permission.DUMP",
                null,
                Context.RECEIVER_EXPORTED,
            )
            onDispose { context.unregisterReceiver(pc) }
        }
        LaunchedEffect(pc) {
            while (true) {
                online = pc.ready()
                delay(500)
            }
        }
    }
    val name = if (online) pc.name else alias.ifBlank { tr("Andere Quelle", "Other source") }
    val start = tr("Wiedergabe auf der anderen Quelle starten.", "Start playback on the other source.")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, maxLines = 1)
            Text(
                if (online &&
                    pc.playing
                ) {
                    tr("PC spielt", "Playing on PC")
                } else if (online) {
                    tr("PC-Helfer verfügbar", "PC helper available")
                } else {
                    tr("Manueller Wechsel", "Manual handoff")
                },
                color = dim,
                fontSize = 12.sp,
            )
        }
        if (!online) TextButton(onClick = { editing = true }) { Text(tr("Name", "Name")) }
        OutlinedButton(enabled = !taking && !(online && pc.playing), onClick = {
            scope.launch {
                setTaking(true)
                report("")
                val host = pc.name.takeIf { online && pc.ready() }
                try {
                    val playing = manager.boomState()
                    if (playing == null || (playing && manager.boomState(pause = true) != false)) {
                        report(tr("Pause nicht bestätigt", "Pause unconfirmed"))
                        return@launch
                    }
                    if (host == null || !pc.ready() || host != pc.name) {
                        report(start)
                        return@launch
                    }
                    pc.requestHost = host
                    pc.result = null
                    pc.request = SystemClock.elapsedRealtime()
                    for (i in 1..30) {
                        delay(200)
                        if (pc.result != null || !pc.visible()) break
                    }
                    report(
                        if (pc.result == true && manager.boomState() == true) {
                            tr("Wiedergabe am PC bestätigt", "PC playback confirmed")
                        } else {
                            start
                        },
                    )
                } finally {
                    pc.request = 0L
                    pc.sent = 0L
                    setTaking(false)
                }
            }
        }) {
            Text(
                if (online &&
                    pc.playing
                ) {
                    tr("Am PC", "On PC")
                } else if (online) {
                    tr("Zum PC", "Play on PC")
                } else {
                    tr("Wiedergabe freigeben", "Release playback")
                },
            )
        }
    }
    if (editing) {
        var draft by remember { mutableStateOf(alias) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(tr("Andere Quelle benennen", "Name other source")) },
            text = {
                OutlinedTextField(
                    draft,
                    { draft = it.take(32) },
                    singleLine = true,
                    supportingText = {
                        Text(tr("Nur als Merkhilfe. Keine Kopplung.", "Label only. Does not pair devices."))
                    },
                )
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(tr("Abbrechen", "Cancel")) } },
            confirmButton = {
                TextButton(onClick = {
                    alias = draft.trim()
                    prefs.edit().putString(key, alias).apply()
                    editing = false
                }) { Text(tr("Speichern", "Save")) }
            },
        )
    }
}
