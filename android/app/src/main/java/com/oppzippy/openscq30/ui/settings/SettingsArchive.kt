package com.oppzippy.openscq30.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.oppzippy.openscq30.lib.bindings.OpenScq30Session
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
    private val schedule = context.getSharedPreferences("corepilot-backup", 0)
    private val preferences = listOf("pilot", "preferences")
    private val tables = mapOf(
        "QuickPresetSlot" to listOf("deviceModel", "slotIndex", "name"),
        "FeaturedSettingSlot" to listOf("deviceModel", "slotIndex", "settingId"),
        "custom_equalizer_profile" to
            listOf("name", "band100", "band200", "band400", "band800", "band1600", "band3200", "band6400", "band12800"),
    )
    val folder get() = schedule.getString("folder", null)
    val last get() = schedule.getLong("last", 0)
    val failed get() = schedule.getBoolean("failed", false)
    private val grants = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    fun configure(uri: Uri?) {
        val old = folder
        if (uri != null) resolver.takePersistableUriPermission(uri, grants)
        if (old != uri?.toString()) {
            schedule.edit().clear().putString("folder", uri?.toString()).apply()
            if (old != null) runCatching { resolver.releasePersistableUriPermission(Uri.parse(old), grants) }
        }
    }

    private fun kind(group: String, key: String): String? = when {
        group == "preferences" -> when (key) {
            "autoConnect", "backgroundConnect", "dynamicColor" -> "boolean"
            "theme" -> "string"
            else -> null
        }

        key in com.oppzippy.openscq30.ui.labFlags -> "boolean"

        key in setOf(
            "show-demo",
            "follow-output",
            "boot",
            "rings",
            "violet",
            "permanent",
            "recover",
            "corepilot.peers",
            "corepilot.noise",
            "warn-last",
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
                    if (key ==
                        "basic"
                    ) {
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
                                columns[j] == "slotIndex" || columns[j].startsWith("band") -> row.getInt(j)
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

    suspend fun preview(uri: Uri): String = withContext(Dispatchers.IO) {
        lock.withLock {
            val bytes = requireNotNull(resolver.openInputStream(uri)).use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    require(out.size() + n <= LIMIT)
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            val payload = decodeArchive(bytes)
            val root = JSONObject(payload)
            editors(root)
            session.get().restoreSettings(root.getString("native"), false)
            rows(root, false)
            payload
        }
    }

    private suspend fun replace(root: JSONObject) {
        val updates = editors(root)
        session.get().restoreSettings(root.getString("native"), true)
        rows(root, true)
        updates.forEach { check(it.commit()) }
    }

    suspend fun restore(payload: String) = withContext(Dispatchers.IO + NonCancellable) {
        lock.withLock {
            val before = JSONObject(snapshot())
            try {
                replace(JSONObject(payload))
            } catch (e: Exception) {
                replace(before)
                throw e
            }
        }
    }

    private fun write(uri: Uri, data: String) {
        val bytes = encodeArchive(data)
        requireNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
    }

    suspend fun save(uri: Uri) = withContext(Dispatchers.IO) {
        lock.withLock { write(uri, snapshot()) }
    }

    suspend fun weekly() = withContext(Dispatchers.IO) {
        val location = folder ?: return@withContext
        val now = System.currentTimeMillis()
        if (!archiveDue(now, last)) return@withContext
        lock.withLock {
            if (location != folder || !archiveDue(now, last)) return@withLock
            try {
                val contents = snapshot()
                val hash = fingerprint(contents)
                if (hash == schedule.getString("hash", null)) return@withLock
                val tree = Uri.parse(location)
                val parent = DocumentsContract.buildDocumentUriUsingTree(
                    tree,
                    DocumentsContract.getTreeDocumentId(tree),
                )
                val file =
                    requireNotNull(
                        DocumentsContract.createDocument(
                            resolver,
                            parent,
                            "application/octet-stream",
                            "OwlSwitch-$now.owlswitch",
                        ),
                    )
                try {
                    write(file, contents)
                } catch (e: Exception) {
                    runCatching { DocumentsContract.deleteDocument(resolver, file) }
                    throw e
                }
                if (folder ==
                    location
                ) {
                    schedule.edit().putString("hash", hash).putLong("last", now).putBoolean("failed", false).apply()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (folder == location) schedule.edit().putBoolean("failed", true).apply()
            }
        }
    }
}

private val deviceKey = Regex(
    "^(?:name|icon|pin|order|hidden|hidden-cards|hidden-profiles|cards|profiles|basic|speaker-source|" +
        "peers-ready|peer-scroll|local-source)-((?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2})(?:-|$)",
)

internal fun deviceOwner(key: String) = deviceKey.find(key)?.groupValues?.get(1)?.uppercase()
