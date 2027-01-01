package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun EarbudFinder(name: String, locate: suspend (Boolean) -> Boolean) {
    var side by remember { mutableStateOf<Boolean?>(null) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val left = tr("Links", "Left")
    val right = tr("Rechts", "Right")
    LifecycleResumeEffect(name) {
        onPauseOrDispose { side = null }
    }
    Block {
        Text(tr("Gerät finden", "Find device"), fontWeight = FontWeight.Bold)
        Text(name, color = dim)
        Text(
            tr(
                "Lauter Suchton. Beide Hörer herausnehmen und Abstand halten.",
                "Loud tone. Remove both earbuds and keep your distance.",
            ),
            color = MaterialTheme.colorScheme.error,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (isRight in listOf(false, true)) {
                OutlinedButton(onClick = {
                    if (running) {
                        side = null
                        return@OutlinedButton
                    }
                    side = isRight
                    running = true
                    result = null
                    scope.launch {
                        try {
                            while (side == isRight) {
                                if (!locate(isRight)) {
                                    result = false
                                    break
                                }
                                if (side != null) delay(350)
                            }
                            if (result == null) result = true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            result = false
                        } finally {
                            side = null
                            running = false
                        }
                    }
                }, enabled = !running || side == isRight, modifier = Modifier.weight(1f)) {
                    Text(
                        if (side == isRight) {
                            tr("Stopp", "Stop")
                        } else if (isRight) {
                            right
                        } else {
                            left
                        },
                    )
                }
            }
        }
        when {
            running && side == null -> Text(tr("Suchton endet …", "Stopping tone …"), color = mint)

            running -> Text(tr("Suchton läuft …", "Playing tone …"), color = mint)

            result == true -> Text(tr("Suchton beendet", "Tone stopped"), color = mint)

            result == false -> Text(
                tr(
                    "Suchton oder Stopp nicht bestätigt. Hörer erst wieder einsetzen, wenn sie still sind.",
                    "Tone or stop unconfirmed. Keep the earbuds out until silent.",
                ),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
