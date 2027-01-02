package com.oppzippy.openscq30.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
import com.oppzippy.openscq30.lib.bindings.translateDeviceModel
import com.oppzippy.openscq30.room.AppDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
private const val LIMIT = 4 * 1024 * 1024

internal fun archiveDue(now: Long, last: Long) = last == 0L || now < last || now - last >= WEEK_MS

internal fun fingerprint(payload: String) = MessageDigest.getInstance("SHA-256")
    .digest(payload.toByteArray()).joinToString("") { "%02x".format(it) }

internal fun encodeArchive(data: String): ByteArray = JSONObject()
    .put("format", "OwlSwitch").put("version", 1).put("created", System.currentTimeMillis())
    .put("sha256", fingerprint(data)).put("payload", data).toString().toByteArray().also { require(it.size <= LIMIT) }

internal fun decodeArchive(bytes: ByteArray): String {
    require(bytes.size in 1..LIMIT)
    val file = JSONObject(String(bytes, Charsets.UTF_8))
    require(file.getString("format") in setOf("OwlSwitch", "CorePilot") && file.getInt("version") == 1)
    val data = file.getString("payload")
    require(fingerprint(data) == file.getString("sha256"))
    return data
}

@Singleton
class SettingsArchive @Inject constructor(
    @ApplicationContext private val context: Context,
    private val session: dagger.Lazy<OpenScq30Session>,
    private val room: dagger.Lazy<AppDatabase>,
) {
    private val lock = Mutex()
    private val resolver = context.contentResolver
    internal val local = BackupDestination(context, false)
    internal val drive = BackupDestination(context, true)
    internal val scheduled get() = local.location != null || drive.location != null

    internal fun syncSchedules() = WeeklyArchiveWorker.schedule(context, scheduled)

    private val point = android.util.AtomicFile(java.io.File(context.noBackupFilesDir, "restore.owlswitch"))
    val hasPoint get() = point.baseFile.isFile
    private val preferences = listOf("preferences", "pilot")
    private val tables = mapOf(
        "QuickPresetSlot" to listOf("deviceModel", "slotIndex", "name"),
        "FeaturedSettingSlot" to listOf("deviceModel", "slotIndex", "settingId"),
        "custom_equalizer_profile" to
            listOf("name", "band100", "band200", "band400", "band800", "band1600", "band3200", "band6400", "band12800"),
    )
    private fun kind(group: String, key: String): String? = when {
        group == "preferences" -> when (key) {
            "autoConnect", "backgroundConnect", "dynamicColor" -> "boolean"
            "theme" -> "string"
            else -> null
        }

        key in com.oppzippy.openscq30.ui.labFlags -> "boolean"

        key in setOf(
            "show-demo",
            "boot",
            "rings",
            "violet",
            "permanent",
            "recover",
            "corepilot.peers",
            "corepilot.noise",
            "warn-last",
            "custom-output",
        ) -> "boolean"

        key == "basic" || key.startsWith("hidden-") -> "set"

        key.startsWith("peer-scroll-") && key.endsWith("-offset") -> "float"

        key in setOf("language", "start", "last", "accent", "sky", "graphic", "devices-order") ||
            listOf(
                "profiles-", "cards-", "name-", "icon-", "basic-", "speaker-source-", "pin-", "order-", "peer-scroll-",
            ).any {
                key.startsWith(it)
            } -> "string"

        else -> null
    }

    private suspend fun snapshot(): String {
        val root = JSONObject().put("native", session.get().exportSettings())
        preferences.forEach { group ->
            val values = JSONObject()
            for ((key, value) in context.getSharedPreferences(group, 0).all.toSortedMap()) {
                if (kind(group, key) != null) {
                    values.put(
                        key,
                        if (value is Set<*>) JSONArray(value.filterIsInstance<String>().sorted()) else value,
                    )
                }
            }
            root.put(group, values)
        }
        val db = room.get().openHelper.readableDatabase
        for ((table, columns) in tables) {
            val rows = JSONArray()
            db.query("SELECT ${columns.joinToString()} FROM $table ORDER BY 1,2").use { c ->
                while (c.moveToNext()) {
                    val row = JSONArray()
                    for (i in columns.indices) row.put(c.getString(i) ?: JSONObject.NULL)
                    rows.put(row)
                }
            }
            root.put(table, rows)
        }
        return root.toString()
    }

    private fun editors(data: JSONObject) = preferences.map { group ->
        val prefs = context.getSharedPreferences(group, 0)
        val edit = prefs.edit()
        prefs.all.keys.filter { kind(group, it) != null }.forEach { edit.remove(it) }
        val values = data.getJSONObject(group)
        for (key in values.keys()) {
            // Previous versions could transfer audio on swipe. Never revive that preference.
            if (group == "pilot" && key == "follow-output") continue
            val value = values.get(key)
            when (kind(group, key)) {
                "string" -> {
                    require(value is String && value.length <= 16384)
                    if (key == "language") require(value in listOf("de", "en"))
                    if (key.startsWith("icon-")) require(value in com.oppzippy.openscq30.ui.deviceIcons)
                    edit.putString(key, value)
                }

                "boolean" -> edit.putBoolean(key, value as Boolean)

                "float" -> edit.putFloat(key, (value as Number).toFloat().also { require(it in 0f..1f) })

                "set" -> {
                    require(value is JSONArray)
                    val strings = (0 until value.length()).map { value.get(it) as String }
                    if (key == "basic") {
                        require(
                            strings.all {
                                android.bluetooth.BluetoothAdapter.checkBluetoothAddress(it.uppercase())
                            },
                        )
                    }
                    edit.putStringSet(key, strings.toSet())
                }

                else -> error("Invalid preference")
            }
        }
        edit
    }

    private fun rows(data: JSONObject, apply: Boolean) {
        val db = room.get().openHelper.writableDatabase
        db.beginTransaction()
        try {
            for ((table, columns) in tables) {
                val list = data.getJSONArray(table)
                db.execSQL("DELETE FROM $table")
                val sql = "INSERT INTO $table (${columns.joinToString()}) VALUES (${columns.joinToString { "?" }})"
                for (i in 0 until list.length()) {
                    val row = list.getJSONArray(i)
                    require(row.length() == columns.size)
                    db.execSQL(
                        sql,
                        Array<Any?>(columns.size) { j ->
                            when {
                                row.isNull(j) -> null
                                columns[j] == "slotIndex" -> row.getInt(j).also { require(it in 0..31) }
                                columns[j].startsWith("band") -> row.getInt(j)
                                else -> row.get(j) as String
                            }
                        },
                    )
                }
            }
            if (apply) db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun preview(uri: Uri, password: CharArray? = null): String = withContext(Dispatchers.IO) {
        lock.withLock {
            val bytes = if (uri.scheme == "drive") {
                val result = DriveFiles.authorize(context, requireNotNull(drive.account))
                DriveFiles(requireNotNull(result.accessToken)).download(requireNotNull(uri.lastPathSegment))
            } else {
                requireNotNull(resolver.openInputStream(uri)).use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        require(out.size() + n <= 2 * LIMIT)
                        out.write(buf, 0, n)
                    }
                    out.toByteArray()
                }
            }
            val payload = ArchiveProtection.import(bytes, password)
            val root = JSONObject(payload)
            editors(root)
            session.get().restoreSettings(root.getString("native"), false)
            rows(root, false)
            payload
        }
    }

    private suspend fun replace(root: JSONObject) {
        val updates = editors(root)
        val native = root.getString("native")
        session.get().restoreSettings(native, false)
        rows(root, false)
        updates.forEach { check(it.commit()) }
        session.get().restoreSettings(native, true)
        rows(root, true)
        val pilot = context.getSharedPreferences("pilot", 0)
        val clear = pilot.edit()
        pilot.all.keys.filter { it.startsWith("local-source-") || it.startsWith("peers-ready-") }.forEach(clear::remove)
        clear.apply()
    }

    private fun checkpoint(snapshot: String) {
        val bytes = ArchiveProtection.protect(snapshot.toByteArray(), "recovery").toByteArray()
        val out = point.startWrite()
        try {
            out.write(bytes)
            point.finishWrite(out)
        } catch (e: Exception) {
            point.failWrite(out)
            throw e
        }
    }

    suspend fun recovery(): String = withContext(Dispatchers.IO) {
        lock.withLock {
            ArchiveProtection.recover(String(point.readFully()), "recovery").toString(Charsets.UTF_8)
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    internal suspend fun match(payload: String): RestorePlan = withContext(Dispatchers.IO) {
        val adapter = context.getSystemService(android.bluetooth.BluetoothManager::class.java).adapter
        check(adapter != null && adapter.isEnabled)
        val bonded = requireNotNull(adapter.bondedDevices).mapTo(mutableSetOf()) { it.address.uppercase() }
        planRestore(payload, bonded, ::translateDeviceModel)
    }

    suspend fun restore(payload: String) = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val before = snapshot()
            checkpoint(before)
            try {
                replace(JSONObject(payload))
            } catch (e: Exception) {
                replace(JSONObject(before))
                throw e
            }
        }
    }

    suspend fun resetPreferences() = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val before = snapshot()
            checkpoint(before)
            val root = JSONObject(before)
            val pilot = root.getJSONObject("pilot")
            val keep = setOf("devices-order", "basic", "last")
            pilot.keys().asSequence().toList().filter { deviceOwner(it) == null && it !in keep }.forEach(pilot::remove)
            root.put("preferences", JSONObject())
            editors(root).forEach { check(it.commit()) }
            local.disable()
            drive.disable()
            context.getSharedPreferences("pilot", 0).edit().remove(
                com.oppzippy.openscq30.features.soundcoredevice.service.CONTROL_TIMEOUT,
            ).apply()
            syncSchedules()
        }
    }

    suspend fun save(uri: Uri, password: CharArray? = null, link: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            try {
                val target = if (uri.authority == DRIVE_AUTHORITY) drive else local
                val bytes = ArchiveProtection.export(snapshot(), password)
                if (link || uri == target.linkedFile) {
                    target.saveLinked(uri, bytes, password != null, link)
                } else {
                    target.write(uri, bytes)
                }
                target.manualSuccess(System.currentTimeMillis())
            } catch (e: Exception) {
                (if (uri.authority == DRIVE_AUTHORITY) drive else local).failure()
                throw e
            }
        }
    }

    internal suspend fun saveDrive(files: DriveFiles, password: CharArray?, weekly: Boolean) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                drive.upload(files, snapshot(), password, weekly, System.currentTimeMillis())
                if (weekly) syncSchedules()
            }
        }

    internal suspend fun unlinkFile() = withContext(Dispatchers.IO) {
        lock.withLock { drive.unlink() }
    }

    internal suspend fun disconnectDrive() = withContext(Dispatchers.IO) {
        lock.withLock {
            val email = requireNotNull(drive.account)
            try {
                DriveFiles.revoke(context, email)
            } finally {
                if (drive.location?.startsWith("drive:") == true) drive.stopWeekly()
                drive.disconnectAccount()
                syncSchedules()
            }
        }
    }

    internal suspend fun configure(target: BackupDestination, uri: Uri?, password: CharArray?) =
        withContext(Dispatchers.IO) {
            lock.withLock {
                if (uri == null) {
                    target.stopWeekly()
                } else {
                    target.configure(uri, snapshot(), password, System.currentTimeMillis())
                }
                syncSchedules()
            }
        }

    suspend fun weekly() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val targets = listOf(local, drive)
        if (targets.none { it.due(now) }) return@withContext
        lock.withLock {
            val due = targets.filter { it.due(now) }
            if (due.isEmpty()) return@withLock
            val data = try {
                snapshot()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                due.forEach { it.failure() }
                return@withLock
            }
            due.forEach {
                try {
                    it.weekly(data, now)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    it.failure()
                }
            }
        }
    }
}

private val deviceKey = Regex(
    "^(?:name|icon|pin|order|hidden|hidden-cards|hidden-profiles|cards|profiles|basic|speaker-source|" +
        "peers-ready|peer-scroll|local-source)-((?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2})(?:-|$)",
)

internal fun deviceOwner(key: String) = deviceKey.find(key)?.groupValues?.get(1)?.uppercase()
