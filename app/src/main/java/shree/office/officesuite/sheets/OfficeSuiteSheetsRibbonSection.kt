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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import coil.compose.AsyncImage
import shree.office.engine.FormulaEngine
import shree.office.model.RibbonDockPosition
import shree.office.model.SheetWorkbook
import shree.office.model.SuiteRibbonConfig
import shree.office.engine.PrintEngine
import shree.office.ui.components.WsAiFloatingFab
import shree.office.ui.components.twoFingerPinchZoom
import kotlin.math.roundToInt


@Composable
internal fun WsSheetsRibbonSection(bridge: WsSheetsHostBridge) {
    // Derive active sheet and style cleanly so moving between similarly styled cells skips ribbon recomposition
    val currentSheet by remember(bridge) { derivedStateOf { bridge.currentSheet } }
    val activeStyle by remember(bridge) { derivedStateOf { bridge.selectedStyle } }
    val sheets = bridge.sheets

    AnimatedContent(
        targetState = bridge.sheetsTab,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "ws_sheets_ribbon_switch"
    ) { currentRibbon ->
        WsSheetsRibbon(
            tab = currentRibbon,
            ribbonConfig = bridge.excelRibbonConfig,
            activeStyle = activeStyle,
            activeDrawTool = bridge.activeDrawTool,
            pageSetup = bridge.pageSetup,
            showGridlines = currentSheet.showGridlines,
            showHeadings = currentSheet.showHeadings,
            showFormulas = bridge.showFormulas,
            hasFilter = currentSheet.hasFilter,
            isProtected = currentSheet.isProtected,
            formatPainterActive = bridge.sheetFormatPainterStyle != null,
            namedRanges = currentSheet.namedRanges,
            onPasteMode = { mode ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    val nextCells = s.cells.toMutableMap()
                    val nextStyles = s.styles.toMutableMap()
                    when (mode) {
                        "ALL" -> {
                            if (bridge.clipboardVal.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardVal
                            bridge.clipboardStyle?.let { nextStyles[bridge.selectedKey] = it }
                        }
                        "VALUES" -> {
                            if (bridge.clipboardComputed.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardComputed
                        }
                        "FORMULAS" -> {
                            if (bridge.clipboardVal.isEmpty()) nextCells.remove(bridge.selectedKey) else nextCells[bridge.selectedKey] = bridge.clipboardVal
                        }
                        "FORMAT" -> {
                            bridge.clipboardStyle?.let { nextStyles[bridge.selectedKey] = it }
                        }
                    }
                    s.copy(cells = nextCells, styles = nextStyles)
                }
                bridge.onSetFormulaText(sheets[bridge.activeSheetIndex].cells[bridge.selectedKey].orEmpty())
                bridge.onToast("Pasted ($mode)")
            },
            onCut = {
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val raw = currentSheet.cells[bridge.selectedKey].orEmpty()
                bridge.onSetClipboard(raw, bridge.evaluatedValues[bridge.selectedKey] ?: raw, currentSheet.styles[bridge.selectedKey])
                bridge.mutateSheet { it.copy(cells = it.cells - bridge.selectedKey) }
                bridge.onSetFormulaText("")
            },
            onCopy = {
                val rng = bridge.selectedCellRange?.takeUnless { it.isSingleCell }
                if (rng != null) {
                    bridge.onCopyCellRangeToClipboard(rng)
                } else {
                    val raw = currentSheet.cells[bridge.selectedKey].orEmpty()
                    val comp = bridge.evaluatedValues[bridge.selectedKey] ?: raw
                    bridge.onSetClipboard(raw, comp, currentSheet.styles[bridge.selectedKey])
                    bridge.clipboardManager.setText(AnnotatedString(comp))
                    bridge.onToast("Copied ${bridge.selectedKey}")
                }
            },
            onToggleFormatPainter = {
                if (bridge.sheetFormatPainterStyle != null) {
                    bridge.onSetSheetFormatPainterStyle(null)
                    bridge.onToast("Format Painter canceled")
                } else {
                    bridge.onSetSheetFormatPainterStyle(currentSheet.styles[bridge.selectedKey] ?: WsCellStyle())
                    bridge.onToast("Format Painter ready — tap a cell to apply")
                }
            },
            onUpdateStyle = { transform ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    val next = s.styles.toMutableMap()
                    val cellRange = bridge.selectedCellRange
                    val rowRange = bridge.selectedRowRange
                    val colRange = bridge.selectedColRange
                    val targets = when {
                        bridge.selectAll -> {
                            val maxR = minOf(maxOf(s.effectiveRowCount(), 45), 80)
                            val maxC = minOf(maxOf(s.effectiveColCount(), 16), 26)
                            buildSet {
                                addAll(s.cells.keys)
                                addAll(s.styles.keys)
                                for (rr in 0 until maxR) {
                                    for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                }
                            }
                        }
                        cellRange != null -> cellRange.cellKeys()
                        rowRange != null -> {
                            val maxC = maxOf(s.effectiveColCount(), 16)
                            buildSet {
                                for (rr in rowRange) {
                                    for (cc in 0 until maxC) add(wsCellKey(rr, cc))
                                }
                                s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.forEach(::add)
                                s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.forEach(::add)
                            }
                        }
                        colRange != null -> {
                            val maxR = maxOf(s.effectiveRowCount(), 45)
                            buildSet {
                                for (cc in colRange) {
                                    for (rr in 0 until maxR) add(wsCellKey(rr, cc))
                                }
                                s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.forEach(::add)
                                s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.forEach(::add)
                            }
                        }
                        else -> setOf(bridge.selectedKey)
                    }
                    targets.forEach { key ->
                        val cur = next[key] ?: WsCellStyle()
                        next[key] = cur.transform()
                    }
                    s.copy(styles = next)
                }
            },
            onMergeAction = { act ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                val maxC = (currentSheet.effectiveColCount() - 1).coerceAtLeast(0)
                val normRange = bridge.selectedCellRange?.normalized()?.takeUnless { it.isSingleCell }
                bridge.mutateSheet { s ->
                    when {
                        act == "UNMERGE" -> {
                            if (normRange != null) {
                                s.copy(merged = s.merged.filterNot { m ->
                                    m.startRow <= normRange.endRow && m.endRow >= normRange.startRow &&
                                        m.startCol <= normRange.endCol && m.endCol >= normRange.startCol
                                })
                            } else {
                                s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) })
                            }
                        }
                        normRange != null -> s.mergeCellRange(normRange, centerAlign = act == "MERGE_CENTER")
                        act == "MERGE_CENTER" || act == "MERGE_ACROSS" -> {
                            val region = WsMergedRegion(bridge.selectedRow, bridge.selectedCol, bridge.selectedRow, (bridge.selectedCol + 1).coerceAtMost(maxC))
                            val st = s.styles.toMutableMap()
                            val cur = st[bridge.selectedKey] ?: WsCellStyle()
                            st[bridge.selectedKey] = if (act == "MERGE_CENTER") cur.copy(hAlign = WsHAlign.CENTER) else cur
                            s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) } + region, styles = st)
                        }
                        act == "MERGE_BLOCK" -> {
                            val region = WsMergedRegion(bridge.selectedRow, bridge.selectedCol, (bridge.selectedRow + 1).coerceAtMost(maxR), (bridge.selectedCol + 1).coerceAtMost(maxC))
                            s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) } + region)
                        }
                        else -> s.copy(merged = s.merged.filterNot { it.contains(bridge.selectedRow, bridge.selectedCol) })
                    }
                }
                bridge.onToast(if (act == "UNMERGE") "Unmerged" else "Cells merged")
            },
            onInsertFunction = { if (bridge.onGuardEditable()) bridge.onInsertFormulaHelper(it) },
            onCondRule = { ruleType ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { s ->
                    if (ruleType == null) s.copy(condRules = emptyList())
                    else s.copy(condRules = s.condRules + WsCondRule(ruleType, colIndex = -1, threshold = 100.0))
                }
                bridge.onToast(if (ruleType == null) "Conditional rules cleared" else "Applied ${ruleType.label}")
            },
            onFormatTable = { hBg, hFg, sBg ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { it.applyFormattedTable(hBg, hFg, sBg) }
                bridge.onToast("Formatted as Table")
            },
            onInsertAction = { act ->
                when {
                    act == "PIVOT" -> {
                        val labelCol = (bridge.selectedCol - 1).coerceAtLeast(0)
                        val pivot = currentSheet.buildPivotSheet("Pivot_${sheets.size}", labelCol, bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(pivot)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Created Pivot sheet")
                    }
                    act == "TABLE" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet { it.applyFormattedTable(Color(0xFF107C41), Color.White, Color(0xFFE6F4EA)) }
                        bridge.onToast("Table formatted with filter")
                    }
                    act == "PICTURE_PICK" -> if (bridge.onGuardEditable()) bridge.onPickPicture()
                    act.startsWith("SHAPE:") -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val kind = act.removePrefix("SHAPE:")
                        bridge.mutateSheet { it.copy(shapes = it.shapes + WsFloatingShape("sh_${System.currentTimeMillis()}", kind, kind)) }
                        bridge.onToast("Inserted $kind")
                    }
                    act == "SLICER" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val wasOn = currentSheet.slicerColumn == bridge.selectedCol
                        bridge.mutateSheet { it.copy(slicerColumn = if (it.slicerColumn == bridge.selectedCol) null else bridge.selectedCol) }
                        bridge.onToast(if (wasOn) "Slicer removed" else "Slicer added for Col ${wsColLetter(bridge.selectedCol)}")
                    }
                    act == "SPARKLINE" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val pts = (0 until bridge.selectedCol).mapNotNull { cc ->
                            (bridge.evaluatedValues[wsCellKey(bridge.selectedRow, cc)] ?: currentSheet.cells[wsCellKey(bridge.selectedRow, cc)])?.toFloatOrNull()
                        }.ifEmpty { listOf(10f, 25f, 18f, 32f, 28f, 45f) }
                        bridge.mutateSheet { it.copy(sparklines = it.sparklines + (bridge.selectedKey to pts)) }
                        bridge.onToast("Sparkline added in ${bridge.selectedKey}")
                    }
                    act == "CTRL_BUTTON" || act == "CTRL_SLIDER" || act == "CTRL_SPIN" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val kind = act.removePrefix("CTRL_")
                        bridge.mutateSheet { it.copy(formControls = it.formControls + WsFormControl("fc_${System.currentTimeMillis()}", kind, bridge.selectedKey, "$kind → ${bridge.selectedKey}")) }
                        bridge.onToast("$kind linked to ${bridge.selectedKey}")
                    }
                    act == "CHECKBOX" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet { s ->
                            val togglingOff = bridge.selectedKey in s.checkboxes
                            val nextChecks = if (togglingOff) s.checkboxes - bridge.selectedKey else s.checkboxes + bridge.selectedKey
                            val nextCells = if (!togglingOff && s.cells[bridge.selectedKey].isNullOrBlank()) s.cells + (bridge.selectedKey to "FALSE") else s.cells
                            s.copy(checkboxes = nextChecks, cells = nextCells)
                        }
                    }
                    act == "LINK" -> if (bridge.onGuardEditable()) bridge.onOpenLinkDialog(null)
                    act == "COMMENT" -> if (bridge.onGuardEditable()) bridge.onOpenCommentDialog(bridge.selectedKey)
                    act == "TEXTBOX" -> if (bridge.onGuardEditable()) bridge.onOpenTextBoxDialog()
                    act == "HEADER_FOOTER" -> if (bridge.onGuardEditable()) bridge.onOpenHeaderFooterDialog()
                    act == "EQUATION" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.onSetFormulaText("=SQRT(A1^2+B1^2)")
                        bridge.onSetIsInlineEditing(true)
                    }
                }
            },
            onInsertChart = { cType ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val chart = currentSheet.buildChartFromColumn(cType, bridge.selectedCol, bridge.evaluatedValues)
                bridge.mutateSheet { it.copy(charts = it.charts + chart) }
                bridge.onToast("${cType.label} chart created")
            },
            onInsertSymbol = { sym ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.onSetFormulaText(bridge.formulaText + sym)
                bridge.onCommitPendingCell()
                bridge.onToast("Inserted $sym")
            },
            onSelectDrawTool = bridge.onSetActiveDrawTool,
            onUpdatePageSetup = { transform -> bridge.mutatePageSetup(transform) },
            onOpenPageSetupDialog = bridge.onOpenPageSetupDialog,
            onOpenPrintPreview = { bridge.onCommitPendingCell(); bridge.onOpenPrintPreview() },
            onPageBreakOp = { op ->
                when (op) {
                    "INSERT" -> { bridge.mutatePageSetup { it.copy(pageBreaks = it.pageBreaks + bridge.selectedRow) }; bridge.onSetViewMode(WsSheetViewMode.PAGE_BREAK); bridge.onToast("Page break at row ${bridge.selectedRow + 1}") }
                    "REMOVE" -> { bridge.mutatePageSetup { it.copy(pageBreaks = it.pageBreaks - bridge.selectedRow, colPageBreaks = it.colPageBreaks - bridge.selectedCol) }; bridge.onToast("Break removed") }
                    "RESET" -> { bridge.mutatePageSetup { it.copy(pageBreaks = emptySet(), colPageBreaks = emptySet()) }; bridge.onToast("All breaks reset") }
                }
            },
            onPrintAreaOp = { set ->
                val area = bridge.selectedCellRange?.takeUnless { it.isSingleCell }?.formatRef()
                    ?: bridge.selectedRowRange?.let { "A${it.first + 1}:${wsColLetter((currentSheet.effectiveColCount() - 1).coerceAtLeast(0))}${it.last + 1}" }
                    ?: bridge.selectedColRange?.let { "${wsColLetter(it.first)}1:${wsColLetter(it.last)}${currentSheet.effectiveRowCount()}" }
                    ?: "A1:${bridge.selectedKey}"
                bridge.mutatePageSetup { it.copy(printArea = if (set) area else null) }
                bridge.onToast(if (set) "Print Area: $area" else "Print Area cleared")
            },
            onToggleGridlines = { bridge.mutateSheet { it.copy(showGridlines = !it.showGridlines) } },
            onToggleHeadings = { bridge.mutateSheet { it.copy(showHeadings = !it.showHeadings) } },
            onToggleShowFormulas = {
                val next = !bridge.showFormulas
                bridge.onSetShowFormulas(next)
                bridge.onToast(if (next) "Showing formulas" else "Showing values")
            },
            onFormulaAction = { act ->
                when {
                    act == "PICK_FUNCTION" -> bridge.onOpenFunctionPicker()
                    act == "NAME_MANAGER" -> if (bridge.onGuardEditable()) bridge.onOpenNameManager()
                    act.startsWith("USE_NAME:") -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val n = act.removePrefix("USE_NAME:")
                        bridge.onSetFormulaText(if (bridge.formulaText.isEmpty()) "=$n" else "${bridge.formulaText}$n")
                        bridge.onSetIsInlineEditing(true)
                    }
                    act == "CREATE_FROM_HEADERS" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val added = mutableMapOf<String, String>()
                        val colLimit = currentSheet.effectiveColCount()
                        for (c in 0 until colLimit) {
                            val h = currentSheet.cells[wsCellKey(0, c)]?.trim()?.replace(" ", "_")
                            if (!h.isNullOrBlank() && h.first().isLetter()) {
                                added[h] = "${wsColLetter(c)}2:${wsColLetter(c)}20"
                            }
                        }
                        bridge.mutateSheet { it.copy(namedRanges = it.namedRanges + added) }
                        bridge.onToast("Created ${added.size} named range(s)")
                    }
                    act == "TRACE_PREC" -> {
                        val precs = wsExtractPrecedents(currentSheet.cells[bridge.selectedKey].orEmpty())
                        bridge.onSetTracePrecedents(precs)
                        bridge.onToast(if (precs.isEmpty()) "No precedents for ${bridge.selectedKey}" else "Tracing ${precs.size} precedent(s)")
                    }
                    act == "TRACE_DEP" -> {
                        val deps = currentSheet.findDependents(bridge.selectedKey)
                        bridge.onSetTraceDependents(deps)
                        bridge.onToast(if (deps.isEmpty()) "No dependents for ${bridge.selectedKey}" else "Tracing ${deps.size} dependent(s)")
                    }
                    act == "CLEAR_TRACE" -> {
                        bridge.onSetTracePrecedents(emptySet())
                        bridge.onSetTraceDependents(emptySet())
                        bridge.onToast("Trace highlights cleared")
                    }
                    act == "CHECK_ERRORS" -> bridge.onOpenErrorCheckDialog()
                    act == "EVALUATE" -> bridge.onOpenEvaluateDialog()
                }
            },
            onSortColumn = { asc ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                bridge.mutateSheet { it.sortByColumn(bridge.selectedCol, asc) }
                bridge.onToast(if (asc) "Sorted ${wsColLetter(bridge.selectedCol)} A–Z" else "Sorted ${wsColLetter(bridge.selectedCol)} Z–A")
            },
            onToggleFilter = {
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                val targetHeader = currentSheet.detectBestFilterHeaderRow(bridge.selectedRow)
                val enabling = !currentSheet.hasFilter
                bridge.mutateSheet { s ->
                    s.copy(
                        hasFilter = enabling,
                        filterHeaderRow = if (enabling) targetHeader else 0,
                        filterColumn = null,
                        filterValue = null,
                        filterQuery = null
                    )
                }
                if (enabling) {
                    bridge.onToast("AutoFilter added on Row ${targetHeader + 1}")
                }
            },
            onDataAction = { act ->
                when (act) {
                    "IMPORT_CSV" -> bridge.onImportFile()
                    "CLEAR_FILTERS" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet {
                            it.copy(
                                filterColumn = null,
                                filterValue = null,
                                filterQuery = null,
                                advancedFilters = emptyList(),
                                slicerColumn = null
                            )
                        }
                        bridge.onToast("Filters cleared")
                    }
                    "REAPPLY_FILTER" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet { it.copy(hasFilter = true) }
                        bridge.onToast("Filters reapplied")
                    }
                    "ADVANCED_FILTER" -> if (bridge.onGuardEditable()) bridge.onOpenAdvFilterDialog()
                    "TEXT_TO_COLS" -> if (bridge.onGuardEditable()) bridge.onOpenTextToColsDialog()
                    "FLASH_FILL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val (next, cnt) = currentSheet.flashFillColumn(bridge.selectedCol)
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Flash filled $cnt row(s)") }
                        else bridge.onToast("Add 1 example in ${bridge.selectedKey} beside source column")
                    }
                    "REMOVE_DUPES" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val (next, cnt) = currentSheet.removeDuplicateRows()
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Removed $cnt duplicate row(s)") }
                        else bridge.onToast("No duplicate rows found")
                    }
                    "VALIDATION" -> if (bridge.onGuardEditable()) bridge.onOpenValidationDialog()
                    "GOAL_SEEK" -> if (bridge.onGuardEditable()) bridge.onOpenGoalSeekDialog()
                    "FORECAST" -> {
                        val fc = currentSheet.buildForecastSheet("Forecast_${sheets.size}", bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(fc)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Forecast sheet created")
                    }
                    "GROUP" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val cRng = bridge.selectedColRange
                        if (cRng != null) {
                            bridge.mutateSheet { it.copy(groupedCols = it.groupedCols + cRng.toSet(), colGroupCollapsed = false) }
                            bridge.onToast("Grouped columns ${wsColLetter(cRng.first)}–${wsColLetter(cRng.last)}")
                        } else {
                            val maxR = (currentSheet.effectiveRowCount() - 1).coerceAtLeast(0)
                            val rRng = bridge.selectedRowRange ?: (bridge.selectedRow..(bridge.selectedRow + 3).coerceAtMost(maxR))
                            bridge.mutateSheet { it.copy(groupedRows = it.groupedRows + rRng.toSet(), groupCollapsed = false) }
                            bridge.onToast("Grouped rows ${rRng.first + 1}–${rRng.last + 1}")
                        }
                    }
                    "UNGROUP" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val cRng = bridge.selectedColRange
                        if (cRng != null) {
                            bridge.mutateSheet { s ->
                                val next = s.groupedCols - cRng.toSet()
                                s.copy(groupedCols = next, colGroupCollapsed = if (next.isEmpty()) false else s.colGroupCollapsed)
                            }
                            bridge.onToast("Ungrouped columns")
                        } else {
                            val rRng = bridge.selectedRowRange
                            if (rRng != null) {
                                bridge.mutateSheet { s ->
                                    val next = s.groupedRows - rRng.toSet()
                                    s.copy(groupedRows = next, groupCollapsed = if (next.isEmpty()) false else s.groupCollapsed)
                                }
                                bridge.onToast("Ungrouped rows")
                            } else {
                                bridge.mutateSheet {
                                    if (it.groupedRows.isNotEmpty()) it.copy(groupedRows = emptySet(), groupCollapsed = false)
                                    else it.copy(groupedCols = emptySet(), colGroupCollapsed = false)
                                }
                                bridge.onToast("Cleared outline group")
                            }
                        }
                    }
                    "SUBTOTAL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val range = currentSheet.autoDetectRange(bridge.selectedRow, bridge.selectedCol, bridge.evaluatedValues)
                        val targetRow = (currentSheet.cells.keys.mapNotNull { wsParseCellKey(it)?.first }.maxOrNull() ?: 0) + 1
                        val key = wsCellKey(targetRow, bridge.selectedCol)
                        bridge.mutateSheet { s ->
                            s.copy(
                                cells = s.cells + (key to "=SUM($range)") + (wsCellKey(targetRow, (bridge.selectedCol - 1).coerceAtLeast(0)) to "Subtotal"),
                                styles = s.styles + (key to WsCellStyle(bold = true, borderMode = WsBorderMode.THICK_BOX, fillColor = Color(0xFFF3F4F6)))
                            )
                        }
                        bridge.onToast("Subtotal inserted at $key")
                    }
                    "SHOW_DETAIL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet { it.copy(groupCollapsed = false, colGroupCollapsed = false) }
                        bridge.onToast("Details expanded")
                    }
                    "HIDE_DETAIL" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        bridge.mutateSheet {
                            when {
                                bridge.selectedColRange != null || (it.groupedRows.isEmpty() && it.groupedCols.isNotEmpty()) ->
                                    it.copy(colGroupCollapsed = true)
                                else -> it.copy(groupCollapsed = true)
                            }
                        }
                        bridge.onToast("Grouped outline collapsed")
                    }
                    // Toggle outline collapse state instead of opening Page Setup dialog
                    "OUTLINE_SETTINGS" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val hasGroups = currentSheet.groupedRows.isNotEmpty() || currentSheet.groupedCols.isNotEmpty()
                        if (!hasGroups) {
                            bridge.onToast("Group rows or columns first to configure outline")
                        } else {
                            bridge.mutateSheet {
                                it.copy(groupCollapsed = !it.groupCollapsed, colGroupCollapsed = !it.colGroupCollapsed)
                            }
                            bridge.onToast("Outline summary toggled")
                        }
                    }
                    "STATS" -> {
                        val st = currentSheet.buildStatsSheet("Stats_${sheets.size}", bridge.selectedCol, bridge.evaluatedValues)
                        sheets.add(st)
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Descriptive Statistics sheet created")
                    }
                }
            },
            onInsertRowOrCol = { op ->
                if (op != "SHEET_INSERT" && !bridge.onGuardEditable()) return@WsSheetsRibbon
                when (op) {
                    "ROW_INSERT" -> { bridge.mutateSheet { it.insertRowAt(bridge.selectedRow) }; bridge.onToast("Inserted row") }
                    "ROW_DELETE" -> {
                        val rRng = bridge.selectedRowRange ?: (bridge.selectedRow..bridge.selectedRow)
                        bridge.mutateSheet { it.deleteRowRange(rRng) }
                        bridge.onSetSelectedRowRange(null)
                        bridge.onToast("Deleted row(s)")
                    }
                    "COL_INSERT" -> { bridge.mutateSheet { it.insertColAt(bridge.selectedCol) }; bridge.onToast("Inserted column") }
                    "COL_DELETE" -> {
                        val cRng = bridge.selectedColRange ?: (bridge.selectedCol..bridge.selectedCol)
                        bridge.mutateSheet { it.deleteColRange(cRng) }
                        bridge.onSetSelectedColRange(null)
                        bridge.onToast("Deleted column(s)")
                    }
                    "CLEAR_CELL" -> {
                        bridge.mutateSheet { s ->
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> s.cells.keys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> s.cells.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(cells = s.cells - targets)
                        }
                        bridge.onSetFormulaText("")
                    }
                    "CLEAR_FORMAT" -> {
                        bridge.mutateSheet { s ->
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> s.styles.keys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> s.styles.keys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(styles = s.styles - targets)
                        }
                        bridge.onToast("Formatting cleared")
                    }
                    "CLEAR_ALL" -> {
                        bridge.mutateSheet { s ->
                            val allKeys = (s.cells.keys + s.styles.keys + s.comments.keys)
                            val cellRange = bridge.selectedCellRange
                            val rowRange = bridge.selectedRowRange
                            val colRange = bridge.selectedColRange
                            val targets = when {
                                bridge.selectAll -> allKeys
                                cellRange != null -> cellRange.cellKeys()
                                rowRange != null -> allKeys.filter { (wsParseCellKey(it)?.first ?: -1) in rowRange }.toSet()
                                colRange != null -> allKeys.filter { (wsParseCellKey(it)?.second ?: -1) in colRange }.toSet()
                                else -> setOf(bridge.selectedKey)
                            }
                            s.copy(cells = s.cells - targets, styles = s.styles - targets, comments = s.comments - targets)
                        }
                        bridge.onSetFormulaText("")
                        bridge.onToast("Cleared content, format & notes")
                    }
                    // Generate a unique sheet name and ID to avoid collisions after sheet deletion
                    "SHEET_INSERT" -> {
                        val uniqueName = wsGenerateUniqueSheetName(sheets.map { it.name })
                        sheets.add(WsSheetData("s_${System.currentTimeMillis()}_${sheets.size}", uniqueName))
                        bridge.onSetActiveSheetIndex(sheets.lastIndex)
                        bridge.onPushWorkbook()
                        bridge.onToast("Added $uniqueName")
                    }
                }
            },
            onFillAction = { act ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                when (act) {
                    "FILL_DOWN" -> {
                        val rng = bridge.selectedCellRange?.normalized()
                        if (rng != null && rng.endRow > rng.startRow) {
                            // Fill every column of the selected range downward from its top row with relative formula shift
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                for (c in rng.startCol..rng.endCol) {
                                    val srcVal = s.cells[wsCellKey(rng.startRow, c)].orEmpty()
                                    for (r in (rng.startRow + 1)..rng.endRow) {
                                        val tk = wsCellKey(r, c)
                                        if (srcVal.isEmpty()) next.remove(tk)
                                        else next[tk] = if (srcVal.startsWith("=")) {
                                            shree.office.engine.SpreadsheetUtils.shiftFormulaReferences(srcVal, rowDelta = r - rng.startRow, colDelta = 0)
                                        } else srcVal
                                    }
                                }
                                s.copy(cells = next)
                            }
                            bridge.onToast("Filled down across ${rng.formatRef()}")
                        } else if (bridge.selectedRow <= 0) {
                            bridge.onToast("No cell above to fill from")
                        } else {
                            val aboveKey = wsCellKey(bridge.selectedRow - 1, bridge.selectedCol)
                            val aboveVal = currentSheet.cells[aboveKey].orEmpty()
                            val shifted = if (aboveVal.startsWith("=")) {
                                shree.office.engine.SpreadsheetUtils.shiftFormulaReferences(aboveVal, rowDelta = 1, colDelta = 0)
                            } else aboveVal
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                if (shifted.isEmpty()) next.remove(bridge.selectedKey) else next[bridge.selectedKey] = shifted
                                s.copy(cells = next)
                            }
                            bridge.onSetFormulaText(shifted)
                            bridge.onToast("Filled down from $aboveKey")
                        }
                    }
                    "FILL_RIGHT" -> {
                        val rng = bridge.selectedCellRange?.normalized()
                        if (rng != null && rng.endCol > rng.startCol) {
                            // Fill every row of the selected range rightward from its leftmost column with relative formula shift
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                for (r in rng.startRow..rng.endRow) {
                                    val srcVal = s.cells[wsCellKey(r, rng.startCol)].orEmpty()
                                    for (c in (rng.startCol + 1)..rng.endCol) {
                                        val tk = wsCellKey(r, c)
                                        if (srcVal.isEmpty()) next.remove(tk)
                                        else next[tk] = if (srcVal.startsWith("=")) {
                                            shree.office.engine.SpreadsheetUtils.shiftFormulaReferences(srcVal, rowDelta = 0, colDelta = c - rng.startCol)
                                        } else srcVal
                                    }
                                }
                                s.copy(cells = next)
                            }
                            bridge.onToast("Filled right across ${rng.formatRef()}")
                        } else if (bridge.selectedCol <= 0) {
                            bridge.onToast("No cell to the left to fill from")
                        } else {
                            val leftKey = wsCellKey(bridge.selectedRow, bridge.selectedCol - 1)
                            val leftVal = currentSheet.cells[leftKey].orEmpty()
                            val shifted = if (leftVal.startsWith("=")) {
                                shree.office.engine.SpreadsheetUtils.shiftFormulaReferences(leftVal, rowDelta = 0, colDelta = 1)
                            } else leftVal
                            bridge.mutateSheet { s ->
                                val next = s.cells.toMutableMap()
                                if (shifted.isEmpty()) next.remove(bridge.selectedKey) else next[bridge.selectedKey] = shifted
                                s.copy(cells = next)
                            }
                            bridge.onSetFormulaText(shifted)
                            bridge.onToast("Filled right from $leftKey")
                        }
                    }
                    "FLASH_FILL" -> {
                        val (next, cnt) = currentSheet.flashFillColumn(bridge.selectedCol)
                        if (cnt > 0) { bridge.mutateSheet { next }; bridge.onToast("Flash filled $cnt row(s)") }
                        else bridge.onToast("Add 1 example in ${bridge.selectedKey} beside source column")
                    }
                }
            },
            onCellFormatAction = { act ->
                if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                when (act) {
                    "ROW_HEIGHT" -> bridge.onOpenRowHeightDialog()
                    "COL_WIDTH" -> bridge.onOpenColWidthDialog()
                    "AUTOFIT" -> { bridge.mutateSheet { it.autoFitCol(bridge.selectedCol).autoFitRow(bridge.selectedRow) }; bridge.onToast("AutoFit applied") }
                }
            },
            onFindAction = { act ->
                when (act) {
                    "FIND" -> bridge.onOpenFindDialog(false)
                    "REPLACE" -> bridge.onOpenFindDialog(true)
                    "GOTO" -> bridge.onOpenGoToDialog()
                }
            },
            sheetViewMode = bridge.viewMode,
            onSetSheetViewMode = bridge.onSetViewMode,
            onFreezeAction = { act ->
                when (act) {
                    "TOP_ROW" -> { bridge.mutateSheet { it.copy(frozenRows = 1, frozenCols = 0) }; bridge.onToast("Top row frozen") }
                    "FIRST_COL" -> { bridge.mutateSheet { it.copy(frozenRows = 0, frozenCols = 1) }; bridge.onToast("First column frozen") }
                    "AT_CELL" -> { bridge.mutateSheet { it.copy(frozenRows = bridge.selectedRow, frozenCols = bridge.selectedCol) }; bridge.onToast("Frozen at ${bridge.selectedKey}") }
                    else -> { bridge.mutateSheet { it.copy(frozenRows = 0, frozenCols = 0) }; bridge.onToast("Panes unfrozen") }
                }
            },
            onZoomPreset = bridge.onSetZoomPercent,
            onReviewAction = { act ->
                when (act) {
                    "PROTECT_SHEET" -> {
                        val nextProtected = !currentSheet.isProtected
                        bridge.mutateSheet { it.copy(isProtected = nextProtected) }
                        bridge.onToast(if (nextProtected) "Sheet protected (read-only)" else "Sheet unprotected")
                    }
                    "TOGGLE_FILTER_LOCK" -> {
                        if (!bridge.onGuardEditable()) return@WsSheetsRibbon
                        val targetHeader = currentSheet.detectBestFilterHeaderRow(bridge.selectedRow)
                        bridge.mutateSheet { s ->
                            val enabling = !s.hasFilter
                            s.copy(hasFilter = enabling, filterHeaderRow = if (enabling) targetHeader else 0)
                        }
                        bridge.onToast("Filter toggled")
                    }
                    "LOCK_FORMULAS" -> {
                        val next = !bridge.showFormulas
                        bridge.onSetShowFormulas(next)
                        bridge.onToast(if (next) "Formulas highlighted" else "Values shown")
                    }
                    "SHARE" -> bridge.onShare()
                }
            },
            onCommandExecuted = { if (!bridge.ribbonPinned) bridge.onSetTransientRibbonOpen(false) }
        )
    }
}

