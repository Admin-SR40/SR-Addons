package com.sraddons.feature.quickswap

internal data class SwapGroupHit(
    val index: Int,
    val itemIndex: Int = 0,
)

internal fun swapItemName(id: String) = id.split('_').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }

private fun String.searchKey() = lowercase().filterNot { it == '_' || it.isWhitespace() }

internal fun SwapProfile.searchGroups(
    query: String,
    displayNames: Map<String, String> = emptyMap(),
): List<SwapGroupHit> {
    val text = query.trim()
    if (text.isEmpty()) return groups.indices.map { SwapGroupHit(it) }
    val number = text.removePrefix("#").toIntOrNull()
    val term = text.searchKey()
    return groups.mapIndexedNotNull { index, ids ->
        val item =
            ids.indexOfFirst { id ->
                term.isNotEmpty() && (term in id.searchKey() || displayNames[id]?.searchKey()?.contains(term) == true)
            }
        when {
            item >= 0 -> SwapGroupHit(index, item)
            number == index + 1 || groupNames[index]?.contains(text, ignoreCase = true) == true -> SwapGroupHit(index)
            else -> null
        }
    }
}
