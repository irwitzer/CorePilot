package com.oppzippy.openscq30.ui

import android.content.SharedPreferences
import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace
import com.oppzippy.openscq30.features.soundcoredevice.service.DeviceConnectionManager
import com.oppzippy.openscq30.lib.bindings.SettingIdValuePair
import com.oppzippy.openscq30.lib.wrapper.Setting
import com.oppzippy.openscq30.lib.wrapper.toValue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

internal data class QuickSources(
    val order: List<String>,
    val active: List<String>,
    val names: Map<String, String>,
    val pin: String?,
) {
    val targets get() = order.filterNot(active::contains)
    val keep get() = pin ?: active.singleOrNull()
    val ambiguous get() = active.size == 2 && keep == null
}

// A newly released source inherits the selected slot. Retain all other visible
// positions, even if the device reports its list in a different order.
internal fun quickSlots(previous: List<String>, available: List<String>): List<String> {
    val replacements = ArrayDeque(available.filterNot(previous::contains))
    val result = previous.mapNotNull { if (it in available) it else replacements.removeFirstOrNull() }
    return (result + replacements).distinct().take(3)
}

internal fun sourceLabel(raw: String, demo: Boolean) = when {
    !demo -> raw
    raw == "Phone" -> tr("Handy", "Phone")
    raw == "Computer" -> "Laptop"
    else -> raw
}

internal fun DeviceConnectionManager.sources(prefs: SharedPreferences): QuickSources? {
    val entries = device.readSettings("dualConnections").associate { it.id to it.value }
    if ((entries["dualConnections"] as? Setting.ToggleSetting)?.value != true) return null
    val peers = entries["dualConnectionsDevices"] as? Setting.MultiSelectWithRemoveSetting ?: return null
    val ids = peers.setting.options
    val active = peers.values
    if (ids.isEmpty() || active.size > 2 || !ids.containsAll(active)) return null
    val fixed = prefs.getString("pin-$address", null)
    val pin = fixed?.takeIf(active::contains) ?: if (fixed == null && demo) active.firstOrNull() else null
    val hidden = prefs.getStringSet("hidden-$address", null).orEmpty()
    val saved = prefs.getString("order-$address", null).orEmpty().split(",")
    val names = ids.mapIndexed { index, id ->
        id to (
            prefs.getString("name-$address-$id", null)
                ?: peers.setting.localizedOptions.getOrNull(index)?.takeIf(String::isNotBlank)?.let {
                    sourceLabel(it, demo)
                }
                ?: (tr("Gerät ", "Device ") + (index + 1))
            )
    }.toMap()
    return QuickSources(orderedPeers(saved, ids, pin).filterNot(hidden::contains), active, names, pin)
}

internal val noiseChoices = listOf("Transparency", "NoiseCanceling", "Normal")
internal fun noiseLabel(mode: String) = when (mode) {
    "Transparency" -> tr("Transparenz", "Transparency")
    "NoiseCanceling" -> "ANC"
    else -> "Normal"
}

internal fun DeviceConnectionManager.noise(): String? {
    val mode = device.readSettings("soundModes").firstOrNull { it.id == "ambientSoundMode" }?.value
        as? Setting.SelectSetting ?: return null
    return mode.value.takeIf { it in noiseChoices && mode.setting.options.containsAll(noiseChoices) }
}

/** Re-read the active session before a command. Old notifications must never evict a new peer. */
internal suspend fun DeviceConnectionManager.quickSwitch(
    prefs: SharedPreferences,
    target: String,
    expected: List<String>,
    retained: String?,
): SwitchResult {
    if (!switchLock.tryLock()) return SwitchResult.FAILED
    try {
        val now = sources(prefs) ?: return SwitchResult.FAILED
        if (target !in now.targets || now.active.toSet() != expected.toSet() ||
            (now.pin != null && now.pin != retained)
        ) {
            return SwitchResult.FAILED
        }
        val changes = watchForChangeNotification.map {
            val state = sources(prefs)
            PeerState(state?.names?.keys?.toList().orEmpty(), state?.active.orEmpty())
        }
        suspend fun send(ids: List<String>) {
            device.setSettingValues(listOf(SettingIdValuePair("dualConnectionsDevices", ids.toValue())))
        }
        if (expected.isEmpty()) {
            send(listOf(target))
            return if (withTimeoutOrNull(9000) { changes.first { target in it.active } } != null) {
                SwitchResult.CONNECTED
            } else {
                SwitchResult.FAILED
            }
        }
        val keep = retained?.takeIf(expected::contains) ?: return SwitchResult.FAILED
        val trace = ConnectionTrace()
        trace.mark(ConnectionTrace.Event.REQUEST)
        return switchPeers(
            changes,
            keep,
            target,
            expected.singleOrNull { it != keep },
            prefs.getBoolean("recover", true),
            trace::mark,
            send = ::send,
        )
    } finally {
        switchLock.unlock()
    }
}
