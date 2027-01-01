package com.oppzippy.openscq30.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodecTest {
    @Test
    fun capabilitiesNeverSubstituteForActiveCodec() {
        assertTrue(CodecReading(null, setOf(0, 1)).alternatives.isEmpty())
        assertTrue(CodecReading(0, setOf(0)).alternatives.isEmpty())
        assertTrue(CodecReading(0, setOf(1, 2)).alternatives.isEmpty())
        assertEquals("AAC", CodecReading(1).label(1))
        assertEquals("Vendor", CodecReading(names = mapOf(8 to "Vendor")).label(8))
        assertEquals(setOf(0), CodecReading(1, setOf(0, 1, 1)).alternatives)
    }

    @Test fun noWritesFromDeniedOrPartialStatusOrDocumentation() {
        assertEquals(CodecIssue.DENIED, codecIssue(SecurityException()))
        assertEquals(CodecIssue.DENIED, codecIssue(java.lang.reflect.InvocationTargetException(SecurityException())))
        assertEquals(CodecIssue.BLOCKED, codecIssue(NoSuchMethodException()))
        assertTrue(CodecReading(0, setOf(0, 1), writable = false).alternatives.isEmpty())
        CodecIssue.entries.forEach { issue ->
            assertTrue(CodecReading(0, setOf(0, 1), issue).alternatives.isEmpty())
        }
        assertEquals(null, documentedCodecs("SoundcoreA3118"))
        assertEquals(null, documentedCodecs("Sport X20"))
        assertEquals("SBC, AAC", documentedCodecs("SoundcoreA3968"))
        assertEquals(1, CodecReading(1, emptySet()).active)
    }

    private fun simulate(vararg readings: Int?, accept: Boolean = true, requests: Int = 1): CodecChange = runBlocking {
        var count = 0
        var position = 0
        val times = mutableListOf<Long>()
        val result = verifyCodecChange(
            0,
            1,
            read = { CodecReading(readings[(position++).coerceAtMost(readings.lastIndex)], setOf(0, 1)) },
            request = {
                count++
                accept
            },
            wait = { times.add(it) },
        )
        assertEquals(requests, count)
        if (result == CodecChange.CONFIRMED || result == CodecChange.REVERTED) assertEquals(3000L, times.last())
        if (result == CodecChange.TIMEOUT) assertEquals(5000L, times.sum())
        result
    }

    @Test
    fun switchingRequiresStableReadbackAndCurrentConnection() {
        assertEquals(CodecChange.STALE, simulate(null, requests = 0))
        assertEquals(CodecChange.STALE, simulate(1, requests = 0))
        assertEquals(CodecChange.REJECTED, simulate(0, accept = false))
        assertEquals(CodecChange.TIMEOUT, simulate(0))
        assertEquals(CodecChange.REVERTED, simulate(0, 1, 0))
        assertEquals(CodecChange.UNAVAILABLE, simulate(0, 1, null))
        assertEquals(CodecChange.CONFIRMED, simulate(0, 0, 1, 1))
    }
}
