package dev.containermanager.applecontainer.toolwindow.tabs.images

import com.intellij.icons.AllIcons
import com.intellij.openapi.project.Project
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import dev.containermanager.applecontainer.cli.model.ImageInfo
import dev.containermanager.applecontainer.toolwindow.components.TableSupport
import java.awt.BorderLayout
import javax.swing.JPanel

class ImagesPanel(project: Project) : JPanel(BorderLayout()) {

    private val tableModel = ImageTableModelFactory.createModel()
    val table: JBTable = ImageTableModelFactory.createTable(tableModel)
    private val toolbar = ImagesToolbar(project, ::selectedImages)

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
            val selection = selectedImages()
            if (selection.size == 1) {
                menu.add(TableSupport.menuItem("Run Image…", AllIcons.Actions.Execute) { toolbar.runImage() })
                menu.add(TableSupport.menuItem("Push Image", AllIcons.Actions.Upload) { toolbar.pushImage() })
                menu.add(TableSupport.menuItem("Tag…") { toolbar.tagImage() })
            }
            if (selection.isNotEmpty()) {
                menu.add(TableSupport.menuItem("Inspect", AllIcons.Actions.Preview) { toolbar.inspectImages() })
                menu.addSeparator()
                menu.add(TableSupport.menuItem("Delete", AllIcons.Actions.GC) { toolbar.deleteImages() })
            }
        }
    }

    fun update(images: List<ImageInfo>) {
        if (tableModel.items != images) tableModel.items = images
        toolbar.updateButtons()
    }

    fun selectedImages(): List<ImageInfo> =
        table.selectedRows.map { table.convertRowIndexToModel(it) }.mapNotNull { tableModel.items.getOrNull(it) }
}
