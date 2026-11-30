package dev.containermanager.applecontainer.toolwindow.dialogs

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.ColumnInfo
import com.intellij.util.ui.ListTableModel
import dev.containermanager.applecontainer.cli.parse.JsonMapper
import kotlinx.serialization.json.*
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.ListSelectionModel
import javax.swing.Timer
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

data class RegistryImageEntry(
    val name: String,
    val description: String,
    val stars: Int,
    val isOfficial: Boolean,
)

/**
 * Interactive dialog for browsing/searching Docker Hub images, picking a tag, and downloading
 * via `container image pull`. Users can also type any custom registry reference directly.
 */
class PullImageDialog(project: Project) : DialogWrapper(project) {

    private val httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    private val searchRequestSeq = AtomicInteger(0)
    private val debounceTimer = Timer(350) { performSearch() }.apply { isRepeats = false }

    private val searchField = JBTextField().apply {
        emptyText.text = "Search Docker Hub (e.g. redis, postgres, nginx, kafka)…"
        document.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = debounceTimer.restart()
            override fun removeUpdate(e: DocumentEvent) = debounceTimer.restart()
            override fun changedUpdate(e: DocumentEvent) = debounceTimer.restart()
        })
    }
    private val statusLabel = JBLabel("Loading official images from Docker Hub…").apply {
        foreground = JBColor.GRAY
    }

    private val tableModel = ListTableModel<RegistryImageEntry>(
        object : ColumnInfo<RegistryImageEntry, String>("Image") {
            override fun valueOf(item: RegistryImageEntry): String = item.name
        },
        object : ColumnInfo<RegistryImageEntry, String>("Official") {
            override fun valueOf(item: RegistryImageEntry): String = if (item.isOfficial) "Yes" else ""
        },
        object : ColumnInfo<RegistryImageEntry, String>("Stars") {
            override fun valueOf(item: RegistryImageEntry): String = item.stars.toString()
        },
        object : ColumnInfo<RegistryImageEntry, String>("Description") {
            override fun valueOf(item: RegistryImageEntry): String = item.description
        },
    )

    private val resultsTable = JBTable(tableModel).apply {
        setShowGrid(false)
        rowHeight = 24
        autoCreateRowSorter = true
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        columnModel.getColumn(0).preferredWidth = 180
        columnModel.getColumn(1).preferredWidth = 65
        columnModel.getColumn(2).preferredWidth = 65
        columnModel.getColumn(3).preferredWidth = 340
    }

    private val referenceField = JBTextField().apply {
        emptyText.text = "e.g. redis:latest or ghcr.io/org/app:1.0"
    }
    private val tagCombo = ComboBox(arrayOf("latest")).apply {
        isEditable = true
    }
    private val platformField = JBTextField().apply {
        emptyText.text = "optional (e.g. linux/arm64, linux/amd64)"
    }

    private var selectedRepoName: String? = null
    private var suppressTagListener = false

    val imageReference: String get() = referenceField.text.trim()
    val platform: String? get() = platformField.text.trim().takeIf { it.isNotEmpty() }

    init {
        title = "Pull Image from Registry"
        setOKButtonText("Download")
        init()

        resultsTable.selectionModel.addListSelectionListener { e ->
            if (!e.valueIsAdjusting) {
                val row = resultsTable.selectedRow
                if (row >= 0) {
                    val item = tableModel.items.getOrNull(resultsTable.convertRowIndexToModel(row))
                    if (item != null) onImageSelected(item)
                }
            }
        }
        resultsTable.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2 && imageReference.isNotEmpty()) {
                    doOKAction()
                }
            }
        })
        tagCombo.addActionListener {
            if (!suppressTagListener) {
                val repo = selectedRepoName ?: return@addActionListener
                val tag = tagCombo.selectedItem?.toString()?.trim().orEmpty().ifEmpty { "latest" }
                referenceField.text = "$repo:$tag"
            }
        }
        performSearch()
    }

    override fun createCenterPanel(): JComponent {
        val tableScroll = JBScrollPane(resultsTable).apply {
            preferredSize = Dimension(680, 260)
        }
        val bottomForm = com.intellij.util.ui.FormBuilder.createFormBuilder()
            .addLabeledComponent("Tag:", tagCombo)
            .addLabeledComponent("Image reference:", referenceField)
            .addLabeledComponent("Platform:", platformField)
            .panel

        return JPanel(BorderLayout(0, 8)).apply {
            add(
                JPanel(BorderLayout(0, 4)).apply {
                    add(searchField, BorderLayout.NORTH)
                    add(statusLabel, BorderLayout.SOUTH)
                },
                BorderLayout.NORTH,
            )
            add(tableScroll, BorderLayout.CENTER)
            add(bottomForm, BorderLayout.SOUTH)
        }
    }

    override fun getPreferredFocusedComponent(): JComponent = searchField

    override fun doOKAction() {
        if (imageReference.isEmpty()) {
            setErrorText("Please select an image or enter an image reference.", referenceField)
            return
        }
        super.doOKAction()
    }

    private fun onImageSelected(item: RegistryImageEntry) {
        selectedRepoName = item.name
        val currentTag = tagCombo.selectedItem?.toString()?.trim().orEmpty().ifEmpty { "latest" }
        referenceField.text = "${item.name}:$currentTag"
        loadTagsFor(item.name)
    }

    private fun performSearch() {
        val query = searchField.text.trim()
        val seq = searchRequestSeq.incrementAndGet()
        statusLabel.text = if (query.isEmpty()) {
            "Loading official images from Docker Hub…"
        } else {
            "Searching Docker Hub for '$query'…"
        }
        statusLabel.foreground = JBColor.GRAY

        ApplicationManager.getApplication().executeOnPooledThread {
            val result = runCatching {
                if (query.isEmpty()) fetchPopularLibraryImages() else searchDockerHub(query)
            }
            ApplicationManager.getApplication().invokeLater({
                if (seq != searchRequestSeq.get() || isDisposed) return@invokeLater
                result.onSuccess { items ->
                    tableModel.items = items
                    statusLabel.text = when {
                        items.isEmpty() && query.isEmpty() -> "No images returned. You can still type a custom reference below."
                        items.isEmpty() -> "No results for '$query'. You can still type a custom reference below."
                        query.isEmpty() -> "Showing ${items.size} official image(s) from Docker Hub."
                        else -> "Found ${items.size} image(s) for '$query'."
                    }
                    statusLabel.foreground = JBColor.GRAY
                }.onFailure { err ->
                    statusLabel.text =
                        "Registry request failed (${err.message}). You can still enter a reference manually."
                    statusLabel.foreground = JBColor.RED
                }
            }, ModalityState.any())
        }
    }

    private fun loadTagsFor(repo: String) {
        val path = if ('/' in repo) repo else "library/$repo"
        ApplicationManager.getApplication().executeOnPooledThread {
            val tags = runCatching { fetchDockerHubTags(path) }.getOrNull().orEmpty()
            if (tags.isEmpty()) return@executeOnPooledThread
            ApplicationManager.getApplication().invokeLater({
                if (selectedRepoName != repo || isDisposed) return@invokeLater
                suppressTagListener = true
                try {
                    tagCombo.removeAllItems()
                    tags.forEach(tagCombo::addItem)
                    if ("latest" in tags) tagCombo.selectedItem = "latest"
                    else tagCombo.selectedIndex = 0
                } finally {
                    suppressTagListener = false
                }
                val chosenTag = tagCombo.selectedItem?.toString()?.trim().orEmpty().ifEmpty { "latest" }
                referenceField.text = "$repo:$chosenTag"
            }, ModalityState.any())
        }
    }

    private fun fetchPopularLibraryImages(): List<RegistryImageEntry> =
        fetchRepositoryList(
            url = "https://hub.docker.com/v2/repositories/library/?page_size=25",
            defaultOfficial = true,
        )

    private fun searchDockerHub(query: String): List<RegistryImageEntry> {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8)
        return fetchRepositoryList(
            url = "https://hub.docker.com/v2/search/repositories/?query=$encoded&page_size=25",
            defaultOfficial = false,
        )
    }

    private fun fetchRepositoryList(url: String, defaultOfficial: Boolean): List<RegistryImageEntry> {
        val request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) error("HTTP ${response.statusCode()}")
        val root = JsonMapper.json.parseToJsonElement(response.body()).jsonObject
        val results = root["results"]?.jsonArray ?: return emptyList()
        return results.mapNotNull { el ->
            val obj = el.jsonObject
            val name = obj["repo_name"]?.jsonPrimitive?.content
                ?: obj["name"]?.jsonPrimitive?.content
                ?: return@mapNotNull null
            val description = obj["short_description"]?.jsonPrimitive?.content
                ?: obj["description"]?.jsonPrimitive?.content
                ?: ""
            RegistryImageEntry(
                name = name,
                description = description,
                stars = obj["star_count"]?.jsonPrimitive?.intOrNull ?: 0,
                isOfficial = obj["is_official"]?.jsonPrimitive?.booleanOrNull ?: defaultOfficial,
            )
        }.sortedByDescending { it.stars }
    }

    private fun fetchDockerHubTags(repoPath: String): List<String> {
        val request = HttpRequest.newBuilder()
            .uri(URI.create("https://hub.docker.com/v2/repositories/$repoPath/tags/?page_size=30"))
            .timeout(Duration.ofSeconds(10))
            .GET()
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        if (response.statusCode() !in 200..299) return emptyList()
        val root = JsonMapper.json.parseToJsonElement(response.body()).jsonObject
        val results = root["results"]?.jsonArray ?: return emptyList()
        return results.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
    }
}
