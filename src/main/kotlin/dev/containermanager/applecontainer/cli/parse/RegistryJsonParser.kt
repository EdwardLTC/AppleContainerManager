package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.RegistryLoginInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object RegistryJsonParser {

    fun parseList(raw: String): List<RegistryLoginInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { el ->
            runCatching {
                // Schema isn't documented; surfaced via raw output in the UI instead.
                RegistryLoginInfo(
                    host = el.jsonObject["host"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                    username = el.jsonObject["username"]?.jsonPrimitive?.contentOrNull,
                )
            }.getOrNull()
        }
    }
}