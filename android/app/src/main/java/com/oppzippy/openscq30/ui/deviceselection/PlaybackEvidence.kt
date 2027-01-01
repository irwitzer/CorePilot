package com.oppzippy.openscq30.ui.deviceselection

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.content.Context
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build

internal enum class PlaybackSample { PLAYING, PAUSED, SETTLING, INVALID }

/** Do not infer the destination from music activity alone. Several connected A2DP sinks
 * can appear as simultaneous outputs on Samsung even when only one actually plays.
 */
internal class PlaybackEvidence(private val address: String) {
    private var initialRoute: String? = null
    private var initialLinks: Set<String>? = null

    fun sample(route: String?, links: Set<String>, streams: Set<String>, music: Boolean): PlaybackSample {
        if (route.isNullOrEmpty() || address !in links || streams.size > 1 || streams.any { it != address }) {
            return PlaybackSample.INVALID
        }
        if (initialRoute == null) {
            initialRoute = route
            initialLinks = links
        }
        if (route != initialRoute || links != initialLinks) return PlaybackSample.INVALID
        return when {
            music != (address in streams) -> PlaybackSample.SETTLING
            music -> PlaybackSample.PLAYING
            else -> PlaybackSample.PAUSED
        }
    }

    @SuppressLint("MissingPermission")
    fun read(context: Context, profile: BluetoothA2dp?): PlaybackSample = runCatching {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.mode != AudioManager.MODE_NORMAL || Build.VERSION.SDK_INT < 30) return PlaybackSample.INVALID
        val route = MediaRouter2.getInstance(context).systemController.selectedRoutes.singleOrNull()?.id
        val endpoints = profile?.connectedDevices.orEmpty()
        if (profile != null && endpoints.any { it.address.equals(address, true) }) {
            val streams = endpoints.filter(profile::isA2dpPlaying).map { it.address.uppercase() }.toSet()
            sample(route, endpoints.map { it.address.uppercase() }.toSet(), streams, audio.isMusicActive)
        } else if (audio.isOutput(address, context)) {
            // Non-classic media can be observed only with an independently verified unique route.
            val playing = audio.isMusicActive
            sample(route, setOf(address), if (playing) setOf(address) else emptySet(), playing)
        } else {
            PlaybackSample.INVALID
        }
    }.getOrDefault(PlaybackSample.INVALID)
}
