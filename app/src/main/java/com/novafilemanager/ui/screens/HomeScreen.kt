package com.novafilemanager.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.novafilemanager.model.StorageInfo
import com.novafilemanager.ui.NovaTheme
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocamera
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Package
import androidx.compose.material.icons.default.Archive as MaterialArchive

@Composable
fun HomeScreen(viewModel: com.novafilemanager.viewmodel.FileViewModel, navController: androidx.navigation.NavHostController) {
    val uiState by viewModel.uiState.collectAsState()
    NovaTheme {
        androidx.compose.material3.Scaffold(
            topBar = {
                androidx.compose.material3.TopAppBar(
                    title = { Text(text = stringResource(R.string.home_title)) },
                    colors = androidx.compose.material3.TopAppBarDefaults.smallTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = 4.dp
                )
            },
            floatingActionButton = {
                androidx.compose.material3.FloatingActionButton(
                    onClick = { showNewFolderDialog(navController, viewModel) },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.filled.Add,
                        contentDescription = "Add"
                    )
                }
            },
            content = { padding ->
                LazyColumn(
                    modifier = Modifier.padding(padding),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.home_subtitle),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    item {
                        StorageRow(storage = uiState.storage)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    item {
                        SectionTitle(text = stringResource(R.string.storage))
                    }
                    item {
                        QuickAccessGrid(
                            onItemClick = { item ->
                                navController.navigate("browser/${item.path}") {
                                    androidx.navigation.compose.popUpTo("home") { inclusive = true }
                                }
                            },
                            storage = uiState.storage
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    item {
                        SectionTitle(text = stringResource(R.string.recent_title))
                    }
                }
            }
        )
    }
}

@Composable
private fun StorageRow(storage: StorageInfo) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = 2.dp,
        shape = MaterialShape.corner(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.storage),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spaceBetween
            ) {
                Column {
                    Text(text = stringResource(R.string.total_space), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = FileSizeFormatter.formatExact(storage.totalBytes), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Column {
                    Text(text = stringResource(R.string.used_space), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = FileSizeFormatter.formatExact(storage.usedBytes), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                Column {
                    Text(text = stringResource(R.string.available_space), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = FileSizeFormatter.formatExact(storage.freeBytes), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = storage.usagePercent / 100f,
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun QuickAccessGrid(
    onItemClick: (FileItem) -> Unit,
    storage: StorageInfo
) {
    val items = listOf(
        QuickAccessItem(
            name = stringResource(R.string.internal_storage),
            icon = androidx.compose.material.icons.filled.Folder,
            color = Color(0xFF6366F1),
            path = storage.path
        ),
        QuickAccessItem(
            name = stringResource(R.string.downloads),
            icon = androidx.compose.material.icons.filled.Download,
            color = Color(0xFF3B82F6),
            path = "/storage/emulated/0/Download"
        ),
        QuickAccessItem(
            name = stringResource(R.string.images_folder),
            icon = androidx.compose.material.icons.filled.Image,
            color = Color(0xFF10B981),
            path = "/storage/emulated/0/Pictures"
        ),
        QuickAccessItem(
            name = stringResource(R.string.videos_folder),
            icon = androidx.compose.material.icons.filled.Videocamera,
            color = Color(0xFFEF4444),
            path = "/storage/emulated/0/DCIM/Camera"
        ),
        QuickAccessItem(
            name = stringResource(R.string.audio_folder),
            icon = androidx.compose.material.icons.filled.Audiotrack,
            color = Color(0xFFA855F7),
            path = "/storage/emulated/0/Music"
        ),
        QuickAccessItem(
            name = stringResource(R.string.documents_folder),
            icon = androidx.compose.material.icons.filled.Description,
            color = Color(0xFFF59E0B),
            path = "/storage/emulated/0/Documents"
        ),
        QuickAccessItem(
            name = stringResource(R.string.apk_folder),
            icon = androidx.compose.material.icons.filled.Package,
            color = Color(0xFF8B5CF6),
            path = "/storage/emulated/0/Download"
        ),
        QuickAccessItem(
            name = stringResource(R.string.zip_folder),
            icon = MaterialArchive,
            color = Color(0xFF0EA5E9),
            path = "/storage/emulated/0/Download"
        )
    )
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(items) { item ->
            QuickAccessCard(
                item = item,
                onClick = {
                    onItemClick(FileItem(name = item.name, path = item.path, isDirectory = true))
                }
            )
        }
    }
}

private data class QuickAccessItem(
    val name: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val color: Color,
    val path: String
)

@Composable
private fun QuickAccessCard(item: QuickAccessItem, onClick: () -> Unit) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clickable { onClick() },
        elevation = 2.dp,
        shape = MaterialShape.corner(16.dp),
        containerColor = surfaceColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.material3.Icon(
                imageVector = item.icon,
                contentDescription = item.name,
                tint = item.color,
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.foundation.layout.Overflow.Ellipsis
            )
        }
    }
}

@Composable
private fun showNewFolderDialog(
    navController: androidx.navigation.NavHostController,
    viewModel: com.novafilemanager.viewmodel.FileViewModel
) {
    var name by androidx.compose.runtime.mutableStateOf("")
    AlertDialog(
        onDismissRequest = {},
        title = { Text(text = stringResource(R.string.action_new_folder)) },
        text = {
            androidx.compose.material3.TextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(text = stringResource(R.string.hint_folder_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                if (name.isNotBlank()) {
                    viewModel.newFolder(name)
                }
            }) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = {}) {
                Text(text = stringResource(R.string.action_cancel))
            }
        }
    )
}
