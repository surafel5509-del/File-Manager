package com.xfile.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xfile.app.data.AppPreferences
import com.xfile.app.data.Clipboard
import com.xfile.app.data.ClipboardOp
import com.xfile.app.data.FileCategory
import com.xfile.app.data.FileItem
import com.xfile.app.data.FileProperties
import com.xfile.app.data.FileRepository
import com.xfile.app.data.OperationProgress
import com.xfile.app.data.SortMode
import com.xfile.app.data.StorageVolumeInfo
import com.xfile.app.data.ThemeMode
import com.xfile.app.data.TrashItem
import com.xfile.app.data.ViewMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class FileUiState(
    val loading: Boolean = true,
    val currentPath: String = "",
    val folderStack: List<String> = emptyList(),
    val items: List<FileItem> = emptyList(),
    val volumes: List<StorageVolumeInfo> = emptyList(),
    val selected: Set<String> = emptySet(),
    val clipboard: Clipboard? = null,
    val recents: List<FileItem> = emptyList(),
    val trashItems: List<TrashItem> = emptyList(),
    val trashLoading: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<FileItem> = emptyList(),
    val searching: Boolean = false,
    val categoryItems: List<FileItem> = emptyList(),
    val categoryLoading: Boolean = false,
    val currentCategory: FileCategory? = null,
    val largest: List<FileItem> = emptyList(),
    val largestLoading: Boolean = false,
    val categorySizes: Map<FileCategory, Long> = emptyMap(),
    val operation: OperationProgress? = null,
    val message: String? = null,
    val properties: FileProperties? = null,
    val propertiesItem: FileItem? = null,
    val hashValue: String? = null,
    val hashLoading: Boolean = false,
) {
    val selectionItems: List<FileItem> get() = items.filter { it.path in selected }
    val inSelectionMode: Boolean get() = selected.isNotEmpty()
    val canPaste: Boolean get() = clipboard != null
}

class FileViewModel(application: Application) : AndroidViewModel(application) {

    val repo = FileRepository(application)
    val prefs = AppPreferences(application)

    // Preference-backed settings, exposed directly
    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
    val dynamicColor: StateFlow<Boolean> = prefs.dynamicColor
    val viewMode: StateFlow<ViewMode> = prefs.viewMode
    val sortMode: StateFlow<SortMode> = prefs.sortMode
    val showHidden: StateFlow<Boolean> = prefs.showHidden
    val favorites: StateFlow<Set<String>> = prefs.favorites
    val onboardingDone: StateFlow<Boolean> = prefs.onboardingDone
    val limitedMode: StateFlow<Boolean> = prefs.limitedMode

    private val _state = MutableStateFlow(FileUiState())
    val state: StateFlow<FileUiState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            _state.update { it.copy(volumes = repo.volumes()) }
            val root = repo.primaryRoot().absolutePath
            openFolder(root, resetStack = true)
            loadRecents()
        }
        // Reload listing when browse preferences change
        viewModelScope.launch {
            sortMode.collect { reloadCurrentFolder() }
        }
        viewModelScope.launch {
            showHidden.collect { reloadCurrentFolder() }
        }
    }

    // ----------------------------------------------------------------- helpers

    private fun setMessage(msg: String?) = _state.update { it.copy(message = msg) }
    fun clearMessage() = setMessage(null)

    fun reloadCurrentFolder() {
        val path = _state.value.currentPath
        if (path.isNotBlank()) loadFolder(path, keepSelection = false)
    }

    fun refreshAll() {
        viewModelScope.launch {
            _state.update { it.copy(volumes = repo.volumes(), loading = true) }
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    // ----------------------------------------------------------------- folders

    fun openFolder(path: String, resetStack: Boolean = false) {
        _state.update { s ->
            val stack = if (resetStack || path == s.currentPath) listOf(path)
            else if (path in s.folderStack) s.folderStack.take(s.folderStack.indexOf(path) + 1)
            else s.folderStack + path
            s.copy(folderStack = stack, currentPath = path, selected = emptySet())
        }
        loadFolder(path, keepSelection = false)
    }

    /** Pops the folder stack. Returns false when already at the root. */
    fun goBack(): Boolean {
        val s = _state.value
        if (s.folderStack.size <= 1) return false
        val newStack = s.folderStack.dropLast(1)
        val target = newStack.last()
        _state.update { it.copy(folderStack = newStack, currentPath = target, selected = emptySet()) }
        loadFolder(target, keepSelection = false)
        return true
    }

    private fun loadFolder(path: String, keepSelection: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, currentPath = path, selected = if (keepSelection) it.selected else emptySet()) }
            val dir = File(path)
            val items = if (dir.exists() && dir.isDirectory) {
                repo.listDirectory(dir, showHidden.value, sortMode.value)
            } else {
                emptyList()
            }
            _state.update { it.copy(loading = false, items = items, currentPath = path) }
        }
    }

    // -------------------------------------------------------------------- home

    private suspend fun loadRecentsInternal() {
        val recents = repo.recentItems()
        _state.update { it.copy(recents = recents) }
    }

    fun loadRecents() {
        viewModelScope.launch { loadRecentsInternal() }
    }

    fun loadCategorySizes() {
        viewModelScope.launch {
            val sizes = repo.categorySizes()
            _state.update { it.copy(categorySizes = sizes) }
        }
    }

    fun loadLargest() {
        if (_state.value.largest.isNotEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(largestLoading = true) }
            val largest = repo.largestFiles()
            _state.update { it.copy(largest = largest, largestLoading = false) }
        }
    }

    // --------------------------------------------------------------- selection

    fun toggleSelect(path: String) {
        _state.update { s ->
            val newSet = s.selected.toMutableSet()
            if (path in newSet) newSet.remove(path) else newSet.add(path)
            s.copy(selected = newSet)
        }
    }

    fun selectAll() = _state.update { it.copy(selected = it.items.map { i -> i.path }.toSet()) }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    fun setSelection(paths: Set<String>) = _state.update { it.copy(selected = paths) }

    fun copySelection() {
        val paths = _state.value.selected.toList()
        if (paths.isEmpty()) return
        _state.update { it.copy(clipboard = Clipboard(ClipboardOp.COPY, paths), selected = emptySet()) }
        setMessage("${paths.size} item(s) copied")
    }

    fun cutSelection() {
        val paths = _state.value.selected.toList()
        if (paths.isEmpty()) return
        _state.update { it.copy(clipboard = Clipboard(ClipboardOp.CUT, paths), selected = emptySet()) }
        setMessage("${paths.size} item(s) cut — paste anywhere")
    }

    fun paste() {
        val clip = _state.value.clipboard ?: return
        val dest = File(_state.value.currentPath)
        val sources = clip.paths.map { File(it) }.filter { it.exists() }
        if (sources.isEmpty()) {
            _state.update { it.copy(clipboard = null) }
            setMessage("Source no longer exists")
            return
        }
        viewModelScope.launch {
            val moved = repo.copyOrMove(sources, dest, cut = clip.op == ClipboardOp.CUT) { progress ->
                _state.update { it.copy(operation = progress) }
            }
            _state.update {
                it.copy(
                    operation = null,
                    clipboard = if (clip.op == ClipboardOp.CUT) null else it.clipboard,
                    selected = emptySet(),
                )
            }
            setMessage(if (clip.op == ClipboardOp.CUT) "Moved $moved item(s)" else "Pasted $moved item(s)")
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun clearClipboard() = _state.update { it.copy(clipboard = null) }

    // -------------------------------------------------------------- operations

    fun deleteSelectionToTrash() {
        val files = _state.value.selectionItems.map { it.file }
        if (files.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(operation = OperationProgress("Moving to trash…", 0, files.size)) }
            val moved = repo.moveToTrash(files)
            _state.update { it.copy(operation = null, selected = emptySet()) }
            setMessage("Moved $moved item(s) to trash")
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            val ok = repo.rename(item.file, newName.trim())
            setMessage(if (ok) "Renamed to $newName" else "Rename failed — name may already exist")
            if (ok) {
                // Keep favorites pointing at the new path
                if (item.path in prefs.favorites.value) {
                    prefs.toggleFavorite(item.path)
                    prefs.toggleFavorite(File(item.file.parentFile, newName.trim()).absolutePath)
                }
                reloadCurrentFolder()
            }
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch {
            val created = repo.createFolder(File(_state.value.currentPath), name.trim())
            setMessage(if (created != null) "Folder created" else "Could not create folder")
            reloadCurrentFolder()
        }
    }

    fun createFile(name: String) {
        viewModelScope.launch {
            val created = repo.createFile(File(_state.value.currentPath), name.trim())
            setMessage(if (created != null) "File created" else "Could not create file")
            reloadCurrentFolder()
        }
    }

    fun compressSelection() {
        val files = _state.value.selectionItems.map { it.file }
        if (files.isEmpty()) return
        val destDir = File(_state.value.currentPath)
        val zipName = if (files.size == 1) {
            val base = files.first().name.substringBeforeLast('.', files.first().name)
            "$base.zip"
        } else {
            "Archive.zip"
        }
        viewModelScope.launch {
            val out = repo.zipFiles(files, destDir, zipName) { progress ->
                _state.update { it.copy(operation = progress) }
            }
            _state.update { it.copy(operation = null, selected = emptySet()) }
            setMessage(if (out != null) "Created ${out.name}" else "Compression failed")
            reloadCurrentFolder()
        }
    }

    fun deleteFilesToTrash(files: List<File>) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            val moved = repo.moveToTrash(files)
            setMessage("Moved $moved item(s) to trash")
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun extractArchive(item: FileItem, destPath: String? = null) {
        viewModelScope.launch {
            val dest = File(destPath ?: _state.value.currentPath)
            val count = repo.extractZip(item.file, dest) { progress ->
                _state.update { it.copy(operation = progress) }
            }
            _state.update { it.copy(operation = null) }
            setMessage(if (count > 0) "Extracted $count file(s)" else "Nothing extracted")
            reloadCurrentFolder()
        }
    }

    fun shareSelection() {
        val files = _state.value.selectionItems.map { it.file }
        if (files.isEmpty()) return
        repo.shareFiles(files)
        clearSelection()
    }

    fun shareItem(item: FileItem) = repo.shareFiles(listOf(item.file))

    fun toggleFavorite(path: String) {
        prefs.toggleFavorite(path)
        val fav = path in prefs.favorites.value
        setMessage(if (fav) "Added to favorites" else "Removed from favorites")
    }

    // -------------------------------------------------------------- properties

    fun showProperties(item: FileItem) {
        _state.update { it.copy(propertiesItem = item, properties = null, hashValue = null) }
        viewModelScope.launch {
            val props = repo.properties(item.file)
            _state.update { it.copy(properties = props) }
        }
    }

    fun dismissProperties() = _state.update { it.copy(propertiesItem = null, properties = null, hashValue = null) }

    fun computeHash(algorithm: String = "SHA-256") {
        val item = _state.value.propertiesItem ?: return
        viewModelScope.launch {
            _state.update { it.copy(hashLoading = true) }
            val hash = repo.hash(item.file, algorithm)
            _state.update { it.copy(hashValue = hash, hashLoading = false) }
        }
    }

    // ------------------------------------------------------------------ trash

    fun loadTrash() {
        viewModelScope.launch {
            _state.update { it.copy(trashLoading = true) }
            val items = repo.listTrash()
            _state.update { it.copy(trashItems = items, trashLoading = false) }
        }
    }

    fun restoreTrash(items: List<TrashItem>) {
        viewModelScope.launch {
            _state.update { it.copy(operation = OperationProgress("Restoring…", 0, items.size)) }
            val restored = repo.restoreFromTrash(items)
            _state.update { it.copy(operation = null) }
            setMessage("Restored $restored item(s)")
            loadTrash()
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun deleteTrashPermanently(items: List<TrashItem>) {
        viewModelScope.launch {
            val deleted = repo.deletePermanently(items)
            setMessage("Deleted $deleted item(s) permanently")
            loadTrash()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val count = repo.emptyTrash()
            setMessage(if (count > 0) "Trash emptied ($count item(s))" else "Trash is already empty")
            loadTrash()
        }
    }

    // --------------------------------------------------------------- categories

    fun openCategory(category: FileCategory) {
        _state.update { it.copy(currentCategory = category, categoryLoading = true, categoryItems = emptyList()) }
        viewModelScope.launch {
            val items = repo.categoryItems(category)
            _state.update { it.copy(categoryItems = items, categoryLoading = false) }
        }
    }

    fun refreshCategory() {
        _state.value.currentCategory?.let { openCategory(it) }
    }

    // ------------------------------------------------------------------ search

    fun onSearchQueryChange(query: String) {
        _state.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { it.copy(searchResults = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _state.update { it.copy(searching = true) }
            val results = repo.search(query, showHidden.value)
            _state.update { it.copy(searchResults = results, searching = false) }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _state.update { it.copy(searchQuery = "", searchResults = emptyList(), searching = false) }
    }

    // ----------------------------------------------------------------- settings

    fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)
    fun setDynamicColor(enabled: Boolean) = prefs.setDynamicColor(enabled)
    fun setViewMode(mode: ViewMode) = prefs.setViewMode(mode)
    fun setSortMode(mode: SortMode) = prefs.setSortMode(mode)
    fun setShowHidden(show: Boolean) = prefs.setShowHidden(show)
    fun setOnboardingDone() = prefs.setOnboardingDone(true)
    fun setLimitedMode(limited: Boolean) = prefs.setLimitedMode(limited)
    fun clearFavorites() = prefs.clearFavorites()
}
