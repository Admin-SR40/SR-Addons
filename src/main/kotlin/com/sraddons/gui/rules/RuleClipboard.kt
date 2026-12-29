package com.sraddons.gui.rules

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.Strictness

/** Clipboard payloads are versioned separately for each type of rule. */
internal abstract class RuleClipboard<T : Any>(
    private val format: String,
) {
    private val gson = GsonBuilder().setStrictness(Strictness.STRICT).create()

    protected abstract fun read(obj: JsonObject): T

    protected open fun readLegacy(
        sourceFormat: String,
        obj: JsonObject,
    ): T = throw IllegalArgumentException("Unsupported rule format")

    fun encode(rules: List<T>): String {
        require(rules.isNotEmpty())
        val text = gson.toJson(mapOf("format" to format, "rules" to rules))
        require(text.length <= MAX_LENGTH)
        return text
    }

    fun decode(text: String): List<T> {
        require(text.length in 1..MAX_LENGTH)
        val root = requireNotNull(gson.fromJson(text, JsonObject::class.java))
        val sourceFormat = root.string("format")
        val items = root.getAsJsonArray("rules")
        require(items.size() > 0)
        return items.map {
            if (sourceFormat == format) read(it.asJsonObject) else readLegacy(sourceFormat, it.asJsonObject)
        }
    }

    protected fun JsonObject.string(key: String): String {
        val value = getAsJsonPrimitive(key)
        require(value.isString)
        val result = value.asString.trim()
        require(result.isNotEmpty() && result.none { it.isISOControl() })
        return result
    }

    protected fun JsonObject.boolean(key: String): Boolean {
        val value = getAsJsonPrimitive(key)
        require(value.isBoolean)
        return value.asBoolean
    }

    protected fun JsonObject.number(
        key: String,
        range: IntRange,
    ): Int {
        val value = getAsJsonPrimitive(key)
        require(value.isNumber)
        return value.asString.toInt().also { require(it in range) }
    }

    private companion object {
        const val MAX_LENGTH = 1_048_576
    }
}
