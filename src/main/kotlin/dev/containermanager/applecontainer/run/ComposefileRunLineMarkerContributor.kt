package dev.containermanager.applecontainer.run

import com.intellij.execution.lineMarker.RunLineMarkerContributor
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import dev.containermanager.applecontainer.actions.compose.COMPOSE_FILE_NAMES
import dev.containermanager.applecontainer.actions.compose.runCompose

/**
 * Adds Docker Compose-style gutter run icons to Compose files:
 * - `services:` gets a double-run icon (`Compose Up` / `Compose Down` for all services)
 * - each service key under `services:` gets a run icon (`Up '<service>'` with its dependencies)
 */
class ComposeFileRunLineMarkerContributor : RunLineMarkerContributor() {

    override fun getInfo(element: PsiElement): Info? {
        if (element.firstChild != null) return null
        val psiFile = element.containingFile ?: return null
        val file = psiFile.virtualFile ?: return null
        if (file.name !in COMPOSE_FILE_NAMES) return null

        val text = psiFile.text
        val offset = element.textOffset
        val lineStart = text.lastIndexOf('\n', (offset - 1).coerceAtLeast(0)).let {
            if (offset == 0 || it < 0) 0 else it + 1
        }
        val prefixOnLine = text.substring(lineStart, offset)
        if (prefixOnLine.any { it != ' ' && it != '\t' }) return null

        val lineEnd = text.indexOf('\n', offset).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val token = element.text.trimEnd(':')

        if (prefixOnLine.isEmpty() && token == "services" && line.trimStart().startsWith("services:")) {
            return Info(
                AllIcons.RunConfigurations.TestState.Run_run,
                arrayOf(ComposeUpAllAction(file), ComposeDownAllAction(file)),
            ) { "Apple Container: Compose Up / Down" }
        }

        if (prefixOnLine.isNotEmpty()) {
            val serviceName = SERVICE_KEY_REGEX.matchEntire(line)?.groupValues?.get(1) ?: return null
            if (token != serviceName) return null
            if (isDirectChildOfServices(text, lineStart, prefixOnLine.length)) {
                return Info(
                    AllIcons.RunConfigurations.TestState.Run,
                    arrayOf(ComposeUpServiceAction(file, serviceName)),
                ) { "Apple Container: Up '$serviceName'" }
            }
        }

        return null
    }

    private fun isDirectChildOfServices(text: String, lineStart: Int, indent: Int): Boolean {
        var pos = lineStart - 1
        while (pos >= 0) {
            val prevStart = text.lastIndexOf('\n', (pos - 1).coerceAtLeast(0)).let {
                if (pos == 0 || it < 0) 0 else it + 1
            }
            val prevLine = text.substring(prevStart, pos)
            val trimmed = prevLine.trimStart()
            if (trimmed.isNotEmpty() && !trimmed.startsWith('#')) {
                val prevIndent = prevLine.length - trimmed.length
                if (prevIndent < indent) {
                    return prevIndent == 0 && trimmed.startsWith("services:")
                }
            }
            pos = prevStart - 1
        }
        return false
    }

}

private class ComposeUpAllAction(private val file: VirtualFile) :
    AnAction(
        "Apple Container: Compose Up",
        "Build and start all services in this Compose file",
        AllIcons.RunConfigurations.TestState.Run_run
    ) {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        runCompose(project, file, title = "Compose: up") { orchestrator, compose, onLine ->
            orchestrator.up(compose, onLine)
        }
    }
}

private class ComposeDownAllAction(private val file: VirtualFile) :
    AnAction(
        "Apple Container: Compose Down",
        "Stop and remove all services in this Compose file",
        AllIcons.Actions.Suspend
    ) {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        runCompose(project, file, title = "Compose: down") { orchestrator, compose, onLine ->
            orchestrator.down(compose, onLine)
        }
    }
}

private class ComposeUpServiceAction(
    private val file: VirtualFile,
    private val serviceName: String,
) : AnAction(
    "Apple Container: Up '$serviceName'",
    "Start '$serviceName' and its dependencies",
    AllIcons.RunConfigurations.TestState.Run
) {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        runCompose(project, file, title = "Compose: up $serviceName") { orchestrator, compose, onLine ->
            orchestrator.up(compose, onLine, targetServices = setOf(serviceName))
        }
    }
}

val SERVICE_KEY_REGEX = Regex("""^\s+([A-Za-z0-9_.-]+)\s*:\s*(?:#.*)?$""")