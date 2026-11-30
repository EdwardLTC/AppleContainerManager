package dev.containermanager.applecontainer.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.fileChooser.FileChooserDescriptor
import com.intellij.openapi.ui.TextBrowseFolderListener
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.JBColor
import com.intellij.ui.TitledSeparator
import com.intellij.ui.components.*
import com.intellij.util.ui.FormBuilder
import dev.containermanager.applecontainer.cli.AppleContainerCli
import dev.containermanager.applecontainer.cli.CliLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.awt.Dimension
import java.awt.FlowLayout
import javax.swing.*

class AppleContainerSettingsComponent {

    private val cliPathField = TextFieldWithBrowseButton().apply {
        val descriptor = FileChooserDescriptor(
            true,  // chooseFiles
            false, // chooseFolders
            false, // chooseJars
            false, // chooseJarsAsFiles
            false, // chooseJarContents
            false, // chooseMultiple
        )
            .withTitle("Select `Container` Executable")
            .withDescription("Path to Apple's container CLI binary")

        addBrowseFolderListener(
            TextBrowseFolderListener(descriptor, null)
        )
    }

    private val detectedPathLabel = JBLabel().apply {
        foreground = JBColor.GRAY
    }

    private val pollIntervalSpinner = JSpinner(SpinnerNumberModel(5, 1, 300, 1))
    private val autoRefreshCheckbox = JBCheckBox("Automatically refresh tool window")
    private val confirmDestructiveCheckbox = JBCheckBox("Confirm before stop / kill / delete")

    private val registryServerField = JBTextField().apply {
        emptyText.text = "e.g. docker.io, ghcr.io"
    }
    private val registryUsernameField = JBTextField()
    private val registryPasswordField = JBPasswordField()
    private val registryStatusLabel = JBLabel(" ").apply { foreground = JBColor.GRAY }
    private val registryListArea = JBTextArea(3, 40).apply {
        isEditable = false
        lineWrap = false
    }
    private val loginButton = JButton("Login").apply { addActionListener { loginToRegistry() } }
    private val logoutButton = JButton("Logout").apply { addActionListener { logoutFromRegistry() } }
    private val listRegistriesButton = JButton("List Logged-in").apply { addActionListener { refreshRegistryList() } }

    private val registryButtonsPanel = JPanel(FlowLayout(FlowLayout.LEFT, 6, 0)).apply {
        add(loginButton)
        add(logoutButton)
        add(listRegistriesButton)
    }

    val panel: JPanel = FormBuilder.createFormBuilder()
        .addLabeledComponent("Container CLI path:", cliPathField)
        .addComponentToRightColumn(detectedPathLabel)
        .addLabeledComponent("Auto-refresh interval (seconds):", pollIntervalSpinner)
        .addComponent(autoRefreshCheckbox)
        .addComponent(confirmDestructiveCheckbox)
        .addComponent(TitledSeparator("Container Registry"))
        .addLabeledComponent("Registry server:", registryServerField)
        .addLabeledComponent("Username:", registryUsernameField)
        .addLabeledComponent("Password / Token:", registryPasswordField)
        .addComponentToRightColumn(registryButtonsPanel)
        .addComponentToRightColumn(registryStatusLabel)
        .addLabeledComponent(
            "Logged-in registries:",
            JBScrollPane(registryListArea).apply { preferredSize = Dimension(420, 72) },
        )
        .addComponentFillVertically(JPanel(), 0)
        .panel

    init {
        refreshDetectedPathLabel()
        cliPathField.textField.document.addDocumentListenerCompat { refreshDetectedPathLabel() }
    }

    private fun refreshDetectedPathLabel() {
        val resolved = CliLocator.resolve(cliPathField.text.ifBlank { null })
        detectedPathLabel.text = if (resolved != null) {
            "Resolved: $resolved"
        } else {
            "Could not locate the `container` binary. Install it from github.com/apple/container or set the path above."
        }
    }

    private fun createCli(): AppleContainerCli =
        AppleContainerCli { CliLocator.resolve(cliPathField.text.ifBlank { null }) }

    private fun loginToRegistry() {
        val server = registryServerField.text.trim()
        if (server.isEmpty()) {
            setRegistryStatus("Please enter a registry server (e.g. docker.io).", isError = true)
            return
        }
        val username = registryUsernameField.text.trim().takeIf { it.isNotEmpty() }
        val passwordChars = registryPasswordField.password
        val password = if (passwordChars.isNotEmpty()) String(passwordChars) else null
        passwordChars.fill('\u0000')

        runRegistryTask("Logging in to $server…") {
            val cli = createCli()
            cli.registries.login(server, username, password)
            val listOutput = runCatching { cli.registries.listRaw().trim() }.getOrNull()
            withContext(Dispatchers.EDT) {
                registryPasswordField.text = ""
                if (listOutput != null) registryListArea.text = listOutput.ifEmpty { "(none)" }
                setRegistryStatus("Logged in to $server.", isError = false)
            }
        }
    }

    private fun logoutFromRegistry() {
        val server = registryServerField.text.trim()
        if (server.isEmpty()) {
            setRegistryStatus("Please enter a registry server to log out from.", isError = true)
            return
        }
        runRegistryTask("Logging out from $server…") {
            val cli = createCli()
            cli.registries.logout(server)
            val listOutput = runCatching { cli.registries.listRaw().trim() }.getOrNull()
            withContext(Dispatchers.EDT) {
                if (listOutput != null) registryListArea.text = listOutput.ifEmpty { "(none)" }
                setRegistryStatus("Logged out from $server.", isError = false)
            }
        }
    }

    private fun refreshRegistryList() {
        runRegistryTask("Loading logged-in registries…") {
            val output = createCli().registries.listRaw().trim()
            withContext(Dispatchers.EDT) {
                registryListArea.text = output.ifEmpty { "(none)" }
                setRegistryStatus("Registry list updated.", isError = false)
            }
        }
    }

    private fun runRegistryTask(statusMessage: String, block: suspend () -> Unit) {
        setRegistryButtonsEnabled(false)
        setRegistryStatus(statusMessage, isError = false)
        ApplicationManager.getApplication().executeOnPooledThread {
            try {
                runBlocking { block() }
            } catch (t: Throwable) {
                ApplicationManager.getApplication().invokeLater {
                    setRegistryStatus(t.message ?: "Registry command failed", isError = true)
                }
            } finally {
                ApplicationManager.getApplication().invokeLater {
                    setRegistryButtonsEnabled(true)
                }
            }
        }
    }

    private fun setRegistryButtonsEnabled(enabled: Boolean) {
        loginButton.isEnabled = enabled
        logoutButton.isEnabled = enabled
        listRegistriesButton.isEnabled = enabled
    }

    private fun setRegistryStatus(message: String, isError: Boolean) {
        registryStatusLabel.text = message
        registryStatusLabel.foreground = if (isError) JBColor.RED else JBColor(0x59A869, 0x59A869)
    }

    var cliPath: String
        get() = cliPathField.text
        set(value) {
            cliPathField.text = value
        }

    var pollIntervalSeconds: Int
        get() = pollIntervalSpinner.value as Int
        set(value) {
            pollIntervalSpinner.value = value
        }

    var autoRefreshEnabled: Boolean
        get() = autoRefreshCheckbox.isSelected
        set(value) {
            autoRefreshCheckbox.isSelected = value
        }

    var confirmDestructiveActions: Boolean
        get() = confirmDestructiveCheckbox.isSelected
        set(value) {
            confirmDestructiveCheckbox.isSelected = value
        }

    fun preferredFocusedComponent(): JComponent = cliPathField
}

private fun javax.swing.text.Document.addDocumentListenerCompat(onChange: () -> Unit) {
    addDocumentListener(object : javax.swing.event.DocumentListener {
        override fun insertUpdate(e: javax.swing.event.DocumentEvent) = onChange()
        override fun removeUpdate(e: javax.swing.event.DocumentEvent) = onChange()
        override fun changedUpdate(e: javax.swing.event.DocumentEvent) = onChange()
    })
}
