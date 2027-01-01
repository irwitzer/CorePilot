package com.oppzippy.openscq30.ui.deviceselection

import android.content.Context
import java.util.UUID

/** Persist only service evidence, never volatile charge, volume or device identification values. */
internal class AudioCache(context: Context, private val address: String) {
    private val prefs = context.getSharedPreferences("audio-check", Context.MODE_PRIVATE)
    private val key = "services-$address"
    private val date = "time-$address"
    private val pending = "pending-$address"

    fun load(): CapabilityReport {
        val ids = prefs.getStringSet(key, null).orEmpty().mapNotNull { runCatching { UUID.fromString(it) }.getOrNull() }
        return if (ids.isEmpty()) {
            CapabilityReport()
        } else {
            CapabilityReport(
                phase = ScanPhase.CACHED,
                timestamp = prefs.getLong(date, 0),
                services = ids.toSet(),
            )
        }
    }

    fun save(report: CapabilityReport) {
        // A failed SDP refresh can leave stale Android UUIDs in services.
        // Never give those entries the timestamp of a successful GATT read.
        val fresh = if (report.sdp) report.all else report.gatt
        if (fresh.isEmpty()) return
        prefs.edit()
            .putStringSet(key, fresh.mapTo(mutableSetOf()) { it.toString() })
            .putLong(date, report.timestamp)
            .apply()
    }

    fun secondSource() = prefs.getLong("$address-second", 0L)
    fun setSecondSource(time: Long) = prefs.edit().putLong("$address-second", time).apply()

    fun profile() = prefs.getString("$address-profile", "").orEmpty()
    fun rememberProfile(code: String, firmware: String, revision: UInt): Boolean {
        val key = "$address-revision"
        val old = prefs.getString(key, null)
        // Missing firmware during a partial refresh is not a downgrade. Never store a free-form
        // device name, firmware string or manufacturer field as part of the local cache key.
        val prefix = "$revision-$code-"
        if (firmware.isBlank() && old?.startsWith(prefix) == true) return false
        val signature = prefix + firmware.takeIf { it.isNotBlank() }?.let {
            java.security.MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).joinToString("") { b ->
                "%02x".format(b)
            }
        }.orEmpty()
        if (old == signature) return false
        val invalidated = observed() || playback() != null || secondSource() > 0
        prefs.edit().putString("$address-profile", code).putString(key, signature)
            .remove("$address-playback").remove("$address-observed").remove("$address-second").apply()
        return old != null && invalidated
    }

    fun observed() = prefs.getBoolean("$address-observed", false)
    fun setObserved(value: Boolean) = prefs.edit().putBoolean("$address-observed", value).apply()
    fun playback() = prefs.getString("$address-playback", null)
    fun setPlayback(session: String?) = prefs.edit().putString("$address-playback", session).apply()

    fun linkChanged(connected: Boolean) {
        when (playback()) {
            "pending" -> if (!connected) setPlayback("disconnected")
            "disconnected" -> if (connected) setPlayback("reconnected")
        }
    }

    fun schedule() = prefs.edit().putBoolean(pending, true).apply()
    fun scheduled() = prefs.getBoolean(pending, false)
    fun consume() = prefs.edit().remove(pending).apply()

    fun clear() {
        val editor = prefs.edit().remove(key).remove(date).remove(pending)
        // Remove the previous cache format too, even if the device has been renamed.
        prefs.all.keys.filter {
            it.startsWith("$address-") || it.startsWith("ids-$address-")
        }.forEach { editor.remove(it) }
        editor.apply()
    }
}
