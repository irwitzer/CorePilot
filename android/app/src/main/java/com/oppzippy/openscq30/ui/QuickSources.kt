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
// Require the public source list. A3947 reads peer data but does not register that control.
internal val sourceModels = setOf(
    "SoundcoreA3005", "SoundcoreA3035", "SoundcoreA3040", "SoundcoreA3062",
    "SoundcoreA3330", "SoundcoreA3388", "SoundcoreA3876", "SoundcoreA3936",
    "SoundcoreA3953", "SoundcoreA3954", "SoundcoreA3955",
    "SoundcoreA3957", "SoundcoreA3959", "SoundcoreA3968", "SoundcoreD1101",
    "SoundcoreD1202", "SoundcoreD1202C", "SoundcoreD1402",
)

// A control-only headset is reachable even when Android has no spare audio slot.
internal fun controlCandidates(links: Set<String>, sessions: Map<String, DeviceConnectionManager>) =
    links + sessions.values.filterNot { it.demo }.map { it.address.uppercase() }

internal fun sourceAvailable(
    address: String,
    linked: Set<String>,
    current: String?,
    ready: Boolean,
    previouslyReady: (String) -> Boolean,
) = address.uppercase() in linked && (if (address.equals(current, true)) ready else previouslyReady(address))

// Candidates need a live media link or an existing control session on this installation.
// Its actual source list supersedes any previous check as soon as the session opens.
internal fun sourceCandidates(
    models: Map<String, String>,
    linked: Set<String>,
    current: String?,
    ready: Boolean,
    previouslyReady: (String) -> Boolean,
) = models.filter { (address, model) ->
    model in sourceModels && sourceAvailable(address, linked, current, ready, previouslyReady)
}

internal fun initialSourceDevice(candidates: Set<String>, output: String?) =
    candidates.singleOrNull() ?: candidates.singleOrNull { it.equals(output, true) }

internal fun sourceIcon(name: String, custom: String?): String {
    if (custom in deviceIcons) return requireNotNull(custom)
    val raw = name.lowercase()
    return when {
        "phone" in raw || "handy" in raw || "pixel" in raw || "poco" in raw || "moto g" in raw -> "phone"
        "tablet" in raw || "ipad" in raw || "galaxy tab" in raw || raw.startsWith("tab ") -> "tablet"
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
    val displayOrder: List<String> = order,
) {
    fun mayDisconnect(id: String) = id in active && id != pin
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
    val book = SourceBook(prefs, demo)
    val raw = ids.zip(peers.setting.localizedOptions).toMap()
    book.observe(address, raw)
    book.rememberLinks(address, active.toList())
    val visible = book.order - book.hidden - book.removed
    val names = (visible + ids).distinct().associateWith { book.label(it, raw[it].orEmpty()) }
    return QuickSources(visible.filter(ids::contains), active, names, pin, raw, visible)
}

internal val noiseChoices = listOf("NoiseCanceling", "Normal", "Transparency")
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
            PeerState(state?.rawNames?.keys?.toList().orEmpty(), state?.active.orEmpty())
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

internal suspend fun DeviceConnectionManager.disconnectPeer(
    prefs: SharedPreferences,
    id: String,
    expected: List<String>,
    confirmed: Boolean,
): Boolean {
    if (!switchLock.tryLock()) return false
    try {
        val now = sources(prefs) ?: return false
        if (!now.mayDisconnect(id) || now.active.toSet() != expected.toSet()) return false
        if (now.active.size == 1 && prefs.getBoolean("warn-last", true) && !confirmed) return false
        val remaining = now.active - id
        device.setSettingValues(listOf(SettingIdValuePair("dualConnectionsDevices", remaining.toValue())))
        return withTimeoutOrNull(6000) {
            watchForChangeNotification.first { sources(prefs)?.active?.toSet() == remaining.toSet() }
        } != null
    } finally {
        switchLock.unlock()
    }
}
