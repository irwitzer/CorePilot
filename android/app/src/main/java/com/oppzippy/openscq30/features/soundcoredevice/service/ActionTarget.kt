package com.oppzippy.openscq30.features.soundcoredevice.service

/** Only live control sessions with at least one usable row enter the election.
 * The current route may be a phone, a speaker without controls, or unknown.
 * Preserve the last session in those cases, including during a handoff.
 */
internal data class ActionTarget(
    val session: String,
    val address: String,
    val lastUse: Long,
    val noise: Boolean,
    val peers: Boolean,
)

internal fun actionTarget(candidates: List<ActionTarget>, output: String?, previous: String?): ActionTarget? {
    val eligible = candidates.filter { it.noise || it.peers }
    return eligible.singleOrNull { it.address.equals(output, true) }
        ?: eligible.firstOrNull { it.session == previous }
        ?: eligible.maxByOrNull { it.lastUse }
}

internal fun needsRouting(candidates: List<ActionTarget>) = candidates.count { it.noise || it.peers } > 1

internal fun acceptsAction(displayed: String?, selected: String?, requested: String?) =
    displayed != null && displayed == selected && selected == requested
