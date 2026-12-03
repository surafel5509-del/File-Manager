package com.novafilemanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.novafilemanager.R
import com.novafilemanager.model.FileItem
import com.novafilemanager.model.FileSizeFormatter
import com.novafilemanager.ui.NovaTheme
import com.novafilemanager.viewmodel.FileViewModel
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileDetailsScreen(
    viewModel: FileViewModel,
    navController: androidx.navigation.NavHostController,
    path: String,
    itemState: MutableState<FileItem?>
) {
    val item = itemState.value
    NovaTheme {
        androidx.compose.material3.Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(text = stringResource(R.string.details_title)) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(imageVector = androidx.compose.material.icons.filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { /* share */ }) {
                            Icon(imageVector = androidx.compose.material.icons.filled.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = { /* edit */ }) {
                            Icon(imageVector = androidx.compose.material.icons.filled.Edit, contentDescription = "Edit")
                        }
                        IconButton(onClick = { /* delete */ }) {
                            Icon(imageVector = androidx.compose.material.icons.filled.Delete, contentDescription = "Delete")
                        }
                    },
                    colors = TopAppBarDefaults.smallTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            content = { padding ->
                Column(
                    modifier = Modifier.padding(padding)
                ) {
                    if (item != null) {
                        DetailRow(
                            label = stringResource(R.string.details_name),
                            value = item.name
                        )
                        DetailRow(
                            label = stringResource(R.string.details_path),
                            value = item.path
                        )
                        DetailRow(
                            label = stringResource(R.string.details_size),
                            value = if (item.isDirectory) stringResource(R.string.details_folder) else FileSizeFormatter.formatExact(item.size)
                        )
                        DetailRow(
                            label = stringResource(R.string.details_type),
                            value = item.extension.ifEmpty { "Folder" }.capitalize()
                        )
                        DetailRow(
                            label = stringResource(R.string.details_modified),
                            value = formatDate(item.lastModified)
                        )
                        DetailRow(
                            label = stringResource(R.string.details_created),
                            value = formatDate(item.lastModified)
                        )
                        DetailRow(
                            label = stringResource(R.string.details_permissions),
                            value = buildString {
                                if (item.file.readable) append(stringResource(R.string.details_readable)).append("  ")
                                if (item.file.writable) append(stringResource(R.string.details_writable))
                                if (item.isHidden) append("  " + stringResource(R.string.details_hidden))
                            }
                        )
                    }
                }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun formatDate(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return sdf.format(Date(millis))
}
