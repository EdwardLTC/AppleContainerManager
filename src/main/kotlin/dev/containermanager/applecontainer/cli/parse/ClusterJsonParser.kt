package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.ClusterInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object ClusterJsonParser {

    fun parseList(raw: String): List<ClusterInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { element ->
            runCatching {
                val obj = element.jsonObject
                val config = obj["configuration"]?.jsonObject
                val statusObj = obj["status"]?.jsonObject
                val name = obj["id"]?.jsonPrimitive?.contentOrNull
                    ?: config?.get("id")?.jsonPrimitive?.contentOrNull
                    ?: obj["name"]?.jsonPrimitive?.contentOrNull
                    ?: "unknown"
                val state = statusObj?.get("state")?.jsonPrimitive?.contentOrNull
                    ?: obj["state"]?.jsonPrimitive?.contentOrNull
                val nodeImage = config?.get("nodeImage")?.jsonPrimitive?.contentOrNull
                    ?: config?.get("image")?.jsonPrimitive?.contentOrNull
                val nodeCount = statusObj?.get("nodes")?.jsonArray?.size
                ClusterInfo(name = name, status = state, nodeImage = nodeImage, nodeCount = nodeCount)
            }.getOrNull()
        }
    }
}
