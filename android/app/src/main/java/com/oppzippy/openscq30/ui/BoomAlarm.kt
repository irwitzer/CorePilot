package com.oppzippy.openscq30.ui

import java.nio.ByteBuffer
import java.time.ZonedDateTime
import kotlin.math.abs

// UE firmware 2.4.7 uses an unsigned, big-endian millisecond countdown.
internal object BoomAlarm {
    const val DAY = 86_400_000L

    fun next(now: ZonedDateTime, hour: Int, minute: Int): Long {
        val selected = java.time.LocalTime.of(hour, minute)
        val day = if (selected.isAfter(now.toLocalTime())) now.toLocalDate() else now.toLocalDate().plusDays(1)
        val target = day.atTime(selected).atZone(now.zone)
        require(target.hour == hour && target.minute == minute)
        return target.toInstant().toEpochMilli()
    }

    fun remaining(body: ByteArray): Long {
        require(body.size == 8 && body[0].toInt() == 1 && body[1].toInt() == 0)
        return ByteBuffer.wrap(body, 2, 4).int.toLong().also { require(it in 0..DAY) }
    }

    fun command(delay: Long): ByteArray {
        require(delay == 0L || delay in 60_000L..DAY)
        return ByteBuffer.allocate(9).put(8).putShort(384).put(1).putInt(delay.toInt()).put(0).array()
    }

    fun matches(expected: Long, actual: Long): Boolean =
        if (expected == 0L || actual == 0L) expected == actual else abs(expected - actual) <= 5000
}
