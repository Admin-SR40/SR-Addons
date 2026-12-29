package com.sraddons.config

data class ChatAlertRule(
    val enabled: Boolean = true,
    val keyword: String = "",
    val subtitle: String = "",
    val cooldown: Int = 5,
    val matchMode: KeywordMatchMode = KeywordMatchMode.CONTAINS,
    val sound: AlertSound? = null,
) {
    fun matches(text: String): Boolean = matchMode.matches(keyword, text)

    companion object {
        /** Reproduce the old matcher, including its omitted fields and cooldown fallback. */
        fun fromLegacy(entry: String): ChatAlertRule? {
            val fields = entry.split(" | ", limit = 5).map { it.trim() }
            if (fields.size < 2 || fields[0].isEmpty() || fields[1].isEmpty()) return null
            val ignorePrefix = fields.getOrElse(3) { "yes" }.equals("yes", ignoreCase = true)
            val ignoreSuffix = fields.getOrElse(4) { "yes" }.equals("yes", ignoreCase = true)
            return ChatAlertRule(
                keyword = fields[0],
                subtitle = fields[1],
                cooldown = fields.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 5,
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
