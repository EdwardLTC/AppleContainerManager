package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.ExposedPort
import dev.containermanager.applecontainer.cli.model.ImageInfo
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object ImageJsonParser {

    private val exposeRegex = Regex("""EXPOSE\s+(?:(?:map)?\[([^]]+)]|(\d+(?:/\w+)?))""")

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
                exposeRegex.findAll(createdBy).flatMap { match ->
                    val raw = match.groupValues[1].ifEmpty { match.groupValues[2] }

                    raw.split(",")
                        .asSequence()
                        .mapNotNull { value ->
                            val parts = value.trim().replace("\\/", "/").split("/")

                            val port = parts
                                .firstOrNull()
                                ?.toIntOrNull()
                                ?: return@mapNotNull null

                            ExposedPort(
                                port = port,
                                protocol = parts.getOrElse(1) { "tcp" }.substringBefore(":"),
                            )
                        }
                }.toList()
            }
            ?.distinct()
            ?: emptyList()
    }
}
