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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xfile.app.data.FileCategory
import com.xfile.app.data.FileFormatters
import com.xfile.app.data.FileItem
import com.xfile.app.data.toFileItem
import com.xfile.app.ui.components.AnimatedBar
import com.xfile.app.ui.components.FileListRow
import com.xfile.app.ui.components.FileThumbnail
import com.xfile.app.ui.components.SectionHeader
import com.xfile.app.ui.components.StorageDonut
import com.xfile.app.ui.theme.XFileTeal
import com.xfile.app.ui.theme.XFileViolet
import com.xfile.app.viewmodel.FileViewModel
import java.io.File

@Composable
fun categoryIcon(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGES -> Icons.Filled.Image
    FileCategory.VIDEOS -> Icons.Filled.Movie
    FileCategory.AUDIO -> Icons.Filled.MusicNote
    FileCategory.DOCUMENTS -> Icons.Filled.Description
    FileCategory.DOWNLOADS -> Icons.Filled.Download
    FileCategory.APPS -> Icons.Filled.Android
    FileCategory.ARCHIVES -> Icons.Filled.FolderZip
}

@Composable
fun categoryColor(category: FileCategory): Color = when (category) {
    FileCategory.IMAGES -> Color(0xFFE94F7A)
    FileCategory.VIDEOS -> Color(0xFF9B5DE5)
    FileCategory.AUDIO -> Color(0xFF00B894)
    FileCategory.DOCUMENTS -> Color(0xFF4361EE)
    FileCategory.DOWNLOADS -> Color(0xFF00BBF9)
    FileCategory.APPS -> Color(0xFF3DDC84)
    FileCategory.ARCHIVES -> Color(0xFFB07D4F)
}

@Composable
fun HomeScreen(
    vm: FileViewModel,
    onOpenFolder: (String) -> Unit,
    onOpenFile: (FileItem) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenTrash: () -> Unit,
    onOpenAnalyzer: () -> Unit,
    onSearchClick: () -> Unit,
    onOpenVault: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onOpenApps: () -> Unit = {},
    onOpenFolderPicker: () -> Unit = {},
) {
    val state by vm.state.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val safFolders by vm.safFolders.collectAsState()

    LaunchedEffect(Unit) {
        vm.loadCategorySizes()
        vm.loadRecents()
    }

    val primaryVolume = state.volumes.firstOrNull { it.isPrimary } ?: state.volumes.firstOrNull()
    val favoriteItems = favorites.mapNotNull { path ->
        val f = File(path)
        if (f.exists()) f.toFileItem() else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // ------------------------------------------------------------ header
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .background(
                            Brush.linearGradient(listOf(XFileViolet, XFileTeal)),
                            RoundedCornerShape(14.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "X",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("XFile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "Fast. Modern. Powerful.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Filled.Search, contentDescription = "Search everywhere")
                }
            }
        }

        // ------------------------------------------------------- storage card
        if (primaryVolume != null) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenAnalyzer() },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StorageDonut(
                                usedFraction = primaryVolume.usedFraction,
                                centerTop = "${(primaryVolume.usedFraction * 100).toInt()}%",
                                centerBottom = "used",
                            )
                            Spacer(Modifier.width(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Internal storage", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "${FileFormatters.size(primaryVolume.usedBytes)} of ${FileFormatters.size(primaryVolume.totalBytes)} used",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    "${FileFormatters.size(primaryVolume.freeBytes)} free",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "Tap to analyse storage",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        state.volumes.filter { !it.isPrimary }.forEach { vol ->
                            Spacer(Modifier.height(16.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Storage, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(vol.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    "${FileFormatters.size(vol.freeBytes)} free / ${FileFormatters.size(vol.totalBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            AnimatedBar(vol.usedFraction, MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }

        // --------------------------------------------------------- categories
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(18.dp))
                SectionHeader("Categories")
                val categories = FileCategory.entries
                categories.chunked(4).forEach { rowCats ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowCats.forEach { cat ->
                            CategoryTile(
                                category = cat,
                                sizeLabel = state.categorySizes[cat]?.let { FileFormatters.size(it) },
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenCategory(cat) },
                            )
                        }
                        repeat(4 - rowCats.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        // ------------------------------------------------------------ tools
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                SectionHeader("Quick tools")
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ToolCard(
                        title = "Trash",
                        subtitle = "Recover deleted",
                        icon = Icons.Filled.Folder,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenTrash,
                    )
                    ToolCard(
                        title = "Analyzer",
                        subtitle = "Largest files",
                        icon = Icons.Filled.Analytics,
                        color = XFileViolet,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAnalyzer,
                    )
                    ToolCard(
                        title = "Downloads",
                        subtitle = "Download folder",
                        icon = Icons.Filled.Download,
                        color = Color(0xFF00BBF9),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenCategory(FileCategory.DOWNLOADS) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ToolCard(
                        title = "Vault",
                        subtitle = "PIN-private files",
                        icon = Icons.Filled.Lock,
                        color = XFileViolet,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenVault,
                    )
                    ToolCard(
                        title = "Duplicates",
                        subtitle = "Free up space",
                        icon = Icons.Filled.ContentCopy,
                        color = Color(0xFFE94F7A),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDuplicates,
                    )
                    ToolCard(
                        title = "Apps",
                        subtitle = "Manage installed",
                        icon = Icons.Filled.Android,
                        color = Color(0xFF1FA85C),
                        modifier = Modifier.weight(1f),
                        onClick = onOpenApps,
                    )
                }
            }
        }

        // ---------------------------------------------------- quick access (SAF)
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(14.dp))
                SectionHeader("Quick access folders")
            }
        }
        val quickFolders = safFolders.map { File(it) }.filter { it.exists() && it.isDirectory }
        items(quickFolders, key = { it.absolutePath }) { folder ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clickable { onOpenFolder(folder.absolutePath) },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(folder.name.ifBlank { folder.absolutePath }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(folder.absolutePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { vm.removeSafFolder(folder.absolutePath) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove quick access", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        item {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenFolderPicker() },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Folder, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Open any folder on this device…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // ----------------------------------------------------------- favorites
        if (favoriteItems.isNotEmpty()) {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(14.dp))
                    SectionHeader("Favorites")
                }
            }
            items(favoriteItems.take(5), key = { it.path }) { fav ->
                Box(Modifier.padding(horizontal = 12.dp)) {
                    FileListRow(
                        item = fav,
                        selected = false,
                        selectionMode = false,
                        isFavorite = true,
                        onClick = { if (fav.isDirectory) onOpenFolder(fav.path) else onOpenFile(fav) },
                        onLongClick = { /* favorites are managed from Files */ },
                    )
                }
            }
        }

        // -------------------------------------------------------------- recents
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(14.dp))
                SectionHeader("Recent files")
            }
        }
        if (state.recents.isEmpty()) {
            item {
                Text(
                    "No recent files yet. Files you open or copy will show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        } else {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.recents.take(12), key = { it.path }) { recent ->
                        Surface(
                            modifier = Modifier
                                .width(150.dp)
                                .clickable { onOpenFile(recent) },
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                FileThumbnail(recent, Modifier.fillMaxWidth().height(92.dp), corner = 14.dp, iconSize = 34.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    recent.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    FileFormatters.size(recent.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------------- volumes
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(14.dp))
                SectionHeader("Storage locations")
            }
        }
        items(state.volumes, key = { it.path }) { vol ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .clickable { onOpenFolder(vol.path) },
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (vol.isPrimary) Icons.Filled.Storage else Icons.Filled.Storage,
                            null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(vol.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            vol.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        AnimatedBar(
                            vol.usedFraction,
                            if (vol.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(FileFormatters.size(vol.totalBytes), style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${FileFormatters.size(vol.freeBytes)} free",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    category: FileCategory,
    sizeLabel: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val color = categoryColor(category)
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(
            Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(46.dp)
                    .background(color.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(categoryIcon(category), contentDescription = category.title, tint = color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                category.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                sizeLabel ?: category.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(14.dp)) {
            Box(
                Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
