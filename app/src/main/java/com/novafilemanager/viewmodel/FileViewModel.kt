package com.novafilemanager.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.novafilemanager.model.FileItem
import com.novafilemanager.model.FileType
import com.novafilemanager.model.StorageInfo
import com.novafilemanager.repository.FileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update

/**
 * UI state for the file browser screens.
 */
data class BrowserUiState(
    val currentPath: String? = null,
    val currentTitle: String = "My Files",
    val files: List<FileItem> = emptyList(),
    val storage: StorageInfo = StorageInfo(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectionMode: Boolean = false,
    val selectedPaths: Set<String> = emptySet(),
    val sortBy: SortBy = SortBy.NAME,
    val showHidden: Boolean = false,
    val viewMode: ViewMode = ViewMode.GRID,
    val searchQuery: String = ""
) {
    fun copy(
        currentPath: String? = this.currentPath,
        currentTitle: String = this.currentTitle,
        files: List<FileItem> = this.files,
        storage: StorageInfo = this.storage,
        isLoading: Boolean = this.isLoading,
        error: String? = this.error,
        selectionMode: Boolean = this.selectionMode,
        selectedPaths: Set<String> = this.selectedPaths,
        sortBy: SortBy = this.sortBy,
        showHidden: Boolean = this.showHidden,
        viewMode: ViewMode = this.viewMode,
        searchQuery: String = this.searchQuery
    ): BrowserUiState = BrowserUiState(
        currentPath, currentTitle, files, storage, isLoading, error,
        selectionMode, selectedPaths, sortBy, showHidden, viewMode, searchQuery
    )
}

enum class SortBy { NAME, SIZE, DATE, TYPE }
enum class ViewMode { GRID, LIST }

sealed class BrowserEvent {
    object Refresh : BrowserEvent()
    data class NavigateTo(val path: String?, val title: String) : BrowserEvent()
    data class OpenItem(val item: FileItem) : BrowserEvent()
    data class ToggleSelection(val path: String) : BrowserEvent()
    data class ToggleSelectAll : BrowserEvent()
    data class SetSelectionMode(val enabled: Boolean) : BrowserEvent()
    data class SetSort(val sortBy: SortBy) : BrowserEvent()
    data class SetViewMode(val mode: ViewMode) : BrowserEvent()
    data class SetShowHidden(val show: Boolean) : BrowserEvent()
    data class SetSearch(val query: String) : BrowserEvent()
    data class NewFolder(val name: String) : BrowserEvent()
    data class Rename(val item: FileItem, val newName: String) : BrowserEvent()
    data class DeleteSelected : BrowserEvent()
    data class CopySelected : BrowserEvent()
    data class MoveSelected(val destination: String) : BrowserEvent()
    data class ShareSelected : BrowserEvent()
    data class ItemDetails(val item: FileItem) : BrowserEvent()
}

class FileViewModel(private val repository: FileRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private var currentCopySource: List<FileItem> = emptyList()

    init {
        loadRoots()
    }

    // -----------------------------------------------------------------------
    // Loading
    // -----------------------------------------------------------------------

    fun loadRoots() = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true, error = null, currentTitle = "My Files") }
        try {
            val roots = repository.getRoots()
            val storage = repository.storageInfo(null)
            _uiState.update {
                it.copy(
                    files = roots,
                    currentPath = null,
                    currentTitle = "My Files",
                    storage = storage,
                    isLoading = false
                )
            }
        } catch (e: Exception) {
            _uiState.update { it.copy(isLoading = false, error = e.message ?: "Failed to load") }
        }
    }

    fun loadDirectory(path: String?, title: String) = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true, error = null, currentPath = path, currentTitle = title) }
        try {
            val files = repository.listChildren(path)
            val storage = repository.storageInfo(path)
            _uiState.update {
                it.copy(files = files, storage = storage, isLoading = false, selectedPaths = emptySet(), selectionMode = false)
            }
        } catch (e: Exception) {
            _uiState.update { it.copy(isLoading = false, error = e.message ?: "Failed to load folder") }
        }
    }

    // -----------------------------------------------------------------------
    // Selection
    // -----------------------------------------------------------------------

    fun toggleSelection(path: String) = _uiState.update { state ->
        val newSelected = if (state.selectedPaths.contains(path)) {
            state.selectedPaths - path
        } else {
            state.selectedPaths + path
        }
        state.copy(
            selectionMode = newSelected.isNotEmpty(),
            selectedPaths = newSelected
        )
    }

    fun toggleSelectAll() = _uiState.update { state ->
        val allPaths = state.files.map { it.path }.toSet()
        val newSelected = if (state.selectedPaths == allPaths) emptySet() else allPaths
        state.copy(
            selectionMode = newSelected.isNotEmpty(),
            selectedPaths = newSelected
        )
    }

    fun setSelectionMode(enabled: Boolean) = _uiState.update {
        it.copy(selectionMode = enabled, selectedPaths = if (enabled) it.selectedPaths else emptySet())
    }

    fun selectedItems(): List<FileItem> {
        val state = _uiState.value
        return state.files.filter { it.path in state.selectedPaths }
    }

    fun clearSelection() = _uiState.update {
        it.copy(selectionMode = false, selectedPaths = emptySet())
    }

    // -----------------------------------------------------------------------
    // Settings
    // -----------------------------------------------------------------------

    fun setSort(sortBy: SortBy) = _uiState.update {
        it.copy(sortBy = sortBy).apply { /* sorting applied on loadDirectory */ }
    }

    fun setViewMode(mode: ViewMode) = _uiState.update {
        it.copy(viewMode = mode)
    }

    fun setShowHidden(show: Boolean) = _uiState.update {
        it.copy(showHidden = show)
    }

    fun setSearch(query: String) = _uiState.update {
        it.copy(searchQuery = query)
    }

    // -----------------------------------------------------------------------
    // Actions
    // -----------------------------------------------------------------------

    fun newFolder(name: String) = viewModelScope.launch {
        val path = _uiState.value.currentPath
        if (path.isNullOrBlank()) return@launch
        val success = repository.createFolder(path, name)
        if (success) {
            loadDirectory(path, _uiState.value.currentTitle)
        } else {
            _uiState.update { it.copy(error = "Failed to create folder") }
        }
    }

    fun rename(item: FileItem, newName: String) = viewModelScope.launch {
        val success = repository.renameItem(item, newName)
        if (success) {
            loadDirectory(item.file.parentFile?.absolutePath, _uiState.value.currentTitle)
            clearSelection()
        } else {
            _uiState.update { it.copy(error = "Failed to rename") }
        }
    }

    fun deleteSelected() = viewModelScope.launch {
        val items = selectedItems()
        var allOk = true
        for (item in items) {
            if (!repository.deleteItem(item)) allOk = false
        }
        if (allOk) {
            clearSelection()
            loadDirectory(_uiState.value.currentPath, _uiState.value.currentTitle)
        } else {
            _uiState.update { it.copy(error = "Some items could not be deleted") }
        }
    }

    fun copySelected() = viewModelScope.launch {
        currentCopySource = selectedItems()
        clearSelection()
    }

    fun moveSelected(destination: String) = viewModelScope.launch {
        val items = selectedItems()
        var allOk = true
        for (item in items) {
            if (!repository.moveItem(item, destination)) allOk = false
        }
        if (allOk) {
            clearSelection()
            loadDirectory(_uiState.value.currentPath, _uiState.value.currentTitle)
        } else {
            _uiState.update { it.copy(error = "Move failed") }
        }
    }

    fun pasteCopyTo(destination: String) = viewModelScope.launch {
        var allOk = true
        for (item in currentCopySource) {
            if (!repository.copyItem(item, destination)) allOk = false
        }
        currentCopySource = emptyList()
        if (allOk) {
            loadDirectory(destination, _uiState.value.currentTitle)
        } else {
            _uiState.update { it.copy(error = "Copy failed") }
        }
    }

    fun openItem(item: FileItem) {
        if (item.isDirectory) {
            // navigation handled in UI via NavigateTo event
        }
    }
}
