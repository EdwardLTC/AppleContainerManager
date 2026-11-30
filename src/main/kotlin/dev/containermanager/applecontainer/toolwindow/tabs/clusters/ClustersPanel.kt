package dev.containermanager.applecontainer.toolwindow.tabs.clusters

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import dev.containermanager.applecontainer.cli.model.ClusterInfo
import dev.containermanager.applecontainer.toolwindow.components.TableSupport
import java.awt.BorderLayout
import javax.swing.JPanel

class ClustersPanel(project: Project) : JPanel(BorderLayout()) {

    private val tableModel = ClusterTableModelFactory.createModel()
    val table: JBTable = ClusterTableModelFactory.createTable(tableModel)
    private val toolbar = ClustersToolbar(project, ::selectedClusters)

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
            val selection = selectedClusters()
            if (selection.size == 1) {
                menu.add(TableSupport.menuItem("Write Kubeconfig", AllIcons.Actions.MenuSaveall) { toolbar.writeKubeconfig() })
            }
            if (selection.isNotEmpty()) {
                menu.add(TableSupport.menuItem("Inspect", AllIcons.Actions.PreviewDetails) { toolbar.inspectClusters() })
                menu.addSeparator()
                menu.add(TableSupport.menuItem("Delete", AllIcons.Actions.GC) { toolbar.deleteClusters() })
            }
        }
    }

    fun update(clusters: List<ClusterInfo>) {
        if (tableModel.items != clusters) tableModel.items = clusters
        toolbar.updateButtons()
    }

    fun selectedClusters(): List<ClusterInfo> =
        table.selectedRows.map { table.convertRowIndexToModel(it) }.mapNotNull { tableModel.items.getOrNull(it) }
}
