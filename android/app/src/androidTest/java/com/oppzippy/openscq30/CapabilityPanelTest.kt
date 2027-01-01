package com.oppzippy.openscq30

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.ui.deviceselection.AudioCache
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.AudioField
import com.oppzippy.openscq30.ui.deviceselection.BasicDetails
import com.oppzippy.openscq30.ui.deviceselection.CapabilityPanel
import com.oppzippy.openscq30.ui.deviceselection.CapabilityReport
import com.oppzippy.openscq30.ui.deviceselection.Reading
import com.oppzippy.openscq30.ui.deviceselection.ScanPhase
import com.oppzippy.openscq30.ui.deviceselection.exportEvidence
import com.oppzippy.openscq30.ui.deviceselection.saveEvidence
import com.oppzippy.openscq30.ui.deviceselection.sig
import com.oppzippy.openscq30.ui.tr
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CapabilityPanelTest {
    @get:Rule val compose = createComposeRule()
    private val address = "test-audio-only"
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val cache get() = AudioCache(context, address)

    @After fun cleanup() = cache.clear()

    @Test fun t27_savedDocumentEqualsPreviewAndTruncatesOldContents() {
        val file = java.io.File.createTempFile("report", ".txt", context.cacheDir)
        try {
            file.writeText("old sensitive record".repeat(12))
            val report = CapabilityReport(
                services = setOf(sig(0x110b), java.util.UUID.randomUUID()),
                readings = listOf(Reading(AudioField.MAKER, "private")),
            )
            val preview = exportEvidence(report, 1u, services = true, fields = true, outcome = "Basic")
            check("private" !in preview && "MAKER" in preview)
            assertTrue(saveEvidence(context.contentResolver, android.net.Uri.fromFile(file), preview))
            assertEquals(preview, file.readText())
            assertFalse(saveEvidence(context.contentResolver, android.net.Uri.fromFile(context.cacheDir), preview))
        } finally {
            file.delete()
        }
    }

    @Test fun t28_onlyRealReconnectionAndMatchingRevisionCanConfirmObservations() {
        cache.clear()
        check(!cache.rememberProfile("A31B1", "4.3.6", 1u))
        cache.setPlayback("pending")
        cache.linkChanged(true)
        check(cache.playback() == "pending")
        cache.linkChanged(false)
        cache.linkChanged(true)
        check(cache.playback() == "reconnected")
        cache.setObserved(true)
        cache.setSecondSource(1234L)
        check(!cache.rememberProfile("A31B1", "", 1u))
        assertEquals(1234L, cache.secondSource())
        check(cache.rememberProfile("A31B1", "4.3.7", 1u))
        assertEquals(0L, cache.secondSource())
        check(!cache.observed() && cache.playback() == null)
        cache.setObserved(true)
        check(cache.rememberProfile("A31B1", "4.3.7", 2u))
        check(!cache.observed())
        cache.clear()
        check(cache.profile().isEmpty())
    }

    @Test fun failedControlsKeepTheBasicViewAndRetryAction() {
        var retries = 0
        compose.setContent {
            BasicDetails(
                AudioEntry(address, "Select 4 Go", "Select 4 Go", "SoundcoreA31B1"),
                live = true,
                close = {},
                registered = true,
                retry = { retries++ },
            )
        }
        compose.onNodeWithText(tr("Bluetooth verbunden", "Bluetooth connected")).assertExists()
        compose.onNodeWithText(tr("Funktionen prüfen", "Check capabilities")).assertDoesNotExist()
        compose.onNodeWithText(tr("Steuerung erneut versuchen", "Retry controls")).performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test fun offlineThenOnlineStartsExactlyOnceAndCachesOnlyServices() {
        val live = mutableStateOf(false)
        val count = AtomicInteger()
        val reply = CompletableDeferred<CapabilityReport>()
        cache.schedule()
        compose.setContent {
            CapabilityPanel(address, live.value) { _, _, online, _ ->
                if (!online) {
                    CapabilityReport(phase = ScanPhase.OFFLINE)
                } else {
                    count.incrementAndGet()
                    reply.await()
                }
            }
        }
        compose.runOnIdle {
            assertEquals(0, count.get())
            assertTrue(cache.scheduled())
            live.value = true
        }
        compose.waitUntil(5000) { count.get() == 1 }
        reply.complete(
            CapabilityReport(
                phase = ScanPhase.DONE,
                services = setOf(sig(0x110b)), // Stale Android cache, no SDP response.
                gatt = setOf(sig(0x180f)),
                readings = listOf(Reading(AudioField.BATTERY, "45 %")),
            ),
        )
        compose.waitUntil(5000) { cache.load().all.isNotEmpty() }
        compose.runOnIdle {
            assertEquals(1, count.get())
            assertFalse(cache.scheduled())
            assertEquals(setOf(sig(0x180f)), cache.load().all)
            assertTrue(cache.load().readings.isEmpty())
        }
    }

    @Test fun cancelledSessionCannotReplaceNewObservation() {
        var old: ((CapabilityReport) -> Unit)? = null
        val check = AtomicInteger()
        cache.schedule()
        compose.setContent {
            CapabilityPanel(address, true) { _, _, _, publish ->
                if (check.incrementAndGet() == 1) {
                    old = publish
                    publish(CapabilityReport(ScanPhase.GATT, setOf(sig(0x110b)), sdp = true))
                    awaitCancellation()
                }
                CapabilityReport(ScanPhase.DONE, setOf(sig(0x111e)), sdp = true)
            }
        }
        compose.waitUntil(5000) { old != null }
        compose.onNodeWithText(tr("Vorläufig", "Preliminary"), substring = true).assertExists()
        compose.onNodeWithText(tr("Abbrechen", "Cancel")).performClick()
        compose.onNodeWithText(tr("Funktionen prüfen", "Check capabilities")).performClick()
        compose.waitUntil(5000) { sig(0x111e) in cache.load().services }
        compose.runOnIdle {
            old?.invoke(CapabilityReport(ScanPhase.DONE, setOf(sig(0x1101)), sdp = true))
        }
        compose.onNodeWithText("HFP · Hands-Free").assertExists()
        compose.onNodeWithText("SPP").assertDoesNotExist()
    }

    @Test fun automaticStartAndCancellationReleaseTheSession() {
        val started = CompletableDeferred<Unit>()
        val closed = CompletableDeferred<Unit>()
        cache.schedule()
        compose.setContent {
            CapabilityPanel(address, true) { _, _, _, publish ->
                try {
                    publish(CapabilityReport(phase = ScanPhase.SDP))
                    started.complete(Unit)
                    awaitCancellation()
                } finally {
                    closed.complete(Unit)
                }
            }
        }
        compose.waitUntil(5000) { started.isCompleted }
        compose.onNodeWithText(tr("Abbrechen", "Cancel")).performClick()
        compose.waitUntil(5000) { closed.isCompleted }
        compose.runOnIdle {
            assertFalse(cache.scheduled())
            assertTrue(cache.load().all.isEmpty())
        }
    }
}
