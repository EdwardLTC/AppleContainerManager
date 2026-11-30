package dev.containermanager.applecontainer.cli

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
