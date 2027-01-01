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

// A model is only a candidate. The selected session must also expose a working source list.
// This corresponds to the Soundcore drivers that implement take_dual_connection_devices.
internal val sourceModels = setOf(
    "SoundcoreA3005", "SoundcoreA3035", "SoundcoreA3040", "SoundcoreA3062",
    "SoundcoreA3330", "SoundcoreA3388", "SoundcoreA3876", "SoundcoreA3936",
    "SoundcoreA3947", "SoundcoreA3953", "SoundcoreA3954", "SoundcoreA3955",
    "SoundcoreA3957", "SoundcoreA3959", "SoundcoreA3968", "SoundcoreD1101",
    "SoundcoreD1202", "SoundcoreD1202C", "SoundcoreD1402",
)

// A stored driver can be opened only while the matching media link is live.
// Its actual source list supersedes any previous check as soon as the session opens.
internal fun sourceCandidates(
    models: Map<String, String>,
    linked: Set<String>,
    current: String?,
    ready: Boolean,
    previouslyReady: (String) -> Boolean,
) = models.filter { (address, model) ->
    model in sourceModels && address.uppercase() in linked &&
        (if (address.equals(current, true)) ready else previouslyReady(address))
}

internal fun sourceIcon(name: String, custom: String?): String {
    if (custom in deviceIcons) return requireNotNull(custom)
    val raw = name.lowercase()
    return when {
        "phone" in raw || "handy" in raw || "pixel" in raw || "poco" in raw -> "phone"
        "tablet" in raw || "ipad" in raw || "galaxy tab" in raw -> "tablet"
        "laptop" in raw || "book" in raw || "fujitsu" in raw -> "laptop"
        "tv" in raw -> "tv"
        "pc" in raw || "computer" in raw -> "pc"
        else -> "music"
    }
}

internal data class QuickSources(
    val order: List<String>,
    val active: List<String>,
    val names: Map<String, String>,
    val pin: String?,
    val rawNames: Map<String, String> = emptyMap(),
) {
    val targets get() = order.filterNot(active::contains)
    val keep get() = pin ?: active.singleOrNull()
    val ambiguous get() = active.size == 2 && keep == null
}

// Use the original peer names, never a user-editable display alias. Android
// does not expose the local Bluetooth address to regular applications.
internal fun identifyHost(active: List<String>, names: Map<String, String>, localNames: Set<String>): String? {
    val identified = active.filter { id ->
        val raw = names[id]?.trim().orEmpty()
        raw.isNotBlank() && localNames.any { raw.equals(it.trim(), ignoreCase = true) }
    }
    return identified.singleOrNull() ?: active.singleOrNull()
}

internal fun quickSlots(order: List<String>, local: String?) = order.filterNot { it == local }.distinct().take(3)

internal fun sourceLabel(raw: String, demo: Boolean) = when {
    !demo -> raw
    raw == "Phone" -> tr("Handy", "Phone")
    raw == "Computer" -> "Laptop"
    else -> raw
}

internal fun DeviceConnectionManager.sources(prefs: SharedPreferences): QuickSources? {
    if (device.model() !in sourceModels) return null
    val entries = device.readSettings("dualConnections").associate { it.id to it.value }
    if ((entries["dualConnections"] as? Setting.ToggleSetting)?.value != true) return null
    val peers = entries["dualConnectionsDevices"] as? Setting.MultiSelectWithRemoveSetting ?: return null
    val ids = peers.setting.options
    val active = peers.values
    if (ids.isEmpty() || active.size > 2 || !ids.containsAll(active) ||
        ids.size != ids.distinct().size || active.size != active.distinct().size ||
        ids.size != peers.setting.localizedOptions.size
    ) {
        return null
    }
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
    return QuickSources(
        orderedPeers(saved, ids, pin).filterNot(hidden::contains),
        active,
        names,
        pin,
        ids.zip(peers.setting.localizedOptions).toMap(),
    )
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
