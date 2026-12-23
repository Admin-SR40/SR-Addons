package com.sraddons.feature.helper

/** Requires a continuous breach, then a full minute of recovery before rearming. */
internal class AlertTimer {
    private var since: Long? = null
    private var fired = false

    fun reset() {
        since = null
        fired = false
    }

    fun update(
        nowMs: Long,
        overLimit: Boolean,
        delaySeconds: Int,
    ): Boolean {
        if (overLimit == fired) {
            since = null
            return false
        }
        val started = since ?: nowMs.also { since = it }
        val required = if (fired) 60_000L else delaySeconds * 1_000L
        if (nowMs - started < required) return false
        since = null
        fired = overLimit
        return fired
    }
}
