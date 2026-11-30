package dev.containermanager.applecontainer.toolwindow.tabs.containers

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import dev.containermanager.applecontainer.cli.model.ContainerInfo
import dev.containermanager.applecontainer.cli.model.ContainerStatus
import dev.containermanager.applecontainer.toolwindow.components.TableSupport
import java.awt.BorderLayout
import javax.swing.JPanel

/** Renders the live container list with a filterable, sortable table and native controls. */
class ContainersPanel(project: Project) : JPanel(BorderLayout()) {

    private val tableModel = ContainerTableModelFactory.createModel()
    val table: JBTable = ContainerTableModelFactory.createTable(tableModel)
    private val toolbar = ContainersToolbar(project, ::selectedContainers)

    init {
        val header = JPanel(BorderLayout()).apply {
            border = JBUI.Borders.empty(2)
            add(toolbar, BorderLayout.WEST)
        }

        add(header, BorderLayout.NORTH)
        add(ScrollPaneFactory.createScrollPane(table), BorderLayout.CENTER)

        table.selectionModel.addListSelectionListener {
            if (!it.valueIsAdjusting) toolbar.updateButtons()
        }

        TableSupport.install(table) { menu, _, _ ->
            val selection = selectedContainers()
            val allRunning = selection.isNotEmpty() && selection.all { it.status == ContainerStatus.RUNNING }
            val allStopped = selection.isNotEmpty() && selection.none { it.status == ContainerStatus.RUNNING }
            val single = selection.singleOrNull()

            if (allRunning) {
                menu.add(TableSupport.menuItem("Stop", AllIcons.Actions.Suspend) { toolbar.toggleContainers() })
                menu.add(TableSupport.menuItem("Kill", AllIcons.Process.Stop) { toolbar.killContainers() })
            } else if (allStopped) {
                menu.add(TableSupport.menuItem("Start", AllIcons.Actions.Execute) { toolbar.toggleContainers() })
            }
            if (single != null) {
                menu.add(TableSupport.menuItem("Exec Shell…", AllIcons.Debugger.Console) { toolbar.execInContainer() })
                menu.add(TableSupport.menuItem("View Logs", AllIcons.Actions.ShowAsTree) { toolbar.viewLogs() })
                if (single.status == ContainerStatus.RUNNING) {
                    menu.add(
                        TableSupport.menuItem("Copy Connection String", AllIcons.Actions.Copy) {
                            TableSupport.copyConnectionString(project, single)
                        }
                    )
                }
            }
            if (selection.isNotEmpty()) {
                menu.add(TableSupport.menuItem("View Live Stats", AllIcons.Actions.Profile) { toolbar.viewStats() })
                menu.add(TableSupport.menuItem("Inspect", AllIcons.Actions.Preview) { toolbar.inspectContainers() })
                if (allRunning) {
                    menu.add(TableSupport.menuItem("Clean", AllIcons.Actions.ClearCash) { toolbar.cleanContainers() })
                }
                menu.addSeparator()
                menu.add(TableSupport.menuItem("Delete", AllIcons.Actions.GC) { toolbar.deleteContainers() })
            }
        }
    }

    fun update(containers: List<ContainerInfo>) {
        if (tableModel.items != containers) tableModel.items = containers
        toolbar.updateButtons()
    }

    fun selectedContainers(): List<ContainerInfo> =
        table.selectedRows.map { table.convertRowIndexToModel(it) }.mapNotNull { tableModel.items.getOrNull(it) }
}
