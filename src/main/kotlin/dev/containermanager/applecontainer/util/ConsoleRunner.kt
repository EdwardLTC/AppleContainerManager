package dev.containermanager.applecontainer.util

import com.intellij.execution.RunContentExecutor
import com.intellij.execution.actions.StopProcessAction
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.process.ProcessListener
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.execution.ui.RunContentManager
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import javax.swing.JPanel

/**
 * Streams a live [ProcessHandler] into IntelliJ's standard Run tool window, reusing the
 * platform's own console (syntax-aware, ANSI-colored, with a built-in Stop button and rerun
 * affordance) instead of building a bespoke output widget. Used for `run`, `logs -f`, `build`,
 * `pull`, `push`, `exec`, and `stats` \u2014 anything that streams.
 */
object ConsoleRunner {

    fun runInConsole(
        project: Project,
        handler: ProcessHandler,
        title: String,
        onTerminate: (() -> Unit)? = null,
        onAttached: (() -> Unit)? = null,
    ) {
        ApplicationManager.getApplication().invokeLater {
            val runExecutor = DefaultRunExecutor.getRunExecutorInstance()
            val contentManager = RunContentManager.getInstance(project)
            val executor = RunContentExecutor(project, handler)
                .withTitle(title)
                .withActivateToolWindow(true)
                .withStop({ handler.destroyProcess() }) {
                    !handler.isProcessTerminated
                }
                .withAfterCompletion {
                    contentManager.findContentDescriptor(runExecutor, handler)?.let { descriptor ->
                        contentManager.removeRunContent(runExecutor, descriptor)
                    }
                }

            if (onTerminate != null) {
                handler.addProcessListener(object : ProcessListener {
                    override fun processTerminated(event: ProcessEvent) {
                        onTerminate()
                    }
                })
            }

            executor.run()
            onAttached?.invoke()
        }
    }

    /**
     * Opens a Run tab with a flicker-free, in-place updatable text panel (used for `container stats`
     * polling where `ConsoleView.clear() + print()` would flash on each refresh).
     */
    fun runLiveTextPanel(
        project: Project,
        handler: ProcessHandler,
        title: String,
        onReady: (update: (status: String, body: String) -> Unit) -> Unit,
    ) {
        ApplicationManager.getApplication().invokeLater {
            val statusLabel = JBLabel("Loading…").apply {
                border = JBUI.Borders.empty(6, 8, 2, 8)
            }
            val textArea = JBTextArea().apply {
                isEditable = false
                font = EditorColorsManager.getInstance().globalScheme.getFont(EditorFontType.PLAIN)
                border = JBUI.Borders.empty(4, 8)
            }
            val actions = DefaultActionGroup().apply {
                add(StopProcessAction("Stop", "Stop", handler))
            }
            val contentPanel = JPanel(BorderLayout()).apply {
                add(statusLabel, BorderLayout.NORTH)
                add(JBScrollPane(textArea), BorderLayout.CENTER)
            }
            val panel = JPanel(BorderLayout()).apply {
                val toolbar = ActionManager.getInstance().createActionToolbar("AppleContainerLiveStats", actions, false)
                toolbar.targetComponent = textArea
                add(toolbar.component, BorderLayout.WEST)
                add(contentPanel, BorderLayout.CENTER)
            }
            val descriptor = RunContentDescriptor(null, handler, panel, title)
            Disposer.register(descriptor) {
                if (!handler.isProcessTerminated) handler.destroyProcess()
            }
            RunContentManager.getInstance(project).showRunContent(DefaultRunExecutor.getRunExecutorInstance(), descriptor)
            if (!handler.isStartNotified) handler.startNotify()

            onReady { status, body ->
                ApplicationManager.getApplication().invokeLater {
                    if (!handler.isProcessTerminated) {
                        statusLabel.text = status
                        if (textArea.text != body) textArea.text = body
                    }
                }
            }
        }
    }
}