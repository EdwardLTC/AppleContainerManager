package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.SystemStatusInfo
import dev.containermanager.applecontainer.cli.model.SystemVersionInfo
import dev.containermanager.applecontainer.cli.parse.SystemJsonParser

/** Wraps `container system ...` (apiserver lifecycle, logs, DNS, kernel, disk usage). */
class SystemCommands(private val executor: CliExecutor) {

    suspend fun start(enableKernelInstall: Boolean? = null, timeoutSeconds: Int? = null) {
        val args = buildList {
            addAll(listOf("system", "start"))
            when (enableKernelInstall) {
                true -> add("--enable-kernel-install")
                false -> add("--disable-kernel-install")
                null -> Unit
            }
            timeoutSeconds?.let { addAll(listOf("--timeout", it.toString())) }
        }
        executor.execOrThrow(args, timeoutMs = 120_000)
    }

    suspend fun stop() {
        executor.execOrThrow(listOf("system", "stop"))
    }

    suspend fun status(): SystemStatusInfo {
        val result = executor.exec(listOf("system", "status"))
        return SystemStatusInfo(running = result.isSuccess, raw = result.stdout.ifBlank { result.stderr })
    }

    suspend fun version(): SystemVersionInfo {
        val result = executor.execOrThrow(listOf("system", "version", "--format", "json"))
        return SystemJsonParser.parseVersion(result.stdout)
    }

    suspend fun cliVersion(): String =
        executor.execOrThrow(listOf("--version")).stdout.trim()

    suspend fun df(): String = executor.execOrThrow(listOf("system", "df")).stdout

    suspend fun logs(last: String = "5m"): String =
        executor.execOrThrow(listOf("system", "logs", "--last", last)).stdout

    suspend fun dnsList(): String = executor.execOrThrow(listOf("system", "dns", "list")).stdout

    suspend fun dnsCreate(domain: String, localhost: String? = null) {
        val args = buildList {
            addAll(listOf("system", "dns", "create"))
            localhost?.let { addAll(listOf("--localhost", it)) }
            add(domain)
        }
        executor.execOrThrow(args)
    }

    suspend fun dnsDelete(domain: String) {
        executor.execOrThrow(listOf("system", "dns", "delete", domain))
    }

    suspend fun kernelSetRecommended() {
        executor.execOrThrow(listOf("system", "kernel", "set", "--recommended"), timeoutMs = 180_000)
    }
}
