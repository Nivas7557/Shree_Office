package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatShapes
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import shree.office.engine.FormulaCatalog
import shree.office.engine.PrintEngine
import shree.office.engine.SheetPageBreakPlan
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.abs
import kotlin.math.roundToInt


// Smart Thumb-Zone Contextual Bottom Bar (appears above Sheet Tab Strip on row/col/cell-range/all selection)
@Composable
fun WsSelectionContextualBar(
    sheet: WsSheetData,
    evaluatedValues: Map<String, String>,
    selectedRowRange: IntRange?,
    selectedColRange: IntRange?,
    selectAll: Boolean,
    lastInsertRowCount: Int,
    lastInsertColCount: Int,
    hasClipboard: Boolean,
    onInsertRowsCount: (IntRange, Int) -> Unit,
    onInsertColsCount: (IntRange, Int) -> Unit,
    onSetRowHeightRange: (IntRange, Float) -> Unit,
    onSetColWidthRange: (IntRange, Float) -> Unit,
    onAutoFitColRange: (IntRange) -> Unit,
    onSortCol: (Int, Boolean) -> Unit,
    onPasteSelection: () -> Unit,
    onClearSelectionCells: () -> Unit,
    onDeleteSelectionRange: () -> Unit,
    onClearSelectionMode: () -> Unit,
    onToast: (String) -> Unit,
    selectedCellRange: WsCellRange? = null,
    onCopySelectionRange: (() -> Unit)? = null,
    onMergeCellRange: ((WsCellRange) -> Unit)? = null,
    onClearSelectionFormatOnly: (() -> Unit)? = null,
    onSetPrintAreaSelection: (() -> Unit)? = null
) {
    val normCellRange = remember(selectedCellRange) { selectedCellRange?.normalized()?.takeUnless { it.isSingleCell } }
    val visible = normCellRange != null || selectedRowRange != null || selectedColRange != null || selectAll
    val p = LocalWsPalette.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val clipboard = LocalClipboardManager.current

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut()
    ) {
        val barBg = if (glassEnabled) p.glassPopoverBg else p.elevatedBg
        val rim = if (glassEnabled) p.glassRimColor else p.divider
        val stats = remember(sheet.cells, evaluatedValues, selectedRowRange, selectedColRange, selectAll, normCellRange) {
            sheet.computeRangeMathStats(selectedRowRange, selectedColRange, selectAll, evaluatedValues, normCellRange)
        }
        val titleTag = when {
            selectAll -> "All"
            normCellRange != null -> "${normCellRange.formatRef()} (${normCellRange.rowCount}R×${normCellRange.colCount}C)"
            selectedRowRange != null -> if (selectedRowRange.first == selectedRowRange.last) "Row ${selectedRowRange.first + 1}" else "Rows ${selectedRowRange.first + 1}–${selectedRowRange.last + 1}"
            selectedColRange != null -> if (selectedColRange.first == selectedColRange.last) "Col ${wsColLetter(selectedColRange.first)}" else "Cols ${wsColLetter(selectedColRange.first)}–${wsColLetter(selectedColRange.last)}"
            else -> ""
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(barBg)
                .border(0.7.dp, rim)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row A: Selection pill + Live Math Stats Pills (tap to copy) + Quick action chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = titleTag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (normCellRange != null) p.sheetsGreen else Color(0xFF2563EB))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
                if (stats != null) {
                    val statPills = buildList {
                        if (stats.numericCount > 0) {
                            add("SUM ${wsFormatCleanNum(stats.sum)}" to wsFormatCleanNum(stats.sum))
                            add("AVG ${wsFormatCleanNum(stats.avg)}" to wsFormatCleanNum(stats.avg))
                            add("MIN ${wsFormatCleanNum(stats.min)}" to wsFormatCleanNum(stats.min))
                            add("MAX ${wsFormatCleanNum(stats.max)}" to wsFormatCleanNum(stats.max))
                        }
                        add("CNT ${stats.count}" to stats.count.toString())
                    }
                    statPills.forEach { (label, rawVal) ->
                        Text(
                            text = label,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.sheetsGreen,
                            modifier = Modifier
                                .springPressScale()
                                .clip(CircleShape)
                                .background(p.sheetsGreen.copy(alpha = 0.13f))
                                .border(0.55.dp, p.sheetsGreen.copy(alpha = 0.35f), CircleShape)
                                .clickable {
                                    clipboard.setText(AnnotatedString(rawVal))
                                    onToast("Copied $rawVal")
                                }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                if (normCellRange != null && onCopySelectionRange != null) {
                    WsThumbBarChip("Copy", p.textPrimary, p.inputBg, onCopySelectionRange)
                }
                if (normCellRange != null && onMergeCellRange != null) {
                    WsThumbBarChip("Merge", p.sheetsGreen, p.sheetsGreen.copy(alpha = 0.14f)) { onMergeCellRange(normCellRange) }
                }
                if (hasClipboard && !selectAll) {
                    WsThumbBarChip("Paste", p.textPrimary, p.inputBg, onPasteSelection)
                }
                if (selectedColRange != null) {
                    WsThumbBarChip("A→Z", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, true) }
                    WsThumbBarChip("Z→A", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, false) }
                    WsThumbBarChip("AutoFit", p.sheetsGreen, p.sheetsGreen.copy(alpha = 0.12f)) { onAutoFitColRange(selectedColRange) }
                }
                if (normCellRange != null && onSetPrintAreaSelection != null) {
                    WsThumbBarChip("Print Area", Color(0xFF2563EB), Color(0xFF2563EB).copy(alpha = 0.13f), onSetPrintAreaSelection)
                }
                WsThumbBarChip("Clear", p.textPrimary, p.inputBg, onClearSelectionCells)
                if (onClearSelectionFormatOnly != null) {
                    WsThumbBarChip("Fmt Clear", p.textPrimary, p.inputBg, onClearSelectionFormatOnly)
                }
                if (!selectAll && normCellRange == null) {
                    WsThumbBarChip("Del", Color(0xFFDC2626), Color(0xFFDC2626).copy(alpha = 0.12f), onDeleteSelectionRange)
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(onClick = onClearSelectionMode)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Clear selection", tint = Color(0xFF2563EB), modifier = Modifier.size(15.dp))
                }
            }

            // Row B: Inline Insert Count & Height/Width steppers when row/col range is active
            if (selectedRowRange != null || selectedColRange != null) {
                val isRow = selectedRowRange != null
                val unit = if (isRow) "Row(s)" else "Col(s)"
                var insCount by remember(selectedRowRange, selectedColRange, lastInsertRowCount, lastInsertColCount) {
                    mutableIntStateOf((if (isRow) lastInsertRowCount else lastInsertColCount).coerceIn(1, 99))
                }
                val initialDim = if (isRow) {
                    (sheet.rowHeightsDp[selectedRowRange!!.first] ?: 24f).roundToInt()
                } else {
                    (sheet.colWidthsDp[selectedColRange!!.first] ?: 74f).roundToInt()
                }
                var dimVal by remember(selectedRowRange, selectedColRange) { mutableIntStateOf(initialDim) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Insert − [N] + Row(s)/Col(s) [✓]
                    WsCompactBarStepper(
                        prefix = "+$unit",
                        value = insCount,
                        minVal = 1,
                        maxVal = 99,
                        accent = p.sheetsGreen,
                        onValueChange = { insCount = it },
                        onApply = {
                            if (isRow) onInsertRowsCount(selectedRowRange!!, insCount)
                            else onInsertColsCount(selectedColRange!!, insCount)
                        }
                    )
                    // Compact Height/Width − [dp] + [✓]
                    WsCompactBarStepper(
                        prefix = if (isRow) "H dp" else "W dp",
                        value = dimVal,
                        minVal = if (isRow) 16 else 36,
                        maxVal = if (isRow) 140 else 280,
                        accent = p.themeAccent,
                        onValueChange = { nv ->
                            dimVal = nv
                            if (isRow) onSetRowHeightRange(selectedRowRange!!, nv.toFloat())
                            else onSetColWidthRange(selectedColRange!!, nv.toFloat())
                        },
                        onApply = {
                            if (isRow) onSetRowHeightRange(selectedRowRange!!, dimVal.toFloat())
                            else onSetColWidthRange(selectedColRange!!, dimVal.toFloat())
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WsThumbBarChip(label: String, textColor: Color, bg: Color, onClick: () -> Unit) {
    val p = LocalWsPalette.current
    Text(
        text = label,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = textColor,
        modifier = Modifier
            .springPressScale()
            .clip(CircleShape)
            .background(bg)
            .border(0.55.dp, p.divider, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun WsCompactBarStepper(
    prefix: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    accent: Color,
    onValueChange: (Int) -> Unit,
    onApply: () -> Unit
) {
    val p = LocalWsPalette.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(p.inputBg)
            .border(0.6.dp, p.divider, RoundedCornerShape(9.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(prefix, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, maxLines = 1)
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.surfaceBg)
                .clickable {
                    val nv = (value - 1).coerceIn(minVal, maxVal)
                    text = nv.toString()
                    onValueChange(nv)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Remove, contentDescription = "Decrease $prefix", tint = p.textPrimary, modifier = Modifier.size(12.dp))
        }
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.elevatedBg)
                .border(0.5.dp, p.strongDivider, RoundedCornerShape(5.dp)),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = text,
                onValueChange = { raw ->
                    val filtered = raw.filter(Char::isDigit).take(3)
                    text = filtered
                    filtered.toIntOrNull()?.let { onValueChange(it.coerceIn(minVal, maxVal)) }
                },
                singleLine = true,
                textStyle = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                }),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.surfaceBg)
                .clickable {
                    val nv = (value + 1).coerceIn(minVal, maxVal)
                    text = nv.toString()
                    onValueChange(nv)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Increase $prefix", tint = p.textPrimary, modifier = Modifier.size(12.dp))
        }
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
                .clickable {
                    val clamped = (text.toIntOrNull() ?: value).coerceIn(minVal, maxVal)
                    text = clamped.toString()
                    onValueChange(clamped)
                    onApply()
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Check, contentDescription = "Apply $prefix", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

// Glossy theme-synced Sheet Tabs Strip with Color Swatches, Reorder, Rename, Duplicate, Delete & Jump List!
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WsSheetTabStrip(
    sheets: List<WsSheetData>,
    activeIndex: Int,
    onSelectSheet: (Int) -> Unit,
    onAddSheet: () -> Unit,
    onRenameSheet: (Int) -> Unit = {},
    onDuplicateSheet: (Int) -> Unit = {},
    onDeleteSheet: (Int) -> Unit = {},
    onSetSheetTabColor: (Int, Long?) -> Unit = { _, _ -> },
    onMoveSheet: (Int, Int) -> Unit = { _, _ -> }
) {
    val p = LocalWsPalette.current
    var showSheetList by remember { mutableStateOf(false) }
    var tabContextIdx by remember { mutableStateOf<Int?>(null) }

    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .background(p.chromeBrush)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(
                Icons.AutoMirrored.Outlined.FormatListBulleted,
                contentDescription = "All sheets",
                tint = p.textMuted,
                modifier = Modifier.size(18.dp).clickable { showSheetList = true }.padding(end = 2.dp)
            )
            CrystalFloatingPopup(expanded = showSheetList, onDismissRequest = { showSheetList = false }) {
                sheets.forEachIndexed { idx, s ->
                    WsMenuItem(s.name, { onSelectSheet(idx); showSheetList = false }, selected = idx == activeIndex)
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = "Previous sheet",
            tint = p.textMuted,
            modifier = Modifier.size(17.dp).clickable { if (activeIndex > 0) onSelectSheet(activeIndex - 1) }
        )
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "Next sheet",
            tint = p.textMuted,
            modifier = Modifier.size(17.dp).clickable { if (activeIndex < sheets.lastIndex) onSelectSheet(activeIndex + 1) }
        )
        Spacer(Modifier.width(6.dp))
        Row(
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.Bottom
        ) {
            sheets.forEachIndexed { idx, s ->
                val active = idx == activeIndex
                val customTabCol = s.tabColorHex?.let { Color(it) }
                val indicatorCol = customTabCol ?: p.sheetsGreen
                Box {
                    Column(
                        modifier = Modifier
                            .height(32.dp)
                            .background(if (active) p.surfaceBg else Color.Transparent)
                            .combinedClickable(
                                onClick = { onSelectSheet(idx) },
                                onLongClick = { tabContextIdx = idx }
                            )
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (customTabCol != null) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(customTabCol))
                            }
                            Text(
                                text = s.name,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) indicatorCol else p.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(2.2.dp)
                                .background(
                                    when {
                                        active -> indicatorCol
                                        customTabCol != null -> customTabCol.copy(alpha = 0.55f)
                                        else -> Color.Transparent
                                    }
                                )
                        )
                    }
                    CrystalFloatingPopup(expanded = tabContextIdx == idx, onDismissRequest = { tabContextIdx = null }) {
                        // Tab accent color dot row
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf<Long?>(null, 0xFF107C41L, 0xFF2563EBL, 0xFFEA580CL, 0xFF7C3AEDL, 0xFFE11D48L).forEach { hex ->
                                val col = hex?.let { Color(it) } ?: p.textMuted
                                val sel = s.tabColorHex == hex
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (hex == null) p.inputBg else col)
                                        .border(if (sel) 2.dp else 0.8.dp, if (sel) p.textPrimary else p.strongDivider, CircleShape)
                                        .clickable { onSetSheetTabColor(idx, hex); tabContextIdx = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hex == null) {
                                        Box(Modifier.size(6.dp).clip(CircleShape).background(p.textMuted))
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
                        if (sheets.size > 1) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (idx > 0) {
                                    WsThumbBarChip("◀ Move", p.textPrimary, p.inputBg) { onMoveSheet(idx, idx - 1); tabContextIdx = null }
                                }
                                if (idx < sheets.lastIndex) {
                                    WsThumbBarChip("Move ▶", p.textPrimary, p.inputBg) { onMoveSheet(idx, idx + 1); tabContextIdx = null }
                                }
                            }
                        }
                        WsMenuItem("Rename", { onRenameSheet(idx); tabContextIdx = null })
                        WsMenuItem("Duplicate", { onDuplicateSheet(idx); tabContextIdx = null })
                        if (sheets.size > 1) {
                            WsMenuItem("Delete Sheet", { onDeleteSheet(idx); tabContextIdx = null })
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAddSheet),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Add sheet", tint = p.textSecondary, modifier = Modifier.size(17.dp))
            }
        }
    }
}

// Glossy theme-synced Bottom Status Bar with dynamic responsive sizing, Opened Tabs badge,
// Esc / Tab / Enter keys & keyboard-open Undo/Redo/Search actions
@Composable
fun WsStatusBar(
    statusText: String = "Ready",
    viewMode: WsSheetViewMode,
    zoomPercent: Int,
    onSetViewMode: (WsSheetViewMode) -> Unit,
    onZoomChange: (Int) -> Unit,
    slidesViewMode: WsSlidesViewMode? = null,
    onSetSlidesViewMode: ((WsSlidesViewMode) -> Unit)? = null,
    showEditKeys: Boolean = false,
    onEscKey: () -> Unit = {},
    onTabKey: () -> Unit = {},
    onEnterKey: () -> Unit = {},
    showImeActions: Boolean = false,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onSearch: () -> Unit = {},
    openTabsCount: Int = 0,
    onOpenTabsDrawer: (() -> Unit)? = null,
    isBottomChromeHidden: Boolean = false,
    onRevealBottomChrome: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val isOutOfResetRange = zoomPercent != 100
    val accent = if (slidesViewMode != null) p.slidesOrange else p.themeAccent

    HorizontalDivider(thickness = 0.5.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .height(if (showImeActions) 36.dp else 26.dp)
            .then(
                if (isBottomChromeHidden && onRevealBottomChrome != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRevealBottomChrome
                    )
                } else Modifier
            )
            .padding(horizontal = if (showImeActions) 5.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val availWidth = maxWidth
        val compactImeLayout = showImeActions && availWidth < 430.dp
        val ultraCompact = showImeActions && availWidth < 360.dp
        val iconBtnSize = if (ultraCompact) 24.dp else 26.dp
        val keyPadH = if (ultraCompact) 4.5.dp else if (compactImeLayout) 5.5.dp else 7.dp
        val keyGap = if (ultraCompact) 2.5.dp else 3.dp
        val showZoomReadout = !compactImeLayout || !showEditKeys
        val showBothViewIcons = !compactImeLayout || !showEditKeys

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Left section: Opened Tabs shortcut + Esc / Tab / Enter edit keys + Undo / Redo / Search
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                AnimatedVisibility(visible = showEditKeys, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(keyGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showImeActions && onOpenTabsDrawer != null) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(iconBtnSize)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(0.65.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .clickable(onClick = onOpenTabsDrawer)
                                    .testTag("status_open_tabs_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Open tabs ($openTabsCount)",
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                if (openTabsCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 2.dp, y = (-2).dp)
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (openTabsCount > 9) "9+" else "$openTabsCount",
                                            fontSize = 7.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.inputBg)
                                .border(0.6.dp, p.strongDivider, RoundedCornerShape(6.dp))
                                .clickable(onClick = onEscKey)
                                .padding(horizontal = keyPadH, vertical = 3.5.dp)
                                .testTag("status_esc_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Esc", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent.copy(alpha = 0.14f))
                                .border(0.6.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .clickable(onClick = onTabKey)
                                .padding(horizontal = keyPadH, vertical = 3.5.dp)
                                .testTag("status_tab_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (compactImeLayout) "Tab" else "Tab ⇥", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(p.sheetsGreen)
                                .clickable(onClick = onEnterKey)
                                .padding(horizontal = keyPadH, vertical = 3.5.dp)
                                .testTag("status_enter_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (ultraCompact) "↵" else if (compactImeLayout) "Enter" else "Enter ↵", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                        if (showImeActions) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(16.dp)
                                    .background(p.strongDivider.copy(alpha = 0.55f))
                            )
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(iconBtnSize)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(p.inputBg)
                                    .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                                    .clickable(enabled = canUndo, onClick = onUndo)
                                    .testTag("status_undo_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = "Undo",
                                    tint = if (canUndo) p.textPrimary else p.iconMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(iconBtnSize)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(p.inputBg)
                                    .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                                    .clickable(enabled = canRedo, onClick = onRedo)
                                    .testTag("status_redo_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Redo,
                                    contentDescription = "Redo",
                                    tint = if (canRedo) p.textPrimary else p.iconMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(iconBtnSize)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(p.inputBg)
                                    .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                                    .clickable(onClick = onSearch)
                                    .testTag("status_search_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = p.textPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
                if (!showEditKeys) {
                    Text(
                        text = if (isBottomChromeHidden) "$statusText • Tap to show tabs" else statusText,
                        fontSize = 10.5.sp,
                        color = if (isBottomChromeHidden) accent else p.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Center section: Reset 100% pill rendered whenever zoom differs from 100%
            AnimatedVisibility(
                visible = isOutOfResetRange && (!compactImeLayout || !showEditKeys),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .border(0.55.dp, accent.copy(alpha = 0.45f), CircleShape)
                        .clickable { onZoomChange(100) }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("status_reset_zoom_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Reset 100%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                }
            }

            // Right section: responsive view mode control(s) + optional zoom % badge
            Row(
                modifier = Modifier.wrapContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (slidesViewMode != null && onSetSlidesViewMode != null) {
                    if (showBothViewIcons) {
                        listOf(
                            Triple(WsSlidesViewMode.NORMAL, Icons.Outlined.Slideshow, "Normal Slide"),
                            Triple(WsSlidesViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break View")
                        ).forEach { (mode, icon, desc) ->
                            val active = slidesViewMode == mode
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) p.activeTabBg else Color.Transparent)
                                    .clickable { onSetSlidesViewMode(mode) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = desc, tint = if (active) accent else p.textMuted, modifier = Modifier.size(13.5.dp))
                            }
                        }
                    } else {
                        val isBreak = slidesViewMode == WsSlidesViewMode.PAGE_BREAK
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(iconBtnSize)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isBreak) p.activeTabBg else p.inputBg)
                                .border(0.6.dp, if (isBreak) accent.copy(alpha = 0.5f) else p.inputBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    onSetSlidesViewMode(
                                        if (isBreak) WsSlidesViewMode.NORMAL else WsSlidesViewMode.PAGE_BREAK
                                    )
                                }
                                .testTag("status_view_mode_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBreak) Icons.Outlined.InsertPageBreak else Icons.Outlined.Slideshow,
                                contentDescription = "Switch slide view mode",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    if (showBothViewIcons) {
                        listOf(
                            Triple(WsSheetViewMode.NORMAL, Icons.Outlined.GridOn, "Normal View"),
                            Triple(WsSheetViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page Break View")
                        ).forEach { (mode, icon, desc) ->
                            val active = viewMode == mode
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) p.activeTabBg else Color.Transparent)
                                    .clickable { onSetViewMode(mode) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = desc, tint = if (active) accent else p.textMuted, modifier = Modifier.size(13.5.dp))
                            }
                        }
                    } else {
                        val isBreak = viewMode == WsSheetViewMode.PAGE_BREAK
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(iconBtnSize)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isBreak) p.activeTabBg else p.inputBg)
                                .border(0.6.dp, if (isBreak) accent.copy(alpha = 0.5f) else p.inputBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    onSetViewMode(
                                        if (isBreak) WsSheetViewMode.NORMAL else WsSheetViewMode.PAGE_BREAK
                                    )
                                }
                                .testTag("status_view_mode_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBreak) Icons.Outlined.InsertPageBreak else Icons.Outlined.GridOn,
                                contentDescription = "Switch sheet view mode",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                if (showZoomReadout) {
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "$zoomPercent%",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isOutOfResetRange) accent else p.textSecondary,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { if (isOutOfResetRange) onZoomChange(100) }
                            .padding(horizontal = 3.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

