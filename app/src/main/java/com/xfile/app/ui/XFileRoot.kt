package com.xfile.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.xfile.app.data.FileCategory
import com.xfile.app.data.FileItem
import com.xfile.app.data.FileKind
import com.xfile.app.ui.components.ArchiveDialog
import com.xfile.app.ui.screens.AnalyzerScreen
import com.xfile.app.ui.screens.BrowseScreen
import com.xfile.app.ui.screens.CategoriesScreen
import com.xfile.app.ui.screens.CategoryFilesScreen
import com.xfile.app.ui.screens.HomeScreen
import com.xfile.app.ui.screens.SearchScreen
import com.xfile.app.ui.screens.SettingsScreen
import com.xfile.app.ui.screens.TrashScreen
import com.xfile.app.ui.theme.XFileTeal
import com.xfile.app.ui.theme.XFileViolet
import com.xfile.app.ui.viewers.AudioPlayerScreen
import com.xfile.app.ui.viewers.ImageViewerScreen
import com.xfile.app.ui.viewers.PdfViewerScreen
import com.xfile.app.ui.viewers.TextViewerScreen
import com.xfile.app.ui.viewers.VideoPlayerScreen
import com.xfile.app.viewmodel.FileViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Filled.Home),
    FILES("Files", Icons.Filled.Folder),
    CATEGORIES("Categories", Icons.Filled.Category),
    TRASH("Trash", Icons.Filled.Delete),
    SETTINGS("Settings", Icons.Filled.Settings),
}

private sealed interface Overlay {
    data class CategoryFiles(val category: FileCategory) : Overlay
    data object Search : Overlay
    data object Analyzer : Overlay
    data object Vault : Overlay
    data object Duplicates : Overlay
    data object Apps : Overlay
    data class ZipBrowser(val item: FileItem) : Overlay
    data class Images(val items: List<FileItem>, val index: Int) : Overlay
    data class Video(val item: FileItem) : Overlay
    data class Audio(val playlist: List<FileItem>, val index: Int) : Overlay
    data class Text(val item: FileItem) : Overlay
    data class Pdf(val item: FileItem) : Overlay
}

fun hasAllFilesAccess(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

fun hasMediaAccess(context: Context): Boolean {
    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    return perms.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
}

@Composable
fun XFileRoot(vm: FileViewModel) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val onboardingDone by vm.onboardingDone.collectAsState()
    val limitedMode by vm.limitedMode.collectAsState()

    var hasAllFiles by remember { mutableStateOf(hasAllFilesAccess(context)) }
    var hasMedia by remember { mutableStateOf(hasMediaAccess(context)) }

    // Re-check permissions whenever the app returns to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowAll = hasAllFilesAccess(context)
                val nowMedia = hasMediaAccess(context)
                if (nowAll && !hasAllFiles) {
                    vm.refreshAll()
                }
                hasAllFiles = nowAll
                hasMedia = nowMedia
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val mediaPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        hasMedia = hasMediaAccess(context)
        vm.setLimitedMode(true)
        vm.setOnboardingDone()
        vm.refreshAll()
    }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: Exception) {
                // non-fatal: path resolution below may still work
            }
            val path = resolveTreeUriToPath(uri, vm.repo.volumes())
            if (path != null) {
                vm.addSafFolder(path)
            } else {
                vm.showMessage("Could not resolve that folder — try granting “All files” access")
            }
        }
    }

    fun launchFolderPicker() {
        safLauncher.launch(null)
    }

    fun requestMediaPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermLauncher.launch(perms)
    }

    val showOnboarding = !hasAllFiles && !hasMedia && !limitedMode && !onboardingDone

    if (showOnboarding) {
        PermissionOnboarding(
            onGrantAllFiles = { vm.repo.openAppAllFilesSettings() },
            onGrantMedia = { requestMediaPermissions() },
            onLimited = {
                vm.setLimitedMode(true)
                vm.setOnboardingDone()
            },
        )
        return
    }

    var tab by remember { mutableStateOf(Tab.HOME) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var archiveItem by remember { mutableStateOf<FileItem?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearMessage()
        }
    }

    LaunchedEffect(state.pendingUndo?.token) {
        val undo = state.pendingUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Moved ${undo.items.size} item(s) to trash",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            vm.undoLastTrash()
        } else {
            vm.clearPendingUndo()
        }
    }

    fun siblingPlaylist(item: FileItem, kind: FileKind): List<FileItem> {
        val parent = File(item.path).parentFile?.absolutePath ?: return listOf(item)
        val candidates = (state.items + state.categoryItems + state.searchResults)
            .filter { it.kind == kind && File(it.path).parentFile?.absolutePath == parent }
            .distinctBy { it.path }
        return if (candidates.isEmpty()) listOf(item) else candidates
    }

    fun openFile(item: FileItem) {
        when (item.kind) {
            FileKind.FOLDER -> {
                tab = Tab.FILES
                overlay = null
                vm.openFolder(item.path)
            }
            FileKind.IMAGE -> {
                val playlist = siblingPlaylist(item, FileKind.IMAGE)
                val idx = playlist.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                overlay = Overlay.Images(playlist, idx)
            }
            FileKind.VIDEO -> overlay = Overlay.Video(item)
            FileKind.AUDIO -> {
                val playlist = siblingPlaylist(item, FileKind.AUDIO)
                val idx = playlist.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                overlay = Overlay.Audio(playlist, idx)
            }
            FileKind.TEXT, FileKind.CODE -> overlay = Overlay.Text(item)
            FileKind.PDF -> overlay = Overlay.Pdf(item)
            FileKind.ARCHIVE -> archiveItem = item
            else -> {
                try {
                    vm.repo.openExternal(item.file)
                } catch (e: Exception) {
                    Toast.makeText(context, "No app found to open this file. Try sharing it instead.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun openFolder(path: String) {
        tab = Tab.FILES
        overlay = null
        vm.openFolder(path)
    }

    // ------------------------------------------------------------- back handling
    BackHandler(enabled = overlay != null) {
        if (overlay is Overlay.Search) vm.clearSearch()
        overlay = null
    }
    BackHandler(enabled = overlay == null && tab == Tab.FILES) {
        when {
            state.inSelectionMode -> vm.clearSelection()
            !vm.goBack() -> {
                (context as? android.app.Activity)?.finish()
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (overlay == null) {
                NavigationBar {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = tab == t,
                            onClick = { tab = t },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                        )
                    }
                }
            }
        },
    ) { paddingValues ->
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = paddingValues.calculateBottomPadding()),
        ) {
            when (val currentOverlay = overlay) {
                is Overlay.CategoryFiles -> CategoryFilesScreen(
                    vm = vm,
                    category = currentOverlay.category,
                    onBack = { overlay = null },
                    onOpenFile = { openFile(it) },
                )
                Overlay.Search -> SearchScreen(
                    vm = vm,
                    onBack = {
                        vm.clearSearch()
                        overlay = null
                    },
                    onOpenFile = { openFile(it) },
                    onOpenFolder = { openFolder(it) },
                    onOpenCategory = { cat -> overlay = Overlay.CategoryFiles(cat) },
                )
                Overlay.Analyzer -> AnalyzerScreen(
                    vm = vm,
                    onBack = { overlay = null },
                    onOpenFile = { openFile(it) },
                )
                Overlay.Vault -> com.xfile.app.ui.screens.VaultScreen(vm = vm, onBack = { overlay = null })
                Overlay.Duplicates -> com.xfile.app.ui.screens.DuplicatesScreen(vm = vm, onBack = { overlay = null })
                Overlay.Apps -> com.xfile.app.ui.screens.AppsScreen(vm = vm, onBack = { overlay = null })
                is Overlay.ZipBrowser -> com.xfile.app.ui.screens.ZipBrowserScreen(
                    vm = vm,
                    zipItem = currentOverlay.item,
                    onBack = { overlay = null },
                )
                is Overlay.Images -> ImageViewerScreen(
                    images = currentOverlay.items,
                    initialIndex = currentOverlay.index,
                    onBack = { overlay = null },
                    onShare = { vm.shareItem(it) },
                    onDelete = { item ->
                        vm.deleteFilesToTrash(listOf(item.file))
                        val remaining = currentOverlay.items.filter { it.path != item.path }
                        overlay = if (remaining.isEmpty()) null else currentOverlay.copy(items = remaining)
                    },
                )
                is Overlay.Video -> VideoPlayerScreen(item = currentOverlay.item, onBack = { overlay = null })
                is Overlay.Audio -> AudioPlayerScreen(
                    playlist = currentOverlay.playlist,
                    initialIndex = currentOverlay.index,
                    onBack = { overlay = null },
                )
                is Overlay.Text -> TextViewerScreen(
                    item = currentOverlay.item,
                    onBack = { overlay = null },
                    onShare = { vm.shareItem(it) },
                )
                is Overlay.Pdf -> PdfViewerScreen(
                    item = currentOverlay.item,
                    onBack = { overlay = null },
                    onShare = { vm.shareItem(it) },
                )
                null -> {
                    Column(Modifier.fillMaxSize()) {
                        if (tab == Tab.FILES && !hasAllFiles && !hasMedia) {
                            LimitedAccessBanner(
                                onGrantAllFiles = { vm.repo.openAppAllFilesSettings() },
                                onGrantMedia = { requestMediaPermissions() },
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            when (tab) {
                                Tab.HOME -> HomeScreen(
                                    vm = vm,
                                    onOpenFolder = { openFolder(it) },
                                    onOpenFile = { openFile(it) },
                                    onOpenCategory = { cat -> overlay = Overlay.CategoryFiles(cat) },
                                    onOpenTrash = { tab = Tab.TRASH },
                                    onOpenAnalyzer = { overlay = Overlay.Analyzer },
                                    onSearchClick = { overlay = Overlay.Search },
                                    onOpenVault = { overlay = Overlay.Vault },
                                    onOpenDuplicates = { overlay = Overlay.Duplicates },
                                    onOpenApps = { overlay = Overlay.Apps },
                                    onOpenFolderPicker = { launchFolderPicker() },
                                )
                                Tab.FILES -> BrowseScreen(
                                    vm = vm,
                                    onOpenFile = { openFile(it) },
                                    onSearchClick = { overlay = Overlay.Search },
                                )
                                Tab.CATEGORIES -> CategoriesScreen(
                                    vm = vm,
                                    onOpenCategory = { cat -> overlay = Overlay.CategoryFiles(cat) },
                                )
                                Tab.TRASH -> TrashScreen(vm = vm)
                                Tab.SETTINGS -> SettingsScreen(
                                    vm = vm,
                                    onOpenTrash = { tab = Tab.TRASH },
                                    onOpenVault = { overlay = Overlay.Vault },
                                    onOpenFolderPicker = { launchFolderPicker() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    archiveItem?.let { item ->
        ArchiveDialog(
            item = item,
            onDismiss = { archiveItem = null },
            onExtractHere = {
                val parent = File(item.path).parentFile?.absolutePath
                vm.extractArchive(item, parent)
                archiveItem = null
                scope.launch { /* message handled by snackbar effect */ }
            },
            onShare = {
                vm.shareItem(item)
                archiveItem = null
            },
            onBrowse = if (item.extension == "zip") {
                {
                    archiveItem = null
                    overlay = Overlay.ZipBrowser(item)
                }
            } else {
                null
            },
        )
    }
}

/** Maps a SAF tree URI (e.g. `primary:DCIM/Camera`) back to a real file path. */
private fun resolveTreeUriToPath(
    uri: android.net.Uri,
    volumes: List<com.xfile.app.data.StorageVolumeInfo>,
): String? {
    val docId = try {
        android.provider.DocumentsContract.getTreeDocumentId(uri)
    } catch (e: Exception) {
        return null
    }
    val parts = docId.split(":", limit = 2)
    val volumeId = parts.getOrNull(0) ?: return null
    val relative = parts.getOrNull(1) ?: ""
    val rootPath = when {
        volumeId == "primary" ->
            volumes.firstOrNull { it.isPrimary }?.path
                ?: Environment.getExternalStorageDirectory().absolutePath
        else ->
            volumes.firstOrNull { it.path.endsWith("/$volumeId") || it.path.contains("/$volumeId/") }?.path
                ?: return null
    }
    val full = if (relative.isBlank()) rootPath else File(rootPath, relative).absolutePath
    return if (File(full).exists()) full else null
}

@Composable
private fun LimitedAccessBanner(onGrantAllFiles: () -> Unit, onGrantMedia: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    "Limited access — XFile can only see app folders right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Button(onClick = onGrantAllFiles) { Text("Allow all files") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onGrantMedia) { Text("Media only") }
            }
        }
    }
}

@Composable
private fun PermissionOnboarding(
    onGrantAllFiles: () -> Unit,
    onGrantMedia: () -> Unit,
    onLimited: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .size(88.dp)
                .background(
                    Brush.linearGradient(listOf(XFileViolet, XFileTeal)),
                    RoundedCornerShape(26.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "X",
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Welcome to XFile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Text(
            "Your fast, modern and powerful file manager for everything on this device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(26.dp))
        val features = listOf(
            Icons.Filled.Storage to "Browse internal storage, SD cards & USB drives",
            Icons.Filled.Search to "Instant search across every folder",
            Icons.Filled.FolderZip to "Compress & extract ZIP archives",
            Icons.Filled.Restore to "Trash with one-tap recovery",
            Icons.Filled.Analytics to "Storage analyzer finds your biggest files",
        )
        features.forEach { (icon, label) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(14.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            "XFile needs access to your files to manage them. Nothing leaves your device — ever.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = onGrantAllFiles,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Icon(Icons.Filled.Shield, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text("Allow access to all files", style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onGrantMedia,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text("Allow photos, videos & audio only")
        }
        Spacer(Modifier.height(6.dp))
        TextButtonCompat("Continue with limited access", onLimited)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun TextButtonCompat(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(label)
    }
}
