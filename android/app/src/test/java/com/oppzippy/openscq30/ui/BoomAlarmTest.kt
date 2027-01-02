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
        for (bad in listOf(-1L, 59000L, BoomAlarm.DAY * 4 + 1)) {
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

    @Test
    fun weekdaysSkipWeekendAndPreserveLocalTime() {
        val friday = ZonedDateTime.parse("2027-01-01T10:00:00+01:00[Europe/Berlin]")
        val monday = friday.plusDays(3).withHour(7)
        for (now in listOf(friday, friday.plusDays(1), friday.plusDays(2))) {
            assertEquals(monday.toInstant().toEpochMilli(), BoomAlarm.next(now, 7, 0, 31))
        }
        assertEquals(friday.plusDays(1).withHour(7).toInstant().toEpochMilli(), BoomAlarm.next(friday, 7, 0, 127))
    }

    @Test
    fun repeatAndVolumeAreCheckedBeforeWriting() {
        val clock = byteArrayOf(1, 0, 0, 0, 0, 0, 0, 0)
        val current = BoomAlarm.decode(clock, byteArrayOf(7, 31, 4), byteArrayOf(10, 2), 0)
        assertEquals(SpeakerAlarm(0, 31, 4, 2), current)
        assertTrue(runCatching { BoomAlarm.decode(clock, byteArrayOf(7, 0, 0), byteArrayOf(10, 32), 0) }.isFailure)
        assertFalse(current.matches(current.copy(volume = 3)))
        assertFalse(current.matches(current.copy(index = 1)))
        assertTrue(runCatching { BoomAlarm.decode(clock, byteArrayOf(7, 127, 7), byteArrayOf(10, 2), 0) }.isFailure)
    }

    @Test
    fun onlyARealRingingReportAllowsPlayback() {
        val ringing = byteArrayOf(1, 1, 0, 0, 0, 0, 12, 34)
        assertTrue(BoomAlarm.ringing(ringing))
        assertFalse(BoomAlarm.ringing(ringing.copyOf(6)))
        for (i in 0..5) {
            assertFalse(BoomAlarm.ringing(ringing.clone().also { it[i] = 2 }))
        }
        assertFalse(BoomAlarm.ringing(byteArrayOf(1, 0, 0, 0, 0, 0, 12, 34)))
    }

    @Test
    fun nextMusicWakeUsesSpeakerIntervalAndSkipsMissedDays() {
        val friday = 100000L
        val d = BoomAlarm.DAY
        assertEquals(friday + d to 1, BoomAlarm.following(friday, 127, 0, friday))
        assertEquals(friday + 3 * d to 0, BoomAlarm.following(friday, 31, 4, friday))
        assertEquals(friday + 10 * d to 0, BoomAlarm.following(friday, 31, 4, friday + 8 * d))
        assertEquals(null, BoomAlarm.following(friday, 0, 0, friday))
        assertEquals(null, BoomAlarm.following(0, 127, 0, friday))
    }
}
