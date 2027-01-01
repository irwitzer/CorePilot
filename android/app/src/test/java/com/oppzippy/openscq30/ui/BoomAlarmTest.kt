package com.oppzippy.openscq30.ui

import java.time.ZonedDateTime
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoomAlarmTest {
    @Test
    fun capturedFrames() {
        assertArrayEquals(byteArrayOf(8, 1, -128, 1, 1, -116, 81, 8, 0), BoomAlarm.command(25973000))
        assertArrayEquals(byteArrayOf(8, 1, -128, 1, 0, 0, 0, 0, 0), BoomAlarm.command(0))
        assertEquals(14399410L, BoomAlarm.remaining(byteArrayOf(1, 0, 0, -37, -73, -78, 0, 0)))
    }

    @Test
    fun invalidResponsesAndUnsafeTimes() {
        for (bad in listOf(ByteArray(7), ByteArray(8), byteArrayOf(1, 0, -1, -1, -1, -1, 0, 0))) {
            assertTrue(runCatching { BoomAlarm.remaining(bad) }.isFailure)
        }
        for (bad in listOf(-1L, 59000L, BoomAlarm.DAY + 1)) {
            assertTrue(runCatching { BoomAlarm.command(bad) }.isFailure)
        }
        assertFalse(BoomAlarm.matches(0, 1200))
        assertFalse(BoomAlarm.matches(7200000, 7210000))
        assertTrue(BoomAlarm.matches(7200000, 7199400))
    }

    @Test
    fun midnightAndClockChange() {
        val now = ZonedDateTime.parse("2027-03-27T23:30:00+01:00[Europe/Berlin]")
        assertEquals(9000000L, BoomAlarm.next(now, 3, 0) - now.toInstant().toEpochMilli())
    }
}
