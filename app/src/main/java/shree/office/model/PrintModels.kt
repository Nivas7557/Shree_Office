package shree.office.model

enum class PrintPaperSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    LETTER("Letter", 612, 792),
    LEGAL("Legal", 612, 1008),
    A5("A5", 420, 595),
    A3("A3", 842, 1191)
}

enum class PrintOrder(val label: String) {
    COLLATED("Collated"),
    UNCOLLATED("Uncollated")
}

enum class PrintDuplexMode(val label: String) {
    ONE_SIDED("One Sided"),
    DUPLEX_LONG("Double (Long Edge)"),
    DUPLEX_SHORT("Double (Short Edge)")
}

enum class PrintRangeMode(val label: String) {
    SELECTED_SHEET("Selected Worksheet"),
    MULTIPLE_SHEETS("Multiple Worksheets"),
    ENTIRE_WORKBOOK("Entire Workbook"),
    ALL_PAGES("All Pages"),
    CUSTOM_RANGE("Page Range")
}

enum class PrintScalingMode(val label: String) {
    NO_SCALING("No Scaling"),
    FIT_SHEET("Fit Sheet on 1 Page"),
    FIT_COLUMNS("Fit All Columns on 1 Page"),
    FIT_ROWS("Fit All Rows on 1 Page"),
    CUSTOM("Custom Zoom %")
}

enum class PrintMarginPreset(val label: String, val topPt: Float, val bottomPt: Float, val leftPt: Float, val rightPt: Float) {
    NORMAL("Normal", 36f, 36f, 32f, 32f),
    NARROW("Narrow", 18f, 18f, 18f, 18f),
    WIDE("Wide", 54f, 54f, 50f, 50f),
    CUSTOM("Custom", 28f, 28f, 24f, 24f)
}

data class PrintSettings(
    val copies: Int = 1,
    val printOrder: PrintOrder = PrintOrder.COLLATED,
    val paperSize: PrintPaperSize = PrintPaperSize.A4,
    val isLandscape: Boolean = false,
    val duplexMode: PrintDuplexMode = PrintDuplexMode.ONE_SIDED,
    val rangeMode: PrintRangeMode = PrintRangeMode.SELECTED_SHEET,
    val selectedSheetIndices: Set<Int> = setOf(0),
    val pageRangeFrom: Int = 1,
    val pageRangeTo: Int = 0, // 0 = until last page
    val isColor: Boolean = true,
    val pagesPerSheet: Int = 1, // 1, 2, 4, 6, 9
    val scalingMode: PrintScalingMode = PrintScalingMode.NO_SCALING,
    val customScalePct: Int = 100,
    val marginPreset: PrintMarginPreset = PrintMarginPreset.NORMAL,
    val marginTopPt: Float = 36f,
    val marginBottomPt: Float = 36f,
    val marginLeftPt: Float = 32f,
    val marginRightPt: Float = 32f,
    val pageBreakPreview: Boolean = false,
    val showGridlines: Boolean = true,
    val showHeaderFooter: Boolean = true,
    val headerText: String = "",
    val footerText: String = "",
    val repeatHeaders: Boolean = true,
    val shrinkToFit: Boolean = false,
    val showRowColHeadings: Boolean = false
)
