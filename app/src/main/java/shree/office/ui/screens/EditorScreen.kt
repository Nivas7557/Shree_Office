package shree.office.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.config.AppConfig
import shree.office.config.EditorSettings
import shree.office.core.NativeEngine
import shree.office.data.DocumentRepository
import shree.office.ui.components.ThumbZoneRibbon
import shree.office.ui.theme.GlossyTheme
import java.io.File

@Composable
fun EditorScreen(
    file: File,
    repository: DocumentRepository,
    onBack: () -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var tfv by remember { mutableStateOf(TextFieldValue(repository.readContent(file))) }
    val undoStack = remember { mutableStateListOf<String>() }
    val redoStack = remember { mutableStateListOf<String>() }

    var settings by remember { mutableStateOf(EditorSettings()) }
    var isBold by remember { mutableStateOf(false) }
    var isItalic by remember { mutableStateOf(false) }
    var isUnderline by remember { mutableStateOf(false) }
    var isStrike by remember { mutableStateOf(false) }
    var textAlign by remember { mutableStateOf(TextAlign.Start) }
    var formatPainterActive by remember { mutableStateOf(false) }

    var showFindDialog by remember { mutableStateOf(false) }
    var showTableDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }

    // C++ Native Analytics
    val stats = remember(tfv.text) { NativeEngine.analyzeText(tfv.text) }

    LaunchedEffect(tfv.text) {
        repository.saveContent(file, tfv.text)
    }

    BackHandler { onBack() }

    fun updateWithHistory(newText: String) {
        if (newText != tfv.text) {
            undoStack.add(tfv.text)
            if (undoStack.size > AppConfig.MAX_UNDO_HISTORY) undoStack.removeAt(0)
            redoStack.clear()
            tfv = TextFieldValue(newText, TextRange(newText.length))
        }
    }

    fun insertAtCursor(snippet: String) {
        val start = tfv.selection.start.coerceIn(0, tfv.text.length)
        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
        val updated = tfv.text.substring(0, start) + snippet + tfv.text.substring(end)
        undoStack.add(tfv.text)
        tfv = TextFieldValue(updated, TextRange(start + snippet.length))
    }

    // Resolve Reference-based Settings
    val activeFontFamily = AppConfig.FONT_FAMILIES[settings.fontFamilyIndex].second
    val activeMargin = AppConfig.MARGIN_PRESETS[settings.marginIndex].second
    val activeLineSpacing = AppConfig.LINE_SPACING_PRESETS[settings.lineSpacingIndex].second
    val rawTextColor = AppConfig.TEXT_COLORS[settings.textColorIndex].second
    val activeHighlight = AppConfig.HIGHLIGHT_COLORS[settings.highlightColorIndex].second

    val paperBg = if (settings.isDarkPaper) GlossyTheme.DarkPaper else GlossyTheme.LightPaper
    val effectiveTextColor = if (!settings.isDarkPaper && settings.textColorIndex == 0) {
        GlossyTheme.LightPaperInk
    } else rawTextColor

    Column(modifier = Modifier.fillMaxSize().background(GlossyTheme.AmoledBlack)) {
        // Minimal Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GlossyTheme.GlassSurface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.ArrowBackIosNew, null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(file.nameWithoutExtension, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                Text(
                    "${stats[0]} words • ${stats[1]} chars • ${stats[2]} lines",
                    color = GlossyTheme.ElectricCyan,
                    fontSize = 11.sp
                )
            }
            IconButton(
                onClick = {
                    settings = settings.copy(isDarkPaper = !settings.isDarkPaper)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    if (settings.isDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                    null,
                    tint = GlossyTheme.ElectricCyan,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = { showExportDialog = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.IosShare, null, tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }

        // Document Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(paperBg)
                .border(1.dp, GlossyTheme.SpecularBorder, RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(activeMargin)
        ) {
            val decorations = buildList {
                if (isUnderline) add(TextDecoration.Underline)
                if (isStrike) add(TextDecoration.LineThrough)
            }
            BasicTextField(
                value = tfv,
                onValueChange = { incoming ->
                    if (incoming.text != tfv.text) {
                        undoStack.add(tfv.text)
                        if (undoStack.size > AppConfig.MAX_UNDO_HISTORY) undoStack.removeAt(0)
                    }
                    tfv = incoming
                },
                modifier = Modifier.fillMaxSize().defaultMinSize(minHeight = AppConfig.MIN_CANVAS_HEIGHT_DP.dp),
                cursorBrush = SolidColor(GlossyTheme.ElectricCyan),
                textStyle = TextStyle(
                    color = effectiveTextColor,
                    background = activeHighlight,
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp * activeLineSpacing).sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontFamily = activeFontFamily,
                    textAlign = textAlign,
                    textDecoration = TextDecoration.combine(decorations)
                ),
                decorationBox = { innerTextField ->
                    if (tfv.text.isEmpty()) {
                        Text("Start typing in ${AppConfig.APP_NAME}...", color = Color.Gray.copy(0.5f), fontSize = settings.fontSizeSp.sp)
                    }
                    innerTextField()
                }
            )
        }

        // Bottom Thumb-Zone MS Ribbon
        ThumbZoneRibbon(
            settings = settings,
            onSettingsChange = { settings = it },
            isBold = isBold,
            onToggleBold = { isBold = !isBold },
            isItalic = isItalic,
            onToggleItalic = { isItalic = !isItalic },
            isUnderline = isUnderline,
            onToggleUnderline = { isUnderline = !isUnderline },
            isStrike = isStrike,
            onToggleStrike = { isStrike = !isStrike },
            textAlign = textAlign,
            onAlignChange = { textAlign = it },
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            onUndo = {
                if (undoStack.isNotEmpty()) {
                    redoStack.add(tfv.text)
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    tfv = TextFieldValue(prev, TextRange(prev.length))
                }
            },
            onRedo = {
                if (redoStack.isNotEmpty()) {
                    undoStack.add(tfv.text)
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    tfv = TextFieldValue(next, TextRange(next.length))
                }
            },
            formatPainterActive = formatPainterActive,
            onToggleFormatPainter = {
                formatPainterActive = !formatPainterActive
                Toast.makeText(context, if (formatPainterActive) "Format Copied" else "Format Painter Off", Toast.LENGTH_SHORT).show()
            },
            onInsertSnippet = { insertAtCursor(it) },
(it) },
            onCaseTransform = { mode -> updateWithHistory(NativeEngine.transformCase(tfv.text, mode)) },
            onOpenTableDialog = { showTableDialog = true },
            onOpenFindDialog = { showFindDialog = true },
            onReadAloud = { onSpeak(tfv.text.ifBlank { "Document is empty" }) }
        )
    }

    // Table Generator Dialog
    if (showTableDialog) {
        var rows by remember { mutableIntStateOf(3) }
        var cols by remember { mutableIntStateOf(3) }
        AlertDialog(
            onDismissRequest = { showTableDialog = false },
            containerColor = GlossyTheme.DialogSurface,
            title = { Text("Insert Table", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Rows: $rows", color = Color.White)
                        Row {
                            TextButton(onClick = { if (rows > 1) rows-- }) {
                                Text("-", color = GlossyTheme.ElectricCyan, fontSize = 20.sp)
                            }
                            TextButton(onClick = { if (rows < 10) rows++ }) {
                                Text("+", color = GlossyTheme.ElectricCyan, fontSize = 20.sp)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Columns: $cols", color = Color.White)
                        Row {
                            TextButton(onClick = { if (cols > 1) cols-- }) {
                                Text("-", color = GlossyTheme.ElectricCyan, fontSize = 20.sp)
                            }
                            TextButton(onClick = { if (cols < 6) cols++ }) {
                                Text("+", color = GlossyTheme.ElectricCyan, fontSize = 20.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sb = StringBuilder("\n")
                    for (r in 0 until rows) {
                        sb.append("| ")
                        for (c in 0 until cols) sb.append("Cell | ")
                        sb.append("\n")
                        if (r == 0) {
                            sb.append("|")
                            for (c in 0 until cols) sb.append("------|")
                            sb.append("\n")
                        }
                    }
                    insertAtCursor(sb.toString())
                    showTableDialog = false
                }) { Text("Insert", color = GlossyTheme.ElectricCyan, fontWeight = FontWeight.Bold) }
            }
        )
    }

    // C++ Find & Replace Dialog
    if (showFindDialog) {
        var findQuery by remember { mutableStateOf("") }
        var replaceQuery by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFindDialog = false },
            containerColor = GlossyTheme.DialogSurface,
            title = { Text("C++ Find & Replace", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        label = { Text("Find text", color = Color.Gray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        label = { Text("Replace with", color = Color.Gray) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    updateWithHistory(NativeEngine.fastReplaceAll(tfv.text, findQuery, replaceQuery))
                    showFindDialog = false
                }) { Text("Replace All", color = GlossyTheme.ElectricCyan, fontWeight = FontWeight.Bold) }
            }
        )
    }

    // Export Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = GlossyTheme.DialogSurface,
            title = { Text("Export Document", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("Select format to share or save:", color = Color.White.copy(0.75f)) },
            confirmButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    repository.exportAndSharePdf(file.nameWithoutExtension, tfv.text)
                }) { Text("Export PDF", color = GlossyTheme.ElectricCyan, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    repository.exportAndShareDoc(file.nameWithoutExtension, tfv.text)
                }) { Text("Export .DOC", color = GlossyTheme.NeonViolet, fontWeight = FontWeight.Bold) }
            }
        )
    }
}
