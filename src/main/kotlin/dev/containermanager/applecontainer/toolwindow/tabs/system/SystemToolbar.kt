package dev.containermanager.applecontainer.toolwindow.tabs.system

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.icons.AllIcons
import com.intellij.openapi.application.EDT
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import dev.containermanager.applecontainer.cli.CliLocator
import dev.containermanager.applecontainer.cli.parse.CliJson
import dev.containermanager.applecontainer.services.ContainerRuntimeService
import dev.containermanager.applecontainer.settings.AppleContainerSettingsState
import dev.containermanager.applecontainer.toolwindow.components.ToolbarTaskRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.FlowLayout
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import javax.swing.JButton
import javax.swing.JPanel

/** Native controls for starting services and querying the Apple Container system. */
class SystemToolbar(
    private val project: Project,
    private val onStatus: (running: Boolean, raw: String) -> Unit,
    private val onOutput: (String) -> Unit,
) : JPanel(FlowLayout(FlowLayout.LEFT, 6, 2)) {

    private val runtime = ContainerRuntimeService.getInstance(project)
    private val taskRunner = ToolbarTaskRunner(project)
    private var servicesRunning = false
    private val servicesToggleButton = JButton().apply { addActionListener { toggleServices() } }
    private val versionButton = JButton("Version").apply { addActionListener { showVersion() } }
    private val logsButton = JButton("System Logs").apply { addActionListener { showSystemLogs() } }
    private val diskUsageButton = JButton("Disk Usage").apply { addActionListener { showDiskUsage() } }
    private val updateButton =
        JButton("Update to Latest", AllIcons.Actions.Download).apply { addActionListener { updateToLatest() } }
    private val refreshButton =
        JButton("Refresh Status", AllIcons.Actions.Refresh).apply { addActionListener { refreshStatus() } }

    init {
        listOf(
            servicesToggleButton,
            versionButton,
            logsButton,
            diskUsageButton,
            updateButton,
            refreshButton,
        ).forEach(::add)
        updateButtons()
        refreshStatus()
    }

    fun onSnapshotUpdate(daemonRunning: Boolean) {
        servicesRunning = daemonRunning
        updateButtons()
    }

    private fun toggleServices() {
        val starting = !servicesRunning
        taskRunner.run(
            servicesToggleButton,
            refreshAfter = false,
            disableWhileRunning = false,
            onFinished = ::updateButtons,
        ) {
            if (starting) runtime.cli.system.start()
            else {
                runtime.cli.system.stop()
                runtime.resetSnapshot()
            }
            val status = runtime.cli.system.status()
            withContext(Dispatchers.EDT) {
                onStatus(status.running, status.raw)
            }
        }
    }

    private fun refreshStatus(): Unit = taskRunner.run(
        refreshButton,
        refreshAfter = false,
        disableWhileRunning = false,
        onFinished = ::updateButtons,
    ) {
        val status = runtime.cli.system.status()
        withContext(Dispatchers.EDT) { onStatus(status.running, status.raw) }
    }

    private fun showVersion(): Unit = taskRunner.run(
        versionButton,
        refreshAfter = false,
        disableWhileRunning = false,
        onFinished = ::updateButtons,
    ) {
        val version = runtime.cli.system.version()
        withContext(Dispatchers.EDT) {
            onOutput(version.components.joinToString("\n") {
                "${it.appName}\t${it.version}\t${it.buildType ?: ""}\t${it.commit ?: ""}"
            })
        }
    }

    private fun showDiskUsage(): Unit = taskRunner.run(
        diskUsageButton,
        refreshAfter = false,
        disableWhileRunning = false,
        onFinished = ::updateButtons,
    ) {
        showOutput(runtime.cli.system.df())
    }

    private fun showSystemLogs(): Unit = taskRunner.run(
        logsButton,
        refreshAfter = false,
        disableWhileRunning = false,
        onFinished = ::updateButtons,
    ) {
        showOutput(runtime.cli.system.logs())
    }

    private fun updateToLatest(): Unit = taskRunner.run(
        updateButton,
        refreshAfter = false,
        disableWhileRunning = false,
        onFinished = ::updateButtons,
    ) {
        val currentRaw = runCatching { runtime.cli.system.cliVersion() }.getOrNull().orEmpty()
        val currentVersion = Regex("""\b(\d+\.\d+\.\d+)\b""").find(currentRaw)?.groupValues?.get(1)
        val latestTag = fetchLatestReleaseTag()

        if (currentVersion != null && currentVersion == latestTag.removePrefix("v")) {
            showOutput("Apple Container is already on the latest version ($latestTag).\n\n$currentRaw")
            return@run
        }

        val scriptFile = resolveUpdateScript()
        if (scriptFile == null) {
            showOutput(
                "Could not find update-container.sh.\n" +
                        "Latest release: $latestTag (current: ${currentVersion ?: "unknown"}).\n" +
                        "Download the latest installer from https://github.com/apple/container/releases/latest",
            )
            return@run
        }

        val confirmed = withContext(Dispatchers.EDT) {
            val stopNotice =
                if (servicesRunning) "Running container services will be stopped before updating.\n\n" else ""
            Messages.showYesNoDialog(
                project,
                "A newer Apple Container release is available: $latestTag (current: ${currentVersion ?: "unknown"}).\n\n" +
                        stopNotice +
                        "Run ${scriptFile.absolutePath} with administrator privileges?",
                "Update Apple Container",
                Messages.getQuestionIcon(),
            ) == Messages.YES
        }
        if (!confirmed) return@run

        if (servicesRunning) {
            runtime.cli.system.stop()
            runtime.resetSnapshot()
        }

        val escapedPath = scriptFile.absolutePath.replace("\"", "\\\"")
        val cmd = GeneralCommandLine(
            "osascript",
            "-e",
            "do shell script \"\\\"$escapedPath\\\"\" with administrator privileges",
        )
        val result = CapturingProcessHandler(cmd).runProcess(300_000)
        val outputText = buildString {
            if (result.stdout.isNotBlank()) appendLine(result.stdout.trim())
            if (result.stderr.isNotBlank()) appendLine(result.stderr.trim())
            if (result.exitCode == 0) {
                val updated = runCatching { runtime.cli.system.cliVersion() }.getOrNull()
                if (!updated.isNullOrBlank()) {
                    appendLine()
                    appendLine("Current CLI: $updated")
                }
            }
        }.ifBlank {
            if (result.exitCode == 0) "Updated to $latestTag successfully." else "Update failed (exit code ${result.exitCode})."
        }

        val status = runtime.cli.system.status()
        withContext(Dispatchers.EDT) {
            onStatus(status.running, status.raw)
            onOutput(outputText)
        }
    }

    private fun fetchLatestReleaseTag(): String {
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.github.com/repos/apple/container/releases/latest"))
            .header("Accept", "application/vnd.github+json")
            .timeout(Duration.ofSeconds(15))
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) {
            error("Failed to check latest release (HTTP ${response.statusCode()})")
        }
        val root = CliJson.json.parseToJsonElement(response.body()).jsonObject
        return root["tag_name"]?.jsonPrimitive?.content
            ?: error("Latest release tag_name not found in GitHub response")
    }

    private fun resolveUpdateScript(): File? {
        val cliPath = CliLocator.resolve(AppleContainerSettingsState.getInstance().cliPath)
        val besideCli = cliPath?.let { File(it).parentFile?.resolve("update-container.sh") }
        return listOfNotNull(besideCli, File("/usr/local/bin/update-container.sh"))
            .firstOrNull { it.isFile && it.canExecute() }
    }

    private suspend fun showOutput(text: String) = withContext(Dispatchers.EDT) { onOutput(text) }

    private fun updateButtons() {
        if (taskRunner.hasBusyButton(this)) return

        if (!taskRunner.isBusy(servicesToggleButton)) {
            servicesToggleButton.text = if (servicesRunning) "Stop Services" else "Start Services"
            servicesToggleButton.icon = if (servicesRunning) AllIcons.Actions.Suspend else AllIcons.Actions.Execute
            servicesToggleButton.isEnabled = true
        }
        if (!taskRunner.isBusy(versionButton)) versionButton.isEnabled = true
        if (!taskRunner.isBusy(logsButton)) logsButton.isEnabled = servicesRunning
        if (!taskRunner.isBusy(diskUsageButton)) diskUsageButton.isEnabled = servicesRunning
        if (!taskRunner.isBusy(updateButton)) updateButton.isEnabled = true
        if (!taskRunner.isBusy(refreshButton)) refreshButton.isEnabled = servicesRunning
    }
}
