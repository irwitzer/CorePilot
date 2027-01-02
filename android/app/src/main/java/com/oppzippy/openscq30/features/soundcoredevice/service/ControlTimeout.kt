package com.oppzippy.openscq30.features.soundcoredevice.service

internal const val CONTROL_TIMEOUT = "control-idle-minutes"

// Negative means release after leaving the last OwlSwitch activity. Zero keeps control.
internal fun remainingIdleMs(minutes: Int, visible: Boolean, now: Long, lastUse: Long): Long? = when (minutes) {
    -1 -> if (visible) null else 0L
    2, 5, 15, 30, 60 -> (lastUse + minutes * 60_000L - now).coerceAtLeast(0L)
    else -> null
}
