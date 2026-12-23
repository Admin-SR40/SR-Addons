package com.sraddons.config

data class AlertSoundsConfig(
    var enabled: Boolean = false,
    var ragCast: AlertSound = AlertSound(),
    var ragCancel: AlertSound = AlertSound(),
    var ping: AlertSound = AlertSound(),
    var tps: AlertSound = AlertSound(),
    val keywords: MutableMap<String, AlertSound> = mutableMapOf(),
) {
    // Match keywords case-insensitively, just like the alert matcher. Reordering
    // rules or changing subtitle text and cooldowns must not move their sounds.
    fun keyword(keyword: String): AlertSound? = keywords[keyword.trim().lowercase()]

    fun retainKeywords(entries: List<String>) {
        if (keywords.isEmpty()) return
        val active = entries.mapTo(hashSetOf()) { it.substringBefore(" | ").trim().lowercase() }
        keywords.entries.removeIf { it.key !in active || it.value == DEFAULT }
    }

    fun resolve(sound: AlertSound?): AlertSound = if (enabled && sound != null) sound else DEFAULT

    private companion object {
        val DEFAULT = AlertSound()
    }
}

data class AlertSound(
    val id: String = "minecraft:block.note_block.pling",
    val volume: Int = 100,
    val pitch: Int = 100,
    val plays: Int = 1,
    val intervalTicks: Int = 5,
    val showSubtitle: Boolean = true,
) {
    // Bound values from manually edited configs, particularly the number of delayed sounds.
    fun bounded(): AlertSound =
        copy(
            volume = volume.coerceIn(0, 100),
            pitch = pitch.coerceIn(50, 200),
            plays = plays.coerceIn(1, 4),
            intervalTicks = intervalTicks.coerceIn(1, 20),
        )
}
