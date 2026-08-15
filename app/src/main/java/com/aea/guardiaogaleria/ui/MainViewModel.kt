package com.aea.guardiaogaleria.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aea.guardiaogaleria.GuardiaoApp
import com.aea.guardiaogaleria.data.DashboardSummary
import com.aea.guardiaogaleria.data.FileCategory
import com.aea.guardiaogaleria.data.OperationResult
import com.aea.guardiaogaleria.data.QuarantineRecordEntity
import com.aea.guardiaogaleria.data.SafetyLevel
import com.aea.guardiaogaleria.data.ScannedFileEntity
import com.aea.guardiaogaleria.domain.SearchQueryParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen { HOME, RESULTS, DETAIL, FOLDERS, TRASH, RECOVERY, HISTORY, SETTINGS }

enum class FileKind { ALL, IMAGE, VIDEO, PDF, APK, DOCUMENT, ARCHIVE, AUDIO, OTHER }
enum class SortMode { LARGEST, NEWEST, OLDEST, NAME }

data class AnalysisFilter(
    val categories: Set<FileCategory> = emptySet(),
    val levels: Set<SafetyLevel> = emptySet(),
    val kind: FileKind = FileKind.ALL,
    val minimumMb: Long? = null,
    val maximumMb: Long? = null,
    val olderThanDays: Int? = null,
    val folderContains: String = "",
    val extensionContains: String = "",
    val sort: SortMode = SortMode.LARGEST
) {
    val activeCount: Int get() = listOf(
        categories.isNotEmpty(), levels.isNotEmpty(), kind != FileKind.ALL,
        minimumMb != null, maximumMb != null, olderThanDays != null,
        folderContains.isNotBlank(), extensionContains.isNotBlank()
    ).count { it }
}

data class MainUiState(
    val screen: Screen = Screen.HOME,
    val files: List<ScannedFileEntity> = emptyList(),
    val filteredFiles: List<ScannedFileEntity> = emptyList(),
    val quarantine: List<QuarantineRecordEntity> = emptyList(),
    val history: List<QuarantineRecordEntity> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val query: String = "",
    val filter: AnalysisFilter = AnalysisFilter(),
    val filtersExpanded: Boolean = false,
    val selectedFileUri: String? = null,
    val carouselUris: List<String> = emptyList(),
    val listScrollIndex: Int = 0,
    val listScrollOffset: Int = 0,
    val simulation: Boolean = true,
    val sourceTree: Uri? = null,
    val trashTree: Uri? = null,
    val logTree: Uri? = null,
    val scanning: Boolean = false,
    val progress: Int = 0,
    val progressName: String = "",
    val message: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GuardiaoApp
    private val repository = app.repository
    private val preferences = app.preferences
    private val previewErrorsLogged = mutableSetOf<String>()
    private val controls = MutableStateFlow(
        MainUiState(
            simulation = preferences.simulation,
            sourceTree = preferences.sourceTree,
            trashTree = preferences.trashTree,
            logTree = preferences.logTree
        )
    )

    val state: StateFlow<MainUiState> = combine(
        controls, repository.files, repository.quarantine, repository.history
    ) { control, files, quarantine, history ->
        control.copy(
            files = files,
            filteredFiles = applyFilters(SearchQueryParser.filter(files, control.query), control.filter),
            quarantine = quarantine,
            history = history,
            summary = summarize(files)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), controls.value)

    fun navigate(screen: Screen) { controls.value = controls.value.copy(screen = screen, message = null) }
    fun setQuery(query: String) { controls.value = controls.value.copy(query = query) }
    fun toggleFilters() { controls.value = controls.value.copy(filtersExpanded = !controls.value.filtersExpanded) }
    fun setFilter(filter: AnalysisFilter) { controls.value = controls.value.copy(filter = filter) }
    fun clearFilters() { controls.value = controls.value.copy(filter = AnalysisFilter(), query = "", listScrollIndex = 0, listScrollOffset = 0) }
    fun openDetail(uri: String) {
        controls.value = controls.value.copy(
            screen = Screen.DETAIL,
            selectedFileUri = uri,
            carouselUris = state.value.filteredFiles.map { it.uri }
        )
    }

    fun moveDetail(delta: Int) {
        val uris = controls.value.carouselUris.filter { uri -> state.value.files.any { it.uri == uri } }
        if (uris.isEmpty()) return
        val current = uris.indexOf(controls.value.selectedFileUri)
        val next = (if (current < 0) 0 else current + delta).coerceIn(0, uris.lastIndex)
        controls.value = controls.value.copy(selectedFileUri = uris[next], carouselUris = uris)
    }

    fun saveListPosition(index: Int, offset: Int) {
        controls.value = controls.value.copy(listScrollIndex = index, listScrollOffset = offset)
    }

    fun openCategory(category: FileCategory) {
        controls.value = controls.value.copy(
            screen = Screen.RESULTS,
            filter = AnalysisFilter(categories = setOf(category)),
            filtersExpanded = false,
            listScrollIndex = 0,
            listScrollOffset = 0
        )
    }

    fun openSafety(level: SafetyLevel) {
        controls.value = controls.value.copy(
            screen = Screen.RESULTS,
            filter = AnalysisFilter(levels = setOf(level)),
            filtersExpanded = false,
            listScrollIndex = 0,
            listScrollOffset = 0
        )
    }
    fun clearMessage() { controls.value = controls.value.copy(message = null) }

    fun setSimulation(enabled: Boolean) {
        preferences.simulation = enabled
        controls.value = controls.value.copy(simulation = enabled)
    }

    fun setSourceTree(uri: Uri) {
        persist(uri)
        preferences.sourceTree = uri
        controls.value = controls.value.copy(sourceTree = uri, message = "Pasta monitorada definida")
    }

    fun setTrashTree(uri: Uri) {
        persist(uri)
        preferences.trashTree = uri
        controls.value = controls.value.copy(trashTree = uri, message = "Pasta Lixo definida")
    }

    fun setLogTree(uri: Uri) {
        persist(uri)
        preferences.logTree = uri
        controls.value = controls.value.copy(logTree = uri, message = "Pasta de logs definida")
        app.errorLogger.markContext("Pasta de logs configurada")
    }

    fun writeTestLog() {
        viewModelScope.launch {
            val uri = app.errorLogger.writeDiagnostic()
            controls.value = controls.value.copy(
                message = if (uri != null) "Log de teste gravado com sucesso" else "Não foi possível gravar o log; confira a pasta selecionada"
            )
        }
    }

    fun scan() {
        val source = controls.value.sourceTree
        if (source == null) {
            controls.value = controls.value.copy(screen = Screen.FOLDERS, message = "Selecione primeiro a pasta que será analisada")
            return
        }
        viewModelScope.launch {
            controls.value = controls.value.copy(scanning = true, progress = 0, message = null)
            runCatching {
                repository.scan(source, controls.value.trashTree) { progress, name ->
                    controls.value = controls.value.copy(progress = progress, progressName = name)
                }
            }.onSuccess {
                controls.value = controls.value.copy(scanning = false, screen = Screen.RESULTS, message = "Análise concluída localmente")
            }.onFailure {
                app.errorLogger.write(operation = "ANALISE_GERAL", error = it)
                controls.value = controls.value.copy(scanning = false, message = "Falha na análise: ${it.message}")
            }
        }
    }

    fun openFile(file: ScannedFileEntity) {
        val uri = Uri.parse(file.uri)
        val target = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, file.mimeType)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(target, "Abrir arquivo com").apply {
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            getApplication<Application>().startActivity(chooser)
        } catch (error: Throwable) {
            app.errorLogger.write(
                operation = "ABRIR_ARQUIVO",
                error = error,
                fileName = file.name,
                fileUri = file.uri,
                extra = "MIME: ${file.mimeType}; caminho: ${file.relativePath}"
            )
            controls.value = controls.value.copy(
                message = if (error is ActivityNotFoundException) "Nenhum aplicativo compatível foi encontrado para abrir este tipo de arquivo" else "Falha ao abrir o arquivo. O erro foi registrado no log."
            )
        }
    }

    fun reportPreviewError(file: ScannedFileEntity, error: Throwable) {
        if (!previewErrorsLogged.add(file.uri)) return
        app.errorLogger.write(
            operation = "PRE_VISUALIZAR_ARQUIVO",
            error = error,
            fileName = file.name,
            fileUri = file.uri,
            extra = "MIME: ${file.mimeType}; caminho: ${file.relativePath}"
        )
        controls.value = controls.value.copy(message = "Falha na pré-visualização registrada no log")
    }

    fun select(file: ScannedFileEntity, selected: Boolean) {
        if (file.safetyLevel == SafetyLevel.PROTEGIDO) {
            controls.value = controls.value.copy(message = "Itens PROTEGIDOS não podem ser selecionados para o Lixo")
            return
        }
        viewModelScope.launch { repository.setSelected(file.uri, selected) }
    }

    fun selectAllFiltered(selected: Boolean) {
        val allowed = state.value.filteredFiles.filter { it.safetyLevel != SafetyLevel.PROTEGIDO }.map { it.uri }
        viewModelScope.launch {
            repository.setSelectedMany(allowed, selected)
            controls.value = controls.value.copy(
                message = if (selected) "${allowed.size} item(ns) visíveis selecionados" else "Seleção visível removida"
            )
        }
    }

    fun setSafety(file: ScannedFileEntity, level: SafetyLevel) {
        viewModelScope.launch {
            repository.setSafetyLevel(file.uri, level)
            if (level == SafetyLevel.PROTEGIDO) repository.setSelected(file.uri, false)
            controls.value = controls.value.copy(message = "Decisão registrada: ${level.name}")
        }
    }

    fun sendSelectedToTrash() {
        val trash = controls.value.trashTree
        if (trash == null) {
            controls.value = controls.value.copy(screen = Screen.FOLDERS, message = "Selecione a pasta Lixo antes de continuar")
            return
        }
        viewModelScope.launch {
            val result = repository.moveSelectedToTrash(trash, controls.value.simulation)
            controls.value = controls.value.copy(message = result.message)
        }
    }

    fun recover(record: QuarantineRecordEntity) {
        val source = controls.value.sourceTree ?: run {
            controls.value = controls.value.copy(message = "A pasta monitorada/original precisa estar acessível")
            return
        }
        viewModelScope.launch {
            val result = repository.recover(record, source)
            controls.value = controls.value.copy(message = result.message)
        }
    }

    private fun persist(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    private fun summarize(files: List<ScannedFileEntity>) = DashboardSummary(
        totalFiles = files.size,
        totalBytes = files.sumOf { it.size },
        duplicates = files.count { it.category == FileCategory.DUPLICADO },
        screenshots = files.count { it.category == FileCategory.SCREENSHOT },
        documents = files.count { it.category == FileCategory.DOCUMENTO || it.category == FileCategory.DOCUMENTO_PESSOAL },
        receipts = files.count { it.category == FileCategory.COMPROVANTE },
        taxGuides = files.count { it.category == FileCategory.GUIA },
        personalPhotos = files.count { it.category == FileCategory.FOTO_PESSOAL },
        protectedFiles = files.count { it.safetyLevel == SafetyLevel.PROTEGIDO },
        similarPhotos = files.count { it.category == FileCategory.FOTO_SEMELHANTE },
        badPhotos = files.count { it.category == FileCategory.FOTO_RUIM },
        largeVideos = files.count { it.category == FileCategory.VIDEO_GRANDE },
        unclassified = files.count { it.category == FileCategory.NAO_CLASSIFICADO },
        candidateBytes = files.filter { it.safetyLevel == SafetyLevel.CANDIDATO }.sumOf { it.size }
    )

    private fun applyFilters(files: List<ScannedFileEntity>, filter: AnalysisFilter): List<ScannedFileEntity> {
        val now = System.currentTimeMillis()
        val filtered = files.asSequence()
            .filter { filter.categories.isEmpty() || it.category in filter.categories }
            .filter { filter.levels.isEmpty() || it.safetyLevel in filter.levels }
            .filter { matchesKind(it, filter.kind) }
            .filter { filter.minimumMb == null || it.size >= filter.minimumMb * 1024L * 1024L }
            .filter { filter.maximumMb == null || it.size <= filter.maximumMb * 1024L * 1024L }
            .filter { filter.olderThanDays == null || it.modifiedAt < now - filter.olderThanDays * 86_400_000L }
            .filter { filter.folderContains.isBlank() || it.relativePath.contains(filter.folderContains, ignoreCase = true) }
            .filter {
                if (filter.extensionContains.isBlank()) true
                else filter.extensionContains.split(',', ';', ' ').filter(String::isNotBlank)
                    .any { ext -> it.name.endsWith(".${ext.trim().removePrefix(".")}", ignoreCase = true) }
            }.toList()
        return when (filter.sort) {
            SortMode.LARGEST -> filtered.sortedByDescending { it.size }
            SortMode.NEWEST -> filtered.sortedByDescending { it.modifiedAt }
            SortMode.OLDEST -> filtered.sortedBy { it.modifiedAt }
            SortMode.NAME -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    private fun matchesKind(file: ScannedFileEntity, kind: FileKind): Boolean = when (kind) {
        FileKind.ALL -> true
        FileKind.IMAGE -> file.mimeType.startsWith("image/")
        FileKind.VIDEO -> file.mimeType.startsWith("video/")
        FileKind.AUDIO -> file.mimeType.startsWith("audio/")
        FileKind.PDF -> file.mimeType == "application/pdf" || file.name.endsWith(".pdf", true)
        FileKind.APK -> file.mimeType == "application/vnd.android.package-archive" || file.name.endsWith(".apk", true)
        FileKind.DOCUMENT -> file.mimeType.startsWith("text/") || file.name.substringAfterLast('.', "").lowercase() in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv")
        FileKind.ARCHIVE -> file.name.substringAfterLast('.', "").lowercase() in setOf("zip", "rar", "7z", "tar", "gz")
        FileKind.OTHER -> !matchesKind(file, FileKind.IMAGE) && !matchesKind(file, FileKind.VIDEO) &&
            !matchesKind(file, FileKind.AUDIO) && !matchesKind(file, FileKind.PDF) &&
            !matchesKind(file, FileKind.APK) && !matchesKind(file, FileKind.DOCUMENT) &&
            !matchesKind(file, FileKind.ARCHIVE)
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(application) as T
        }
    }
}

private val OperationResult.message: String
    get() = when (this) {
        is OperationResult.Success -> message
        is OperationResult.Failure -> message
    }
