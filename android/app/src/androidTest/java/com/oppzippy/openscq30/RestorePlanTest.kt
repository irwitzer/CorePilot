package com.oppzippy.openscq30

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.oppzippy.openscq30.lib.wrapper.PairedDevice
import com.oppzippy.openscq30.room.AppDatabase
import com.oppzippy.openscq30.ui.removeSlots
import com.oppzippy.openscq30.ui.scopeSlots
import com.oppzippy.openscq30.ui.settings.ArchiveProtection
import com.oppzippy.openscq30.ui.settings.BackupDestination
import com.oppzippy.openscq30.ui.settings.PasswordRequired
import com.oppzippy.openscq30.ui.settings.WEEK_MS
import com.oppzippy.openscq30.ui.settings.decodeArchive
import com.oppzippy.openscq30.ui.settings.encodeArchive
import com.oppzippy.openscq30.ui.settings.planRestore
import com.oppzippy.openscq30.ui.slotOwner
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlanTest {
    @Test
    fun currentAndLegacyArchivesKeepUnicodeNames() {
        val payload = JSONObject().put("name", "Küche 🎧").toString()
        val file = encodeArchive(payload)
        assertEquals(payload, decodeArchive(file))
        val legacy = JSONObject(String(file)).put("format", "CorePilot")
        assertEquals(payload, decodeArchive(legacy.toString().toByteArray()))
    }

    @Test
    fun rejectDamagedOrUnknownArchives() {
        val file = encodeArchive("{}")
        fun altered(key: String, value: Any) = JSONObject(String(file)).put(key, value).toString().toByteArray()
        for (invalid in listOf(
            byteArrayOf(),
            file.copyOf(file.size / 2),
            altered("payload", "[]"),
            altered("version", 2),
            altered("format", "Other"),
        )) {
            assertTrue(runCatching { decodeArchive(invalid) }.isFailure)
        }
    }

    @Test
    fun sameNamedSourcesRemainIndependentAcrossPrimariesAndDemos() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("duplicate-test", 0)
        prefs.edit().clear().commit()
        val first = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        val second = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        val demo = com.oppzippy.openscq30.ui.SourceBook(prefs, true)
        val a = "11:22:33:44:55:66"
        val b = "11:22:33:44:55:77"
        first.observe("AA:BB:CC:00:00:01", mapOf(a to "Notebook", b to "Notebook"))
        demo.observe("demo", mapOf(a to "Simulator"))
        prefs.edit().putString("name-${first.scope}-$a", "Home").commit()
        second.observe("AA:BB:CC:00:00:02", mapOf(a to "Laptop"))
        assertEquals("Home", second.label(a, "Laptop"))
        assertEquals("Notebook", second.label(b, "Other"))
        assertEquals("Simulator", demo.label(a, "Other"))
        second.include(a, false)
        assertEquals(listOf(b), first.order)
        assertEquals(listOf(a), demo.order)
        first.include(a, true)
        assertEquals(listOf(b, a), second.order)
        assertEquals("Home", second.label(a, "Other"))
    }

    @Test
    fun driveCreatesFolderUploadsAndFindsProtectedCopiesWithoutAccountAccess() {
        val replies = ArrayDeque(
            listOf(
                """{"files":[]}""",
                """{"id":"folder"}""",
                """{"id":"backup"}""",
                """{"files":[{"id":"backup","name":"OwlSwitch-auto-123.owlswitch"}]}""",
            ),
        )
        val requests = mutableListOf<java.io.ByteArrayOutputStream>()
        val secret = "local-test".toCharArray()
        val bytes = ArchiveProtection.export("settings", secret)
        val files = com.oppzippy.openscq30.ui.settings.DriveFiles("test") { url ->
            assertEquals("www.googleapis.com", url.host)
            val sent = java.io.ByteArrayOutputStream()
            requests.add(sent)
            object : java.net.HttpURLConnection(url) {
                override fun connect() = Unit
                override fun disconnect() = Unit
                override fun usingProxy() = false
                override fun getResponseCode() = 200
                override fun getOutputStream() = sent
                override fun getInputStream(): java.io.InputStream {
                    assertEquals("Bearer test", getRequestProperty("Authorization"))
                    return if (url.query ==
                        "alt=media"
                    ) {
                        bytes.inputStream()
                    } else {
                        replies.removeFirst().byteInputStream()
                    }
                }
            }
        }
        files.upload(bytes, 123, true)
        assertEquals("OwlSwitch", JSONObject(requests[1].toString()).getString("name"))
        assertTrue(requests[2].toString().contains("OwlSwitch-auto-123.owlswitch"))
        assertTrue(requests[2].toString().contains("folder"))
        val id = files.backups().single().first
        assertEquals("settings", ArchiveProtection.import(files.download(id), secret))
    }

    @Test
    fun recentSourcesAreLocalToEachProductAndRespectRemovals() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("history-test", 0)
        prefs.edit().clear().commit()
        val book = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        val id = "11:22:33:44:55:66"
        book.observe("first", mapOf(id to "Tablet"))
        book.rememberLinks("first", listOf(id))
        assertEquals(listOf("Tablet"), book.recentLinks("first")?.second)
        assertTrue(book.recentLinks("second") == null)
        book.include(id, false)
        assertTrue(book.recentLinks("first") == null)
        prefs.edit().clear().commit()
    }

    @Test
    fun unnamedSourcesStayDistinctAndRemovedSourcesStayRemoved() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("unnamed-test", 0)
        val a = "AA:BB:CC:00:00:01"
        val b = "AA:BB:CC:00:00:02"
        val id = "11:22:33:44:55:66"
        val other = "11:22:33:44:55:77"
        prefs.edit().clear().putString("order-$b", id).putString("name-raw-sources-$id", " ").commit()
        val book = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        book.observe(a, mapOf(other to ""))
        assertTrue(book.label(id, "").endsWith(" · 55:66"))
        assertTrue(book.label(other, "").endsWith(" · 55:77"))
        book.include(id, false)
        book.observe(b, mapOf(id to "Notebook"))
        assertEquals(listOf(other), book.order)
        assertEquals("Notebook", book.label(id, ""))
        book.include(id, true)
        assertEquals(listOf(other, id), book.order)
        prefs.edit().clear().commit()
    }

    @Test
    fun sharedSourcesSurvivePartialReportsRemovalAndRecreation() {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("sources-test", 0)
        val a = "AA:BB:CC:00:00:01"
        val b = "AA:BB:CC:00:00:02"
        val pc = "11:22:33:44:55:66"
        val phone = "11:22:33:44:55:77"
        prefs.edit().clear().putString("order-$a", pc).putString("order-$b", "$phone,$pc")
            .putString("name-$a-$pc", "Desk").putString("name-$b-$pc", "Work")
            .putString("icon-$a-$pc", "pc").putStringSet("hidden-$b", setOf(phone)).commit()
        val first = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        val second = com.oppzippy.openscq30.ui.SourceBook(prefs, false)
        first.observe(a, mapOf(pc to "Computer"))
        second.observe(b, mapOf(phone to "Phone"))
        assertEquals(listOf(pc, phone), second.order)
        assertEquals(setOf(phone), first.hidden)
        assertEquals("Desk", second.label(pc, ""))
        assertEquals(setOf("Work", "Desk"), second.alternatives(pc))
        assertEquals("pc", second.icon(pc))
        second.include(pc, false)
        first.observe(a, mapOf(pc to "Computer"))
        assertEquals(listOf(phone), first.order)
        first.include(pc, true)
        assertEquals(listOf(phone, pc), second.order)
        assertEquals("Desk", second.label(pc, ""))
        assertTrue(com.oppzippy.openscq30.ui.SourceBook(prefs, true).order.isEmpty())
        prefs.edit().clear().commit()
    }

    @Test
    fun legacySlotsSplitOnceAndDeletingOneDeviceKeepsTheOther() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val first = PairedDevice("00:00:00:00:00:01", "SoundcoreA3968", false)
        val second = first.copy(macAddress = "00:00:00:00:00:02")
        val database = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        try {
            val db = database.openHelper.writableDatabase
            db.execSQL("INSERT INTO QuickPresetSlot VALUES ('SoundcoreA3968',0,'Morning')")
            db.execSQL("INSERT INTO FeaturedSettingSlot VALUES ('SoundcoreA3968',0,'noise')")
            fun names() = db.query("SELECT name FROM QuickPresetSlot ORDER BY deviceModel").use {
                buildList { while (it.moveToNext()) add(it.getString(0)) }
            }
            database.scopeSlots(listOf(first, second))
            assertEquals(listOf("Morning", "Morning"), names())
            db.execSQL(
                "UPDATE QuickPresetSlot SET name='Evening' WHERE deviceModel=?",
                arrayOf(slotOwner(first.model, first.macAddress)),
            )
            database.scopeSlots(listOf(first, second))
            assertEquals(listOf("Evening", "Morning"), names())
            database.removeSlots(first)
            assertEquals(listOf("Morning"), names())
            db.query("SELECT deviceModel FROM FeaturedSettingSlot").use {
                assertEquals(1, it.count)
                assertTrue(it.moveToFirst())
                assertEquals(slotOwner(second.model, second.macAddress), it.getString(0))
            }
        } finally {
            database.close()
        }
    }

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
    fun independentWeeklyCopiesSkipUnchangedDataAndKeepProtection() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val folder = File(app.cacheDir, "weekly-${System.nanoTime()}")
        check(folder.mkdir())
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                app.getSharedPreferences("${folder.name}-$name", mode)
        }
        // Exercise the post-grant scheduling path without an account or cloud upload.
        val local = File(folder, "local.owlswitch")
        val drive = File(folder, "drive.owlswitch")
        val now = 2L * WEEK_MS
        val password = "Sample passphrase".toCharArray()
        try {
            isolated.getSharedPreferences("corepilot-backup", 0).edit()
                .putString("folder", Uri.fromFile(local).toString())
                .putLong("last", WEEK_MS).commit()
            isolated.getSharedPreferences("owlswitch-drive", 0).edit()
                .putString("folder", Uri.fromFile(drive).toString())
                .putLong("last", now)
                .putString("secret", ArchiveProtection.protect(password.concatToString().toByteArray(), "drive"))
                .commit()
            val one = BackupDestination(isolated, false)
            val two = BackupDestination(isolated, true)
            assertTrue(one.due(now))
            assertFalse(two.due(now))
            one.weekly("first", now)
            assertFalse(drive.exists())
            assertEquals("first", ArchiveProtection.import(local.readBytes(), null))
            one.weekly("first", now + WEEK_MS)
            assertEquals(now, one.last)
            two.weekly("second", now + WEEK_MS)
            assertEquals("second", ArchiveProtection.import(drive.readBytes(), password))
            assertTrue(two.protected)
            one.weekly("changed", now + WEEK_MS)
            assertEquals("changed", ArchiveProtection.import(local.readBytes(), null))
            assertEquals("second", ArchiveProtection.import(drive.readBytes(), password))
            two.weekly("new", now + 2 * WEEK_MS)
            assertEquals("new", ArchiveProtection.import(drive.readBytes(), password))
            drive.writeText("modified elsewhere")
            val conflict = runCatching { two.weekly("next", now + 3 * WEEK_MS) }.exceptionOrNull()
            assertTrue(conflict is com.oppzippy.openscq30.ui.settings.LinkedFileChanged)
            assertEquals("modified elsewhere", drive.readText())
            assertEquals(now + 2 * WEEK_MS, two.last)
            assertTrue(two.weeklyConflict)
            two.stopWeekly()
            assertFalse(two.weeklyConflict)
        } finally {
            app.deleteSharedPreferences("${folder.name}-corepilot-backup")
            app.deleteSharedPreferences("${folder.name}-owlswitch-drive")
            local.delete()
            drive.delete()
            folder.delete()
        }
    }

    @Test
    fun stoppingWeeklyKeepsTheManualDriveLinkAndItsProtection() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val name = "test-destination-" + System.nanoTime()
        val isolated = object : ContextWrapper(app) {
            override fun getSharedPreferences(key: String, mode: Int): SharedPreferences =
                app.getSharedPreferences(name, mode)
        }
        try {
            val uri = "content://com.google.android.apps.docs.storage/document/test"
            app.getSharedPreferences(name, 0).edit().putString("linked", uri)
                .putBoolean("linked-protected", true).putLong("manual", 100)
                .putString("folder", "drive://OwlSwitch").putLong("last", 200).commit()
            val dest = BackupDestination(isolated, true)
            dest.stopWeekly()
            assertEquals(200L, dest.success)
            assertFalse(dest.due(3 * WEEK_MS))
            assertTrue(dest.linkedProtected)
            assertEquals(uri, dest.linkedFile.toString())
            assertTrue(runCatching { dest.saveLinked(Uri.parse(uri), byteArrayOf(), false, false) }.isFailure)
            assertTrue(
                runCatching {
                    dest.saveLinked(Uri.parse("file:///other"), byteArrayOf(), true, false)
                }.isFailure,
            )
        } finally {
            app.deleteSharedPreferences(name)
        }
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
