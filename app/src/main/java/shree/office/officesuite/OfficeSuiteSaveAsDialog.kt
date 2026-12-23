package shree.office.officesuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

// Save As / Folder Destination Picker synced directly with the File Manager workspace folder tree
@Composable
fun WsSaveAsFolderPickerDialog(
    initialTitle: String,
    initialFolder: String,
    allFolders: List<String>,
    onDismiss: () -> Unit,
    onCreateFolder: (parentFolder: String, folderName: String) -> Unit,
    onConfirm: (newTitle: String, targetFolder: String) -> Unit
) {
    val p = LocalWsPalette.current
    val accent = p.themeAccent
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var selectedFolder by remember(initialFolder) { mutableStateOf(initialFolder.trim('/')) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val sortedFolders = remember(allFolders, selectedFolder) {
        val set = LinkedHashSet<String>()
        set.add("")
        allFolders.forEach { set.add(it.trim('/')) }
        if (selectedFolder.isNotEmpty()) set.add(selectedFolder)
        set.toList().sortedWith(compareBy({ it.isNotEmpty() }, { it.lowercase() }))
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(p.elevatedBg)
                .border(0.75.dp, p.divider, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.SaveAs, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(
                    text = "Save As to File Manager",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text("Document name") },
                modifier = Modifier.fillMaxWidth().testTag("save_as_picker_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DESTINATION: ${selectedFolder.ifEmpty { "App Workspace" }}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { showCreateFolder = !showCreateFolder; newFolderName = "" },
                    modifier = Modifier.testTag("save_as_picker_new_folder_toggle")
                ) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Folder", fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold)
                }
            }

            if (showCreateFolder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        singleLine = true,
                        label = { Text("Subfolder name") },
                        placeholder = { Text("e.g., Reports 2026") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newFolderName.trim()
                            if (clean.isNotEmpty()) {
                                val nextRel = if (selectedFolder.isEmpty()) clean else "$selectedFolder/$clean"
                                onCreateFolder(selectedFolder, clean)
                                selectedFolder = nextRel
                                showCreateFolder = false
                                newFolderName = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Add", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = p.divider)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(sortedFolders, key = { it.ifEmpty { "__root__" } }) { folder ->
                    val active = folder == selectedFolder
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accent.copy(alpha = 0.14f) else Color.Transparent)
                            .border(
                                width = if (active) 0.9.dp else 0.dp,
                                color = if (active) accent.copy(alpha = 0.55f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedFolder = folder }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = if (active) accent else p.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = folder.ifEmpty { "App Workspace (Root)" },
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) accent else p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (active) {
                            Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = p.textSecondary)
                }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = {
                        onConfirm(title.trim().ifBlank { initialTitle }, selectedFolder)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("save_as_picker_confirm_btn")
                ) {
                    Text("Save Here", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
