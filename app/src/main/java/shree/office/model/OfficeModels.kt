package shree.office.model

import kotlinx.serialization.Serializable
import java.util.UUID

// Generates a short unique ID for blocks, sheets, slides, comments, and elements
fun newUid(prefix: String = "id"): String =
    "${prefix}_${UUID.randomUUID().toString().take(8)}"

// Supported document suite types inside Shree Office
@Serializable
enum class OfficeFileType(
    val displayName: String,
    val shortBadge: String,
    val nativeExt: String,
    val ooxmlExt: String,
    val ooxmlMime: String
) {
    DOC(
        displayName = "Word Document",
        shortBadge = "Word",
        nativeExt = "docx",
        ooxmlExt = "docx",
        ooxmlMime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    ),
    SHEET(
        displayName = "Excel Workbook",
        shortBadge = "Excel",
        nativeExt = "xlsx",
        ooxmlExt = "xlsx",
        ooxmlMime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    ),
    SLIDE(
        displayName = "PowerPoint Presentation",
        shortBadge = "PowerPoint",
        nativeExt = "pptx",
        ooxmlExt = "pptx",
        ooxmlMime = "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    ),
    PDF(
        displayName = "PDF Document",
        shortBadge = "PDF",
        nativeExt = "pdf",
        ooxmlExt = "pdf",
        ooxmlMime = "application/pdf"
    );

    companion object {
        // Detects OfficeFileType from any native, PDF, or OOXML file extension
        fun fromExtension(ext: String): OfficeFileType? = when (ext.lowercase()) {
            "omnidoc", "docx", "doc", "txt", "md", "rtf", "omni" -> DOC
            "omnixl", "xlsx", "xls", "csv", "tsv" -> SHEET
            "omnippt", "pptx", "ppt" -> SLIDE
            "pdf" -> PDF
            else -> null
        }
    }
}

// Represents a file or folder inside the Shree Office local File Manager
@Serializable
data class FileEntry(
    val path: String,
    val name: String,
    val title: String,
    val relativeFolder: String,
    val isFolder: Boolean,
    val type: OfficeFileType? = null,
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L,
    val isPinned: Boolean = false,
    val childCount: Int = 0
)

// Text alignment options shared across Docs, Sheets, and Slides
@Serializable
enum class HorizontalAlign { LEFT, CENTER, RIGHT, JUSTIFY }

// ============================================================================
// SUITE 1: SHREE DOCS (DESKTOP MS WORD MODELS)
// ============================================================================

@Serializable
enum class DocBlockType(val label: String) {
    PARAGRAPH("Normal"),
    TITLE("Title"),
    SUBTITLE("Subtitle"),
    HEADING_1("Heading 1"),
    HEADING_2("Heading 2"),
    HEADING_3("Heading 3"),
    BULLET("Bullet"),
    NUMBERED("Numbered"),
    CHECKLIST("Checklist"),
    QUOTE("Quote"),
    CALLOUT("Callout"),
    TABLE("Table"),
    DIVIDER("Divider"),
    PAGE_BREAK("Page Break"),
    IMAGE("Image"),
    FOOTNOTE("Footnote"),
    TOC("Table of Contents"),
    EQUATION("Equation"),
    CODE_BLOCK("Code"),
    SIGNATURE("Signature"),
    TEXT_BOX("Text Box"),
    CITATION("Citation")
}

// Per-block typography & paragraph styling attributes (includes desktop Word superscript, subscript, drop cap, all caps, spacing & border)
@Serializable
data class TextFormatStyle(
    val fontFamily: String = "Calibri",
    val fontSizeSp: Float = 11f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val superscript: Boolean = false,
    val subscript: Boolean = false,
    val allCaps: Boolean = false,
    val dropCap: Boolean = false,
    val textColorHex: String = "",
    val highlightColorHex: String = "",
    val paragraphShadingHex: String = "",
    val paragraphBorder: Boolean = false,
    val align: HorizontalAlign = HorizontalAlign.LEFT,
    val lineSpacing: Float = 1.15f,
    val letterSpacingSp: Float = 0f,
    val firstLineIndentDp: Int = 0,
    val leftIndentDp: Float = 0f,
    val rightIndentDp: Float = 0f,
    val spaceBeforeDp: Float = 0f,
    val spaceAfterDp: Int = 6,
    val indentLevel: Int = 0,
    val tabStopsDp: List<Float> = emptyList()
)

// Character-range inline rich text styling span within a DocBlock (desktop MS Word word-level formatting)
@Serializable
data class InlineSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val strikethrough: Boolean? = null,
    val textColorHex: String? = null,
    val highlightColorHex: String? = null,
    val fontSizeSp: Float? = null,
    val fontFamily: String? = null,
    val superscript: Boolean? = null,
    val subscript: Boolean? = null
)

// Freehand ink stroke captured on the Word Draw canvas (coordinates normalized in page width / height space)
@Serializable
data class InkPoint(val x: Float, val y: Float)

// Tracks freehand ink strokes per normalized page space and 1-based page number
@Serializable
data class InkStroke(
    val id: String = newUid("ink"),
    val colorHex: String = "#185ABD",
    val widthDp: Float = 2.6f,
    val isHighlighter: Boolean = false,
    val pageNumber: Int = 1,
    val points: List<InkPoint> = emptyList()
)

// Rich table cell preserving exact OOXML formatting, spans, borders, fills, and inline runs
@Serializable
data class DocTableCell(
    val text: String = "",
    val colSpan: Int = 1,
    val rowSpan: Int = 1,
    val isMergedContinuation: Boolean = false,
    val bgColorHex: String = "",
    val textColorHex: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val fontSizeSp: Float = 0f,
    val fontFamily: String = "",
    val align: HorizontalAlign = HorizontalAlign.LEFT,
    val vAlign: VerticalAlign = VerticalAlign.TOP,
    val inlineSpans: List<InlineSpan> = emptyList(),
    val borderTop: String = "",
    val borderBottom: String = "",
    val borderLeft: String = "",
    val borderRight: String = ""
)

// A single structural block (paragraph, heading, list item, table, image, TOC, footnote, equation, signature, or page break) in a Document
@Serializable
data class DocBlock(
    val id: String = newUid("blk"),
    val type: DocBlockType = DocBlockType.PARAGRAPH,
    val text: String = "",
    val checked: Boolean = false,
    val style: TextFormatStyle = TextFormatStyle(),
    val inlineSpans: List<InlineSpan> = emptyList(),
    val tableRows: List<List<String>> = emptyList(),
    val tableCells: List<List<DocTableCell>> = emptyList(),
    val tableColWidthsPct: List<Float> = emptyList(),
    val tableWidthPct: Float = 100f,
    val tableAlign: HorizontalAlign = HorizontalAlign.LEFT,
    val tableCellPadH: Float = 5f,
    val tableCellPadV: Float = 3f,
    val tableBorderColorHex: String = "",
    val tableBorderWidthDp: Float = 0.5f,
    val tableHasBorders: Boolean = true,
    val tableHeaderStyled: Boolean = true,
    val tableBandedRows: Boolean = true,
    val listMarker: String = "",
    val borderColorHex: String = "",
    val borderWidthDp: Float = 0.6f,
    val borderTop: Boolean = false,
    val borderBottom: Boolean = false,
    val borderLeft: Boolean = false,
    val borderRight: Boolean = false,
    val isExplicitStyle: Boolean = false,
    val imageUri: String? = null,
    val imageWidthRatio: Float = 0f,
    val imageAspectRatio: Float = 0f,
    val hyperlinkUrl: String? = null,
    val bookmarkName: String? = null,
    // Editable vector shape / WordArt / floating anchor metadata imported from OOXML
    val shapePreset: String = "",
    val shapeFillHex: String = "",
    val shapeGradientEndHex: String = "",
    val shapeStrokeHex: String = "",
    val shapeStrokeWidthDp: Float = 0f,
    val shapeWidthRatio: Float = 0f,
    val shapeHeightDp: Float = 0f,
    val shapeHasShadow: Boolean = false,
    val shapeRotationDeg: Float = 0f,
    val isWordArt: Boolean = false,
    val floatingAlign: String = ""
)

// Review annotation comment attached to a specific document block
@Serializable
data class DocComment(
    val id: String = newUid("cmt"),
    val blockId: String,
    val author: String = "You",
    val message: String,
    val resolved: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

// Track Changes revision entry capturing edits when Track Changes mode is enabled
@Serializable
data class DocRevision(
    val id: String = newUid("rev"),
    val summary: String,
    val author: String = "You",
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
enum class PageMarginPreset(val label: String, val dpValue: Int) {
    NARROW("Narrow", 12),
    NORMAL("Normal", 20),
    WIDE("Wide", 32)
}

@Serializable
enum class PaperTheme(val label: String) {
    DARK("Obsidian"),
    CRISP("Crisp White"),
    SEPIA("Warm Sepia"),
    SLATE("Midnight Slate")
}

// Page layout settings applied to the document canvas and PDF/DOCX export
@Serializable
data class PageSetup(
    val isLandscape: Boolean = false,
    val margin: PageMarginPreset = PageMarginPreset.NORMAL,
    val paperSize: String = "A4", // A4, Letter, Legal, A5
    val paperTheme: PaperTheme = PaperTheme.CRISP,
    val columnCount: Int = 1, // 1, 2, or 3 newspaper-style columns
    val showLineNumbers: Boolean = false,
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = false,
    val showPageBorder: Boolean = false,
    val watermarkText: String = "",
    val customMarginTopDp: Float? = null,
    val customMarginBottomDp: Float? = null,
    val customMarginLeftDp: Float? = null,
    val customMarginRightDp: Float? = null,
    val customPageWidthPt: Float? = null,
    val customPageHeightPt: Float? = null,
    val differentFirstPage: Boolean = false,
    val firstPageHeaderText: String = "",
    val firstPageFooterText: String = "",
    val pageBorderColorHex: String = "",
    val pageBorderWidthDp: Float = 0.8f
)

// Root serializable container for a Shree Docs file (.omnidoc); hasLoadError guards unparsed imports from disk overwrite
@Serializable
data class DocDocument(
    val blocks: List<DocBlock> = listOf(DocBlock(type = DocBlockType.PARAGRAPH, text = "")),
    val pageSetup: PageSetup = PageSetup(),
    val comments: List<DocComment> = emptyList(),
    val trackChangesEnabled: Boolean = false,
    val revisions: List<DocRevision> = emptyList(),
    val isReadOnly: Boolean = false,
    val inkStrokes: List<InkStroke> = emptyList(),
    @kotlinx.serialization.Transient val hasLoadError: Boolean = false
)

// ============================================================================
// SUITE 2: SHREE SHEETS (DESKTOP MS EXCEL MODELS)
// ============================================================================

@Serializable
enum class NumberFormatType(val label: String) {
    GENERAL("General"),
    NUMBER("1,234.56"),
    CURRENCY_INR("₹ INR"),
    CURRENCY_USD("$ USD"),
    PERCENT("Percent %"),
    DATE("Date"),
    SCIENTIFIC("Scientific")
}

@Serializable
enum class VerticalAlign(val label: String) {
    TOP("Top"),
    MIDDLE("Mid"),
    BOTTOM("Bot")
}

@Serializable
enum class CellBorderStyle(val label: String) {
    DEFAULT("Grid"),
    ALL("All"),
    THICK_BOX("Thick"),
    BOTTOM_DOUBLE("Total"),
    NONE("None")
}

// Visual and number formatting rules for an individual spreadsheet cell
@Serializable
data class CellStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val fontSizeSp: Float = 11f,
    val fontFamily: String = "Calibri",
    val textColorHex: String = "",
    val bgColorHex: String = "",
    val align: HorizontalAlign = HorizontalAlign.LEFT,
    val vAlign: VerticalAlign = VerticalAlign.MIDDLE,
    val textRotationDeg: Float = 0f,
    val wrapText: Boolean = false,
    val shrinkToFit: Boolean = false,
    val indent: Int = 0,
    val borderEnabled: Boolean = true,
    val borderStyle: CellBorderStyle = CellBorderStyle.DEFAULT,
    val borderTop: String = "",
    val borderRight: String = "",
    val borderBottom: String = "",
    val borderLeft: String = "",
    val numberFormat: NumberFormatType = NumberFormatType.GENERAL,
    val customFormatCode: String = "",
    val decimals: Int = 2
)

// Optional input validation rule attached to a spreadsheet cell (Number Range or Dropdown List)
@Serializable
data class CellValidation(
    val type: String = "NONE", // "NONE", "NUMBER_RANGE", "LIST"
    val minVal: Double? = null,
    val maxVal: Double? = null,
    val allowedValues: List<String> = emptyList()
)

// A single cell holding raw input (literal or `=FORMULA`), formatting, validation, and optional Excel note/comment
@Serializable
data class SheetCell(
    val rawValue: String = "",
    val style: CellStyle = CellStyle(),
    val validation: CellValidation? = null,
    val note: String = ""
)

// Represents a merged rectangular cell span starting at (startRow, startCol)
@Serializable
data class CellMerge(
    val startRow: Int,
    val startCol: Int,
    val rowSpan: Int,
    val colSpan: Int
)

// Conditional formatting rule that highlights matching cells dynamically
// Operators: ">", "<", ">=", "<=", "=", "CONTAINS", "DATA_BAR", "HEATMAP", "DUPLICATES", "TOP_N"
@Serializable
data class ConditionalRule(
    val id: String = newUid("cf"),
    val colIndex: Int, // -1 applies across all columns
    val operator: String,
    val threshold: String,
    val fillHex: String = "#14532D",
    val textHex: String = "#86EFAC"
)

@Serializable
enum class ChartKind(val label: String) {
    BAR("Bar Chart"),
    LINE("Line Chart"),
    PIE("Pie Chart")
}

// Saved chart specification linked to sheet ranges (e.g., labelCol=0, valueCol=1)
@Serializable
data class SheetChart(
    val id: String = newUid("cht"),
    val title: String = "Chart",
    val kind: ChartKind = ChartKind.BAR,
    val labelCol: Int = 0,
    val valueCol: Int = 1,
    val startRow: Int = 1,
    val endRow: Int = 10
)

// Per-worksheet Page Layout & Print Setup state (drives both live Page Break View and PDF/Print export)
@Serializable
data class SheetPageSetup(
    val isLandscape: Boolean = false,
    val paperSize: String = "A4", // A4, LETTER, LEGAL, A5, A3
    val marginPreset: String = "NORMAL", // NORMAL, NARROW, WIDE, CUSTOM
    val marginTopPt: Float = 36f,
    val marginBottomPt: Float = 36f,
    val marginLeftPt: Float = 32f,
    val marginRightPt: Float = 32f,
    val printArea: String? = null, // Optional A1:D20 print area range
    val repeatHeaderRow: Boolean = false, // Print Titles: repeat row 1 across pages
    val repeatHeaderCol: Boolean = false, // Print Titles: repeat col A across wide pages
    val printTitleRows: String = "", // Custom rows to repeat at top (e.g. "1:1")
    val printTitleCols: String = "", // Custom columns to repeat at left (e.g. "A:A")
    val fitToOnePage: Boolean = false,
    val printGridlines: Boolean = true,
    val printHeadings: Boolean = false,
    val fitScalePct: Int = 100,
    val fitWidthPages: Int = 0,
    val fitHeightPages: Int = 0,
    val bgTintHex: String = "",
    val manualRowBreaks: Set<Int> = emptySet(),
    val manualColBreaks: Set<Int> = emptySet(),
    val headerText: String = "",
    val footerText: String = ""
)

// Multi-condition Excel/Sheets Advanced Filter rule attached to a worksheet
@Serializable
data class AdvancedFilterRule(
    val id: String = newUid("af"),
    val colIndex: Int = 0,
    val operator: String = "CONTAINS", // CONTAINS, EQUALS, NOT_EQUALS, STARTS_WITH, GREATER_THAN, LESS_THAN, NOT_EMPTY, DUPLICATES
    val value: String = "",
    val logic: String = "AND" // "AND" or "OR" combining with the previous rule
)

// Serializable floating shape badge attached to a worksheet
@Serializable
data class WorksheetShape(
    val id: String = newUid("shp"),
    val kind: String = "Rectangle",
    val label: String = "Shape",
    val colorHex: Long = 0xFF2563EB
)

// Serializable interactive form control (Button, Slider, Spin) bound to a target cell
@Serializable
data class WorksheetFormControl(
    val id: String = newUid("fctl"),
    val kind: String = "BUTTON",
    val targetCell: String = "A1",
    val label: String = "Control",
    val minVal: Float = 0f,
    val maxVal: Float = 100f
)

// A single worksheet tab inside a multi-sheet workbook
@Serializable
data class Worksheet(
    val id: String = newUid("sh"),
    val name: String = "Sheet1",
    val rowCount: Int = 50,
    val colCount: Int = 26,
    val cells: Map<String, SheetCell> = emptyMap(),
    val colWidthsDp: Map<Int, Float> = emptyMap(),
    val rowHeightsDp: Map<Int, Float> = emptyMap(),
    val frozenRows: Int = 0,
    val frozenCols: Int = 0,
    val showGridlines: Boolean = true,
    val isProtected: Boolean = false,
    val hiddenRows: Set<Int> = emptySet(),
    val hiddenCols: Set<Int> = emptySet(),
    val sparklines: Map<String, String> = emptyMap(), // cellKey -> "[LINE:|BAR:|WINLOSS:]B2:E2"
    val merges: List<CellMerge> = emptyList(),
    val conditionalRules: List<ConditionalRule> = emptyList(),
    val filterHeaderRow: Int = 0,
    val filterCol: Int? = null,
    val filterQuery: String = "",
    val advancedFilters: List<AdvancedFilterRule> = emptyList(),
    val slicerCols: List<Int> = emptyList(),
    val slicerSelectedValues: Map<Int, Set<String>> = emptyMap(),
    val charts: List<SheetChart> = emptyList(),
    val pageSetup: SheetPageSetup = SheetPageSetup(),
    val groupedRows: Set<Int> = emptySet(),
    val collapsedGroups: Boolean = false,
    val groupedCols: Set<Int> = emptySet(),
    val colGroupCollapsed: Boolean = false,
    val tabColorHex: Long? = null,
    val checkboxes: Set<String> = emptySet(),
    val links: Map<String, String> = emptyMap(),
    val shapes: List<WorksheetShape> = emptyList(),
    val textBoxes: List<String> = emptyList(),
    val formControls: List<WorksheetFormControl> = emptyList(),
    val pictureUris: List<String> = emptyList(),
    val inkStrokes: List<InkStroke> = emptyList()
)

// Root serializable container for a Shree Sheets workbook (.omnixl)
@Serializable
data class SheetWorkbook(
    val sheets: List<Worksheet> = listOf(Worksheet(name = "Sheet1")),
    val activeSheetIndex: Int = 0,
    val namedRanges: Map<String, String> = emptyMap(), // e.g. "TAXRATE" -> "B2" or "SALES" -> "B2:B10"
    val manualCalc: Boolean = false,
    val isProtected: Boolean = false
)

// ============================================================================
// SUITE 3: SHREE SLIDES (DESKTOP MS POWERPOINT MODELS)
// ============================================================================

@Serializable
enum class SlideLayout(val label: String) {
    TITLE("Title Slide"),
    TITLE_CONTENT("Title & Content"),
    TWO_COLUMN("Two Column"),
    SECTION_HEADER("Section Header"),
    BIG_METRIC("Big KPI Metric"),
    BLANK("Blank Canvas")
}

@Serializable
enum class SlideTransition(val label: String) {
    NONE("None"),
    FADE("Fade"),
    SLIDE("Slide"),
    ZOOM("Zoom"),
    FLIP("Push")
}

@Serializable
enum class ElementAnimation(val label: String) {
    NONE("None"),
    FADE_IN("Fade In"),
    FLY_UP("Fly Up"),
    ZOOM_IN("Zoom In")
}

@Serializable
enum class SlideElementKind {
    TEXT, SHAPE, IMAGE, TABLE, CHART
}

@Serializable
enum class ShapeKind(val label: String) {
    RECTANGLE("Rectangle"),
    ROUNDED_RECT("Rounded"),
    OVAL("Circle"),
    TRIANGLE("Triangle"),
    ARROW("Arrow"),
    STAR("Star"),
    DIAMOND("Diamond"),
    CALLOUT("Callout")
}

@Serializable
enum class SlideAspectRatio(val label: String, val ratio: Float) {
    WIDE_16_9("16:9", 16f / 9f),
    STD_4_3("4:3", 4f / 3f)
}

// A positioned visual object on a slide canvas using normalized 0..1 coordinates
@Serializable
data class SlideElement(
    val id: String = newUid("el"),
    val kind: SlideElementKind = SlideElementKind.TEXT,
    val x: Float = 0.08f,
    val y: Float = 0.15f,
    val width: Float = 0.84f,
    val height: Float = 0.22f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val locked: Boolean = false,
    val shadowEnabled: Boolean = false,
    val isWordArt: Boolean = false,
    val opacity: Float = 1f,
    val animation: ElementAnimation = ElementAnimation.NONE,
    val text: String = "",
    val shapeKind: ShapeKind = ShapeKind.ROUNDED_RECT,
    val fontFamily: String = "Jakarta",
    val fontSizeSp: Float = 18f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val textColorHex: String = "#F8FAFC",
    val fillColorHex: String = "",
    val borderColorHex: String = "",
    val align: HorizontalAlign = HorizontalAlign.LEFT,
    val actionSlideIndex: Int? = null,
    val imageUri: String? = null,
    val tableRows: List<List<String>> = emptyList(),
    val chartKind: ChartKind = ChartKind.BAR,
    val chartLabels: List<String> = emptyList(),
    val chartValues: List<Double> = emptyList()
)

// Built-in coordinated slide deck design theme
data class SlideThemePreset(
    val id: String,
    val name: String,
    val bgHex: String,
    val surfaceHex: String,
    val titleHex: String,
    val bodyHex: String,
    val accentHex: String
)

// A single slide page with its elements, layout, gradient/solid background, transition, hide flag, ink & speaker notes
@Serializable
data class SlidePage(
    val id: String = newUid("sld"),
    val layout: SlideLayout = SlideLayout.TITLE,
    val backgroundHex: String? = null,
    val backgroundEndHex: String? = null,
    val transition: SlideTransition = SlideTransition.FADE,
    val transitionDurationMs: Int = 350,
    val showSlideNumber: Boolean = true,
    val isHidden: Boolean = false,
    val speakerNotes: String = "",
    val elements: List<SlideElement> = emptyList(),
    val inkStrokes: List<InkStroke> = emptyList()
)

// Root serializable container for a Shree Slides presentation (.omnippt)
@Serializable
data class SlideDeck(
    val themeId: String = "obsidian_glass",
    val aspectRatio: SlideAspectRatio = SlideAspectRatio.WIDE_16_9,
    val footerText: String = "",
    val showDateFooter: Boolean = false,
    val slides: List<SlidePage> = emptyList(),
    val activeSlideIndex: Int = 0
)

// Curated presentation themes matching modern executive decks
object SlideThemes {
    val ALL = listOf(
        SlideThemePreset("obsidian_glass", "Obsidian Glass", "#0F172A", "#1E293B", "#F8FAFC", "#CBD5E1", "#38BDF8"),
        SlideThemePreset("executive_navy", "Executive Navy", "#0B1D3A", "#142D55", "#FFFFFF", "#D1E3FF", "#F59E0B"),
        SlideThemePreset("minimal_paper", "Minimal Paper", "#FFFFFF", "#F1F5F9", "#0F172A", "#334155", "#2563EB"),
        SlideThemePreset("terracotta", "Editorial Warm", "#FAF5F0", "#EFE5DC", "#291811", "#5C4338", "#EA580C"),
        SlideThemePreset("emerald_slate", "Emerald Slate", "#09221C", "#12352C", "#ECFDF5", "#A7F3D0", "#10B981"),
        SlideThemePreset("midnight_violet", "Midnight Violet", "#170F2B", "#261B45", "#F5F3FF", "#DDD6FE", "#A855F7"),
        SlideThemePreset("sunset_amber", "Sunset Carbon", "#1C1410", "#2C2019", "#FFFBEB", "#FDE68A", "#F97316"),
        SlideThemePreset("crisp_corp", "Corporate Clean", "#F8FAFC", "#E2E8F0", "#0F172A", "#475569", "#0EA5E9")
    )

    // Looks up a theme preset by ID, defaulting to Obsidian Glass
    fun byId(id: String): SlideThemePreset = ALL.find { it.id == id } ?: ALL.first()
}

// ============================================================================
// MULTI-WINDOW OPEN WORKSPACE SESSION MODELS
// ============================================================================

// Controls how inactive background document tabs conserve memory
enum class TabSleepMode(val label: String, val subtitle: String) {
    OFF("Off", "Keep all open tabs fully loaded"),
    SMART("Smart Sleep", "Hibernate older background tabs automatically"),
    LOW_RAM("Deep RAM Saver", "Sleep every background tab & clear undo stacks");

    companion object {
        // Parses a saved sleep mode name safely
        fun fromId(id: String?): TabSleepMode =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: SMART
    }
}

// Represents an active or sleeping document window stored in session state
data class OpenTab(
    val tabId: String = newUid("tab"),
    val fileEntry: FileEntry,
    val type: OfficeFileType,
    val isDirty: Boolean = false,
    val isSleeping: Boolean = false,
    val isLoadingContent: Boolean = false,
    val isBackgroundChunking: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis(),
    val lastSavedAtMs: Long? = fileEntry.lastModified.takeIf { it > 0L },
    val docDocument: DocDocument? = null,
    val sheetWorkbook: SheetWorkbook? = null,
    val slideDeck: SlideDeck? = null,
    val undoStack: List<Any> = emptyList(),
    val redoStack: List<Any> = emptyList()
)

// Aggregated workspace document & cache disk usage breakdown for Tools storage manager
data class StorageBreakdown(
    val docsBytes: Long = 0L,
    val sheetsBytes: Long = 0L,
    val slidesBytes: Long = 0L,
    val pdfsBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val totalFilesCount: Int = 0
) {
    val documentsTotalBytes: Long get() = docsBytes + sheetsBytes + slidesBytes + pdfsBytes
    val grandTotalBytes: Long get() = documentsTotalBytes + cacheBytes
}
