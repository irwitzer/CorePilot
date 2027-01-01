package com.oppzippy.openscq30.ui.deviceselection

import java.util.UUID

/** Match the entire SIG UUID. Private UUIDs may contain the same four digits. */
internal fun sig(id: Int): UUID = UUID(id.toLong().shl(32) or 0x1000, 0x800000805f9b34fbUL.toLong())

// Assigned Numbers, not a list of commands. Service discovery only advertises
// a role. It cannot prove absolute volume, simultaneous sources or playback.
internal val audioServices = mapOf(
    0x1101 to "SPP",
    0x1108 to "HSP · Headset",
    0x110a to "A2DP · Source",
    0x110b to "A2DP · Sink",
    0x110c to "AVRCP · Target",
    0x110d to "A2DP",
    0x110e to "AVRCP",
    0x110f to "AVRCP · Controller",
    0x1112 to "HSP · Gateway",
    0x111e to "HFP · Hands-Free",
    0x111f to "HFP · Gateway",
    0x1200 to "PnP",
    0x1800 to "Generic Access",
    0x1801 to "Generic Attribute",
    0x180a to "Device Information",
    0x180f to "Battery",
    0x1812 to "HID",
    0x1843 to "Audio Input Control",
    0x1844 to "Volume Control",
    0x1845 to "Volume Offset",
    0x1846 to "Coordinated Set",
    0x1848 to "Media Control",
    0x1849 to "Generic Media Control",
    0x184b to "Telephone Bearer",
    0x184c to "Generic Telephone Bearer",
    0x184d to "Microphone Control",
    0x184e to "Audio Stream Control",
    0x184f to "Broadcast Audio Scan",
    0x1850 to "Published Audio Capabilities",
    0x1853 to "Common Audio",
    0x1854 to "Hearing Access",
    0x1855 to "Telephony and Media Audio",
).mapKeys { sig(it.key) }

internal val audioEndpoints = setOf(sig(0x110b), sig(0x1108), sig(0x111e), sig(0x184e), sig(0x1854))

internal enum class AudioField(service: Int, id: Int, val de: String, val en: String) {
    MAKER(0x180a, 0x2a29, "Hersteller", "Manufacturer"),
    MODEL(0x180a, 0x2a24, "Modell", "Model"),
    FIRMWARE(0x180a, 0x2a26, "Firmware", "Firmware"),
    HARDWARE(0x180a, 0x2a27, "Hardware", "Hardware"),
    SOFTWARE(0x180a, 0x2a28, "Software", "Software"),
    PRODUCT(0x180a, 0x2a50, "Produktkennung", "Product ID"),
    BATTERY(0x180f, 0x2a19, "Akku", "Battery"),
    VOLUME(0x1844, 0x2b7d, "LE-Lautstärke", "LE volume"),
    ;

    val serviceId = sig(service)
    val characteristicId = sig(id)

    fun decode(bytes: ByteArray): String? {
        fun byte(index: Int) = bytes[index].toInt() and 255
        fun word(i: Int) = byte(i) or (byte(i + 1) shl 8)
        return when (this) {
            BATTERY -> if (bytes.size == 1 && byte(0) <= 100) "${byte(0)} %" else null

            VOLUME -> if (bytes.size == 3 && byte(1) <= 1) {
                "${byte(0)} / 255" + if (byte(1) == 1) " · Mute" else ""
            } else {
                null
            }

            PRODUCT -> if (bytes.size == 7 && byte(0) in 1..2) {
                val source = if (byte(0) == 1) "SIG" else "USB"
                source + " " + listOf(1, 3, 5).joinToString(" / ") { word(it).toString(16).padStart(4, '0') }
            } else {
                null
            }

            else -> bytes.decodeToString().trimEnd('\u0000').trim().takeIf {
                it.length in 1..96 && it.none { c ->
                    c.isISOControl() || c == '\uFFFD' || c.category == CharCategory.FORMAT
                }
            }
        }
    }
}

internal enum class ScanPhase {
    IDLE,
    CACHED,
    SDP,
    GATT,
    READING,
    DONE,
    PARTIAL,
    TIMEOUT,
    CANCELLED,
    NO_ACCESS,
    OFFLINE,
}

internal data class Reading(val field: AudioField, val value: String)

internal data class CapabilityReport(
    val phase: ScanPhase = ScanPhase.IDLE,
    val services: Set<UUID> = emptySet(),
    val sdp: Boolean = false,
    val gatt: Set<UUID> = emptySet(),
    val readings: List<Reading> = emptyList(),
    val unread: Int = 0,
    val timestamp: Long = 0,
) {
    val all get() = services + gatt
    fun value(field: AudioField) = readings.firstOrNull { it.field == field }?.value.orEmpty()
    val known get() = audioServices.filterKeys { it in services || it in gatt }
    val other get() = all - audioServices.keys
}

internal enum class AudioKind { SPEAKER, HEADPHONES, EARBUDS }

// Artwork is a hint, never a reason to run a manufacturer driver.
internal fun audioKind(name: String, loudspeaker: Boolean): AudioKind {
    val text = name.lowercase()
    return when {
        loudspeaker ||
            listOf(
                "speaker",
                "lautsprecher",
                "boom",
                "soundbar",
                "acton bluetooth",
                "box",
                "jbl flip",
                "jbl charge",
            ).any(text::contains) -> AudioKind.SPEAKER

        listOf(
            "buds",
            "tws",
            "in-ear",
            "earpod",
            "airpod",
            "philips tat",
            "wf-",
        ).any(text::contains) -> AudioKind.EARBUDS

        else -> AudioKind.HEADPHONES
    }
}
