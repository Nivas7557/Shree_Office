package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.FileEntry
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.OfficeUiState

// Dedicated hierarchical local File Manager supporting folders, breadcrumbs, move, rename, duplicate, and SAF import
@Composable
fun FileManagerScreen(
    state: OfficeUiState,
    embeddedInHome: Boolean = false,
    onOpenEntry: (FileEntry) -> Unit,
    onOpenFolder: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onImportClick: () -> Unit,
    onTogglePin: (FileEntry) -> Unit,
    onRename: (FileEntry, String) -> Unit,
    onDuplicate: (FileEntry) -> Unit,
    onMove: (FileEntry, String) -> Unit,
    onExportPdfShare: (FileEntry) -> Unit,
    onSavePdfToDevice: (FileEntry) -> Unit,
    onDelete: (FileEntry) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<FileEntry?>(null) }

    val breadcrumbs = remember(state.currentFolder) {
        if (state.currentFolder.isBlank()) listOf("My Files" to "")
        else {
            val parts = state.currentFolder.split("/")
            buildList {
                add("My Files" to "")
                var acc = ""
                for (p in parts) {
                    acc = if (acc.isEmpty()) p else "$acc/$p"
                    add(p to acc)
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .let { if (!embeddedInHome) it.crystalBackground().statusBarsPadding() else it },
        contentAlignment = Alignment.TopCenter
    ) {
        val hPad = (maxWidth * 0.04f).coerceIn(12.dp, 28.dp)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = hPad)
        ) {
        // File Manager Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = if (embeddedInHome) 2.dp else 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.currentFolder.isNotEmpty()) {
                IconButton(onClick = onNavigateUp, modifier = Modifier.testTag("fm_up_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up one folder")
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (embeddedInHome) breadcrumbs.last().first else "File Manager",
                    style = if (embeddedInHome) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text("${state.folderEntries.size} items", fontSize = 12.sp, color = colors.onSurfaceVariant)
            }
            IconButton(onClick = { newFolderName = ""; showNewFolderDialog = true }, modifier = Modifier.testTag("fm_new_folder_btn")) {
                Icon(Icons.Default.CreateNewFolder, contentDescription = "Create New Folder", tint = colors.primary)
            }
            if (!embeddedInHome) {
                IconButton(onClick = onImportClick, modifier = Modifier.testTag("fm_import_btn")) {
                    Icon(Icons.Default.UploadFile, contentDescription = "Import External File", tint = colors.primary)
                }
            }
        }

        // Clickable Breadcrumb Trail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            breadcrumbs.forEachIndexed { idx, (label, path) ->
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .crystalSurface(
                            shape = RoundedCornerShape(10.dp),
                            accentTint = if (idx == breadcrumbs.lastIndex) colors.primary else null
                        )
                        .clickable { onOpenFolder(path) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (idx == breadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Medium,
                        color = if (idx == breadcrumbs.lastIndex) colors.onPrimaryContainer else colors.onSurfaceVariant
                    )
                }
                if (idx < breadcrumbs.lastIndex) {
                    Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                }
            }
        }

        // Folder & File Listing
        if (state.folderEntries.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.FolderCopy, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.onSurfaceVariant.copy(alpha = 0.45f))
                    Spacer(Modifier.height(10.dp))
                    Text("This folder is empty", style = MaterialTheme.typography.titleMedium)
                    Text("Create a subfolder, import a file, or tap + below.", fontSize = 12.sp, color = colors.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.folderEntries, key = { it.path }) { entry ->
                    OfficeFileRowCard(
                        entry = entry,
                        onOpen = { onOpenEntry(entry) },
                        onTogglePin = { onTogglePin(entry) },
                        onRename = { renameTarget = entry; renameValue = entry.title },
                        onDuplicate = { onDuplicate(entry) },
                        onMove = { moveTarget = entry },
                        onExportPdfShare = { onExportPdfShare(entry) },
                        onSavePdfToDevice = { onSavePdfToDevice(entry) },
                        onDelete = { onDelete(entry) }
                    )
                }
            }
        }
    }
    }

    // Create Folder Dialog
    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    placeholder = { Text("e.g., Projects") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFolder(newFolderName)
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    // Rename Entry Dialog
    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    singleLine = true,
                    label = { Text("New name") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    renameTarget?.let { onRename(it, renameValue) }
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    // Move to Folder Dialog
    if (moveTarget != null) {
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move \"${moveTarget?.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.allFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceVariant)
                                .clickable {
                                    moveTarget?.let { onMove(it, folder) }
                                    moveTarget = null
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = colors.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(folder.ifEmpty { "My Files (Root)" }, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { moveTarget = null }) { Text("Cancel") } }
        )
    }
}
