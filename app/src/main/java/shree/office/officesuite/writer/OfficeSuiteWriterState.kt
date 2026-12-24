package shree.office.officesuite

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.model.InkStroke
import shree.office.model.PaperTheme
import shree.office.model.RibbonDockPosition
import shree.office.model.SuiteRibbonConfig
import shree.office.model.TextFormatStyle
import shree.office.model.WorkspaceRibbonMode

// Encapsulates all Document Editor state and callbacks into a single UiState contract,
// eliminating high-parameter-count composables and heavy Compose IR lowering spikes.
@Immutable
data class DocsEditorUiState(
    val doc: DocDocument = DocDocument(),
    val documentTitle: String = "Document",
    val activeBlockIndex: Int = 0,
    val activeSelection: TextRange = TextRange.Zero,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val ribbonTab: WsWriterRibbonTab = WsWriterRibbonTab.HOME,
    val wordRibbonConfig: SuiteRibbonConfig = SuiteRibbonConfig(mode = WorkspaceRibbonMode.PRO),
    val ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    val showAiFloatingBubble: Boolean = true,
    val viewMode: WsWriterViewMode = WsWriterViewMode.PRINT_LAYOUT,
    val showRuler: Boolean = true,
    val showFormattingMarks: Boolean = false,
    val drawKind: WsWriterDrawKind = WsWriterDrawKind.SELECT,
    val drawColorHex: String = "#185ABD",
    val drawWidthPt: Float = 2.6f,
    val searchQuery: String = "",
    val zoomPercent: Int = 0, // 0 = auto-fit desktop page width
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val jumpToPageRequest: Int? = null,
    val hasFormatPainter: Boolean = false,
    val onOpenBackstage: () -> Unit = {},
    val onSelectRibbonTab: (WsWriterRibbonTab) -> Unit = {},
    val onToggleRibbonDock: () -> Unit = {},
    val onJumpHandled: () -> Unit = {},
    val onSelectBlock: (Int) -> Unit = {},
    val onSelectionChanged: (Int, TextRange) -> Unit = { _, _ -> },
    val onUndo: () -> Unit = {},
    val onRedo: () -> Unit = {},
    val onOpenExportDialog: () -> Unit = {},
    val onUpdateBlockText: (Int, String) -> Unit = { _, _ -> },
    val onUpdateTableCell: (blockIdx: Int, row: Int, col: Int, value: String) -> Unit = { _, _, _, _ -> },
    val onMutateTable: (blockIdx: Int, action: String, targetRow: Int, targetCol: Int) -> Unit = { _, _, _, _ -> },
    val onToggleChecklist: (Int) -> Unit = {},
    val onAddParagraphAfter: (Int) -> Unit = {},
    val onAddInkStroke: (InkStroke) -> Unit = {},
    // Callback taking normalized (x, y) coordinates and 1-based pageNumber for per-page erasing
    val onEraseInkNear: (Float, Float, Int) -> Unit = { _, _, _ -> },
    val onPinchZoom: (Float) -> Unit = {},
    val onPageChanged: (currentPage: Int, totalPages: Int) -> Unit = { _, _ -> },
    val onUpdateBlockStyle: (TextFormatStyle.() -> TextFormatStyle) -> Unit = {},
    val onApplyBlockType: (DocBlockType) -> Unit = {},
    val onClearFormatting: () -> Unit = {},
    val onChangeCase: (WsChangeCaseMode) -> Unit = {},
    val onClipboard: (String) -> Unit = {},
    val onParagraphTool: (WsParagraphToolAction) -> Unit = {},
    val onSortParagraphs: (Boolean) -> Unit = {},
    val onToggleRuler: () -> Unit = {},
    val onToggleFormattingMarks: () -> Unit = {},
    val onSetViewMode: (WsWriterViewMode) -> Unit = {},
    val onSetZoom: (Int) -> Unit = {},
    val onOpenDialog: (String) -> Unit = {},
    val onPickPicture: () -> Unit = {},
    val onInsertBlock: (DocBlockType, String) -> Unit = { _, _ -> },
    val onInsertField: (String) -> Unit = {},
    val onInsertShapeBadge: (String) -> Unit = {},
    val onSelectDrawKind: (WsWriterDrawKind) -> Unit = {},
    val onSelectDrawColor: (String) -> Unit = {},
    val onSelectDrawWidth: (Float) -> Unit = {},
    val onClearInk: () -> Unit = {},
    val onApplyTheme: (WsWriterThemePreset) -> Unit = {},
    val onApplyStyleSet: (WsWriterStyleSet) -> Unit = {},
    val onApplyMarginPreset: (String) -> Unit = {},
    val onSetOrientation: (Boolean) -> Unit = {},
    val onSetPaperSize: (String) -> Unit = {},
    val onSetColumns: (Int) -> Unit = {},
    val onToggleLineNumbers: () -> Unit = {},
    val onTogglePageBorder: () -> Unit = {},
    val onSetPaperTheme: (PaperTheme) -> Unit = {},
    val onMoveActiveBlock: (Int) -> Unit = {},
    val onDuplicateActiveBlock: () -> Unit = {},
    val onDeleteActiveBlock: () -> Unit = {},
    val onToggleTrackChanges: () -> Unit = {},
    val onToggleReadOnly: () -> Unit = {},
    val onStartVoiceDictation: () -> Unit = {},
    val onReadAloud: () -> Unit = {},
    val onInsertToc: () -> Unit = {},
    val onOpenAiStudio: () -> Unit = {},
    val onAdjustPageHeightPt: (Float) -> Unit = {},
    val onAdjustIndentDp: ((Float) -> Unit)? = null,
    val onAdjustMarginDp: ((Float) -> Unit)? = null,
    val onSetLeftMarginDp: (Float) -> Unit = {},
    val onSetRightMarginDp: (Float) -> Unit = {},
    val onSetTopMarginDp: (Float) -> Unit = {},
    val onSetBottomMarginDp: (Float) -> Unit = {},
    val onSetParagraphIndents: (leftDp: Float, rightDp: Float, firstLineDp: Int) -> Unit = { _, _, _ -> },
    val onToggleTabStopDp: (Float) -> Unit = {},
    val onOpenMasterCommands: () -> Unit = {},
    val onCommandExecuted: () -> Unit = {}
) {
    val safeActiveBlockIndex: Int
        get() = activeBlockIndex.coerceIn(0, (doc.blocks.size - 1).coerceAtLeast(0))

    val activeBlock: DocBlock
        get() = doc.blocks.getOrElse(safeActiveBlockIndex) { DocBlock() }
}

enum class WsRulerHandle(val displayName: String) {
    LEFT_MARGIN("Left Margin"),
    RIGHT_MARGIN("Right Margin"),
    TOP_MARGIN("Top Margin"),
    BOTTOM_MARGIN("Bottom Margin"),
    FIRST_LINE_INDENT("First Line Indent"),
    HANGING_INDENT("Hanging Indent"),
    LEFT_INDENT("Left Indent"),
    RIGHT_INDENT("Right Indent")
}

@Immutable
data class WsRulerGuideState(
    val handle: WsRulerHandle,
    val axisOffsetDp: Float,
    val isVerticalAxis: Boolean,
    val measurementLabel: String
)

@Immutable
data class WsPaperPageLayoutMetrics(
    val pageWidthDp: Float,
    val minPageHeightDp: Float,
    val scale: Float,
    val marginH: Float,
    val marginTop: Float,
    val marginBottom: Float,
    val paperBg: Color,
    val paperInk: Color,
    val paperMuted: Color,
    val marginLeft: Float = marginH,
    val marginRight: Float = marginH
)
