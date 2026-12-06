package com.xfile.app.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xfile.app.BuildConfig
import com.xfile.app.data.SortMode
import com.xfile.app.data.ThemeMode
import com.xfile.app.data.ThumbnailLoader
import com.xfile.app.data.ViewMode
import com.xfile.app.ui.components.ConfirmDialog
import com.xfile.app.ui.components.SortDialog
import com.xfile.app.ui.theme.XFileTeal
import com.xfile.app.ui.theme.XFileViolet
import com.xfile.app.viewmodel.FileViewModel

@Composable
fun SettingsScreen(
    vm: FileViewModel,
    onOpenTrash: () -> Unit,
    onOpenVault: () -> Unit = {},
    onOpenFolderPicker: () -> Unit = {},
) {
    val themeMode by vm.themeMode.collectAsState()
    val dynamicColor by vm.dynamicColor.collectAsState()
    val viewMode by vm.viewMode.collectAsState()
    val sortMode by vm.sortMode.collectAsState()
    val showHidden by vm.showHidden.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val context = LocalContext.current

    var showThemeDialog by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showClearFavorites by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Make XFile yours.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ------------------------------------------------------------ appearance
        item {
            SettingsGroup(title = "Appearance") {
                SettingsNavRow(
                    icon = themeIcon(themeMode),
                    title = "Theme",
                    subtitle = themeMode.label,
                ) { showThemeDialog = true }

                SettingsSwitchRow(
                    icon = Icons.Filled.Palette,
                    title = "Material You colors",
                    subtitle = "Match your wallpaper (Android 12+)",
                    checked = dynamicColor,
                    onCheckedChange = { vm.setDynamicColor(it) },
                )
            }
        }

        // -------------------------------------------------------------- browsing
        item {
            SettingsGroup(title = "Browsing") {
                SettingsNavRow(
                    icon = if (viewMode == ViewMode.LIST) Icons.Filled.ViewList else Icons.Filled.GridView,
                    title = "Default view",
                    subtitle = if (viewMode == ViewMode.LIST) "List view" else "Grid view",
                ) {
                    vm.setViewMode(if (viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST)
                }
                SettingsNavRow(
                    icon = Icons.Filled.Sort,
                    title = "Sort files by",
                    subtitle = sortMode.label,
                ) { showSortDialog = true }
                SettingsSwitchRow(
                    icon = Icons.Filled.Visibility,
                    title = "Show hidden files",
                    subtitle = "Files & folders starting with a dot",
                    checked = showHidden,
                    onCheckedChange = { vm.setShowHidden(it) },
                )
            }
        }

        // ------------------------------------------------------------------ data
        item {
            SettingsGroup(title = "Data & storage") {
                SettingsNavRow(
                    icon = Icons.Filled.Delete,
                    title = "Open trash",
                    subtitle = "Restore or permanently delete",
                ) { onOpenTrash() }
                SettingsNavRow(
                    icon = Icons.Filled.Lock,
                    title = "Private vault",
                    subtitle = "PIN-protected hidden folder",
                ) { onOpenVault() }
                SettingsNavRow(
                    icon = Icons.Filled.FolderOpen,
                    title = "Open any folder",
                    subtitle = "Add a folder to quick access",
                ) { onOpenFolderPicker() }
                SettingsNavRow(
                    icon = Icons.Filled.Refresh,
                    title = "Clear thumbnail cache",
                    subtitle = "Thumbnails rebuild automatically",
                ) {
                    ThumbnailLoader.clear()
                    Toast.makeText(context, "Thumbnail cache cleared", Toast.LENGTH_SHORT).show()
                }
                SettingsNavRow(
                    icon = Icons.Filled.Star,
                    title = "Clear favorites",
                    subtitle = if (favorites.isEmpty()) "No favorites saved" else "${favorites.size} favorite(s) saved",
                ) { showClearFavorites = true }
            }
        }

        // ----------------------------------------------------------------- about
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .background(
                                Brush.linearGradient(listOf(XFileViolet, XFileTeal)),
                                RoundedCornerShape(18.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "X",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("XFile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A fast, modern and powerful file manager for Android — browse everything, compress archives, recover deleted files and free up space, all in one place.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { showLicenses = true }) {
                        Icon(Icons.Filled.Info, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open-source licenses")
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Theme", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(themeIcon(mode), null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(14.dp))
                            Text(mode.label, Modifier.weight(1f))
                            if (mode == themeMode) {
                                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showThemeDialog = false }) { Text("Close") } },
        )
    }

    if (showSortDialog) {
        SortDialog(
            current = sortMode,
            onDismiss = { showSortDialog = false },
            onSelect = { mode ->
                vm.setSortMode(mode)
                showSortDialog = false
            },
        )
    }

    if (showClearFavorites) {
        ConfirmDialog(
            title = "Clear favorites?",
            message = "All ${favorites.size} favorite(s) will be removed. Files themselves are not touched.",
            confirmLabel = "Clear favorites",
            destructive = true,
            onDismiss = { showClearFavorites = false },
            onConfirm = {
                showClearFavorites = false
                vm.clearFavorites()
                Toast.makeText(context, "Favorites cleared", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("Open-source licenses", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "XFile is built with open-source software licensed under the Apache License 2.0:\n\n" +
                        "• AndroidX & Jetpack Compose (Google)\n" +
                        "• Kotlin (JetBrains)\n" +
                        "• AndroidX Media3 / ExoPlayer (Google)\n" +
                        "• Kotlin Coroutines (JetBrains)\n\n" +
                        "Full license texts are available from the respective projects.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun themeIcon(mode: ThemeMode): ImageVector = when (mode) {
    ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
    ThemeMode.LIGHT -> Icons.Filled.LightMode
    ThemeMode.DARK -> Icons.Filled.DarkMode
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(vertical = 6.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRowShell(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Box(Modifier.clickable { onClick() }) {
        SettingsRowShell(icon, title, subtitle) {
            Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsRowShell(icon, title, subtitle) {
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
