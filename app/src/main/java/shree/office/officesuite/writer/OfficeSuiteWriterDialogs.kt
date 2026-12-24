package shree.office.officesuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocComment
import shree.office.model.DocDocument
import shree.office.model.HorizontalAlign
import shree.office.model.PageSetup
import shree.office.model.TextFormatStyle

@Composable
fun WsWriterFindReplaceDialog(
    doc: DocDocument,
    initialMode: String, // "FIND", "REPLACE", "GOTO"
    totalPages: Int,
    onDismiss: () -> Unit,
    onQueryChange: (String) -> Unit,
    onJumpToBlock: (Int) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onReplaceAll: (String, String) -> Unit
) {
    val p = LocalWsPalette.current
    var mode by remember { mutableStateOf(initialMode) }
    var findTxt by remember { mutableStateOf("") }
    var replTxt by remember { mutableStateOf("") }
    var pageTxt by remember { mutableStateOf("1") }
    val matches = remember(doc, findTxt) {
        if (findTxt.isBlank()) emptyList()
        else doc.blocks.mapIndexedNotNull { idx, b ->
            if (b.text.contains(findTxt, ignoreCase = true)) idx to b.text.take(64) else null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Navigation & Find", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("FIND" to "Find", "REPLACE" to "Replace", "GOTO" to "Go To").forEach { (k, lbl) ->
                        val sel = mode == k
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                .background(if (sel) p.writerBlue else p.inputBg)
                                .clickable { mode = k }.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.White else p.textPrimary)
                        }
                    }
                }
                if (mode == "GOTO") {
                    OutlinedTextField(
                        value = pageTxt,
                        onValueChange = { pageTxt = it.filter(Char::isDigit) },
                        label = { Text("Page Number (1–$totalPages)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = findTxt,
                        onValueChange = { findTxt = it; onQueryChange(it) },
                        label = { Text("Find text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mode == "REPLACE") {
                        OutlinedTextField(
                            value = replTxt,
                            onValueChange = { replTxt = it },
                            label = { Text("Replace with") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (findTxt.isNotBlank()) {
                        Text("${matches.size} match(es) found", fontSize = 11.sp, color = p.writerBlue, fontWeight = FontWeight.SemiBold)
                        LazyColumn(modifier = Modifier.heightIn(max = 140.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            items(matches) { (idx, preview) ->
                                Text(
                                    "¶${idx + 1}: $preview",
                                    fontSize = 11.5.sp,
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(p.inputBg).clickable { onJumpToBlock(idx); onDismiss() }.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue),
                onClick = {
                    when (mode) {
                        "GOTO" -> { onJumpToPage((pageTxt.toIntOrNull() ?: 1).coerceIn(1, totalPages)); onDismiss() }
                        "REPLACE" -> { if (findTxt.isNotBlank()) onReplaceAll(findTxt, replTxt); onDismiss() }
                        else -> { matches.firstOrNull()?.let { onJumpToBlock(it.first) }; onDismiss() }
                    }
                }
            ) {
                Text(when (mode) { "GOTO" -> "Go To"; "REPLACE" -> "Replace All"; else -> "Find Next" })
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WsWriterParagraphDialog(
    style: TextFormatStyle,
    onDismiss: () -> Unit,
    onApply: (TextFormatStyle) -> Unit
) {
    val p = LocalWsPalette.current
    var leftInd by remember { mutableStateOf(style.leftIndentDp.toInt().toString()) }
    var rightInd by remember { mutableStateOf(style.rightIndentDp.toInt().toString()) }
    var firstLine by remember { mutableStateOf(style.firstLineIndentDp.toString()) }
    var spBefore by remember { mutableStateOf(style.spaceBeforeDp.toInt().toString()) }
    var spAfter by remember { mutableStateOf(style.spaceAfterDp.toString()) }
    var lineSp by remember { mutableStateOf(style.lineSpacing.toString()) }
    var align by remember { mutableStateOf(style.align) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Paragraph — Indents & Spacing", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Alignment", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HorizontalAlign.entries.forEach { a ->
                        val sel = align == a
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                                .background(if (sel) p.writerBlue else p.inputBg)
                                .clickable { align = a }.padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(a.name.take(4), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = if (sel) Color.White else p.textPrimary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(leftInd, { leftInd = it.filter(Char::isDigit) }, label = { Text("Left (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(rightInd, { rightInd = it.filter(Char::isDigit) }, label = { Text("Right (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(firstLine, { firstLine = it.filter(Char::isDigit) }, label = { Text("First Line Indent (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(spBefore, { spBefore = it.filter(Char::isDigit) }, label = { Text("Before (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(spAfter, { spAfter = it.filter(Char::isDigit) }, label = { Text("After (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(lineSp, { lineSp = it }, label = { Text("Line Spacing (e.g. 1.15, 1.5, 2.0)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue),
                onClick = {
                    onApply(
                        style.copy(
                            align = align,
                            leftIndentDp = (leftInd.toFloatOrNull() ?: 0f).coerceIn(0f, 120f),
                            rightIndentDp = (rightInd.toFloatOrNull() ?: 0f).coerceIn(0f, 120f),
                            firstLineIndentDp = (firstLine.toIntOrNull() ?: 0).coerceIn(0, 80),
                            spaceBeforeDp = (spBefore.toFloatOrNull() ?: 0f).coerceIn(0f, 60f),
                            spaceAfterDp = (spAfter.toIntOrNull() ?: 6).coerceIn(0, 48),
                            lineSpacing = (lineSp.toFloatOrNull() ?: 1.15f).coerceIn(0.9f, 3.0f)
                        )
                    )
                    onDismiss()
                }
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WsWriterPageSetupDialog(
    setup: PageSetup,
    onDismiss: () -> Unit,
    onApply: (PageSetup) -> Unit
) {
    val p = LocalWsPalette.current
    var top by remember { mutableStateOf((setup.customMarginTopDp ?: 30f).toInt().toString()) }
    var bottom by remember { mutableStateOf((setup.customMarginBottomDp ?: 30f).toInt().toString()) }
    var left by remember { mutableStateOf((setup.customMarginLeftDp ?: 36f).toInt().toString()) }
    var right by remember { mutableStateOf((setup.customMarginRightDp ?: 36f).toInt().toString()) }
    var landscape by remember { mutableStateOf(setup.isLandscape) }
    var paper by remember { mutableStateOf(setup.paperSize) }
    var cols by remember { mutableIntStateOf(setup.columnCount) }
    var pageBorder by remember { mutableStateOf(setup.showPageBorder) }
    var lineNums by remember { mutableStateOf(setup.showLineNumbers) }
    var differentFirst by remember { mutableStateOf(setup.differentFirstPage) }
    var watermark by remember { mutableStateOf(setup.watermarkText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Page Setup & Custom Margins", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Paper Size", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    WsWriterPaperSpecs.forEach { (sz, _, _) ->
                        val sel = paper.equals(sz, true)
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (sel) p.writerBlue else p.inputBg).clickable { paper = sz }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                            Text(sz, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (sel) Color.White else p.textPrimary)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (!landscape) p.writerBlue else p.inputBg).clickable { landscape = false }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                        Text("Portrait", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (!landscape) Color.White else p.textPrimary)
                    }
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(7.dp)).background(if (landscape) p.writerBlue else p.inputBg).clickable { landscape = true }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                        Text("Landscape", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (landscape) Color.White else p.textPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(top, { top = it.filter(Char::isDigit) }, label = { Text("Top (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(bottom, { bottom = it.filter(Char::isDigit) }, label = { Text("Bottom") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(left, { left = it.filter(Char::isDigit) }, label = { Text("Left (dp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(right, { right = it.filter(Char::isDigit) }, label = { Text("Right") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Columns:", fontSize = 11.5.sp, color = p.textSecondary)
                    listOf(1, 2, 3).forEach { c ->
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (cols == c) p.writerBlue else p.inputBg).clickable { cols = c }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                            Text("$c", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (cols == c) Color.White else p.textPrimary)
                        }
                    }
                }
                HorizontalDivider(color = p.divider)
                // Desktop Page Layout flags: page border, line numbers, different first page, and watermark
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Page Border", fontSize = 12.sp, color = p.textPrimary)
                    Switch(checked = pageBorder, onCheckedChange = { pageBorder = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Line Numbers", fontSize = 12.sp, color = p.textPrimary)
                    Switch(checked = lineNums, onCheckedChange = { lineNums = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Different First Page Header/Footer", fontSize = 12.sp, color = p.textPrimary)
                    Switch(checked = differentFirst, onCheckedChange = { differentFirst = it })
                }
                OutlinedTextField(
                    value = watermark,
                    onValueChange = { watermark = it },
                    label = { Text("Watermark (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue), onClick = {
                onApply(
                    setup.copy(
                        paperSize = paper,
                        isLandscape = landscape,
                        columnCount = cols,
                        showPageBorder = pageBorder,
                        showLineNumbers = lineNums,
                        differentFirstPage = differentFirst,
                        watermarkText = watermark.trim(),
                        customMarginTopDp = (top.toFloatOrNull() ?: 30f).coerceIn(12f, 90f),
                        customMarginBottomDp = (bottom.toFloatOrNull() ?: 30f).coerceIn(12f, 90f),
                        customMarginLeftDp = (left.toFloatOrNull() ?: 36f).coerceIn(12f, 80f),
                        customMarginRightDp = (right.toFloatOrNull() ?: 36f).coerceIn(12f, 80f)
                    )
                )
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WsWriterHeaderFooterDialog(
    setup: PageSetup,
    docTitle: String,
    onDismiss: () -> Unit,
    onApplyExtended: ((PageSetup) -> Unit)? = null,
    onApply: (header: String, footer: String, showPageNums: Boolean) -> Unit
) {
    val p = LocalWsPalette.current
    var header by remember { mutableStateOf(setup.headerText) }
    var footer by remember { mutableStateOf(setup.footerText) }
    var pageNums by remember { mutableStateOf(setup.showPageNumbers) }
    var differentFirst by remember { mutableStateOf(setup.differentFirstPage) }
    var firstHeader by remember { mutableStateOf(setup.firstPageHeaderText) }
    var firstFooter by remember { mutableStateOf(setup.firstPageFooterText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Header, Footer & Page Numbers", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Quick Header Presets", fontSize = 11.sp, color = p.textSecondary, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Title" to docTitle, "Confidential" to "CONFIDENTIAL — INTERNAL", "Official" to "Government Proposal").forEach { (lbl, v) ->
                        OutlinedButton(onClick = { header = v }) { Text(lbl, fontSize = 10.5.sp) }
                    }
                }
                OutlinedTextField(header, { header = it }, label = { Text("Header text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(footer, { footer = it }, label = { Text("Footer text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Page Numbers (Page X of Y)", fontSize = 12.sp, color = p.textPrimary)
                    Switch(checked = pageNums, onCheckedChange = { pageNums = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Different First Page", fontSize = 12.sp, color = p.textPrimary)
                    Switch(checked = differentFirst, onCheckedChange = { differentFirst = it })
                }
                // Show dedicated first-page header/footer inputs when enabled
                if (differentFirst) {
                    OutlinedTextField(firstHeader, { firstHeader = it }, label = { Text("First-page Header") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(firstFooter, { firstFooter = it }, label = { Text("First-page Footer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue), onClick = {
                if (onApplyExtended != null) {
                    onApplyExtended(
                        setup.copy(
                            headerText = header,
                            footerText = footer,
                            showPageNumbers = pageNums,
                            differentFirstPage = differentFirst,
                            firstPageHeaderText = firstHeader,
                            firstPageFooterText = firstFooter
                        )
                    )
                } else {
                    onApply(header, footer, pageNums)
                }
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WsWriterWatermarkDialog(
    current: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember { mutableStateOf(current) }
    val presets = listOf("CONFIDENTIAL", "DRAFT", "DO NOT COPY", "SAMPLE", "URGENT", "APPROVED")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Page Watermark", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    presets.forEach { pr ->
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(if (text == pr) p.writerBlue else p.inputBg).clickable { text = pr }.padding(horizontal = 9.dp, vertical = 6.dp)) {
                            Text(pr, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (text == pr) Color.White else p.textPrimary)
                        }
                    }
                }
                OutlinedTextField(text, { text = it }, label = { Text("Custom watermark text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue), onClick = { onApply(text.trim()); onDismiss() }) { Text("Apply") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onApply(""); onDismiss() }) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun WsWriterInsertTableDialog(
    onDismiss: () -> Unit,
    onInsert: (rows: Int, cols: Int) -> Unit
) {
    val p = LocalWsPalette.current
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Insert Table ($rows × $cols)", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                for (r in 1..6) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 1..6) {
                            val hit = r <= rows && c <= cols
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (hit) p.writerBlue.copy(alpha = 0.25f) else p.inputBg)
                                    .border(1.dp, if (hit) p.writerBlue else p.divider, RoundedCornerShape(3.dp))
                                    .clickable { rows = r; cols = c }
                            )
                        }
                    }
                }
                Text("Tap grid to choose size", fontSize = 11.sp, color = p.textMuted)
            }
        },
        confirmButton = {
            Button(colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue), onClick = { onInsert(rows, cols); onDismiss() }) { Text("Insert $rows×$cols") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun WsWriterEquationDialog(
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var custom by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Equation Gallery", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(WsWriterEquations) { eq ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.inputBg).clickable { onInsert(eq.formula); onDismiss() }.padding(9.dp)
                        ) {
                            Text(eq.formula, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Serif, color = p.textPrimary)
                            Text("${eq.name} — ${eq.description}", fontSize = 10.sp, color = p.textMuted)
                        }
                    }
                }
                OutlinedTextField(custom, { custom = it }, label = { Text("Or enter custom equation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = custom.isNotBlank(), onClick = { onInsert(custom); onDismiss() }) { Text("Insert Custom") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WsWriterSymbolDialog(
    onDismiss: () -> Unit,
    onInsert: (String) -> Unit
) {
    val p = LocalWsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Insert Symbol", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 290.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WsWriterSymbolGroups) { (group, syms) ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(group, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            syms.forEach { sym ->
                                Box(
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(p.inputBg).border(0.7.dp, p.divider, RoundedCornerShape(6.dp)).clickable { onInsert(sym); onDismiss() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(sym, fontSize = 15.sp, color = p.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WsWriterEditorReportDialog(
    report: WsEditorReport,
    onDismiss: () -> Unit,
    onJumpToBlock: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Editor — Proofing & Stats", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    StatMiniBox("Words", "${report.wordCount}", Modifier.weight(1f))
                    StatMiniBox("Chars", "${report.charCount}", Modifier.weight(1f))
                    StatMiniBox("Read", "${report.readingMinutes}m", Modifier.weight(1f))
                }
                Text("Paragraphs: ${report.paragraphCount}  •  Sentences: ${report.sentenceCount}  •  Tone: ${report.readabilityLabel}", fontSize = 11.sp, color = p.textSecondary)
                HorizontalDivider(color = p.divider)
                if (report.issues.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                        Text("No spacing, capitalization, or repetition issues found!", fontSize = 12.sp, color = p.textPrimary)
                    }
                } else {
                    Text("Suggestions (${report.issues.size})", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.writerBlue)
                    LazyColumn(modifier = Modifier.heightIn(max = 170.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(report.issues) { iss ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(p.inputBg).clickable { onJumpToBlock(iss.blockIndex); onDismiss() }.padding(8.dp)
                            ) {
                                Text("¶${iss.blockIndex + 1} • ${iss.kind}: ${iss.message}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Tip: ${iss.suggestion}", fontSize = 10.sp, color = p.textMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun StatMiniBox(label: String, value: String, modifier: Modifier = Modifier) {
    val p = LocalWsPalette.current
    Column(modifier.clip(RoundedCornerShape(8.dp)).background(p.writerPillBg).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.writerBlue)
        Text(label, fontSize = 10.sp, color = p.textSecondary)
    }
}

@Composable
fun WsWriterNavPaneDialog(
    blocks: List<DocBlock>,
    onDismiss: () -> Unit,
    onJumpToBlock: (Int) -> Unit
) {
    val p = LocalWsPalette.current
    val headings = remember(blocks) {
        blocks.mapIndexedNotNull { idx, b ->
            if (b.type in listOf(DocBlockType.TITLE, DocBlockType.SUBTITLE, DocBlockType.HEADING_1, DocBlockType.HEADING_2, DocBlockType.HEADING_3)) {
                idx to b
            } else null
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Navigation Pane (Outline)", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            if (headings.isEmpty()) {
                Text("Apply Title or Heading styles to see your document outline here.", fontSize = 12.sp, color = p.textMuted)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(headings) { (idx, blk) ->
                        val pad = when (blk.type) {
                            DocBlockType.HEADING_2 -> 12.dp
                            DocBlockType.HEADING_3 -> 24.dp
                            else -> 0.dp
                        }
                        Text(
                            blk.text.ifBlank { blk.type.label },
                            fontSize = 12.sp,
                            fontWeight = if (blk.type in listOf(DocBlockType.TITLE, DocBlockType.HEADING_1)) FontWeight.Bold else FontWeight.Medium,
                            color = p.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(start = pad).clip(RoundedCornerShape(6.dp)).background(p.inputBg).clickable { onJumpToBlock(idx); onDismiss() }.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun WsWriterCommentsDialog(
    comments: List<DocComment>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onJumpToBlockId: (String) -> Unit
) {
    val p = LocalWsPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.elevatedBg,
        title = { Text("Comments (${comments.size})", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp) },
        text = {
            if (comments.isEmpty()) {
                Text("No comments yet. Use Insert → Comment to annotate a paragraph.", fontSize = 12.sp, color = p.textMuted)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(comments, key = { it.id }) { c ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.inputBg).clickable { onJumpToBlockId(c.blockId); onDismiss() }.padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.author, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.writerBlue)
                                Text(c.message, fontSize = 12.sp, color = p.textPrimary)
                            }
                            IconButton(onClick = { onDelete(c.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, "Delete comment", tint = p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
