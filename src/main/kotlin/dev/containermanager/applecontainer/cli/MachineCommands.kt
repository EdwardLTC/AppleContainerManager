package dev.containermanager.applecontainer.cli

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
