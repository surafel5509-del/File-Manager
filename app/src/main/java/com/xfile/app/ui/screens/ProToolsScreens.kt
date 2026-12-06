package com.xfile.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.xfile.app.data.AppInfoItem
import com.xfile.app.data.FileFormatters
import com.xfile.app.data.FileItem
import com.xfile.app.ui.components.ConfirmDialog
import com.xfile.app.ui.components.EmptyState
import com.xfile.app.ui.components.FileListRow
import com.xfile.app.ui.components.FileThumbnail
import com.xfile.app.ui.components.OperationIndicator
import com.xfile.app.viewmodel.FileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
private fun ProToolTopBar(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Box(
                Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            actions()
        }
    }
}

// ----------------------------------------------------------------------- vault

@Composable
fun VaultScreen(vm: FileViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val pinHash by vm.vaultPinHash.collectAsState()

    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteVault by remember { mutableStateOf(false) }
    var showChangePin by remember { mutableStateOf(false) }
    var showDeleteItems by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ProToolTopBar(
            title = "Private Vault",
            subtitle = when {
                pinHash == null -> "PIN-protected hidden folder"
                state.vaultUnlocked -> "Unlocked • ${state.vaultItems.size} item(s)"
                else -> "Locked"
            },
            icon = if (state.vaultUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
            onBack = onBack,
        ) {
            if (state.vaultUnlocked) {
                IconButton(onClick = { vm.lockVault(); selected = emptySet() }) {
                    Icon(Icons.Filled.Lock, contentDescription = "Lock vault")
                }
            }
        }

        when {
            pinHash == null -> {
                // ---- setup PIN
                Column(Modifier.padding(24.dp)) {
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier.size(84.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Create your vault PIN", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Your private vault is a hidden folder (.XFileVault) excluded from Gallery and media apps. " +
                            "Choose a PIN of at least 4 digits to protect it. The PIN is stored only as a secure hash on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(22.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = null },
                        label = { Text("PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pinConfirm,
                        onValueChange = { pinConfirm = it; pinError = null },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = {
                            when {
                                pinInput.length < 4 -> pinError = "PIN must be at least 4 characters"
                                pinInput != pinConfirm -> pinError = "PINs do not match"
                                else -> vm.setupVaultPin(pinInput)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("Create vault") }
                }
            }
            !state.vaultUnlocked -> {
                // ---- unlock
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(24.dp))
                    Box(
                        Modifier.size(84.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Vault locked", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Enter your PIN to open the private vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(22.dp))
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = null },
                        label = { Text("PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinError != null) {
                        Spacer(Modifier.height(10.dp))
                        Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            if (vm.unlockVault(pinInput)) {
                                pinInput = ""
                            } else {
                                pinError = "Incorrect PIN"
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) { Text("Unlock vault") }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { showDeleteVault = true }) {
                        Text("Forgot PIN? Delete vault", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            else -> {
                // ---- unlocked content
                if (selected.isNotEmpty()) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${selected.size} selected",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = {
                                val items = state.vaultItems.filter { it.path in selected }
                                vm.moveVaultItemsOut(items)
                                selected = emptySet()
                            }) {
                                Icon(Icons.Filled.FolderOpen, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Move out")
                            }
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = { showDeleteItems = true }) {
                                Icon(Icons.Filled.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(4.dp))
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    TextButton(onClick = { showChangePin = true }) { Text("Change PIN") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showDeleteVault = true }) {
                        Text("Delete vault", color = MaterialTheme.colorScheme.error)
                    }
                }
                Box(Modifier.weight(1f)) {
                    when {
                        state.vaultLoading -> {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(12.dp))
                                Text("Opening vault…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        state.vaultItems.isEmpty() -> {
                            EmptyState(
                                icon = Icons.Filled.LockOpen,
                                title = "Vault is empty",
                                subtitle = "Select files in Files, tap More → “Move to private vault” to hide them here.",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(state.vaultItems, key = { it.path }) { item ->
                                    val isSel = item.path in selected
                                    FileListRow(
                                        item = item,
                                        selected = isSel,
                                        selectionMode = selected.isNotEmpty(),
                                        isFavorite = false,
                                        onClick = {
                                            selected = if (isSel) selected - item.path else selected + item.path
                                        },
                                        onLongClick = {
                                            selected = if (isSel) selected - item.path else selected + item.path
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteVault) {
        ConfirmDialog(
            title = "Delete vault?",
            message = "The vault folder and every file inside it will be permanently deleted, along with the PIN. This cannot be undone.",
            confirmLabel = "Delete everything",
            destructive = true,
            onDismiss = { showDeleteVault = false },
            onConfirm = {
                showDeleteVault = false
                selected = emptySet()
                vm.removeVaultCompletely()
            },
        )
    }
    if (showDeleteItems) {
        val items = state.vaultItems.filter { it.path in selected }
        ConfirmDialog(
            title = "Move to trash?",
            message = "${items.size} item(s) will move to the XFile trash.",
            confirmLabel = "Move to trash",
            destructive = true,
            onDismiss = { showDeleteItems = false },
            onConfirm = {
                showDeleteItems = false
                vm.deleteFilesToTrash(items.map { it.file })
                selected = emptySet()
            },
        )
    }
    if (showChangePin) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePin = false },
            title = { Text("Change vault PIN", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it; err = null },
                        label = { Text("New PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it; err = null },
                        label = { Text("Confirm new PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (err != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(err!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        newPin.length < 4 -> err = "PIN must be at least 4 characters"
                        newPin != confirmPin -> err = "PINs do not match"
                        else -> {
                            vm.changeVaultPin(newPin)
                            showChangePin = false
                        }
                    }
                }) { Text("Change PIN") }
            },
            dismissButton = { TextButton(onClick = { showChangePin = false }) { Text("Cancel") } },
        )
    }
}

// ------------------------------------------------------------------ duplicates

@Composable
fun DuplicatesScreen(vm: FileViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.duplicateGroups) {
        selected = state.duplicateGroups.flatMap { it.items.drop(1) }.map { it.path }.toSet()
    }

    val totalWasted = state.duplicateGroups.sumOf { it.wastedBytes }
    val selectedItems = state.duplicateGroups.flatMap { it.items }.filter { it.path in selected }

    Column(Modifier.fillMaxSize()) {
        ProToolTopBar(
            title = "Duplicate Finder",
            subtitle = when {
                state.duplicatesLoading -> "Scanning internal storage…"
                state.duplicatesScanned -> "${state.duplicateGroups.size} group(s) • ${FileFormatters.size(totalWasted)} recoverable"
                else -> "Find identical files and reclaim space"
            },
            icon = Icons.Filled.ContentCopy,
            onBack = onBack,
        )

        Box(Modifier.weight(1f)) {
            when {
                state.duplicatesLoading -> {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Comparing files by size and checksum…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { vm.cancelOperation() }) { Text("Cancel scan") }
                    }
                }
                !state.duplicatesScanned -> {
                    EmptyState(
                        icon = Icons.Filled.ContentCopy,
                        title = "Find duplicate files",
                        subtitle = "XFile scans internal storage, groups files by size, then verifies MD5 checksums so only true copies are flagged.",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Button(onClick = { vm.loadDuplicates() }) { Text("Start scan") }
                    }
                }
                state.duplicateGroups.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Check,
                        title = "No duplicates found",
                        subtitle = "Great — there are no identical files wasting space on this device.",
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Button(onClick = { vm.loadDuplicates() }) { Text("Scan again") }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.duplicateGroups, key = { it.hash + it.size }) { group ->
                            Column {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "${group.items.size} copies • ${FileFormatters.size(group.size)} each",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "wastes ${FileFormatters.size(group.wastedBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                                group.items.forEach { item ->
                                    val isSel = item.path in selected
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(
                                                if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.surface,
                                            )
                                            .border(
                                                1.dp,
                                                if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                                RoundedCornerShape(16.dp),
                                            )
                                            .clickable {
                                                selected = if (isSel) selected - item.path else selected + item.path
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FileThumbnail(item, Modifier.size(46.dp))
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
                                        Box(
                                            Modifier.size(26.dp).clip(CircleShape)
                                                .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                                .border(2.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isSel) {
                                                Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(70.dp)) }
                    }
                }
            }

            state.operation?.let { op ->
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 80.dp)) {
                    OperationIndicator(op.title, op.fraction, op.currentFile)
                }
            }
        }

        if (selectedItems.isNotEmpty()) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${selectedItems.size} file(s) selected", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Frees ${FileFormatters.size(selectedItems.sumOf { it.size })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete duplicates")
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = "Delete duplicates?",
            message = "${selectedItems.size} duplicate file(s) will move to the trash (recoverable there).",
            confirmLabel = "Move to trash",
            destructive = true,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                vm.deleteDuplicates(selectedItems)
            },
        )
    }
}

// ------------------------------------------------------------------------- apps

@Composable
fun AppsScreen(vm: FileViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<AppInfoItem?>(null) }

    LaunchedEffect(Unit) { vm.loadApps() }

    val filtered = if (query.isBlank()) state.installedApps else state.installedApps.filter {
        it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize()) {
        ProToolTopBar(
            title = "Apps Manager",
            subtitle = when {
                state.appsLoading -> "Loading installed apps…"
                else -> "${state.installedApps.size} user app(s) installed"
            },
            icon = Icons.Filled.Android,
            onBack = onBack,
        )

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Box(Modifier.weight(1f)) {
            when {
                state.appsLoading -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Loading apps…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                filtered.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.Android,
                        title = if (query.isBlank()) "No apps found" else "No results for \"$query\"",
                        subtitle = "Installed user apps will appear here.",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            AppRow(app = app, vm = vm) { selectedApp = app }
                        }
                    }
                }
            }
        }
    }

    selectedApp?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedApp = null },
            title = { Text(app.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (app.versionName.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Version ${app.versionName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "APK size: ${FileFormatters.size(File(app.sourceApkPath).length())}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        selectedApp = null
                        if (!vm.repo.openApp(app.packageName)) {
                            vm.showMessage("This app has no launchable screen")
                        }
                    }) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open app")
                    }
                    TextButton(onClick = {
                        selectedApp = null
                        vm.extractAppApk(app)
                    }) {
                        Icon(Icons.Filled.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Extract APK")
                    }
                    TextButton(onClick = {
                        selectedApp = null
                        vm.repo.openAppInfo(app.packageName)
                    }) {
                        Icon(Icons.Filled.Info, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("App info")
                    }
                    TextButton(onClick = {
                        selectedApp = null
                        vm.repo.uninstallApp(app.packageName)
                    }) {
                        Icon(Icons.Filled.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Uninstall", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { selectedApp = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppRow(app: AppInfoItem, vm: FileViewModel, onClick: () -> Unit) {
    val iconBmp by produceState<Bitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) { vm.repo.appIconBitmap(app.packageName) }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            if (iconBmp != null) {
                Image(
                    bitmap = iconBmp!!.asImageBitmap(),
                    contentDescription = app.label,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(Icons.Filled.Android, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            if (app.versionName.isNotBlank()) {
                Text("v${app.versionName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                FileFormatters.size(File(app.sourceApkPath).length()),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// ------------------------------------------------------------------- zip browser

@Composable
fun ZipBrowserScreen(vm: FileViewModel, zipItem: FileItem, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(zipItem.path) { vm.openZipBrowser(zipItem) }
    LaunchedEffect(state.zipEntries) {
        selected = state.zipEntries.filter { !it.isDirectory }.map { it.name }.toSet()
    }

    val totalSize = state.zipEntries.sumOf { it.size }
    val destName = File(zipItem.path).parentFile?.name ?: "this folder"

    Column(Modifier.fillMaxSize()) {
        ProToolTopBar(
            title = zipItem.name,
            subtitle = when {
                state.zipLoading -> "Reading archive…"
                else -> "${state.zipEntries.size} entries • ${FileFormatters.size(totalSize)} uncompressed"
            },
            icon = Icons.Filled.FolderZip,
            onBack = onBack,
        ) {
            if (state.zipEntries.isNotEmpty()) {
                TextButton(onClick = {
                    selected = if (selected.size == state.zipEntries.size) emptySet()
                    else state.zipEntries.map { it.name }.toSet()
                }) { Text(if (selected.size == state.zipEntries.size) "None" else "All") }
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                state.zipLoading -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("Reading ZIP contents…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                state.zipEntries.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Filled.FolderZip,
                        title = "Empty or unreadable archive",
                        subtitle = "This ZIP contains no readable entries.",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(state.zipEntries, key = { it.name }) { entry ->
                            val isSel = entry.name in selected
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        else androidx.compose.ui.graphics.Color.Transparent,
                                    )
                                    .clickable {
                                        selected = if (isSel) selected - entry.name else selected + entry.name
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(46.dp)
                                        .background(
                                            if (entry.isDirectory) androidx.compose.ui.graphics.Color(0xFFFFB020).copy(alpha = 0.18f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                            RoundedCornerShape(13.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        if (entry.isDirectory) Icons.Filled.FolderOpen else Icons.Filled.FolderZip,
                                        null,
                                        tint = if (entry.isDirectory) androidx.compose.ui.graphics.Color(0xFFFFB020)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        entry.name.trimEnd('/').substringAfterLast('/').ifBlank { entry.name },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        entry.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    if (entry.isDirectory) "Folder" else FileFormatters.size(entry.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    Modifier.size(26.dp).clip(CircleShape)
                                        .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                        .border(2.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSel) {
                                        Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            state.operation?.let { op ->
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 84.dp)) {
                    OperationIndicator(op.title, op.fraction, op.currentFile)
                }
            }
        }

        if (selected.isNotEmpty() && !state.zipLoading) {
            Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${selected.size} selected → $destName",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { vm.extractSelectedZipEntries(selected) }) {
                        Text("Extract")
                    }
                }
            }
        }
    }
}
