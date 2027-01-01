package com.oppzippy.openscq30.ui.deviceselection

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.oppzippy.openscq30.ui.audioLinks
import com.oppzippy.openscq30.ui.tr
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay

private enum class Check { PLAYBACK, SECOND_SOURCE }

/** One voluntary observation at a time. Neither task starts audio or sends a device command. */
@Composable
internal fun GuidedChecks(address: String, cache: AudioCache, listAvailable: Boolean) {
    val media by androidx.compose.runtime.rememberUpdatedState(audioLinks())
    if (address.uppercase() !in media.orEmpty()) {
        Text(tr("Eine Medienverbindung ist erforderlich.", "A media connection is required."))
        return
    }
    var task by remember(address, listAvailable) { mutableStateOf<Check?>(null) }
    var observed by remember(address) { mutableStateOf(cache.secondSource()) }
    when (task) {
        null -> {
            OutlinedButton(onClick = { task = Check.PLAYBACK }) {
                Text(tr("Wiedergabe untersuchen", "Test playback"))
            }
            if (!listAvailable) {
                if (observed > 0) {
                    val timestamp = DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                    ).format(Date(observed))
                    Text(tr("Zwei Quellen von dir bestätigt", "Two sources confirmed by you") + " · $timestamp")
                    Text(tr("Quellenliste und Wechsel ungeprüft.", "Source list and switching unverified."))
                    TextButton(onClick = {
                        cache.setSecondSource(0)
                        observed = 0
                    }) { Text(tr("Beobachtung entfernen", "Remove observation")) }
                } else {
                    OutlinedButton(onClick = { task = Check.SECOND_SOURCE }) {
                        Text(tr("Zweite Quelle prüfen", "Check a second source"))
                    }
                }
            }
        }

        Check.PLAYBACK -> PlaybackTrial(address, cache)

        Check.SECOND_SOURCE -> {
            LifecycleResumeEffect(address) {
                onPauseOrDispose { task = null }
            }
            LaunchedEffect(address) {
                delay(70_000)
                task = null
            }
            Text(tr("Dieses Android-Gerät ist für Medien verbunden.", "This Android device is connected for media."))
            Text(
                tr(
                    "Prüfe am zweiten Gerät, ob dasselbe Audiogerät dort gleichzeitig für Medien verbunden ist. " +
                        "Eine gespeicherte Kopplung genügt nicht.",
                    "Verify a simultaneous media connection to the same product on the other device. " +
                        "Pairing alone is insufficient.",
                ),
            )
            OutlinedButton(onClick = {
                if (address.uppercase() in media.orEmpty()) {
                    observed = System.currentTimeMillis()
                    cache.setSecondSource(observed)
                }
                task = null
            }) { Text(tr("Beide gleichzeitig verbunden", "Both connected at once")) }
        }
    }
    if (task != null) {
        TextButton(onClick = { task = null }) { Text(tr("Prüfung beenden", "End check")) }
    }
}
