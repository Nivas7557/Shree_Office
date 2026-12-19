package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.*
import shree.office.ui.components.ColorSwatchRow
import shree.office.ui.components.SubmenuGrid
import shree.office.ui.components.SubmenuTile
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Dialog for inserting a custom Rows x Columns editable table into a Shree Document
@Composable
fun DocInsertTableDialog(
    onDismiss: () -> Unit,
    onInsert: (rows: Int, cols: Int) -> Unit
) {
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Table") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Rows: $rows", fontWeight = FontWeight.Medium)
                    Row {
                        OutlinedButton(onClick = { if (rows > 1) rows-- }) { Text("-") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { if (rows < 15) rows++ }) { Text("+") }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Columns: $cols", fontWeight = FontWeight.Medium)
                    Row {
                        OutlinedButton(onClick = { if (cols > 1) cols-- }) { Text("-") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { if (cols < 8) cols++ }) { Text("+") }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onInsert(rows, cols); onDismiss() }) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Dialog for configuring text color and highlight background color on the selected document block
@Composable
fun DocColorPickerDialog(
    currentTextHex: String,
    currentHighlightHex: String,
    onDismiss: () -> Unit,
    onApply: (textHex: String, highlightHex: String) -> Unit
) {
    var textHex by remember { mutableStateOf(currentTextHex) }
    var highlightHex by remember { mutableStateOf(currentHighlightHex) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text & Highlight Colors") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Font Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ColorSwatchRow(selectedHex = textHex, onSelectHex = { textHex = it })
                Text("Highlight Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                ColorSwatchRow(selectedHex = highlightHex, onSelectHex = { highlightHex = it })
            }
        },
        confirmButton = {
            Button(onClick = { onApply(textHex, highlightHex); onDismiss() }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Dialog for document-wide Find & Replace with live match count and case-sensitivity toggle
@Composable
fun DocFindReplaceDialog(
    doc: DocDocument,
    onDismiss: () -> Unit,
    onReplaceAll: (find: String, replace: String, matchCase: Boolean) -> Unit
) {
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }

    // Counts matching occurrences across all blocks and table cells
    val matchCount = remember(find, matchCase, doc.blocks) {
        if (find.isEmpty()) 0
        else {
            val allText = doc.blocks.joinToString("\n") { blk ->
                if (blk.type == DocBlockType.TABLE) blk.tableRows.flatten().joinToString(" ") else blk.text
            }
            val regex = Regex(Regex.escape(find), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
            regex.findAll(allText).count()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    label = { Text("Find") },
                    supportingText = { if (find.isNotEmpty()) Text("$matchCount matches found") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    label = { Text("Replace with") },
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = matchCase, onCheckedChange = { matchCase = it })
                    Text("Match exact case", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = find.isNotEmpty() && matchCount > 0,
                onClick = { onReplaceAll(find, replace, matchCase); onDismiss() }
            ) { Text("Replace All ($matchCount)") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Dialog for configuring Header, Footer, Watermark, Paper Size, Page Border, Page Numbers, and Orientation
@Composable
fun DocPageSetupDialog(
    setup: PageSetup,
    onDismiss: () -> Unit,
    onSave: (PageSetup) -> Unit
) {
    var header by remember { mutableStateOf(setup.headerText) }
    var footer by remember { mutableStateOf(setup.footerText) }
    var watermark by remember { mutableStateOf(setup.watermarkText) }
    var paperSize by remember { mutableStateOf(setup.paperSize) }
    var pageNums by remember { mutableStateOf(setup.showPageNumbers) }
    var pageBorder by remember { mutableStateOf(setup.showPageBorder) }
    var landscape by remember { mutableStateOf(setup.isLandscape) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Page Setup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Paper Size", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                SubmenuGrid {
                    listOf("A4", "Letter", "Legal").forEach { sz ->
                        SubmenuTile(sz, accent = OfficeTokens.DocBlue, active = paperSize == sz) { paperSize = sz }
                    }
                }
                OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text("Header text") }, singleLine = true)
                OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("Footer text") }, singleLine = true)
                OutlinedTextField(value = watermark, onValueChange = { watermark = it }, label = { Text("Watermark (e.g., CONFIDENTIAL)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Show Page Numbers", fontSize = 13.sp)
                    Switch(checked = pageNums, onCheckedChange = { pageNums = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Page Border Frame", fontSize = 13.sp)
                    Switch(checked = pageBorder, onCheckedChange = { pageBorder = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Landscape Orientation", fontSize = 13.sp)
                    Switch(checked = landscape, onCheckedChange = { landscape = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    setup.copy(
                        headerText = header,
                        footerText = footer,
                        watermarkText = watermark,
                        paperSize = paperSize,
                        showPageNumbers = pageNums,
                        showPageBorder = pageBorder,
                        isLandscape = landscape
                    )
                )
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Word Insert -> Hyperlink dialog for attaching clickable web links to a block
@Composable
fun DocHyperlinkDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    var url by remember { mutableStateOf(currentUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Hyperlink") },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Web address (URL)") },
                placeholder = { Text("https://example.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                val cleaned = url.trim()
                val normalized = if (cleaned.isNotEmpty() && !cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
                    "https://$cleaned"
                } else cleaned
                onSave(normalized.ifEmpty { null })
                onDismiss()
            }) { Text("Apply Link") }
        },
        dismissButton = {
            Row {
                if (currentUrl.isNotBlank()) {
                    TextButton(onClick = { onSave(null); onDismiss() }) { Text("Remove", color = OfficeTokens.DangerRed) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

// MS Word Insert -> Symbol & Math Equation Character Picker
@Composable
fun DocSymbolsDialog(
    onDismiss: () -> Unit,
    onInsertSymbol: (String) -> Unit
) {
    val symbols = remember {
        listOf(
            "©", "®", "™", "₹", "$", "€", "£", "¥",
            "±", "×", "÷", "≠", "≤", "≥", "≈", "∞",
            "√", "π", "∑", "∆", "°", "α", "β", "θ",
            "→", "←", "↑", "↓", "✓", "✗", "★", "§", "¶", "•"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Symbol & Math") },
        text = {
            SubmenuGrid {
                symbols.forEach { sym ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .clickable { onInsertSymbol(sym); onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(sym, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Detailed MS Word Review -> Word Count & Document Statistics dialog
@Composable
fun DocWordCountDialog(
    doc: DocDocument,
    onDismiss: () -> Unit
) {
    val metrics = remember(doc.blocks) {
        var words = 0
        var charsWithSpaces = 0
        var charsNoSpaces = 0
        var sentences = 0
        var tables = 0
        var headings = 0
        fun scan(s: String) {
            charsWithSpaces += s.length
            var inWord = false
            for (ch in s) {
                if (!ch.isWhitespace()) charsNoSpaces++
                if (ch == '.' || ch == '!' || ch == '?') sentences++
                if (ch.isWhitespace()) inWord = false
                else if (!inWord) { words++; inWord = true }
            }
        }
        doc.blocks.forEach { blk ->
            when (blk.type) {
                DocBlockType.TABLE -> {
                    tables++
                    blk.tableRows.forEach { row -> row.forEach { scan(it) } }
                }
                DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3 -> {
                    headings++
                    scan(blk.text)
                }
                else -> scan(blk.text)
            }
        }
        val readMin = ((words + 199) / 200).coerceAtLeast(1)
        val speakMin = ((words + 129) / 130).coerceAtLeast(1)
        listOf(
            "Words" to "$words",
            "Characters (with spaces)" to "$charsWithSpaces",
            "Characters (no spaces)" to "$charsNoSpaces",
            "Paragraphs / Blocks" to "${doc.blocks.size}",
            "Sentences (approx.)" to "${sentences.coerceAtLeast(if (words > 0) 1 else 0)}",
            "Headings" to "$headings",
            "Tables" to "$tables",
            "Estimated Reading Time" to "$readMin min",
            "Estimated Speaking Time" to "$speakMin min"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Word Count & Statistics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { (label, value) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Word Review -> Track Changes revision history dialog with Accept All / Clear
@Composable
fun DocTrackChangesDialog(
    enabled: Boolean,
    revisions: List<DocRevision>,
    onToggleEnabled: () -> Unit,
    onAcceptAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Track Changes (${revisions.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Track Edits Automatically", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Switch(checked = enabled, onCheckedChange = { onToggleEnabled() })
                }
                HorizontalDivider()
                if (revisions.isEmpty()) {
                    Text("No recorded revisions yet. Enable Track Changes to log formatting and structural edits.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(revisions.asReversed(), key = { it.id }) { rev ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = OfficeTokens.DocBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rev.summary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    Text("${rev.author} • ${fmt.format(Date(rev.timestamp))}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (revisions.isNotEmpty()) {
                Button(onClick = { onAcceptAll(); onDismiss() }) { Text("Accept All") }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            if (revisions.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

// Review Comments dialog showing annotations attached to document blocks with Add & Resolve controls
@Composable
fun DocCommentsDialog(
    comments: List<DocComment>,
    activeBlockId: String?,
    onDismiss: () -> Unit,
    onAddComment: (blockId: String, message: String) -> Unit,
    onToggleResolve: (commentId: String) -> Unit,
    onDeleteComment: (commentId: String) -> Unit
) {
    var newNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review Comments (${comments.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeBlockId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newNote,
                            onValueChange = { newNote = it },
                            placeholder = { Text("Add comment on selected block...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = newNote.isNotBlank(),
                            onClick = {
                                onAddComment(activeBlockId, newNote.trim())
                                newNote = ""
                            }
                        ) { Text("Add") }
                    }
                }
                if (comments.isEmpty()) {
                    Text("No comments yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(comments, key = { it.id }) { cmt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Comment, contentDescription = null, tint = if (cmt.resolved) OfficeTokens.SheetGreen else OfficeTokens.DocBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cmt.message, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(if (cmt.resolved) "Resolved" else "Open • ${cmt.author}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onToggleResolve(cmt.id) }) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Toggle Resolve", tint = if (cmt.resolved) OfficeTokens.SheetGreen else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDeleteComment(cmt.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Comment", tint = OfficeTokens.DangerRed)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

// Document Outline / Heading Navigation dialog to jump immediately to any Title or Heading block
@Composable
fun DocOutlineDialog(
    blocks: List<DocBlock>,
    onDismiss: () -> Unit,
    onJumpToBlock: (String) -> Unit
) {
    val headings = remember(blocks) {
        blocks.filter {
            it.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3) &&
                it.text.isNotBlank()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Document Outline") },
        text = {
            if (headings.isEmpty()) {
                Text("Add Title or Heading blocks to build a navigable outline.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    headings.forEach { h ->
                        val indent = when (h.type) {
                            DocBlockType.HEADING_2 -> 12.dp
                            DocBlockType.HEADING_3 -> 24.dp
                            else -> 0.dp
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onJumpToBlock(h.id); onDismiss() }
                                .padding(start = indent + 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(h.type.label, fontSize = 10.sp, color = OfficeTokens.DocBlue, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text(h.text, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
