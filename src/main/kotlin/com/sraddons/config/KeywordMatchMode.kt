package com.sraddons.config

enum class KeywordMatchMode {
    CONTAINS,
    STARTS_WITH,
    ENDS_WITH,
    EXACT,
    ;

    fun matches(
        keyword: String,
        text: String,
    ): Boolean =
        when (this) {
            CONTAINS -> text.contains(keyword, ignoreCase = true)
            STARTS_WITH -> text.startsWith(keyword, ignoreCase = true)
            ENDS_WITH -> text.endsWith(keyword, ignoreCase = true)
            EXACT -> text.equals(keyword, ignoreCase = true)
        }
}
