package com.sraddons.compatibility.skyblocker

// COMPAT HEAD (SkyBlocker)
internal class SackRequest private constructor(
    private val itemId: String,
    val amount: Int,
) {
    fun command(text: String): String? {
        val count = parse(text) ?: return null
        return "gfs $itemId $count"
    }

    companion object {
        private val validId = Regex("[A-Z0-9_]+(?:-[0-9]+)?")

        // The NEU repository stores legacy item data as INK_SACK-4.
        // Hypixel expects the original SkyBlock ID INK_SACK:4.
        fun create(
            id: String,
            known: Set<*>,
            ingredients: List<Pair<String, Int>>? = null,
        ): SackRequest? {
            val neuId = id.replace(':', '-')
            if (neuId !in known || !validId.matches(neuId)) return null
            val total =
                ingredients?.sumOf { (raw, count) ->
                    if (raw.replace(':', '-') == neuId) count.toLong() else 0L
                } ?: 1L
            if (total !in 1L..Int.MAX_VALUE) return null
            return SackRequest(neuId.replace('-', ':'), total.toInt())
        }

        fun parse(text: String): Int? = text.toIntOrNull()?.takeIf { it > 0 && text.all { digit -> digit in '0'..'9' } }

        fun step(
            text: String,
            delta: Int,
        ): Int = ((parse(text) ?: 0).toLong() + delta).coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
    }
}
// COMPAT END (SkyBlocker)
