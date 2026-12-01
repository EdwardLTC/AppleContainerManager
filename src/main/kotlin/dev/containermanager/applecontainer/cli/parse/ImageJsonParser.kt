package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.ExposedPort
import dev.containermanager.applecontainer.cli.model.ImageInfo
import kotlinx.serialization.json.*

object ImageJsonParser {
    
    fun parseList(raw: String): List<ImageInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                val configuration = obj["configuration"]?.jsonObject
                val variant = obj["variants"]?.jsonArray?.firstOrNull()?.jsonObject
                val platform = variant?.get("platform")?.jsonObject

                ImageInfo(
                    reference = configuration?.get("name")?.jsonPrimitive?.contentOrNull ?: "unknown",
                    id = obj["id"]?.jsonPrimitive?.contentOrNull,
                    digest = obj["digest"]?.jsonPrimitive?.contentOrNull,
                    createdAt = configuration?.get("creationDate")?.jsonPrimitive?.contentOrNull,
                    sizeBytes = variant?.get("size")?.jsonPrimitive?.longOrNull,
                    os = platform?.get("os")?.jsonPrimitive?.contentOrNull,
                    architecture = platform?.get("architecture")?.jsonPrimitive?.contentOrNull,
                    exposedPorts = parseExposedPorts(variant ?: JsonObject(emptyMap())),
                )
            }.getOrNull()
        }
    }

    private val portRegex = Regex("""\b(\d{1,5})/(tcp|udp)\b""", RegexOption.IGNORE_CASE)

    private fun parseExposedPorts(variant: JsonObject): List<ExposedPort> {
        return variant["config"]
            ?.jsonObject
            ?.get("history")
            ?.jsonArray
            ?.mapNotNull {
                it.jsonObject["created_by"]
                    ?.jsonPrimitive
                    ?.contentOrNull
            }
            ?.flatMap { createdBy ->
                portRegex.findAll(createdBy).map { match ->
                    ExposedPort(
                        port = match.groupValues[1].toInt(),
                        protocol = match.groupValues[2].lowercase()
                    )
                }.toList()
            }
            ?.distinct()
            ?: emptyList()
    }
}
