package com.oppzippy.openscq30.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val RATE = 48000

// Short raised-cosine envelopes avoid abrupt sample transitions. Keep headroom
// for music and never request audio focus or change the system volume.
internal fun hintSamples(success: Boolean): ShortArray {
    val notes = if (success) listOf(494, 659) else listOf(494, 370)
    return ShortArray(RATE * 30 / 100) { index ->
        val t = (index % (RATE * 15 / 100)).toDouble() / RATE
        val wave = sin(2 * PI * notes[index / (RATE * 15 / 100)] * t)
        val envelope = sin(PI * (t / 0.135).coerceAtMost(1.0))
        (wave * envelope * envelope * 2300).toInt().toShort()
    }
}

internal suspend fun playHint(context: Context, address: String, success: Boolean) = withContext(Dispatchers.IO) {
    if (Build.VERSION.SDK_INT < 28) return@withContext
    val audio = context.getSystemService(AudioManager::class.java) ?: return@withContext
    if (audio.mode != AudioManager.MODE_NORMAL ||
        audio.ringerMode != AudioManager.RINGER_MODE_NORMAL
    ) {
        return@withContext
    }
    val route = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP && it.address.equals(address, ignoreCase = true)
    } ?: return@withContext
    var track: AudioTrack? = null
    try {
        val output = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setBufferSizeInBytes(RATE / 2).build()
        track = output
        if (!output.setPreferredDevice(route)) return@withContext
        output.play()
        // Check the actual route with silence before sending audible samples.
        if (output.write(ShortArray(9600), 0, 9600) != 9600) return@withContext
        delay(85)
        val samples = hintSamples(success)
        for (i in samples.indices step 480) {
            if (output.routedDevice?.id != route.id) return@withContext
            if (output.write(samples, i, 480) != 480) return@withContext
        }
        delay(420)
    } catch (_: IllegalStateException) {
        // A route may disappear between the device query and track creation.
    } catch (_: IllegalArgumentException) {
        // Unsupported audio format. The visual status remains authoritative.
    } finally {
        track?.release()
    }
}
