package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import shree.office.viewmodel.OfficeUiState

// Dedicated hierarchical local File Manager supporting folders, connected pill breadcrumbs, move, rename, duplicate, and SAF import
@Composable
fun FileManagerScreen(
    state: OfficeUiState,
    embeddedInHome: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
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
    onPreviewPdf: ((FileEntry) -> Unit)? = null,
    onDelete: (FileEntry) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var moveTarget by remember { mutableStateOf<FileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }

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
        val hPad = (maxWidth * 0.045f).coerceIn(14.dp, 28.dp)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .padding(horizontal = hPad)
        ) {
            // File Manager Header with Back action, current folder count badge, and New Folder button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (embeddedInHome) 4.dp else 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.currentFolder.isNotEmpty()) {
                    IconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(crystal.cardBg)
                            .border(0.65.dp, crystal.hairlineBorder, CircleShape)
                            .testTag("fm_up_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Up one folder", tint = colors.onSurface)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (embeddedInHome) breadcrumbs.last().first else "File Manager",
                        style = if (embeddedInHome) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text("${state.folderEntries.size} items in folder", fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .crystalAuraSurface(shape = CircleShape, accent = colors.primary, selected = false)
                        .clickable { newFolderName = ""; showNewFolderDialog = true }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("fm_new_folder_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = "Create New Folder", tint = colors.primary, modifier = Modifier.size(17.dp))
                    Text("Folder", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                }
                if (!embeddedInHome) {
                    IconButton(onClick = onImportClick, modifier = Modifier.testTag("fm_import_btn")) {
                        Icon(Icons.Default.UploadFile, contentDescription = "Import External File", tint = colors.primary)
                    }
                }
            }

            // Connected Pill Breadcrumb Trail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                breadcrumbs.forEachIndexed { idx, (label, path) ->
                    val isCurrent = idx == breadcrumbs.lastIndex
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .crystalAuraSurface(
                                shape = CircleShape,
                                accent = colors.primary,
                                selected = isCurrent
                            )
                            .clickable { onOpenFolder(path) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (idx == 0) {
                            Icon(
                                Icons.Default.Home,
                                contentDescription = null,
                                tint = if (isCurrent) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (isCurrent) colors.primary else colors.onSurfaceVariant
                        )
                    }
                    if (!isCurrent) {
                        Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.onSurfaceVariant.copy(alpha = 0.7f))
                    }
                }
            }

            // Folder & File Listing
            if (state.folderEntries.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .crystalSurface(shape = RoundedCornerShape(22.dp))
                            .padding(horizontal = 24.dp, vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.FolderCopy, contentDescription = null, modifier = Modifier.size(30.dp), tint = colors.primary)
                        }
                        Text("This folder is empty", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Create a subfolder, import a file, or tap + New below.", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.folderEntries,
                        key = { it.path },
                        contentType = { if (it.isFolder) "folder" else "file" }
                    ) { entry ->
                        OfficeFileRowCard(
                            entry = entry,
                            onOpen = { onOpenEntry(entry) },
                            onTogglePin = { onTogglePin(entry) },
                            onRename = { renameTarget = entry; renameValue = entry.title },
                            onDuplicate = { onDuplicate(entry) },
                            onMove = { moveTarget = entry },
                            onExportPdfShare = { onExportPdfShare(entry) },
                            onSavePdfToDevice = { onSavePdfToDevice(entry) },
                            onPreviewPdf = onPreviewPdf?.let { cb -> { cb(entry) } },
                            onDelete = { deleteTarget = entry }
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
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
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
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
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
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            title = { Text("Move \"${moveTarget?.title}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.allFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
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

    // Permanent Storage Delete Confirmation Dialog with Warning Disclaimer
    val pendingDelete = deleteTarget
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = crystal.popoverBg,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurface,
            icon = {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = "Warning",
                    tint = shree.office.ui.theme.OfficeTokens.DangerRed,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (pendingDelete.isFolder) "Delete Folder Permanently?" else "Delete File from Storage?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "\"${pendingDelete.title}\"${if (pendingDelete.isFolder) " (${pendingDelete.childCount} item(s))" else ""}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(shree.office.ui.theme.OfficeTokens.DangerRed.copy(alpha = 0.11f))
                            .border(0.7.dp, shree.office.ui.theme.OfficeTokens.DangerRed.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = shree.office.ui.theme.OfficeTokens.DangerRed,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Text(
                            text = if (pendingDelete.isFolder) {
                                "Warning Disclaimer: Permanently deletes this folder and ALL files inside it from app/device storage. Any open tabs for these files will close. This cannot be undone."
                            } else {
                                "Warning Disclaimer: Permanently deletes this file from app/device storage and removes it from Recents and open tabs. This action cannot be undone or recovered."
                            },
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = shree.office.ui.theme.OfficeTokens.DangerRed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDelete(pendingDelete)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = shree.office.ui.theme.OfficeTokens.DangerRed,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    ),
                    modifier = Modifier.testTag("fm_confirm_delete_btn")
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteTarget = null },
                    modifier = Modifier.testTag("fm_cancel_delete_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
