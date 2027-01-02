package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.lib.wrapper.Setting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceReadingsTest {
    @Test
    fun translatedReadingsRefreshOnLanguageChangeWithoutADeviceNotification() {
        var language = java.util.Locale.ENGLISH
        var reads = 0
        val snapshot = DeviceSnapshot(kotlinx.coroutines.flow.MutableStateFlow(0), { language }) {
            reads++
            listOf(language.language)
        }
        assertEquals(listOf("en"), snapshot.current())
        language = java.util.Locale.GERMAN
        assertEquals(listOf("de"), snapshot.current())
        assertEquals(listOf("de"), snapshot.current())
        assertEquals(2, reads)
    }

    @Test
    fun dragFollowsTheOffsetEvenWhenReversing() {
        val offsets = listOf(1600, 1000, 800, 600, 800, 400, 200, 150)
        assertEquals(
            listOf(0f, 0f, .25f, .5f, .25f, .75f, 1f, 1f),
            offsets.map { infoExpansion(it.toFloat(), 2000, 1800) },
        )
        assertEquals(0f, infoExpansion(Float.NaN, 0, 0))
        assertEquals(0f, infoExpansion(120f, 1000, 300))
    }

    private fun reading(key: String, raw: String, label: String = raw) = key to Setting.InformationSetting(raw, label)

    @Test
    fun selectShowsSegmentsOnlyWhenNoAndroidPercentageIsAvailable() {
        fun read(step: String, system: Int? = null, model: String = "SoundcoreA31B1") =
            deviceReadings(listOf(reading("batteryLevel", step)), false, system, model).cells.singleOrNull()
        for (step in 0..5) {
            assertEquals(step, read("$step")?.segments)
            assertNull(read("$step")?.percent)
        }
        assertEquals("5 / 5", read("5")?.label)
        assertNull(read("6"))
        assertNull(read("5", model = "other"))
        assertEquals(91, read("5", 91)?.percent)
        assertNull(read("5", 91)?.segments)
        assertEquals(60, read("3/5", 91)?.percent)
    }

    @Test
    fun leftAndRightStayPairedWithTheirOwnStatus() {
        val result = deviceReadings(
            listOf(
                reading("batteryLevelRight", "1/5"),
                reading("caseBatteryLevel", "0/5"),
                reading("isChargingLeft", "yes", "Charging"),
                reading("serialNumber", "serial"),
                reading("batteryLevelLeft", "4/5"),
                reading("isChargingRight", "no", "Idle"),
            ),
            false,
        )
        assertEquals(listOf(80, 20, 0), result.cells.map { it.percent })
        assertEquals(listOf("Charging", "Idle", null), result.cells.map { it.charging })
        assertEquals(listOf("serialNumber" to "serial"), result.facts)
    }

    @Test
    fun singleBatteryAndMissingValuesDoNotInventEarbuds() {
        val cell = deviceReadings(listOf(reading("batteryLevel", "4/0", "Unavailable")), false).cells.single()
        assertNull(cell.percent)
        assertEquals("Unavailable", cell.label)
        val missing = deviceReadings(listOf(reading("isCharging", "yes", "Charging")), false)
        assertEquals(emptyList<CellReading>(), missing.cells)
        assertEquals(listOf("isCharging" to "Charging"), missing.facts)
    }
}
