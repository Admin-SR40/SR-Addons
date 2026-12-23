package com.sraddons.feature.helper

import com.sraddons.feature.partycommands.utils.noControlCodes

/** A single cast may produce multiple sound packets and repeated action bars. */
internal class RagnarockCast {
    enum class Phase { WINDUP, SUCCESS, CANCELLED }

    private var channelAt: Long? = null
    private var channelStrength: Double? = null
    private var lastResultAt: Long? = null

    data class Success(
        val gained: Int?,
    )

    fun isChanneling(now: Long): Boolean = channelAt?.let { now - it in 0L..5_000L } == true

    fun begin(
        now: Long,
        strength: Double?,
    ) {
        if (strength != null || !isChanneling(now)) channelStrength = strength
        channelAt = now
    }

    fun cancel(now: Long) {
        channelAt = null
        channelStrength = null
        lastResultAt = now
    }

    fun finish(
        now: Long,
        strength: Double? = null,
        soundConfirmed: Boolean = false,
    ): Success? {
        val channeling = isChanneling(now)
        if (!soundConfirmed && !channeling) return null
        if (lastResultAt?.let { now - it < 2_000L } == true) return null
        val value = strength ?: channelStrength.takeIf { channeling }
        channelAt = null
        channelStrength = null
        lastResultAt = now
        return Success(value?.let { (it * 1.5).toInt() })
    }

    companion object {
        const val PITCH = 1.4920635f
        private val strengthLine = Regex("""^Strength:\s*\+([0-9,]+(?:\.[0-9]+)?)""")
        private val cancellation = Regex("""Ragnarock was cancelled due to (?:being hit|taking damage)!""")

        fun isHowl(id: String): Boolean = id == "hypixel_skyblock:mob.wolf_howl1" || id == "hypixel_skyblock:mob.wolf_howl2"

        fun isCancellation(text: String): Boolean = cancellation.matches(text.noControlCodes.trim())

        fun readStrength(line: String): Double? {
            if ("Strength" !in line) return null
            val number = strengthLine.find(line.noControlCodes.trim())?.groupValues?.get(1) ?: return null
            return number.replace(",", "").toDoubleOrNull()
        }
    }
}
