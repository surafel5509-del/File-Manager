package com.xfile.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xfile.app.data.AppInfoItem
import com.xfile.app.data.AppPreferences
import com.xfile.app.data.AudioMeta
import com.xfile.app.data.Clipboard
import com.xfile.app.data.ClipboardOp
import com.xfile.app.data.DuplicateGroup
import com.xfile.app.data.FileCategory
import com.xfile.app.data.FileItem
import com.xfile.app.data.FileKind
import com.xfile.app.data.FileProperties
import com.xfile.app.data.FileRepository
import com.xfile.app.data.OperationProgress
import com.xfile.app.data.PendingUndo
import com.xfile.app.data.SortMode
import com.xfile.app.data.StorageVolumeInfo
import com.xfile.app.data.ThemeMode
import com.xfile.app.data.TrashItem
import com.xfile.app.data.ViewMode
import com.xfile.app.data.ZipEntryInfo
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
    val propertiesExif: Map<String, String>? = null,
    val propertiesAudio: AudioMeta? = null,
    val hashValue: String? = null,
    val hashLoading: Boolean = false,
    val pendingUndo: PendingUndo? = null,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val duplicatesLoading: Boolean = false,
    val duplicatesScanned: Boolean = false,
    val installedApps: List<AppInfoItem> = emptyList(),
    val appsLoading: Boolean = false,
    val zipFileItem: FileItem? = null,
    val zipEntries: List<ZipEntryInfo> = emptyList(),
    val zipLoading: Boolean = false,
    val largestFolders: List<FileItem> = emptyList(),
    val largestFoldersLoading: Boolean = false,
    val vaultUnlocked: Boolean = false,
    val vaultItems: List<FileItem> = emptyList(),
    val vaultLoading: Boolean = false,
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
    val groupByDate: StateFlow<Boolean> = prefs.groupByDate
    val vaultPinHash: StateFlow<String?> = prefs.vaultPinHash
    val safFolders: StateFlow<Set<String>> = prefs.safFolders

    private val _state = MutableStateFlow(FileUiState())
    val state: StateFlow<FileUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var operationJob: Job? = null
    private var undoTokenCounter = 0

    fun cancelOperation() {
        operationJob?.cancel()
        operationJob = null
        _state.update { it.copy(operation = null, duplicatesLoading = false) }
        setMessage("Operation cancelled")
    }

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
    fun showMessage(msg: String) = setMessage(msg)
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
        operationJob = viewModelScope.launch {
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
        operationJob = viewModelScope.launch {
            _state.update { it.copy(operation = OperationProgress("Moving to trash…", 0, files.size)) }
            val trashed = repo.moveToTrash(files)
            _state.update { it.copy(operation = null, selected = emptySet()) }
            if (trashed.isNotEmpty()) {
                undoTokenCounter++
                _state.update { it.copy(pendingUndo = PendingUndo(trashed, undoTokenCounter)) }
            }
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun undoLastTrash() {
        val pending = _state.value.pendingUndo ?: return
        viewModelScope.launch {
            repo.restoreFromTrash(pending.items)
            _state.update { it.copy(pendingUndo = null) }
            setMessage("Restored ${pending.items.size} item(s)")
            reloadCurrentFolder()
            loadRecentsInternal()
            loadVaultItems()
        }
    }

    fun clearPendingUndo() = _state.update { it.copy(pendingUndo = null) }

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
        operationJob = viewModelScope.launch {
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
            val trashed = repo.moveToTrash(files)
            if (trashed.isNotEmpty()) {
                undoTokenCounter++
                _state.update { it.copy(pendingUndo = PendingUndo(trashed, undoTokenCounter)) }
            }
            reloadCurrentFolder()
            loadRecentsInternal()
            loadVaultItems()
        }
    }

    fun extractArchive(item: FileItem, destPath: String? = null) {
        operationJob = viewModelScope.launch {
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
        _state.update {
            it.copy(
                propertiesItem = item,
                properties = null,
                propertiesExif = null,
                propertiesAudio = null,
                hashValue = null,
            )
        }
        viewModelScope.launch {
            val props = repo.properties(item.file)
            _state.update { it.copy(properties = props) }
        }
        when (item.kind) {
            FileKind.IMAGE -> viewModelScope.launch {
                val exif = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repo.imageExif(item.file) }
                _state.update { it.copy(propertiesExif = exif) }
            }
            FileKind.AUDIO -> viewModelScope.launch {
                val meta = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repo.audioMetadata(item.file) }
                _state.update { it.copy(propertiesAudio = meta) }
            }
            else -> Unit
        }
    }

    fun dismissProperties() = _state.update {
        it.copy(propertiesItem = null, properties = null, propertiesExif = null, propertiesAudio = null, hashValue = null)
    }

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
    fun setGroupByDate(enabled: Boolean) = prefs.setGroupByDate(enabled)

    // ---------------------------------------------------------------- SAF folders

    fun addSafFolder(path: String) {
        prefs.addSafFolder(path)
        setMessage("Folder added to quick access")
    }

    fun removeSafFolder(path: String) {
        prefs.removeSafFolder(path)
        setMessage("Folder removed")
    }

    // ---------------------------------------------------------------------- vault

    private fun hashPin(pin: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(("xfile-vault:$pin").toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun setupVaultPin(pin: String) {
        prefs.setVaultPinHash(hashPin(pin))
        repo.ensureVault()
        _state.update { it.copy(vaultUnlocked = true) }
        loadVaultItems()
        setMessage("Private vault created")
    }

    fun unlockVault(pin: String): Boolean {
        val stored = prefs.vaultPinHash.value
        return if (stored != null && stored == hashPin(pin)) {
            repo.ensureVault()
            _state.update { it.copy(vaultUnlocked = true) }
            loadVaultItems()
            true
        } else {
            false
        }
    }

    fun changeVaultPin(newPin: String) {
        prefs.setVaultPinHash(hashPin(newPin))
        setMessage("Vault PIN changed")
    }

    fun lockVault() {
        _state.update { it.copy(vaultUnlocked = false, vaultItems = emptyList()) }
    }

    fun loadVaultItems() {
        if (!_state.value.vaultUnlocked) return
        viewModelScope.launch {
            _state.update { it.copy(vaultLoading = true) }
            val items = repo.vaultItems()
            _state.update { it.copy(vaultItems = items, vaultLoading = false) }
        }
    }

    fun moveSelectionToVault() {
        val files = _state.value.selectionItems.map { it.file }
        if (files.isEmpty()) return
        viewModelScope.launch {
            val moved = repo.moveToVault(files)
            _state.update { it.copy(selected = emptySet()) }
            setMessage("Moved $moved item(s) into the private vault")
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    fun moveVaultItemsOut(items: List<FileItem>) {
        if (items.isEmpty()) return
        val dest = File(repo.primaryRoot(), "Download")
        viewModelScope.launch {
            _state.update { it.copy(operation = OperationProgress("Moving out of vault…", 0, items.size)) }
            val moved = repo.moveOutOfVault(items.map { it.file }, dest)
            _state.update { it.copy(operation = null) }
            setMessage("Moved $moved item(s) to Download")
            loadVaultItems()
            loadRecentsInternal()
        }
    }

    fun removeVaultCompletely() {
        viewModelScope.launch {
            repo.deleteVaultDir()
            prefs.setVaultPinHash(null)
            _state.update { it.copy(vaultUnlocked = false, vaultItems = emptyList()) }
            setMessage("Vault deleted")
        }
    }

    // ----------------------------------------------------------- duplicate finder

    fun loadDuplicates() {
        operationJob = viewModelScope.launch {
            _state.update { it.copy(duplicatesLoading = true, duplicateGroups = emptyList()) }
            val groups = repo.findDuplicates { progress ->
                _state.update { it.copy(operation = progress) }
            }
            _state.update {
                it.copy(
                    duplicateGroups = groups,
                    duplicatesLoading = false,
                    duplicatesScanned = true,
                    operation = null,
                )
            }
        }
    }

    fun deleteDuplicates(items: List<FileItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val trashed = repo.moveToTrash(items.map { it.file })
            if (trashed.isNotEmpty()) {
                undoTokenCounter++
                _state.update { it.copy(pendingUndo = PendingUndo(trashed, undoTokenCounter)) }
            }
            // Refresh groups locally (drop deleted files, drop empty groups)
            val deletedPaths = items.map { it.path }.toSet()
            _state.update { s ->
                val updated = s.duplicateGroups.mapNotNull { group ->
                    val remaining = group.items.filter { it.path !in deletedPaths }
                    if (remaining.size >= 2) group.copy(items = remaining) else null
                }
                s.copy(duplicateGroups = updated)
            }
            reloadCurrentFolder()
            loadRecentsInternal()
        }
    }

    // ---------------------------------------------------------------- apps manager

    fun loadApps() {
        if (_state.value.installedApps.isNotEmpty() || _state.value.appsLoading) return
        viewModelScope.launch {
            _state.update { it.copy(appsLoading = true) }
            val apps = repo.installedApps(includeSystem = false)
            _state.update { it.copy(installedApps = apps, appsLoading = false) }
        }
    }

    fun extractAppApk(app: AppInfoItem) {
        viewModelScope.launch {
            _state.update { it.copy(operation = OperationProgress("Extracting APK…", 0, 1, app.label)) }
            val destDir = File(repo.primaryRoot(), "Download/XFileApps")
            val out = repo.extractApk(app, destDir)
            _state.update { it.copy(operation = null) }
            setMessage(if (out != null) "Saved ${out.name} to Download/XFileApps" else "Could not extract APK")
        }
    }

    // ------------------------------------------------------------------ zip browser

    fun openZipBrowser(item: FileItem) {
        _state.update { it.copy(zipFileItem = item, zipEntries = emptyList(), zipLoading = true) }
        viewModelScope.launch {
            val entries = repo.listZipEntries(item.file)
            _state.update { it.copy(zipEntries = entries, zipLoading = false) }
        }
    }

    fun closeZipBrowser() {
        _state.update { it.copy(zipFileItem = null, zipEntries = emptyList(), zipLoading = false) }
    }

    fun extractSelectedZipEntries(names: Set<String>) {
        val item = _state.value.zipFileItem ?: return
        if (names.isEmpty()) return
        val dest = item.file.parentFile ?: File(repo.primaryRoot().absolutePath)
        operationJob = viewModelScope.launch {
            val count = repo.extractZipEntries(item.file, names, dest) { progress ->
                _state.update { it.copy(operation = progress) }
            }
            _state.update { it.copy(operation = null) }
            setMessage(if (count > 0) "Extracted $count file(s)" else "Nothing extracted")
            closeZipBrowser()
            reloadCurrentFolder()
        }
    }

    // ------------------------------------------------------------ largest folders

    fun loadLargestFolders() {
        if (_state.value.largestFolders.isNotEmpty() || _state.value.largestFoldersLoading) return
        viewModelScope.launch {
            _state.update { it.copy(largestFoldersLoading = true) }
            val folders = repo.largestFolders()
            _state.update { it.copy(largestFolders = folders, largestFoldersLoading = false) }
        }
    }
}
