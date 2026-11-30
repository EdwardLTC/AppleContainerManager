package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.NetworkInfo
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object NetworkJsonParser {

    fun parseList(raw: String): List<NetworkInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                val configuration = obj["configuration"]?.jsonObject
                val status = obj["status"]?.jsonObject

                NetworkInfo(
                    name = configuration?.get("name")?.jsonPrimitive?.contentOrNull ?: "unknown",
                    plugin = configuration?.get("plugin")?.jsonPrimitive?.contentOrNull,
                    gateway = status?.get("ipv4Gateway")?.jsonPrimitive?.contentOrNull,
                    subnet = status?.get("ipv4Subnet")?.jsonPrimitive?.contentOrNull,
                    subnetV6 = status?.get("ipv6Subnet")?.jsonPrimitive?.contentOrNull,
                    mod = configuration?.get("nat")?.jsonPrimitive?.contentOrNull,
                )
            }.getOrNull()
        }
    }
}
