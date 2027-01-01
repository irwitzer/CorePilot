package com.oppzippy.openscq30.ui.deviceselection

import android.bluetooth.BluetoothManager
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.oppzippy.openscq30.lib.bindings.comparePlayback
import com.oppzippy.openscq30.ui.a2dp
import com.oppzippy.openscq30.ui.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch

/** The user changes playback. We only observe Android, which cannot establish device-side control.
 * Leaving the screen or changing route invalidates the run. Only the local outcome is stored.
 */
@Composable
internal fun PlaybackTrial(address: String, cache: AudioCache) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val adapter = remember(context) { context.getSystemService(BluetoothManager::class.java)?.adapter } ?: return
    val profile by remember(adapter) { adapter.a2dp(context).catch { emit(null) } }.collectAsState(null)
    val noRoute = tr("Ausgabe gewechselt oder unklar", "Output changed or ambiguous")
    var running by remember(address) { mutableStateOf(false) }
    var samples by remember(address) { mutableStateOf(emptyList<Boolean>()) }
    var note by remember(address) { mutableStateOf<String?>(null) }
    var confirmed by remember(address) { mutableStateOf(cache.observed()) }
    var pending by remember(address) { mutableStateOf(cache.playback() != null) }
    val expected = listOf(false, false, true, false, false, true, false)
    fun stop(text: String?) {
        running = false
        samples = emptyList()
        note = text
    }
    if (running) {
        val evidence = remember(address) { PlaybackEvidence(address.uppercase()) }
        var state by remember { mutableStateOf(PlaybackSample.SETTLING) }
        LaunchedEffect(address, owner, profile) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                try {
                    repeat(140) {
                        state = evidence.read(context, profile)
                        if (state == PlaybackSample.INVALID) {
                            stop(noRoute)
                            return@repeatOnLifecycle
                        }
                        delay(500)
                    }
                    stop(tr("Zeit abgelaufen", "Time limit reached"))
                } finally {
                    if (running) stop(tr("Prüfung unterbrochen", "Check interrupted"))
                }
            }
        }
        val step = samples.size
        Text(tr("Wiedergabe · Messung ", "Playback · Sample ") + "${step + 1} / 7")
        Text(
            when {
                step == 1 || step == 4 -> tr("Pausiert lassen, Kontrollmessung.", "Leave paused for a control reading.")
                expected[step] -> tr("Extern Wiedergabe starten.", "Start playback externally.")
                else -> tr("Extern pausieren.", "Pause externally.")
            },
        )
        val stable = state == PlaybackSample.PLAYING || state == PlaybackSample.PAUSED
        OutlinedButton(enabled = stable, onClick = {
            val current = evidence.read(context, profile)
            if (current == PlaybackSample.INVALID) {
                stop(noRoute)
            } else if (current != state || !stable) {
                note = tr("Status ändert sich, bitte kurz warten.", "Status changing, please wait.")
            } else {
                // Capture measured values including mismatches. Quiet samples must also be able to fail.
                val observed = current == PlaybackSample.PLAYING
                note =
                    if (observed) {
                        tr(
                            "Erfasst · Wiedergabe",
                            "Recorded · Playing",
                        )
                    } else {
                        tr("Erfasst · Pause", "Recorded · Paused")
                    }
                samples = samples + observed
                if (samples.size == expected.size) {
                    if (!samples.first() && comparePlayback(samples)) {
                        if (cache.playback() == "reconnected") {
                            cache.setObserved(true)
                            confirmed = true
                            cache.setPlayback(null)
                            pending = false
                        } else {
                            cache.setPlayback("pending")
                            pending = true
                        }
                        stop(null)
                    } else {
                        stop(tr("Kein eindeutiges Muster", "No consistent pattern"))
                    }
                }
            }
        }) {
            Text(
                when (state) {
                    PlaybackSample.PLAYING -> tr("Wiedergabe erfassen", "Record playing")
                    PlaybackSample.PAUSED -> tr("Pause erfassen", "Record paused")
                    else -> tr("Status wird geprüft …", "Checking state …")
                },
            )
        }
        TextButton(onClick = { stop(null) }) { Text(tr("Abbrechen", "Cancel")) }
    } else {
        Text(
            tr(
                "Lab · Nur Android-Wiedergabe beobachten. Keine automatische Wiedergabe.",
                "Lab · Observe Android playback only. No automatic playback.",
            ),
        )
        if (confirmed) {
            Text(
                tr(
                    "Nach Wiederverbindung beobachtet. Gerätebefehl ungeprüft.",
                    "Observed after reconnection. Device command unverified.",
                ),
            )
        }
        if (pending) {
            Text(
                tr(
                    "Muster erkannt. Nach Wiederverbindung erneut prüfen.",
                    "Pattern observed. Repeat after reconnecting.",
                ),
            )
        }
        val ready = profile != null && !confirmed && (!pending || cache.playback() == "reconnected")
        OutlinedButton(enabled = ready, onClick = {
            samples = emptyList()
            note = null
            running = true
        }) { Text(tr("Messung starten", "Start measurement")) }
        if (confirmed || pending) {
            TextButton(onClick = {
                cache.setPlayback(null)
                cache.setObserved(false)
                pending = false
                confirmed = false
            }) { Text(tr("Beobachtung entfernen", "Remove observation")) }
        }
    }
    note?.let { Text(it) }
}
