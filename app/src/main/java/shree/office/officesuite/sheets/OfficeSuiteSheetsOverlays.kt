package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CleaningServices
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
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatShapes
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import shree.office.engine.SheetPageBreakPlan
import shree.office.ui.components.BubbleDirection
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

// Modularized Page Break HUD, Overlay Handles, Range Selection Overlay, and Grid Context Menus
// so WsSheetsGrid stays compact and well within JVM bytecode size limits.

@Composable
internal fun WsSheetsPageBreakHudStrip(
    breakPlan: SheetPageBreakPlan,
    pageSetup: WsPageSetup,
    selectedRow: Int,
    selectedCol: Int,
    onToggleOrientation: (() -> Unit)?,
    onCyclePaperSize: (() -> Unit)?,
    onCycleMarginPreset: (() -> Unit)?,
    onToggleFitToOnePage: (() -> Unit)?,
    onSetPrintAreaToSelection: (() -> Unit)?,
    onAddPageBreakAt: ((Boolean, Int) -> Unit)?,
    onResetPageBreaks: (() -> Unit)?,
    onOpenPageSetup: () -> Unit,
    onMutatePageSetup: (((WsPageSetup) -> WsPageSetup) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val crystal = LocalCrystalTheme.current
    val pbAccent = Color(0xFF3B82F6)
    val pbText = if (p.isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
    val printAreaLabel = "${wsColLetter(breakPlan.printMinCol)}${breakPlan.printMinRow + 1}:${wsColLetter(breakPlan.printMaxCol)}${breakPlan.printMaxRow + 1}"
    var openMenu by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(crystal.dockBg.copy(alpha = if (p.isDark) 0.78f else 0.14f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(pbAccent.copy(alpha = 0.16f))
                .border(0.6.dp, pbAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Outlined.InsertPageBreak, contentDescription = null, tint = pbAccent, modifier = Modifier.size(11.dp))
            Text(
                text = "${breakPlan.totalPages} Pg • $printAreaLabel",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = pbText,
                maxLines = 1
            )
        }
        if (onMutatePageSetup != null || onToggleOrientation != null) {
            val isLand = pageSetup.orientation.equals("Landscape", true)
            Box {
                WsPageHudChip(
                    icon = if (isLand) Icons.Outlined.StayCurrentLandscape else Icons.Outlined.StayCurrentPortrait,
                    label = if (isLand) "Landscape ▾" else "Portrait ▾",
                    active = isLand,
                    accent = pbAccent,
                    onClick = {
                        if (onMutatePageSetup != null) openMenu = if (openMenu == "ORI") null else "ORI"
                        else onToggleOrientation?.invoke()
                    }
                )
                CrystalFloatingPopup(
                    expanded = openMenu == "ORI",
                    onDismissRequest = { openMenu = null },
                    direction = BubbleDirection.ROLL_DOWN
                ) {
                    listOf("Portrait", "Landscape").forEach { opt ->
                        WsMenuItem(opt, {
                            onMutatePageSetup?.invoke { it.copy(orientation = opt) }
                            openMenu = null
                        }, selected = pageSetup.orientation.equals(opt, true))
                    }
                }
            }
        }
        if (onMutatePageSetup != null || onCyclePaperSize != null) {
            Box {
                WsPageHudChip(
                    icon = Icons.Outlined.Description,
                    label = "${pageSetup.paperSize} ▾",
                    active = false,
                    accent = pbAccent,
                    onClick = {
                        if (onMutatePageSetup != null) openMenu = if (openMenu == "PAPER") null else "PAPER"
                        else onCyclePaperSize?.invoke()
                    }
                )
                CrystalFloatingPopup(
                    expanded = openMenu == "PAPER",
                    onDismissRequest = { openMenu = null },
                    direction = BubbleDirection.ROLL_DOWN
                ) {
                    listOf("A4", "Letter", "Legal", "A3").forEach { sz ->
                        WsMenuItem(sz, {
                            onMutatePageSetup?.invoke { it.copy(paperSize = sz) }
                            openMenu = null
                        }, selected = pageSetup.paperSize.equals(sz, true))
                    }
                }
            }
        }
        if (onMutatePageSetup != null || onCycleMarginPreset != null) {
            Box {
                WsPageHudChip(
                    icon = Icons.Outlined.Margin,
                    label = "${pageSetup.marginPreset} ▾",
                    active = pageSetup.marginPreset != "Normal",
                    accent = pbAccent,
                    onClick = {
                        if (onMutatePageSetup != null) openMenu = if (openMenu == "MARGIN") null else "MARGIN"
                        else onCycleMarginPreset?.invoke()
                    }
                )
                CrystalFloatingPopup(
                    expanded = openMenu == "MARGIN",
                    onDismissRequest = { openMenu = null },
                    direction = BubbleDirection.ROLL_DOWN
                ) {
                    listOf("Normal", "Narrow", "Wide").forEach { preset ->
                        WsMenuItem(preset, {
                            onMutatePageSetup?.invoke { ps ->
                                when (preset) {
                                    "Narrow" -> ps.copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.45f, bottomIn = 0.45f)
                                    "Wide" -> ps.copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f)
                                    else -> ps.copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f)
                                }
                            }
                            openMenu = null
                        }, selected = pageSetup.marginPreset.equals(preset, true))
                    }
                }
            }
        }
        if (onMutatePageSetup != null || onToggleFitToOnePage != null) {
            val scaleLabel = when {
                pageSetup.fitToOnePage -> "Fit 1 Pg ▾"
                pageSetup.fitWidthPages == 1 && pageSetup.fitHeightPages == 0 -> "Fit Cols ▾"
                else -> "${pageSetup.fitScalePct}% ▾"
            }
            Box {
                WsPageHudChip(
                    icon = Icons.Outlined.Tune,
                    label = scaleLabel,
                    active = pageSetup.fitToOnePage || pageSetup.fitWidthPages > 0 || pageSetup.fitScalePct != 100,
                    accent = pbAccent,
                    onClick = {
                        if (onMutatePageSetup != null) openMenu = if (openMenu == "SCALE") null else "SCALE"
                        else onToggleFitToOnePage?.invoke()
                    }
                )
                CrystalFloatingPopup(
                    expanded = openMenu == "SCALE",
                    onDismissRequest = { openMenu = null },
                    direction = BubbleDirection.ROLL_DOWN
                ) {
                    WsMenuItem("Fit Sheet on 1 Page", {
                        onMutatePageSetup?.invoke { it.copy(fitToOnePage = true, fitWidthPages = 1, fitHeightPages = 1) }
                        openMenu = null
                    }, selected = pageSetup.fitToOnePage)
                    WsMenuItem("Fit All Columns on 1 Page", {
                        onMutatePageSetup?.invoke { it.copy(fitToOnePage = false, fitWidthPages = 1, fitHeightPages = 0) }
                        openMenu = null
                    }, selected = !pageSetup.fitToOnePage && pageSetup.fitWidthPages == 1)
                    WsMenuItem("100% (Actual Size)", {
                        onMutatePageSetup?.invoke { it.copy(fitToOnePage = false, fitWidthPages = 0, fitHeightPages = 0, fitScalePct = 100) }
                        openMenu = null
                    }, selected = !pageSetup.fitToOnePage && pageSetup.fitWidthPages == 0 && pageSetup.fitScalePct == 100)
                    WsMenuItem("85% Scale", {
                        onMutatePageSetup?.invoke { it.copy(fitToOnePage = false, fitWidthPages = 0, fitHeightPages = 0, fitScalePct = 85) }
                        openMenu = null
                    }, selected = !pageSetup.fitToOnePage && pageSetup.fitScalePct == 85)
                    WsMenuItem("70% Scale", {
                        onMutatePageSetup?.invoke { it.copy(fitToOnePage = false, fitWidthPages = 0, fitHeightPages = 0, fitScalePct = 70) }
                        openMenu = null
                    }, selected = !pageSetup.fitToOnePage && pageSetup.fitScalePct == 70)
                    HorizontalDivider(color = p.divider, thickness = 0.5.dp)
                    WsMenuItem("Custom Page Setup...", { openMenu = null; onOpenPageSetup() })
                }
            }
        }
        if (onSetPrintAreaToSelection != null) {
            WsPageHudChip(
                icon = Icons.Outlined.GridOn,
                label = "Set Area",
                active = pageSetup.printArea != null,
                accent = p.sheetsGreen,
                onClick = onSetPrintAreaToSelection
            )
        }
        if (onAddPageBreakAt != null) {
            WsPageHudChip(
                icon = Icons.Outlined.Add,
                label = "R-Break",
                active = selectedRow in pageSetup.pageBreaks,
                accent = pbAccent,
                onClick = { onAddPageBreakAt(true, selectedRow) }
            )
            WsPageHudChip(
                icon = Icons.Outlined.Add,
                label = "C-Break",
                active = selectedCol in pageSetup.colPageBreaks,
                accent = pbAccent,
                onClick = { onAddPageBreakAt(false, selectedCol) }
            )
        }
        if (onResetPageBreaks != null) {
            WsPageHudChip(
                icon = Icons.Outlined.RestartAlt,
                label = "Reset",
                active = false,
                accent = p.textSecondary,
                onClick = onResetPageBreaks
            )
        }
        WsPageHudChip(
            icon = Icons.Outlined.Settings,
            label = "Setup",
            active = false,
            accent = pbAccent,
            onClick = onOpenPageSetup
        )
    }
    HorizontalDivider(thickness = 0.6.dp, color = pbAccent.copy(alpha = 0.35f))
}

@Composable
private fun WsContextCompactPill(
    label: String,
    accent: Color,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else accent,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (selected) accent else p.surfaceBg.copy(alpha = 0.65f))
                .border(0.6.dp, if (selected) accent else p.divider, RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun WsSheetsRowContextMenu(
    row: Int,
    expanded: Boolean,
    initialRowHeightDp: Float,
    lastInsertRowCount: Int,
    hasClipboard: Boolean,
    selectedRowRange: IntRange?,
    selectAll: Boolean,
    hasHiddenRows: Boolean,
    isFrozenAtRow: Boolean,
    isRowGrouped: Boolean,
    hasGroupedRows: Boolean = false,
    isRowGroupCollapsed: Boolean = false,
    onDismiss: () -> Unit,
    onRowAction: (String, Int) -> Unit,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onSetRowHeight: ((Int, Float) -> Unit)?,
    onClearSelection: (() -> Unit)?
) {
    val p = LocalWsPalette.current
    val rangeCount = if (selectedRowRange != null && row in selectedRowRange) selectedRowRange.count() else 1
    val isMulti = rangeCount > 1
    val headerLabel = if (isMulti && selectedRowRange != null) {
        "Rows ${selectedRowRange.first + 1}–${selectedRowRange.last + 1} ($rangeCount)"
    } else {
        "Row ${row + 1}"
    }
    CrystalFloatingPopup(expanded = expanded, onDismissRequest = onDismiss) {
        val curH = initialRowHeightDp.roundToInt()
        Row(
            modifier = Modifier
                .width(248.dp)
                .background(p.sheetsGreen.copy(alpha = if (p.isDark) 0.16f else 0.08f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(headerLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.sheetsGreen)
            Text("$curH dp", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WsContextMiniAction(Icons.Outlined.ContentCopy, "Copy", p.textPrimary) { onRowAction("COPY_ROW", row); onDismiss() }
            if (hasClipboard) {
                WsContextMiniAction(Icons.Outlined.ContentPaste, "Paste", p.sheetsGreen) { onRowAction("PASTE_ROW", row); onDismiss() }
            }
            WsContextMiniAction(Icons.Outlined.Add, "Below", p.sheetsGreen) { onRowAction("INSERT_BELOW", row); onDismiss() }
            WsContextMiniAction(Icons.Outlined.CleaningServices, "Clear", p.textPrimary) {
                onRowAction(if (isMulti) "CLEAR_RANGE" else "CLEAR", row)
                onDismiss()
            }
            WsContextMiniAction(Icons.Outlined.DeleteOutline, "Del", Color(0xFFDC2626)) {
                onRowAction(if (isMulti) "DELETE_RANGE" else "DELETE", row)
                onDismiss()
            }
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Insert", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.width(38.dp))
            WsContextCompactPill("+1 Above", p.sheetsGreen) {
                if (onInsertRowsCount != null) onInsertRowsCount(row, 1) else onRowAction("INSERT_ABOVE", row)
                onDismiss()
            }
            WsContextCompactPill("+3 Above", p.sheetsGreen) {
                if (onInsertRowsCount != null) onInsertRowsCount(row, 3) else onRowAction("INSERT_ABOVE_3", row)
                onDismiss()
            }
            WsContextCompactPill("+1 Below", p.textPrimary) {
                onRowAction("INSERT_BELOW", row)
                onDismiss()
            }
        }
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Height", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.width(38.dp))
            WsContextCompactPill("AutoFit", p.sheetsGreen) { onRowAction("AUTOFIT_ROW", row); onDismiss() }
            WsContextCompactPill("20", p.textPrimary, selected = curH in 18..21) { onSetRowHeight?.invoke(row, 20f); onDismiss() }
            WsContextCompactPill("24", p.textPrimary, selected = curH in 22..27) { onSetRowHeight?.invoke(row, 24f); onDismiss() }
            WsContextCompactPill("36", p.textPrimary, selected = curH >= 32) { onSetRowHeight?.invoke(row, 36f); onDismiss() }
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        WsHybridMenuItem(
            Icons.Outlined.PushPin,
            if (isFrozenAtRow) "Unfreeze Rows" else "Freeze up to Row ${row + 1}",
            if (isFrozenAtRow) Color(0xFF2563EB) else p.textPrimary
        ) {
            onRowAction(if (isFrozenAtRow) "UNFREEZE_ROWS" else "FREEZE_ROW", row)
            onDismiss()
        }
        WsHybridMenuItem(
            Icons.Outlined.VisibilityOff,
            if (isMulti) "Hide $rangeCount Rows" else "Hide Row ${row + 1}",
            p.textPrimary
        ) {
            onRowAction("HIDE_ROW", row)
            onDismiss()
        }
        if (hasHiddenRows) {
            WsHybridMenuItem(Icons.Outlined.Visibility, "Unhide All Rows", p.sheetsGreen) {
                onRowAction("UNHIDE_ROWS", row)
                onDismiss()
            }
        }
        WsHybridMenuItem(
            if (isRowGrouped) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
            if (isRowGrouped) "Ungroup Row(s)" else if (isMulti) "Group $rangeCount Rows" else "Group Row",
            p.textPrimary
        ) {
            onRowAction(if (isRowGrouped) "UNGROUP_ROWS" else "GROUP_ROWS", row)
            onDismiss()
        }
        if (hasGroupedRows) {
            WsHybridMenuItem(
                if (isRowGroupCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                if (isRowGroupCollapsed) "Expand Grouped Rows" else "Collapse Grouped Rows",
                p.sheetsGreen
            ) {
                onRowAction("TOGGLE_GROUP_ROWS", row)
                onDismiss()
            }
        }
        WsHybridMenuItem(
            Icons.Outlined.FormatClear,
            if (isMulti) "Clear Format ($rangeCount Rows)" else "Clear Format Only",
            p.textPrimary
        ) {
            onRowAction(if (isMulti) "CLEAR_FORMAT_RANGE" else "CLEAR_FORMAT", row)
            onDismiss()
        }
        if (onClearSelection != null && (selectedRowRange != null || selectAll)) {
            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            WsHybridMenuItem(Icons.Outlined.Close, "Clear Selection", Color(0xFF2563EB)) { onClearSelection(); onDismiss() }
        }
    }
}

@Composable
internal fun WsSheetsColContextMenu(
    col: Int,
    expanded: Boolean,
    initialColWidthDp: Float,
    lastInsertColCount: Int,
    hasClipboard: Boolean,
    showClearSelection: Boolean,
    selectedColRange: IntRange? = null,
    isFrozenAtCol: Boolean = false,
    isFilteredOnCol: Boolean = false,
    hasHiddenCols: Boolean = false,
    isColGrouped: Boolean = false,
    hasGroupedCols: Boolean = false,
    isColGroupCollapsed: Boolean = false,
    onDismiss: () -> Unit,
    onColAction: (String, Int) -> Unit,
    onInsertColsCount: ((Int, Int) -> Unit)?,
    onSetColWidth: ((Int, Float) -> Unit)?,
    onClearSelection: (() -> Unit)?
) {
    val p = LocalWsPalette.current
    val rangeCount = if (selectedColRange != null && col in selectedColRange) selectedColRange.count() else 1
    val isMulti = rangeCount > 1
    val headerLabel = if (isMulti && selectedColRange != null) {
        "Cols ${wsColLetter(selectedColRange.first)}–${wsColLetter(selectedColRange.last)} ($rangeCount)"
    } else {
        "Column ${wsColLetter(col)}"
    }
    CrystalFloatingPopup(expanded = expanded, onDismissRequest = onDismiss) {
        val curW = initialColWidthDp.roundToInt()
        Row(
            modifier = Modifier
                .width(248.dp)
                .background(p.sheetsGreen.copy(alpha = if (p.isDark) 0.16f else 0.08f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(headerLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.sheetsGreen)
            Text("$curW dp", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WsContextMiniAction(Icons.Outlined.ContentCopy, "Copy", p.textPrimary) { onColAction("COPY_COL", col); onDismiss() }
            if (hasClipboard) {
                WsContextMiniAction(Icons.Outlined.ContentPaste, "Paste", p.sheetsGreen) { onColAction("PASTE_COL", col); onDismiss() }
            }
            WsContextMiniAction(Icons.Outlined.SwapVert, "A→Z", p.textPrimary) { onColAction("SORT_ASC", col); onDismiss() }
            WsContextMiniAction(Icons.Outlined.SwapVert, "Z→A", p.textPrimary) { onColAction("SORT_DESC", col); onDismiss() }
            WsContextMiniAction(Icons.Outlined.CleaningServices, "Clear", p.textPrimary) {
                onColAction(if (isMulti) "CLEAR_RANGE" else "CLEAR", col)
                onDismiss()
            }
            WsContextMiniAction(Icons.Outlined.DeleteOutline, "Del", Color(0xFFDC2626)) {
                onColAction(if (isMulti) "DELETE_RANGE" else "DELETE", col)
                onDismiss()
            }
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Insert", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.width(38.dp))
            WsContextCompactPill("+1 Left", p.sheetsGreen) {
                if (onInsertColsCount != null) onInsertColsCount(col, 1) else onColAction("INSERT_LEFT", col)
                onDismiss()
            }
            WsContextCompactPill("+3 Left", p.sheetsGreen) {
                if (onInsertColsCount != null) onInsertColsCount(col, 3) else onColAction("INSERT_LEFT_3", col)
                onDismiss()
            }
            WsContextCompactPill("+1 Right", p.textPrimary) {
                onColAction("INSERT_RIGHT", col)
                onDismiss()
            }
        }
        Row(
            modifier = Modifier.width(248.dp).padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("Width", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.width(38.dp))
            WsContextCompactPill("AutoFit", p.sheetsGreen) { onColAction("AUTOFIT", col); onDismiss() }
            WsContextCompactPill("56", p.textPrimary, selected = curW in 36..62) { onSetColWidth?.invoke(col, 56f); onDismiss() }
            WsContextCompactPill("74", p.textPrimary, selected = curW in 63..90) { onSetColWidth?.invoke(col, 74f); onDismiss() }
            WsContextCompactPill("115", p.textPrimary, selected = curW >= 100) { onSetColWidth?.invoke(col, 115f); onDismiss() }
        }
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        WsHybridMenuItem(
            Icons.Outlined.PushPin,
            if (isFrozenAtCol) "Unfreeze Columns" else "Freeze up to Col ${wsColLetter(col)}",
            if (isFrozenAtCol) Color(0xFF2563EB) else p.textPrimary
        ) {
            onColAction(if (isFrozenAtCol) "UNFREEZE_COLS" else "FREEZE_COL", col)
            onDismiss()
        }
        WsHybridMenuItem(
            Icons.Outlined.VisibilityOff,
            if (isMulti) "Hide $rangeCount Cols" else "Hide Col ${wsColLetter(col)}",
            p.textPrimary
        ) {
            onColAction("HIDE_COL", col)
            onDismiss()
        }
        if (hasHiddenCols) {
            WsHybridMenuItem(Icons.Outlined.Visibility, "Unhide All Cols", p.sheetsGreen) {
                onColAction("UNHIDE_COLS", col)
                onDismiss()
            }
        }
        WsHybridMenuItem(
            if (isColGrouped) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
            if (isColGrouped) "Ungroup Col(s)" else if (isMulti) "Group $rangeCount Cols" else "Group Col",
            p.textPrimary
        ) {
            onColAction(if (isColGrouped) "UNGROUP_COLS" else "GROUP_COLS", col)
            onDismiss()
        }
        if (hasGroupedCols) {
            WsHybridMenuItem(
                if (isColGroupCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                if (isColGroupCollapsed) "Expand Grouped Cols" else "Collapse Grouped Cols",
                p.sheetsGreen
            ) {
                onColAction("TOGGLE_GROUP_COLS", col)
                onDismiss()
            }
        }
        WsHybridMenuItem(
            Icons.Outlined.FilterAlt,
            if (isFilteredOnCol) "Clear Column Filter" else "AutoFilter ${wsColLetter(col)}",
            if (isFilteredOnCol) Color(0xFF2563EB) else p.textPrimary
        ) {
            onColAction("TOGGLE_FILTER", col)
            onDismiss()
        }
        WsHybridMenuItem(
            Icons.Outlined.FormatClear,
            if (isMulti) "Clear Format ($rangeCount Cols)" else "Clear Format Only",
            p.textPrimary
        ) {
            onColAction(if (isMulti) "CLEAR_FORMAT_RANGE" else "CLEAR_FORMAT", col)
            onDismiss()
        }
        if (onClearSelection != null && showClearSelection) {
            HorizontalDivider(color = p.divider, thickness = 0.6.dp)
            WsHybridMenuItem(Icons.Outlined.Close, "Clear Selection", Color(0xFF2563EB)) { onClearSelection(); onDismiss() }
        }
    }
}

@Composable
internal fun WsSheetsCellContextMenu(
    row: Int,
    col: Int,
    expanded: Boolean,
    style: WsCellStyle?,
    linkUrl: String?,
    rawValue: String = "",
    hasComment: Boolean = false,
    hasClipboard: Boolean = false,
    selectedCellRange: WsCellRange? = null,
    isMergedAtCell: Boolean = false,
    lastInsertRowCount: Int,
    onDismiss: () -> Unit,
    onCellAction: (String, Int, Int) -> Unit,
    onRowAction: (String, Int) -> Unit,
    onColAction: (String, Int) -> Unit,
    onStartInlineEdit: (Int, Int) -> Unit,
    onSetCellFillColor: ((Int, Int, Color?) -> Unit)?,
    onSetCellTextColor: ((Int, Int, Color?) -> Unit)?,
    onInsertRowsCount: ((Int, Int) -> Unit)?,
    onInsertColsCount: ((Int, Int) -> Unit)?,
    onOpenFormatCells: ((Int, Int) -> Unit)?,
    onOpenHyperlink: ((Int, Int) -> Unit)?,
    onOpenComment: ((Int, Int) -> Unit)? = null,
    onOpenLink: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val isFormula = rawValue.trimStart().startsWith("=")
    val hasMultiCellRange = selectedCellRange != null && !selectedCellRange.isSingleCell

    CrystalFloatingPopup(expanded = expanded, onDismissRequest = onDismiss) {
        var colorPanel by remember(expanded) { mutableStateOf<String?>(null) }
        var subPanel by remember(expanded) { mutableStateOf<String?>(null) }
        var insCnt by remember(expanded, lastInsertRowCount) { mutableIntStateOf(lastInsertRowCount.coerceIn(1, 99)) }

        // Row 1: Clipboard & Painter (Paste visually dims when clipboard empty)
        Row(
            modifier = Modifier
                .width(244.dp)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WsContextMiniAction(Icons.Outlined.ContentCut, "Cut", p.textPrimary) { onCellAction("CUT", row, col); onDismiss() }
            WsContextMiniAction(Icons.Outlined.ContentCopy, "Copy", p.textPrimary) { onCellAction("COPY", row, col); onDismiss() }
            WsContextMiniAction(
                Icons.Outlined.ContentPaste,
                "Paste",
                if (hasClipboard) p.sheetsGreen else p.textMuted.copy(alpha = 0.45f)
            ) {
                if (hasClipboard) {
                    onCellAction("PASTE", row, col)
                    onDismiss()
                }
            }
            WsContextMiniAction(Icons.Outlined.FormatPaint, "Painter", p.textPrimary) { onCellAction("PAINTER", row, col); onDismiss() }
            WsContextMiniAction(Icons.Outlined.CleaningServices, "Clear", Color(0xFFDC2626)) { onCellAction("CLEAR", row, col); onDismiss() }
        }
        HorizontalDivider(color = p.divider, thickness = 0.55.dp)

        // Row 2: Quick Formatting & Color Toggles WITH short labels
        Row(
            modifier = Modifier
                .width(244.dp)
                .padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            WsContextMiniAction(Icons.Outlined.Edit, "Edit", p.sheetsGreen) { onStartInlineEdit(row, col); onDismiss() }
            WsContextMiniAction(
                Icons.Outlined.FormatBold,
                "Bold",
                if (style?.bold == true) p.sheetsGreen else p.textPrimary
            ) { onCellAction("BOLD", row, col) }
            WsContextMiniAction(
                Icons.Outlined.FormatItalic,
                "Italic",
                if (style?.italic == true) p.sheetsGreen else p.textPrimary
            ) { onCellAction("ITALIC", row, col) }
            WsContextMiniAction(
                Icons.AutoMirrored.Outlined.WrapText,
                "Wrap",
                if (style?.wrapText == true) p.sheetsGreen else p.textPrimary
            ) { onCellAction("WRAP", row, col) }
            WsContextMiniAction(
                Icons.Outlined.FormatColorFill,
                "Fill",
                if (colorPanel == "FILL") p.sheetsGreen else (style?.fillColor ?: p.textPrimary)
            ) { colorPanel = if (colorPanel == "FILL") null else "FILL" }
            WsContextMiniAction(
                Icons.Outlined.FormatColorText,
                "Color",
                if (colorPanel == "TEXT") p.sheetsGreen else (style?.textColor ?: p.textPrimary)
            ) { colorPanel = if (colorPanel == "TEXT") null else "TEXT" }
        }

        if (colorPanel != null) {
            val isFill = colorPanel == "FILL"
            val swatches = if (isFill) {
                listOf<Color?>(null, Color(0xFFFEF08A), Color(0xFFDCFCE7), Color(0xFFDBEAFE), Color(0xFFFEE2E2), Color(0xFFF3E8FF), Color(0xFF1E293B))
            } else {
                listOf<Color?>(null, Color(0xFF111827), Color(0xFFDC2626), Color(0xFF2563EB), Color(0xFF107C41), Color(0xFFD97706), Color(0xFF7C3AED))
            }
            Row(
                modifier = Modifier
                    .width(244.dp)
                    .background(p.surfaceBg.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                swatches.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(swatch ?: p.inputBg)
                            .border(
                                width = 1.dp,
                                color = if (swatch == null) Color(0xFFDC2626).copy(alpha = 0.65f) else p.strongDivider,
                                shape = CircleShape
                            )
                            .clickable {
                                if (isFill) onSetCellFillColor?.invoke(row, col, swatch)
                                else onSetCellTextColor?.invoke(row, col, swatch)
                                colorPanel = null
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (swatch == null) {
                            Icon(Icons.Outlined.Close, contentDescription = "Reset color", tint = Color(0xFFDC2626), modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }

        // Dynamic Context Section (ranked first by active clipboard / formula / link / merge state)
        HorizontalDivider(color = p.divider, thickness = 0.6.dp)
        if (hasClipboard) {
            WsHybridMenuItem(Icons.Outlined.ContentPaste, "Paste Special...", p.sheetsGreen) {
                subPanel = if (subPanel == "PASTE_SPECIAL") null else "PASTE_SPECIAL"
            }
            if (subPanel == "PASTE_SPECIAL") {
                Row(
                    modifier = Modifier
                        .width(244.dp)
                        .background(p.surfaceBg.copy(alpha = 0.45f))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    WsContextCompactPill("Values", p.sheetsGreen) { onCellAction("PASTE_VALUES", row, col); onDismiss() }
                    WsContextCompactPill("Formats", p.textPrimary) { onCellAction("PASTE_FORMATS", row, col); onDismiss() }
                    WsContextCompactPill("Transpose", p.textPrimary) { onCellAction("PASTE_TRANSPOSE", row, col); onDismiss() }
                }
            }
        }
        if (isFormula) {
            WsHybridMenuItem(Icons.Outlined.Functions, "Convert Formula to Value", p.sheetsGreen) {
                onCellAction("CONVERT_TO_VALUE", row, col); onDismiss()
            }
            WsHybridMenuItem(Icons.Outlined.Tune, "Trace Precedents", Color(0xFF2563EB)) {
                onCellAction("TRACE_PRECEDENTS", row, col); onDismiss()
            }
        }
        if (!linkUrl.isNullOrBlank()) {
            WsHybridMenuItem(Icons.Outlined.Link, "Open Hyperlink", Color(0xFF2563EB)) {
                onOpenLink(linkUrl); onDismiss()
            }
        }
        if (hasMultiCellRange) {
            WsHybridMenuItem(Icons.Outlined.GridOn, "Merge Selected Cells", p.sheetsGreen) {
                onCellAction("MERGE_CELL", row, col); onDismiss()
            }
        }
        if (isMergedAtCell) {
            WsHybridMenuItem(Icons.Outlined.GridOn, "Unmerge Cells", p.textPrimary) {
                onCellAction("UNMERGE_CELL", row, col); onDismiss()
            }
        }

        WsHybridMenuItem(Icons.Outlined.AddBox, "Insert...", p.sheetsGreen) {
            subPanel = if (subPanel == "INSERT") null else "INSERT"
        }
        if (subPanel == "INSERT") {
            Column(
                modifier = Modifier
                    .width(244.dp)
                    .background(p.surfaceBg.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Count:", fontSize = 10.sp, color = p.textSecondary)
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(p.inputBg).clickable { insCnt = (insCnt - 1).coerceAtLeast(1) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Remove, null, tint = p.textPrimary, modifier = Modifier.size(12.dp)) }
                    Text("$insCnt", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.padding(horizontal = 4.dp))
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)).background(p.inputBg).clickable { insCnt = (insCnt + 1).coerceAtMost(99) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Add, null, tint = p.textPrimary, modifier = Modifier.size(12.dp)) }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "+ $insCnt Row(s)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.sheetsGreen,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.sheetsGreen.copy(alpha = 0.14f))
                            .clickable {
                                if (onInsertRowsCount != null) onInsertRowsCount(row, insCnt)
                                else repeat(insCnt) { onRowAction("INSERT_ABOVE", row) }
                                onDismiss()
                            }
                            .padding(vertical = 5.dp)
                    )
                    Text(
                        "+ $insCnt Col(s)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.sheetsGreen,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.sheetsGreen.copy(alpha = 0.14f))
                            .clickable {
                                if (onInsertColsCount != null) onInsertColsCount(col, insCnt)
                                else repeat(insCnt) { onColAction("INSERT_LEFT", col) }
                                onDismiss()
                            }
                            .padding(vertical = 5.dp)
                    )
                }
            }
        }
        WsHybridMenuItem(Icons.Outlined.DeleteOutline, "Delete...", Color(0xFFDC2626)) {
            subPanel = if (subPanel == "DELETE") null else "DELETE"
        }
        if (subPanel == "DELETE") {
            Row(
                modifier = Modifier
                    .width(244.dp)
                    .background(p.surfaceBg.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Delete Row",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFDC2626),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFDC2626).copy(alpha = 0.12f))
                        .clickable { onRowAction("DELETE", row); onDismiss() }
                        .padding(vertical = 5.dp)
                )
                Text(
                    "Delete Col",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFDC2626),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFDC2626).copy(alpha = 0.12f))
                        .clickable { onColAction("DELETE", col); onDismiss() }
                        .padding(vertical = 5.dp)
                )
            }
        }
        if (onOpenComment != null) {
            WsHybridMenuItem(
                Icons.Outlined.ChatBubbleOutline,
                if (hasComment) "Edit Comment..." else "Add Comment...",
                p.textPrimary
            ) {
                onOpenComment(row, col); onDismiss()
            }
        }
        WsHybridMenuItem(Icons.Outlined.FormatClear, "Clear Format Only", p.textPrimary) {
            onCellAction("CLEAR_FORMAT", row, col)
            onDismiss()
        }
        WsHybridMenuItem(Icons.Outlined.FormatShapes, "Format Cells...", p.themeAccent) {
            onOpenFormatCells?.invoke(row, col)
            onDismiss()
        }
        WsHybridMenuItem(Icons.Outlined.Link, if (linkUrl.isNullOrBlank()) "Add Hyperlink..." else "Edit Hyperlink...", Color(0xFF2563EB)) {
            onOpenHyperlink?.invoke(row, col)
            onDismiss()
        }
    }
}

// Smooth 2D edge auto-scroller active during range selection, auto-fill, or page-break/print-area dragging.
// Scrolls both X and Y axes simultaneously whenever the pointer target nears any edge of the visible viewport.
@Composable
private fun Sheet2DEdgeAutoScrollEffect(
    active: Boolean,
    targetGridXdp: Float,
    targetGridYdp: Float,
    hScroll: ScrollState?,
    vScroll: ScrollState?,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    enableX: Boolean = true,
    enableY: Boolean = true,
    onScrolled: () -> Unit = {}
) {
    if (!active || hScroll == null || vScroll == null || viewportWidthDp <= 0f || viewportHeightDp <= 0f) return
    val density = LocalDensity.current
    val latestTargetX by rememberUpdatedState(targetGridXdp)
    val latestTargetY by rememberUpdatedState(targetGridYdp)
    val latestOnScrolled by rememberUpdatedState(onScrolled)
    LaunchedEffect(active, enableX, enableY, viewportWidthDp, viewportHeightDp) {
        // Early initiation: starts gentle scrolling from bottom 30%, top 22%, and sides 25% of viewport
        val edgeBottomDp = (viewportHeightDp * 0.30f).coerceIn(80f, 220f)
        val edgeTopDp = (viewportHeightDp * 0.22f).coerceIn(60f, 160f)
        val edgeXdp = (viewportWidthDp * 0.25f).coerceIn(60f, 180f)

        val minPxPerFrame = with(density) { 2.5.dp.toPx() }
        val maxPxPerFrame = with(density) { 30.dp.toPx() }
        var lastFrameNanos = 0L

        while (true) {
            val frameNanos = withFrameNanos { it }
            // English: Normalize scroll velocity against a 60fps frame step so 90/120Hz displays stay silky smooth without jitter
            val dtFactor = if (lastFrameNanos == 0L) 1f
            else ((frameNanos - lastFrameNanos) / 16_666_667f).coerceIn(0.4f, 2.0f)
            lastFrameNanos = frameNanos

            val viewLeft = with(density) { hScroll.value.toDp().value }
            val viewTop = with(density) { vScroll.value.toDp().value }
            val viewRight = viewLeft + viewportWidthDp
            val viewBottom = viewTop + viewportHeightDp

            var dx = 0f
            var dy = 0f
            if (enableX) {
                val distRight = viewRight - latestTargetX
                val distLeft = latestTargetX - viewLeft
                if (distRight < edgeXdp) {
                    val ratio = ((edgeXdp - distRight) / edgeXdp).coerceIn(0f, 2.5f)
                    dx = (minPxPerFrame + (maxPxPerFrame - minPxPerFrame) * ratio.pow(1.45f)) * dtFactor
                } else if (distLeft < edgeXdp) {
                    val ratio = ((edgeXdp - distLeft) / edgeXdp).coerceIn(0f, 2.5f)
                    dx = -(minPxPerFrame + (maxPxPerFrame - minPxPerFrame) * ratio.pow(1.45f)) * dtFactor
                }
            }
            if (enableY) {
                val distBot = viewBottom - latestTargetY
                val distTop = latestTargetY - viewTop
                if (distBot < edgeBottomDp) {
                    // Early bottom 30% zone: starts gentle and accelerates smoothly as hand goes lower
                    val ratio = ((edgeBottomDp - distBot) / edgeBottomDp).coerceIn(0f, 2.6f)
                    dy = (minPxPerFrame + (maxPxPerFrame - minPxPerFrame) * ratio.pow(1.45f)) * dtFactor
                } else if (distTop < edgeTopDp) {
                    val ratio = ((edgeTopDp - distTop) / edgeTopDp).coerceIn(0f, 2.6f)
                    dy = -(minPxPerFrame + (maxPxPerFrame - minPxPerFrame) * ratio.pow(1.45f)) * dtFactor
                }
            }
            val scrolledX = if (abs(dx) > 0.25f) hScroll.scrollBy(dx) else 0f
            val scrolledY = if (abs(dy) > 0.25f) vScroll.scrollBy(dy) else 0f
            if (abs(scrolledX) > 0.2f || abs(scrolledY) > 0.2f) {
                latestOnScrolled()
            }
        }
    }
}

@Composable
internal fun WsSheetsCellRangeOverlay(
    normCellRange: WsCellRange?,
    effectiveRowRange: IntRange?,
    effectiveColRange: IntRange?,
    selectAll: Boolean,
    selectedRow: Int,
    selectedCol: Int,
    numCols: Int,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    activeResizingCol: Pair<Int, Float>?,
    activeResizingRow: Pair<Int, Float>?,
    isInlineEditing: Boolean,
    hasHeaderRangeSelection: Boolean,
    onSelectCellRange: ((WsCellRange?) -> Unit)?,
    onAutoFillRange: ((srcRange: WsCellRange, targetRange: WsCellRange) -> Unit)? = null,
    hScroll: ScrollState? = null,
    vScroll: ScrollState? = null,
    viewportWidthDp: Float = 0f,
    viewportHeightDp: Float = 0f,
    onDragActiveChange: ((Boolean) -> Unit)? = null
) {
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val headerBorderColor = if (p.isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val brightRangeColor = lerp(p.sheetsGreen, Color.White, if (p.isDark) 0.24f else 0.16f)

    // Bright crisp all-round border for Row, Column, or Select-All ranges (tint opacity controlled by p.selectionTint on cells)
    if (colLeftOffsetsDp.size > 1 && rowTopOffsetsDp.size > 1 && visibleRows.isNotEmpty() && numCols > 0) {
        if (selectAll) {
            Box(
                modifier = Modifier
                    .offset(x = colLeftOffsetsDp.first().dp, y = rowTopOffsetsDp.first().dp)
                    .width((colLeftOffsetsDp.last() - colLeftOffsetsDp.first()).coerceAtLeast(16f).dp)
                    .height((rowTopOffsetsDp.last() - rowTopOffsetsDp.first()).coerceAtLeast(12f).dp)
                    .border(2.2.dp, headerBorderColor)
            )
        } else if (effectiveRowRange != null) {
            val visStart = (visibleRowIndexMap[effectiveRowRange.first] ?: 0).coerceIn(0, visibleRows.lastIndex)
            val visEnd = (visibleRowIndexMap[effectiveRowRange.last] ?: visStart).coerceIn(visStart, visibleRows.lastIndex)
            val topDp = rowTopOffsetsDp[visStart].dp
            val botDp = rowTopOffsetsDp[(visEnd + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)].dp
            val leftDp = colLeftOffsetsDp.first().dp
            val rightDp = colLeftOffsetsDp.last().dp
            Box(
                modifier = Modifier
                    .offset(x = leftDp, y = topDp)
                    .width((rightDp - leftDp).coerceAtLeast(16.dp))
                    .height((botDp - topDp).coerceAtLeast(12.dp))
                    .border(2.2.dp, headerBorderColor)
            )
        } else if (effectiveColRange != null) {
            val cStart = effectiveColRange.first.coerceIn(0, numCols - 1)
            val cEnd = effectiveColRange.last.coerceIn(cStart, numCols - 1)
            val leftDp = colLeftOffsetsDp[cStart].dp
            val rightDp = colLeftOffsetsDp[(cEnd + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)].dp
            val topDp = rowTopOffsetsDp.first().dp
            val botDp = rowTopOffsetsDp.last().dp
            Box(
                modifier = Modifier
                    .offset(x = leftDp, y = topDp)
                    .width((rightDp - leftDp).coerceAtLeast(16.dp))
                    .height((botDp - topDp).coerceAtLeast(12.dp))
                    .border(2.2.dp, headerBorderColor)
            )
        }
    }

    // Dedicated Rectangular Multi-Cell Selection Overlay & Draggable (⊕) Range Corner Handle
    if (!isInlineEditing && !hasHeaderRangeSelection &&
        colLeftOffsetsDp.size > 1 && rowTopOffsetsDp.size > 1 &&
        selectedCol in 0 until numCols
    ) {
        val selVisIdx = visibleRowIndexMap[selectedRow]
        if (selVisIdx != null) {
            val rMin = normCellRange?.startRow ?: selectedRow
            val rMax = normCellRange?.endRow ?: selectedRow
            val cMin = (normCellRange?.startCol ?: selectedCol).coerceIn(0, numCols - 1)
            val cMax = (normCellRange?.endCol ?: selectedCol).coerceIn(cMin, numCols - 1)
            val visMinR = (visibleRowIndexMap[rMin] ?: selVisIdx).coerceIn(0, visibleRows.lastIndex)
            val visMaxR = (visibleRowIndexMap[rMax] ?: selVisIdx).coerceIn(visMinR, visibleRows.lastIndex)
            val selLeftDp = colLeftOffsetsDp[cMin].dp
            val selRightDp = colLeftOffsetsDp[(cMax + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)].dp
            val selTopDp = rowTopOffsetsDp[visMinR].dp
            val selBotDp = rowTopOffsetsDp[(visMaxR + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)].dp

            if (normCellRange != null) {
                Box(
                    modifier = Modifier
                        .offset(x = selLeftDp, y = selTopDp)
                        .width((selRightDp - selLeftDp).coerceAtLeast(16.dp))
                        .height((selBotDp - selTopDp).coerceAtLeast(12.dp))
                        .border(2.2.dp, brightRangeColor)
                )
            }

            if (onSelectCellRange != null) {
                var isDraggingCellRange by remember { mutableStateOf(false) }
                var rangeDragTargetGridDp by remember { mutableStateOf(Offset.Zero) }
                var lastRangeScrollDp by remember { mutableStateOf(Offset.Zero) }
                var lastSnappedRangeKey by remember { mutableStateOf("") }
                var dragAnchorR by remember { mutableIntStateOf(rMin) }
                var dragAnchorC by remember { mutableIntStateOf(cMin) }
                var rangeHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var lastRangeRootPos by remember { mutableStateOf(Offset.Zero) }
                var hasRangeRootPos by remember { mutableStateOf(false) }
                val latestRMin by rememberUpdatedState(rMin)
                val latestCMin by rememberUpdatedState(cMin)
                val latestCMax by rememberUpdatedState(cMax)
                val latestVisMaxR by rememberUpdatedState(visMaxR)
                val latestOnSelectRange by rememberUpdatedState(onSelectCellRange)
                val latestColOffsRange by rememberUpdatedState(colLeftOffsetsDp)
                val latestRowOffsRange by rememberUpdatedState(rowTopOffsetsDp)
                val latestVisRowsRange by rememberUpdatedState(visibleRows)
                val latestOnDragActive by rememberUpdatedState(onDragActiveChange)

                fun commitRangeAtGridPoint(gridX: Float, gridY: Float) {
                    val cOffs = latestColOffsRange
                    val rOffs = latestRowOffsRange
                    val vRows = latestVisRowsRange
                    if (cOffs.size <= 1 || rOffs.size <= 1 || vRows.isEmpty()) return
                    var bestCol = 0
                    for (cc in 0 until numCols) {
                        if (cc + 1 < cOffs.size && gridX >= (cOffs[cc] + cOffs[cc + 1]) / 2f) bestCol = cc
                    }
                    var bestVisR = 0
                    for (vi in vRows.indices) {
                        if (vi + 1 < rOffs.size && gridY >= (rOffs[vi] + rOffs[vi + 1]) / 2f) bestVisR = vi
                    }
                    val targetActualR = vRows[bestVisR]
                    val snapKey = "$targetActualR:$bestCol"
                    // English: Skip duplicate commits so auto-scroll never triggers redundant grid recompositions or ghosting
                    if (snapKey == lastSnappedRangeKey) return
                    lastSnappedRangeKey = snapKey
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (targetActualR == dragAnchorR && bestCol == dragAnchorC) {
                        latestOnSelectRange?.invoke(null)
                    } else {
                        latestOnSelectRange?.invoke(WsCellRange(dragAnchorR, dragAnchorC, targetActualR, bestCol).normalized())
                    }
                }

                // True 2D edge auto-scroll while dragging cell range near any viewport border
                Sheet2DEdgeAutoScrollEffect(
                    active = isDraggingCellRange,
                    targetGridXdp = rangeDragTargetGridDp.x,
                    targetGridYdp = rangeDragTargetGridDp.y,
                    hScroll = hScroll,
                    vScroll = vScroll,
                    viewportWidthDp = viewportWidthDp,
                    viewportHeightDp = viewportHeightDp,
                    enableX = true,
                    enableY = true,
                    onScrolled = {
                        val curSX = with(density) { (hScroll?.value ?: 0).toDp().value }
                        val curSY = with(density) { (vScroll?.value ?: 0).toDp().value }
                        val nextX = rangeDragTargetGridDp.x + (curSX - lastRangeScrollDp.x)
                        val nextY = rangeDragTargetGridDp.y + (curSY - lastRangeScrollDp.y)
                        lastRangeScrollDp = Offset(curSX, curSY)
                        rangeDragTargetGridDp = Offset(nextX, nextY)
                        commitRangeAtGridPoint(nextX, nextY)
                    }
                )

                Box(
                    modifier = Modifier
                        .offset(
                            x = (selRightDp - 24.dp).coerceAtLeast(0.dp),
                            y = (selBotDp - 24.dp).coerceAtLeast(0.dp)
                        )
                        .size(48.dp)
                        .zIndex(4f)
                        .onGloballyPositioned { rangeHandleCoords = it }
                        // English: Key only on numCols so dragging up/left past the origin never cancels the active pointer stream
                        .pointerInput(numCols) {
                            detectDragGestures(
                                onDragStart = { startLocal ->
                                    isDraggingCellRange = true
                                    dragAnchorR = latestRMin
                                    dragAnchorC = latestCMin
                                    latestOnDragActive?.invoke(true)
                                    val coords = rangeHandleCoords
                                    if (coords != null && coords.isAttached) {
                                        lastRangeRootPos = coords.localToRoot(startLocal)
                                        hasRangeRootPos = true
                                    } else {
                                        hasRangeRootPos = false
                                    }
                                    val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                                    val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                                    lastRangeScrollDp = Offset(sx, sy)
                                    rangeDragTargetGridDp = Offset(
                                        latestColOffsRange[(latestCMax + 1).coerceAtMost(latestColOffsRange.lastIndex)],
                                        latestRowOffsRange[(latestVisMaxR + 1).coerceAtMost(latestRowOffsRange.lastIndex)]
                                    )
                                    lastSnappedRangeKey = ""
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    // English: Measure finger delta in root screen space so moving the handle Box never feeds back into dragAmount
                                    val coords = rangeHandleCoords
                                    val screenDeltaPx = if (coords != null && coords.isAttached) {
                                        val curRoot = coords.localToRoot(change.position)
                                        val delta = if (hasRangeRootPos) curRoot - lastRangeRootPos else dragAmount
                                        lastRangeRootPos = curRoot
                                        hasRangeRootPos = true
                                        delta
                                    } else {
                                        dragAmount
                                    }
                                    val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                                    val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                                    val nextX = rangeDragTargetGridDp.x + (screenDeltaPx.x / density.density) + (sx - lastRangeScrollDp.x)
                                    val nextY = rangeDragTargetGridDp.y + (screenDeltaPx.y / density.density) + (sy - lastRangeScrollDp.y)
                                    lastRangeScrollDp = Offset(sx, sy)
                                    rangeDragTargetGridDp = Offset(nextX, nextY)
                                    commitRangeAtGridPoint(nextX, nextY)
                                },
                                onDragEnd = {
                                    isDraggingCellRange = false
                                    hasRangeRootPos = false
                                    latestOnDragActive?.invoke(false)
                                },
                                onDragCancel = {
                                    isDraggingCellRange = false
                                    hasRangeRootPos = false
                                    latestOnDragActive?.invoke(false)
                                }
                            )
                        }
                        .testTag("ws_cell_range_drag_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    val crystal = LocalCrystalTheme.current
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .shadow(3.dp, CircleShape)
                            .clip(CircleShape)
                            .background(if (isDraggingCellRange) p.sheetsGreen else crystal.dockBg)
                            .border(1.5.dp, p.sheetsGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = "Drag to select cell range",
                            tint = if (isDraggingCellRange) Color.White else p.sheetsGreen,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                if (isDraggingCellRange && normCellRange != null) {
                    val viewLeftDp = with(density) { (hScroll?.value ?: 0).toDp().value }
                    val viewTopDp = with(density) { (vScroll?.value ?: 0).toDp().value }
                    val maxTipX = if (viewportWidthDp > 0f) (viewLeftDp + viewportWidthDp - 128f).coerceAtLeast(viewLeftDp + 4f) else selRightDp.value
                    val maxTipY = if (viewportHeightDp > 0f) (viewTopDp + viewportHeightDp - 44f).coerceAtLeast(viewTopDp + 8f) else selTopDp.value
                    // English: Clamp range dimension badge inside visible viewport so it never clips under formula bar or off-screen
                    val tipX = (selRightDp.value - 84f).coerceIn(viewLeftDp + 4f, maxTipX).dp
                    val tipY = (selTopDp.value - 26f).coerceIn(viewTopDp + 8f, maxTipY).dp
                    Text(
                        text = "${normCellRange.formatRef()} • ${normCellRange.rowCount}R×${normCellRange.colCount}C",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .offset(x = tipX, y = tipY)
                            .zIndex(6f)
                            .shadow(2.dp, RoundedCornerShape(6.dp))
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.sheetsGreen)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Smart Blue Auto-Fill Handle (drag down or right to fill numbers, dates, months, labels & formulas)
            if (onAutoFillRange != null) {
                val srcRange = remember(rMin, cMin, rMax, cMax) {
                    WsCellRange(rMin, cMin, rMax, cMax).normalized()
                }
                var isDraggingFill by remember { mutableStateOf(false) }
                var fillPreview by remember { mutableStateOf<WsCellRange?>(null) }
                var fillTargetGridDp by remember { mutableStateOf(Offset.Zero) }
                var fillStartDp by remember { mutableStateOf(Offset.Zero) }
                var lastFillScrollDp by remember { mutableStateOf(Offset.Zero) }
                var lastSnappedFillKey by remember { mutableStateOf("") }
                var dragFillSrcRange by remember { mutableStateOf(srcRange) }
                var fillHandleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                var lastFillRootPos by remember { mutableStateOf(Offset.Zero) }
                var hasFillRootPos by remember { mutableStateOf(false) }
                val latestSrcRange by rememberUpdatedState(srcRange)
                val latestFillCMin by rememberUpdatedState(cMin)
                val latestFillCMax by rememberUpdatedState(cMax)
                val latestFillVisMaxR by rememberUpdatedState(visMaxR)
                val latestColOffsFill by rememberUpdatedState(colLeftOffsetsDp)
                val latestRowOffsFill by rememberUpdatedState(rowTopOffsetsDp)
                val latestVisRowsFill by rememberUpdatedState(visibleRows)
                val latestOnFillDragActive by rememberUpdatedState(onDragActiveChange)

                fun commitFillPreviewAt(gridX: Float, gridY: Float) {
                    val cOffs = latestColOffsFill
                    val rOffs = latestRowOffsFill
                    val vRows = latestVisRowsFill
                    if (cOffs.size <= 1 || rOffs.size <= 1 || vRows.isEmpty()) return
                    val baseSrc = dragFillSrcRange
                    val dxDp = gridX - fillStartDp.x
                    val dyDp = gridY - fillStartDp.y
                    val isVert = abs(dyDp) >= abs(dxDp)
                    val nextRange = if (isVert && dyDp > 6f) {
                        var bestVisR = latestFillVisMaxR.coerceIn(0, vRows.lastIndex)
                        for (vi in bestVisR until vRows.size) {
                            if (vi + 1 < rOffs.size && gridY >= (rOffs[vi] + rOffs[vi + 1]) / 2f) bestVisR = vi
                        }
                        val targetR = vRows[bestVisR]
                        if (targetR > baseSrc.endRow) WsCellRange(baseSrc.startRow, baseSrc.startCol, targetR, baseSrc.endCol) else baseSrc
                    } else if (!isVert && dxDp > 8f) {
                        val rightStart = cOffs[(latestFillCMax + 1).coerceAtMost(cOffs.lastIndex)]
                        val targetX = rightStart + dxDp
                        var bestC = latestFillCMax.coerceIn(0, numCols - 1)
                        for (cc in bestC until numCols) {
                            if (cc + 1 < cOffs.size && targetX >= (cOffs[cc] + cOffs[cc + 1]) / 2f) bestC = cc
                        }
                        if (bestC > baseSrc.endCol) WsCellRange(baseSrc.startRow, baseSrc.startCol, baseSrc.endRow, bestC) else baseSrc
                    } else {
                        baseSrc
                    }
                    val snapKey = nextRange.formatRef()
                    // English: Skip duplicate preview updates to prevent flicker during edge auto-scroll
                    if (snapKey == lastSnappedFillKey) return
                    lastSnappedFillKey = snapKey
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    fillPreview = nextRange
                }

                // True 2D edge auto-scroll during Smart Blue Auto-Fill drag
                Sheet2DEdgeAutoScrollEffect(
                    active = isDraggingFill,
                    targetGridXdp = fillTargetGridDp.x,
                    targetGridYdp = fillTargetGridDp.y,
                    hScroll = hScroll,
                    vScroll = vScroll,
                    viewportWidthDp = viewportWidthDp,
                    viewportHeightDp = viewportHeightDp,
                    enableX = true,
                    enableY = true,
                    onScrolled = {
                        val curSX = with(density) { (hScroll?.value ?: 0).toDp().value }
                        val curSY = with(density) { (vScroll?.value ?: 0).toDp().value }
                        val nextX = fillTargetGridDp.x + (curSX - lastFillScrollDp.x)
                        val nextY = fillTargetGridDp.y + (curSY - lastFillScrollDp.y)
                        lastFillScrollDp = Offset(curSX, curSY)
                        fillTargetGridDp = Offset(nextX, nextY)
                        commitFillPreviewAt(nextX, nextY)
                    }
                )

                fillPreview?.let { prev ->
                    val pVisMinR = (visibleRowIndexMap[prev.startRow] ?: visMinR).coerceIn(0, visibleRows.lastIndex)
                    val pVisMaxR = (visibleRowIndexMap[prev.endRow] ?: visMaxR).coerceIn(pVisMinR, visibleRows.lastIndex)
                    val pLeft = colLeftOffsetsDp[prev.startCol.coerceIn(0, colLeftOffsetsDp.lastIndex)].dp
                    val pRight = colLeftOffsetsDp[(prev.endCol + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)].dp
                    val pTop = rowTopOffsetsDp[pVisMinR].dp
                    val pBot = rowTopOffsetsDp[(pVisMaxR + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)].dp
                    Box(
                        modifier = Modifier
                            .offset(x = pLeft, y = pTop)
                            .width((pRight - pLeft).coerceAtLeast(16.dp))
                            .height((pBot - pTop).coerceAtLeast(12.dp))
                            .background(Color(0xFF2563EB).copy(alpha = 0.09f))
                            .border(1.8.dp, Color(0xFF2563EB))
                    )
                    Text(
                        text = "Fill → ${prev.formatRef()}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .offset(
                                x = (pRight - 96.dp).coerceAtLeast(pLeft + 4.dp),
                                y = (pBot - 24.dp).coerceAtLeast(pTop + 4.dp)
                            )
                            .zIndex(6f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF2563EB))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Separate Blue Auto-Fill Handle from bottom-right Green (+) handle on narrow cells
                val selWidthDp = selRightDp - selLeftDp
                val fillHandleX = if (selWidthDp < 92.dp) {
                    ((selLeftDp + selRightDp) / 2f - 24.dp).coerceAtMost(selRightDp - 52.dp).coerceAtLeast(0.dp)
                } else {
                    ((selLeftDp + selRightDp) / 2f - 24.dp).coerceAtLeast(0.dp)
                }
                Box(
                    modifier = Modifier
                        .offset(
                            x = fillHandleX,
                            y = (selBotDp - 24.dp).coerceAtLeast(0.dp)
                        )
                        .size(48.dp)
                        .zIndex(4f)
                        .onGloballyPositioned { fillHandleCoords = it }
                        .pointerInput(numCols) {
                            detectDragGestures(
                                onDragStart = { startLocal ->
                                    val baseSrc = latestSrcRange
                                    dragFillSrcRange = baseSrc
                                    isDraggingFill = true
                                    latestOnFillDragActive?.invoke(true)
                                    val coords = fillHandleCoords
                                    if (coords != null && coords.isAttached) {
                                        lastFillRootPos = coords.localToRoot(startLocal)
                                        hasFillRootPos = true
                                    } else {
                                        hasFillRootPos = false
                                    }
                                    val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                                    val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                                    lastFillScrollDp = Offset(sx, sy)
                                    val startPt = Offset(
                                        (latestColOffsFill[latestFillCMin] + latestColOffsFill[(latestFillCMax + 1).coerceAtMost(latestColOffsFill.lastIndex)]) / 2f,
                                        latestRowOffsFill[(latestFillVisMaxR + 1).coerceAtMost(latestRowOffsFill.lastIndex)]
                                    )
                                    fillStartDp = startPt
                                    fillTargetGridDp = startPt
                                    lastSnappedFillKey = baseSrc.formatRef()
                                    fillPreview = baseSrc
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    // English: Measure auto-fill finger delta in root screen space to eliminate moving-handle feedback jitter
                                    val coords = fillHandleCoords
                                    val screenDeltaPx = if (coords != null && coords.isAttached) {
                                        val curRoot = coords.localToRoot(change.position)
                                        val delta = if (hasFillRootPos) curRoot - lastFillRootPos else dragAmount
                                        lastFillRootPos = curRoot
                                        hasFillRootPos = true
                                        delta
                                    } else {
                                        dragAmount
                                    }
                                    val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                                    val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                                    val nextX = fillTargetGridDp.x + (screenDeltaPx.x / density.density) + (sx - lastFillScrollDp.x)
                                    val nextY = fillTargetGridDp.y + (screenDeltaPx.y / density.density) + (sy - lastFillScrollDp.y)
                                    lastFillScrollDp = Offset(sx, sy)
                                    fillTargetGridDp = Offset(nextX, nextY)
                                    commitFillPreviewAt(nextX, nextY)
                                },
                                onDragEnd = {
                                    val tgt = fillPreview
                                    val baseSrc = dragFillSrcRange
                                    if (tgt != null && tgt != baseSrc) {
                                        onAutoFillRange(baseSrc, tgt)
                                    }
                                    isDraggingFill = false
                                    hasFillRootPos = false
                                    latestOnFillDragActive?.invoke(false)
                                    fillPreview = null
                                },
                                onDragCancel = {
                                    isDraggingFill = false
                                    hasFillRootPos = false
                                    latestOnFillDragActive?.invoke(false)
                                    fillPreview = null
                                }
                            )
                        }
                        .testTag("ws_cell_autofill_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isDraggingFill) 13.dp else 10.dp)
                            .shadow(2.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xFF2563EB))
                            .border(1.4.dp, Color.White, CircleShape)
                    )
                }
            }
        }
    }

    // Live Column / Row Resize Guide Line & Dimension Tooltip while dragging headers
    activeResizingCol?.let { (rc, rwDp) ->
        val guideX = colLeftOffsetsDp[(rc + 1).coerceIn(1, colLeftOffsetsDp.lastIndex)].dp
        Box(
            modifier = Modifier
                .offset(x = guideX)
                .width(2.dp)
                .height(rowTopOffsetsDp.lastOrNull()?.dp ?: 400.dp)
                .background(Color(0xFF2563EB).copy(alpha = 0.78f))
                .zIndex(6f)
        )
        Text(
            text = "Col ${wsColLetter(rc)} • ${rwDp.roundToInt()} dp",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .offset(x = (guideX - 42.dp).coerceAtLeast(6.dp), y = 8.dp)
                .zIndex(7f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF2563EB))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
    activeResizingRow?.let { (rr, rhDp) ->
        val visIdx = visibleRowIndexMap[rr] ?: 0
        val guideY = rowTopOffsetsDp[(visIdx + 1).coerceIn(1, rowTopOffsetsDp.lastIndex)].dp
        Box(
            modifier = Modifier
                .offset(y = guideY)
                .width(colLeftOffsetsDp.lastOrNull()?.dp ?: 400.dp)
                .height(2.dp)
                .background(Color(0xFF2563EB).copy(alpha = 0.78f))
                .zIndex(6f)
        )
        Text(
            text = "Row ${rr + 1} • ${rhDp.roundToInt()} dp",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .offset(x = 8.dp, y = (guideY - 26.dp).coerceAtLeast(4.dp))
                .zIndex(7f)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF2563EB))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun WsSheetsPageBreakOverlay(
    sheet: WsSheetData,
    pageSetup: WsPageSetup,
    breakPlan: SheetPageBreakPlan,
    numCols: Int,
    numRows: Int,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    defaultColW: Float,
    defaultRowH: Float,
    scale: Float,
    selectedRow: Int,
    selectedCol: Int,
    showQuickPageLayoutMenu: Boolean,
    onSetShowQuickPageLayoutMenu: (Boolean) -> Unit,
    onUpdatePageBreak: ((Boolean, Int, Int) -> Unit)?,
    onUpdatePrintAreaBounds: ((Int, Int, Int, Int) -> Unit)?,
    onToggleOrientation: (() -> Unit)?,
    onCyclePaperSize: (() -> Unit)?,
    onCycleMarginPreset: (() -> Unit)?,
    onToggleFitToOnePage: (() -> Unit)?,
    onSetPrintAreaToSelection: (() -> Unit)?,
    onResetPageBreaks: (() -> Unit)?,
    onOpenPageSetup: () -> Unit,
    hScroll: ScrollState? = null,
    vScroll: ScrollState? = null,
    viewportWidthDp: Float = 0f,
    viewportHeightDp: Float = 0f,
    onDragActiveChange: ((Boolean) -> Unit)? = null
) {
    if (colLeftOffsetsDp.size <= 1 || rowTopOffsetsDp.size <= 1 || visibleRows.isEmpty()) return
    val p = LocalWsPalette.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val latestOnDragActiveOuter by rememberUpdatedState(onDragActiveChange)

    val minC = breakPlan.printMinCol.coerceIn(0, numCols - 1)
    val baseMaxC = breakPlan.printMaxCol.coerceIn(minC, numCols - 1)
    val minVisR = (visibleRowIndexMap[breakPlan.printMinRow] ?: 0).coerceIn(0, visibleRows.lastIndex)
    val baseMaxVisR = (visibleRowIndexMap[breakPlan.printMaxRow] ?: visibleRows.lastIndex.coerceAtMost(11)).coerceIn(minVisR, visibleRows.lastIndex)

    var dragAxis by remember { mutableStateOf<String?>(null) }
    var dragDeltaPx by remember { mutableStateOf(Offset.Zero) }

    val dragDxDp = with(density) { dragDeltaPx.x.toDp().value }
    val dragDyDp = with(density) { dragDeltaPx.y.toDp().value }

    val previewMaxC = remember(dragAxis, dragDxDp, baseMaxC, colLeftOffsetsDp) {
        if (dragAxis == "RIGHT" || dragAxis == "CORNER") {
            val targetRight = (colLeftOffsetsDp[baseMaxC + 1] + dragDxDp).coerceAtLeast(colLeftOffsetsDp[minC + 1])
            var best = minC
            for (cc in minC until numCols) {
                val mid = (colLeftOffsetsDp[cc] + colLeftOffsetsDp[cc + 1]) / 2f
                if (targetRight >= mid) best = cc
            }
            best.coerceIn(minC, numCols - 1)
        } else baseMaxC
    }
    val previewMaxVisR = remember(dragAxis, dragDyDp, baseMaxVisR, rowTopOffsetsDp) {
        if (dragAxis == "BOTTOM" || dragAxis == "CORNER") {
            val targetBottom = (rowTopOffsetsDp[baseMaxVisR + 1] + dragDyDp).coerceAtLeast(rowTopOffsetsDp[minVisR + 1])
            var best = minVisR
            for (vi in minVisR until visibleRows.size) {
                val mid = (rowTopOffsetsDp[vi] + rowTopOffsetsDp[vi + 1]) / 2f
                if (targetBottom >= mid) best = vi
            }
            best.coerceIn(minVisR, visibleRows.lastIndex)
        } else baseMaxVisR
    }
    val previewMaxRowActual = visibleRows[previewMaxVisR]

    val boxLeftDp = colLeftOffsetsDp[minC].dp
    val liveRightDp = if (dragAxis == "RIGHT" || dragAxis == "CORNER") {
        (colLeftOffsetsDp[baseMaxC + 1] + dragDxDp).coerceAtLeast(colLeftOffsetsDp[minC + 1]).dp
    } else {
        colLeftOffsetsDp[previewMaxC + 1].dp
    }
    val boxTopDp = rowTopOffsetsDp[minVisR].dp
    val liveBottomDp = if (dragAxis == "BOTTOM" || dragAxis == "CORNER") {
        (rowTopOffsetsDp[baseMaxVisR + 1] + dragDyDp).coerceAtLeast(rowTopOffsetsDp[minVisR + 1]).dp
    } else {
        rowTopOffsetsDp[previewMaxVisR + 1].dp
    }
    val boxRightDp = liveRightDp
    val boxBottomDp = liveBottomDp
    val boxWidthDp = (boxRightDp - boxLeftDp).coerceAtLeast(48.dp)
    val boxHeightDp = (boxBottomDp - boxTopDp).coerceAtLeast(36.dp)
    val pbBlue = Color(0xFF2563EB)

    // Viewport-anchored handle positions:
    // - Internal page breaks anchor at 1/3rd of the visible screen (dotted single <-> / ↕ arrow)
    // - Outer print-area borders anchor at 2/3rd of the visible screen (thick double <=> / ⇕ arrow)
    // Guaranteeing ZERO overlap between page-break handles and print-area handles while scrolling!
    val viewLeftDp = with(density) { (hScroll?.value ?: 0).toDp().value }
    val viewTopDp = with(density) { (vScroll?.value ?: 0).toDp().value }
    val effViewW = if (viewportWidthDp > 0f) viewportWidthDp else boxWidthDp.value
    val effViewH = if (viewportHeightDp > 0f) viewportHeightDp else boxHeightDp.value
    val internalColHandleYDp = (viewTopDp + effViewH / 3f)
        .coerceIn(boxTopDp.value + 24f, (boxBottomDp.value - 24f).coerceAtLeast(boxTopDp.value + 24f)).dp
    val internalRowHandleXDp = (viewLeftDp + effViewW / 3f)
        .coerceIn(boxLeftDp.value + 24f, (boxRightDp.value - 24f).coerceAtLeast(boxLeftDp.value + 24f)).dp
    val outerRightHandleYDp = (viewTopDp + effViewH * 2f / 3f)
        .coerceIn(boxTopDp.value + 24f, (boxBottomDp.value - 24f).coerceAtLeast(boxTopDp.value + 24f)).dp
    val outerBottomHandleXDp = (viewLeftDp + effViewW * 2f / 3f)
        .coerceIn(boxLeftDp.value + 24f, (boxRightDp.value - 24f).coerceAtLeast(boxLeftDp.value + 24f)).dp

    // Track active outer drag target for smooth 2D edge auto-scrolling
    val outerTargetXDp = when (dragAxis) {
        "RIGHT", "CORNER" -> liveRightDp.value
        else -> outerBottomHandleXDp.value
    }
    val outerTargetYDp = when (dragAxis) {
        "BOTTOM", "CORNER" -> liveBottomDp.value
        else -> outerRightHandleYDp.value
    }
    var lastOuterScrollDp by remember { mutableStateOf(Offset.Zero) }
    Sheet2DEdgeAutoScrollEffect(
        active = dragAxis != null,
        targetGridXdp = outerTargetXDp,
        targetGridYdp = outerTargetYDp,
        hScroll = hScroll,
        vScroll = vScroll,
        viewportWidthDp = effViewW,
        viewportHeightDp = effViewH,
        enableX = dragAxis == "RIGHT" || dragAxis == "CORNER",
        enableY = dragAxis == "BOTTOM" || dragAxis == "CORNER",
        onScrolled = {
            val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
            val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
            val dsxPx = (sx - lastOuterScrollDp.x) * density.density
            val dsyPx = (sy - lastOuterScrollDp.y) * density.density
            lastOuterScrollDp = Offset(sx, sy)
            dragDeltaPx += Offset(
                if (dragAxis == "RIGHT" || dragAxis == "CORNER") dsxPx else 0f,
                if (dragAxis == "BOTTOM" || dragAxis == "CORNER") dsyPx else 0f
            )
        }
    )

    // 1) Page Chunk Watermarks ("Page 1", "Page 2", ...)
    breakPlan.rowChunks.forEachIndexed { rIdx, rChunk ->
        val cTopIdx = visibleRowIndexMap[rChunk.first] ?: return@forEachIndexed
        val cBotIdx = visibleRowIndexMap[rChunk.last] ?: return@forEachIndexed
        val chunkTop = rowTopOffsetsDp[cTopIdx].dp
        val chunkBot = rowTopOffsetsDp[(cBotIdx + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)].dp
        breakPlan.colChunks.forEachIndexed { cIdx, cChunk ->
            val cLeft = colLeftOffsetsDp[cChunk.first.coerceIn(0, numCols - 1)].dp
            val cRight = colLeftOffsetsDp[(cChunk.last + 1).coerceIn(1, numCols)].dp
            val pgNum = rIdx * breakPlan.colChunks.size + cIdx + 1
            Box(
                modifier = Modifier
                    .offset(x = cLeft, y = chunkTop)
                    .width((cRight - cLeft).coerceAtLeast(40.dp))
                    .height((chunkBot - chunkTop).coerceAtLeast(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Page $pgNum",
                    fontSize = (22f * scale).coerceIn(14f, 34f).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B).copy(alpha = if (p.isDark) 0.34f else 0.24f),
                    maxLines = 1
                )
            }
        }
    }

    // 2) Thick Solid Blue Outer Print Area Boundary + Dotted Internal Page Break Lines
    Canvas(
        modifier = Modifier
            .offset(x = boxLeftDp, y = boxTopDp)
            .width(boxWidthDp)
            .height(boxHeightDp)
    ) {
        val outerStrokePx = 3.2.dp.toPx()
        val innerDashFx = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        // Outer print area: bold solid blue border
        drawRect(color = pbBlue, style = Stroke(width = outerStrokePx))
        if (dragAxis == null) {
            breakPlan.colChunks.dropLast(1).forEach { cChunk ->
                val breakX = (colLeftOffsetsDp[(cChunk.last + 1).coerceIn(1, numCols)] - colLeftOffsetsDp[minC]).dp.toPx()
                val isManual = cChunk.last in breakPlan.manualColBreakAfter
                // Keep internal breaks dotted/dashed so users distinguish pages vs print area at a glance
                drawLine(
                    color = pbBlue,
                    start = Offset(breakX, 0f),
                    end = Offset(breakX, size.height),
                    strokeWidth = if (isManual) 2.2.dp.toPx() else 1.8.dp.toPx(),
                    pathEffect = innerDashFx
                )
            }
            breakPlan.rowChunks.dropLast(1).forEach { rChunk ->
                val visEnd = (visibleRowIndexMap[rChunk.last] ?: baseMaxVisR) + 1
                val breakY = (rowTopOffsetsDp[visEnd.coerceAtMost(rowTopOffsetsDp.lastIndex)] - rowTopOffsetsDp[minVisR]).dp.toPx()
                val isManual = rChunk.last in breakPlan.manualRowBreakAfter || rChunk.last in pageSetup.pageBreaks
                drawLine(
                    color = pbBlue,
                    start = Offset(0f, breakY),
                    end = Offset(size.width, breakY),
                    strokeWidth = if (isManual) 2.2.dp.toPx() else 1.8.dp.toPx(),
                    pathEffect = innerDashFx
                )
            }
        }
    }

    // 2b) Viewport-Anchored 1/3rd Screen Handles for Internal Dotted Page Breaks (with snap-to-cell live guide & 2D auto-scroll)
    if (dragAxis == null && onUpdatePageBreak != null) {
        val latestOnUpdateBreak by rememberUpdatedState(onUpdatePageBreak)
        val latestColOffsets by rememberUpdatedState(colLeftOffsetsDp)
        val latestRowOffsets by rememberUpdatedState(rowTopOffsetsDp)
        val latestVisRows by rememberUpdatedState(visibleRows)
        val latestMinC by rememberUpdatedState(minC)
        val latestMinVisR by rememberUpdatedState(minVisR)
        val latestPrintMinRow by rememberUpdatedState(breakPlan.printMinRow)

        breakPlan.colChunks.dropLast(1).forEach { cChunk ->
            val cEdge = cChunk.last
            val baseBreakXDp = colLeftOffsetsDp[(cEdge + 1).coerceIn(1, numCols)]
            val latestBaseX by rememberUpdatedState(baseBreakXDp)
            var colBreakDragDp by remember(cEdge) { mutableFloatStateOf(0f) }
            var isDraggingColBreak by remember(cEdge) { mutableStateOf(false) }
            var lastColScrollX by remember(cEdge) { mutableFloatStateOf(0f) }
            var lastSnappedCol by remember(cEdge) { mutableIntStateOf(cEdge) }

            val snappedTargetCol = remember(isDraggingColBreak, colBreakDragDp, baseBreakXDp, colLeftOffsetsDp) {
                if (!isDraggingColBreak) cEdge
                else {
                    val targetX = (baseBreakXDp + colBreakDragDp).coerceAtLeast(colLeftOffsetsDp[(minC + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)])
                    var best = minC
                    for (cc in minC until numCols) {
                        if (cc + 1 < colLeftOffsetsDp.size && targetX >= (colLeftOffsetsDp[cc] + colLeftOffsetsDp[cc + 1]) / 2f) best = cc
                    }
                    best.coerceIn(minC, numCols - 1)
                }
            }
            if (isDraggingColBreak && snappedTargetCol != lastSnappedCol) {
                lastSnappedCol = snappedTargetCol
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            val snappedColXDp = colLeftOffsetsDp[(snappedTargetCol + 1).coerceIn(1, colLeftOffsetsDp.lastIndex)].dp

            // Auto-scroll horizontally when dragging internal column break near left/right screen edges
            Sheet2DEdgeAutoScrollEffect(
                active = isDraggingColBreak,
                targetGridXdp = baseBreakXDp + colBreakDragDp,
                targetGridYdp = internalColHandleYDp.value,
                hScroll = hScroll,
                vScroll = vScroll,
                viewportWidthDp = effViewW,
                viewportHeightDp = effViewH,
                enableX = true,
                enableY = false,
                onScrolled = {
                    val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                    colBreakDragDp += (sx - lastColScrollX)
                    lastColScrollX = sx
                }
            )

            // Crisp live snapped dotted guide line while dragging
            if (isDraggingColBreak) {
                Canvas(
                    modifier = Modifier
                        .zIndex(7f)
                        .offset(x = snappedColXDp - 1.5.dp, y = boxTopDp)
                        .width(3.dp)
                        .height(boxHeightDp)
                ) {
                    drawLine(
                        color = pbBlue,
                        start = Offset(size.width / 2f, 0f),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    )
                }
                Text(
                    text = "Break after Col ${wsColLetter(snappedTargetCol)}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .zIndex(12f)
                        .offset(x = (snappedColXDp - 48.dp).coerceAtLeast(boxLeftDp + 4.dp), y = (internalColHandleYDp - 42.dp).coerceAtLeast(boxTopDp + 4.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(pbBlue)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            var colHandleCoords by remember(cEdge) { mutableStateOf<LayoutCoordinates?>(null) }
            var lastColRootPos by remember(cEdge) { mutableStateOf(Offset.Zero) }
            var hasColRootPos by remember(cEdge) { mutableStateOf(false) }
            // Screen 1/3rd floating dotted single <-> arrow handle directly on the dotted vertical break line
            Box(
                modifier = Modifier
                    .zIndex(if (isDraggingColBreak) 11f else 5f)
                    .offset(x = (if (isDraggingColBreak) snappedColXDp else baseBreakXDp.dp) - 24.dp, y = internalColHandleYDp - 24.dp)
                    .size(48.dp)
                    .onGloballyPositioned { colHandleCoords = it }
                    .pointerInput(cEdge, numCols) {
                        detectHorizontalDragGestures(
                            onDragStart = { startLocal ->
                                isDraggingColBreak = true
                                colBreakDragDp = 0f
                                val coords = colHandleCoords
                                if (coords != null && coords.isAttached) {
                                    lastColRootPos = coords.localToRoot(startLocal)
                                    hasColRootPos = true
                                } else hasColRootPos = false
                                lastColScrollX = with(density) { (hScroll?.value ?: 0).toDp().value }
                                lastSnappedCol = cEdge
                                latestOnDragActiveOuter?.invoke(true)
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                // English: Use root-space delta so handle snapping never causes horizontal feedback jitter
                                val coords = colHandleCoords
                                val screenDxPx = if (coords != null && coords.isAttached) {
                                    val curRoot = coords.localToRoot(change.position)
                                    val dx = if (hasColRootPos) curRoot.x - lastColRootPos.x else dragAmount
                                    lastColRootPos = curRoot
                                    hasColRootPos = true
                                    dx
                                } else dragAmount
                                val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                                colBreakDragDp += (screenDxPx / density.density) + (sx - lastColScrollX)
                                lastColScrollX = sx
                            },
                            onDragEnd = {
                                val offsets = latestColOffsets
                                val minColIdx = latestMinC
                                val dropDp = latestBaseX + colBreakDragDp
                                var best = minColIdx
                                for (cc in minColIdx until numCols) {
                                    if (cc + 1 < offsets.size && dropDp >= (offsets[cc] + offsets[cc + 1]) / 2f) best = cc
                                }
                                val target = best.coerceIn(minColIdx, numCols - 1)
                                if (target != cEdge) latestOnUpdateBreak?.invoke(false, cEdge, target)
                                isDraggingColBreak = false
                                colBreakDragDp = 0f
                                latestOnDragActiveOuter?.invoke(false)
                            },
                            onDragCancel = {
                                isDraggingColBreak = false
                                colBreakDragDp = 0f
                                latestOnDragActiveOuter?.invoke(false)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 30.dp, height = 22.dp)
                        .shadow(2.dp, RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = if (isDraggingColBreak) 1f else 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.width(30.dp).height(22.dp)) {
                        drawRoundRect(
                            color = pbBlue,
                            style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f), 0f)),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(11.dp.toPx())
                        )
                        val cy = size.height / 2f
                        val x0 = 6.dp.toPx()
                        val x1 = size.width - 6.dp.toPx()
                        val head = 3.6.dp.toPx()
                        // Dotted single <-> arrow shaft + crisp arrowheads
                        drawLine(pbBlue, Offset(x0, cy), Offset(x1, cy), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 2.5f), 0f))
                        drawLine(pbBlue, Offset(x0 + head, cy - head * 0.85f), Offset(x0, cy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(x0 + head, cy + head * 0.85f), Offset(x0, cy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(x1 - head, cy - head * 0.85f), Offset(x1, cy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(x1 - head, cy + head * 0.85f), Offset(x1, cy), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }

        breakPlan.rowChunks.dropLast(1).forEach { rChunk ->
            val rEdge = rChunk.last
            val visEnd = (visibleRowIndexMap[rEdge] ?: baseMaxVisR) + 1
            val baseBreakYDp = rowTopOffsetsDp[visEnd.coerceAtMost(rowTopOffsetsDp.lastIndex)]
            val latestBaseY by rememberUpdatedState(baseBreakYDp)
            var rowBreakDragDp by remember(rEdge) { mutableFloatStateOf(0f) }
            var isDraggingRowBreak by remember(rEdge) { mutableStateOf(false) }
            var lastRowScrollY by remember(rEdge) { mutableFloatStateOf(0f) }
            var lastSnappedRow by remember(rEdge) { mutableIntStateOf(rEdge) }

            val snappedTargetVis = remember(isDraggingRowBreak, rowBreakDragDp, baseBreakYDp, rowTopOffsetsDp, visibleRows) {
                if (!isDraggingRowBreak) (visibleRowIndexMap[rEdge] ?: minVisR)
                else {
                    val targetY = (baseBreakYDp + rowBreakDragDp).coerceAtLeast(rowTopOffsetsDp[(minVisR + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)])
                    var bestVis = minVisR
                    for (vi in minVisR until visibleRows.size) {
                        if (vi + 1 < rowTopOffsetsDp.size && targetY >= (rowTopOffsetsDp[vi] + rowTopOffsetsDp[vi + 1]) / 2f) bestVis = vi
                    }
                    bestVis.coerceIn(minVisR, visibleRows.lastIndex)
                }
            }
            val snappedTargetRow = visibleRows[snappedTargetVis.coerceIn(0, visibleRows.lastIndex)]
            if (isDraggingRowBreak && snappedTargetRow != lastSnappedRow) {
                lastSnappedRow = snappedTargetRow
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            val snappedRowYDp = rowTopOffsetsDp[(snappedTargetVis + 1).coerceIn(1, rowTopOffsetsDp.lastIndex)].dp

            // Auto-scroll vertically when dragging internal row break near top/bottom screen edges
            Sheet2DEdgeAutoScrollEffect(
                active = isDraggingRowBreak,
                targetGridXdp = internalRowHandleXDp.value,
                targetGridYdp = baseBreakYDp + rowBreakDragDp,
                hScroll = hScroll,
                vScroll = vScroll,
                viewportWidthDp = effViewW,
                viewportHeightDp = effViewH,
                enableX = false,
                enableY = true,
                onScrolled = {
                    val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                    rowBreakDragDp += (sy - lastRowScrollY)
                    lastRowScrollY = sy
                }
            )

            if (isDraggingRowBreak) {
                Canvas(
                    modifier = Modifier
                        .zIndex(7f)
                        .offset(x = boxLeftDp, y = snappedRowYDp - 1.5.dp)
                        .width(boxWidthDp)
                        .height(3.dp)
                ) {
                    drawLine(
                        color = pbBlue,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 2.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
                    )
                }
                Text(
                    text = "Break after Row ${snappedTargetRow + 1}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier
                        .zIndex(12f)
                        .offset(x = (internalRowHandleXDp + 20.dp).coerceAtMost((boxRightDp - 115.dp).coerceAtLeast(boxLeftDp + 4.dp)), y = (snappedRowYDp - 24.dp).coerceAtLeast(boxTopDp + 4.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(pbBlue)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            var rowHandleCoords by remember(rEdge) { mutableStateOf<LayoutCoordinates?>(null) }
            var lastRowRootPos by remember(rEdge) { mutableStateOf(Offset.Zero) }
            var hasRowRootPos by remember(rEdge) { mutableStateOf(false) }
            // Screen 1/3rd floating dotted single ↕ arrow handle directly on the dotted horizontal break line
            Box(
                modifier = Modifier
                    .zIndex(if (isDraggingRowBreak) 11f else 5f)
                    .offset(x = internalRowHandleXDp - 24.dp, y = (if (isDraggingRowBreak) snappedRowYDp else baseBreakYDp.dp) - 24.dp)
                    .size(48.dp)
                    .onGloballyPositioned { rowHandleCoords = it }
                    .pointerInput(rEdge, numRows) {
                        detectVerticalDragGestures(
                            onDragStart = { startLocal ->
                                isDraggingRowBreak = true
                                rowBreakDragDp = 0f
                                val coords = rowHandleCoords
                                if (coords != null && coords.isAttached) {
                                    lastRowRootPos = coords.localToRoot(startLocal)
                                    hasRowRootPos = true
                                } else hasRowRootPos = false
                                lastRowScrollY = with(density) { (vScroll?.value ?: 0).toDp().value }
                                lastSnappedRow = rEdge
                                latestOnDragActiveOuter?.invoke(true)
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                // English: Use root-space delta so handle snapping never causes vertical feedback jitter
                                val coords = rowHandleCoords
                                val screenDyPx = if (coords != null && coords.isAttached) {
                                    val curRoot = coords.localToRoot(change.position)
                                    val dy = if (hasRowRootPos) curRoot.y - lastRowRootPos.y else dragAmount
                                    lastRowRootPos = curRoot
                                    hasRowRootPos = true
                                    dy
                                } else dragAmount
                                val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                                rowBreakDragDp += (screenDyPx / density.density) + (sy - lastRowScrollY)
                                lastRowScrollY = sy
                            },
                            onDragEnd = {
                                val offsets = latestRowOffsets
                                val vRows = latestVisRows
                                val minV = latestMinVisR.coerceIn(0, (vRows.size - 1).coerceAtLeast(0))
                                val dropDp = latestBaseY + rowBreakDragDp
                                var bestVis = minV
                                for (vi in minV until vRows.size) {
                                    if (vi + 1 < offsets.size && dropDp >= (offsets[vi] + offsets[vi + 1]) / 2f) bestVis = vi
                                }
                                val target = vRows[bestVis.coerceIn(minV, vRows.lastIndex)]
                                    .coerceIn(latestPrintMinRow, (numRows - 1).coerceAtLeast(0))
                                if (target != rEdge) latestOnUpdateBreak?.invoke(true, rEdge, target)
                                isDraggingRowBreak = false
                                rowBreakDragDp = 0f
                                latestOnDragActiveOuter?.invoke(false)
                            },
                            onDragCancel = {
                                isDraggingRowBreak = false
                                rowBreakDragDp = 0f
                                latestOnDragActiveOuter?.invoke(false)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 22.dp, height = 30.dp)
                        .shadow(2.dp, RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = if (isDraggingRowBreak) 1f else 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.width(22.dp).height(30.dp)) {
                        drawRoundRect(
                            color = pbBlue,
                            style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 3f), 0f)),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(11.dp.toPx())
                        )
                        val cx = size.width / 2f
                        val y0 = 6.dp.toPx()
                        val y1 = size.height - 6.dp.toPx()
                        val head = 3.6.dp.toPx()
                        drawLine(pbBlue, Offset(cx, y0), Offset(cx, y1), strokeWidth = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 2.5f), 0f))
                        drawLine(pbBlue, Offset(cx - head * 0.85f, y0 + head), Offset(cx, y0), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(cx + head * 0.85f, y0 + head), Offset(cx, y0), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(cx - head * 0.85f, y1 - head), Offset(cx, y1), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        drawLine(pbBlue, Offset(cx + head * 0.85f, y1 - head), Offset(cx, y1), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }
    }

    // Shared latest state holders so outer print-area drag handles never commit stale bounds
    val latestOnUpdatePrintArea by rememberUpdatedState(onUpdatePrintAreaBounds)
    val latestColOffsOuter by rememberUpdatedState(colLeftOffsetsDp)
    val latestRowOffsOuter by rememberUpdatedState(rowTopOffsetsDp)
    val latestVisRowsOuter by rememberUpdatedState(visibleRows)
    val latestMinCOuter by rememberUpdatedState(minC)
    val latestBaseMaxCOuter by rememberUpdatedState(baseMaxC)
    val latestMinVisROuter by rememberUpdatedState(minVisR)
    val latestBaseMaxVisROuter by rememberUpdatedState(baseMaxVisR)
    val latestPrintMinRowOuter by rememberUpdatedState(breakPlan.printMinRow)

    // 3) Outer Right Edge Handle — Viewport-anchored at 2/3rd height with THICK DOUBLE <=> arrow (zero overlap with 1/3rd page handles)
    var outerRightCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lastOuterRightRootPos by remember { mutableStateOf(Offset.Zero) }
    var hasOuterRightRootPos by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .zIndex(if (dragAxis == "RIGHT") 11f else 6f)
            .offset(x = boxRightDp - 24.dp, y = outerRightHandleYDp - 24.dp)
            .size(48.dp)
            .onGloballyPositioned { outerRightCoords = it }
            .pointerInput(numCols) {
                detectHorizontalDragGestures(
                    onDragStart = { startLocal ->
                        dragAxis = "RIGHT"
                        dragDeltaPx = Offset.Zero
                        val coords = outerRightCoords
                        if (coords != null && coords.isAttached) {
                            lastOuterRightRootPos = coords.localToRoot(startLocal)
                            hasOuterRightRootPos = true
                        } else hasOuterRightRootPos = false
                        lastOuterScrollDp = Offset(
                            with(density) { (hScroll?.value ?: 0).toDp().value },
                            with(density) { (vScroll?.value ?: 0).toDp().value }
                        )
                        latestOnDragActiveOuter?.invoke(true)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val coords = outerRightCoords
                        val screenDxPx = if (coords != null && coords.isAttached) {
                            val curRoot = coords.localToRoot(change.position)
                            val dx = if (hasOuterRightRootPos) curRoot.x - lastOuterRightRootPos.x else dragAmount
                            lastOuterRightRootPos = curRoot
                            hasOuterRightRootPos = true
                            dx
                        } else dragAmount
                        val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                        val dsxPx = (sx - lastOuterScrollDp.x) * density.density
                        lastOuterScrollDp = lastOuterScrollDp.copy(x = sx)
                        dragDeltaPx += Offset(screenDxPx + dsxPx, 0f)
                    },
                    onDragEnd = {
                        val cOffs = latestColOffsOuter
                        val minColIdx = latestMinCOuter
                        val maxColIdx = latestBaseMaxCOuter
                        val dropRight = (cOffs[(maxColIdx + 1).coerceAtMost(cOffs.lastIndex)] + dragDeltaPx.x / density.density)
                            .coerceAtLeast(cOffs[(minColIdx + 1).coerceAtMost(cOffs.lastIndex)])
                        var bestC = minColIdx
                        for (cc in minColIdx until numCols) {
                            if (cc + 1 < cOffs.size && dropRight >= (cOffs[cc] + cOffs[cc + 1]) / 2f) bestC = cc
                        }
                        val vRows = latestVisRowsOuter
                        val curMaxRow = vRows.getOrElse(latestBaseMaxVisROuter.coerceIn(0, vRows.lastIndex)) { latestPrintMinRowOuter }
                        latestOnUpdatePrintArea?.invoke(latestPrintMinRowOuter, curMaxRow, minColIdx, bestC.coerceIn(minColIdx, numCols - 1))
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    },
                    onDragCancel = {
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 24.dp)
                .shadow(3.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(pbBlue)
                .border(1.5.dp, Color.White, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.width(20.dp).height(14.dp)) {
                val cy = size.height / 2f
                val x0 = 1.5f
                val x1 = size.width - 1.5f
                val head = 4.2f
                val rail = 2.0f
                // Thick double-rail <=> arrow clearly distinguishing outer print area from dotted single <-> breaks
                drawLine(Color.White, Offset(x0 + 2.5f, cy - rail), Offset(x1 - 2.5f, cy - rail), strokeWidth = 1.7f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(x0 + 2.5f, cy + rail), Offset(x1 - 2.5f, cy + rail), strokeWidth = 1.7f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(x0 + head, cy - head), Offset(x0, cy), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(x0 + head, cy + head), Offset(x0, cy), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(x1 - head, cy - head), Offset(x1, cy), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(x1 - head, cy + head), Offset(x1, cy), strokeWidth = 1.9f, cap = StrokeCap.Round)
            }
        }
    }

    // 4) Outer Bottom Edge Handle — Viewport-anchored at 2/3rd width with THICK DOUBLE ⇕ arrow (zero overlap with 1/3rd page handles)
    var outerBottomCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lastOuterBottomRootPos by remember { mutableStateOf(Offset.Zero) }
    var hasOuterBottomRootPos by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .zIndex(if (dragAxis == "BOTTOM") 11f else 6f)
            .offset(x = outerBottomHandleXDp - 24.dp, y = boxBottomDp - 24.dp)
            .size(48.dp)
            .onGloballyPositioned { outerBottomCoords = it }
            .pointerInput(numRows) {
                detectVerticalDragGestures(
                    onDragStart = { startLocal ->
                        dragAxis = "BOTTOM"
                        dragDeltaPx = Offset.Zero
                        val coords = outerBottomCoords
                        if (coords != null && coords.isAttached) {
                            lastOuterBottomRootPos = coords.localToRoot(startLocal)
                            hasOuterBottomRootPos = true
                        } else hasOuterBottomRootPos = false
                        lastOuterScrollDp = Offset(
                            with(density) { (hScroll?.value ?: 0).toDp().value },
                            with(density) { (vScroll?.value ?: 0).toDp().value }
                        )
                        latestOnDragActiveOuter?.invoke(true)
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val coords = outerBottomCoords
                        val screenDyPx = if (coords != null && coords.isAttached) {
                            val curRoot = coords.localToRoot(change.position)
                            val dy = if (hasOuterBottomRootPos) curRoot.y - lastOuterBottomRootPos.y else dragAmount
                            lastOuterBottomRootPos = curRoot
                            hasOuterBottomRootPos = true
                            dy
                        } else dragAmount
                        val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                        val dsyPx = (sy - lastOuterScrollDp.y) * density.density
                        lastOuterScrollDp = lastOuterScrollDp.copy(y = sy)
                        dragDeltaPx += Offset(0f, screenDyPx + dsyPx)
                    },
                    onDragEnd = {
                        val rOffs = latestRowOffsOuter
                        val vRows = latestVisRowsOuter
                        val minV = latestMinVisROuter.coerceIn(0, (vRows.size - 1).coerceAtLeast(0))
                        val baseMaxV = latestBaseMaxVisROuter.coerceIn(minV, (vRows.size - 1).coerceAtLeast(minV))
                        val dropBottom = (rOffs[(baseMaxV + 1).coerceAtMost(rOffs.lastIndex)] + dragDeltaPx.y / density.density)
                            .coerceAtLeast(rOffs[(minV + 1).coerceAtMost(rOffs.lastIndex)])
                        var bestV = minV
                        for (vi in minV until vRows.size) {
                            if (vi + 1 < rOffs.size && dropBottom >= (rOffs[vi] + rOffs[vi + 1]) / 2f) bestV = vi
                        }
                        val targetMaxRow = vRows.getOrElse(bestV.coerceIn(minV, vRows.lastIndex)) { latestPrintMinRowOuter }
                        latestOnUpdatePrintArea?.invoke(latestPrintMinRowOuter, targetMaxRow, latestMinCOuter, latestBaseMaxCOuter)
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    },
                    onDragCancel = {
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 24.dp, height = 30.dp)
                .shadow(3.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(pbBlue)
                .border(1.5.dp, Color.White, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.width(14.dp).height(20.dp)) {
                val cx = size.width / 2f
                val y0 = 1.5f
                val y1 = size.height - 1.5f
                val head = 4.2f
                val rail = 2.0f
                drawLine(Color.White, Offset(cx - rail, y0 + 2.5f), Offset(cx - rail, y1 - 2.5f), strokeWidth = 1.7f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx + rail, y0 + 2.5f), Offset(cx + rail, y1 - 2.5f), strokeWidth = 1.7f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx - head, y0 + head), Offset(cx, y0), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx + head, y0 + head), Offset(cx, y0), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx - head, y1 - head), Offset(cx, y1), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(cx + head, y1 - head), Offset(cx, y1), strokeWidth = 1.9f, cap = StrokeCap.Round)
            }
        }
    }

    // 5) Bottom-Right Corner Circular Handle with Diagonal Resize Arrow (2D edge auto-scroll enabled)
    var outerCornerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var lastOuterCornerRootPos by remember { mutableStateOf(Offset.Zero) }
    var hasOuterCornerRootPos by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .zIndex(if (dragAxis == "CORNER") 11f else 7f)
            .offset(x = boxRightDp - 24.dp, y = boxBottomDp - 24.dp)
            .size(48.dp)
            .onGloballyPositioned { outerCornerCoords = it }
            .pointerInput(numCols, numRows) {
                detectDragGestures(
                    onDragStart = { startLocal ->
                        dragAxis = "CORNER"
                        dragDeltaPx = Offset.Zero
                        val coords = outerCornerCoords
                        if (coords != null && coords.isAttached) {
                            lastOuterCornerRootPos = coords.localToRoot(startLocal)
                            hasOuterCornerRootPos = true
                        } else hasOuterCornerRootPos = false
                        lastOuterScrollDp = Offset(
                            with(density) { (hScroll?.value ?: 0).toDp().value },
                            with(density) { (vScroll?.value ?: 0).toDp().value }
                        )
                        latestOnDragActiveOuter?.invoke(true)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val coords = outerCornerCoords
                        val screenDeltaPx = if (coords != null && coords.isAttached) {
                            val curRoot = coords.localToRoot(change.position)
                            val delta = if (hasOuterCornerRootPos) curRoot - lastOuterCornerRootPos else dragAmount
                            lastOuterCornerRootPos = curRoot
                            hasOuterCornerRootPos = true
                            delta
                        } else dragAmount
                        val sx = with(density) { (hScroll?.value ?: 0).toDp().value }
                        val sy = with(density) { (vScroll?.value ?: 0).toDp().value }
                        val dsxPx = (sx - lastOuterScrollDp.x) * density.density
                        val dsyPx = (sy - lastOuterScrollDp.y) * density.density
                        lastOuterScrollDp = Offset(sx, sy)
                        dragDeltaPx += Offset(screenDeltaPx.x + dsxPx, screenDeltaPx.y + dsyPx)
                    },
                    onDragEnd = {
                        val cOffs = latestColOffsOuter
                        val rOffs = latestRowOffsOuter
                        val vRows = latestVisRowsOuter
                        val minColIdx = latestMinCOuter
                        val maxColIdx = latestBaseMaxCOuter
                        val dropRight = (cOffs[(maxColIdx + 1).coerceAtMost(cOffs.lastIndex)] + dragDeltaPx.x / density.density)
                            .coerceAtLeast(cOffs[(minColIdx + 1).coerceAtMost(cOffs.lastIndex)])
                        var bestC = minColIdx
                        for (cc in minColIdx until numCols) {
                            if (cc + 1 < cOffs.size && dropRight >= (cOffs[cc] + cOffs[cc + 1]) / 2f) bestC = cc
                        }
                        val minV = latestMinVisROuter.coerceIn(0, (vRows.size - 1).coerceAtLeast(0))
                        val baseMaxV = latestBaseMaxVisROuter.coerceIn(minV, (vRows.size - 1).coerceAtLeast(minV))
                        val dropBottom = (rOffs[(baseMaxV + 1).coerceAtMost(rOffs.lastIndex)] + dragDeltaPx.y / density.density)
                            .coerceAtLeast(rOffs[(minV + 1).coerceAtMost(rOffs.lastIndex)])
                        var bestV = minV
                        for (vi in minV until vRows.size) {
                            if (vi + 1 < rOffs.size && dropBottom >= (rOffs[vi] + rOffs[vi + 1]) / 2f) bestV = vi
                        }
                        val targetMaxRow = vRows.getOrElse(bestV.coerceIn(minV, vRows.lastIndex)) { latestPrintMinRowOuter }
                        latestOnUpdatePrintArea?.invoke(latestPrintMinRowOuter, targetMaxRow, minColIdx, bestC.coerceIn(minColIdx, numCols - 1))
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    },
                    onDragCancel = {
                        dragAxis = null
                        dragDeltaPx = Offset.Zero
                        latestOnDragActiveOuter?.invoke(false)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(pbBlue)
                .border(1.8.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(14.dp)) {
                val pad = 2.0f
                val end = size.width - 2.0f
                val head = 4.2f
                drawLine(Color.White, Offset(pad, pad), Offset(end, end), strokeWidth = 2.0f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(pad, pad), Offset(pad + head, pad), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(pad, pad), Offset(pad, pad + head), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(end, end), Offset(end - head, end), strokeWidth = 1.9f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(end, end), Offset(end, end - head), strokeWidth = 1.9f, cap = StrokeCap.Round)
            }
        }
    }

    // Live Range Pill while dragging outer Print Area handles
    if (dragAxis != null) {
        Text(
            text = "Print Area → ${wsColLetter(minC)}${breakPlan.printMinRow + 1}:${wsColLetter(previewMaxC)}${previewMaxRowActual + 1}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier
                .zIndex(12f)
                .offset(x = (boxRightDp - 122.dp).coerceAtLeast(boxLeftDp + 4.dp), y = (boxBottomDp - 40.dp).coerceAtLeast(boxTopDp + 4.dp))
                .clip(RoundedCornerShape(6.dp))
                .background(pbBlue)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// Centered viewport-edge capsule drag handles for Row & Column multi-selection ranges (hidden while context menus are open)
@Composable
internal fun WsHeaderRangeEdgeHandlesOverlay(
    effectiveRowRange: IntRange?,
    effectiveColRange: IntRange?,
    visibleRows: List<Int>,
    visibleRowIndexMap: Map<Int, Int>,
    numRows: Int,
    numCols: Int,
    colLeftOffsetsDp: FloatArray,
    rowTopOffsetsDp: FloatArray,
    rowHeaderWidthDp: Dp,
    scrollLeftDp: Float,
    scrollTopDp: Float,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    isContextMenuOpen: Boolean,
    onSelectRowRange: ((IntRange) -> Unit)?,
    onSelectColRange: ((IntRange) -> Unit)?
) {
    if (isContextMenuOpen) return
    val density = LocalDensity.current
    val blueHandle = Color(0xFF2563EB)

    // Centered horizontal Top/Bottom pure vector arrows for active row selection
    if (effectiveRowRange != null && onSelectRowRange != null && visibleRows.isNotEmpty() && rowTopOffsetsDp.size > 1) {
        val startVisIdx = (visibleRowIndexMap[effectiveRowRange.first] ?: 0).coerceIn(0, visibleRows.lastIndex)
        val endVisIdx = (visibleRowIndexMap[effectiveRowRange.last] ?: startVisIdx).coerceIn(startVisIdx, visibleRows.lastIndex)
        val topRelY = (rowTopOffsetsDp[startVisIdx] - scrollTopDp).coerceIn(8f, (viewportHeightDp - 12f).coerceAtLeast(8f))
        val botRelY = (rowTopOffsetsDp[(endVisIdx + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)] - scrollTopDp)
            .coerceIn(12f, (viewportHeightDp - 6f).coerceAtLeast(12f))
        val centerRelX = rowHeaderWidthDp.value + viewportWidthDp / 2f
        val latestTopAnchor by rememberUpdatedState(effectiveRowRange.first)
        val latestBotAnchor by rememberUpdatedState(effectiveRowRange.last)

        val rowEdges = remember(effectiveRowRange.first) {
            if (effectiveRowRange.first > 0) listOf(true, false) else listOf(false)
        }
        rowEdges.forEach { isTopEdge ->
            val edgeY = if (isTopEdge) topRelY else botRelY
            var dragDeltaPx by remember(isTopEdge) { mutableFloatStateOf(0f) }
            var startDocYDp by remember(isTopEdge) { mutableFloatStateOf(0f) }
            var handleCoords by remember(isTopEdge) { mutableStateOf<LayoutCoordinates?>(null) }
            var lastRootY by remember(isTopEdge) { mutableFloatStateOf(0f) }
            var hasRootY by remember(isTopEdge) { mutableStateOf(false) }
            var lastCommittedRow by remember(isTopEdge) { mutableIntStateOf(-1) }
            Box(
                modifier = Modifier
                    .zIndex(7f)
                    .offset(x = (centerRelX - 24f).dp, y = (edgeY - 24f).coerceAtLeast(0f).dp)
                    .size(48.dp)
                    .onGloballyPositioned { handleCoords = it }
                    .pointerInput(isTopEdge, visibleRows, rowTopOffsetsDp) {
                        detectVerticalDragGestures(
                            onDragStart = { startLocal ->
                                dragDeltaPx = 0f
                                lastCommittedRow = -1
                                val idx = if (isTopEdge) startVisIdx else (endVisIdx + 1).coerceAtMost(rowTopOffsetsDp.lastIndex)
                                startDocYDp = rowTopOffsetsDp[idx]
                                // English: Anchor drag delta in root screen coordinates so moving the Box never feeds back opposite dragAmount.
                                val coords = handleCoords
                                if (coords != null && coords.isAttached) {
                                    lastRootY = coords.localToRoot(startLocal).y
                                    hasRootY = true
                                } else {
                                    hasRootY = false
                                }
                            },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val coords = handleCoords
                                val screenDeltaY = if (coords != null && coords.isAttached) {
                                    val curRootY = coords.localToRoot(change.position).y
                                    val d = if (hasRootY) curRootY - lastRootY else dragAmount
                                    lastRootY = curRootY
                                    hasRootY = true
                                    d
                                } else dragAmount
                                dragDeltaPx += screenDeltaY
                                val targetYDp = startDocYDp + with(density) { dragDeltaPx.toDp().value }
                                var bestVis = 0
                                for (vi in visibleRows.indices) {
                                    val mid = (rowTopOffsetsDp[vi] + rowTopOffsetsDp[vi + 1]) / 2f
                                    if (targetYDp >= mid) bestVis = vi
                                }
                                val targetRow = visibleRows[bestVis].coerceIn(0, (numRows - 1).coerceAtLeast(0))
                                if (targetRow != lastCommittedRow) {
                                    lastCommittedRow = targetRow
                                    val anchor = if (isTopEdge) latestBotAnchor else latestTopAnchor
                                    onSelectRowRange(minOf(anchor, targetRow)..maxOf(anchor, targetRow))
                                }
                            }
                        )
                    }
                    .testTag(if (isTopEdge) "ws_row_top_edge_handle" else "ws_row_bot_edge_handle"),
                contentAlignment = Alignment.Center
            ) {
                val arrowHalo = Color.White.copy(alpha = 0.92f)
                Canvas(modifier = Modifier.width(14.dp).height(14.dp)) {
                    val cx = size.width / 2f
                    val y0 = 1.5f
                    val y1 = size.height - 1.5f
                    val head = 3.6f
                    drawLine(arrowHalo, Offset(cx, y0), Offset(cx, y1), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(cx - head, y0 + head), Offset(cx, y0), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(cx + head, y0 + head), Offset(cx, y0), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(cx - head, y1 - head), Offset(cx, y1), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(cx + head, y1 - head), Offset(cx, y1), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(cx, y0), Offset(cx, y1), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(cx - head, y0 + head), Offset(cx, y0), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(cx + head, y0 + head), Offset(cx, y0), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(cx - head, y1 - head), Offset(cx, y1), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(cx + head, y1 - head), Offset(cx, y1), strokeWidth = 2.1f, cap = StrokeCap.Round)
                }
            }
        }
    }

    // Centered vertical Left/Right pure vector arrows for active column selection
    if (effectiveColRange != null && onSelectColRange != null && colLeftOffsetsDp.size > 1) {
        val cFirst = effectiveColRange.first.coerceIn(0, (numCols - 1).coerceAtLeast(0))
        val cLast = effectiveColRange.last.coerceIn(cFirst, (numCols - 1).coerceAtLeast(0))
        val leftDocX = colLeftOffsetsDp[cFirst]
        val rightDocX = colLeftOffsetsDp[(cLast + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)]
        val leftRelX = rowHeaderWidthDp.value + (leftDocX - scrollLeftDp).coerceIn(8f, (viewportWidthDp - 12f).coerceAtLeast(8f))
        val rightRelX = rowHeaderWidthDp.value + (rightDocX - scrollLeftDp).coerceIn(12f, (viewportWidthDp - 6f).coerceAtLeast(12f))
        val centerRelY = viewportHeightDp / 2f
        val latestLeftAnchor by rememberUpdatedState(cFirst)
        val latestRightAnchor by rememberUpdatedState(cLast)

        val colEdges = remember(cFirst) {
            if (cFirst > 0) listOf(true, false) else listOf(false)
        }
        colEdges.forEach { isLeftEdge ->
            val edgeX = if (isLeftEdge) leftRelX else rightRelX
            var dragDeltaPx by remember(isLeftEdge) { mutableFloatStateOf(0f) }
            var startDocXDp by remember(isLeftEdge) { mutableFloatStateOf(0f) }
            var handleCoords by remember(isLeftEdge) { mutableStateOf<LayoutCoordinates?>(null) }
            var lastRootX by remember(isLeftEdge) { mutableFloatStateOf(0f) }
            var hasRootX by remember(isLeftEdge) { mutableStateOf(false) }
            var lastCommittedCol by remember(isLeftEdge) { mutableIntStateOf(-1) }
            Box(
                modifier = Modifier
                    .zIndex(7f)
                    .offset(x = (edgeX - 24f).coerceAtLeast(0f).dp, y = (centerRelY - 24f).coerceAtLeast(0f).dp)
                    .size(48.dp)
                    .onGloballyPositioned { handleCoords = it }
                    .pointerInput(isLeftEdge, numCols, colLeftOffsetsDp) {
                        detectHorizontalDragGestures(
                            onDragStart = { startLocal ->
                                dragDeltaPx = 0f
                                lastCommittedCol = -1
                                val idx = if (isLeftEdge) cFirst else (cLast + 1).coerceAtMost(colLeftOffsetsDp.lastIndex)
                                startDocXDp = colLeftOffsetsDp[idx]
                                // English: Anchor drag delta in root screen coordinates so moving the Box never feeds back opposite dragAmount.
                                val coords = handleCoords
                                if (coords != null && coords.isAttached) {
                                    lastRootX = coords.localToRoot(startLocal).x
                                    hasRootX = true
                                } else {
                                    hasRootX = false
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                val coords = handleCoords
                                val screenDeltaX = if (coords != null && coords.isAttached) {
                                    val curRootX = coords.localToRoot(change.position).x
                                    val d = if (hasRootX) curRootX - lastRootX else dragAmount
                                    lastRootX = curRootX
                                    hasRootX = true
                                    d
                                } else dragAmount
                                dragDeltaPx += screenDeltaX
                                val targetXDp = startDocXDp + with(density) { dragDeltaPx.toDp().value }
                                var bestCol = 0
                                for (cc in 0 until numCols) {
                                    if (cc + 1 < colLeftOffsetsDp.size && colLeftOffsetsDp[cc + 1] > colLeftOffsetsDp[cc]) {
                                        val mid = (colLeftOffsetsDp[cc] + colLeftOffsetsDp[cc + 1]) / 2f
                                        if (targetXDp >= mid) bestCol = cc
                                    }
                                }
                                val targetC = bestCol.coerceIn(0, (numCols - 1).coerceAtLeast(0))
                                if (targetC != lastCommittedCol) {
                                    lastCommittedCol = targetC
                                    val anchor = if (isLeftEdge) latestRightAnchor else latestLeftAnchor
                                    onSelectColRange(minOf(anchor, targetC)..maxOf(anchor, targetC))
                                }
                            }
                        )
                    }
                    .testTag(if (isLeftEdge) "ws_col_left_edge_handle" else "ws_col_right_edge_handle"),
                contentAlignment = Alignment.Center
            ) {
                val arrowHalo = Color.White.copy(alpha = 0.92f)
                Canvas(modifier = Modifier.width(14.dp).height(14.dp)) {
                    val cy = size.height / 2f
                    val x0 = 1.5f
                    val x1 = size.width - 1.5f
                    val head = 3.6f
                    drawLine(arrowHalo, Offset(x0, cy), Offset(x1, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(x0 + head, cy - head), Offset(x0, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(x0 + head, cy + head), Offset(x0, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(x1 - head, cy - head), Offset(x1, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(arrowHalo, Offset(x1 - head, cy + head), Offset(x1, cy), strokeWidth = 4.2f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(x0, cy), Offset(x1, cy), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(x0 + head, cy - head), Offset(x0, cy), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(x0 + head, cy + head), Offset(x0, cy), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(x1 - head, cy - head), Offset(x1, cy), strokeWidth = 2.1f, cap = StrokeCap.Round)
                    drawLine(blueHandle, Offset(x1 - head, cy + head), Offset(x1, cy), strokeWidth = 2.1f, cap = StrokeCap.Round)
                }
            }
        }
    }
}
