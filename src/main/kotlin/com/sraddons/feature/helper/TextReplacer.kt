package com.sraddons.feature.helper

import com.sraddons.config.SRConfig
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Style
import net.minecraft.util.FormattedCharSequence

/** Prevent a saved replacement from changing its own inputs, preview and delete confirmation. */
internal interface ReplacementEditor

object TextReplacer {
    private val defaults =
        linkedMapOf(
            "Admin_SR40" to ":g:cyanToLightBlue:Admin_SR40",
        )

    private val replacing = ThreadLocal.withInitial { false }

    private val customs: LinkedHashMap<String, String> = linkedMapOf()

    fun getCustoms(): Map<String, String> = synchronized(this) { customs.toMap() }

    private var loaded = false

    @Volatile
    private var patternSet = ReplacementPatterns(emptyList())

    @Synchronized
    fun init() {
        val saved = ReplaceTextsData.load()
        loaded = saved != null
        if (saved != null) {
            customs.clear()
            customs.putAll(saved)
        }
        rebuild()
    }

    @Synchronized
    fun rebuild() {
        patternSet =
            ReplacementPatterns(
                buildList {
                    if (SRConfig.settings.general.highlightDevName) addAll(defaults.toList())
                    addAll(customs.toList())
                },
            )
    }

    @Synchronized
    fun add(
        key: String,
        value: String,
    ): Boolean = key.isNotEmpty() && publish(LinkedHashMap(customs).apply { put(key, value) })

    @Synchronized
    fun remove(key: String): Boolean = key in customs && publish(LinkedHashMap(customs).apply { remove(key) })

    @Synchronized
    internal fun rules(): List<TextReplacement> = customs.map { (k, v) -> TextReplacement(k, v) }

    @Synchronized
    internal fun saveRules(
        original: List<TextReplacement>,
        next: List<TextReplacement>,
    ): Boolean {
        if (rules() != original) return false
        val updated = linkedMapOf<String, String>()
        for (rule in next) {
            if (rule.source.isEmpty() || updated.put(rule.source, rule.value) != null) return false
        }
        return publish(updated)
    }

    private fun publish(next: Map<String, String>): Boolean {
        if (!loaded || !ReplaceTextsData.save(next)) return false
        customs.clear()
        customs.putAll(next)
        rebuild()
        return true
    }

    fun replaceFormattedSeq(seq: FormattedCharSequence): FormattedCharSequence {
        val active = patternSet
        if (!SRConfig.settings.general.replaceTextsEnabled || active.minLength == Int.MAX_VALUE || replacing.get()) return seq
        if (Minecraft.getInstance().gui.screen() is ReplacementEditor) return seq

        replacing.set(true)
        try {
            // The plain text is built first: the vast majority of drawn sequences contain nothing
            // to replace, and this way they never allocate a style list or boxed code points.
            val clean =
                buildString {
                    seq.accept { _, _, codePoint ->
                        appendCodePoint(codePoint)
                        true
                    }
                }
            if (clean.length < active.minLength) return seq
            if (isModMessage(clean)) return seq

            val matches = active.find(clean)
            if (matches.isEmpty()) return seq

            return applyReplacements(seq, clean, matches)
        } finally {
            replacing.set(false)
        }
    }

    internal fun applyReplacements(
        seq: FormattedCharSequence,
        clean: String,
        matches: List<Triple<Int, Int, String>>,
    ): FormattedCharSequence {
        // String.indexOf returns UTF-16 offsets, while the font emits one style per code point.
        val styles = arrayOfNulls<Style>(clean.length)
        var offset = 0
        seq.accept { _, style, codePoint ->
            styles[offset] = style
            offset += Character.charCount(codePoint)
            true
        }

        fun slice(
            from: Int,
            to: Int,
        ) = FormattedCharSequence { sink ->
            var i = from
            while (i < to) {
                val point = clean.codePointAt(i)
                if (!sink.accept(i - from, styles[i] ?: Style.EMPTY, point)) return@FormattedCharSequence false
                i += Character.charCount(point)
            }
            true
        }

        val segments = mutableListOf<FormattedCharSequence>()
        var pos = 0
        for ((start, end, replacement) in matches) {
            if (pos < start) segments.add(slice(pos, start))
            segments.add(ReplacementValue.parse(replacement).preview().visualOrderText)
            pos = end
        }
        if (pos < clean.length) segments.add(slice(pos, clean.length))
        return FormattedCharSequence.composite(segments)
    }

    private fun isModMessage(text: String): Boolean = text.contains("[SR-Addons]") || text.contains("[ReplaceTexts]")
}
