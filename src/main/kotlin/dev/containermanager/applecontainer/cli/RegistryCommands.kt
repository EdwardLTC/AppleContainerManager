package dev.containermanager.applecontainer.cli

import dev.containermanager.applecontainer.cli.model.RegistryLoginInfo
import dev.containermanager.applecontainer.cli.parse.RegistryJsonParser

/** Wraps `container registry ...`. */
class RegistryCommands(private val executor: CliExecutor) {

    suspend fun login(server: String, username: String?, passwordStdin: String?) {
        val args = buildList {
            addAll(listOf("registry", "login"))
            username?.let { addAll(listOf("--username", it)) }
            if (passwordStdin != null) add("--password-stdin")
            add(server)
        }
        executor.execOrThrow(args, stdin = passwordStdin)
    }

    suspend fun logout(server: String) {
        executor.execOrThrow(listOf("registry", "logout", server))
    }

    suspend fun listRaw(): String = executor.execOrThrow(listOf("registry", "list")).stdout

    suspend fun list(): List<RegistryLoginInfo> {
        val result = executor.execOrThrow(listOf("registry", "list", "--format", "json"))
        return RegistryJsonParser.parseList(result.stdout)
    }
}
