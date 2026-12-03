package com.novafilemanager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.novafilemanager.R
import com.novafilemanager.model.FileItem
import com.novafilemanager.model.FileSizeFormatter
import com.novafilemanager.model.FileType
import com.novafilemanager.model.SortBy
import com.novafilemanager.model.ViewMode
import com.novafilemanager.ui.NovaTheme
import com.novafilemanager.viewmodel.FileViewModel
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Copy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Videocamera
import androidx.compose.material.icons.filled.Zip
import androidx.compose.material.icons.default.Audiotrack
import androidx.compose.material.icons.default.Image

@Composable
fun BrowserScreen(
    viewModel: FileViewModel,
    navController: androidx.navigation.NavHostController,
    path: String?,
    title: String
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    val currentPath by rememberUpdatedState(path)
    val currentTitle by rememberUpdatedState(title)

    NovaTheme {
        androidx.compose.material3.Scaffold(
            topBar = {
                if (uiState.selectionMode) {
                    SelectionTopAppBar(
                        selectedCount = uiState.selectedPaths.size,
                        onCancel = { viewModel.setSelectionMode(false) },
                        onDelete = { viewModel.deleteSelected() },
                        onCopy = { viewModel.copySelected() },
                        onMove = { showMoveDialog(viewModel) },
                        onSelectAll = { viewModel.toggleSelectAll() },
                        onBack = { navController.popBackStack() }
                    )
                } else {
                    BrowserTopAppBar(
                        title = currentTitle,
                        onViewToggle = { viewModel.setViewMode(if (uiState.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID) },
                        onSearch = { navController.navigate("search") },
                        onBack = { navController.popBackStack() }
                    )
                }
            },
            floatingActionButton = if (!uiState.selectionMode) {
                FloatingActionButton(
                    onClick = { showNewFolderDialog(viewModel) },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(
                        imageVector = Add,
                        contentDescription = "Add"
                    )
                }
            } else null,
            content = { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    if (uiState.viewMode == ViewMode.GRID) {
                        LazyVerticalGrid(
                            modifier = Modifier.fillMaxSize(),
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            items(
                                items = uiState.files,
                                key = { it.path }
                            ) { item ->
                                FileGridItem(
                                    item = item,
                                    isSelected = uiState.selectedPaths.contains(item.path),
                                    onClick = { handleItemClick(navController, viewModel, item) },
                                    onLongClick = { viewModel.toggleSelection(item.path) },
                                    onToggle = { viewModel.toggleSelection(item.path) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            state = listState,
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            items(
                                items = uiState.files,
                                key = { it.path }
                            ) { item ->
                                FileListItem(
                                    item = item,
                                    isSelected = uiState.selectedPaths.contains(item.path),
                                    onClick = { handleItemClick(navController, viewModel, item) },
                                    onLongClick = { viewModel.toggleSelection(item.path) },
                                    onToggle = { viewModel.toggleSelection(item.path) }
                                )
                            }
                        }
                    }

                    if (uiState.files.isEmpty() && !uiState.isLoading) {
                        EmptyState(
                            text = stringResource(R.string.empty_folder),
                            subtitle = stringResource(R.string.tap_to_add)
                        )
                    }

                    if (uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }

                    uiState.error?.let { error ->
                        ErrorBanner(message = error)
                    }
                }
            }
        )
    }
}

private fun handleItemClick(
    navController: androidx.navigation.NavHostController,
    viewModel: FileViewModel,
    item: FileItem
) {
    if (viewModel.uiState.value.selectionMode) {
        viewModel.toggleSelection(item.path)
    } else if (item.isDirectory) {
        navController.navigate("browser/${item.path}") {
            androidx.navigation.compose.popUpTo("home") { inclusive = true }
        }
    } else {
        navController.navigate("details/${item.path}") {
            androidx.navigation.compose.popUpTo("home") { inclusive = true }
        }
    }
}

// -----------------------------------------------------------------------
// Top app bars
// -----------------------------------------------------------------------

@Composable
private fun BrowserTopAppBar(
    title: String,
    onViewToggle: () -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit
) {
    TopAppBar(
        title = { Text(text = title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(imageVector = ArrowBack, contentDescription = "Back")
            }
        },
        actions = {
            IconButton(onClick = onViewToggle) {
                Icon(imageVector = GridView, contentDescription = "View")
            }
            IconButton(onClick = onSearch) {
                Icon(imageVector = Search, contentDescription = "Search")
            }
            IconButton(onClick = { /* sort */ }) {
                Icon(imageVector = Sort, contentDescription = "Sort")
            }
        },
        colors = TopAppBarDefaults.smallTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = 4.dp
    )
}

@Composable
private fun SelectionTopAppBar(
    selectedCount: Int,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onSelectAll: () -> Unit,
    onBack: () -> Unit
) {
    TopAppBar(
        title = { Text(text = "$selectedCount selected") },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(imageVector = ArrowBack, contentDescription = "Cancel")
            }
        },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(imageVector = DoneAll, contentDescription = "Select all")
            }
            IconButton(onClick = onCopy) {
                Icon(imageVector = Copy, contentDescription = "Copy")
            }
            IconButton(onClick = onMove) {
                Icon(imageVector = ContentPaste, contentDescription = "Move")
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = Delete, contentDescription = "Delete")
            }
        },
        colors = TopAppBarDefaults.smallTopAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ),
        elevation = 4.dp
    )
}

// -----------------------------------------------------------------------
// File items
// -----------------------------------------------------------------------

@Composable
private fun FileGridItem(
    item: FileItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val selectionColor = MaterialTheme.colorScheme.primaryContainer
    val checkColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clickable { onClick() }
            .onLongClick { onLongClick(); true }
            .background(
                if (isSelected) selectionColor else surfaceColor,
                shape = MaterialShape.corner(12.dp)
            )
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isSelected) {
            Checkbox(
                checked = true,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(checkColor = checkColor, uncheckedColor = Color.Transparent),
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(typeColor(item.fileType).copy(alpha = 0.1f), shape = MaterialShape.circle)
                .align(Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = typeIcon(item.fileType),
                contentDescription = item.name,
                tint = typeColor(item.fileType),
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = androidx.compose.foundation.layout.Overflow.Ellipsis,
            textAlign = androidx.compose.ui.text.TextAlign.Center,
            modifier = Modifier.width(70.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.displaySize + (if (item.isDirectory) " \u2022 Folder" else ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun FileListItem(
    item: FileItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable { onClick() }
            .onLongClick { onLongClick(); true }
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                shape = MaterialShape.corner(8.dp)
            )
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelected) {
            Checkbox(
                checked = true,
                onCheckedChange = { onToggle() },
                colors = CheckboxDefaults.colors(
                    checkColor = MaterialTheme.colorScheme.primary,
                    uncheckedColor = Color.Transparent
                )
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(typeColor(item.fileType).copy(alpha = 0.1f), shape = MaterialShape.circle)
        ) {
            Icon(
                imageVector = typeIcon(item.fileType),
                contentDescription = item.name,
                tint = typeColor(item.fileType),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.foundation.layout.Overflow.Ellipsis
            )
            Text(
                text = item.displayDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = item.displaySize,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun typeColor(type: FileType): Color = when (type) {
    FileType.FOLDER -> Color(0xFF6366F1)
    FileType.IMAGE -> Color(0xFF10B981)
    FileType.VIDEO -> Color(0xFFEF4444)
    FileType.AUDIO -> Color(0xFFA855F7)
    FileType.DOCUMENT -> Color(0xFF3B82F6)
    FileType.APK -> Color(0xFFF59E0B)
    FileType.ARCHIVE -> Color(0xFF8B5CF6)
    FileType.OTHER -> Color(0xFF94A3B8)
}

private fun typeIcon(type: FileType): androidx.compose.ui.graphics.vector.ImageVector = when (type) {
    FileType.FOLDER -> Folder
    FileType.IMAGE -> Image
    FileType.VIDEO -> Videocamera
    FileType.AUDIO -> Audiotrack
    FileType.DOCUMENT -> Description
    FileType.APK -> androidx.compose.material.icons.filled.Package
    FileType.ARCHIVE -> Zip
    FileType.OTHER -> Description
}

// -----------------------------------------------------------------------
// Dialogs / helpers
// -----------------------------------------------------------------------

@Composable
private fun showNewFolderDialog(viewModel: FileViewModel) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text = stringResource(R.string.action_new_folder)) },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(text = stringResource(R.string.hint_folder_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    viewModel.newFolder(name)
                }
            }) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = {}) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun showMoveDialog(viewModel: FileViewModel) {
    var destination by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text = stringResource(R.string.action_move)) },
        text = {
            TextField(
                value = destination,
                onValueChange = { destination = it },
                label = { Text(text = "Destination path") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (destination.isNotBlank()) {
                    viewModel.moveSelected(destination)
                }
            }) {
                Text(text = stringResource(R.string.action_move))
            }
        },
        dismissButton = {
            TextButton(onClick = {}) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun EmptyState(text: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            textAlign = androidx.compose.ui.text.TextAlign.Center
        )
    }
}
