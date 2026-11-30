package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.VolumeInfo
import dev.containermanager.applecontainer.cli.parse.VolumeJsonParser

/** Wraps `container volume ...`. */
class VolumeCommands(private val executor: CliExecutor) {

    suspend fun list(): List<VolumeInfo> {
        val result = executor.execOrThrow(listOf("volume", "list", "--format", "json"))
        return VolumeJsonParser.parseList(result.stdout)
    }

    suspend fun inspect(names: List<String>): String =
        executor.execOrThrow(listOf("volume", "inspect") + names).stdout

    suspend fun create(
        name: String,
        sizeBytes: String? = null,
        labels: List<String> = emptyList(),
        opts: List<String> = emptyList()
    ) {
        val args = buildList {
            addAll(listOf("volume", "create"))
            sizeBytes?.let { addAll(listOf("-s", it)) }
            labels.forEach { addAll(listOf("--label", it)) }
            opts.forEach { addAll(listOf("--opt", it)) }
            add(name)
        }
        executor.execOrThrow(args)
    }

    suspend fun delete(names: List<String>, all: Boolean = false) {
        val args = buildList {
            addAll(listOf("volume", "delete"))
            if (all) add("--all")
            addAll(names)
        }
        executor.execOrThrow(args)
    }

    suspend fun prune(): String = executor.execOrThrow(listOf("volume", "prune")).stdout
}
