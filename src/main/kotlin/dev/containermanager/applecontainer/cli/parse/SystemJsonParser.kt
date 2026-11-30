package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.SystemComponentVersion
import dev.containermanager.applecontainer.cli.model.SystemVersionInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object SystemJsonParser {

    fun parseVersion(raw: String): SystemVersionInfo {
        val root = CliJson.safeParseArray(raw) ?: return SystemVersionInfo(emptyList())
        val components = root.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                SystemComponentVersion(
                    appName = obj["appName"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                    version = obj["version"]?.jsonPrimitive?.contentOrNull ?: "",
                    buildType = obj["buildType"]?.jsonPrimitive?.contentOrNull,
                    commit = obj["commit"]?.jsonPrimitive?.contentOrNull,
                )
            }.getOrNull()
        }
        return SystemVersionInfo(components)
    }
}
