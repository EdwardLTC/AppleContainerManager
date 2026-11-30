package dev.containermanager.applecontainer.cli.parse

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Shared JSON configuration and common parsing helpers for CLI responses. */
object CliJson {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun safeParseArray(raw: String): JsonArray? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return JsonArray(emptyList())
        return runCatching {
            when (val element: JsonElement = json.parseToJsonElement(trimmed)) {
                is JsonArray -> element
                is JsonObject -> JsonArray(listOf(element))
                else -> JsonArray(emptyList())
            }
        }.getOrNull()
    }

    fun formatCompactBytes(bytes: Long): String {
        val units = listOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= 1024 && unitIndex < units.lastIndex) {
            value /= 1024
            unitIndex++
        }
        return "%.1f%s".format(value, units[unitIndex])
    }
}
