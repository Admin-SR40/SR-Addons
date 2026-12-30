package com.sraddons.compatibility.skyblocker

// COMPAT HEAD (SkyBlocker)

/** Shared by the ingredients on one recipe page. The bag count is never part of the inventory total. */
internal class RecipeBatch(
    private val outputPerCraft: Int,
) {
    var crafts = 1
        private set

    data class Amounts(
        val output: Int,
        val required: Int,
        val owned: Int,
    ) {
        val missing: Int get() = (required - owned).coerceAtLeast(0)
    }

    fun plan(
        count: Int,
        perCraft: Int,
        owned: Int,
    ): Amounts? {
        if (count <= 0 || owned < 0 || outputPerCraft <= 0 || perCraft <= 0) return null
        val output = count.toLong() * outputPerCraft
        val required = count.toLong() * perCraft
        if (output > Int.MAX_VALUE || required > Int.MAX_VALUE) return null
        crafts = count
        return Amounts(output.toInt(), required.toInt(), owned)
    }
}
// COMPAT END (SkyBlocker)
