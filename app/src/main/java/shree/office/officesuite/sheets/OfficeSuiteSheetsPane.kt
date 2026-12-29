package shree.office.officesuite

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import shree.office.engine.FormulaEngine
import shree.office.model.RibbonDockPosition
import shree.office.model.SheetWorkbook
import shree.office.model.SuiteRibbonConfig
import shree.office.engine.PrintEngine
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import kotlin.math.roundToInt


@Composable
internal fun WsSheetsWorkspacePane(
    bridge: WsSheetsHostBridge,
    modifier: Modifier = Modifier
) {
    val baseDensity = LocalDensity.current
    val sheetsRibbonScale = (bridge.zoomPercent / 100f).coerceIn(0.76f, 1.28f)
    val scaledSheetsDensity = remember(baseDensity, sheetsRibbonScale) {
        Density(baseDensity.density * sheetsRibbonScale, baseDensity.fontScale)
    }
    val isBottomDocked = bridge.ribbonDockPosition == RibbonDockPosition.BOTTOM

    Column(
        modifier = modifier.onPreviewKeyEvent { ev ->
            if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val editingText = bridge.isInlineEditing || bridge.isFormulaBarFocused
            val ch = wsKeyToShortcutChar(ev.key)

            when (ev.key) {
                Key.Escape -> {
                    bridge.onPerformEscKey()
                    true
                }
                Key.Tab -> {
                    if (ev.isShiftPressed) bridge.performShiftTabKey()
                    else bridge.performTabKey()
                    true
                }
                else -> when {
                    ev.isCtrlPressed && ch != null -> {
                        bridge.executeCtrlShortcut(ch)
                    }
                    ev.isAltPressed && !ev.isCtrlPressed && ch != null -> {
                        bridge.executeAltKeyTip(ch)
                    }
                    bridge.stickyAlt && ch != null -> {
                        val ok = bridge.executeAltKeyTip(ch)
                        if (!ok) {
                            bridge.stickyAlt = false
                            bridge.altKeyTipTab = null
                        }
                        ok
                    }
                    !editingText -> when (ev.key) {
                        Key.DirectionUp -> { bridge.moveSelectionByArrow(-1, 0, ev.isShiftPressed); true }
                        Key.DirectionDown -> { bridge.moveSelectionByArrow(1, 0, ev.isShiftPressed); true }
                        Key.DirectionLeft -> { bridge.moveSelectionByArrow(0, -1, ev.isShiftPressed); true }
                        Key.DirectionRight -> { bridge.moveSelectionByArrow(0, 1, ev.isShiftPressed); true }
                        Key.Enter, Key.NumPadEnter -> { bridge.onPerformEnterKey(); true }
                        Key.F2 -> {
                            if (bridge.onGuardEditable()) {
                                bridge.editingTargetRow = bridge.selectedRow
                                bridge.editingTargetCol = bridge.selectedCol
                                bridge.onSetIsFormulaBarFocused(false)
                                bridge.onSetIsInlineEditing(true)
                                bridge.keyboard?.show()
                            }
                            true
                        }
                        Key.Delete, Key.Backspace -> {
                            if (bridge.onGuardEditable()) {
                                val rng = bridge.selectedCellRange
                                if (rng != null) {
                                    bridge.mutateSheet { it.clearCellRange(rng) }
                                } else {
                                    bridge.mutateSheet { it.copy(cells = it.cells - bridge.selectedKey) }
                                }
                                bridge.onSetFormulaText("")
                            }
                            true
                        }
                        else -> false
                    }
                    else -> false
                }
            }
        }
    ) {
        // Unified pinch-zoom region scaling ribbon & grid together while keeping tabs/QAT/status bar fixed
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .twoFingerPinchZoom { factor ->
                    bridge.onSetZoomPercent((bridge.zoomPercent * factor).roundToInt().coerceIn(50, 200))
                }
        ) {
            if (!isBottomDocked) {
                WsSheetsRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSheetsDensity,
                    isBottomDocked = false
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                WsSheetsGridSection(bridge = bridge, modifier = Modifier.fillMaxSize())

                if (bridge.showAiFloatingBubble) {
                    WsAiFloatingFab(
                        accent = bridge.palette.themeAccent,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                        onClick = bridge.onOpenAiCopilot
                    )
                }
                // Google Sheets-style one-tap Smart Formula Autofill floating chip
                val autofillSug = bridge.smartAutofillSuggestion
                androidx.compose.animation.AnimatedVisibility(
                    visible = autofillSug != null && !bridge.isInlineEditing,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 14.dp)
                ) {
                    autofillSug?.let { sug ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(bridge.palette.themeAccent)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("ws_smart_autofill_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Autofill ↓ ${sug.startKey}:${sug.endKey} (${sug.rowCount} rows)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clickable { bridge.applySmartAutofill() }
                                    .padding(vertical = 4.dp)
                                    .testTag("ws_smart_autofill_apply_btn")
                            )
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .clickable { bridge.smartAutofillSuggestion = null }
                                    .testTag("ws_smart_autofill_dismiss_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss autofill",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
                if (!bridge.ribbonPinned && bridge.transientRibbonOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.08f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { bridge.onSetTransientRibbonOpen(false) }
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = bridge.transientRibbonOpen,
                        enter = fadeIn() + slideInVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        exit = fadeOut() + slideOutVertically { if (isBottomDocked) it / 4 else -it / 4 },
                        modifier = Modifier.align(if (isBottomDocked) Alignment.BottomCenter else Alignment.TopCenter)
                    ) {
                        CompositionLocalProvider(LocalDensity provides scaledSheetsDensity) {
                            WsSheetsRibbonSection(bridge = bridge)
                        }
                    }
                }
            }

            if (isBottomDocked) {
                WsSheetsRibbonChrome(
                    bridge = bridge,
                    scaledDensity = scaledSheetsDensity,
                    isBottomDocked = true
                )
            }
        }

        WsSheetsSelectionBarSection(bridge = bridge)
        WsSheetsBottomBarSection(bridge = bridge)
    }
}

@Composable
private fun WsSheetsRibbonChrome(
    bridge: WsSheetsHostBridge,
    scaledDensity: Density,
    isBottomDocked: Boolean
) {
    val sheetsTabsWithFile = remember(bridge.visibleSheetsTabs) {
        listOf(WsSheetsRibbonTab.FILE) + bridge.visibleSheetsTabs
    }
    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        if (isBottomDocked && bridge.ribbonPinned) {
            WsSheetsRibbonSection(bridge = bridge)
        }
        val altTabKeyTips = remember(bridge.stickyAlt, bridge.altKeyTipTab, sheetsTabsWithFile) {
            if (bridge.stickyAlt && bridge.altKeyTipTab == null) {
                sheetsTabsWithFile.map { wsSheetsTabKeyTip(it) }
            } else emptyList()
        }
        WsRibbonTabStrip(
            tabs = sheetsTabsWithFile.map { it.label },
            selectedIndex = sheetsTabsWithFile.indexOf(bridge.sheetsTab).coerceAtLeast(0),
            isPinned = bridge.ribbonPinned,
            isOverlayOpen = bridge.transientRibbonOpen,
            onTogglePin = {
                bridge.onSetRibbonPinned(!bridge.ribbonPinned)
                bridge.onSetTransientRibbonOpen(false)
            },
            onToggleDock = bridge.onToggleRibbonDock,
            isBottomDocked = isBottomDocked,
            tabKeyTips = altTabKeyTips,
            onFileClick = {
                bridge.onSetTransientRibbonOpen(false)
                bridge.onCommitPendingCell()
                bridge.onOpenBackstageRecent()
            },
            onSelectTab = { idx ->
                val chosen = sheetsTabsWithFile.getOrElse(idx) { WsSheetsRibbonTab.HOME }
                if (!bridge.ribbonPinned) {
                    if (bridge.transientRibbonOpen && bridge.sheetsTab == chosen) {
                        bridge.onSetTransientRibbonOpen(false)
                    } else {
                        bridge.onSetSheetsTab(chosen)
                        bridge.onSetTransientRibbonOpen(true)
                    }
                } else {
                    bridge.onSetSheetsTab(chosen)
                }
                if (chosen != WsSheetsRibbonTab.DRAW) bridge.onSetActiveDrawTool(WsDrawTool.SELECT)
            }
        )
        if (!isBottomDocked && bridge.ribbonPinned) {
            WsSheetsRibbonSection(bridge = bridge)
        }
    }
}


@Composable
private fun WsSheetsGridSection(
    bridge: WsSheetsHostBridge,
    modifier: Modifier = Modifier
) {
    val currentSheet = bridge.currentSheet
    val evaluatedValues = bridge.evaluatedValues
    val selectedKey = bridge.selectedKey
    val palette = bridge.palette

    var showQuickFormulaKeys by remember { mutableStateOf(false) }
    val isEditingAny = bridge.isInlineEditing || bridge.isFormulaBarFocused
    val previewOriginSheetIdx = if (isEditingAny) bridge.originSheetIndex else bridge.activeSheetIndex
    val livePreviewValue = remember(bridge.formulaText, bridge.workbook, previewOriginSheetIdx, isEditingAny) {
        if (!isEditingAny) return@remember null
        val t = bridge.formulaText.trim()
        val lastChar = t.lastOrNull()
        val looksIncomplete = lastChar == null || lastChar in charArrayOf('=', '(', ',', ';', '+', '-', '*', '/', '^', '&', ':')
        if (t.startsWith("=") && t.length > 2 && !looksIncomplete) {
            runCatching {
                val res = FormulaEngine(bridge.workbook)
                    .evaluateExpression(previewOriginSheetIdx, t.removePrefix("="))
                    .asPlainString()
                if (res.isBlank() || res.startsWith("#")) null else res
            }.getOrNull()
        } else null
    }
    val refModeActive = remember(bridge.formulaText, bridge.isInlineEditing, bridge.isFormulaBarFocused, bridge.formulaCursorPos) {
        isInFormulaRefMode(bridge.formulaText, bridge.isInlineEditing || bridge.isFormulaBarFocused, bridge.formulaCursorPos)
    }
    val originSheet = bridge.sheets.getOrElse(bridge.originSheetIndex) { currentSheet }
    val isCrossSheetBrowsing = isEditingAny && !bridge.isEditingOnOriginSheet
    val activeAddress = if (isEditingAny) {
        if (isCrossSheetBrowsing) "${formatSheetPrefix(originSheet.name)}${bridge.editingTargetKey}"
        else bridge.editingTargetKey
    } else {
        bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef() ?: selectedKey
    }

    var isFormulaExpanded by remember { mutableStateOf(false) }
    var collapsedFormulaBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val gridTopPadDp = with(density) { collapsedFormulaBarHeightPx.toDp() }
    val existingOriginVal = if (isEditingAny) {
        originSheet.cells[bridge.editingTargetKey].orEmpty()
    } else {
        currentSheet.cells[selectedKey].orEmpty()
    }
    val isFormulaDirty = bridge.formulaText != existingOriginVal

    Box(modifier = modifier) {
        // Keep grid anchored at collapsed Formula Bar height so 3-line expansion floats cleanly without shifting canvas
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = gridTopPadDp)
        ) {
            WsSheetsSlicerAndObjectsStrip(bridge = bridge)

            WsSheetsGrid(
            sheet = currentSheet,
            evaluatedValues = evaluatedValues,
            pageSetup = bridge.pageSetup,
            selectedRow = bridge.selectedRow,
            selectedCol = bridge.selectedCol,
            selectedFullRow = bridge.selectedFullRow,
            selectedFullCol = bridge.selectedFullCol,
            selectedRowRange = bridge.selectedRowRange,
            selectedColRange = bridge.selectedColRange,
            selectAll = bridge.selectAll,
            precedents = bridge.tracePrecedents,
            dependents = bridge.traceDependents,
            liveFormulaText = bridge.formulaText,
            isInlineEditing = bridge.isInlineEditing,
            editingTargetRow = bridge.editingTargetRow,
            editingTargetCol = bridge.editingTargetCol,
            isEditingOnOriginSheet = bridge.isEditingOnOriginSheet,
            originSheetName = originSheet.name,
            onInterceptSoftChange = { oldT, newT, newCursor ->
                bridge.handleSoftTextFieldChange(oldT, newT, newCursor) {
                    val tR = bridge.editingTargetRow
                    val tC = bridge.editingTargetCol
                    bridge.onCommitPendingCell()
                    val maxR = (bridge.currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                    bridge.onSelectCell((tR + 1).coerceAtMost(maxR), tC)
                    bridge.focusManager.clearFocus()
                    bridge.keyboard?.hide()
                }
            },
            showFormulas = bridge.showFormulas,
            zoomPercent = bridge.zoomPercent,
            viewMode = bridge.viewMode,
            activeDrawTool = bridge.activeDrawTool,
            onSelectCell = bridge.onSelectCell,
            onStartInlineEdit = { r, c ->
                if (bridge.onGuardEditable()) {
                    bridge.onSelectCell(r, c)
                    bridge.editingTargetRow = r
                    bridge.editingTargetCol = c
                    bridge.onSetIsFormulaBarFocused(false)
                    bridge.onSetIsInlineEditing(true)
                } else {
                    bridge.onSelectCell(r, c)
                }
            },
            onInlineTextChange = bridge.onSetFormulaText,
            onCommitInlineEdit = {
                val tR = bridge.editingTargetRow
                val tC = bridge.editingTargetCol
                bridge.onCommitPendingCell()
                val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                bridge.onSelectCell((tR + 1).coerceAtMost(maxR), tC)
            },
            onSetCellValueDirect = { r, c, v ->
                if (!bridge.onGuardEditable()) return@WsSheetsGrid
                val k = wsCellKey(r, c)
                bridge.mutateSheet { s -> s.copy(cells = s.cells + (k to v)) }
                if (k == selectedKey) bridge.onSetFormulaText(v)
            },
            onOpenComment = { r, c -> bridge.onOpenCommentDialog(wsCellKey(r, c)) },
            onOpenLink = { url ->
                try {
                    bridge.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) { bridge.onToast("Invalid URL: $url") }
            },
            onSelectRow = { r ->
                bridge.onCommitPendingCell(); bridge.onSetSelectedRow(r); bridge.onSetSelectedRowRange(r..r)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectCol = { c ->
                bridge.onCommitPendingCell(); bridge.onSetSelectedCol(c); bridge.onSetSelectedColRange(c..c)
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectRowRange = { rng ->
                bridge.onSetSelectedRow(rng.first); bridge.onSetSelectedRowRange(rng)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectColRange = { rng ->
                bridge.onSetSelectedCol(rng.first); bridge.onSetSelectedColRange(rng)
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            selectedCellRange = bridge.selectedCellRange,
            onSelectCellRange = { rng ->
                bridge.onSetSelectedCellRange(rng); bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
                bridge.onSetSelectAll(false); bridge.onSetCustomStatusMsg(null)
            },
            onSelectAll = {
                bridge.onCommitPendingCell(); bridge.onSetSelectAll(!bridge.selectAll); bridge.onSetSelectedRowRange(null)
                bridge.onSetSelectedColRange(null); bridge.onSetSelectedCellRange(null); bridge.onSetCustomStatusMsg(null)
            },
            onCellAction = { action, r, c ->
                if (action != "COPY" && action != "TRACE_PRECEDENTS" && !bridge.onGuardEditable()) return@WsSheetsGrid
                val k = wsCellKey(r, c)
                when (action) {
                    "CUT" -> {
                        val raw = currentSheet.cells[k].orEmpty()
                        bridge.onSetClipboard(raw, evaluatedValues[k] ?: raw, currentSheet.styles[k])
                        bridge.mutateSheet { it.copy(cells = it.cells - k) }; bridge.onSetFormulaText("")
                    }
                    "COPY" -> {
                        val raw = currentSheet.cells[k].orEmpty()
                        val comp = evaluatedValues[k] ?: raw
                        bridge.onSetClipboard(raw, comp, currentSheet.styles[k])
                        bridge.clipboardManager.setText(AnnotatedString(comp))
                        bridge.onToast("Copied $k")
                    }
                    "PASTE" -> {
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap().apply { if (bridge.clipboardVal.isEmpty()) remove(k) else put(k, bridge.clipboardVal) }
                            val ns = s.styles.toMutableMap().apply { bridge.clipboardStyle?.let { put(k, it) } }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onSetFormulaText(bridge.clipboardVal)
                    }
                    "PASTE_VALUES" -> {
                        val v = bridge.clipboardComputed.ifEmpty { bridge.clipboardVal }
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap().apply { if (v.isEmpty()) remove(k) else put(k, v) }
                            s.copy(cells = nc)
                        }
                        if (k == selectedKey) bridge.onSetFormulaText(v)
                        bridge.onToast("Pasted values only")
                    }
                    "PASTE_FORMATS" -> {
                        bridge.clipboardStyle?.let { st ->
                            bridge.mutateSheet { s -> s.copy(styles = s.styles + (k to st)) }
                            bridge.onToast("Pasted formatting only")
                        }
                    }
                    "PASTE_TRANSPOSE" -> {
                        val clipTsv = bridge.clipboardManager.getText()?.text.orEmpty()
                        if (clipTsv.contains('\t') || clipTsv.contains('\n')) {
                            val srcRows = clipTsv.split('\n')
                            bridge.mutateSheet { s ->
                                val nc = s.cells.toMutableMap()
                                srcRows.forEachIndexed { sr, line ->
                                    line.split('\t').forEachIndexed { sc, txt ->
                                        val tk = wsCellKey(r + sc, c + sr)
                                        if (txt.isEmpty()) nc.remove(tk) else nc[tk] = txt
                                    }
                                }
                                s.copy(cells = nc)
                            }
                        } else {
                            bridge.mutateSheet { s ->
                                val nc = s.cells.toMutableMap().apply { if (bridge.clipboardVal.isEmpty()) remove(k) else put(k, bridge.clipboardVal) }
                                val ns = s.styles.toMutableMap().apply { bridge.clipboardStyle?.let { put(k, it) } }
                                s.copy(cells = nc, styles = ns)
                            }
                        }
                        bridge.onToast("Pasted transposed")
                    }
                    "CONVERT_TO_VALUE" -> {
                        val v = evaluatedValues[k] ?: currentSheet.cells[k].orEmpty()
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap().apply { if (v.isEmpty()) remove(k) else put(k, v) }
                            s.copy(cells = nc)
                        }
                        if (k == selectedKey) bridge.onSetFormulaText(v)
                        bridge.onToast("Converted formula to value")
                    }
                    "TRACE_PRECEDENTS" -> {
                        val precs = wsExtractPrecedents(currentSheet.cells[k].orEmpty())
                        bridge.onSetTracePrecedents(precs)
                        bridge.onToast(if (precs.isEmpty()) "No precedents for $k" else "Tracing ${precs.size} precedent(s)")
                    }
                    "MERGE_CELL" -> {
                        val rng = bridge.selectedCellRange?.normalized()
                        if (rng != null && !rng.isSingleCell) {
                            bridge.mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                            bridge.onToast("Merged ${rng.formatRef()}")
                        }
                    }
                    "UNMERGE_CELL" -> {
                        bridge.mutateSheet { s -> s.copy(merged = s.merged.filterNot { it.contains(r, c) }) }
                        bridge.onToast("Cells unmerged")
                    }
                    "CLEAR" -> { bridge.mutateSheet { it.copy(cells = it.cells - k) }; bridge.onSetFormulaText("") }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.copy(styles = it.styles - k) }; bridge.onToast("Formatting cleared") }
                    "PAINTER" -> {
                        bridge.onSetSheetFormatPainterStyle(currentSheet.styles[k] ?: WsCellStyle())
                        bridge.onToast("Format Painter copied from $k")
                    }
                    "PAGE_SETUP" -> bridge.onOpenPageSetupDialog()
                    "BOLD" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(bold = !cur.bold))) }
                    "ITALIC" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(italic = !cur.italic))) }
                    "WRAP" -> bridge.mutateSheet { s -> val cur = s.styles[k] ?: WsCellStyle(); s.copy(styles = s.styles + (k to cur.copy(wrapText = !cur.wrapText))) }
                }
            },
            onRowAction = { action, r ->
                if (action != "COPY_ROW" && !bridge.onGuardEditable()) return@WsSheetsGrid
                val rRange = bridge.selectedRowRange?.takeIf { r in it }
                when (action) {
                    "COPY_ROW" -> bridge.onCopyRowToClipboard(r)
                    "PASTE_ROW" -> {
                        if (bridge.clipboardVal.isEmpty() && bridge.clipboardStyle == null) return@WsSheetsGrid
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap()
                            val ns = s.styles.toMutableMap()
                            val cols = s.effectiveColCount().coerceAtMost(20)
                            for (cc in 0 until cols) {
                                val kk = wsCellKey(r, cc)
                                if (bridge.clipboardVal.isNotEmpty()) nc[kk] = bridge.clipboardVal
                                bridge.clipboardStyle?.let { ns[kk] = it }
                            }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onToast("Pasted into Row ${r + 1}")
                    }
                    "INSERT_ABOVE" -> { bridge.mutateSheet { it.insertRowAt(r) }; bridge.onToast("Row inserted") }
                    "INSERT_ABOVE_3" -> { bridge.mutateSheet { it.insertRowsAt(r, 3) }; bridge.onToast("3 rows inserted") }
                    "INSERT_ABOVE_5" -> { bridge.mutateSheet { it.insertRowsAt(r, 5) }; bridge.onToast("5 rows inserted") }
                    "INSERT_BELOW" -> { bridge.mutateSheet { it.insertRowAt(r + 1) }; bridge.onToast("Row inserted below") }
                    "DELETE" -> { bridge.mutateSheet { it.deleteRowAt(r) }; bridge.onToast("Row ${r + 1} deleted") }
                    "DELETE_RANGE" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { it.deleteRowRange(range) }
                        bridge.onSetSelectedRowRange(null)
                        bridge.onToast("Deleted ${range.count()} rows")
                    }
                    "CLEAR" -> { bridge.mutateSheet { it.clearRowAt(r) }; bridge.onSetFormulaText(""); bridge.onToast("Row ${r + 1} cleared") }
                    "CLEAR_RANGE" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { it.clearRowRange(range) }
                        bridge.onSetFormulaText("")
                        bridge.onToast("Cleared ${range.count()} rows")
                    }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.clearRowFormat(r) }; bridge.onToast("Row ${r + 1} formatting cleared") }
                    "CLEAR_FORMAT_RANGE" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { it.clearRowRangeFormat(range) }
                        bridge.onToast("Cleared formatting on ${range.count()} rows")
                    }
                    "HIDE_ROW" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { it.copy(hiddenRows = it.hiddenRows + range.toSet()) }
                        bridge.onToast("Hid ${range.count()} row(s)")
                    }
                    "UNHIDE_ROWS" -> {
                        bridge.mutateSheet { it.copy(hiddenRows = emptySet()) }
                        bridge.onToast("All rows unhidden")
                    }
                    "GROUP_ROWS" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { it.copy(groupedRows = it.groupedRows + range.toSet()) }
                        bridge.onToast("Grouped ${range.count()} row(s)")
                    }
                    "UNGROUP_ROWS" -> {
                        val range = rRange ?: (r..r)
                        bridge.mutateSheet { s ->
                            val next = s.groupedRows - range.toSet()
                            s.copy(groupedRows = next, groupCollapsed = if (next.isEmpty()) false else s.groupCollapsed)
                        }
                        bridge.onToast("Ungrouped row(s)")
                    }
                    "TOGGLE_GROUP_ROWS" -> {
                        val nextCollapsed = !currentSheet.groupCollapsed
                        bridge.mutateSheet { it.copy(groupCollapsed = nextCollapsed) }
                        bridge.onToast(if (nextCollapsed) "Collapsed row group" else "Expanded row group")
                    }
                    "FREEZE_ROW" -> {
                        val targetFreeze = (r + 1).coerceIn(1, 20)
                        bridge.mutateSheet { it.copy(frozenRows = targetFreeze) }
                        bridge.onToast("Frozen top $targetFreeze row(s)")
                    }
                    "UNFREEZE_ROWS" -> {
                        bridge.mutateSheet { it.copy(frozenRows = 0) }
                        bridge.onToast("Rows unfrozen")
                    }
                    "AUTOFIT_ROW" -> { bridge.mutateSheet { it.autoFitRow(r) }; bridge.onToast("Row ${r + 1} auto-fitted") }
                    "TALLER" -> bridge.mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur + 8f).coerceAtMost(96f))) }
                    "SHORTER" -> bridge.mutateSheet { s -> val cur = s.rowHeightsDp[r] ?: 24f; s.copy(rowHeightsDp = s.rowHeightsDp + (r to (cur - 8f).coerceAtLeast(18f))) }
                }
            },
            onColAction = { action, c ->
                if (action != "COPY_COL" && !bridge.onGuardEditable()) return@WsSheetsGrid
                val cRange = bridge.selectedColRange?.takeIf { c in it }
                when (action) {
                    "COPY_COL" -> bridge.onCopyColToClipboard(c)
                    "PASTE_COL" -> {
                        if (bridge.clipboardVal.isEmpty() && bridge.clipboardStyle == null) return@WsSheetsGrid
                        bridge.mutateSheet { s ->
                            val nc = s.cells.toMutableMap()
                            val ns = s.styles.toMutableMap()
                            val rows = s.effectiveRowCount().coerceAtMost(40)
                            for (rr in 0 until rows) {
                                val kk = wsCellKey(rr, c)
                                if (bridge.clipboardVal.isNotEmpty()) nc[kk] = bridge.clipboardVal
                                bridge.clipboardStyle?.let { ns[kk] = it }
                            }
                            s.copy(cells = nc, styles = ns)
                        }
                        bridge.onToast("Pasted into Column ${wsColLetter(c)}")
                    }
                    "INSERT_LEFT" -> { bridge.mutateSheet { it.insertColAt(c) }; bridge.onToast("Column inserted") }
                    "INSERT_LEFT_3" -> { bridge.mutateSheet { it.insertColsAt(c, 3) }; bridge.onToast("3 columns inserted") }
                    "INSERT_LEFT_5" -> { bridge.mutateSheet { it.insertColsAt(c, 5) }; bridge.onToast("5 columns inserted") }
                    "INSERT_RIGHT" -> { bridge.mutateSheet { it.insertColAt(c + 1) }; bridge.onToast("Column inserted right") }
                    "DELETE" -> { bridge.mutateSheet { it.deleteColAt(c) }; bridge.onToast("Column deleted") }
                    "DELETE_RANGE" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { it.deleteColRange(range) }
                        bridge.onSetSelectedColRange(null)
                        bridge.onToast("Deleted ${range.count()} columns")
                    }
                    "CLEAR" -> { bridge.mutateSheet { it.clearColAt(c) }; bridge.onSetFormulaText(""); bridge.onToast("Column cleared") }
                    "CLEAR_RANGE" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { it.clearColRange(range) }
                        bridge.onSetFormulaText("")
                        bridge.onToast("Cleared ${range.count()} columns")
                    }
                    "CLEAR_FORMAT" -> { bridge.mutateSheet { it.clearColFormat(c) }; bridge.onToast("Column ${wsColLetter(c)} formatting cleared") }
                    "CLEAR_FORMAT_RANGE" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { it.clearColRangeFormat(range) }
                        bridge.onToast("Cleared formatting on ${range.count()} columns")
                    }
                    "FREEZE_COL" -> {
                        val targetFreeze = (c + 1).coerceIn(1, 10)
                        bridge.mutateSheet { it.copy(frozenCols = targetFreeze) }
                        bridge.onToast("Frozen first $targetFreeze column(s)")
                    }
                    "UNFREEZE_COLS" -> {
                        bridge.mutateSheet { it.copy(frozenCols = 0) }
                        bridge.onToast("Columns unfrozen")
                    }
                    "TOGGLE_FILTER" -> {
                        bridge.mutateSheet { s ->
                            if (s.hasFilter && s.filterColumn == c && s.filterValue != null) {
                                s.copy(filterColumn = null, filterValue = null, filterQuery = null)
                            } else {
                                s.copy(hasFilter = true, filterHeaderRow = s.detectBestFilterHeaderRow(bridge.selectedRow), filterColumn = c)
                            }
                        }
                        bridge.onToast("Updated filter on Column ${wsColLetter(c)}")
                    }
                    "SORT_ASC" -> { bridge.mutateSheet { it.sortByColumn(c, true) }; bridge.onToast("Sorted A → Z") }
                    "SORT_DESC" -> { bridge.mutateSheet { it.sortByColumn(c, false) }; bridge.onToast("Sorted Z → A") }
                    "WIDER" -> bridge.mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur + 20f).coerceAtMost(240f))) }
                    "NARROWER" -> bridge.mutateSheet { s -> val cur = s.colWidthsDp[c] ?: 74f; s.copy(colWidthsDp = s.colWidthsDp + (c to (cur - 20f).coerceAtLeast(44f))) }
                    "AUTOFIT" -> { bridge.mutateSheet { it.autoFitCol(c) }; bridge.onToast("Column auto-fitted") }
                    "HIDE_COL" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { it.copy(hiddenCols = it.hiddenCols + range.toSet()) }
                        bridge.onToast("Hid ${range.count()} column(s)")
                    }
                    "UNHIDE_COLS" -> {
                        bridge.mutateSheet { it.copy(hiddenCols = emptySet()) }
                        bridge.onToast("All columns unhidden")
                    }
                    "GROUP_COLS" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { it.copy(groupedCols = it.groupedCols + range.toSet(), colGroupCollapsed = false) }
                        bridge.onToast("Grouped ${range.count()} column(s)")
                    }
                    "UNGROUP_COLS" -> {
                        val range = cRange ?: (c..c)
                        bridge.mutateSheet { s ->
                            val next = s.groupedCols - range.toSet()
                            s.copy(groupedCols = next, colGroupCollapsed = if (next.isEmpty()) false else s.colGroupCollapsed)
                        }
                        bridge.onToast("Ungrouped column(s)")
                    }
                    "TOGGLE_GROUP_COLS" -> {
                        val nextCollapsed = !currentSheet.colGroupCollapsed
                        bridge.mutateSheet { it.copy(colGroupCollapsed = nextCollapsed) }
                        bridge.onToast(if (nextCollapsed) "Collapsed column group" else "Expanded column group")
                    }
                }
            },
            onSetFilter = { col, value ->
                bridge.mutateSheet { it.copy(filterColumn = col, filterValue = value, filterSelectedValues = null, filterQuery = null) }
            },
            onSetMultiFilter = { col, values ->
                if (col == null || values == null) {
                    bridge.mutateSheet { it.copy(filterColumn = null, filterValue = null, filterSelectedValues = null, filterQuery = null) }
                } else {
                    bridge.mutateSheet { it.copy(hasFilter = true, filterColumn = col, filterValue = null, filterSelectedValues = values, filterQuery = "IN:" + values.joinToString("|||")) }
                }
            },
            onAddInkStroke = { stroke -> if (bridge.onGuardEditable()) bridge.mutateSheet { it.copy(strokes = it.strokes + stroke) } },
            onEraseNear = { pos: Offset ->
                if (bridge.onGuardEditable()) bridge.mutateSheet { s -> s.copy(strokes = s.strokes.filterNot { st -> st.points.any { (it - pos).getDistance() < 28f } }) }
            },
            onZoomFactor = { factor ->
                bridge.onSetZoomPercent((bridge.zoomPercent * factor).roundToInt().coerceIn(50, 200))
            },
            hasClipboard = bridge.clipboardVal.isNotEmpty() || bridge.clipboardStyle != null,
            onUpdatePageBreak = { isRow, fromIdx, toIdx ->
                bridge.mutatePageSetup { ps ->
                    if (isRow) ps.copy(fitToOnePage = false, pageBreaks = (ps.pageBreaks - fromIdx) + toIdx)
                    else ps.copy(fitToOnePage = false, colPageBreaks = (ps.colPageBreaks - fromIdx) + toIdx)
                }
                bridge.onToast(if (isRow) "Row break moved to Row ${toIdx + 1}" else "Col break moved to ${wsColLetter(toIdx)}")
            },
            onAddPageBreakAt = { isRow, idx ->
                bridge.mutatePageSetup { ps ->
                    if (isRow) ps.copy(pageBreaks = if (idx in ps.pageBreaks) ps.pageBreaks - idx else ps.pageBreaks + idx)
                    else ps.copy(colPageBreaks = if (idx in ps.colPageBreaks) ps.colPageBreaks - idx else ps.colPageBreaks + idx)
                }
                bridge.onToast(if (isRow) "Toggled row break at Row ${idx + 1}" else "Toggled col break at ${wsColLetter(idx)}")
            },
            onResetPageBreaks = {
                bridge.mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }
                bridge.onToast("All page breaks reset")
            },
            onToggleOrientation = {
                val nextOri = if (bridge.pageSetup.orientation.equals("Landscape", true)) "Portrait" else "Landscape"
                bridge.mutatePageSetup { it.copy(orientation = nextOri) }
                bridge.onToast("Orientation: $nextOri")
            },
            onCyclePaperSize = {
                val sizes = listOf("A4", "Letter", "Legal", "A3")
                val idx = sizes.indexOfFirst { it.equals(bridge.pageSetup.paperSize, true) }
                val nextSize = sizes[(idx + 1) % sizes.size]
                bridge.mutatePageSetup { it.copy(paperSize = nextSize) }
                bridge.onToast("Paper Size: $nextSize")
            },
            onCycleMarginPreset = {
                val nextPreset = when (bridge.pageSetup.marginPreset) {
                    "Normal" -> "Narrow"
                    "Narrow" -> "Wide"
                    else -> "Normal"
                }
                bridge.mutatePageSetup { ps ->
                    when (nextPreset) {
                        "Narrow" -> ps.copy(marginPreset = "Narrow", leftIn = 0.25f, rightIn = 0.25f, topIn = 0.45f, bottomIn = 0.45f)
                        "Wide" -> ps.copy(marginPreset = "Wide", leftIn = 1.0f, rightIn = 1.0f, topIn = 1.0f, bottomIn = 1.0f)
                        else -> ps.copy(marginPreset = "Normal", leftIn = 0.7f, rightIn = 0.7f, topIn = 0.75f, bottomIn = 0.75f)
                    }
                }
                bridge.onToast("Margins: $nextPreset")
            },
            onToggleFitToOnePage = {
                val nextFit = !bridge.pageSetup.fitToOnePage
                bridge.mutatePageSetup { ps ->
                    ps.copy(
                        fitToOnePage = nextFit,
                        fitWidthPages = if (nextFit) 1 else 0,
                        fitHeightPages = if (nextFit) 1 else 0
                    )
                }
                bridge.onToast(if (nextFit) "Fit to 1 Page enabled" else "Auto scaling restored")
            },
            onSetPrintAreaToSelection = {
                val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                    ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                    ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                    ?: "A1:$selectedKey"
                bridge.mutatePageSetup { it.copy(printArea = area) }
                bridge.onToast("Print Area: $area")
            },
            onCopySelection = {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                when {
                    cellRange != null && !cellRange.isSingleCell -> bridge.onCopyCellRangeToClipboard(cellRange)
                    rowRange != null -> bridge.onCopyRowToClipboard(rowRange.first)
                    colRange != null -> bridge.onCopyColToClipboard(colRange.first)
                    else -> {
                        val raw = currentSheet.cells[selectedKey].orEmpty()
                        val comp = evaluatedValues[selectedKey] ?: raw
                        bridge.onSetClipboard(raw, comp, currentSheet.styles[selectedKey])
                        bridge.clipboardManager.setText(AnnotatedString(comp))
                        bridge.onToast("Copied $selectedKey")
                    }
                }
            },
            onMergeCellRange = { rng ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                    bridge.onToast("Merged ${rng.formatRef()}")
                }
            },
            onClearSelection = {
                bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
                bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false)
            },
            lastInsertRowCount = bridge.lastInsertRowCounts[currentSheet.id] ?: 1,
            lastInsertColCount = bridge.lastInsertColCounts[currentSheet.id] ?: 1,
            onInsertRowsCount = { r, cnt ->
                if (bridge.onGuardEditable()) {
                    val safe = cnt.coerceIn(1, 99)
                    bridge.lastInsertRowCounts[currentSheet.id] = safe
                    bridge.mutateSheet { it.insertRowsAt(r, safe) }
                    bridge.onToast("Inserted $safe row(s)")
                }
            },
            onInsertColsCount = { c, cnt ->
                if (bridge.onGuardEditable()) {
                    val safe = cnt.coerceIn(1, 99)
                    bridge.lastInsertColCounts[currentSheet.id] = safe
                    bridge.mutateSheet { it.insertColsAt(c, safe) }
                    bridge.onToast("Inserted $safe column(s)")
                }
            },
            onSetRowHeight = { r, h ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s -> s.copy(rowHeightsDp = s.rowHeightsDp + (r to h.coerceIn(16f, 140f))) }
                }
            },
            onSetColWidth = { c, w ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s -> s.copy(colWidthsDp = s.colWidthsDp + (c to w.coerceIn(36f, 280f))) }
                }
            },
            onSetCellFillColor = { r, c, col ->
                if (bridge.onGuardEditable()) {
                    val k = wsCellKey(r, c)
                    bridge.mutateSheet { s ->
                        val cur = s.styles[k] ?: WsCellStyle()
                        s.copy(styles = s.styles + (k to cur.copy(fillColor = col)))
                    }
                }
            },
            onSetCellTextColor = { r, c, col ->
                if (bridge.onGuardEditable()) {
                    val k = wsCellKey(r, c)
                    bridge.mutateSheet { s ->
                        val cur = s.styles[k] ?: WsCellStyle()
                        s.copy(styles = s.styles + (k to cur.copy(textColor = col)))
                    }
                }
            },
            onOpenFormatCells = { r, c ->
                if (bridge.onGuardEditable()) {
                    bridge.onSelectCell(r, c)
                    bridge.onOpenFormatCellsDialog(r, c)
                }
            },
            onOpenHyperlink = { r, c ->
                if (bridge.onGuardEditable()) {
                    bridge.onSelectCell(r, c)
                    bridge.onOpenLinkDialog(wsCellKey(r, c))
                }
            },
            onUpdatePrintAreaBounds = { minR, maxR, minC, maxC ->
                val area = PrintEngine.formatPrintAreaBounds(minR, maxR, minC, maxC)
                bridge.mutatePageSetup { it.copy(printArea = area) }
                bridge.onToast("Print Area: $area")
            },
            escDismissSignal = bridge.escDismissSignal,
            onContextMenuOpenChanged = bridge.onSetIsSheetContextMenuOpen,
            onEscKey = bridge.onPerformEscKey,
            onTabKey = bridge.onPerformTabKey,
            isFormulaBarFocused = bridge.isFormulaBarFocused,
            formulaCursorPos = bridge.formulaCursorPos,
            onFormulaCursorPosChange = bridge.onSetFormulaCursorPos,
            onInsertFormulaCellRef = bridge.onInsertFormulaCellRef,
            onBatchSetCells = { updates ->
                if (bridge.onGuardEditable() && updates.isNotEmpty()) {
                    bridge.mutateSheet { s -> s.copy(cells = s.cells + updates) }
                }
            },
            onOffscreenEditingChanged = { bridge.isEditingCellOffscreen = it },
            scrollToSelectedSignal = bridge.scrollToSelectedSignal,
            onScrollBottomChromeVisibleChanged = { visible -> bridge.setBottomChromeExpanded(visible) },
            onScrollBottomChromeScrub = { frac, scrubbing, settledVisible ->
                bridge.isBottomChromeScrubbing = scrubbing
                bridge.bottomChromeFraction = frac
                if (settledVisible != null) {
                    bridge.bottomChromeVisible = settledVisible
                }
            },
            onDragActiveChange = { dragging -> bridge.isSheetDragging = dragging },
            onMutatePageSetup = { transform -> bridge.mutatePageSetup(transform) },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
        }

        // Top floating overlay stack: compact/3-line Formula Bar + live syntax & autocomplete overlay
        val effectiveOffscreen = bridge.isEditingCellOffscreen || isCrossSheetBrowsing
        val onJumpBackToActiveCell: () -> Unit = {
            if (isEditingAny && !bridge.isEditingOnOriginSheet) {
                bridge.onSetActiveSheetIndex(bridge.originSheetIndex)
                bridge.recomputeEvaluated()
            }
            bridge.scrollToSelectedSignal++
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(25f)
        ) {
            WsFormulaBar(
                cellAddress = activeAddress,
                formulaText = bridge.formulaText,
                onFormulaChange = bridge.onSetFormulaText,
                onCommit = { bridge.onCommitPendingCell(); bridge.focusManager.clearFocus(); bridge.keyboard?.hide() },
                onCancel = bridge.onPerformEscKey,
                onInsertFx = bridge.onOpenFunctionPicker,
                onJumpToCell = { addr -> wsParseCellKey(addr)?.let { (r, c) -> bridge.onSelectCell(r, c) } },
                onFocusChanged = bridge.onSetIsFormulaBarFocused,
                onEscKey = bridge.onPerformEscKey,
                onTabKey = bridge.onPerformTabKey,
                showFormulaKeyboardBtn = bridge.excelRibbonConfig.showFormulaKeyboardBtn,
                cursorPos = bridge.formulaCursorPos,
                onCursorPosChange = bridge.onSetFormulaCursorPos,
                onApplySuggestion = bridge.onApplyFormulaSuggestion,
                isActivelyEditing = bridge.isInlineEditing || bridge.isFormulaBarFocused,
                isDirty = isFormulaDirty,
                isOffscreenEditing = effectiveOffscreen,
                isRefModeActive = refModeActive,
                livePreviewValue = livePreviewValue,
                onScrollToActiveCell = onJumpBackToActiveCell,
                showQuickKeys = showQuickFormulaKeys,
                onToggleQuickKeys = { showQuickFormulaKeys = !showQuickFormulaKeys },
                onExpandedChange = { isFormulaExpanded = it },
                onInterceptSoftChange = { oldT, newT, newCursor ->
                    bridge.handleSoftTextFieldChange(oldT, newT, newCursor) {
                        bridge.onCommitPendingCell()
                        bridge.focusManager.clearFocus()
                        bridge.keyboard?.hide()
                    }
                },
                modifier = Modifier.onSizeChanged { sz ->
                    if (!isFormulaExpanded && sz.height > 0) {
                        collapsedFormulaBarHeightPx = sz.height
                    }
                }
            )

            WsFormulaFloatingOverlay(
                cellAddress = activeAddress,
                formulaText = bridge.formulaText,
                cursorPos = bridge.formulaCursorPos,
                isActivelyEditing = bridge.isInlineEditing || bridge.isFormulaBarFocused,
                isOffscreenEditing = effectiveOffscreen,
                isRefModeActive = refModeActive,
                livePreviewValue = livePreviewValue,
                showQuickKeys = bridge.excelRibbonConfig.showFormulaKeyboardBtn && showQuickFormulaKeys,
                onApplySuggestion = bridge.onApplyFormulaSuggestion,
                onScrollToActiveCell = onJumpBackToActiveCell,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WsSheetsSlicerAndObjectsStrip(bridge: WsSheetsHostBridge) {
    val currentSheet = bridge.currentSheet
    val evaluatedValues = bridge.evaluatedValues
    val palette = bridge.palette
    val selectedKey = bridge.selectedKey

    currentSheet.slicerColumn?.let { sCol ->
        val uniques = currentSheet.uniqueValuesInCol(sCol, evaluatedValues)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Slicer ${wsColLetter(sCol)}:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.themeAccent)
            Text(
                "All",
                fontSize = 11.sp,
                color = if (currentSheet.filterValue == null) Color.White else palette.textPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (currentSheet.filterValue == null) palette.themeAccent else palette.hoverBg)
                    .clickable {
                        if (bridge.onGuardEditable()) {
                            bridge.mutateSheet { it.copy(filterValue = null) }
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            uniques.forEach { v ->
                val act = currentSheet.filterValue == v
                Text(
                    v,
                    fontSize = 11.sp,
                    color = if (act) Color.White else palette.textPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (act) palette.themeAccent else palette.hoverBg)
                        .clickable {
                            if (bridge.onGuardEditable()) {
                                bridge.mutateSheet { it.copy(filterColumn = sCol, filterValue = v) }
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Icon(Icons.Outlined.Close, contentDescription = "Close slicer", tint = palette.textMuted, modifier = Modifier.size(16.dp).clickable {
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { it.copy(slicerColumn = null, filterValue = null) }
                }
            })
        }
    }

    currentSheet.charts.forEach { chart ->
        WsChartCard(
            chart = chart,
            onChangeType = { newType ->
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s ->
                        s.copy(charts = s.charts.map { if (it.id == chart.id) it.copy(type = newType) else it })
                    }
                }
            },
            onClose = {
                if (bridge.onGuardEditable()) {
                    bridge.mutateSheet { s -> s.copy(charts = s.charts.filterNot { it.id == chart.id }) }
                }
            }
        )
    }

    if (currentSheet.shapes.isNotEmpty() || currentSheet.textBoxes.isNotEmpty() || currentSheet.formControls.isNotEmpty() || currentSheet.pictureUris.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceBg)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            currentSheet.pictureUris.forEachIndexed { idx, uriStr ->
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(0.8.dp, palette.divider, RoundedCornerShape(8.dp))
                ) {
                    AsyncImage(
                        model = uriStr,
                        contentDescription = "Sheet picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "Remove picture",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .background(shree.office.ui.theme.LocalCrystalTheme.current.scrimColor(0.55f), RoundedCornerShape(4.dp))
                            .clickable {
                                if (bridge.onGuardEditable()) {
                                    bridge.mutateSheet { s -> s.copy(pictureUris = s.pictureUris.filterIndexed { i, _ -> i != idx }) }
                                }
                            }
                    )
                }
            }
            currentSheet.shapes.forEach { sh ->
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(sh.colorHex).copy(alpha = 0.16f)).border(0.8.dp, Color(sh.colorHex), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(sh.label, fontSize = 11.sp, color = palette.textPrimary)
                    Icon(Icons.Outlined.Close, contentDescription = "Remove shape", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable {
                        if (bridge.onGuardEditable()) {
                            bridge.mutateSheet { s -> s.copy(shapes = s.shapes.filterNot { it.id == sh.id }) }
                        }
                    })
                }
            }
            currentSheet.textBoxes.forEachIndexed { idx, txt ->
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.hoverBg).border(0.7.dp, palette.divider, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(txt, fontSize = 11.sp, color = palette.textPrimary)
                    Icon(Icons.Outlined.Close, contentDescription = "Remove note", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable {
                        if (bridge.onGuardEditable()) {
                            bridge.mutateSheet { s -> s.copy(textBoxes = s.textBoxes.filterIndexed { i, _ -> i != idx }) }
                        }
                    })
                }
            }
            currentSheet.formControls.forEach { fc ->
                val curVal = currentSheet.cells[fc.targetCell]?.toFloatOrNull() ?: 0f
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(palette.activeTabBg).padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("${fc.targetCell}:", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = palette.themeAccent)
                    when (fc.kind) {
                        "SLIDER" -> {
                            val safeMin = minOf(fc.minVal, fc.maxVal)
                            val safeMax = maxOf(fc.maxVal, safeMin + 1f)
                            Slider(
                                value = curVal.coerceIn(safeMin, safeMax),
                                onValueChange = { nv ->
                                    if (bridge.onGuardEditable()) {
                                        bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv.roundToInt().toString())) }
                                        if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv.roundToInt().toString())
                                    }
                                },
                                valueRange = safeMin..safeMax,
                                modifier = Modifier.width(84.dp),
                                colors = SliderDefaults.colors(thumbColor = palette.themeAccent, activeTrackColor = palette.themeAccent)
                            )
                        }
                        "BUTTON" -> Text(
                            "Run +1 (${curVal.roundToInt()})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.themeAccent)
                                .clickable {
                                    if (bridge.onGuardEditable()) {
                                        val nv = (curVal + 1f).roundToInt().toString()
                                        bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                        if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv)
                                        bridge.onToast("Button incremented ${fc.targetCell} → $nv")
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        else -> {
                            Text("-", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.themeAccent, modifier = Modifier.clickable {
                                if (bridge.onGuardEditable()) {
                                    val nv = (curVal - 1f).roundToInt().toString()
                                    bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                    if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv)
                                }
                            }.padding(horizontal = 4.dp))
                            Text(curVal.roundToInt().toString(), fontSize = 11.sp, color = palette.textPrimary)
                            Text("+", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.themeAccent, modifier = Modifier.clickable {
                                if (bridge.onGuardEditable()) {
                                    val nv = (curVal + 1f).roundToInt().toString()
                                    bridge.mutateSheet { s -> s.copy(cells = s.cells + (fc.targetCell to nv)) }
                                    if (fc.targetCell == selectedKey) bridge.onSetFormulaText(nv)
                                }
                            }.padding(horizontal = 4.dp))
                        }
                    }
                    Icon(Icons.Outlined.Close, contentDescription = "Remove control", tint = palette.textMuted, modifier = Modifier.size(12.dp).clickable {
                        if (bridge.onGuardEditable()) {
                            bridge.mutateSheet { s -> s.copy(formControls = s.formControls.filterNot { it.id == fc.id }) }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun WsSheetsSelectionBarSection(bridge: WsSheetsHostBridge) {
    val currentSheet = bridge.currentSheet
    val selectedKey = bridge.selectedKey
    WsSelectionContextualBar(
        sheet = currentSheet,
        evaluatedValues = bridge.evaluatedValues,
        selectedRowRange = bridge.selectedRowRange,
        selectedColRange = bridge.selectedColRange,
        selectAll = bridge.selectAll,
        lastInsertRowCount = bridge.lastInsertRowCounts[currentSheet.id] ?: 1,
        lastInsertColCount = bridge.lastInsertColCounts[currentSheet.id] ?: 1,
        hasClipboard = bridge.clipboardVal.isNotEmpty() || bridge.clipboardStyle != null,
        selectedCellRange = bridge.selectedCellRange,
        onCopySelectionRange = {
            val cellRange = bridge.selectedCellRange
            val rowRange = bridge.selectedRowRange
            val colRange = bridge.selectedColRange
            when {
                cellRange != null && !cellRange.isSingleCell -> bridge.onCopyCellRangeToClipboard(cellRange)
                rowRange != null -> bridge.onCopyRowToClipboard(rowRange.first)
                colRange != null -> bridge.onCopyColToClipboard(colRange.first)
            }
        },
        onMergeCellRange = { rng ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { it.mergeCellRange(rng, centerAlign = true) }
                bridge.onToast("Merged ${rng.formatRef()}")
            }
        },
        onClearSelectionFormatOnly = {
            if (bridge.onGuardEditable()) {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                bridge.mutateSheet { s ->
                    when {
                        bridge.selectAll -> s.copy(styles = emptyMap())
                        cellRange != null -> s.clearCellRangeFormat(cellRange)
                        rowRange != null -> s.clearRowRangeFormat(rowRange)
                        colRange != null -> s.clearColRangeFormat(colRange)
                        else -> s
                    }
                }
                bridge.onToast("Formatting cleared")
            }
        },
        onSetPrintAreaSelection = {
            val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                ?: "A1:$selectedKey"
            bridge.mutatePageSetup { it.copy(printArea = area) }
            bridge.onToast("Print Area: $area")
        },
        onInsertRowsCount = { rng, cnt ->
            if (bridge.onGuardEditable()) {
                val safe = cnt.coerceIn(1, 99)
                bridge.lastInsertRowCounts[currentSheet.id] = safe
                bridge.mutateSheet { it.insertRowsAt(rng.first, safe) }
                bridge.onToast("Inserted $safe row(s)")
            }
        },
        onInsertColsCount = { rng, cnt ->
            if (bridge.onGuardEditable()) {
                val safe = cnt.coerceIn(1, 99)
                bridge.lastInsertColCounts[currentSheet.id] = safe
                bridge.mutateSheet { it.insertColsAt(rng.first, safe) }
                bridge.onToast("Inserted $safe column(s)")
            }
        },
        onSetRowHeightRange = { rng, h ->
            if (bridge.onGuardEditable()) {
                val safeH = h.coerceIn(16f, 140f)
                bridge.mutateSheet { s ->
                    val updates = rng.associateWith { safeH }
                    s.copy(rowHeightsDp = s.rowHeightsDp + updates)
                }
            }
        },
        onSetColWidthRange = { rng, w ->
            if (bridge.onGuardEditable()) {
                val safeW = w.coerceIn(36f, 280f)
                bridge.mutateSheet { s ->
                    val updates = rng.associateWith { safeW }
                    s.copy(colWidthsDp = s.colWidthsDp + updates)
                }
            }
        },
        onAutoFitColRange = { rng ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { s ->
                    var next = s
                    for (cc in rng) next = next.autoFitCol(cc)
                    next
                }
                bridge.onToast("Auto-fitted column(s)")
            }
        },
        onSortCol = { col, asc ->
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { it.sortByColumn(col, asc) }
                bridge.onToast(if (asc) "Sorted ${wsColLetter(col)} A–Z" else "Sorted ${wsColLetter(col)} Z–A")
            }
        },
        onPasteSelection = {
            if (bridge.onGuardEditable()) {
                bridge.mutateSheet { s ->
                    val nc = s.cells.toMutableMap()
                    val ns = s.styles.toMutableMap()
                    bridge.selectedCellRange?.cellKeys()?.forEach { k ->
                        if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                        bridge.clipboardStyle?.let { ns[k] = it }
                    }
                    bridge.selectedRowRange?.forEach { rr ->
                        for (cc in 0 until s.effectiveColCount().coerceAtMost(20)) {
                            val k = wsCellKey(rr, cc)
                            if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { ns[k] = it }
                        }
                    }
                    bridge.selectedColRange?.forEach { cc ->
                        for (rr in 0 until s.effectiveRowCount().coerceAtMost(40)) {
                            val k = wsCellKey(rr, cc)
                            if (bridge.clipboardVal.isNotEmpty()) nc[k] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { ns[k] = it }
                        }
                    }
                    s.copy(cells = nc, styles = ns)
                }
                bridge.onToast("Pasted across selection")
            }
        },
        onClearSelectionCells = {
            if (bridge.onGuardEditable()) {
                val cellRange = bridge.selectedCellRange
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                bridge.mutateSheet { s ->
                    when {
                        bridge.selectAll -> s.copy(cells = emptyMap())
                        cellRange != null -> s.clearCellRange(cellRange)
                        rowRange != null -> s.clearRowRange(rowRange)
                        colRange != null -> s.clearColRange(colRange)
                        else -> s
                    }
                }
                bridge.onSetFormulaText("")
                bridge.onToast("Cleared selection")
            }
        },
        onDeleteSelectionRange = {
            if (bridge.onGuardEditable()) {
                val rowRange = bridge.selectedRowRange
                val colRange = bridge.selectedColRange
                when {
                    rowRange != null -> {
                        bridge.mutateSheet { it.deleteRowRange(rowRange) }
                        bridge.onSetSelectedRowRange(null)
                        bridge.onToast("Deleted selected row(s)")
                    }
                    colRange != null -> {
                        bridge.mutateSheet { it.deleteColRange(colRange) }
                        bridge.onSetSelectedColRange(null)
                        bridge.onToast("Deleted selected column(s)")
                    }
                }
            }
        },
        onClearSelectionMode = {
            bridge.onSetSelectedRowRange(null); bridge.onSetSelectedColRange(null)
            bridge.onSetSelectedCellRange(null); bridge.onSetSelectAll(false)
        },
        onToast = bridge.onToast
    )
}

// English: Shared critically damped spring so rolling down/up reverses velocity seamlessly without abrupt stops.
private val WsRollDeckSpringSpec = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 340f,
    visibilityThreshold = 0.001f
)

// English: Smooth height-clipped roll-down/roll-up container with zero alpha ghosting,
// supporting both 1:1 scroll-linked scrubbing (zero lag) and velocity-preserving spring settle.
@Composable
internal fun WsSmoothRollDownDeck(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    isScrubbing: Boolean = false,
    scrubFraction: (() -> Float)? = null,
    content: @Composable () -> Unit
) {
    val anim = remember { Animatable(if (expanded) 1f else 0f) }
    val latestScrubFraction = androidx.compose.runtime.rememberUpdatedState(scrubFraction)
    LaunchedEffect(isScrubbing, expanded) {
        val reader = latestScrubFraction.value
        if (isScrubbing && reader != null) {
            snapshotFlow { (latestScrubFraction.value?.invoke() ?: if (expanded) 1f else 0f).coerceIn(0f, 1f) }
                .collect { target ->
                    anim.snapTo(target)
                }
        } else {
            val target = if (expanded) 1f else 0f
            if (kotlin.math.abs(anim.value - target) > 0.001f) {
                anim.animateTo(target, WsRollDeckSpringSpec)
            } else {
                anim.snapTo(target)
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                // English: Reading anim.value solely inside layout phase avoids recomposing deck children on every frame.
                val clamped = anim.value.coerceIn(0f, 1f)
                val visibleHeight = (placeable.height * clamped).roundToInt().coerceIn(0, placeable.height)
                layout(placeable.width, visibleHeight) {
                    // English: Skip placement at 0 height so collapsed bars take no taps/draws while staying warm for fluid reveal.
                    if (visibleHeight > 0) {
                        placeable.placeRelative(0, visibleHeight - placeable.height)
                    }
                }
            }
            .graphicsLayer {
                // English: Keep the layer composited smoothly offscreen while animating vertically.
                clip = true
            }
    ) {
        content()
    }
}

@Composable
private fun WsSheetsBottomBarSection(bridge: WsSheetsHostBridge) {
    val sheets = bridge.sheets
    val p = bridge.palette
    // English: Keep sheet tabs and the sleek pull handle ALWAYS visible; only roll down/up the deck below the sheet tabs.
    val isBottomDeckExpanded = bridge.isImeOpen || bridge.bottomChromeVisible
    val isBottomDeckScrubbing = !bridge.isImeOpen && bridge.isBottomChromeScrubbing
    val idleChevronRotation by animateFloatAsState(
        targetValue = if (isBottomDeckExpanded) 0f else 180f,
        animationSpec = WsRollDeckSpringSpec,
        label = "ws_bottom_handle_chevron"
    )

    // Sleek pull handle anchored directly above the always-visible sheet tab strip
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
            .background(p.inputBg.copy(alpha = 0.96f))
            .border(width = 0.5.dp, color = p.inputBorder.copy(alpha = 0.65f))
            .testTag("bottom_dock_rolldown_handle")
            .semantics {
                contentDescription = if (bridge.bottomChromeVisible) "Collapse bottom deck" else "Expand bottom deck"
            }
            .clickable { bridge.setBottomChromeExpanded(!bridge.bottomChromeVisible) }
            .pointerInput(Unit) {
                var accumulatedDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDrag += dragAmount
                        if (accumulatedDrag > 12f && bridge.bottomChromeVisible) {
                            bridge.setBottomChromeExpanded(false)
                            accumulatedDrag = 0f
                        } else if (accumulatedDrag < -12f && !bridge.bottomChromeVisible) {
                            bridge.setBottomChromeExpanded(true)
                            accumulatedDrag = 0f
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (!bridge.bottomChromeVisible) p.themeAccent.copy(alpha = 0.90f)
                        else p.textSecondary.copy(alpha = 0.42f)
                    )
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = if (!bridge.bottomChromeVisible) p.themeAccent else p.textSecondary.copy(alpha = 0.72f),
                modifier = Modifier
                    .size(13.dp)
                    .graphicsLayer {
                        // English: Reading bottomChromeFraction inside graphicsLayer avoids recomposing the entire tab strip per scroll frame.
                        rotationZ = if (isBottomDeckScrubbing) {
                            (1f - bridge.bottomChromeFraction.coerceIn(0f, 1f)) * 180f
                        } else {
                            idleChevronRotation
                        }
                    }
            )
        }
    }

    // English: Sheet tabs stay ALWAYS visible right beneath the pull handle so users can switch sheets effortlessly even when scrolled down.
    WsSheetTabStrip(
        sheets = sheets,
        activeIndex = bridge.activeSheetIndex,
        onSelectSheet = bridge::selectSheetTab,
        onAddSheet = {
            bridge.onCommitPendingCell()
            val nextNum = sheets.size + 1
            val created = WsSheetData("s_${System.currentTimeMillis()}_$nextNum", "Sheet$nextNum")
            bridge.markSheetHydrated(created.id)
            sheets.add(created)
            bridge.onSetActiveSheetIndex(sheets.lastIndex)
            bridge.formulaOriginSheetIndex = sheets.lastIndex
            bridge.onSetSelectedRowRange(null)
            bridge.onSetSelectedColRange(null)
            bridge.onSetSelectedCellRange(null)
            bridge.onSetSelectAll(false)
            bridge.onSetFormulaText("")
            bridge.pushWorkbook(structuralChange = true)
        },
        onRenameSheet = bridge.onOpenRenameSheetDialog,
        onDuplicateSheet = { idx ->
            if (idx !in sheets.indices) return@WsSheetTabStrip
            bridge.ensureSheetHydrated(idx)
            val src = sheets.getOrNull(idx) ?: return@WsSheetTabStrip
            val copySheet = src.copy(id = "dup_${System.currentTimeMillis()}_${sheets.size}", name = "${src.name} Copy")
            bridge.markSheetHydrated(copySheet.id)
            sheets.add(copySheet)
            bridge.onSetActiveSheetIndex(sheets.lastIndex)
            bridge.formulaOriginSheetIndex = sheets.lastIndex
            bridge.pushWorkbook(structuralChange = true)
        },
        onDeleteSheet = { idx ->
            if (idx in sheets.indices && sheets.size > 1) {
                val removed = sheets.removeAt(idx)
                bridge.removeSheetHydration(removed.id)
                val safeIdx = idx.coerceIn(0, sheets.lastIndex)
                bridge.ensureSheetHydrated(safeIdx)
                bridge.onSetActiveSheetIndex(safeIdx)
                bridge.formulaOriginSheetIndex = safeIdx
                bridge.pushWorkbook(structuralChange = true)
            }
        },
        onSetSheetTabColor = { idx, hex ->
            val target = sheets.getOrNull(idx) ?: return@WsSheetTabStrip
            sheets[idx] = target.copy(tabColorHex = hex)
            bridge.pushWorkbook(structuralChange = true)
            bridge.onToast(if (hex == null) "Tab color reset" else "Tab color updated")
        },
        onMoveSheet = { fromIdx, toIdx ->
            if (fromIdx in sheets.indices && toIdx in sheets.indices && fromIdx != toIdx) {
                val curId = sheets.getOrNull(bridge.activeSheetIndex)?.id ?: return@WsSheetTabStrip
                val moved = sheets.removeAt(fromIdx)
                sheets.add(toIdx, moved)
                val nextIdx = sheets.indexOfFirst { it.id == curId }.coerceAtLeast(0)
                bridge.onSetActiveSheetIndex(nextIdx)
                bridge.formulaOriginSheetIndex = nextIdx
                bridge.pushWorkbook(structuralChange = true)
            }
        }
    )

    // English: Roll down/up only the status bar & Alt shortcut deck smoothly beneath the Sheet Tabs in 1:1 sync with scroll.
    WsSmoothRollDownDeck(
        expanded = isBottomDeckExpanded,
        isScrubbing = isBottomDeckScrubbing,
        scrubFraction = { bridge.bottomChromeFraction }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            WsSmoothRollDownDeck(expanded = bridge.stickyAlt) {
                WsDesktopShortcutStrip(bridge = bridge)
            }

            // Isolate edit-key visibility and status text checks via derivedStateOf so sheet tabs don't recompose on every cell tap
            val sheetsShowEditKeys by remember(bridge) {
                derivedStateOf {
                    val editingAny = bridge.isInlineEditing || bridge.isFormulaBarFocused
                    val origCellVal = if (editingAny) {
                        bridge.sheets.getOrElse(bridge.originSheetIndex) { bridge.currentSheet }.cells[bridge.editingTargetKey].orEmpty()
                    } else {
                        bridge.currentSheet.cells[bridge.selectedKey].orEmpty()
                    }
                    editingAny ||
                        bridge.isImeOpen ||
                        bridge.formulaText != origCellVal ||
                        bridge.selectedRowRange != null ||
                        bridge.selectedColRange != null ||
                        bridge.selectedCellRange != null ||
                        bridge.selectAll ||
                        bridge.sheetFormatPainterStyle != null ||
                        bridge.isSheetContextMenuOpen ||
                        bridge.stickyAlt
                }
            }
            val liveStatus by remember(bridge) { derivedStateOf { bridge.liveSelectionStatus } }

            val isSingleCellActive by remember(bridge) {
                derivedStateOf {
                    !bridge.selectAll &&
                        bridge.selectedRowRange == null &&
                        bridge.selectedColRange == null &&
                        (bridge.selectedCellRange == null || bridge.selectedCellRange?.isSingleCell == true)
                }
            }

            WsStatusBar(
                statusText = liveStatus,
                viewMode = bridge.viewMode,
                zoomPercent = bridge.zoomPercent,
                onSetViewMode = bridge.onSetViewMode,
                onZoomChange = bridge.onSetZoomPercent,
                showEditKeys = sheetsShowEditKeys,
                onEscKey = bridge.onPerformEscKey,
                onTabKey = bridge.onPerformTabKey,
                showModifierKeys = true,
                altActive = bridge.stickyAlt,
                onToggleAlt = bridge.onToggleStickyAlt,
                showImeActions = bridge.isImeOpen,
                canUndo = bridge.canUndo,
                canRedo = bridge.canRedo,
                onUndo = bridge.onUndoAction,
                onRedo = bridge.onRedoAction,
                onSearch = bridge.onSearchAction,
                openTabsCount = bridge.openTabsCount,
                onOpenTabsDrawer = bridge.onOpenTabsDrawer,
                isBottomChromeHidden = !bridge.bottomChromeVisible,
                onRevealBottomChrome = { bridge.setBottomChromeExpanded(true) },
                showKeyboardToggle = isSingleCellActive,
                isKeyboardOpen = bridge.isImeOpen,
                onToggleKeyboard = {
                    if (bridge.isImeOpen) {
                        bridge.keyboard?.hide()
                        bridge.focusManager.clearFocus()
                    } else if (bridge.onGuardEditable()) {
                        bridge.editingTargetRow = bridge.selectedRow
                        bridge.editingTargetCol = bridge.selectedCol
                        bridge.onSetIsFormulaBarFocused(false)
                        bridge.onSetIsInlineEditing(true)
                        bridge.keyboard?.show()
                    }
                }
            )
        }
    }
}

// Translucent desktop Alt KeyTips chord bar above WsStatusBar (tap chip or type Alt letter on soft/hardware keyboard)
@Composable
private fun WsDesktopShortcutStrip(bridge: WsSheetsHostBridge) {
    val p = bridge.palette
    val items: List<Pair<Char, String>> = if (bridge.altKeyTipTab == null) {
        listOf(
            'F' to "File",
            'H' to "Home",
            'N' to "Insert",
            'D' to "Draw",
            'P' to "Layout",
            'M' to "Formulas",
            'A' to "Data",
            'R' to "Review",
            'W' to "View",
            '=' to "AutoSum"
        )
    } else {
        when (bridge.altKeyTipTab) {
            WsSheetsRibbonTab.HOME -> listOf(
                'X' to "Cut", 'C' to "Copy", 'V' to "Paste", 'B' to "Bold", 'I' to "Italic",
                'U' to "Undl", 'S' to "Strike", 'W' to "Wrap", 'M' to "Merge", 'A' to "AutoSum", 'G' to "Borders"
            )
            WsSheetsRibbonTab.INSERT -> listOf(
                'P' to "Picture", 'L' to "Link", 'K' to "Comment", 'T' to "Text Box", 'F' to "fx"
            )
            WsSheetsRibbonTab.PAGE_LAYOUT -> listOf(
                'O' to "Orient", 'B' to "Break", 'S' to "Setup", 'P' to "Print"
            )
            WsSheetsRibbonTab.FORMULAS -> listOf(
                'U' to "AutoSum", 'F' to "fx", 'S' to "Formulas", 'N' to "Names"
            )
            WsSheetsRibbonTab.DATA -> listOf(
                'A' to "Sort A–Z", 'Z' to "Sort Z–A", 'F' to "Filter", 'V' to "Valid"
            )
            WsSheetsRibbonTab.REVIEW -> listOf(
                'C' to "Comment", 'P' to "Protect"
            )
            WsSheetsRibbonTab.VIEW -> listOf(
                'N' to "Normal", 'I' to "PgBreak", 'F' to "Freeze", 'G' to "Grid", 'H' to "Heads"
            )
            else -> emptyList()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.surfaceBg.copy(alpha = 0.94f))
            .border(0.5.dp, p.divider)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .testTag("ws_desktop_shortcut_strip"),
        horizontalArrangement = Arrangement.spacedBy((-4).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val headerLabel = if (bridge.altKeyTipTab != null) {
            "Alt → ${bridge.altKeyTipTab?.label}"
        } else {
            "Alt KeyTips"
        }
        Text(
            text = headerLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = p.themeAccent,
            maxLines = 1,
            modifier = Modifier.padding(end = 6.dp)
        )
        if (bridge.altKeyTipTab != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.inputBg)
                    .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                    .clickable { bridge.altKeyTipTab = null }
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "← Tabs",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textSecondary
                )
            }
        }
        items.forEach { (keyChar, label) ->
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(7.dp))
                    .background(p.inputBg)
                    .border(0.65.dp, p.inputBorder, RoundedCornerShape(7.dp))
                    .clickable { bridge.executeAltKeyTip(keyChar) }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("ws_shortcut_chip_$keyChar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(p.themeAccent.copy(alpha = 0.18f))
                        .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = keyChar.toString(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = p.themeAccent,
                        maxLines = 1
                    )
                }
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

private fun wsKeyToShortcutChar(key: Key): Char? = when (key) {
    Key.A -> 'A'; Key.B -> 'B'; Key.C -> 'C'; Key.D -> 'D'; Key.E -> 'E'
    Key.F -> 'F'; Key.G -> 'G'; Key.H -> 'H'; Key.I -> 'I'; Key.J -> 'J'
    Key.K -> 'K'; Key.L -> 'L'; Key.M -> 'M'; Key.N -> 'N'; Key.O -> 'O'
    Key.P -> 'P'; Key.Q -> 'Q'; Key.R -> 'R'; Key.S -> 'S'; Key.T -> 'T'
    Key.U -> 'U'; Key.V -> 'V'; Key.W -> 'W'; Key.X -> 'X'; Key.Y -> 'Y'
    Key.Z -> 'Z'; Key.Equals -> '='
    else -> null
}
