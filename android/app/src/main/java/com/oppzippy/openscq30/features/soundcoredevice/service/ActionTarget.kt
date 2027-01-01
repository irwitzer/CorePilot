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

internal class ActionTarget(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var lastPlaying: String? = null
    var links: Set<String> = emptySet()
        set(value) {
            field = value
            lastPlaying = lastPlaying?.takeIf(value::contains)
        }

    fun select(current: String, chosen: String?): String? {
        val playing = if (audio.isMusicActive) {
            links.singleOrNull { audio.isOutput(it, context) }
        } else {
            null
        }
        if (playing != null) lastPlaying = playing
        return actionTarget(links, playing, lastPlaying, chosen?.uppercase(), current.uppercase())
    }

    // Do not tear down the model that the user is currently editing in the foreground.
    fun canFollow() = ActivityManager.RunningAppProcessInfo().also {
        ActivityManager.getMyMemoryState(it)
    }.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
}
