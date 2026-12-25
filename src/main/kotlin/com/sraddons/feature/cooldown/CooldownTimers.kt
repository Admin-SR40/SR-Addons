package com.sraddons.feature.cooldown

import java.util.EnumMap

internal class CooldownTimers {
    data class Window(
        val start: Long,
        val duration: Long,
    ) {
        fun remaining(now: Long): Long = (start + duration - now).coerceIn(0, duration)

        fun seconds(now: Long): Long = (remaining(now) + 999) / 1_000

        fun shadeHeight(now: Long): Int = ((remaining(now) * 16 + duration - 1) / duration).toInt()
    }

    private val active = EnumMap<Ability, Window>(Ability::class.java)
    private val buffs = EnumMap<Ability, Window>(Ability::class.java)
    private val pending = EnumMap<Ability, Long>(Ability::class.java)

    val empty: Boolean get() = active.isEmpty() && buffs.isEmpty()

    fun reset() {
        active.clear()
        buffs.clear()
        pending.clear()
    }

    fun expect(
        ability: Ability,
        now: Long,
    ) {
        pending[ability] = now
    }

    // A click alone is not proof of a cast. A matching sound alone may be another player.
    fun consumeClick(
        ability: Ability,
        now: Long,
    ): Boolean = pending.remove(ability)?.let { now - it in 0L..1_200L } == true

    fun start(
        ability: Ability,
        now: Long,
        duration: Long,
        elapsed: Long = 0,
    ) {
        pending.remove(ability)
        if (duration <= elapsed || current(ability, now) != null) return
        active[ability] = Window(now - elapsed, duration)
        // Howl's cooldown starts upon confirmation. A new cast refreshes the longer buff.
        if (ability == Ability.TUBA) startBuff(ability, now)
    }

    fun startBuff(
        ability: Ability,
        now: Long,
    ) {
        if (ability.buffSeconds > 0) buffs[ability] = Window(now, ability.buffSeconds * 1_000L)
    }

    fun buffText(
        ability: Ability,
        now: Long,
    ): String? {
        val buff = buffs[ability] ?: return null
        val remaining = buff.remaining(now)
        if (remaining == 0L) return null
        if (ability == Ability.RAGNAROCK && remaining < 3_000L) {
            // Round up so the final fraction of a second never reads 0.0.
            val tenths = (remaining + 99) / 100
            return "${tenths / 10}.${tenths % 10}"
        }
        return buff.seconds(now).toString()
    }

    // The tick handler removes expired windows. Rendering and swap previews only read them.
    fun current(
        ability: Ability,
        now: Long,
    ): Window? = active[ability]?.takeIf { it.remaining(now) > 0 }

    fun itemOnCooldown(
        primary: Ability,
        now: Long,
    ): Boolean = current(primary, now) != null || (primary == Ability.GRAVITY_STORM && current(Ability.CELLS_ALIGNMENT, now) != null)

    inline fun forEachRevive(
        now: Long,
        showAll: Boolean,
        worn: Ability?,
        draw: (Ability, Window) -> Unit,
    ) {
        if (!showAll) {
            if (worn != null && worn.isMask) current(worn, now)?.let { draw(worn, it) }
            return
        }
        for (skill in Ability.entries) {
            if (skill.isMask || skill == Ability.PHOENIX) current(skill, now)?.let { draw(skill, it) }
        }
    }

    fun expire(now: Long) {
        active.values.removeIf { it.remaining(now) == 0L }
        buffs.values.removeIf { it.remaining(now) == 0L }
    }
}
