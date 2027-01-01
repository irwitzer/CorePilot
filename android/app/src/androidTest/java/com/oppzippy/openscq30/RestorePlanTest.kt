package com.oppzippy.openscq30

import com.oppzippy.openscq30.ui.settings.ArchiveProtection
import com.oppzippy.openscq30.ui.settings.PasswordRequired
import com.oppzippy.openscq30.ui.settings.planRestore
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlanTest {
    @Test
    fun sixDevicesTwoBondsDoNotShareNamesOrSettings() {
        val devices = (1..6).map { "00:00:00:00:00:0$it" }
        val model = "SoundcoreA3968"
        val rows = JSONArray()
        val profiles = JSONArray()
        val prefs = JSONObject().put("language", "de").put("last", devices.last())
            .put("basic", JSONArray(devices.takeLast(2))).put("devices-order", devices.reversed().joinToString(","))
        for ((i, address) in devices.withIndex()) {
            prefs.put("name-$address", "X20").put("cards-$address", "list$i")
                .put("name-$address-${devices[0]}", "Laptop").put("hidden-cards-$address", JSONArray())
            if (i < 4) {
                rows.put(JSONObject().put("model", model).put("macAddress", address))
                profiles.put(JSONArray().put(address).put(model).put(JSONObject().put("name", "Profile $i")))
            }
        }
        val native = JSONObject().put("devices", rows).put("device_presets", profiles)
        val root = JSONObject().put("native", native.toString()).put("pilot", prefs)
            .put("QuickPresetSlot", JSONArray()).put("FeaturedSettingSlot", JSONArray())
        val result = planRestore(root.toString(), setOf(devices[1], devices[4]))
        assertEquals(6, result.devices.size)
        assertEquals(2, result.devices.count { it.matched })
        val data = JSONObject(result.payload)
        val filtered = JSONObject(data.getString("native"))
        assertEquals(1, filtered.getJSONArray("devices").length())
        val restored = filtered.getJSONArray("device_presets")
        assertEquals(1, restored.length())
        assertEquals(devices[1], restored.getJSONArray(0).getString(0))
        val pilot = data.getJSONObject("pilot")
        assertEquals("de", pilot.getString("language"))
        assertFalse(pilot.has("last"))
        assertEquals("list1", pilot.getString("cards-${devices[1]}"))
        assertFalse(pilot.has("name-${devices[0]}"))
        assertFalse(pilot.has("name-${devices[0]}-${devices[0]}"))
        assertFalse(pilot.has("hidden-cards-${devices[0]}"))
        assertEquals(devices[4], pilot.getJSONArray("basic").getString(0))
        assertEquals("${devices[4]},${devices[1]}", pilot.getString("devices-order"))
    }

    @Test
    fun portableBackupsRequireTheOriginalPassword() {
        val original = """{"name":"Küche"}"""
        val secret = "Example passphrase".toCharArray()
        val bytes = ArchiveProtection.export(original, secret)
        assertFalse(String(bytes).contains("Küche"))
        assertTrue(runCatching { ArchiveProtection.import(bytes, null) }.exceptionOrNull() is PasswordRequired)
        assertTrue(runCatching { ArchiveProtection.import(bytes, "another password".toCharArray()) }.isFailure)
        assertEquals(original, ArchiveProtection.import(bytes, secret))
        assertEquals(original, ArchiveProtection.import(ArchiveProtection.export(original, null), null))
    }
}
