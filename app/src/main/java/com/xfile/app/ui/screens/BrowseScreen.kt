package com.xfile.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xfile.app.data.FileItem
import com.xfile.app.data.ViewMode
import com.xfile.app.ui.components.ConfirmDialog
import com.xfile.app.ui.components.EmptyState
import com.xfile.app.ui.components.FileGridCard
import com.xfile.app.ui.components.FileListRow
import com.xfile.app.ui.components.NameInputDialog
import com.xfile.app.ui.components.OperationIndicator
import com.xfile.app.ui.components.PropertiesDialog
import com.xfile.app.ui.components.SortDialog
import com.xfile.app.viewmodel.FileViewModel
import java.io.File

@Composable
fun BrowseScreen(
    vm: FileViewModel,
    onOpenFile: (FileItem) -> Unit,
    onSearchClick: () -> Unit,
) {
    val state by vm.state.collectAsState()
    val viewMode by vm.viewMode.collectAsState()
    val sortMode by vm.sortMode.collectAsState()
    val showHidden by vm.showHidden.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val groupByDate by vm.groupByDate.collectAsState()
    val context = LocalContext.current

    var showNewFolder by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showOverflow by remember { mutableStateOf(false) }
    var showSelectionMore by remember { mutableStateOf(false) }
    var showFabMenu by remember { mutableStateOf(false) }

    val selectionMode = state.inSelectionMode
    val selectedItems = state.selectionItems
    val singleSelected = selectedItems.singleOrNull()
    val folderName = remember(state.currentPath) {
        File(state.currentPath).name.ifBlank { "Internal storage" }
    }

    fun handleItemClick(item: FileItem) {
        if (selectionMode) {
            vm.toggleSelect(item.path)
        } else if (item.isDirectory) {
            vm.openFolder(item.path)
        } else {
            onOpenFile(item)
        }
    }

    fun handleItemLongClick(item: FileItem) {
        if (!selectionMode) vm.setSelection(setOf(item.path))
        else vm.toggleSelect(item.path)
    }

    Column(Modifier.fillMaxSize()) {
        // ------------------------------------------------------------ top bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
            Column(Modifier.statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectionMode) {
                        IconButton(onClick = { vm.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel selection")
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${state.selected.size} selected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val selSize = state.selectionItems.filter { !it.isDirectory }.sumOf { it.size }
                            if (selSize > 0) {
                                Text(
                                    com.xfile.app.data.FileFormatters.size(selSize),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = { vm.selectAll() }) {
                            Icon(Icons.Filled.DoneAll, contentDescription = "Select all")
                        }
                    } else {
                        if (state.folderStack.size > 1) {
                            IconButton(onClick = { vm.goBack() }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(
                                folderName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (state.loading) "Loading…" else "${state.items.size} item(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onSearchClick) {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = {
                            vm.setViewMode(if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
                        }) {
                            Icon(
                                if (viewMode == ViewMode.LIST) Icons.Filled.GridView else Icons.Filled.ViewList,
                                contentDescription = "Toggle view",
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflow = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                            }
                            DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                                DropdownMenuItem(
                                    text = { Text("New folder") },
                                    leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                                    onClick = { showOverflow = false; showNewFolder = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("New file") },
                                    leadingIcon = { Icon(Icons.Filled.NoteAdd, null) },
                                    onClick = { showOverflow = false; showNewFile = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Paste") },
                                    leadingIcon = { Icon(Icons.Filled.ContentPaste, null) },
                                    enabled = state.canPaste,
                                    onClick = { showOverflow = false; vm.paste() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Select all") },
                                    leadingIcon = { Icon(Icons.Filled.DoneAll, null) },
                                    onClick = { showOverflow = false; vm.selectAll() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Sort by: ${sortMode.label}") },
                                    leadingIcon = { Icon(Icons.Filled.Sort, null) },
                                    onClick = { showOverflow = false; showSort = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(if (showHidden) "Hide hidden files" else "Show hidden files") },
                                    leadingIcon = {
                                        Icon(if (showHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null)
                                    },
                                    trailingIcon = if (showHidden) {
                                        { Icon(Icons.Filled.Check, null) }
                                    } else null,
                                    onClick = { showOverflow = false; vm.setShowHidden(!showHidden) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Group by date") },
                                    leadingIcon = { Icon(Icons.Filled.Sort, null) },
                                    trailingIcon = if (groupByDate) {
                                        { Icon(Icons.Filled.Check, null) }
                                    } else null,
                                    onClick = {
                                        showOverflow = false
                                        vm.setGroupByDate(!groupByDate)
                                        if (!groupByDate) vm.setViewMode(ViewMode.LIST)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh") },
                                    leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                                    onClick = { showOverflow = false; vm.refreshAll() },
                                )
                            }
                        }
                    }
                }

                // -------------------------------------------------- breadcrumbs
                if (!selectionMode) {
                    BreadcrumbBar(
                        currentPath = state.currentPath,
                        onNavigate = { vm.openFolder(it) },
                    )
                }
            }
        }

        // ------------------------------------------------------- clipboard bar
        AnimatedVisibility(
            visible = state.clipboard != null && !selectionMode,
            enter = slideInVertically(),
            exit = slideOutVertically(),
        ) {
            val clip = state.clipboard
            if (clip != null) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.ContentPaste, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${clip.paths.size} item(s) ${clip.op.name.lowercase()} — ready to paste",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = { vm.paste() }) { Text("Paste") }
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { vm.clearClipboard() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear clipboard", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------------- content
        Box(Modifier.weight(1f)) {
            when {
                state.loading -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text("Loading files…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                state.items.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.FolderOpen,
                        title = "This folder is empty",
                        subtitle = if (showHidden) "Nothing here yet. Create a folder or file to get started."
                        else "Nothing here. Hidden files are turned off in Settings.",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Button(onClick = { showNewFolder = true }) {
                            Icon(Icons.Filled.CreateNewFolder, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("New folder")
                        }
                    }
                }
                viewMode == ViewMode.GRID -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.items, key = { it.path }) { item ->
                            FileGridCard(
                                item = item,
                                selected = item.path in state.selected,
                                selectionMode = selectionMode,
                                isFavorite = item.path in favorites,
                                onClick = { handleItemClick(item) },
                                onLongClick = { handleItemLongClick(item) },
                            )
                        }
                    }
                }
                else -> {
                    val dateSections = remember(state.items, groupByDate) {
                        val order = listOf("Today", "Yesterday", "This week", "This month", "Older")
                        val grouped = state.items.groupBy { dateGroupLabel(it.modified) }
                        order.mapNotNull { label -> grouped[label]?.let { label to it } }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (groupByDate) {
                            val sections = dateSections
                            sections.forEach { (label, sectionItems) ->
                                item(key = "header-$label") {
                                    Text(
                                        label.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    )
                                }
                                items(sectionItems, key = { it.path }) { item ->
                                    FileListRow(
                                        item = item,
                                        selected = item.path in state.selected,
                                        selectionMode = selectionMode,
                                        isFavorite = item.path in favorites,
                                        onClick = { handleItemClick(item) },
                                        onLongClick = { handleItemLongClick(item) },
                                    )
                                }
                            }
                        } else {
                            items(state.items, key = { it.path }) { item ->
                                FileListRow(
                                    item = item,
                                    selected = item.path in state.selected,
                                    selectionMode = selectionMode,
                                    isFavorite = item.path in favorites,
                                    onClick = { handleItemClick(item) },
                                    onLongClick = { handleItemLongClick(item) },
                                )
                            }
                        }
                    }
                }
            }

            // FAB — create new
            if (!selectionMode && !state.loading) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(18.dp),
                ) {
                    DropdownMenu(expanded = showFabMenu, onDismissRequest = { showFabMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("New folder") },
                            leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                            onClick = { showFabMenu = false; showNewFolder = true },
                        )
                        DropdownMenuItem(
                            text = { Text("New file") },
                            leadingIcon = { Icon(Icons.Filled.NoteAdd, null) },
                            onClick = { showFabMenu = false; showNewFile = true },
                        )
                        DropdownMenuItem(
                            text = { Text("Paste here") },
                            leadingIcon = { Icon(Icons.Filled.ContentPaste, null) },
                            enabled = state.canPaste,
                            onClick = { showFabMenu = false; vm.paste() },
                        )
                    }
                    ExtendedFloatingActionButton(
                        onClick = { showFabMenu = true },
                        icon = { Icon(Icons.Filled.CreateNewFolder, null) },
                        text = { Text("New") },
                    )
                }
            }

            // Operation progress overlay
            state.operation?.let { op ->
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 84.dp),
                ) {
                    OperationIndicator(op.title, op.fraction, op.currentFile, onCancel = { vm.cancelOperation() })
                }
            }
        }

        // ------------------------------------------------------- selection bar
        AnimatedVisibility(
            visible = selectionMode,
            enter = slideInVertically(),
            exit = slideOutVertically(),
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectionAction(Icons.Filled.ContentCopy, "Copy") { vm.copySelection() }
                    SelectionAction(Icons.Filled.ContentCut, "Cut") { vm.cutSelection() }
                    SelectionAction(Icons.Filled.Share, "Share") { vm.shareSelection() }
                    SelectionAction(Icons.Filled.FolderZip, "Zip") { vm.compressSelection() }
                    SelectionAction(
                        Icons.Filled.Delete, "Delete", destructive = true,
                    ) { showDelete = true }
                    Box {
                        SelectionAction(Icons.Filled.MoreVert, "More") { showSelectionMore = true }
                        DropdownMenu(expanded = showSelectionMore, onDismissRequest = { showSelectionMore = false }) {
                            if (singleSelected != null) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(Icons.Filled.Edit, null) },
                                    onClick = { showSelectionMore = false; showRename = true },
                                )
                                DropdownMenuItem(
                                    text = { Text("Properties") },
                                    leadingIcon = { Icon(Icons.Filled.Info, null) },
                                    onClick = { showSelectionMore = false; vm.showProperties(singleSelected) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy path") },
                                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                    onClick = {
                                        showSelectionMore = false
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("path", singleSelected.path))
                                        vm.showMessage("Path copied")
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Move to private vault") },
                                leadingIcon = { Icon(Icons.Filled.Lock, null) },
                                onClick = { showSelectionMore = false; vm.moveSelectionToVault() },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (singleSelected != null && singleSelected.path in favorites) "Remove favorite"
                                        else "Add to favorites"
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (singleSelected != null && singleSelected.path in favorites) Icons.Filled.StarBorder
                                        else Icons.Filled.Star,
                                        null,
                                    )
                                },
                                enabled = singleSelected != null,
                                onClick = {
                                    showSelectionMore = false
                                    singleSelected?.let { vm.toggleFavorite(it.path) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ dialogs
    if (showNewFolder) {
        NameInputDialog(
            title = "New folder",
            confirmLabel = "Create folder",
            onDismiss = { showNewFolder = false },
            onConfirm = { name ->
                vm.createFolder(name)
                showNewFolder = false
            },
        )
    }
    if (showNewFile) {
        NameInputDialog(
            title = "New file",
            confirmLabel = "Create file",
            helperText = "Example: notes.txt, list.md, data.json",
            onDismiss = { showNewFile = false },
            onConfirm = { name ->
                vm.createFile(name)
                showNewFile = false
            },
        )
    }
    if (showRename && singleSelected != null) {
        NameInputDialog(
            title = "Rename",
            initial = singleSelected.name,
            confirmLabel = "Rename",
            helperText = if (singleSelected.isDirectory) "Give this folder a new name."
            else "Tip: keep the extension (.${singleSelected.extension}) so the file still opens correctly.",
            onDismiss = { showRename = false },
            onConfirm = { name ->
                vm.renameItem(singleSelected, name)
                showRename = false
            },
        )
    }
    if (showDelete) {
        val count = selectedItems.size
        ConfirmDialog(
            title = "Move to trash?",
            message = if (count == 1) {
                "\"${selectedItems.firstOrNull()?.name}\" will move to the XFile trash. You can restore it later."
            } else {
                "$count items will move to the XFile trash. You can restore them later."
            },
            confirmLabel = "Move to trash",
            destructive = true,
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                vm.deleteSelectionToTrash()
            },
        )
    }
    if (showSort) {
        SortDialog(
            current = sortMode,
            onDismiss = { showSort = false },
            onSelect = { mode ->
                vm.setSortMode(mode)
                showSort = false
            },
        )
    }
    state.propertiesItem?.let { propItem ->
        PropertiesDialog(
            item = propItem,
            properties = state.properties,
            isFavorite = propItem.path in favorites,
            hashValue = state.hashValue,
            hashLoading = state.hashLoading,
            onComputeHash = { algo -> vm.computeHash(algo) },
            onToggleFavorite = { vm.toggleFavorite(propItem.path) },
            onDismiss = { vm.dismissProperties() },
            exif = state.propertiesExif,
            audio = state.propertiesAudio,
        )
    }
}

@Composable
private fun BreadcrumbBar(currentPath: String, onNavigate: (String) -> Unit) {
    val segments = remember(currentPath) {
        val parts = currentPath.split(File.separator).filter { it.isNotEmpty() }
        val list = mutableListOf<String>()
        var acc = ""
        parts.forEach { part ->
            acc += "/$part"
            list.add(acc)
        }
        list
    }
    if (segments.isEmpty()) return
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEachIndexed { index, segPath ->
            val isLast = index == segments.lastIndex
            val label = File(segPath).name.ifBlank { segPath }
            if (isLast) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .clickable { onNavigate(segPath) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!isLast) {
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun dateGroupLabel(timeMillis: Long): String {
    if (timeMillis <= 0) return "Older"
    val cal = java.util.Calendar.getInstance()
    fun startOfDay(c: java.util.Calendar): Long {
        val copy = c.clone() as java.util.Calendar
        copy.set(java.util.Calendar.HOUR_OF_DAY, 0)
        copy.set(java.util.Calendar.MINUTE, 0)
        copy.set(java.util.Calendar.SECOND, 0)
        copy.set(java.util.Calendar.MILLISECOND, 0)
        return copy.timeInMillis
    }
    val todayStart = startOfDay(cal)
    val dayMs = 24L * 60 * 60 * 1000
    return when {
        timeMillis >= todayStart -> "Today"
        timeMillis >= todayStart - dayMs -> "Yesterday"
        timeMillis >= todayStart - 7 * dayMs -> "This week"
        timeMillis >= todayStart - 30 * dayMs -> "This month"
        else -> "Older"
    }
}

@Composable
private fun SelectionAction(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}
