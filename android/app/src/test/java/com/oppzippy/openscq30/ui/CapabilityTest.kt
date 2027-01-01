package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.ui.deviceselection.AudioField
import com.oppzippy.openscq30.ui.deviceselection.AudioKind
import com.oppzippy.openscq30.ui.deviceselection.CapabilityReport
import com.oppzippy.openscq30.ui.deviceselection.ModelIndex
import com.oppzippy.openscq30.ui.deviceselection.Reading
import com.oppzippy.openscq30.ui.deviceselection.ScanPhase
import com.oppzippy.openscq30.ui.deviceselection.StandardProfile
import com.oppzippy.openscq30.ui.deviceselection.audioKind
import com.oppzippy.openscq30.ui.deviceselection.audioServices
import com.oppzippy.openscq30.ui.deviceselection.exportEvidence
import com.oppzippy.openscq30.ui.deviceselection.standardProfile
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CapabilityTest {
    @Test fun t27_publicReportOnlyContainsApprovedFieldNames() {
        val privateId = UUID.randomUUID()
        val report = CapabilityReport(
            services = setOf(privateId),
            readings = listOf(Reading(AudioField.MODEL, "Sensitive"), Reading(AudioField.VOLUME, "Private")),
        )
        val preview = exportEvidence(report, 1u, services = true, fields = true)
        assertTrue("MODEL" in preview)
        assertTrue(listOf(privateId.toString(), "Sensitive", "VOLUME", "Private").none { it in preview })
        assertTrue("MODEL" !in exportEvidence(report, 1u, services = true, fields = false))
        assertEquals(AudioKind.SPEAKER, audioKind("ACTON BLUETOOTH", false))
    }

    @Test fun standardRolesMatchOnlyLiveExactSetsAndConsistentEvidence() {
        for (reference in StandardProfile.entries) {
            val report = CapabilityReport(phase = ScanPhase.PARTIAL, services = reference.services, sdp = true)
            val label = reference.label
            assertEquals(reference, report.standardProfile(label, true))
            assertNull(report.standardProfile("$label Plus", true))
            assertNull(report.standardProfile(label, false))
            assertNull(report.copy(sdp = false).standardProfile(label, true))
            assertNull(report.copy(phase = ScanPhase.CANCELLED).standardProfile(label, true))
            assertNull(report.copy(services = reference.services + UUID.randomUUID()).standardProfile(label, true))
            val mismatch = report.copy(readings = listOf(Reading(AudioField.MODEL, "Other")))
            assertNull(mismatch.standardProfile(label, true))
            assertTrue("Conflict" in exportEvidence(report, 1u, false, false, "Conflict"))
            assertTrue(label !in exportEvidence(report, 1u, true, true, label))
        }
        val acton = CapabilityReport(ScanPhase.DONE, StandardProfile.ACTON.services, true)
        assertNull(acton.standardProfile("Philips TAT1209", true))
    }

    @Test fun ambiguousModelsRequireManualSelection() {
        val models = ModelIndex(mapOf("Alpha" to "Soundcore One", "Beta" to "One", "Gamma" to "One+"))
        assertNull(models.match("Soundcore ONE"))
        assertNull(models.match("other"))
        assertEquals("Gamma", models.match("one +"))
        assertEquals("Alpha", models.match("ALPHA"))
    }

    @Test fun exactServiceIdsOnly() {
        val privateId = UUID.fromString("abcd110b-0000-1000-8000-00805f9b34fb")
        val sink = UUID.fromString("0000110b-0000-1000-8000-00805f9b34fb")
        assertEquals(32, audioServices.size)
        assertEquals(8, AudioField.entries.size)
        val report = CapabilityReport(services = setOf(sink, privateId), gatt = setOf(sink))
        assertEquals(setOf(sink), report.known.keys)
        assertEquals(setOf(privateId), report.other)
        assertTrue(report.readings.isEmpty())
    }

    @Test fun rejectsBadBatteryAndVolume() {
        with(AudioField.BATTERY) {
            assertEquals("0 %", decode(byteArrayOf(0)))
            assertEquals("100 %", decode(byteArrayOf(100)))
            for (bad in listOf(
                byteArrayOf(),
                byteArrayOf(101),
                byteArrayOf(-1),
                byteArrayOf(1, 0),
            )) {
                assertNull(decode(bad))
            }
        }
        with(AudioField.VOLUME) {
            assertEquals("255 / 255 · Mute", decode(byteArrayOf(-1, 1, 17)))
            assertNull(decode(byteArrayOf(42, 2, 0)))
            assertNull(decode(byteArrayOf(42)))
        }
    }

    @Test fun validatesPnpAndText() {
        val raw = byteArrayOf(2, 0x34, 0x12, 0x78, 0x56, 1, 0)
        assertEquals("USB 1234 / 5678 / 0001", AudioField.PRODUCT.decode(raw))
        raw[0] = 0
        assertNull(AudioField.PRODUCT.decode(raw))
        assertEquals("Test", AudioField.MODEL.decode(" Test\u0000".toByteArray()))
        for (bad in listOf("", "a\nb", "a\u202Eb", "a".repeat(97))) {
            assertNull(AudioField.MODEL.decode(bad.toByteArray()))
        }
        assertNull(AudioField.FIRMWARE.decode(byteArrayOf(-1)))
    }

    @Test fun fallbackArtworkDoesNotSelectDriver() {
        assertEquals(AudioKind.SPEAKER, audioKind("Unknown", true))
        assertEquals(AudioKind.SPEAKER, audioKind("Portable Speaker", false))
        assertEquals(AudioKind.EARBUDS, audioKind("TWS 2026", false))
        assertEquals(AudioKind.HEADPHONES, audioKind("Headphones", false))
    }
}
