package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.SystemStatusInfo
import dev.containermanager.applecontainer.cli.model.SystemVersionInfo
import dev.containermanager.applecontainer.cli.parse.JsonMapper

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
        return JsonMapper.parseSystemVersion(result.stdout)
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

/** Wraps `container machine ...` (`m` alias). Lightweight VM lifecycle around an image. */
class MachineCommands(private val executor: CliExecutor) {

    suspend fun list(): String = executor.execOrThrow(listOf("machine", "list", "--format", "json")).stdout

    suspend fun create(
        image: String,
        name: String? = null,
        setDefault: Boolean = false,
        noBoot: Boolean = false,
        cpus: String? = null,
        memory: String? = null,
        homeMount: String? = null,
        virtualization: Boolean = false,
        kernel: String? = null,
        platform: String? = null,
        user: String? = null,
        uid: Int? = null,
        gid: Int? = null,
        home: String? = null,
    ) {
        val args = buildList {
            addAll(listOf("machine", "create"))
            name?.let { addAll(listOf("--name", it)) }
            if (setDefault) add("--set-default")
            if (noBoot) add("--no-boot")
            cpus?.let { addAll(listOf("--cpus", it)) }
            memory?.let { addAll(listOf("--memory", it)) }
            homeMount?.let { addAll(listOf("--home-mount", it)) }
            if (virtualization) add("--virtualization")
            kernel?.let { addAll(listOf("--kernel", it)) }
            platform?.let { addAll(listOf("--platform", it)) }
            user?.let { addAll(listOf("--user", it)) }
            uid?.let { addAll(listOf("--uid", it.toString())) }
            gid?.let { addAll(listOf("--gid", it.toString())) }
            home?.let { addAll(listOf("--home", it)) }
            add(image)
        }
        executor.execOrThrow(args, timeoutMs = 120_000)
    }

    suspend fun stop(id: String? = null) {
        executor.execOrThrow(listOf("machine", "stop") + listOfNotNull(id))
    }

    suspend fun delete(id: String) {
        executor.execOrThrow(listOf("machine", "delete", id))
    }

    suspend fun setDefault(id: String) {
        executor.execOrThrow(listOf("machine", "set-default", id))
    }
}

/** Wraps `container cluster ...` (experimental local Kubernetes cluster management). */
class ClusterCommands(private val executor: CliExecutor) {

    suspend fun list(nodes: Boolean = false, format: String? = null, quiet: Boolean = false): String {
        val args = buildList {
            addAll(listOf("cluster", "list"))
            if (nodes) add("--nodes")
            format?.let { addAll(listOf("--format", it)) }
            if (quiet) add("--quiet")
        }
        return executor.execOrThrow(args).stdout
    }

    suspend fun create(
        name: String? = null,
        nodeImage: String? = null,
        cni: String? = null,
        workers: List<String> = emptyList(),
        sharedImageStore: Boolean = false,
        remove: Boolean = false,
        cpus: String? = null,
        memory: String? = null,
        scheme: String? = null,
        maxConcurrentDownloads: Int? = null,
    ) {
        val args = buildList {
            addAll(listOf("cluster", "create"))
            name?.let { addAll(listOf("--name", it)) }
            nodeImage?.let { addAll(listOf("--node-image", it)) }
            cni?.let { addAll(listOf("--cni", it)) }
            workers.forEach { addAll(listOf("--workers", it)) }
            if (sharedImageStore) add("--shared-image-store")
            if (remove) add("--rm")
            cpus?.let { addAll(listOf("--cpus", it)) }
            memory?.let { addAll(listOf("--memory", it)) }
            scheme?.let { addAll(listOf("--scheme", it)) }
            maxConcurrentDownloads?.let { addAll(listOf("--max-concurrent-downloads", it.toString())) }
        }
        executor.execOrThrow(args, timeoutMs = 180_000)
    }

    suspend fun delete(name: String? = null) {
        val args = buildList {
            addAll(listOf("cluster", "delete"))
            name?.let { addAll(listOf("--name", it)) }
        }
        executor.execOrThrow(args)
    }

    suspend fun writeConfig(name: String? = null, kubeconfig: String? = null) {
        val args = buildList {
            addAll(listOf("cluster", "write-config"))
            name?.let { addAll(listOf("--name", it)) }
            kubeconfig?.let { addAll(listOf("--kubeconfig", it)) }
        }
        executor.execOrThrow(args)
    }
}
