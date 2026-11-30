package dev.containermanager.applecontainer.toolwindow.tabs.clusters

import com.intellij.ui.ColoredTableCellRenderer
import com.intellij.ui.JBColor
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.ColumnInfo
import com.intellij.util.ui.ListTableModel
import dev.containermanager.applecontainer.cli.model.ClusterInfo
import javax.swing.JTable
import javax.swing.table.TableCellRenderer

private class Col(name: String, private val extractor: (ClusterInfo) -> String) :
    ColumnInfo<ClusterInfo, String>(name) {
    override fun valueOf(item: ClusterInfo): String = extractor(item)
}

private object ClusterStatusColumn : ColumnInfo<ClusterInfo, String>("Status") {
    override fun valueOf(item: ClusterInfo): String = item.status ?: "unknown"
    override fun getRenderer(item: ClusterInfo?): TableCellRenderer = ClusterStatusCellRenderer
}

private object ClusterStatusCellRenderer : ColoredTableCellRenderer() {
    private fun readResolve(): Any = ClusterStatusCellRenderer
    override fun customizeCellRenderer(
        table: JTable, value: Any?, selected: Boolean, hasFocus: Boolean, row: Int, column: Int,
    ) {
        val raw = (value as? String)?.trim()?.lowercase()
        val (text, attrs) = when (raw) {
            "running" -> "\u25CF Running" to SimpleTextAttributes.REGULAR_ATTRIBUTES.derive(
                SimpleTextAttributes.STYLE_BOLD, JBColor(0x59A869, 0x59A869), null, null,
            )
            "degraded" -> "\u25D0 Degraded" to SimpleTextAttributes.REGULAR_ATTRIBUTES.derive(
                SimpleTextAttributes.STYLE_BOLD, JBColor(0xD9A343, 0xD9A343), null, null,
            )
            "stopped" -> "\u25CB Stopped" to SimpleTextAttributes.GRAYED_ATTRIBUTES
            else -> (value?.toString() ?: "Unknown") to SimpleTextAttributes.GRAYED_ATTRIBUTES
        }
        append(text, attrs)
    }
}

object ClusterTableModelFactory {
    val columns: Array<ColumnInfo<ClusterInfo, *>> = arrayOf(
        Col("Name") { it.name },
        ClusterStatusColumn,
        Col("Nodes") { it.nodeCount?.toString() ?: "-" },
        Col("Node Image") { it.nodeImage ?: "-" },
    )

    fun createModel(): ListTableModel<ClusterInfo> = ListTableModel(*columns)

    fun createTable(model: ListTableModel<ClusterInfo>): JBTable = JBTable(model).apply {
        setShowGrid(false)
        rowHeight = 26
        autoCreateRowSorter = true
    }
}
