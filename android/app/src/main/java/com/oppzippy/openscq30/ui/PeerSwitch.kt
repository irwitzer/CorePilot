package com.oppzippy.openscq30.ui

import com.oppzippy.openscq30.features.soundcoredevice.ConnectionTrace.Event
import com.oppzippy.openscq30.lib.bindings.OpenScq30Exception
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal data class PeerState(val options: List<String>, val active: List<String>)
internal enum class SwitchResult { CONNECTED, RESTORED, FAILED, RECOVERY_FAILED }

// Serialize the two commands against reported device state. Never evict a third
// party that acquired the slot during a timeout, retry or delayed response.
internal suspend fun switchPeers(
    changes: Flow<PeerState>,
    keep: String,
    target: String,
    previous: String?,
    recover: Boolean,
    mark: (Event) -> Unit,
    retryFallback: String? = null,
    send: suspend (List<String>) -> Unit,
): SwitchResult {
    fun PeerState.isPair(peer: String) = active.size == 2 && keep in active && peer in active
    fun PeerState.free() = active.singleOrNull() == keep && keep in options
    suspend fun attempt(block: suspend () -> Boolean): Boolean = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: OpenScq30Exception) {
        false
    } catch (_: IllegalStateException) {
        false
    }
    suspend fun connect(peer: String): Boolean {
        val current = changes.first()
        if (current.isPair(peer)) return true
        if (!current.free() || peer !in current.options) return false
        send(listOf(keep, peer))
        return changes.first { it.options.isNotEmpty() && (!it.free() || peer !in it.options) }.isPair(peer)
    }
    val start = changes.first()
    if (!canSwitch(start.options, start.active, keep, target, previous)) return SwitchResult.FAILED
    val switched = attempt {
        if (previous != null) {
            mark(Event.RELEASING)
            val state = withTimeoutOrNull(4000L) {
                send(listOf(keep))
                changes.first { it.options.isNotEmpty() && !it.isPair(previous) }
            } ?: return@attempt false
            if (state.isPair(target)) return@attempt true
            if (!state.free()) return@attempt false
            mark(Event.SLOT_FREE)
        }
        mark(Event.CONNECTING_PEER)
        withTimeoutOrNull(9000L) { connect(target) } == true
    }
    if (switched || changes.first().isPair(target)) return SwitchResult.CONNECTED
    // A retry starts with a free slot after an unsuccessful rollback. Do not
    // release that slot again or assume the previous source is still active.
    val fallback = previous ?: retryFallback?.takeIf { it != target && it != keep && it in start.options }
    var attempted = false
    if (fallback != null && recover && changes.first().free()) {
        // Allow a late acknowledgement to win before issuing a competing command.
        delay(450)
        for (index in 0..1) {
            if (index == 1) delay(1500)
            val snapshot = changes.first()
            if (!snapshot.free() || fallback !in snapshot.options || target !in snapshot.options) break
            attempted = true
            mark(Event.RESTORING)
            if (attempt { withTimeoutOrNull(7000L) { connect(fallback) } == true }) break
        }
    }
    val final = changes.first()
    if (final.isPair(target)) return SwitchResult.CONNECTED
    if (fallback != null && final.isPair(fallback)) {
        mark(Event.RESTORED)
        return SwitchResult.RESTORED
    }
    return if (attempted) SwitchResult.RECOVERY_FAILED else SwitchResult.FAILED
}

internal fun orderedPeers(saved: List<String>, ids: List<String>, pin: String?): List<String> =
    (listOfNotNull(pin) + saved + ids).filter { it in ids }.distinct()

internal fun movePeer(order: List<String>, pin: String?, id: String, delta: Int): List<String> {
    val index = order.indexOf(id)
    val next = index + delta
    if (index < 0 || next !in order.indices || id == pin || order[next] == pin) return order
    return order.toMutableList().apply { add(next, removeAt(index)) }
}
