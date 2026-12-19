package shree.office.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.engine.EvalValue
import shree.office.engine.FormulaCatalog
import shree.office.engine.FormulaEngine
import shree.office.engine.SpreadsheetUtils
import shree.office.model.OpenTab
import shree.office.model.SheetWorkbook
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.rememberAdaptiveAccent

// Isolated mutable state holder for Formula Bar & Dynamic Point-Mode selection across same sheet,
// other sheets in the workbook, and other open Excel files — zero unnecessary grid recompositions while typing.
@Stable
internal class FormulaDraftState(initialText: String = "") {
    var text by mutableStateOf(initialText)
    var cursor by mutableIntStateOf(initialText.length)

    // True only when the user modified text/points explicitly; prevents spilled child display previews from auto-committing
    var isDirtyByUser by mutableStateOf(false)

    // True while user is actively building/editing a `=...` formula so sheet switches & cell taps pick refs dynamically
    var isFormulaMode by mutableStateOf(false)
    var originSheetIdx by mutableIntStateOf(0)
    var originCellKey by mutableStateOf("A1")
    var originOriginalRaw by mutableStateOf("")

    // Tracks the span of the last point-selected reference so tapping another cell adjusts it or long-press/Range extends it to A1:B5
    var lastInsertedRefStart by mutableIntStateOf(-1)
    var lastInsertedRefEnd by mutableIntStateOf(-1)
    var lastRefPrefix by mutableStateOf("")
    var lastRefAnchorKey by mutableStateOf<String?>(null)
    var rangeBuildArmed by mutableStateOf(false)

    // Synchronizes draft bar with selected cell without flagging user dirty state
    fun set(newText: String, newCursor: Int = newText.length) {
        text = newText
        cursor = newCursor.coerceIn(0, newText.length)
        isDirtyByUser = false
        clearPointAnchor()
    }

    // Applies an explicit user edit (e.g. typing or picking an autocomplete suggestion)
    fun applyUserEdit(newText: String, newCursor: Int = newText.length) {
        text = newText
        cursor = newCursor.coerceIn(0, newText.length)
        isDirtyByUser = true
        clearPointAnchor()
    }

    fun clearPointAnchor() {
        lastInsertedRefStart = -1
        lastInsertedRefEnd = -1
        lastRefPrefix = ""
        lastRefAnchorKey = null
        rangeBuildArmed = false
    }

    // Arms Formula Point Mode remembering the origin sheet & cell where the formula will be saved
    fun ensureFormulaMode(sheetIdx: Int, cellKey: String, originalRaw: String) {
        if (!isFormulaMode) {
            isFormulaMode = true
            originSheetIdx = sheetIdx
            originCellKey = cellKey
            originOriginalRaw = originalRaw
        }
    }

    fun exitFormulaMode() {
        isFormulaMode = false
        isDirtyByUser = false
        clearPointAnchor()
    }

    // Returns true if the current cursor position can accept a cell/range reference tap
    fun canAcceptPointRef(): Boolean {
        if (!text.trimStart().startsWith("=")) return false
        val safeCursor = cursor.coerceIn(0, text.length)
        if (safeCursor == 0) return false
        // If we just inserted a point ref right at cursor, tapping another cell replaces/extends it dynamically
        if (lastInsertedRefStart >= 0 && lastInsertedRefEnd == safeCursor && lastInsertedRefEnd <= text.length) {
            return true
        }
        // Look back past optional whitespace to see if preceded by formula operator or delimiter
        var idx = safeCursor - 1
        while (idx >= 0 && text[idx] == ' ') idx--
        if (idx < 0) return false
        return text[idx] in charArrayOf('(', ',', ':', '+', '-', '*', '/', '&', '=', '<', '>', '^')
    }

    // Dynamically inserts a cell ref, replaces the just-picked ref, or extends into an A1:B10 range
    fun applyPointSelection(prefix: String, cellKey: String, forceRangeExtend: Boolean): Boolean {
        val safeCursor = cursor.coerceIn(0, text.length)
        val hasActiveAnchor = lastInsertedRefStart >= 0 &&
            lastInsertedRefEnd == safeCursor &&
            lastInsertedRefEnd <= text.length &&
            lastRefAnchorKey != null

        // Case 1: Extend into a dynamic range (Anchor:EndCell) when Range(:) is armed or user long-pressed a cell
        if ((forceRangeExtend || rangeBuildArmed) && hasActiveAnchor && lastRefPrefix == prefix) {
            val anchor = lastRefAnchorKey!!
            val refToken = if (anchor == cellKey) "$prefix$anchor" else "$prefix$anchor:$cellKey"
            val updated = text.substring(0, lastInsertedRefStart) + refToken + text.substring(lastInsertedRefEnd)
            val newEnd = lastInsertedRefStart + refToken.length
            text = updated
            cursor = newEnd
            isDirtyByUser = true
            lastInsertedRefEnd = newEnd
            rangeBuildArmed = false
            return true
        }

        // Case 2: Cursor is directly after ':' (e.g., user typed `=SUM(B2:` and taps `B10`)
        var prevNonSpace = safeCursor - 1
        while (prevNonSpace >= 0 && text[prevNonSpace] == ' ') prevNonSpace--
        if (prevNonSpace >= 0 && text[prevNonSpace] == ':') {
            val updated = text.substring(0, safeCursor) + cellKey + text.substring(safeCursor)
            val newEnd = safeCursor + cellKey.length
            text = updated
            cursor = newEnd
            isDirtyByUser = true
            lastInsertedRefEnd = newEnd
            rangeBuildArmed = false
            return true
        }

        // Case 3: Replace the just-picked reference if user taps a different cell immediately to adjust selection
        if (hasActiveAnchor && !forceRangeExtend) {
            val refToken = "$prefix$cellKey"
            val updated = text.substring(0, lastInsertedRefStart) + refToken + text.substring(lastInsertedRefEnd)
            val newEnd = lastInsertedRefStart + refToken.length
            text = updated
            cursor = newEnd
            isDirtyByUser = true
            lastInsertedRefEnd = newEnd
            lastRefPrefix = prefix
            lastRefAnchorKey = cellKey
            return true
        }

        // Case 4: Insert fresh reference at cursor if cursor follows an operator or opening delimiter
        if (prevNonSpace >= 0 && text[prevNonSpace] in charArrayOf('(', ',', '+', '-', '*', '/', '&', '=', '<', '>', '^')) {
            val refToken = "$prefix$cellKey"
            val updated = text.substring(0, safeCursor) + refToken + text.substring(safeCursor)
            val newEnd = safeCursor + refToken.length
            text = updated
            cursor = newEnd
            isDirtyByUser = true
            lastInsertedRefStart = safeCursor
            lastInsertedRefEnd = newEnd
            lastRefPrefix = prefix
            lastRefAnchorKey = cellKey
            rangeBuildArmed = false
            return true
        }

        return false
    }

    // Inserts a full pre-formatted reference (e.g. from another open Excel workbook) at the cursor
    fun insertRawReference(refToken: String) {
        val safeCursor = cursor.coerceIn(0, text.length)
        val hasActiveAnchor = lastInsertedRefStart >= 0 &&
            lastInsertedRefEnd == safeCursor &&
            lastInsertedRefEnd <= text.length
        val start = if (hasActiveAnchor) lastInsertedRefStart else safeCursor
        val end = if (hasActiveAnchor) lastInsertedRefEnd else safeCursor
        val updated = text.substring(0, start) + refToken + text.substring(end)
        val newEnd = start + refToken.length
        text = updated
        cursor = newEnd
        isDirtyByUser = true
        lastInsertedRefStart = start
        lastInsertedRefEnd = newEnd
        rangeBuildArmed = false
    }
}

// Formats a worksheet name into an Excel prefix (`Sheet2!` or `'Monthly Budget'!`)
internal fun formatSheetPrefix(sheetName: String): String {
    val needsQuotes = sheetName.any { !it.isLetterOrDigit() && it != '_' }
    return if (needsQuotes) "'$sheetName'!" else "$sheetName!"
}

// Formats an external open Excel workbook + sheet into Excel syntax (`'[Sales 2026]Q1 Sales'!`)
internal fun formatExternalPrefix(workbookTitle: String, sheetName: String): String {
    return "'[$workbookTitle]$sheetName'!"
}

// Extracts cell keys on the CURRENTLY VIEWED sheet that are referenced inside a live formula draft
// so both same-sheet and cross-sheet ranges glow dynamically in Cyan while building a formula.
internal fun extractLiveFormulaRefsForSheet(
    formula: String,
    viewedSheetName: String,
    isOriginSheet: Boolean
): Set<String> {
    if (!formula.trimStart().startsWith("=")) return emptySet()
    val result = mutableSetOf<String>()

    fun addRange(a: String, b: String) {
        val p1 = SpreadsheetUtils.parseCellKey(a.replace("$", "").uppercase()) ?: return
        val p2 = SpreadsheetUtils.parseCellKey(b.replace("$", "").uppercase()) ?: return
        for (r in minOf(p1.first, p2.first)..maxOf(p1.first, p2.first)) {
            for (c in minOf(p1.second, p2.second)..maxOf(p1.second, p2.second)) {
                result.add(SpreadsheetUtils.toCellKey(r, c))
            }
        }
    }

    // 1) Cross-sheet references targeting viewedSheetName (`'Sheet Name'!A1:B5` or `Sheet2!A1`)
    val crossSheetRegex = Regex(
        """(?:'([^'\[\]]+)'|([A-Za-z_][A-Za-z0-9_]*))!(\$?[A-Za-z]{1,2}\$?[0-9]{1,3})(?::(\$?[A-Za-z]{1,2}\$?[0-9]{1,3}))?"""
    )
    crossSheetRegex.findAll(formula).forEach { m ->
        val sheetRef = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
        if (sheetRef.equals(viewedSheetName, ignoreCase = true)) {
            val c1 = m.groupValues[3]
            val c2 = m.groupValues[4]
            if (c2.isNotEmpty()) addRange(c1, c2) else result.add(c1.replace("$", "").uppercase())
        }
    }

    // 2) Unqualified references belong to the origin sheet
    if (isOriginSheet) {
        val stripped = crossSheetRegex.replace(formula, " ")
            .replace(Regex("""'?\[[^\]]+\][^!']*'?!(\$?[A-Za-z]{1,2}\$?[0-9]{1,3})(?::(\$?[A-Za-z]{1,2}\$?[0-9]{1,3}))?"""), " ")
        val localRangeRegex = Regex("""(\$?[A-Za-z]{1,2}\$?[0-9]{1,3}):(\$?[A-Za-z]{1,2}\$?[0-9]{1,3})""")
        localRangeRegex.findAll(stripped).forEach { m ->
            addRange(m.groupValues[1], m.groupValues[2])
        }
        val localCellRegex = Regex("""(?<![A-Za-z0-9_!])(\$?[A-Za-z]{1,2}\$?[0-9]{1,3})(?![A-Za-z0-9_(])""")
        localCellRegex.findAll(stripped).forEach { m ->
            result.add(m.groupValues[1].replace("$", "").uppercase())
        }
    }
    return result
}

// Compact live Formula Point-Mode bar displayed directly above the spreadsheet grid while typing `=...`
// Allows switching sheets, arming Range (:), picking from Other Open Excel files, or cancelling cleanly.
@Composable
internal fun FormulaPointModeBanner(
    originSheetName: String,
    originCellKey: String,
    isOnDifferentSheet: Boolean,
    rangeBuildArmed: Boolean,
    hasAnchorRef: Boolean,
    otherExcelCount: Int,
    onToggleRangeExtend: () -> Unit,
    onOpenExternalPicker: () -> Unit,
    onReturnToOrigin: () -> Unit,
    onCancelFormula: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    val dangerAccent = rememberAdaptiveAccent(OfficeTokens.DangerRed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OfficeTokens.AccentCyan.copy(alpha = 0.14f))
            .border(0.5.dp, OfficeTokens.AccentCyan.copy(alpha = 0.42f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Formula → $originSheetName!$originCellKey",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFamily,
                color = OfficeTokens.AccentCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (rangeBuildArmed) "Tap end cell to complete range" else "Tap cell • Long-press cell for range • Switch tabs freely",
                fontSize = 9.5.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Dynamic Range (:) extender toggle
        if (hasAnchorRef) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (rangeBuildArmed) OfficeTokens.AccentCyan else OfficeTokens.AccentCyan.copy(alpha = 0.18f))
                    .clickable(onClick = onToggleRangeExtend)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("formula_range_extend_btn"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (rangeBuildArmed) "End?" else "Range :",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (rangeBuildArmed) Color.Black else OfficeTokens.AccentCyan
                )
            }
        }

        // Pick cell or range from another open Excel workbook
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(sheetAccent.copy(alpha = 0.18f))
                .clickable(onClick = onOpenExternalPicker)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("formula_other_xl_btn"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Default.FileOpen, contentDescription = "Pick from another Excel file", tint = sheetAccent, modifier = Modifier.size(13.dp))
            Text(
                text = if (otherExcelCount > 0) "Other XL ($otherExcelCount)" else "Other XL",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = sheetAccent
            )
        }

        if (isOnDifferentSheet) {
            Text(
                text = "Back",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onReturnToOrigin)
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            )
        }

        IconButton(
            onClick = onCancelFormula,
            modifier = Modifier.testTag("formula_cancel_btn")
        ) {
            Icon(Icons.Default.Close, contentDescription = "Cancel Formula", tint = dangerAccent, modifier = Modifier.size(16.dp))
        }
    }
}

// Glossy Translucent Vertical Roll-Up Formula Suggestions List (NO buttons/pills!)
// Hovers smoothly over the bottom edge of the spreadsheet workspace so cells remain softly visible behind it,
// while every function name, syntax, and description stays crisp and highly readable.
@Composable
internal fun BoxScope.FormulaSuggestionsRollupOverlay(
    formulaState: FormulaDraftState,
    isMenuOpen: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val draftText = formulaState.text
    val cursorPos = formulaState.cursor

    val autoSuggest = remember(draftText, cursorPos) { FormulaCatalog.suggestFunctions(draftText, cursorPos) }
    val activeSyntaxHint = remember(draftText, cursorPos, autoSuggest) {
        if (autoSuggest == null) FormulaCatalog.activeFunctionHint(draftText, cursorPos) else null
    }

    val crystal = LocalCrystalTheme.current
    val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    // Translucent frosted crystal backdrop harmonized with active theme palette while keeping crisp text contrast
    val glassListBrush = remember(crystal.popoverBg, isDark) {
        Brush.verticalGradient(
            listOf(
                crystal.popoverBg.copy(alpha = if (isDark) 0.84f else 0.88f),
                crystal.popoverBg.copy(alpha = if (isDark) 0.90f else 0.94f)
            )
        )
    }
    val rimBrush = remember(isDark, sheetAccent) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.24f else 0.72f),
                sheetAccent.copy(alpha = if (isDark) 0.42f else 0.28f)
            )
        )
    }

    // 1) Translucent Vertical Roll-Up Suggestions List (no button boxes — clean readable list rows)
    AnimatedVisibility(
        visible = autoSuggest != null && !isMenuOpen,
        enter = MotionTokens.rollupEnter(pivotY = 1f),
        exit = MotionTokens.rollupExit(pivotY = 1f),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .gpuAcceleratedLayer()
    ) {
        val currentSuggest = autoSuggest ?: return@AnimatedVisibility
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(glassListBrush)
                .border(1.dp, rimBrush, RoundedCornerShape(16.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetAccent.copy(alpha = if (isDark) 0.14f else 0.10f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "FORMULA SUGGESTIONS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = sheetAccent
                )
                Text(
                    text = "${currentSuggest.suggestions.size} matches",
                    fontSize = 10.sp,
                    color = colors.onSurfaceVariant
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 216.dp)
            ) {
                itemsIndexed(currentSuggest.suggestions, key = { _, fn -> fn.name }) { idx, fn ->
                    if (idx > 0) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = colors.outline.copy(alpha = if (isDark) 0.26f else 0.20f)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val before = draftText.substring(0, currentSuggest.tokenStart)
                                val after = draftText.substring(currentSuggest.tokenEnd)
                                val inserted = "${fn.name}("
                                formulaState.applyUserEdit(before + inserted + after, (before + inserted).length)
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("formula_suggest_${fn.name}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = fn.name,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFamily,
                                color = if (isDark) Color(0xFF34D399) else Color(0xFF047857)
                            )
                            Text(
                                text = fn.syntax,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface.copy(alpha = 0.90f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = fn.description,
                            fontSize = 11.sp,
                            color = colors.onSurface.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // 2) Sleek Translucent Active Function Syntax Hint hovering above Formula Bar when inside e.g. `=XLOOKUP(`
    AnimatedVisibility(
        visible = autoSuggest == null && activeSyntaxHint != null && !isMenuOpen,
        enter = MotionTokens.rollupEnter(pivotY = 1f),
        exit = MotionTokens.rollupExit(pivotY = 1f),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(start = 8.dp, end = 112.dp, bottom = 6.dp)
            .gpuAcceleratedLayer()
    ) {
        val hint = activeSyntaxHint ?: return@AnimatedVisibility
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(glassListBrush)
                .border(1.dp, rimBrush, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = hint.syntax,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFamily,
                color = if (isDark) Color(0xFF34D399) else Color(0xFF047857),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = hint.description,
                fontSize = 10.5.sp,
                color = colors.onSurface.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// Interactive Cross-Workbook Reference Picker Dialog:
// Lets the user browse any OTHER open Excel file tab, switch its sheets, tap a cell or cell range,
// and dynamically insert `'[OtherBook]Sheet1'!B2:B6` directly into the active formula!
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExternalWorkbookRefPickerDialog(
    otherExcelTabs: List<OpenTab>,
    externalWorkbooksMap: Map<String, SheetWorkbook>,
    onDismiss: () -> Unit,
    onInsertReference: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (otherExcelTabs.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Reference Another Excel File") },
            text = {
                Text(
                    "Open another Excel workbook in a second tab first (using the bottom-left Windows button or Home), then tap Other XL to dynamically pick cells or ranges from it.",
                    fontSize = 13.sp
                )
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Got It") } }
        )
        return
    }

    var selectedTabIdx by remember { mutableIntStateOf(0) }
    val targetTab = otherExcelTabs.getOrElse(selectedTabIdx) { otherExcelTabs.first() }
    val targetWb = targetTab.sheetWorkbook ?: SheetWorkbook()
    var targetSheetIdx by remember(targetTab.tabId) { mutableIntStateOf(targetWb.activeSheetIndex.coerceIn(0, (targetWb.sheets.size - 1).coerceAtLeast(0))) }
    val targetSheet = targetWb.sheets.getOrElse(targetSheetIdx) { targetWb.sheets.first() }

    val targetEvaluated = remember(targetWb, targetSheetIdx, externalWorkbooksMap) {
        FormulaEngine.evaluateWorksheet(targetWb, targetSheetIdx, externalWorkbooksMap)
    }

    var startRow by remember(targetTab.tabId, targetSheetIdx) { mutableIntStateOf(0) }
    var startCol by remember(targetTab.tabId, targetSheetIdx) { mutableIntStateOf(0) }
    var endRow by remember(targetTab.tabId, targetSheetIdx) { mutableIntStateOf(0) }
    var endCol by remember(targetTab.tabId, targetSheetIdx) { mutableIntStateOf(0) }
    var rangeMode by remember { mutableStateOf(false) }

    val rMin = minOf(startRow, endRow)
    val rMax = maxOf(startRow, endRow)
    val cMin = minOf(startCol, endCol)
    val cMax = maxOf(startCol, endCol)
    val prefix = formatExternalPrefix(targetTab.fileEntry.title, targetSheet.name)
    val selectedRefString = if (rMin == rMax && cMin == cMax) {
        "$prefix${SpreadsheetUtils.toCellKey(rMin, cMin)}"
    } else {
        "$prefix${SpreadsheetUtils.toCellKey(rMin, cMin)}:${SpreadsheetUtils.toCellKey(rMax, cMax)}"
    }

    val previewRows = remember(targetSheet) {
        val maxPopulatedRow = targetSheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.first }.maxOrNull() ?: 8
        (maxPopulatedRow + 4).coerceIn(10, targetSheet.rowCount.coerceAtMost(30))
    }
    val previewCols = remember(targetSheet) {
        val maxPopulatedCol = targetSheet.cells.keys.mapNotNull { SpreadsheetUtils.parseCellKey(it)?.second }.maxOrNull() ?: 4
        (maxPopulatedCol + 2).coerceIn(6, targetSheet.colCount.coerceAtMost(12))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Pick Ref From Other Excel", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    text = selectedRefString,
                    fontSize = 11.5.sp,
                    fontFamily = JetBrainsMonoFamily,
                    color = OfficeTokens.SheetGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Workbook switcher chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    otherExcelTabs.forEachIndexed { idx, ot ->
                        val active = idx == selectedTabIdx
                        FilterChip(
                            selected = active,
                            onClick = { selectedTabIdx = idx },
                            label = { Text(ot.fileEntry.title, maxLines = 1, fontSize = 11.sp) }
                        )
                    }
                }

                // Worksheet switcher + Range toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val sheetAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
                        targetWb.sheets.forEachIndexed { idx, ws ->
                            val active = idx == targetSheetIdx
                            Text(
                                text = ws.name,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) sheetAccent else colors.onSurfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) sheetAccent.copy(alpha = 0.16f) else colors.surfaceVariant)
                                    .clickable { targetSheetIdx = idx }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    FilterChip(
                        selected = rangeMode,
                        onClick = { rangeMode = !rangeMode },
                        label = { Text(if (rangeMode) "Range ON" else "Range :", fontSize = 10.5.sp) }
                    )
                }

                // Interactive mini spreadsheet grid of the external workbook
                val hScroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, colors.outline.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                ) {
                    Row(modifier = Modifier.fillMaxWidth().background(colors.surfaceVariant)) {
                        Box(modifier = Modifier.width(30.dp).height(24.dp), contentAlignment = Alignment.Center) {
                            Text("#", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.horizontalScroll(hScroll)) {
                            for (c in 0 until previewCols) {
                                Box(
                                    modifier = Modifier.width(72.dp).height(24.dp).border(0.5.dp, colors.outline.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(SpreadsheetUtils.colIndexToName(c), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items((0 until previewRows).toList()) { r ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier.width(30.dp).height(30.dp).background(colors.surfaceVariant).border(0.5.dp, colors.outline.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${r + 1}", fontSize = 10.sp, color = colors.onSurfaceVariant)
                                }
                                Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                    for (c in 0 until previewCols) {
                                        val k = SpreadsheetUtils.toCellKey(r, c)
                                        val ev = targetEvaluated[k] ?: EvalValue.Empty
                                        val inSel = r in rMin..rMax && c in cMin..cMax
                                        Box(
                                            modifier = Modifier
                                                .width(72.dp)
                                                .height(30.dp)
                                                .background(if (inSel) OfficeTokens.AccentCyan.copy(alpha = 0.24f) else Color.Transparent)
                                                .border(
                                                    width = if (inSel) 1.4.dp else 0.5.dp,
                                                    color = if (inSel) OfficeTokens.AccentCyan else colors.outline.copy(alpha = 0.3f)
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (rangeMode) {
                                                            endRow = r; endCol = c
                                                        } else {
                                                            startRow = r; startCol = c; endRow = r; endCol = c
                                                        }
                                                    },
                                                    onLongClick = {
                                                        endRow = r; endCol = c
                                                    }
                                                )
                                                .padding(horizontal = 4.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            Text(
                                                text = ev.asPlainString(),
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = colors.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = "Tap a cell to pick • Long-press or toggle Range to select a range",
                    fontSize = 10.5.sp,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onInsertReference(selectedRefString)
                    onDismiss()
                }
            ) { Text("Insert Ref") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
