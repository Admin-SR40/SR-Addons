package com.sraddons.feature.carry

internal object SlayerMinibosses {
    const val VERSION = 1

    private val original =
        listOf(
            "Revenant Sycophant",
            "Revenant Champion",
            "Deformed Revenant",
            "Atoned Champion",
            "Atoned Revenant",
            "Tarantula Vermin",
            "Tarantula Beast",
            "Mutant Tarantula",
            "Primordial Jockey",
            "Primordial Viscount",
            "Pack Enforcer",
            "Sven Follower",
            "Sven Alpha",
            "Voidling Devotee",
            "Voidling Radical",
            "Voidcrazed Maniac",
            "Flare Demon",
            "Kindleheart Demon",
            "Burningsoul Demon",
        )

    val defaults = original + listOf("Follower Soul", "Primal Soul")

    // Only migrate an untouched pre-T5 list. A saved version distinguishes an intentional
    // removal of both new names from a list written before they existed.
    fun forLoad(
        names: List<String>,
        version: Int? = null,
    ): List<String> = if (version == null && names.toSet() == original.toSet()) defaults else names
}
