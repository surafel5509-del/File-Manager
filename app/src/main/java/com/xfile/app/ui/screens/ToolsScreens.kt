package com.xfile.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xfile.app.data.FileCategory
import com.xfile.app.data.FileFormatters
import com.xfile.app.data.FileItem
import com.xfile.app.ui.components.AnimatedBar
import com.xfile.app.ui.components.ConfirmDialog
import com.xfile.app.ui.components.EmptyState
import com.xfile.app.ui.components.FileListRow
import com.xfile.app.ui.components.FileThumbnail
import com.xfile.app.ui.components.SectionHeader
import com.xfile.app.viewmodel.FileViewModel

// ---------------------------------------------------------------------- Trash

@Composable
fun TrashScreen(vm: FileViewModel) {
    val state by vm.state.collectAsState()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showEmptyConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadTrash() }

    val selectedItems = state.trashItems.filter { it.trashPath in selected }
    val totalSize = state.trashItems.sumOf { it.size }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Trash", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    when {
                        state.trashItems.isEmpty() -> "Nothing deleted yet"
                        else -> "${state.trashItems.size} item(s) • ${FileFormatters.size(totalSize)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.trashItems.isNotEmpty()) {
                TextButton(onClick = { showEmptyConfirm = true }) {
                    Icon(Icons.Filled.DeleteForever, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Empty trash")
                }
            }
        }

        if (selectedItems.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${selectedItems.size} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = {
                        vm.restoreTrash(selectedItems)
                        selected = emptySet()
                    }) {
                        Icon(Icons.Filled.Restore, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore")
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Filled.DeleteForever, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete forever", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                state.trashLoading -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Opening trash…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                state.trashItems.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Delete,
                        title = "Trash is empty",
                        subtitle = "Deleted files land here first, so you can always change your mind.",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(state.trashItems, key = { it.trashPath }) { trash ->
                            val item = trash.toFileItem()
                            val isSel = trash.trashPath in selected
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                    )
                                    .clickable {
                                        selected = if (isSel) selected - trash.trashPath else selected + trash.trashPath
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FileThumbnail(item, Modifier.size(52.dp))
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(trash.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Was: ${trash.originalPath}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${FileFormatters.size(trash.size)} • deleted ${FileFormatters.dateOnly(trash.deletedAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                        )
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSel) {
                                        Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEmptyConfirm) {
        ConfirmDialog(
            title = "Empty trash?",
            message = "All ${state.trashItems.size} item(s) (${FileFormatters.size(totalSize)}) will be deleted permanently. This cannot be undone.",
            confirmLabel = "Delete everything",
            destructive = true,
            onDismiss = { showEmptyConfirm = false },
            onConfirm = {
                showEmptyConfirm = false
                selected = emptySet()
                vm.emptyTrash()
            },
        )
    }
    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete permanently?",
            message = "${selectedItems.size} item(s) will be erased forever. This cannot be undone.",
            confirmLabel = "Delete forever",
            destructive = true,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                vm.deleteTrashPermanently(selectedItems)
                selected = emptySet()
            },
        )
    }
}

// --------------------------------------------------------------------- Search

@Composable
fun SearchScreen(
    vm: FileViewModel,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
) {
    val state by vm.state.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.onSearchQueryChange(it) },
                placeholder = { Text("Search files & folders…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { vm.clearSearch() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
            )
        }

        when {
            state.searchQuery.isBlank() -> {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("Quick categories")
                    FileCategory.entries.chunked(2).forEach { rowCats ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowCats.forEach { cat ->
                                Surface(
                                    modifier = Modifier.weight(1f).clickable { onOpenCategory(cat) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    shadowElevation = 1.dp,
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(categoryIcon(cat), null, tint = categoryColor(cat), modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text(cat.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        "Tip: search works across internal storage, SD card and USB. Try \"photo\", \".pdf\" or \"invoice\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            state.searching -> {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Searching…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            state.searchResults.isEmpty() -> {
                EmptyState(
                    icon = Icons.Filled.SearchOff,
                    title = "No results for \"${state.searchQuery}\"",
                    subtitle = "Check the spelling, or try a shorter keyword.",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Text(
                    "${state.searchResults.size} result(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(state.searchResults, key = { it.path }) { item ->
                        FileListRow(
                            item = item,
                            selected = false,
                            selectionMode = false,
                            isFavorite = item.path in favorites,
                            onClick = {
                                if (item.isDirectory) onOpenFolder(item.path) else onOpenFile(item)
                            },
                            onLongClick = { vm.toggleFavorite(item.path) },
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Analyzer

@Composable
fun AnalyzerScreen(
    vm: FileViewModel,
    onBack: () -> Unit,
    onOpenFile: (FileItem) -> Unit,
) {
    val state by vm.state.collectAsState()

    LaunchedEffect(Unit) { vm.loadLargest(); vm.loadCategorySizes(); vm.loadLargestFolders() }

    val totalCategorized = state.categorySizes.values.sum().coerceAtLeast(1L)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("Storage analyzer", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Find what's eating your space", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.Analytics, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // Volumes
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Volumes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        state.volumes.forEach { vol ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(vol.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    "${FileFormatters.size(vol.usedBytes)} / ${FileFormatters.size(vol.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            AnimatedBar(vol.usedFraction, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(14.dp))
                        }
                    }
                }
            }

            // Category breakdown
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                    Column(Modifier.padding(18.dp)) {
                        Text("By category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        FileCategory.entries
                            .sortedByDescending { state.categorySizes[it] ?: 0L }
                            .forEach { cat ->
                                val size = state.categorySizes[cat] ?: 0L
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(categoryIcon(cat), null, tint = categoryColor(cat), modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(cat.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(FileFormatters.size(size), style = MaterialTheme.typography.labelLarge)
                                }
                                Spacer(Modifier.height(6.dp))
                                AnimatedBar(size.toFloat() / totalCategorized.toFloat(), categoryColor(cat))
                                Spacer(Modifier.height(12.dp))
                            }
                    }
                }
            }

            // Largest folders
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Largest folders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (state.largestFoldersLoading) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (!state.largestFoldersLoading && state.largestFolders.isEmpty()) {
                            Text(
                                "No folder sizes yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val maxFolderSize = state.largestFolders.firstOrNull()?.size?.coerceAtLeast(1L) ?: 1L
                            state.largestFolders.take(10).forEach { folder ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { onOpenFile(folder) }.padding(vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FileThumbnail(folder, Modifier.size(44.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(folder.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(5.dp))
                                        AnimatedBar(
                                            fraction = folder.size.toFloat() / maxFolderSize.toFloat(),
                                            color = MaterialTheme.colorScheme.tertiary,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(FileFormatters.size(folder.size), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Largest files
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Largest files", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (state.largestLoading) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                }
            }
            if (!state.largestLoading && state.largest.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Inbox,
                        title = "Nothing to analyse yet",
                        subtitle = "No sizable files were found on internal storage.",
                    )
                }
            } else {
                items(state.largest, key = { it.path }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenFile(item) },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            FileThumbnail(item, Modifier.size(52.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.path,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                FileFormatters.size(item.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(24.dp).navigationBarsPadding())
            }
        }
    }
}
