package com.oppzippy.openscq30.features.soundcoredevice.service

import android.app.ActivityManager
import android.content.Context
import android.media.AudioManager
import com.oppzippy.openscq30.ui.deviceselection.isOutput

/** Only paired audio endpoints with a control session can receive actions.
 * A pause preserves the last unambiguous sink while it is still linked.
 */
internal fun actionTarget(
    linked: Set<String>,
    playing: String?,
    lastPlaying: String?,
    chosen: String?,
    current: String,
): String? = listOfNotNull(playing, lastPlaying, chosen).firstOrNull { it in linked }
    ?: current.takeIf { linked.singleOrNull() == it }

/** Keeps a confirmed A2DP sink through pauses. A stale or shared stream is never an action target. */
internal class PlaybackTarget {
    private var lastPlaying: String? = null
    var links: Set<String> = emptySet()
        set(value) {
            field = value
            lastPlaying = lastPlaying?.takeIf(value::contains)
        }

    fun select(current: String, chosen: String?, streams: Set<String>, fallback: () -> String?): String? {
        if (streams.size > 1 || streams.any { it !in links }) return null
        val playing = streams.singleOrNull() ?: fallback()?.takeIf(links::contains)
        if (playing != null) lastPlaying = playing
        return actionTarget(links, playing, lastPlaying, chosen?.uppercase(), current.uppercase())
    }
}

internal class ActionTarget(private val context: Context, private val activeStreams: () -> Set<String>) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val playback = PlaybackTarget()

    fun updateLinks(links: Set<String>) {
        playback.links = links
    }

    // Some Android builds expose multiple sinks in AudioManager while only one A2DP stream is playing.
    // Recheck the live profile on every action instead of trusting a broadcast address.
    fun select(current: String, chosen: String?) = playback.select(current, chosen, activeStreams()) {
        if (audio.isMusicActive) playback.links.singleOrNull { audio.isOutput(it, context) } else null
    }

    // Do not tear down the model that the user is currently editing in the foreground.
    fun canFollow() = ActivityManager.RunningAppProcessInfo().also {
        ActivityManager.getMyMemoryState(it)
    }.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}
