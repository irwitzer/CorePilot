@file:android.annotation.SuppressLint("MissingPermission")
@file:Suppress("DEPRECATION")

package com.oppzippy.openscq30.ui

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothCodecStatus
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.annotation.RequiresApi
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// Manufacturer capability notes are never inputs to negotiation, selection or verification.
internal fun documentedCodecs(model: String?) = when (model) {
    "SoundcoreA3968" -> "SBC, AAC"
    "SoundcoreA31B1" -> "SBC, MPEG-2 AAC-LC"
    else -> null
}

internal enum class CodecIssue { PROFILE, UNLINKED, LE, PERMISSION, DENIED, BLOCKED, EMPTY }

internal fun codecIssue(error: Exception): CodecIssue = when {
    error is SecurityException || error.cause is SecurityException -> CodecIssue.DENIED
    else -> CodecIssue.BLOCKED
}

internal data class CodecReading(
    val active: Int? = null,
    val selectable: Set<Int> = emptySet(),
    val issue: CodecIssue? = null,
    val writable: Boolean = true,
    val names: Map<Int, String> = emptyMap(),
) {
    val alternatives get() = if (!writable || active == null || active !in selectable || issue != null) {
        emptySet()
    } else {
        selectable - active
    }

    fun label(id: Int) = names[id] ?: when (id) {
        0 -> "SBC"
        1 -> "AAC"
        2 -> "aptX"
        3 -> "aptX HD"
        4 -> "LDAC"
        5 -> "LC3"
        6 -> "Opus"
        else -> "Codec #$id"
    }
}

internal enum class CodecChange { CONFIRMED, REVERTED, TIMEOUT, UNAVAILABLE, REJECTED, STALE }

// No persistent preference. Only new observations on the same connection can confirm a switch.
internal suspend fun verifyCodecChange(
    initial: Int,
    target: Int,
    read: suspend () -> CodecReading,
    request: suspend () -> Boolean,
    wait: suspend (Long) -> Unit = { delay(it) },
): CodecChange {
    val now = read()
    if (now.active != initial || target !in now.alternatives) return CodecChange.STALE
    if (!request()) return CodecChange.REJECTED
    val observed = withTimeoutOrNull(5000) {
        repeat(20) {
            val value = read().active ?: return@withTimeoutOrNull CodecChange.UNAVAILABLE
            if (value == target) return@withTimeoutOrNull CodecChange.CONFIRMED
            wait(250)
        }
        CodecChange.TIMEOUT
    } ?: CodecChange.TIMEOUT
    if (observed != CodecChange.CONFIRMED) return observed
    wait(3000)
    return when (read().active) {
        target -> CodecChange.CONFIRMED
        null -> CodecChange.UNAVAILABLE
        else -> CodecChange.REVERTED
    }
}

internal fun BluetoothAdapter.a2dp(context: Context) = callbackFlow<BluetoothA2dp?> {
    val proxy = AtomicReference<BluetoothProfile?>()
    val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, service: BluetoothProfile) {
            proxy.set(service)
            if (trySend(service as? BluetoothA2dp).isFailure && proxy.compareAndSet(service, null)) {
                closeProfileProxy(profile, service)
            }
        }
        override fun onServiceDisconnected(profile: Int) {
            trySend(null)
        }
    }
    if (!getProfileProxy(context, listener, BluetoothProfile.A2DP)) close()
    awaitClose { proxy.getAndSet(null)?.let { closeProfileProxy(BluetoothProfile.A2DP, it) } }
}

/** Android exposes the status data type separately from access to the profile methods.
 * A missing or restricted method ends this operation. Never use phone-wide codec support as a fallback.
 */
@RequiresApi(33)
internal class CodecAccess(private val profile: BluetoothA2dp, private val address: String, context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val getter by lazy {
        BluetoothA2dp::class.java.getMethod("getCodecStatus", BluetoothDevice::class.java)
    }
    private val setter by lazy {
        runCatching {
            BluetoothA2dp::class.java.getMethod(
                "setCodecConfigPreference",
                BluetoothDevice::class.java,
                BluetoothCodecConfig::class.java,
            )
        }.getOrNull()
    }

    private fun noClassicLink(): CodecIssue {
        val le = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.address.equals(address, true) &&
                it.type in listOf(AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
        return if (le) CodecIssue.LE else CodecIssue.UNLINKED
    }

    private fun connected() = profile.connectedDevices.singleOrNull { it.address.equals(address, true) }

    suspend fun read(): CodecReading = withContext(Dispatchers.IO) {
        try {
            val device = connected() ?: return@withContext CodecReading(issue = noClassicLink())
            val status = getter.invoke(profile, device) as? BluetoothCodecStatus
            val active = status?.codecConfig
            val options = try {
                status?.codecsSelectableCapabilities.orEmpty()
            } catch (_: RuntimeException) {
                emptyList()
            }
            val names = if (Build.VERSION.SDK_INT >= 35) {
                (options + listOfNotNull(active)).mapNotNull { config ->
                    runCatching { config.extendedCodecType?.codecName }.getOrNull()
                        ?.takeIf { it.isNotBlank() }?.let { config.codecType to it }
                }.toMap()
            } else {
                emptyMap()
            }
            val id = active?.codecType?.takeIf { it >= 0 }
            val selectable = options.map { it.codecType }.filter { it >= 0 }.toSet()
            CodecReading(
                active = id,
                selectable = selectable,
                issue = CodecIssue.EMPTY.takeIf { id == null && selectable.isEmpty() },
                writable = id != null && id in selectable && selectable.size > 1 && setter != null,
                names = names,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CodecReading(issue = codecIssue(e))
        }
    }

    suspend fun change(from: Int, target: Int): CodecChange = verifyCodecChange(from, target, ::read, request = {
        withContext(Dispatchers.IO) {
            val device = connected() ?: return@withContext false
            val config = BluetoothCodecConfig.Builder().setCodecType(target)
                .setCodecPriority(BluetoothCodecConfig.CODEC_PRIORITY_HIGHEST).build()
            val method = setter ?: return@withContext false
            method.invoke(profile, device, config) != false
        }
    })
}
