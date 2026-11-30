package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.NetworkInfo
import dev.containermanager.applecontainer.cli.parse.NetworkJsonParser

/** Wraps `container network ...` (macOS 26+). */
class NetworkCommands(private val executor: CliExecutor) {

    suspend fun list(): List<NetworkInfo> {
        val result = executor.execOrThrow(listOf("network", "list", "--format", "json"))
        return NetworkJsonParser.parseList(result.stdout)
    }

    suspend fun inspect(names: List<String>): String =
        executor.execOrThrow(listOf("network", "inspect") + names).stdout

    suspend fun create(
        name: String,
        internal: Boolean = false,
        subnet: String? = null,
        subnetV6: String? = null,
        labels: List<String> = emptyList(),
    ) {
        val args = buildList {
            addAll(listOf("network", "create"))
            if (internal) add("--internal")
            subnet?.let { addAll(listOf("--subnet", it)) }
            subnetV6?.let { addAll(listOf("--subnet-v6", it)) }
            labels.forEach { addAll(listOf("--label", it)) }
            add(name)
        }
        executor.execOrThrow(args)
    }

    suspend fun delete(names: List<String>, all: Boolean = false) {
        val args = buildList {
            addAll(listOf("network", "delete"))
            if (all) add("--all")
            addAll(names)
        }
        executor.execOrThrow(args)
    }

    suspend fun prune(): String = executor.execOrThrow(listOf("network", "prune")).stdout
}
