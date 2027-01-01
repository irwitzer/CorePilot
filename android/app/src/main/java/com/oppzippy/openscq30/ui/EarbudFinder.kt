package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun EarbudFinder(name: String, locate: suspend (Boolean) -> Boolean) {
    var side by remember { mutableStateOf<Boolean?>(null) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val left = tr("Links", "Left")
    val right = tr("Rechts", "Right")
    Block {
        Text(tr("Gerät finden", "Find device"), fontWeight = FontWeight.Bold)
        Text(name, color = dim)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (isRight in listOf(false, true)) {
                OutlinedButton(onClick = { side = isRight }, enabled = !running, modifier = Modifier.weight(1f)) {
                    Text(if (isRight) right else left)
                }
            }
        }
        when {
            running -> Text(tr("Suchton wird geprüft …", "Checking tone …"), color = mint)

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
    side?.let { selected ->
        AlertDialog(
            onDismissRequest = { side = null },
            title = { Text(name + " · " + if (selected) right else left) },
            text = {
                Text(
                    tr(
                        "Lauter Suchton für eine Sekunde. Beide Hörer aus den Ohren nehmen und Abstand halten.",
                        "Loud tone for one second. Remove both earbuds and keep your distance.",
                    ),
                )
            },
            dismissButton = { TextButton(onClick = { side = null }) { Text(tr("Abbrechen", "Cancel")) } },
            confirmButton = {
                Button(onClick = {
                    if (running || side == null) return@Button
                    running = true
                    side = null
                    result = null
                    scope.launch {
                        try {
                            result = locate(selected)
                        } catch (
                            e: CancellationException,
                        ) {
                            throw e
                        } catch (_: Exception) {
                            result = false
                        } finally {
                            running = false
                        }
                    }
                }) { Text(tr("Suchton starten", "Play tone")) }
            },
        )
    }
}
