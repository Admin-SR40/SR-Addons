package com.sraddons.config

import com.sraddons.util.TitleUtil
import net.minecraft.SharedConstants

data class ChatAlertRule(
    val enabled: Boolean = true,
    val keyword: String = "",
    val subtitle: String = "",
    val cooldownTicks: Int = DEFAULT_COOLDOWN_TICKS,
    val durationTicks: Int = DEFAULT_DURATION_TICKS,
    val matchMode: KeywordMatchMode = KeywordMatchMode.CONTAINS,
    val sound: AlertSound? = null,
) {
    fun matches(text: String): Boolean = matchMode.matches(keyword, text)

    companion object {
        const val DEFAULT_COOLDOWN_TICKS = 100
        const val DEFAULT_DURATION_TICKS = TitleUtil.DEFAULT_SUBTITLE_TICKS

        internal fun legacyCooldownTicks(seconds: Int): Int =
            (seconds.toLong() * SharedConstants.TICKS_PER_SECOND).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

        /** Reproduce the old matcher, including its omitted fields and cooldown fallback. */
        fun fromLegacy(entry: String): ChatAlertRule? {
            val fields = entry.split(" | ", limit = 5).map { it.trim() }
            if (fields.size < 2 || fields[0].isEmpty() || fields[1].isEmpty()) return null
            val ignorePrefix = fields.getOrElse(3) { "yes" }.equals("yes", ignoreCase = true)
            val ignoreSuffix = fields.getOrElse(4) { "yes" }.equals("yes", ignoreCase = true)
            return ChatAlertRule(
                keyword = fields[0],
                subtitle = fields[1],
                cooldownTicks = fields.getOrNull(2)?.toIntOrNull()?.let(::legacyCooldownTicks) ?: DEFAULT_COOLDOWN_TICKS,
                matchMode =
                    when {
                        !ignorePrefix && !ignoreSuffix -> KeywordMatchMode.EXACT
                        !ignorePrefix -> KeywordMatchMode.STARTS_WITH
                        !ignoreSuffix -> KeywordMatchMode.ENDS_WITH
                        else -> KeywordMatchMode.CONTAINS
                    },
            )
        }
    }
}
