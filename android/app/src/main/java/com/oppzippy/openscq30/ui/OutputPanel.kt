package com.oppzippy.openscq30.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal data class OutputItem(val id: String, val name: String, val icon: String, val image: Int? = null)

@Composable
internal fun OutputPanel(
    items: List<OutputItem>,
    active: String?,
    direct: Set<String>,
    pending: String?,
    failed: String?,
    system: () -> Unit,
    select: (String) -> Unit,
) {
    ControlCenterPanel(
        brand = androidx.compose.ui.res.stringResource(com.oppzippy.openscq30.R.string.output_tile),
        title = tr("Audioausgabe", "Audio output"),
        footer = {
            TextButton(onClick = system, enabled = pending == null) {
                Text(tr("In Android öffnen", "Open in Android"))
            }
        },
    ) {
        if (items.isEmpty()) {
            Text(tr("Keine Ausgabe verfügbar", "No output available"), Modifier.padding(12.dp), color = dim)
        }
        if (failed != null && items.isNotEmpty() && items.none { it.id == failed }) {
            Text(
                tr("Ausgabe nicht mehr verfügbar", "Output no longer available"),
                Modifier.padding(12.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        for (item in items) {
            val current = item.id == active
            val busy = item.id == pending
            val error = !current && item.id == failed
            ControlCenterRow(
                name = item.name,
                icon = item.icon,
                image = item.image,
                highlighted = current,
                modifier = Modifier.semantics { selected = current },
                enabled = pending == null,
                error = error,
                status = when {
                    error -> tr("Wechsel fehlgeschlagen", "Switch failed")
                    busy -> tr("Wird gewechselt …", "Switching …")
                    current -> tr("Aktive Ausgabe", "Active output")
                    item.id !in direct -> tr("In Android auswählen", "Select in Android")
                    else -> null
                },
                onClick = { select(item.id) },
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(32.dp), color = mint, strokeWidth = 2.dp)
                when {
                    error -> Glyph("output", MaterialTheme.colorScheme.error)
                    current || busy -> Glyph("output", mint, 20)
                    else -> Glyph("next", dim, 17)
                }
            }
        }
    }
}
