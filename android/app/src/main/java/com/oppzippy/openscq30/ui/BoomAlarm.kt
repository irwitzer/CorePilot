package com.oppzippy.openscq30.ui

import java.nio.ByteBuffer
import java.time.ZonedDateTime
import kotlin.math.abs

// UE firmware 2.4.7 uses an unsigned, big-endian millisecond countdown.
internal data class SpeakerAlarm(val at: Long, val mask: Int, val index: Int, val volume: Int) {
    fun matches(other: SpeakerAlarm) = mask == other.mask && index == other.index &&
        volume == other.volume && BoomAlarm.matches(at, other.at)
}

internal object BoomAlarm {
    const val DAY = 86_400_000L

    fun next(now: ZonedDateTime, hour: Int, minute: Int, mask: Int = 0): Long {
        val selected = java.time.LocalTime.of(hour, minute)
        var day = if (selected.isAfter(now.toLocalTime())) now.toLocalDate() else now.toLocalDate().plusDays(1)
        require(mask == 0 || mask == 127 || mask == 31)
        while (mask == 31 && day.dayOfWeek.value > 5) day = day.plusDays(1)
        val target = day.atTime(selected).atZone(now.zone)
        require(target.hour == hour && target.minute == minute)
        return target.toInstant().toEpochMilli()
    }

    fun ringing(body: ByteArray) = body.size == 8 && body[0].toInt() == 1 && body[1].toInt() == 1 &&
        ByteBuffer.wrap(body, 2, 4).int == 0

    // The box repeats in elapsed 24-hour intervals, even across a local clock change.
    fun following(at: Long, mask: Int, index: Int, now: Long): Pair<Long, Int>? {
        if (at <= 0L || mask !in 1..127 || index !in 0..6) return null
        val passed = ((now - at) / DAY).coerceAtLeast(0)
        for (offset in passed + 1..passed + 7) {
            val day = ((index + offset) % 7).toInt()
            if (mask and (1 shl day) != 0) return (at + offset * DAY) to day
        }
        return null
    }

    fun remaining(body: ByteArray): Long {
        require(body.size == 8 && body[0].toInt() == 1 && body[1].toInt() == 0)
        return ByteBuffer.wrap(body, 2, 4).int.toLong().also { require(it in 0..DAY * 8) }
    }

    fun decode(clock: ByteArray, repeat: ByteArray, levels: ByteArray, now: Long): SpeakerAlarm {
        require(repeat.size == 3 && repeat[0].toInt() == 7 && repeat[1].toInt() in 0..127 && repeat[2].toInt() in 0..6)
        require(levels.size == 2 && levels[0].toInt() == 10 && levels[1].toInt() in 0..31)
        val ms = remaining(clock)
        val time = if (ms == 0L) 0L else ((now + ms + 500L) / 1000L) * 1000L
        return SpeakerAlarm(time, repeat[1].toInt(), repeat[2].toInt(), levels[1].toInt())
    }

    fun command(delay: Long): ByteArray {
        require(delay == 0L || delay in 60_000L..DAY * 4)
        return ByteBuffer.allocate(9).put(8).putShort(384).put(1).putInt(delay.toInt()).put(0).array()
    }

    fun matches(expected: Long, actual: Long): Boolean =
        if (expected == 0L || actual == 0L) expected == actual else abs(expected - actual) <= 5000
}
