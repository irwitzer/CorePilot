package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import androidx.core.content.edit

// The driver supplies canonical Bluetooth addresses. Keep simulated peers isolated.
internal class SourceBook(private val prefs: SharedPreferences, private val demo: Boolean) {
    val scope = if (demo) "simulated" else "sources"
    val orderKey = "order-$scope"
    val hiddenKey = "hidden-$scope"
    private val removedKey = "hidden-removed-$scope"
    val removed get() = prefs.getStringSet(removedKey, null).orEmpty().toSet()
    val hidden get() = prefs.getStringSet(hiddenKey, null).orEmpty().toSet()
    val order get() = prefs.getString(orderKey, null).orEmpty().split(",").filter(String::isNotBlank).distinct()
    fun label(id: String, raw: String) = prefs.getString("name-$scope-$id", null)
        ?.takeIf { it.isNotBlank() }
        ?: sourceLabel(prefs.getString("name-raw-$scope-$id", null)?.takeIf { it.isNotBlank() } ?: raw, demo)
            .ifBlank { tr("Unbekannte Quelle", "Unknown source") + " · " + id.takeLast(5) }
    fun icon(id: String) = prefs.getString("icon-$scope-$id", null)
    fun alternatives(id: String) = prefs.getStringSet("hidden-aliases-$scope-$id", null).orEmpty()

    fun observe(address: String, reported: Map<String, String>) = synchronized(lock) {
        if (reported.isEmpty()) return@synchronized
        val first = !prefs.contains(orderKey)
        val old = if (first && scope == "sources") prefs.all.toSortedMap() else emptyMap()
        val legacy = old.keys.filter { it.matches(Regex("order-([a-fA-F0-9]{2}:){5}[a-fA-F0-9]{2}")) }
            .sortedBy { it != "order-$address" }
        val saved = legacy.flatMap { (old[it] as? String).orEmpty().split(",") }
            .filterNot { it.startsWith("00:00:00:00:00:") }
        val excluded = removed
        val ids = (order + saved + reported.keys).filter { it.isNotBlank() && it !in excluded }.distinct()
        prefs.edit {
            if (ids != order || first) putString(orderKey, ids.joinToString(","))
            if (first) {
                val hiddenIds = legacy.flatMap {
                    prefs.getStringSet(it.replaceFirst("order-", "hidden-"), null).orEmpty()
                }
                putStringSet(hiddenKey, hiddenIds.toSet())
                for (id in ids) {
                    fun values(prefix: String) = legacy.mapNotNull {
                        old["$prefix-${it.removePrefix("order-")}-$id"] as? String
                    }.distinct()
                    val aliases = values("name")
                    aliases.firstOrNull()?.let { putString("name-$scope-$id", it) }
                    if (aliases.size > 1) putStringSet("hidden-aliases-$scope-$id", aliases.toSet())
                    values("icon").firstOrNull()?.let { putString("icon-$scope-$id", it) }
                }
            }
            for ((id, name) in reported) {
                val key = "name-raw-$scope-$id"
                if (name.isNotBlank() && prefs.getString(key, null).isNullOrBlank()) putString(key, name)
            }
        }
    }

    // Transient observations stay local to this installation and outside settings archives.
    fun rememberLinks(address: String, active: List<String>) {
        if (demo || active.size !in 1..2 || active.distinct().size != active.size) return
        val key = "recent-links-$address"
        val now = System.currentTimeMillis()
        val value = active.joinToString(",")
        if (prefs.getString(key, null) == value && now - prefs.getLong("$key-at", 0L) in 0..30000) return
        prefs.edit {
            putString(key, value)
            putLong("$key-at", now)
        }
    }

    fun recentLinks(address: String): Pair<Long, List<String>>? {
        val key = "recent-links-$address"
        val at = prefs.getLong("$key-at", 0L)
        if (demo || at <= 0L || at > System.currentTimeMillis()) return null
        val ids = prefs.getString(key, null)?.split(",") ?: return null
        if (ids.any { it in removed || it in hidden || it.isBlank() }) return null
        return at to ids.map { label(it, "") }
    }

    fun include(id: String, include: Boolean) = synchronized(lock) {
        prefs.edit {
            putStringSet(removedKey, if (include) removed - id else removed + id)
            putStringSet(hiddenKey, hidden - id)
            putString(orderKey, (if (include) (order + id).distinct() else order - id).joinToString(","))
        }
    }

    private companion object {
        val lock = Any()
    }
}
