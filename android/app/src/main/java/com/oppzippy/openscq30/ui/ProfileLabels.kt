package com.oppzippy.openscq30.ui

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import com.oppzippy.openscq30.ui.deviceselection.sig
import java.util.UUID

internal data class ProfileLabel(val name: String, val connected: Boolean)

// Use only cached service records. A UUID is evidence of support, never of a live link.
@SuppressLint("MissingPermission")
internal fun cachedServices(context: Context, address: String): Set<UUID> = runCatching {
    val device = context.getSystemService(BluetoothManager::class.java)?.adapter?.getRemoteDevice(address)
    device?.uuids.orEmpty().mapTo(mutableSetOf()) { it.uuid }
}.getOrDefault(emptySet())

internal fun profileLabels(connected: Set<Int>, supported: Set<UUID>): List<ProfileLabel> = buildList {
    fun addProfile(name: String, profile: Int?, vararg services: Int) {
        val linked = profile != null && profile in connected
        if (linked || services.any { sig(it) in supported }) add(ProfileLabel(name, linked))
    }
    addProfile("A2DP", BluetoothProfile.A2DP, 0x110b, 0x110d)
    addProfile("LE Audio", LE_AUDIO_PROFILE, 0x184e)
    addProfile("HFP/HSP", BluetoothProfile.HEADSET, 0x1108, 0x111e, 0x1131)
    // Android provides no public per-device AVRCP connection state.
    addProfile("AVRCP", null, 0x110c, 0x110e, 0x110f)
}
