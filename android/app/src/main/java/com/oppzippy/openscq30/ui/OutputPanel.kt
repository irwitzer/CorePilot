package com.oppzippy.openscq30.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    Surface(Modifier.widthIn(max = 414.dp).fillMaxWidth(), color = paper, shape = RoundedCornerShape(28.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "OwlSwitch",
                Modifier.padding(start = 10.dp, top = 6.dp),
                color = mint,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                tr("Audioausgabe", "Audio output"),
                Modifier.padding(start = 10.dp, bottom = 8.dp),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall,
            )
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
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
                    val shape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(
                            shape,
                        ).background(if (current) mint.copy(alpha = .12f) else Color.Transparent)
                            .semantics {
                                selected = current
                            }.clickable(enabled = pending == null) {
                                select(item.id)
                            }.heightIn(min = 66.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            if (item.image !=
                                null
                            ) {
                                Image(painterResource(item.image), null, Modifier.size(44.dp))
                            } else if (item.icon == "phone" || item.icon == "tablet") {
                                LocalOutputArtwork(tablet = item.icon == "tablet")
                            } else {
                                Glyph(item.icon, if (current) mint else dim, 26)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.name,
                                color = if (current) mint else ink,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val status = when {
                                error -> tr("Wechsel fehlgeschlagen", "Switch failed")
                                busy -> tr("Wird gewechselt …", "Switching …")
                                current -> tr("Aktive Ausgabe", "Active output")
                                item.id !in direct -> tr("In Android auswählen", "Select in Android")
                                else -> null
                            }
                            if (status !=
                                null
                            ) {
                                Text(
                                    status,
                                    color = if (error) MaterialTheme.colorScheme.error else dim,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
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
            TextButton(
                onClick = system,
                enabled = pending == null,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(tr("In Android öffnen", "Open in Android"))
            }
        }
    }
}
