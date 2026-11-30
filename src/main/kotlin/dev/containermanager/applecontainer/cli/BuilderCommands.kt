package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.BuilderStatusInfo

/** Wraps `container builder ...` (BuildKit-based builder lifecycle). */
class BuilderCommands(private val executor: CliExecutor) {

    suspend fun start(cpus: String? = null, memory: String? = null) {
        val args = buildList {
            addAll(listOf("builder", "start"))
            cpus?.let { addAll(listOf("--cpus", it)) }
            memory?.let { addAll(listOf("--memory", it)) }
        }
        executor.execOrThrow(args)
    }

    suspend fun status(): BuilderStatusInfo {
        val result = executor.execOrThrow(listOf("builder", "status"))
        return BuilderStatusInfo(
            running = result.stdout.contains("running", ignoreCase = true),
            containerId = null,
            raw = result.stdout,
        )
    }

    suspend fun stop() {
        executor.execOrThrow(listOf("builder", "stop"))
    }

    suspend fun delete(force: Boolean = false) {
        val args = buildList {
            addAll(listOf("builder", "delete"))
            if (force) add("--force")
        }
        executor.execOrThrow(args)
    }
}
