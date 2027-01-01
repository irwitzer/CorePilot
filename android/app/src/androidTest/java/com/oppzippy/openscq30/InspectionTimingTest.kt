package com.oppzippy.openscq30

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.inspector.WindowInspector
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.oppzippy.openscq30.ui.deviceselection.AudioCache
import com.oppzippy.openscq30.ui.deviceselection.AudioEntry
import com.oppzippy.openscq30.ui.deviceselection.BasicDetails
import com.oppzippy.openscq30.ui.deviceselection.CapabilityReport
import com.oppzippy.openscq30.ui.deviceselection.ScanPhase
import com.oppzippy.openscq30.ui.deviceselection.StandardProfile
import com.oppzippy.openscq30.ui.deviceselection.standardProfile
import java.util.concurrent.atomic.AtomicLong
import org.junit.Rule
import org.junit.Test

/**
 * Use -e owlRounds 30 for a distribution on physical hardware. "Cold" means empty
 * evidence cache at device selection, not process startup. This exercises the actual
 * offline page. The second interval replays SDP evidence and never initiates a scan.
 * Time to Compose idle is an upper bound, not a radio latency or a CI threshold.
 */
class InspectionTimingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun offlineSelectionAndLocalMatch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val rounds = InstrumentationRegistry.getArguments().getString("owlRounds")
            ?.toIntOrNull()?.coerceIn(1, 30) ?: 1
        val address = "offline-timing-fixture"
        val cache = AudioCache(instrumentation.targetContext, address)
        val current = mutableStateOf<AudioEntry?>(null)
        val timings = StringBuilder()
        var baseline = emptyList<android.view.View>()
        var frame = AtomicLong()
        compose.setContent {
            current.value?.let { item ->
                BasicDetails(item, live = false, close = {})
                if (Build.VERSION.SDK_INT >= 29 && rounds > 1) {
                    // Observe the dialog's first submitted frame independently of
                    // Compose idleness, window animation and UI test polling.
                    SideEffect {
                        val target = frame
                        WindowInspector.getGlobalWindowViews().firstOrNull { it !in baseline }
                            ?.viewTreeObserver?.registerFrameCommitCallback {
                                target.compareAndSet(0, SystemClock.elapsedRealtimeNanos())
                            }
                    }
                }
            }
        }
        try {
            repeat(rounds) { i ->
                val expected = StandardProfile.entries[i % StandardProfile.entries.size]
                val item = AudioEntry(address, expected.label, expected.label, null)
                val response = CapabilityReport(phase = ScanPhase.DONE, services = expected.services, sdp = true)
                cache.clear()
                for (warm in listOf(false, true)) {
                    if (warm) cache.save(response)
                    check(cache.load().standardProfile(item.name, true) == null)
                    val start = compose.runOnIdle {
                        if (Build.VERSION.SDK_INT >= 29 && rounds > 1) {
                            baseline = WindowInspector.getGlobalWindowViews()
                            frame = AtomicLong()
                        }
                        SystemClock.elapsedRealtimeNanos().also { current.value = item }
                    }
                    compose.waitForIdle()
                    val rendered = SystemClock.elapsedRealtimeNanos()
                    compose.onNodeWithText(item.alias).assertIsDisplayed()
                    val matchStart = SystemClock.elapsedRealtimeNanos()
                    check(response.standardProfile(item.name, true) == expected)
                    val matchTime = SystemClock.elapsedRealtimeNanos() - matchStart
                    val firstFrame = frame.get().takeIf { it > start }?.let { (it - start) / 1000 }
                    val idle = (rendered - start) / 1000
                    timings.appendLine("OwlTiming,$i,$warm,$idle,${matchTime / 1000},$firstFrame")
                    compose.runOnIdle { current.value = null }
                    compose.waitForIdle()
                }
            }
        } finally {
            cache.clear()
        }
        if (rounds > 1) {
            instrumentation.sendStatus(2, Bundle().apply { putString("stream", "\n$timings") })
        }
    }
}
