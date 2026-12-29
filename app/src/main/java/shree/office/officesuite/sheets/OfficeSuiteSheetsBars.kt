package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.MoreVert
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import shree.office.ui.components.LocalBottomBarSizePreset
import shree.office.ui.components.LocalBottomPanelConfig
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
                        .background(if (normCellRange != null) p.themeAccent else Color(0xFF2563EB))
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
                            color = p.themeAccent,
                            modifier = Modifier
                                .springPressScale()
                                .clip(CircleShape)
                                .background(p.themeAccent.copy(alpha = 0.13f))
                                .border(0.55.dp, p.themeAccent.copy(alpha = 0.35f), CircleShape)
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
                    WsThumbBarChip("Merge", p.themeAccent, p.themeAccent.copy(alpha = 0.14f)) { onMergeCellRange(normCellRange) }
                }
                if (hasClipboard && !selectAll) {
                    WsThumbBarChip("Paste", p.textPrimary, p.inputBg, onPasteSelection)
                }
                if (selectedRowRange != null) {
                    WsThumbBarChip("+1 Row", p.themeAccent, p.themeAccent.copy(alpha = 0.12f)) { onInsertRowsCount(selectedRowRange, 1) }
                }
                if (selectedColRange != null) {
                    WsThumbBarChip("+1 Col", p.themeAccent, p.themeAccent.copy(alpha = 0.12f)) { onInsertColsCount(selectedColRange, 1) }
                    WsThumbBarChip("A→Z", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, true) }
                    WsThumbBarChip("Z→A", p.textPrimary, p.inputBg) { onSortCol(selectedColRange.first, false) }
                    WsThumbBarChip("AutoFit", p.themeAccent, p.themeAccent.copy(alpha = 0.12f)) { onAutoFitColRange(selectedColRange) }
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



// Shared compact sheet operations popup content (color dot, reorder, rename, duplicate, delete)
@Composable
private fun WsSheetOperationsMenuContent(
    sheet: WsSheetData,
    idx: Int,
    sheetCount: Int,
    onSetTabColor: (Long?) -> Unit,
    onMove: (Int) -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    headerBackLabel: String? = null,
    onBack: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    if (headerBackLabel != null && onBack != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                contentDescription = headerBackLabel,
                tint = p.themeAccent,
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .clickable(onClick = onBack)
            )
            Text(
                text = sheet.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
    }
    // Tab accent color dot row
    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf<Long?>(null, 0xFF107C41L, 0xFF2563EBL, 0xFFEA580CL, 0xFF7C3AEDL, 0xFFE11D48L).forEach { hex ->
            val col = hex?.let { Color(it) } ?: p.textMuted
            val sel = sheet.tabColorHex == hex
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (hex == null) p.inputBg else col)
                    .border(if (sel) 2.dp else 0.8.dp, if (sel) p.textPrimary else p.strongDivider, CircleShape)
                    .clickable { onSetTabColor(hex); onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                if (hex == null) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(p.textMuted))
                }
            }
        }
    }
    HorizontalDivider(color = p.divider, thickness = 0.6.dp)
    if (sheetCount > 1) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (idx > 0) {
                WsThumbBarChip("◀ Move", p.textPrimary, p.inputBg) { onMove(idx - 1); onDismiss() }
            }
            if (idx < sheetCount - 1) {
                WsThumbBarChip("Move ▶", p.textPrimary, p.inputBg) { onMove(idx + 1); onDismiss() }
            }
        }
    }
    WsMenuItem("Rename", { onRename(); onDismiss() })
    WsMenuItem("Duplicate", { onDuplicate(); onDismiss() })
    if (sheetCount > 1) {
        WsMenuItem("Delete Sheet", { onDelete(); onDismiss() })
    }
}

internal fun filterWsSheetIndices(
    sheets: List<WsSheetData>,
    query: String
): List<Int> {
    val q = query.trim()
    if (q.isEmpty()) return sheets.indices.toList()
    return buildList {
        for (i in sheets.indices) {
            if (sheets[i].name.contains(q, ignoreCase = true)) add(i)
        }
    }
}

internal fun shouldShowWsSheetListSearch(
    sheetCount: Int,
    query: String,
    hasOverflowed: Boolean
): Boolean = sheetCount > 9 || query.isNotBlank() || hasOverflowed

// Glossy theme-synced Sheet Tabs Strip with compact nav controls, 1/3-width capped tabs,
// Color Swatches, Reorder, Rename, Duplicate, Delete & searchable scrollable All Sheets Jump List!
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
    val haptics = LocalHapticFeedback.current
    val barScale = LocalBottomBarSizePreset.current.scale
    val panelConfig = LocalBottomPanelConfig.current
    val iconScale = panelConfig.effectiveIconScale(barScale)
    var showSheetList by remember { mutableStateOf(false) }
    var listContextIdx by remember { mutableStateOf<Int?>(null) }
    var tabContextIdx by remember { mutableStateOf<Int?>(null) }
    var sheetSearchQuery by remember { mutableStateOf("") }
    var sheetListOverflowed by remember { mutableStateOf(false) }

    HorizontalDivider(thickness = 0.7.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height((34f * barScale).dp)
            .background(p.chromeBrush)
    ) {
        // English: Cap each sheet tab name to ~1/3rd of the strip width so long names ellipsize and multiple tabs stay visible.
        val maxTabNameWidth = (maxWidth * 0.33f).coerceIn(82.dp, 168.dp)
        val navBtnW = (26f * iconScale).coerceIn(24f, 32f).dp
        val navIconDp = (17f * iconScale).coerceIn(14f, 22f).dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // English: Compact navigation cluster (≡, <, >) avoids the bloated 48dp horizontal gaps between icons.
            Box {
                Box(
                    modifier = Modifier
                        .width(navBtnW)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            listContextIdx = null
                            sheetSearchQuery = ""
                            sheetListOverflowed = false
                            showSheetList = true
                        }
                        .testTag("sheet_tabs_all_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.FormatListBulleted,
                        contentDescription = "All sheets",
                        tint = p.textSecondary,
                        modifier = Modifier.size(navIconDp)
                    )
                }
                CrystalFloatingPopup(
                    expanded = showSheetList,
                    onDismissRequest = {
                        showSheetList = false
                        listContextIdx = null
                        sheetSearchQuery = ""
                        sheetListOverflowed = false
                    }
                ) {
                    val opsIdx = listContextIdx?.takeIf { it in sheets.indices }
                    if (opsIdx != null) {
                        val target = sheets[opsIdx]
                        Box(
                            modifier = Modifier
                                .widthIn(min = 190.dp, max = 256.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column {
                                WsSheetOperationsMenuContent(
                                    sheet = target,
                                    idx = opsIdx,
                                    sheetCount = sheets.size,
                                    onSetTabColor = { hex -> onSetSheetTabColor(opsIdx, hex) },
                                    onMove = { toIdx -> onMoveSheet(opsIdx, toIdx) },
                                    onRename = { onRenameSheet(opsIdx) },
                                    onDuplicate = { onDuplicateSheet(opsIdx) },
                                    onDelete = { onDeleteSheet(opsIdx) },
                                    onDismiss = {
                                        listContextIdx = null
                                        showSheetList = false
                                        sheetSearchQuery = ""
                                        sheetListOverflowed = false
                                    },
                                    headerBackLabel = "Back to all sheets",
                                    onBack = { listContextIdx = null }
                                )
                            }
                        }
                    } else {
                        val listState = rememberLazyListState()
                        val filteredIndices = remember(sheets, sheetSearchQuery) {
                            filterWsSheetIndices(sheets, sheetSearchQuery)
                        }
                        val showSearch = shouldShowWsSheetListSearch(
                            sheetCount = sheets.size,
                            query = sheetSearchQuery,
                            hasOverflowed = sheetListOverflowed
                        )
                        val trimmedQuery = sheetSearchQuery.trim()
                        var isSearchFocused by remember { mutableStateOf(false) }

                        LaunchedEffect(listState) {
                            snapshotFlow { listState.canScrollForward || listState.canScrollBackward }
                                .distinctUntilChanged()
                                .collect { canScroll ->
                                    if (canScroll) sheetListOverflowed = true
                                }
                        }

                        LaunchedEffect(showSheetList, activeIndex, filteredIndices) {
                            if (showSheetList && activeIndex in sheets.indices && sheetSearchQuery.isBlank()) {
                                val targetPos = filteredIndices.indexOf(activeIndex)
                                if (targetPos >= 0) {
                                    listState.scrollToItem(targetPos)
                                }
                            }
                        }

                        LaunchedEffect(trimmedQuery) {
                            if (trimmedQuery.isNotEmpty() && filteredIndices.isNotEmpty()) {
                                listState.scrollToItem(0)
                            }
                        }

                        Column(modifier = Modifier.widthIn(min = 195.dp, max = 256.dp)) {
                            if (showSearch) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(p.textPrimary.copy(alpha = if (isSearchFocused) 0.11f else 0.07f))
                                        .border(
                                            width = if (isSearchFocused) 1.dp else 0.6.dp,
                                            color = if (isSearchFocused) p.themeAccent.copy(alpha = 0.85f) else p.divider.copy(alpha = 0.75f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .padding(start = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = "Search sheets",
                                        tint = if (isSearchFocused || trimmedQuery.isNotEmpty()) p.themeAccent else p.textMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (sheetSearchQuery.isEmpty()) {
                                            Text(
                                                text = "Search sheets...",
                                                fontSize = 11.5.sp,
                                                color = p.textMuted.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = sheetSearchQuery,
                                            onValueChange = { sheetSearchQuery = it },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = p.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            cursorBrush = SolidColor(p.themeAccent),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                            keyboardActions = KeyboardActions(
                                                onGo = {
                                                    val first = filteredIndices.firstOrNull()
                                                    if (first != null) {
                                                        onSelectSheet(first)
                                                        showSheetList = false
                                                        listContextIdx = null
                                                        sheetSearchQuery = ""
                                                        sheetListOverflowed = false
                                                    }
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { isSearchFocused = it.isFocused }
                                                .testTag("sheet_list_search_input")
                                                .semantics { contentDescription = "Filter sheets by name" }
                                        )
                                    }
                                    if (sheetSearchQuery.isNotEmpty()) {
                                        Text(
                                            text = "${filteredIndices.size}/${sheets.size}",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.textMuted
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .clickable { sheetSearchQuery = "" }
                                                .testTag("sheet_list_search_clear_btn"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = "Clear sheet search",
                                                tint = p.textSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "${sheets.size}",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.textMuted,
                                            modifier = Modifier.padding(end = 5.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 0.6.dp,
                                    color = p.divider.copy(alpha = 0.65f)
                                )
                            }

                            if (filteredIndices.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No sheets match \"$trimmedQuery\"",
                                        fontSize = 11.5.sp,
                                        color = p.textMuted,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                ) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("sheet_list_scrollable")
                                    ) {
                                        items(
                                            items = filteredIndices,
                                            key = { idx -> "${sheets.getOrNull(idx)?.id ?: "missing"}_$idx" }
                                        ) { idx ->
                                            val s = sheets.getOrNull(idx) ?: return@items
                                            val isActive = idx == activeIndex
                                            val tabCol = s.tabColorHex?.let { Color(it) }
                                            val rowTint = tabCol ?: p.themeAccent
                                            // English: Tap opens the sheet; long-press (or trailing ⋮) opens sheet operations directly inside the overlay.
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(if (isActive) rowTint.copy(alpha = 0.14f) else Color.Transparent)
                                                    .combinedClickable(
                                                        onClick = {
                                                            onSelectSheet(idx)
                                                            showSheetList = false
                                                            listContextIdx = null
                                                            sheetSearchQuery = ""
                                                            sheetListOverflowed = false
                                                        },
                                                        onLongClick = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            listContextIdx = idx
                                                        }
                                                    )
                                                    .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                                                    .testTag("sheet_list_item_$idx"),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            tabCol ?: if (isActive) p.themeAccent else p.divider
                                                        )
                                                )
                                                Text(
                                                    text = s.name,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isActive) rowTint else p.textPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isActive) {
                                                    Icon(
                                                        Icons.Outlined.Check,
                                                        contentDescription = "Active sheet",
                                                        tint = rowTint,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .clip(CircleShape)
                                                        .clickable { listContextIdx = idx },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Outlined.MoreVert,
                                                        contentDescription = "Sheet options for ${s.name}",
                                                        tint = p.textMuted,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Slim right-edge scrollbar indicator shown only when the list overflows its fixed max height
                                    val canScrollList by remember {
                                        derivedStateOf { listState.canScrollForward || listState.canScrollBackward }
                                    }
                                    if (canScrollList) {
                                        val barTrackColor = p.textPrimary.copy(alpha = 0.08f)
                                        val barThumbColor = p.themeAccent.copy(alpha = 0.72f)
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            val layoutInfo = listState.layoutInfo
                                            val totalItems = layoutInfo.totalItemsCount
                                            val visibleItems = layoutInfo.visibleItemsInfo.size
                                            if (totalItems > 0 && visibleItems > 0 && totalItems > visibleItems) {
                                                val padV = 4.dp.toPx()
                                                val barW = 3.dp.toPx()
                                                val barX = size.width - barW - 2.dp.toPx()
                                                val trackH = (size.height - padV * 2f).coerceAtLeast(1f)
                                                val thumbH = (trackH * visibleItems.toFloat() / totalItems.toFloat())
                                                    .coerceIn(22.dp.toPx(), trackH * 0.75f)
                                                val maxFirstIdx = (totalItems - visibleItems).coerceAtLeast(1)
                                                val firstItemH = (layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 32).coerceAtLeast(1)
                                                val firstItemFrac = (
                                                    listState.firstVisibleItemIndex +
                                                        (listState.firstVisibleItemScrollOffset / firstItemH.toFloat()).coerceIn(0f, 0.99f)
                                                    ) / maxFirstIdx.toFloat()
                                                val thumbTop = padV + ((trackH - thumbH) * firstItemFrac.coerceIn(0f, 1f))
                                                val radius = CornerRadius(barW / 2f, barW / 2f)
                                                drawRoundRect(
                                                    color = barTrackColor,
                                                    topLeft = Offset(barX, padV),
                                                    size = Size(barW, trackH),
                                                    cornerRadius = radius
                                                )
                                                drawRoundRect(
                                                    color = barThumbColor,
                                                    topLeft = Offset(barX, thumbTop),
                                                    size = Size(barW, thumbH),
                                                    cornerRadius = radius
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(navBtnW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = activeIndex > 0) { onSelectSheet(activeIndex - 1) }
                    .testTag("sheet_tabs_prev_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "Previous sheet",
                    tint = if (activeIndex > 0) p.textSecondary else p.textMuted.copy(alpha = 0.42f),
                    modifier = Modifier.size(navIconDp)
                )
            }
            Box(
                modifier = Modifier
                    .width(navBtnW)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = activeIndex < sheets.lastIndex) { onSelectSheet(activeIndex + 1) }
                    .testTag("sheet_tabs_next_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "Next sheet",
                    tint = if (activeIndex < sheets.lastIndex) p.textSecondary else p.textMuted.copy(alpha = 0.42f),
                    modifier = Modifier.size(navIconDp)
                )
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .width(0.8.dp)
                    .height(16.dp)
                    .background(p.divider)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.Bottom
            ) {
                sheets.forEachIndexed { idx, s ->
                    val active = idx == activeIndex
                    val customTabCol = s.tabColorHex?.let { Color(it) }
                    val indicatorCol = customTabCol ?: p.themeAccent
                    Box {
                        Column(
                            modifier = Modifier
                                .width(IntrinsicSize.Max)
                                .height((32f * barScale).dp)
                                .background(if (active) p.surfaceBg else Color.Transparent)
                                .combinedClickable(
                                    onClick = { onSelectSheet(idx) },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        tabContextIdx = idx
                                    }
                                )
                                .padding(horizontal = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (customTabCol != null) {
                                    Box(Modifier.size(6.dp).clip(CircleShape).background(customTabCol))
                                }
                                Text(
                                    text = s.name,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) indicatorCol else p.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = maxTabNameWidth)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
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
                            WsSheetOperationsMenuContent(
                                sheet = s,
                                idx = idx,
                                sheetCount = sheets.size,
                                onSetTabColor = { hex -> onSetSheetTabColor(idx, hex) },
                                onMove = { toIdx -> onMoveSheet(idx, toIdx) },
                                onRename = { onRenameSheet(idx) },
                                onDuplicate = { onDuplicateSheet(idx) },
                                onDelete = { onDeleteSheet(idx) },
                                onDismiss = { tabContextIdx = null }
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .width(navBtnW)
                        .height((32f * barScale).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onAddSheet)
                        .testTag("sheet_tabs_add_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add sheet", tint = p.textSecondary, modifier = Modifier.size(navIconDp))
                }
            }
        }
    }
}

// Glossy theme-synced Bottom Status Bar with user-configurable height scale, Opened Tabs badge,
// Esc / Tab / Alt keys & keyboard-open Undo/Redo/Search actions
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
    showModifierKeys: Boolean = false,
    altActive: Boolean = false,
    onToggleAlt: () -> Unit = {},
    showImeActions: Boolean = false,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onSearch: () -> Unit = {},
    openTabsCount: Int = 0,
    onOpenTabsDrawer: (() -> Unit)? = null,
    isBottomChromeHidden: Boolean = false,
    onRevealBottomChrome: (() -> Unit)? = null,
    showKeyboardToggle: Boolean = false,
    isKeyboardOpen: Boolean = false,
    onToggleKeyboard: (() -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val barScale = LocalBottomBarSizePreset.current.scale
    val panelConfig = LocalBottomPanelConfig.current
    val iconScale = panelConfig.effectiveIconScale(barScale)
    val showLabels = panelConfig.showBottomBarLabels
    val statusIconDp = (14f * iconScale).coerceIn(12f, 22f).dp
    val isOutOfResetRange = zoomPercent != 100
    val accent = p.themeAccent

    HorizontalDivider(thickness = 0.5.dp, color = p.divider)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .height(
                when {
                    showImeActions -> ((if (showLabels) 46f else 38f) * barScale).dp
                    showEditKeys || showKeyboardToggle -> ((if (showLabels) 44f else 35f) * barScale).dp
                    else -> ((if (showLabels) 36f else 27f) * barScale).dp
                }
            )
            .then(
                if (isBottomChromeHidden && onRevealBottomChrome != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRevealBottomChrome
                    )
                } else Modifier
            )
            .padding(horizontal = if (showImeActions || showEditKeys) 5.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val availWidth = maxWidth
        val compactImeLayout = (showImeActions || showEditKeys) && availWidth < 430.dp
        val ultraCompact = (showImeActions || showEditKeys) && availWidth < 360.dp
        val iconBtnSize = ((if (ultraCompact) 24f else 27f) * iconScale.coerceIn(0.88f, 1.28f)).dp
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
                            Text(
                                text = if (compactImeLayout) "Tab" else "Tab ⇥",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                maxLines = 1
                            )
                        }
                        if (showModifierKeys && panelConfig.showStatusAltKey) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (altActive) accent else p.inputBg)
                                    .border(
                                        width = if (altActive) 1.dp else 0.6.dp,
                                        color = if (altActive) accent else p.strongDivider,
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable(onClick = onToggleAlt)
                                    .padding(horizontal = keyPadH, vertical = 3.5.dp)
                                    .testTag("status_alt_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Alt",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (altActive) Color.White else p.textPrimary,
                                    maxLines = 1
                                )
                            }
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
                                    modifier = Modifier.size(statusIconDp)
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
                                    modifier = Modifier.size(statusIconDp)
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
                                    modifier = Modifier.size(statusIconDp)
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

            // Right section: single-cell keyboard toggle + responsive view mode control(s) + optional zoom % badge
            Row(
                modifier = Modifier.wrapContentWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (showKeyboardToggle && onToggleKeyboard != null) {
                    val crystal = LocalCrystalTheme.current
                    val kbPulseTransition = rememberInfiniteTransition(label = "ws_kb_glow")
                    val kbPulse by kbPulseTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 1350),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "ws_kb_glow_alpha"
                    )
                    val glowAccent = crystal.accent
                    val glowSecondary = crystal.glowStops.lastOrNull() ?: glowAccent
                    val kbW = ((if (ultraCompact) 42f else 48f) * iconScale.coerceIn(0.88f, 1.24f)).dp
                    val kbH = ((if (showLabels) 34f else if (ultraCompact) 28f else 32f) * barScale.coerceIn(0.86f, 1.22f)).dp
                    val kbShape = RoundedCornerShape(9.dp)
                    val glowAlpha = if (isKeyboardOpen) 0.30f else 0.16f + 0.14f * kbPulse
                    val borderAlpha = if (isKeyboardOpen) 0.92f else 0.55f + 0.38f * kbPulse
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .widthIn(min = kbW)
                            .height(kbH)
                            .shadow(
                                elevation = if (isKeyboardOpen) 8.dp else (4f + 4.5f * kbPulse).dp,
                                shape = kbShape,
                                ambientColor = glowAccent,
                                spotColor = glowAccent
                            )
                            .clip(kbShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        glowAccent.copy(alpha = glowAlpha),
                                        glowSecondary.copy(alpha = glowAlpha * 0.85f)
                                    )
                                )
                            )
                            .border(
                                width = 1.35.dp,
                                color = glowAccent.copy(alpha = borderAlpha),
                                shape = kbShape
                            )
                            .clickable(onClick = onToggleKeyboard)
                            .padding(horizontal = 4.dp)
                            .testTag("status_keyboard_toggle_btn"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isKeyboardOpen) Icons.Outlined.KeyboardHide else Icons.Outlined.Keyboard,
                            contentDescription = if (isKeyboardOpen) "Hide keyboard" else "Open cell keyboard",
                            tint = if (p.isDark) Color.White else glowAccent,
                            modifier = Modifier.size((21f * iconScale).coerceIn(17f, 28f).dp)
                        )
                        if (showLabels) {
                            Text(
                                text = if (isKeyboardOpen) "Hide" else "KB",
                                fontSize = 6.8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (p.isDark) Color.White else glowAccent,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.width(5.dp))
                }
                if (panelConfig.showStatusViewModes && slidesViewMode != null && onSetSlidesViewMode != null) {
                    if (showBothViewIcons) {
                        listOf(
                            Triple(WsSlidesViewMode.NORMAL, Icons.Outlined.Slideshow, "Slide"),
                            Triple(WsSlidesViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page")
                        ).forEach { (mode, icon, label) ->
                            val active = slidesViewMode == mode
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) p.activeTabBg else Color.Transparent)
                                    .clickable { onSetSlidesViewMode(mode) }
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(icon, contentDescription = label, tint = if (active) accent else p.textMuted, modifier = Modifier.size(statusIconDp))
                                if (showLabels) {
                                    Text(label, fontSize = 6.8.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) accent else p.textMuted, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        val isBreak = slidesViewMode == WsSlidesViewMode.PAGE_BREAK
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isBreak) p.activeTabBg else p.inputBg)
                                .border(0.6.dp, if (isBreak) accent.copy(alpha = 0.5f) else p.inputBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    onSetSlidesViewMode(
                                        if (isBreak) WsSlidesViewMode.NORMAL else WsSlidesViewMode.PAGE_BREAK
                                    )
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("status_view_mode_toggle"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isBreak) Icons.Outlined.InsertPageBreak else Icons.Outlined.Slideshow,
                                contentDescription = "Switch slide view mode",
                                tint = accent,
                                modifier = Modifier.size(statusIconDp)
                            )
                            if (showLabels) {
                                Text(if (isBreak) "Page" else "Slide", fontSize = 6.8.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                            }
                        }
                    }
                } else if (panelConfig.showStatusViewModes) {
                    if (showBothViewIcons) {
                        listOf(
                            Triple(WsSheetViewMode.NORMAL, Icons.Outlined.GridOn, "Grid"),
                            Triple(WsSheetViewMode.PAGE_BREAK, Icons.Outlined.InsertPageBreak, "Page")
                        ).forEach { (mode, icon, label) ->
                            val active = viewMode == mode
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) p.activeTabBg else Color.Transparent)
                                    .clickable { onSetViewMode(mode) }
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(icon, contentDescription = label, tint = if (active) accent else p.textMuted, modifier = Modifier.size(statusIconDp))
                                if (showLabels) {
                                    Text(label, fontSize = 6.8.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) accent else p.textMuted, maxLines = 1)
                                }
                            }
                        }
                    } else {
                        val isBreak = viewMode == WsSheetViewMode.PAGE_BREAK
                        Column(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isBreak) p.activeTabBg else p.inputBg)
                                .border(0.6.dp, if (isBreak) accent.copy(alpha = 0.5f) else p.inputBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    onSetViewMode(
                                        if (isBreak) WsSheetViewMode.NORMAL else WsSheetViewMode.PAGE_BREAK
                                    )
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("status_view_mode_toggle"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isBreak) Icons.Outlined.InsertPageBreak else Icons.Outlined.GridOn,
                                contentDescription = "Switch sheet view mode",
                                tint = accent,
                                modifier = Modifier.size(statusIconDp)
                            )
                            if (showLabels) {
                                Text(if (isBreak) "Page" else "Grid", fontSize = 6.8.sp, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
                            }
                        }
                    }
                }
                if (showZoomReadout && panelConfig.showStatusZoomBadge) {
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

