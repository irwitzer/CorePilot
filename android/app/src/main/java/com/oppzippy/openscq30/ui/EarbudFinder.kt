package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class FinderRequest(val right: Boolean) {
    val stop = CompletableDeferred<Unit>()
    var active by mutableStateOf(false)
    var stopping by mutableStateOf(false)
        private set

    fun finish() {
        stopping = true
        stop.complete(Unit)
    }
}

@Composable
internal fun EarbudFinder(name: String, locate: suspend (FinderRequest) -> Boolean?) {
    var search by remember { mutableStateOf<FinderRequest?>(null) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var unconfirmed by remember { mutableStateOf(false) }
    var resumed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val left = tr("Links", "Left")
    val right = tr("Rechts", "Right")
    val warning = tr(
        "Stopp nicht bestätigt. Hörer erst wieder einsetzen, wenn sie still sind.",
        "Stop unconfirmed. Keep the earbuds out until silent.",
    )
    LifecycleResumeEffect(name) {
        resumed = true
        onPauseOrDispose {
            resumed = false
            search?.finish()
        }
    }
    Block {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Glyph("focus", blue, 21)
            Column(Modifier.weight(1f)) {
                Text(tr("Gerät finden", "Find device"), color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(name, color = dim, fontSize = 12.sp)
            }
        }
        Text(
            tr(
                "Lauter Suchton. Beide Hörer herausnehmen und Abstand halten.",
                "Loud tone. Remove both earbuds and keep your distance.",
            ),
            color = MaterialTheme.colorScheme.error,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (isRight in listOf(false, true)) {
                val selected = search?.right == isRight
                OutlinedButton(
                    onClick = {
                        val running = search
                        if (running != null) {
                            if (running.right == isRight) running.finish()
                            return@OutlinedButton
                        }
                        if (!resumed) return@OutlinedButton
                        val request = FinderRequest(isRight)
                        search = request
                        result = null
                        unconfirmed = false
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            val cancellation = launch(start = CoroutineStart.UNDISPATCHED) {
                                try {
                                    kotlinx.coroutines.awaitCancellation()
                                } finally {
                                    request.finish()
                                }
                            }
                            // Disposal signals stop synchronously. Keep the original device until the
                            // bounded verification finishes so we can warn even after navigation.
                            withContext(NonCancellable) {
                                result = try {
                                    locate(request)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    null
                                } finally {
                                    cancellation.cancel()
                                    request.finish()
                                    search = null
                                }
                                unconfirmed = result == null
                                if (!resumed && unconfirmed) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "$name · $warning",
                                        android.widget.Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        }
                    },
                    enabled = resumed && (search == null || (selected && search?.stopping == false)),
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.errorContainer else tint,
                        contentColor = if (selected) MaterialTheme.colorScheme.onErrorContainer else blue,
                    ),
                    border = null,
                ) {
                    Text(
                        if (selected) {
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
            search?.stopping == true -> Text(tr("Suchton endet …", "Stopping tone …"), color = mint)

            search?.active == true -> Text(tr("Suchton läuft …", "Playing tone …"), color = mint)

            search != null -> Text(tr("Suchton wird gestartet …", "Starting tone …"), color = mint)

            unconfirmed -> Text(warning, color = MaterialTheme.colorScheme.error)

            result == true -> Text(tr("Suchton beendet", "Tone stopped"), color = mint)

            result == false -> Text(
                tr(
                    "Start nicht bestätigt. Suchstatus prüfen.",
                    "Start unconfirmed. Check the finder status.",
                ),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
