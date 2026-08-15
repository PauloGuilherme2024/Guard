package com.aea.guardiaogaleria.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aea.guardiaogaleria.GuardiaoApp
import com.aea.guardiaogaleria.data.AppPreferences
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

enum class Screen { HOME, RESULTS, FOLDERS, TRASH, RECOVERY, HISTORY, SETTINGS }

data class MainUiState(
    val screen: Screen = Screen.HOME,
    val files: List<ScannedFileEntity> = emptyList(),
    val filteredFiles: List<ScannedFileEntity> = emptyList(),
    val quarantine: List<QuarantineRecordEntity> = emptyList(),
    val history: List<QuarantineRecordEntity> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val query: String = "",
    val simulation: Boolean = true,
    val sourceTree: Uri? = null,
    val trashTree: Uri? = null,
    val scanning: Boolean = false,
    val progress: Int = 0,
    val progressName: String = "",
    val message: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as GuardiaoApp
    private val repository = app.repository
    private val preferences = AppPreferences(application)
    private val controls = MutableStateFlow(
        MainUiState(
            simulation = preferences.simulation,
            sourceTree = preferences.sourceTree,
            trashTree = preferences.trashTree
        )
    )

    val state: StateFlow<MainUiState> = combine(
        controls, repository.files, repository.quarantine, repository.history
    ) { control, files, quarantine, history ->
        control.copy(
            files = files,
            filteredFiles = SearchQueryParser.filter(files, control.query),
            quarantine = quarantine,
            history = history,
            summary = summarize(files)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), controls.value)

    fun navigate(screen: Screen) { controls.value = controls.value.copy(screen = screen, message = null) }
    fun setQuery(query: String) { controls.value = controls.value.copy(query = query) }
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
                controls.value = controls.value.copy(scanning = false, message = "Falha na análise: ${it.message}")
            }
        }
    }

    fun select(file: ScannedFileEntity, selected: Boolean) {
        if (file.safetyLevel == SafetyLevel.PROTEGIDO) {
            controls.value = controls.value.copy(message = "Itens PROTEGIDOS não podem ser selecionados para o Lixo")
            return
        }
        viewModelScope.launch { repository.setSelected(file.uri, selected) }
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
        similarPhotos = files.count { it.category == FileCategory.FOTO_SEMELHANTE },
        badPhotos = files.count { it.category == FileCategory.FOTO_RUIM },
        largeVideos = files.count { it.category == FileCategory.VIDEO_GRANDE },
        unclassified = files.count { it.category == FileCategory.NAO_CLASSIFICADO },
        candidateBytes = files.filter { it.safetyLevel == SafetyLevel.CANDIDATO }.sumOf { it.size }
    )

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

