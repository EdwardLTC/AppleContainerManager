package dev.containermanager.applecontainer.toolwindow.tabs.clusters

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import dev.containermanager.applecontainer.cli.model.ClusterInfo
import dev.containermanager.applecontainer.services.ContainerRuntimeService
import dev.containermanager.applecontainer.settings.AppleContainerSettingsState
import dev.containermanager.applecontainer.toolwindow.components.ToolbarTaskRunner
import dev.containermanager.applecontainer.toolwindow.components.openJsonPreview
import dev.containermanager.applecontainer.util.AppleContainerNotifier
import java.awt.FlowLayout
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel

/** Native controls owned by the Clusters tab (`container cluster ...`). */
class ClustersToolbar(
    private val project: Project,
    private val selectedClusters: () -> List<ClusterInfo>,
) : JPanel(FlowLayout(FlowLayout.LEFT, 6, 2)) {

    private val runtime = ContainerRuntimeService.getInstance(project)
    private val taskRunner = ToolbarTaskRunner(project)
    private val refreshButton =
        JButton("Refresh", AllIcons.Actions.Refresh).apply { addActionListener { refreshClusters() } }
    private val createButton =
        JButton("Create Cluster…", AllIcons.General.Add).apply { addActionListener { createCluster() } }
    private val writeConfigButton =
        JButton("Write Kubeconfig", AllIcons.Actions.MenuSaveall).apply { addActionListener { writeKubeconfig() } }
    private val inspectButton =
        JButton("Inspect", AllIcons.Actions.PreviewDetails).apply { addActionListener { inspectClusters() } }
    private val deleteButton =
        JButton("Delete", AllIcons.Actions.GC).apply { addActionListener { deleteClusters() } }

    init {
        listOf(createButton, writeConfigButton, inspectButton, deleteButton, refreshButton).forEach(::add)
        updateButtons()
    }

    fun updateButtons() {
        if (taskRunner.hasBusyButton(this)) return

        val selection = selectedClusters()
        val online = runtime.isServicesRunning()
        createButton.isEnabled = online
        if (!taskRunner.isBusy(writeConfigButton)) writeConfigButton.isEnabled = selection.size == 1 && online
        if (!taskRunner.isBusy(inspectButton)) inspectButton.isEnabled = online
        if (!taskRunner.isBusy(deleteButton)) deleteButton.isEnabled = selection.isNotEmpty() && online
    }

    private fun createCluster() {
        val dialog = CreateClusterDialog(project)
        if (!dialog.showAndGet()) return
        taskRunner.run(createButton, onFinished = ::updateButtons) {
            runtime.cli.cluster.create(
                name = dialog.clusterName,
                nodeImage = dialog.nodeImage,
                cni = dialog.cni,
                workers = dialog.workers,
                sharedImageStore = dialog.sharedImageStore,
                remove = dialog.removeOnStop,
                cpus = dialog.cpus,
                memory = dialog.memory,
            )
            AppleContainerNotifier.info(
                project,
                "Cluster Created",
                "Cluster '${dialog.clusterName ?: "cluster-dev"}' is ready and merged into ~/.kube/config.",
            )
        }
    }

    private fun refreshClusters() {
        taskRunner.run(
            refreshButton,
            refreshAfter = false,
            disableWhileRunning = false,
            onFinished = ::updateButtons,
        ) { runtime.refreshNow() }
    }

    internal fun writeKubeconfig() {
        val cluster = selectedClusters().singleOrNull() ?: return
        taskRunner.run(writeConfigButton, refreshAfter = false, onFinished = ::updateButtons) {
            runtime.cli.cluster.writeConfig(name = cluster.name)
            AppleContainerNotifier.info(
                project,
                "Kubeconfig Updated",
                "Merged context for '${cluster.name}' into ~/.kube/config.",
            )
        }
    }

    internal fun inspectClusters() {
        taskRunner.run(inspectButton, refreshAfter = false, onFinished = ::updateButtons) {
            val json = runtime.cli.cluster.list(format = "json")
            openJsonPreview(project, "cluster-list.json", json)
        }
    }

    internal fun deleteClusters() {
        val clusters = selectedClusters()
        if (clusters.isNotEmpty() && confirm("Delete ${clusters.size} cluster(s) and remove from ~/.kube/config?")) {
            taskRunner.run(deleteButton, onFinished = ::updateButtons) {
                clusters.forEach { runtime.cli.cluster.delete(it.name) }
            }
        }
    }

    private fun confirm(message: String): Boolean =
        !AppleContainerSettingsState.getInstance().confirmDestructiveActions ||
            Messages.showYesNoDialog(project, message, "Confirm Action", Messages.getWarningIcon()) == Messages.YES
}

private class CreateClusterDialog(project: Project) : DialogWrapper(project) {
    private val nameField = JBTextField("cluster-dev")
    private val nodeImageField = JBTextField()
    private val cpusField = JBTextField()
    private val memoryField = JBTextField()
    private val workersField = JBTextField()
    private val cniField = JBTextField()
    private val sharedImageStoreCheck = JBCheckBox("Share local image store (--shared-image-store)")
    private val removeCheck = JBCheckBox("Remove cluster when stopped (--rm)")

    val clusterName: String? get() = nameField.text.trim().takeIf { it.isNotEmpty() }
    val nodeImage: String? get() = nodeImageField.text.trim().takeIf { it.isNotEmpty() }
    val cpus: String? get() = cpusField.text.trim().takeIf { it.isNotEmpty() }
    val memory: String? get() = memoryField.text.trim().takeIf { it.isNotEmpty() }
    val workers: List<String>
        get() = workersField.text.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+")) ?: emptyList()
    val cni: String? get() = cniField.text.trim().takeIf { it.isNotEmpty() }
    val sharedImageStore: Boolean get() = sharedImageStoreCheck.isSelected
    val removeOnStop: Boolean get() = removeCheck.isSelected

    init {
        title = "Create Kubernetes Cluster"
        init()
    }

    override fun createCenterPanel(): JComponent = panel {
        row("Cluster name:") { cell(nameField).resizableColumn().align(AlignX.FILL) }
        row("Node image (optional):") { cell(nodeImageField).resizableColumn().align(AlignX.FILL) }
        row("CPUs (optional):") { cell(cpusField).resizableColumn().align(AlignX.FILL) }
        row("Memory (e.g. 4g):") { cell(memoryField).resizableColumn().align(AlignX.FILL) }
        row("Workers (e.g. 2 or count=2,cpus=4):") { cell(workersField).resizableColumn().align(AlignX.FILL) }
        row("CNI path or NONE:") { cell(cniField).resizableColumn().align(AlignX.FILL) }
        row { cell(sharedImageStoreCheck) }
        row { cell(removeCheck) }
    }
}
