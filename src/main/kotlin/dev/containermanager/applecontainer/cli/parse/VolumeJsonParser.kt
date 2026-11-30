package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.VolumeInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object VolumeJsonParser {

    fun parseList(raw: String): List<VolumeInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { element ->
            runCatching {
                val obj = element.jsonObject
                val config = obj["configuration"]?.jsonObject ?: return@runCatching null

                VolumeInfo(
                    name = config["name"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                    driver = config["driver"]?.jsonPrimitive?.contentOrNull,
                    sizeBytes = config["sizeInBytes"]?.jsonPrimitive?.longOrNull,
                    createdAt = config["creationDate"]?.jsonPrimitive?.contentOrNull,
                )
            }.getOrNull()
        }
    }
}
