package com.oppzippy.openscq30.ui.deviceselection

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.oppzippy.openscq30.ui.tr
import java.util.UUID

/**
 * Passive SDP references from the tablet. A match explains the available standard
 * roles. It never authenticates the device, opens SPP or selects a vendor driver.
 */
internal enum class StandardProfile(val label: String, val services: Set<UUID>) {
    ACTON("ACTON BLUETOOTH", setOf(sig(0x110b), sig(0x110e))),
    TAT1209("Philips TAT1209", setOf(sig(0x1101), sig(0x110b), sig(0x110e), sig(0x111e))),
}

internal fun CapabilityReport.standardProfile(label: String, live: Boolean): StandardProfile? {
    if (!live || !sdp || phase !in setOf(ScanPhase.DONE, ScanPhase.PARTIAL)) return null
    val model = value(AudioField.MODEL)
    val maker = value(AudioField.MAKER)
    return StandardProfile.entries.singleOrNull { profile ->
        val normalized = profile.label.filterNot(Char::isWhitespace)
        val name = label.filterNot(Char::isWhitespace)
        val match = profile.services == services && normalized.equals(name, true)
        val modelMatches = model.isBlank() || model.equals(profile.label, true) ||
            (profile == StandardProfile.TAT1209 && model.equals("TAT1209", true)) ||
            (profile == StandardProfile.ACTON && model.equals("ACTON", true))
        val makerMatches = maker.isBlank() || when (profile) {
            StandardProfile.TAT1209 -> maker.equals("Philips", true)
            StandardProfile.ACTON -> maker.equals("Marshall", true)
        }
        match && modelMatches && makerMatches
    }
}

@Composable
private fun Finding(title: String, content: String) {
    Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
    Text(content, style = MaterialTheme.typography.bodyMedium)
}

@Composable
internal fun StandardFindings(report: CapabilityReport, label: String, live: Boolean, learning: Boolean) {
    val profile = report.standardProfile(label, live)
    if (profile != null) {
        Text(
            tr(
                "Name und Standarddienste passen zu ${profile.label}. Modell unbestätigt.",
                "Name and standard services match ${profile.label}. Model unconfirmed.",
            ),
        )
    }
    if (live) {
        Finding(
            tr("Jetzt nutzbar", "Available now"),
            tr(
                "Android-Audio. Play und Pause nur bei eindeutiger Ausgabe.",
                "Android audio. Play and pause require a single output.",
            ),
        )
    }
    val roles = buildList {
        if (sig(0x110b) in report.all) add(tr("Musikempfang", "Media sink"))
        if (sig(0x110e) in report.all) add(tr("Mediensteuerung gemeldet", "Media controls advertised"))
        if (sig(0x111e) in report.all) add(tr("Freisprechen gemeldet", "Hands-free advertised"))
        if (sig(0x1101) in
            report.all
        ) {
            add(tr("Serieller Dienst, Protokoll unbekannt", "Serial service, unknown protocol"))
        }
    }
    if (roles.isNotEmpty()) {
        val fresh = report.sdp && live && report.phase in setOf(ScanPhase.DONE, ScanPhase.PARTIAL)
        val title = if (fresh) tr("Nur Anzeige", "Read only") else tr("Letzter Hinweis", "Previous evidence")
        Finding(title, roles.joinToString(" · "))
    }
    if (learning && live) {
        Finding(
            tr("Mit dir prüfbar", "Guided checks"),
            tr("Wiedergabe und zweite Quelle", "Playback and second source"),
        )
    }
    Finding(
        tr("Noch unbekannt", "Unknown"),
        tr("Geräteeigene Einstellungen und gezielter Quellenwechsel", "Device settings and source switching"),
    )
}
