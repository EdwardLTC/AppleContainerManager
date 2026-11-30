package dev.containermanager.applecontainer.cli.parse

import dev.containermanager.applecontainer.cli.model.ContainerInfo
import dev.containermanager.applecontainer.cli.model.ContainerStatus
import dev.containermanager.applecontainer.cli.model.PortMapping
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object ContainerJsonParser {

    fun parseList(raw: String): List<ContainerInfo> {
        val root = CliJson.safeParseArray(raw) ?: return emptyList()
        return root.mapNotNull { runCatching { mapContainer(it.jsonObject) }.getOrNull() }
    }

    private fun mapContainer(obj: JsonObject): ContainerInfo {
        val config = obj["configuration"]?.jsonObject
        val status = obj["status"]?.jsonObject

        val id = obj["id"]?.jsonPrimitive?.contentOrNull
            ?: config?.get("id")?.jsonPrimitive?.contentOrNull
            ?: "unknown"

        val image = config
            ?.get("image")
            ?.jsonObject
            ?.get("reference")
            ?.jsonPrimitive
            ?.contentOrNull
            ?: "unknown"

        val statusRaw = status
            ?.get("state")
            ?.jsonPrimitive
            ?.contentOrNull

        val resources = config
            ?.get("resources")
            ?.jsonObject

        val platform = config
            ?.get("platform")
            ?.jsonObject

        val initProcess = config
            ?.get("initProcess")
            ?.jsonObject

        val networks = status
            ?.get("networks")
            ?.jsonArray
            ?.mapNotNull {
                it.jsonObject["network"]
                    ?.jsonPrimitive
                    ?.contentOrNull
            }
            ?: emptyList()

        val labels = config
            ?.get("labels")
            ?.jsonObject
            ?.mapValues {
                it.value.jsonPrimitive.contentOrNull ?: ""
            }
            ?: emptyMap()

        val ports = config
            ?.get("publishedPorts")
            ?.jsonArray
            ?.mapNotNull { element ->
                val port = element.jsonObject

                val hostPort = port["hostPort"]
                    ?.jsonPrimitive
                    ?.intOrNull

                val containerPort = port["containerPort"]
                    ?.jsonPrimitive
                    ?.intOrNull

                if (hostPort == null || containerPort == null) {
                    null
                } else {
                    PortMapping(
                        hostIp = port["hostIp"]?.jsonPrimitive?.contentOrNull,
                        hostPort = hostPort,
                        containerPort = containerPort,
                        protocol = port["protocol"]
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?: "tcp",
                    )
                }
            }
            ?: emptyList()

        return ContainerInfo(
            id = id,
            name = labels["name"] ?: id,
            image = image,
            status = ContainerStatus.parse(statusRaw),
            createdAt = config
                ?.get("creationDate")
                ?.jsonPrimitive
                ?.contentOrNull,
            command = initProcess
                ?.get("arguments")
                ?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                ?: emptyList(),
            cpus = resources
                ?.get("cpus")
                ?.jsonPrimitive
                ?.intOrNull,
            memory = resources
                ?.get("memoryInBytes")
                ?.jsonPrimitive
                ?.longOrNull
                ?.let(CliJson::formatCompactBytes),
            ports = ports,
            networks = networks,
            labels = labels,
            arch = platform
                ?.get("architecture")
                ?.jsonPrimitive
                ?.contentOrNull,
            os = platform
                ?.get("os")
                ?.jsonPrimitive
                ?.contentOrNull,
            platform = platform
                ?.get("architecture")
                ?.jsonPrimitive
                ?.contentOrNull,
        )
    }
}
