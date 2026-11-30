package dev.containermanager.applecontainer.toolwindow.components

import com.intellij.icons.AllIcons
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.JBMenuItem
import com.intellij.openapi.ui.JBPopupMenu
import com.intellij.ui.table.JBTable
import dev.containermanager.applecontainer.cli.model.ContainerInfo
import dev.containermanager.applecontainer.util.AppleContainerNotifier
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.event.ActionEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.AbstractAction
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.KeyStroke

/**
 * Installs standard clipboard copy (`Cmd+C` / `Ctrl+C`) and right-click context menus on [JBTable].
 */
object TableSupport {

    fun install(
        table: JBTable,
        populateMenu: (menu: JBPopupMenu, row: Int, col: Int) -> Unit,
    ) {
        val copyAction = object : AbstractAction() {
            override fun actionPerformed(e: ActionEvent?) {
                copySelectedRows(table)
            }
        }
        val shortcutMask = Toolkit.getDefaultToolkit().menuShortcutKeyMaskEx
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_C, shortcutMask), "copy")
        table.actionMap.put("copy", copyAction)

        table.addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) = maybeShowPopup(e)
            override fun mouseReleased(e: MouseEvent) = maybeShowPopup(e)

            private fun maybeShowPopup(e: MouseEvent) {
                if (!e.isPopupTrigger) return
                val row = table.rowAtPoint(e.point)
                val col = table.columnAtPoint(e.point)
                if (row >= 0 && !table.isRowSelected(row)) {
                    table.setRowSelectionInterval(row, row)
                }

                val menu = JBPopupMenu()
                if (row >= 0) {
                    populateMenu(menu, row, col)
                    if (menu.componentCount > 0) menu.addSeparator()
                    if (col >= 0) {
                        menu.add(menuItem("Copy Cell", AllIcons.Actions.Copy) { copyCell(table, row, col) })
                    }
                    menu.add(menuItem("Copy Row", AllIcons.Actions.Copy) { copySelectedRows(table) })
                }
                if (menu.componentCount > 0) {
                    menu.show(e.component, e.x, e.y)
                }
            }
        })
    }

    fun menuItem(text: String, icon: Icon? = null, enabled: Boolean = true, action: () -> Unit): JBMenuItem =
        JBMenuItem(text, icon).apply {
            isEnabled = enabled
            addActionListener { action() }
        }

    fun copyToClipboard(text: String) {
        @Suppress("UsePropertyAccessSyntax")
        CopyPasteManager.getInstance().setContents(StringSelection(text))
    }

    fun copyCell(table: JBTable, viewRow: Int, viewCol: Int) {
        if (viewRow < 0 || viewCol < 0) return
        val value = table.getValueAt(viewRow, viewCol)?.toString().orEmpty()
        if (value.isNotEmpty()) copyToClipboard(value)
    }

    fun copySelectedRows(table: JBTable) {
        val rows = table.selectedRows
        if (rows.isEmpty()) return
        val text = rows.joinToString("\n") { row ->
            (0 until table.columnCount).joinToString("\t") { col ->
                table.getValueAt(row, col)?.toString().orEmpty()
            }
        }
        if (text.isNotEmpty()) copyToClipboard(text)
    }

    fun copyConnectionString(project: Project, container: ContainerInfo) {
        val connectionString = buildConnectionString(container)
        copyToClipboard(connectionString)
        AppleContainerNotifier.info(project, "Copied Connection String", connectionString)
    }

    internal fun buildConnectionString(container: ContainerInfo): String {
        val firstPort = container.ports.firstOrNull()
        val host = firstPort?.hostIp?.takeIf { it.isNotBlank() && it != "0.0.0.0" && it != "::" } ?: "localhost"
        val port = firstPort?.hostPort ?: return container.displayName
        val image = container.image.lowercase()

        return when {
            "postgres" in image || "postgis" in image || port == 5432 ->
                "postgresql://$host:$port/postgres"

            "mysql" in image || "mariadb" in image || port == 3306 ->
                "mysql://root@$host:$port/"

            "redis" in image || "valkey" in image || port == 6379 ->
                "redis://$host:$port"

            "mongo" in image || port == 27017 ->
                "mongodb://$host:$port/"

            "rabbitmq" in image || port == 5672 ->
                "amqp://guest:guest@$host:$port/"

            "kafka" in image || "redpanda" in image || port == 9092 ->
                "$host:$port"

            "clickhouse" in image || port == 8123 ->
                "http://$host:$port"

            "elasticsearch" in image || "opensearch" in image || port == 9200 ->
                "http://$host:$port"

            "nginx" in image || "httpd" in image || "caddy" in image || "traefik" in image || port == 80 || port == 8080 ->
                "http://$host:$port"

            port == 443 || port == 8443 ->
                "https://$host:$port"

            else -> "$host:$port"
        }
    }
}
