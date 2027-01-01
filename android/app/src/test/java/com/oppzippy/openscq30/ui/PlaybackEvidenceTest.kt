package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.ui.deviceselection.PlaybackEvidence
import com.oppzippy.openscq30.ui.deviceselection.PlaybackSample
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackEvidenceTest {
    private val two = setOf("earbuds", "speaker")
    private val one = setOf("earbuds")
    private val observer = PlaybackEvidence("earbuds")

    @Test fun singleStreamWithTwoEndpointsAndPause() {
        assertEquals(PlaybackSample.PAUSED, observer.sample("a", two, emptySet(), false))
        assertEquals(PlaybackSample.SETTLING, observer.sample("a", two, emptySet(), true))
        assertEquals(PlaybackSample.PLAYING, observer.sample("a", two, one, true))
        assertEquals(PlaybackSample.SETTLING, observer.sample("a", two, one, false))
        assertEquals(PlaybackSample.PAUSED, observer.sample("a", two, emptySet(), false))
    }

    @Test fun t21_ambiguousRouteNewEndpointAndStaleOrMultipleStreamsInvalidateTheTrial() {
        assertEquals(PlaybackSample.PLAYING, observer.sample("a", two, one, true))
        assertEquals(PlaybackSample.INVALID, observer.sample(null, two, one, true))
        assertEquals(PlaybackSample.INVALID, observer.sample("b", two, one, true))
        assertEquals(PlaybackSample.INVALID, observer.sample("a", one, one, true))
        assertEquals(PlaybackSample.INVALID, observer.sample("a", two, setOf("speaker"), true))
        assertEquals(PlaybackSample.INVALID, observer.sample("a", two, two, true))
    }
}
