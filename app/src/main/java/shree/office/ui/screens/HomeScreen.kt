package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.config.AppConfig
import shree.office.ui.theme.GlossyTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeScreen(
    files: List<File>,
    onOpenFile: (File) -> Unit,
    onCreateNew: (String) -> Unit,
    onDeleteFile: (File) -> Unit
) {
    var showNewDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current

    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(AppConfig.APP_NAME, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text(AppConfig.ENGINE_TAG, fontSize = 12.sp, color = GlossyTheme.ElectricCyan)
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(GlossyTheme.GlassCard)
                        .border(1.dp, GlossyTheme.SpecularBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Description, null, tint = GlossyTheme.ElectricCyan)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (files.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.NoteAdd, null, tint = Color.White.copy(0.3f), modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("No documents yet", color = Color.White.copy(0.6f), fontSize = 16.sp)
                        Text("Tap + below with your thumb to create", color = GlossyTheme.ElectricCyan.copy(0.75f), fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(files, key = { it.name }) { file ->
                        val dateStr = remember(file.lastModified()) {
                            SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(file.lastModified()))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(GlossyTheme.CardRadius))
                                .background(GlossyTheme.GlassCard)
                                .border(1.dp, GlossyTheme.SpecularBorder, RoundedCornerShape(GlossyTheme.CardRadius))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenFile(file)
                                }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GlossyTheme.ElectricCyan.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Article, null, tint = GlossyTheme.ElectricCyan)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(file.nameWithoutExtension, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("Edited $dateStr", color = Color.White.copy(0.55f), fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteFile(file) }) {
                                Icon(Icons.Default.DeleteOutline, null, tint = Color.White.copy(0.45f))
                            }
                        }
                    }
                }
            }
        }

        // Thumb-Zone Floating Action Pill
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
                .clip(CircleShape)
                .background(GlossyTheme.AccentGradient)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    newTitle = ""
                    showNewDialog = true
                }
                .padding(horizontal = 28.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, null, tint = GlossyTheme.AmoledBlack)
                Spacer(Modifier.width(8.dp))
                Text("New Word Document", color = GlossyTheme.AmoledBlack, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
        }
    }

    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            containerColor = GlossyTheme.DialogSurface,
            title = { Text("Create Document", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    placeholder = { Text("Document title...", color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = GlossyTheme.ElectricCyan
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNewDialog = false
                    onCreateNew(newTitle)
                }) { Text("Create", color = GlossyTheme.ElectricCyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }
}
