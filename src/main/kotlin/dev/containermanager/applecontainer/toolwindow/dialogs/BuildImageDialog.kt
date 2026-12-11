package dev.containermanager.applecontainer.toolwindow.dialogs

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import dev.containermanager.applecontainer.cli.model.BuildSpec
import javax.swing.JComponent
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel

class BuildImageDialog(
    project: Project,
    private val contextDir: String,
    dockerfilePath: String,
) : DialogWrapper(project) {

    private val contextField = JBTextField(contextDir)
    private val dockerfileField = JBTextField(dockerfilePath)
    private val tagsArea = JBTextArea(2, 40)
    private val buildArgsArea = JBTextArea(3, 40)
    private val targetField = JBTextField()
    private val noCacheCheckBox = JBCheckBox("Disable build cache (--no-cache)")
    private val pullCheckBox = JBCheckBox("Always pull base images (--pull)")
    private val platformField = JBTextField()
    private val limitCpuCheckBox = JBCheckBox("Limit CPUs", false)
    private val cpusSpinner = JSpinner(SpinnerNumberModel(2.0, 0.5, 64.0, 0.5)).apply {
        isEnabled = limitCpuCheckBox.isSelected
    }
    private val limitMemoryCheckBox = JBCheckBox("Limit memory", false)
    private val memorySpinner = JSpinner(SpinnerNumberModel(4.0, 0.5, 64.0, 0.5)).apply {
        isEnabled = limitMemoryCheckBox.isSelected
    }
    private val labelsArea = JBTextArea(3, 40)
    private val extraArgsArea = JBTextArea(3, 40)

    init {
        title = "Build Image"
        limitCpuCheckBox.addActionListener { cpusSpinner.isEnabled = limitCpuCheckBox.isSelected }
        limitMemoryCheckBox.addActionListener { memorySpinner.isEnabled = limitMemoryCheckBox.isSelected }
        init()
        isResizable = true
    }

    fun buildSpec(): BuildSpec = BuildSpec(
        contextDir = contextField.text.trim().ifEmpty { contextDir },
        dockerfile = dockerfileField.text.trim().takeIf { it.isNotEmpty() },
        tags = lines(tagsArea.text),
        buildArgs = lines(buildArgsArea.text),
        target = targetField.text.trim().takeIf { it.isNotEmpty() },
        noCache = noCacheCheckBox.isSelected,
        pull = pullCheckBox.isSelected,
        platform = platformField.text.trim().takeIf { it.isNotEmpty() },
        cpus = if (limitCpuCheckBox.isSelected) {
            cpusSpinner.value.toString().toDouble().let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            }
        } else {
            null
        },
        memory = if (limitMemoryCheckBox.isSelected) {
            memorySpinner.value.toString().removeSuffix(".0") + "GB"
        } else {
            null
        },
        labels = lines(labelsArea.text),
        extraArgs = lines(extraArgsArea.text),
    )

    override fun createCenterPanel(): JComponent = panel {
        group("General") {
            row("Context directory:") { cell(contextField).resizableColumn().align(AlignX.FILL) }
            row("Dockerfile:") { cell(dockerfileField).resizableColumn().align(AlignX.FILL) }
            row("Image tags (one per line):") { scrollCell(tagsArea).align(AlignX.FILL) }
        }
        group("Build options") {
            row("Build arguments (KEY=VALUE, one per line):") {
                scrollCell(buildArgsArea).align(AlignX.FILL)
            }
            row("Target stage:") { cell(targetField).resizableColumn().align(AlignX.FILL) }
            row { cell(noCacheCheckBox) }
            row { cell(pullCheckBox) }
            row("Platform (e.g. linux/arm64):") { cell(platformField).resizableColumn().align(AlignX.FILL) }
        }
        group("Resources") {
            row("CPUs:") {
                cell(limitCpuCheckBox)
                cell(cpusSpinner)
                label("Cores")
            }
            row("Memory:") {
                cell(limitMemoryCheckBox)
                cell(memorySpinner)
                label("GB")
            }
        }
        group("Advanced") {
            row("Labels (KEY=VALUE, one per line):") { scrollCell(labelsArea).align(AlignX.FILL) }
            row("Extra CLI arguments (one per line):") { scrollCell(extraArgsArea).align(AlignX.FILL) }
        }
    }

    private fun lines(text: String): List<String> =
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }
}