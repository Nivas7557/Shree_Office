package shree.office.officesuite

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Switch
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import shree.office.engine.FormulaCatalog
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalHighContrastOverlayText
import shree.office.ui.components.LocalOverlayTransparencyPct
import shree.office.ui.components.overlaySurfaceAlpha
import shree.office.ui.components.overlayTextShadow
import shree.office.ui.theme.LocalCrystalTheme

// ---------- Shared Dialog Frame ----------
@Composable
fun WsDialogShell(
    title: String,
    onDismiss: () -> Unit,
    accent: Color? = null,
    content: @Composable () -> Unit
) {
    val p = LocalWsPalette.current
    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val highContrastText = LocalHighContrastOverlayText.current
    val overlayAlpha = overlaySurfaceAlpha(transparencyPct)
    val shape = RoundedCornerShape(18.dp)
    val bgColor = if (glassEnabled) {
        p.glassPopoverBg.copy(alpha = overlayAlpha)
    } else {
        p.elevatedBg.copy(alpha = (overlayAlpha + 0.12f).coerceAtMost(0.98f))
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 340.dp)
                .heightIn(max = 480.dp)
                .shadow(14.dp, shape, clip = false)
                .clip(shape)
                .background(bgColor)
                .then(
                    if (glassEnabled) {
                        Modifier
                            .background(crystal.cardGradient)
                            .border(1.dp, crystal.specularRim, shape)
                    } else {
                        Modifier.border(0.9.dp, p.divider, shape)
                    }
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent ?: p.textPrimary,
                    style = androidx.compose.material3.LocalTextStyle.current.copy(
                        shadow = overlayTextShadow(crystal.isDark, transparencyPct, highContrastText)
                    )
                )
                // Reserve a 48dp minimum touch target around the compact close icon for accessibility
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = p.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}

// ---------- Find & Replace Dialog ----------
@Composable
fun WsFindReplaceDialog(
    sheet: WsSheetData,
    initialTabReplace: Boolean = false,
    onDismiss: () -> Unit,
    onJumpToMatch: (Int, Int) -> Unit,
    onReplaceOne: (String, String, String) -> Unit,
    onReplaceAll: (String, String) -> Unit
) {
    val p = LocalWsPalette.current
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var matchIdx by remember { mutableStateOf(0) }

    val matches = remember(query, sheet.cells) {
        if (query.isBlank()) emptyList()
        else sheet.cells.entries
            .filter { it.value.contains(query, ignoreCase = true) }
            .sortedBy { wsParseCellKey(it.key)?.first ?: 0 }
            .map { it.key to it.value }
    }

    WsDialogShell(if (initialTabReplace) "Find & Replace" else "Find in Sheet", onDismiss) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; matchIdx = 0 },
            label = { Text("Find what") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = replacement,
            onValueChange = { replacement = it },
            label = { Text("Replace with (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (query.isBlank()) "Type text to search all cells" else "${matches.size} match(es) found",
            fontSize = 12.sp,
            color = p.textSecondary
        )
        if (matches.isNotEmpty()) {
            matches.take(6).forEachIndexed { idx, (k, v) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (idx == matchIdx % matches.size) p.sheetsPillBg else Color.Transparent)
                        .clickable {
                            matchIdx = idx
                            wsParseCellKey(k)?.let { (r, c) -> onJumpToMatch(r, c) }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(k, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = p.sheetsGreen)
                    Text(v, fontSize = 12.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 8.dp))
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = {
                    if (matches.isNotEmpty()) {
                        val (k, _) = matches[matchIdx % matches.size]
                        wsParseCellKey(k)?.let { (r, c) -> onJumpToMatch(r, c) }
                        matchIdx = (matchIdx + 1) % matches.size
                    }
                },
                enabled = matches.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text("Find Next", fontSize = 12.sp) }
            OutlinedButton(
                onClick = {
                    if (matches.isNotEmpty()) {
                        val (k, _) = matches[matchIdx % matches.size]
                        onReplaceOne(k, query, replacement)
                    }
                },
                enabled = matches.isNotEmpty() && query.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text("Replace", fontSize = 12.sp) }
            Button(
                onClick = { onReplaceAll(query, replacement) },
                enabled = matches.isNotEmpty() && query.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White),
                modifier = Modifier.weight(1f)
            ) { Text("All", fontSize = 12.sp) }
        }
    }
}

// ---------- Searchable Insert Function Picker backed by full FormulaCatalog ----------
@Composable
fun WsInsertFunctionDialog(
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    // Filter the live FormulaCatalog.FUNCTIONS list by category and search query
    val filtered = remember(search, selectedCategory) {
        val trimmed = search.trim()
        FormulaCatalog.FUNCTIONS.filter { info ->
            val matchesCat = selectedCategory == "All" || info.category.equals(selectedCategory, ignoreCase = true)
            val matchesQuery = trimmed.isBlank() ||
                info.name.contains(trimmed, ignoreCase = true) ||
                info.syntax.contains(trimmed, ignoreCase = true) ||
                info.description.contains(trimmed, ignoreCase = true) ||
                info.category.contains(trimmed, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }
    WsDialogShell("Insert Function (fx) — ${FormulaCatalog.FUNCTIONS.size}", onDismiss, accent = p.sheetsGreen) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search SUM, XLOOKUP, PMT, TEXTJOIN...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        // Horizontal category filter chips wired to FormulaCatalog.CATEGORIES
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FormulaCatalog.CATEGORIES.forEach { cat ->
                val active = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) p.sheetsGreen else p.inputBg)
                        .border(0.7.dp, if (active) p.sheetsGreen else p.divider, RoundedCornerShape(6.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Color.White else p.textPrimary
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            Text("No matching functions found.", fontSize = 12.sp, color = p.textMuted)
        } else {
            filtered.forEach { info ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(p.inputBg)
                        .border(0.6.dp, p.divider, RoundedCornerShape(8.dp))
                        .clickable { onPick(info.name); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(info.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.sheetsGreen)
                        Text(info.category, fontSize = 10.sp, color = p.textMuted)
                    }
                    Text(info.syntax, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                    Text(info.description, fontSize = 11.sp, color = p.textSecondary)
                }
            }
        }
    }
}

// ---------- Name Manager Dialog ----------
@Composable
fun WsNameManagerDialog(
    namedRanges: Map<String, String>,
    defaultRef: String,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onJump: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var name by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf(defaultRef) }
    WsDialogShell("Name Manager", onDismiss, accent = p.sheetsGreen) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(value = name, onValueChange = { name = it.replace(" ", "_") }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = ref, onValueChange = { ref = it.uppercase() }, label = { Text("Refers to") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                if (name.isNotBlank() && ref.isNotBlank()) {
                    onAdd(name.trim(), ref.trim())
                    name = ""
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Define Name") }
        if (namedRanges.isEmpty()) {
            Text("No named ranges yet.", fontSize = 12.sp, color = p.textMuted)
        } else {
            namedRanges.forEach { (n, r) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(p.inputBg)
                        .clickable { onJump(r); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(n, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                    Text(r, fontSize = 12.sp, color = p.sheetsGreen)
                    Spacer(Modifier.width(8.dp))
                    // Reserve a 48dp minimum interactive touch area for the delete icon
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { onDelete(n) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = p.dangerRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ---------- Simple Single/Dual Input Dialogs ----------
@Composable
fun WsCommentDialog(
    cellKey: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember { mutableStateOf(initial) }
    WsDialogShell("Comment — $cellKey", onDismiss) {
        OutlinedTextField(value = text, onValueChange = { text = it }, placeholder = { Text("Add note for $cellKey...") }, modifier = Modifier.fillMaxWidth().height(96.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (initial.isNotBlank()) {
                OutlinedButton(onClick = { onSave(""); onDismiss() }) { Text("Delete", color = p.dangerRed) }
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Button(onClick = { onSave(text.trim()); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Save") }
        }
    }
}

@Composable
fun WsHyperlinkDialog(
    cellKey: String,
    initialText: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val p = LocalWsPalette.current
    var label by remember { mutableStateOf(initialText) }
    var url by remember { mutableStateOf(initialUrl.ifBlank { "https://" }) }
    WsDialogShell("Insert Hyperlink — $cellKey", onDismiss) {
        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Display Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL / Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onSave(label.ifBlank { url }, url.trim()); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Apply") }
        }
    }
}

@Composable
fun WsRowColSizeDialog(
    label: String,
    initialDp: Float,
    onDismiss: () -> Unit,
    onApply: (Float) -> Unit
) {
    val p = LocalWsPalette.current
    var valStr by remember { mutableStateOf(initialDp.toInt().toString()) }
    WsDialogShell(label, onDismiss) {
        OutlinedTextField(value = valStr, onValueChange = { valStr = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Size (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onApply(valStr.toFloatOrNull() ?: initialDp); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Apply") }
        }
    }
}

@Composable
fun WsDataValidationDialog(
    cellKey: String,
    initial: WsDataValidation?,
    onDismiss: () -> Unit,
    onApply: (WsDataValidation?) -> Unit
) {
    val p = LocalWsPalette.current
    var mode by remember { mutableStateOf(initial?.type ?: "LIST") }
    var listText by remember { mutableStateOf(initial?.options?.joinToString(", ") ?: "Yes, No, Pending") }
    var minStr by remember { mutableStateOf(initial?.minVal?.toString() ?: "0") }
    var maxStr by remember { mutableStateOf(initial?.maxVal?.toString() ?: "100") }
    WsDialogShell("Data Validation — $cellKey", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { mode = "LIST" }) {
                RadioButton(selected = mode == "LIST", onClick = { mode = "LIST" }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                Text("Dropdown List", fontSize = 12.5.sp, color = p.textPrimary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { mode = "NUMBER" }) {
                RadioButton(selected = mode == "NUMBER", onClick = { mode = "NUMBER" }, colors = RadioButtonDefaults.colors(selectedColor = p.sheetsGreen))
                Text("Number Range", fontSize = 12.5.sp, color = p.textPrimary)
            }
        }
        if (mode == "LIST") {
            OutlinedTextField(value = listText, onValueChange = { listText = it }, label = { Text("Options (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = minStr, onValueChange = { minStr = it }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = maxStr, onValueChange = { maxStr = it }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (initial != null) OutlinedButton(onClick = { onApply(null); onDismiss() }) { Text("Clear", color = p.dangerRed) }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Button(
                onClick = {
                    val rule = if (mode == "LIST") WsDataValidation("LIST", options = listText.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                    else WsDataValidation("NUMBER", minVal = minStr.toDoubleOrNull(), maxVal = maxStr.toDoubleOrNull())
                    onApply(rule)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
            ) { Text("Apply") }
        }
    }
}

@Composable
fun WsGoalSeekDialog(
    defaultFormulaCell: String,
    onDismiss: () -> Unit,
    onSolve: (formulaKey: String, target: Double, inputKey: String) -> Unit
) {
    val p = LocalWsPalette.current
    var fCell by remember { mutableStateOf(defaultFormulaCell) }
    var target by remember { mutableStateOf("100") }
    var iCell by remember { mutableStateOf("A1") }
    WsDialogShell("Goal Seek / Solver", onDismiss, accent = p.sheetsGreen) {
        OutlinedTextField(value = fCell, onValueChange = { fCell = it.uppercase() }, label = { Text("Set formula cell") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("To value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = iCell, onValueChange = { iCell = it.uppercase() }, label = { Text("By changing cell") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val t = target.toDoubleOrNull() ?: return@Button
                    onSolve(fCell.trim(), t, iCell.trim())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
            ) { Text("Solve") }
        }
    }
}

@Composable
fun WsTextToColumnsDialog(
    colLetter: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var delim by remember { mutableStateOf(",") }
    WsDialogShell("Text to Columns — Col $colLetter", onDismiss) {
        Text("Choose delimiter to split values into adjacent columns:", fontSize = 12.sp, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("," to "Comma", ";" to "Semi", " " to "Space", "|" to "Pipe", "\t" to "Tab").forEach { (d, lbl) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (delim == d) p.sheetsPillBg else p.inputBg)
                        .border(0.8.dp, if (delim == d) p.sheetsGreen else p.divider, RoundedCornerShape(6.dp))
                        .clickable { delim = d }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(lbl, fontSize = 12.sp, color = if (delim == d) p.sheetsGreen else p.textPrimary)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onApply(delim); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Split") }
        }
    }
}

@Composable
fun WsAdvancedFilterDialog(
    colLetter: String,
    initialQuery: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var q by remember { mutableStateOf(initialQuery) }
    WsDialogShell("Advanced Filter — Col $colLetter", onDismiss) {
        Text("Enter text to match, or >100 / <50 for numeric filtering:", fontSize = 12.sp, color = p.textSecondary)
        OutlinedTextField(value = q, onValueChange = { q = it }, placeholder = { Text("e.g., >50 or Sales") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onApply(""); onDismiss() }) { Text("Clear", color = p.dangerRed) }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Button(onClick = { onApply(q.trim()); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Filter") }
        }
    }
}

@Composable
fun WsHeaderFooterDialog(
    header: String,
    footer: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    val p = LocalWsPalette.current
    var h by remember { mutableStateOf(header) }
    var f by remember { mutableStateOf(footer) }
    WsDialogShell("Header & Footer", onDismiss) {
        OutlinedTextField(value = h, onValueChange = { h = it }, label = { Text("Header text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = f, onValueChange = { f = it }, label = { Text("Footer text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Visible in Page Layout view mode.", fontSize = 11.sp, color = p.textMuted)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onSave(h.trim(), f.trim()); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Save") }
        }
    }
}

@Composable
fun WsSingleTextDialog(
    title: String,
    label: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember { mutableStateOf(initial) }
    WsDialogShell(title, onDismiss) {
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = { onConfirm(text.trim()); onDismiss() }, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("OK") }
        }
    }
}

@Composable
fun WsEvaluateFormulaDialog(
    cellKey: String,
    raw: String,
    evaluated: String,
    precedents: Set<String>,
    onDismiss: () -> Unit
) {
    val p = LocalWsPalette.current
    WsDialogShell("Evaluate Formula — $cellKey", onDismiss, accent = p.sheetsGreen) {
        Text("Expression:", fontSize = 11.5.sp, color = p.textMuted)
        Text(raw.ifBlank { "(empty)" }, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
        HorizontalDivider(color = p.divider)
        Text("Evaluated Result:", fontSize = 11.5.sp, color = p.textMuted)
        Text(evaluated.ifBlank { "(empty)" }, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.sheetsGreen)
        if (precedents.isNotEmpty()) {
            HorizontalDivider(color = p.divider)
            Text("Referenced cells: ${precedents.joinToString(", ")}", fontSize = 12.sp, color = p.textSecondary)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)) { Text("Close") }
        }
    }
}

@Composable
fun WsErrorCheckDialog(
    errors: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onJump: (String) -> Unit
) {
    val p = LocalWsPalette.current
    WsDialogShell("Formula Error Checking", onDismiss) {
        if (errors.isEmpty()) {
            Text("No formula errors found in this sheet.", fontSize = 13.sp, color = p.sheetsGreen, fontWeight = FontWeight.Medium)
        } else {
            errors.forEach { (k, code) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFEE2E2))
                        .clickable { onJump(k); onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(k, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF991B1B))
                    Text(code, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = Color(0xFFDC2626))
                }
            }
        }
    }
}

// ---------- Real Live Embedded Chart Card (Column, Bar, Line, Pie, Scatter, Area) ----------
@Composable
fun WsChartCard(
    chart: WsEmbeddedChart,
    onChangeType: (WsChartType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val palette = listOf(Color(0xFF107C41), Color(0xFF2563EB), Color(0xFFD97706), Color(0xFFDC2626), Color(0xFF7C3AED), Color(0xFF0D9488))
    val maxV = (chart.values.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
    val sumV = chart.values.sumOf { kotlin.math.abs(it) }.coerceAtLeast(1.0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(p.elevatedBg)
            .border(0.8.dp, p.divider, RoundedCornerShape(10.dp))
            .padding(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(chart.title, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary, modifier = Modifier.weight(1f))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                WsChartType.entries.forEach { t ->
                    val active = t == chart.type
                    Text(
                        text = t.label,
                        fontSize = 10.sp,
                        color = if (active) Color.White else p.textSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (active) p.sheetsGreen else p.hoverBg)
                            .clickable { onChangeType(t) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            // Reserve a 48dp minimum interactive touch area for the chart close button
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "Close chart", tint = p.textMuted, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val n = chart.values.size
            if (n == 0) return@Canvas
            val w = size.width
            val h = size.height
            when (chart.type) {
                WsChartType.COLUMN -> {
                    val slot = w / n
                    val barW = slot * 0.6f
                    chart.values.forEachIndexed { i, v ->
                        val bh = ((v / maxV) * (h - 14f)).toFloat().coerceAtLeast(3f)
                        drawRect(palette[i % palette.size], topLeft = Offset(i * slot + (slot - barW) / 2f, h - bh), size = Size(barW, bh))
                    }
                }
                WsChartType.BAR -> {
                    val slot = h / n
                    val barH = slot * 0.6f
                    chart.values.forEachIndexed { i, v ->
                        val bw = ((v / maxV) * (w - 14f)).toFloat().coerceAtLeast(3f)
                        drawRect(palette[i % palette.size], topLeft = Offset(0f, i * slot + (slot - barH) / 2f), size = Size(bw, barH))
                    }
                }
                WsChartType.LINE, WsChartType.AREA -> {
                    val step = if (n > 1) w / (n - 1) else w
                    val pts = chart.values.mapIndexed { i, v ->
                        Offset(i * step, h - ((v / maxV) * (h - 16f)).toFloat() - 6f)
                    }
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    if (chart.type == WsChartType.AREA) {
                        val area = Path().apply {
                            addPath(path)
                            lineTo(pts.last().x, h)
                            lineTo(pts.first().x, h)
                            close()
                        }
                        drawPath(area, Color(0x33107C41))
                    }
                    drawPath(path, Color(0xFF107C41), style = Stroke(width = 3f))
                    pts.forEach { drawCircle(Color(0xFF107C41), radius = 4f, center = it) }
                }
                WsChartType.SCATTER -> {
                    val step = if (n > 1) w / (n - 1) else w / 2f
                    chart.values.forEachIndexed { i, v ->
                        val x = i * step
                        val y = h - ((v / maxV) * (h - 16f)).toFloat() - 6f
                        drawCircle(palette[i % palette.size], radius = 6f, center = Offset(x, y))
                    }
                }
                WsChartType.PIE -> {
                    val diam = minOf(w, h) - 8f
                    val topLeft = Offset((w - diam) / 2f, (h - diam) / 2f)
                    var start = -90f
                    chart.values.forEachIndexed { i, v ->
                        val sweep = ((kotlin.math.abs(v) / sumV) * 360.0).toFloat()
                        drawArc(palette[i % palette.size], startAngle = start, sweepAngle = sweep, useCenter = true, topLeft = topLeft, size = Size(diam, diam))
                        start += sweep
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chart.labels.forEachIndexed { i, lbl ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(palette[i % palette.size]))
                    Text("$lbl (${chart.values.getOrNull(i)?.toInt() ?: 0})", fontSize = 10.sp, color = p.textSecondary)
                }
            }
        }
    }
}

// Compact Crystal Glass Format Cells Dialog launched from Hybrid Cell Menu
@Composable
fun WsFormatCellsDialog(
    cellKey: String,
    initial: WsCellStyle,
    onDismiss: () -> Unit,
    onApply: (WsCellStyle) -> Unit
) {
    val p = LocalWsPalette.current
    var numberFormat by remember { mutableStateOf(initial.numberFormat) }
    var hAlign by remember { mutableStateOf(initial.hAlign) }
    var vAlign by remember { mutableStateOf(initial.vAlign) }
    var borderMode by remember { mutableStateOf(initial.borderMode) }
    var wrapText by remember { mutableStateOf(initial.wrapText) }
    var fontSize by remember { mutableStateOf(initial.fontSize) }

    WsDialogShell("Format Cells — $cellKey", onDismiss, accent = p.sheetsGreen) {
        Text("Number Format", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf("General", "Number", "Currency", "Percent", "Date").forEach { fmt ->
                val sel = numberFormat.equals(fmt, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.16f) else p.inputBg)
                        .border(0.7.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                        .clickable { numberFormat = fmt }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(fmt, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.sheetsGreen else p.textPrimary)
                }
            }
        }

        Text("Horizontal Alignment", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(WsHAlign.LEFT to "Left", WsHAlign.CENTER to "Center", WsHAlign.RIGHT to "Right").forEach { (al, lbl) ->
                val sel = hAlign == al
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.16f) else p.inputBg)
                        .border(0.7.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                        .clickable { hAlign = al }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.sheetsGreen else p.textPrimary)
                }
            }
        }

        Text("Vertical Alignment", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(WsVAlign.TOP to "Top", WsVAlign.MIDDLE to "Middle", WsVAlign.BOTTOM to "Bottom").forEach { (al, lbl) ->
                val sel = vAlign == al
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.16f) else p.inputBg)
                        .border(0.7.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                        .clickable { vAlign = al }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.sheetsGreen else p.textPrimary)
                }
            }
        }

        Text("Borders", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                WsBorderMode.NONE to "None",
                WsBorderMode.ALL to "All",
                WsBorderMode.THICK_BOX to "Box",
                WsBorderMode.BOTTOM to "Bottom"
            ).forEach { (bm, lbl) ->
                val sel = borderMode == bm
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (sel) p.sheetsGreen.copy(alpha = 0.16f) else p.inputBg)
                        .border(0.7.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(7.dp))
                        .clickable { borderMode = bm }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.sheetsGreen else p.textPrimary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Size:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                listOf(10, 11, 12, 14, 16).forEach { sz ->
                    val sel = fontSize == sz
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (sel) p.sheetsGreen.copy(alpha = 0.16f) else p.inputBg)
                            .border(0.6.dp, if (sel) p.sheetsGreen else p.divider, RoundedCornerShape(5.dp))
                            .clickable { fontSize = sz }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text("$sz", fontSize = 10.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.sheetsGreen else p.textPrimary)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Wrap", fontSize = 11.sp, color = p.textPrimary)
                Switch(checked = wrapText, onCheckedChange = { wrapText = it })
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onDismiss) { Text("Cancel", color = p.textPrimary) }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    onApply(
                        initial.copy(
                            numberFormat = numberFormat,
                            hAlign = hAlign,
                            vAlign = vAlign,
                            borderMode = borderMode,
                            borderAll = borderMode == WsBorderMode.ALL,
                            wrapText = wrapText,
                            fontSize = fontSize
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = p.sheetsGreen, contentColor = Color.White)
            ) { Text("Apply") }
        }
    }
}

