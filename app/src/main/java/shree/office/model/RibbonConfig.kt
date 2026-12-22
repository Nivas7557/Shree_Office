package shree.office.model

import kotlinx.serialization.Serializable

// Independent Ribbon & Workspace density modes for Word and Excel
@Serializable
enum class WorkspaceRibbonMode(val label: String, val subtitle: String) {
    ESSENTIAL("Essential", "Clean daily-use core tools"),
    PRO("Pro", "100% of tabs, groups & tools"),
    CUSTOM("Custom", "Essential base + picked Pro tools");

    companion object {
        fun fromId(id: String?): WorkspaceRibbonMode =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: ESSENTIAL
    }
}

// Hybrid Ribbon docking mode selectable in Settings and via the quick dock toggle button
@Serializable
enum class RibbonDockPosition(val label: String, val subtitle: String) {
    TOP("Desktop Top", "Classic OfficeSuite ribbon at top"),
    BOTTOM("Thumb Bottom", "Same ribbon within thumb reach");

    fun toggled(): RibbonDockPosition = if (this == TOP) BOTTOM else TOP

    companion object {
        fun fromId(id: String?): RibbonDockPosition =
            entries.find { it.name.equals(id, ignoreCase = true) } ?: TOP
    }
}

// Single tool entry inside a Ribbon group
@Serializable
data class RibbonToolSpec(
    val id: String,
    val label: String,
    val group: String,
    val tab: String,
    val isEssential: Boolean
)

// Logical MS Office Ribbon group with subtle vertical divider and bottom caption
@Serializable
data class RibbonGroupSpec(
    val tab: String,
    val name: String,
    val tools: List<RibbonToolSpec>
)

// Top-level Ribbon tab containing ordered groups
@Serializable
data class RibbonTabSpec(
    val name: String,
    val isProOnlyTab: Boolean,
    val groups: List<RibbonGroupSpec>
) {
    val allTools: List<RibbonToolSpec> get() = groups.flatMap { it.tools }
    val proTools: List<RibbonToolSpec> get() = allTools.filter { !it.isEssential }
}

// Persisted per-suite (Word or Excel) Ribbon configuration
@Serializable
data class SuiteRibbonConfig(
    val mode: WorkspaceRibbonMode = WorkspaceRibbonMode.ESSENTIAL,
    val enabledProToolIds: Set<String> = emptySet(),
    val showFormulaKeyboardBtn: Boolean = true
) {
    fun isToolActive(tool: RibbonToolSpec): Boolean = when (mode) {
        WorkspaceRibbonMode.ESSENTIAL -> tool.isEssential
        WorkspaceRibbonMode.PRO -> true
        WorkspaceRibbonMode.CUSTOM -> tool.isEssential || tool.id in enabledProToolIds
    }

    fun isToolIdActive(toolId: String, tree: List<RibbonTabSpec>): Boolean {
        val tool = tree.asSequence().flatMap { it.groups.asSequence() }.flatMap { it.tools.asSequence() }.find { it.id == toolId }
            ?: return false
        return isToolActive(tool)
    }

    // Dynamically filters tabs & groups so any empty Pro tab/group vanishes automatically
    fun activeTabsFor(tree: List<RibbonTabSpec>): List<RibbonTabSpec> =
        tree.mapNotNull { tab ->
            val activeGroups = tab.groups.mapNotNull { group ->
                val activeTools = group.tools.filter { isToolActive(it) }
                if (activeTools.isEmpty()) null else group.copy(tools = activeTools)
            }
            if (activeGroups.isEmpty()) null else tab.copy(groups = activeGroups)
        }

    fun activeToolCount(tree: List<RibbonTabSpec>): Int =
        tree.sumOf { tab -> tab.groups.sumOf { g -> g.tools.count { isToolActive(it) } } }

    fun totalToolCount(tree: List<RibbonTabSpec>): Int =
        tree.sumOf { tab -> tab.groups.sumOf { g -> g.tools.size } }

    fun allProToolIds(tree: List<RibbonTabSpec>): Set<String> =
        tree.flatMap { it.proTools }.map { it.id }.toSet()

    fun customProCount(tree: List<RibbonTabSpec>): Int {
        val validProIds = allProToolIds(tree)
        return enabledProToolIds.count { it in validProIds }
    }

    fun withMode(nextMode: WorkspaceRibbonMode): SuiteRibbonConfig =
        copy(mode = nextMode)

    fun withToggledProTool(toolId: String): SuiteRibbonConfig {
        val nextIds = if (toolId in enabledProToolIds) enabledProToolIds - toolId else enabledProToolIds + toolId
        return copy(mode = WorkspaceRibbonMode.CUSTOM, enabledProToolIds = nextIds)
    }

    fun withProToolsBatch(toolIds: Collection<String>, enable: Boolean): SuiteRibbonConfig {
        val nextIds = if (enable) enabledProToolIds + toolIds else enabledProToolIds - toolIds.toSet()
        return copy(mode = WorkspaceRibbonMode.CUSTOM, enabledProToolIds = nextIds)
    }

    fun withAllProSelected(tree: List<RibbonTabSpec>): SuiteRibbonConfig =
        SuiteRibbonConfig(mode = WorkspaceRibbonMode.CUSTOM, enabledProToolIds = allProToolIds(tree))

    fun resetToEssential(): SuiteRibbonConfig =
        SuiteRibbonConfig(mode = WorkspaceRibbonMode.CUSTOM, enabledProToolIds = emptySet())
}

// Complete, untruncated MS Word & MS Excel Ribbon Feature Tree Registry
object RibbonRegistry {

    private fun ess(id: String, label: String, tab: String, group: String) =
        RibbonToolSpec(id = id, label = label, group = group, tab = tab, isEssential = true)

    private fun pro(id: String, label: String, tab: String, group: String) =
        RibbonToolSpec(id = id, label = label, group = group, tab = tab, isEssential = false)

    // =========================================================================
    // A. COMPLETE WORD PROCESSOR FEATURE TREE (10 Tabs, ALL Essential & Pro)
    // =========================================================================
    val WORD_TREE: List<RibbonTabSpec> = listOf(
        RibbonTabSpec(
            name = "File",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "File", "Document", listOf(
                        ess("w_file_new", "New", "File", "Document"),
                        ess("w_file_open", "Open", "File", "Document"),
                        ess("w_file_save", "Save", "File", "Document"),
                        ess("w_file_save_as", "Save As (.docx/.pdf)", "File", "Document"),
                        ess("w_file_print", "Print", "File", "Document")
                    )
                ),
                RibbonGroupSpec(
                    "File", "Info & Share", listOf(
                        pro("w_file_protect", "Protect Document", "File", "Info & Share"),
                        pro("w_file_inspect", "Inspect Document", "File", "Info & Share"),
                        pro("w_file_versions", "Version History", "File", "Info & Share"),
                        pro("w_file_export", "Export", "File", "Info & Share"),
                        pro("w_file_share", "Share", "File", "Info & Share")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Home",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Home", "Clipboard", listOf(
                        ess("w_home_cut", "Cut", "Home", "Clipboard"),
                        ess("w_home_copy", "Copy", "Home", "Clipboard"),
                        ess("w_home_paste", "Paste", "Home", "Clipboard"),
                        ess("w_home_painter", "Format Painter", "Home", "Clipboard")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Font", listOf(
                        ess("w_home_font_family", "Font Family", "Home", "Font"),
                        ess("w_home_font_size", "Font Size", "Home", "Font"),
                        ess("w_home_bold", "Bold", "Home", "Font"),
                        ess("w_home_italic", "Italic", "Home", "Font"),
                        ess("w_home_underline", "Underline", "Home", "Font"),
                        ess("w_home_font_color", "Font Color", "Home", "Font"),
                        ess("w_home_highlight", "Text Highlight", "Home", "Font"),
                        pro("w_home_strike", "Strikethrough", "Home", "Font"),
                        pro("w_home_subscript", "Subscript", "Home", "Font"),
                        pro("w_home_superscript", "Superscript", "Home", "Font"),
                        pro("w_home_text_effects", "Text Effects", "Home", "Font"),
                        pro("w_home_clear_fmt", "Clear All Formatting", "Home", "Font")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Paragraph", listOf(
                        ess("w_home_bullets", "Bullets", "Home", "Paragraph"),
                        ess("w_home_numbering", "Numbering", "Home", "Paragraph"),
                        ess("w_home_align", "Align (L/C/R/J)", "Home", "Paragraph"),
                        ess("w_home_line_spacing", "Line Spacing", "Home", "Paragraph"),
                        pro("w_home_multilevel", "Multilevel List", "Home", "Paragraph"),
                        pro("w_home_shading", "Shading", "Home", "Paragraph"),
                        pro("w_home_borders", "Borders", "Home", "Paragraph"),
                        pro("w_home_sort", "Sort", "Home", "Paragraph"),
                        pro("w_home_marks", "Formatting Marks (¶)", "Home", "Paragraph")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Styles", listOf(
                        ess("w_home_style_normal", "Normal", "Home", "Styles"),
                        ess("w_home_style_h1", "Heading 1", "Home", "Styles"),
                        ess("w_home_style_h2", "Heading 2", "Home", "Styles"),
                        ess("w_home_style_title", "Title", "Home", "Styles"),
                        pro("w_home_style_h3_9", "Heading 3–9", "Home", "Styles"),
                        pro("w_home_style_subtitle", "Subtitle", "Home", "Styles"),
                        pro("w_home_style_quote", "Quote", "Home", "Styles"),
                        pro("w_home_style_new", "Create New Style", "Home", "Styles")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Editing", listOf(
                        ess("w_home_find", "Find", "Home", "Editing"),
                        ess("w_home_replace", "Replace", "Home", "Editing"),
                        pro("w_home_select_obj", "Select Objects", "Home", "Editing"),
                        pro("w_home_select_similar", "Select Similar Fmt", "Home", "Editing")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Insert",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Insert", "Pages", listOf(
                        ess("w_ins_blank_page", "Blank Page", "Insert", "Pages"),
                        ess("w_ins_page_break", "Page Break", "Insert", "Pages"),
                        pro("w_ins_cover_page", "Cover Page", "Insert", "Pages")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Tables", listOf(
                        ess("w_ins_table", "Insert Table Grid", "Insert", "Tables"),
                        pro("w_ins_draw_table", "Draw Table", "Insert", "Tables"),
                        pro("w_ins_excel_embed", "Sheet Table Embed", "Insert", "Tables")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Illustrations", listOf(
                        ess("w_ins_pictures", "Pictures", "Insert", "Illustrations"),
                        ess("w_ins_shapes", "Shapes", "Insert", "Illustrations"),
                        pro("w_ins_icons", "Icons", "Insert", "Illustrations"),
                        pro("w_ins_3d_models", "3D Models", "Insert", "Illustrations"),
                        pro("w_ins_smartart", "SmartArt", "Insert", "Illustrations"),
                        pro("w_ins_charts", "Charts", "Insert", "Illustrations"),
                        pro("w_ins_screenshot", "Screenshot", "Insert", "Illustrations")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Links", listOf(
                        pro("w_ins_hyperlink", "Hyperlink", "Insert", "Links"),
                        pro("w_ins_bookmark", "Bookmark", "Insert", "Links"),
                        pro("w_ins_xref", "Cross-reference", "Insert", "Links")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Header & Footer", listOf(
                        ess("w_ins_header", "Header", "Insert", "Header & Footer"),
                        ess("w_ins_footer", "Footer", "Insert", "Header & Footer"),
                        ess("w_ins_page_num", "Page Number", "Insert", "Header & Footer")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Text", listOf(
                        pro("w_ins_text_box", "Text Box", "Insert", "Text"),
                        pro("w_ins_quick_parts", "Quick Parts", "Insert", "Text"),
                        pro("w_ins_wordart", "WordArt", "Insert", "Text"),
                        pro("w_ins_drop_cap", "Drop Cap", "Insert", "Text"),
                        pro("w_ins_signature", "Signature Line", "Insert", "Text"),
                        pro("w_ins_datetime", "Date & Time", "Insert", "Text")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Symbols", listOf(
                        pro("w_ins_equation", "Equation", "Insert", "Symbols"),
                        pro("w_ins_symbol", "Symbol", "Insert", "Symbols")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Draw",
            isProOnlyTab = true,
            groups = listOf(
                RibbonGroupSpec(
                    "Draw", "Tools", listOf(
                        pro("w_draw_select", "Select", "Draw", "Tools"),
                        pro("w_draw_touch", "Draw with Touch", "Draw", "Tools"),
                        pro("w_draw_eraser", "Eraser", "Draw", "Tools"),
                        pro("w_draw_pens", "Pens", "Draw", "Tools"),
                        pro("w_draw_highlighters", "Highlighters", "Draw", "Tools")
                    )
                ),
                RibbonGroupSpec(
                    "Draw", "Convert", listOf(
                        pro("w_draw_ink_shape", "Ink to Shape", "Draw", "Convert"),
                        pro("w_draw_ink_math", "Ink to Math", "Draw", "Convert")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Design",
            isProOnlyTab = true,
            groups = listOf(
                RibbonGroupSpec(
                    "Design", "Document Formatting", listOf(
                        pro("w_des_themes", "Themes", "Design", "Document Formatting"),
                        pro("w_des_style_sets", "Style Sets", "Design", "Document Formatting"),
                        pro("w_des_colors", "Color Palettes", "Design", "Document Formatting"),
                        pro("w_des_fonts", "Font Sets", "Design", "Document Formatting"),
                        pro("w_des_para_spacing", "Paragraph Spacing", "Design", "Document Formatting")
                    )
                ),
                RibbonGroupSpec(
                    "Design", "Page Background", listOf(
                        pro("w_des_watermark", "Watermark", "Design", "Page Background"),
                        pro("w_des_page_color", "Page Color", "Design", "Page Background"),
                        pro("w_des_page_borders", "Page Borders", "Design", "Page Background")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Layout",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Layout", "Page Setup", listOf(
                        ess("w_lay_margins", "Margins", "Layout", "Page Setup"),
                        ess("w_lay_orientation", "Orientation", "Layout", "Page Setup"),
                        ess("w_lay_size", "Size", "Layout", "Page Setup"),
                        pro("w_lay_columns", "Columns", "Layout", "Page Setup"),
                        pro("w_lay_breaks", "Section Breaks", "Layout", "Page Setup"),
                        pro("w_lay_line_numbers", "Line Numbers", "Layout", "Page Setup")
                    )
                ),
                RibbonGroupSpec(
                    "Layout", "Paragraph", listOf(
                        pro("w_lay_indent", "Indent (Left/Right)", "Layout", "Paragraph"),
                        pro("w_lay_spacing", "Spacing (Before/After)", "Layout", "Paragraph")
                    )
                ),
                RibbonGroupSpec(
                    "Layout", "Arrange", listOf(
                        pro("w_lay_position", "Position", "Layout", "Arrange"),
                        pro("w_lay_bring_fwd", "Bring Forward", "Layout", "Arrange"),
                        pro("w_lay_send_bwd", "Send Backward", "Layout", "Arrange"),
                        pro("w_lay_sel_pane", "Selection Pane", "Layout", "Arrange"),
                        pro("w_lay_align", "Align", "Layout", "Arrange")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "References",
            isProOnlyTab = true,
            groups = listOf(
                RibbonGroupSpec(
                    "References", "Table of Contents", listOf(
                        pro("w_ref_toc", "Table of Contents", "References", "Table of Contents")
                    )
                ),
                RibbonGroupSpec(
                    "References", "Footnotes", listOf(
                        pro("w_ref_footnote", "Footnotes", "References", "Footnotes"),
                        pro("w_ref_endnote", "Endnotes", "References", "Footnotes")
                    )
                ),
                RibbonGroupSpec(
                    "References", "Citations & Captions", listOf(
                        pro("w_ref_citations", "Citations & Bib.", "References", "Citations & Captions"),
                        pro("w_ref_caption", "Insert Caption", "References", "Citations & Captions"),
                        pro("w_ref_figures", "Table of Figures", "References", "Citations & Captions")
                    )
                ),
                RibbonGroupSpec(
                    "References", "Index", listOf(
                        pro("w_ref_mark_entry", "Mark Entry", "References", "Index"),
                        pro("w_ref_insert_index", "Insert Index", "References", "Index")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Review",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Review", "Proofing", listOf(
                        ess("w_rev_spelling", "Spelling & Grammar", "Review", "Proofing"),
                        ess("w_rev_word_count", "Word Count", "Review", "Proofing"),
                        pro("w_rev_thesaurus", "Thesaurus", "Review", "Proofing")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Speech & Language", listOf(
                        pro("w_rev_read_aloud", "Read Aloud", "Review", "Speech & Language"),
                        pro("w_rev_access", "Check Accessibility", "Review", "Speech & Language"),
                        pro("w_rev_translate", "Translate", "Review", "Speech & Language"),
                        pro("w_rev_language", "Language", "Review", "Speech & Language")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Comments", listOf(
                        pro("w_rev_comment_new", "New Comment", "Review", "Comments"),
                        pro("w_rev_comment_del", "Delete Comment", "Review", "Comments"),
                        pro("w_rev_comment_prev", "Previous Comment", "Review", "Comments"),
                        pro("w_rev_comment_next", "Next Comment", "Review", "Comments")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Tracking", listOf(
                        ess("w_rev_track", "Track Changes", "Review", "Tracking"),
                        ess("w_rev_accept_reject", "Accept/Reject", "Review", "Tracking")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Compare & Protect", listOf(
                        pro("w_rev_compare", "Compare", "Review", "Compare & Protect"),
                        pro("w_rev_restrict", "Restrict Editing", "Review", "Compare & Protect")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "View",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "View", "Views", listOf(
                        ess("w_view_print", "Print Layout", "View", "Views"),
                        ess("w_view_read", "Read Mode", "View", "Views"),
                        pro("w_view_outline", "Outline", "View", "Views"),
                        pro("w_view_draft", "Draft", "View", "Views")
                    )
                ),
                RibbonGroupSpec(
                    "View", "Show", listOf(
                        ess("w_view_ruler", "Ruler", "View", "Show"),
                        ess("w_view_nav_pane", "Navigation Pane", "View", "Show"),
                        pro("w_view_gridlines", "Gridlines", "View", "Show")
                    )
                ),
                RibbonGroupSpec(
                    "View", "Zoom", listOf(
                        ess("w_view_zoom", "Zoom", "View", "Zoom")
                    )
                )
            )
        )
    )

    // =========================================================================
    // B. STREAMLINED SPREADSHEET (EXCEL) FEATURE TREE (No Themes / No Clutter)
    // =========================================================================
    val EXCEL_TREE: List<RibbonTabSpec> = listOf(
        RibbonTabSpec(
            name = "Home",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Home", "Clipboard", listOf(
                        ess("x_home_paste", "Paste", "Home", "Clipboard"),
                        ess("x_home_cut", "Cut", "Home", "Clipboard"),
                        ess("x_home_copy", "Copy", "Home", "Clipboard"),
                        ess("x_home_painter", "Format Painter", "Home", "Clipboard")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Font", listOf(
                        ess("x_home_font_family", "Font Family", "Home", "Font"),
                        ess("x_home_size", "Font Size", "Home", "Font"),
                        ess("x_home_bold", "Bold", "Home", "Font"),
                        ess("x_home_italic", "Italic", "Home", "Font"),
                        ess("x_home_underline", "Underline", "Home", "Font"),
                        pro("x_home_strike", "Strikethrough", "Home", "Font"),
                        ess("x_home_borders", "Borders", "Home", "Font"),
                        ess("x_home_fill_color", "Fill Color", "Home", "Font"),
                        ess("x_home_font_color", "Font Color", "Home", "Font")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Alignment", listOf(
                        ess("x_home_valign", "Vertical Align", "Home", "Alignment"),
                        ess("x_home_halign", "Horizontal Align", "Home", "Alignment"),
                        pro("x_home_indent", "Indent", "Home", "Alignment"),
                        pro("x_home_orientation", "Text Orientation", "Home", "Alignment"),
                        ess("x_home_wrap", "Wrap Text", "Home", "Alignment"),
                        ess("x_home_merge", "Merge & Center", "Home", "Alignment")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Number", listOf(
                        ess("x_home_num_fmt", "Number Format", "Home", "Number"),
                        ess("x_home_currency", "Currency Symbol", "Home", "Number"),
                        ess("x_home_pct", "Percent Style (%)", "Home", "Number"),
                        pro("x_home_comma", "Comma Style (,)", "Home", "Number"),
                        ess("x_home_inc_dec", "Inc/Dec Decimal", "Home", "Number")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Styles", listOf(
                        ess("x_home_cond_fmt", "Conditional Formatting", "Home", "Styles"),
                        ess("x_home_fmt_table", "Format as Table", "Home", "Styles"),
                        pro("x_home_cell_styles", "Cell Styles", "Home", "Styles")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Cells", listOf(
                        ess("x_home_insert_cell", "Insert Cells/R/C", "Home", "Cells"),
                        ess("x_home_delete_cell", "Delete Cells/R/C", "Home", "Cells"),
                        ess("x_home_format_cell", "Format (Row/Col/AutoFit)", "Home", "Cells")
                    )
                ),
                RibbonGroupSpec(
                    "Home", "Editing", listOf(
                        ess("x_home_autosum", "AutoSum", "Home", "Editing"),
                        pro("x_home_fill", "Fill (Down/Right/Flash)", "Home", "Editing"),
                        ess("x_home_clear_all", "Clear (All/Fmt/Content)", "Home", "Editing"),
                        ess("x_home_sort_filter", "Sort & Filter", "Home", "Editing"),
                        ess("x_home_find_select", "Find & Select", "Home", "Editing")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Insert",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Insert", "Tables", listOf(
                        ess("x_ins_pivot", "PivotTable", "Insert", "Tables"),
                        ess("x_ins_table", "Table", "Insert", "Tables")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Illustrations", listOf(
                        ess("x_ins_pictures", "Pictures", "Insert", "Illustrations"),
                        pro("x_ins_shapes", "Shapes", "Insert", "Illustrations"),
                        pro("x_ins_icons", "Icons", "Insert", "Illustrations")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Charts", listOf(
                        ess("x_ins_charts", "Charts Gallery", "Insert", "Charts")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Sparklines & Filters", listOf(
                        pro("x_ins_sparkline", "Sparklines", "Insert", "Sparklines & Filters"),
                        pro("x_ins_slicer", "Slicer", "Insert", "Sparklines & Filters")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Links & Controls", listOf(
                        ess("x_ins_hyperlink", "Link", "Insert", "Links & Controls"),
                        ess("x_ins_checkbox", "Checkbox", "Insert", "Links & Controls"),
                        pro("x_ins_comment", "Note / Comment", "Insert", "Links & Controls"),
                        pro("x_ins_controls", "Form Controls", "Insert", "Links & Controls")
                    )
                ),
                RibbonGroupSpec(
                    "Insert", "Text & Symbols", listOf(
                        pro("x_ins_textbox", "Text Box", "Insert", "Text & Symbols"),
                        pro("x_ins_hdr_ftr", "Header & Footer", "Insert", "Text & Symbols"),
                        pro("x_ins_equation", "Equation", "Insert", "Text & Symbols"),
                        pro("x_ins_symbol", "Symbol", "Insert", "Text & Symbols")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Draw",
            isProOnlyTab = true,
            groups = listOf(
                RibbonGroupSpec(
                    "Draw", "Drawing Tools", listOf(
                        pro("x_draw_pens", "Pens, Highlighter & Eraser", "Draw", "Drawing Tools"),
                        pro("x_draw_ink_shape", "Ink to Shape", "Draw", "Drawing Tools")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Page Layout",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Page Layout", "Page Setup", listOf(
                        ess("x_pl_preview", "Print Preview", "Page Layout", "Page Setup"),
                        ess("x_pl_margins", "Margins", "Page Layout", "Page Setup"),
                        ess("x_pl_orientation", "Orientation", "Page Layout", "Page Setup"),
                        ess("x_pl_size", "Size", "Page Layout", "Page Setup"),
                        ess("x_pl_print_area", "Print Area", "Page Layout", "Page Setup"),
                        pro("x_pl_breaks", "Breaks", "Page Layout", "Page Setup"),
                        pro("x_pl_print_titles", "Print Titles", "Page Layout", "Page Setup")
                    )
                ),
                RibbonGroupSpec(
                    "Page Layout", "Scale to Fit", listOf(
                        pro("x_pl_scale_fit", "Width / Height / Scale %", "Page Layout", "Scale to Fit")
                    )
                ),
                RibbonGroupSpec(
                    "Page Layout", "Sheet Options", listOf(
                        ess("x_pl_gridlines", "Gridlines (View / Print)", "Page Layout", "Sheet Options"),
                        ess("x_pl_headings", "Headings (View / Print)", "Page Layout", "Sheet Options")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Formulas",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Formulas", "Function Library", listOf(
                        ess("x_fx_insert", "Insert Function (fx)", "Formulas", "Function Library"),
                        ess("x_fx_autosum", "AutoSum", "Formulas", "Function Library"),
                        pro("x_fx_categories", "Function Categories", "Formulas", "Function Library")
                    )
                ),
                RibbonGroupSpec(
                    "Formulas", "Defined Names", listOf(
                        pro("x_fx_name_mgr", "Name Manager", "Formulas", "Defined Names")
                    )
                ),
                RibbonGroupSpec(
                    "Formulas", "Formula Auditing", listOf(
                        pro("x_fx_trace", "Trace Precedents / Dependents", "Formulas", "Formula Auditing"),
                        pro("x_fx_show", "Show Formulas", "Formulas", "Formula Auditing"),
                        pro("x_fx_error_chk", "Error Checking", "Formulas", "Formula Auditing"),
                        pro("x_fx_evaluate", "Evaluate Formula", "Formulas", "Formula Auditing")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Data",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Data", "Import", listOf(
                        pro("x_data_import_csv", "Import CSV / XLSX", "Data", "Import")
                    )
                ),
                RibbonGroupSpec(
                    "Data", "Sort & Filter", listOf(
                        ess("x_data_sort", "Sort A–Z / Z–A", "Data", "Sort & Filter"),
                        ess("x_data_filter", "Filter / Clear / Reapply", "Data", "Sort & Filter"),
                        pro("x_data_adv_filter", "Advanced Filter", "Data", "Sort & Filter")
                    )
                ),
                RibbonGroupSpec(
                    "Data", "Data Tools", listOf(
                        pro("x_data_t2c", "Text to Columns", "Data", "Data Tools"),
                        pro("x_data_flash", "Flash Fill", "Data", "Data Tools"),
                        ess("x_data_dedup", "Remove Duplicates", "Data", "Data Tools"),
                        ess("x_data_validate", "Data Validation", "Data", "Data Tools")
                    )
                ),
                RibbonGroupSpec(
                    "Data", "Forecast", listOf(
                        pro("x_data_goal_seek", "What-If / Goal Seek", "Data", "Forecast"),
                        pro("x_data_forecast", "Forecast Sheet", "Data", "Forecast"),
                        pro("x_data_stats", "Data Analysis", "Data", "Forecast")
                    )
                ),
                RibbonGroupSpec(
                    "Data", "Outline", listOf(
                        pro("x_data_outline", "Group / Ungroup / Subtotal", "Data", "Outline")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "Review",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "Review", "Proofing", listOf(
                        ess("x_rev_error_chk", "Error Check", "Review", "Proofing")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Comments", listOf(
                        ess("x_rev_comments", "New Note", "Review", "Comments")
                    )
                ),
                RibbonGroupSpec(
                    "Review", "Protect", listOf(
                        ess("x_rev_protect_sheet", "Protect Sheet", "Review", "Protect"),
                        pro("x_rev_share", "Share Workbook", "Review", "Protect")
                    )
                )
            )
        ),
        RibbonTabSpec(
            name = "View",
            isProOnlyTab = false,
            groups = listOf(
                RibbonGroupSpec(
                    "View", "Workbook Views", listOf(
                        ess("x_view_normal", "Normal", "View", "Workbook Views"),
                        ess("x_view_page_layout", "Page Layout", "View", "Workbook Views"),
                        ess("x_view_page_break", "Page Break Preview", "View", "Workbook Views")
                    )
                ),
                RibbonGroupSpec(
                    "View", "Show", listOf(
                        ess("x_view_gridlines", "Gridlines", "View", "Show"),
                        ess("x_view_headings", "Headings", "View", "Show"),
                        pro("x_view_formulas", "Formulas", "View", "Show")
                    )
                ),
                RibbonGroupSpec(
                    "View", "Freeze Panes", listOf(
                        ess("x_view_freeze", "Freeze Panes", "View", "Freeze Panes")
                    )
                ),
                RibbonGroupSpec(
                    "View", "Zoom", listOf(
                        ess("x_view_zoom", "Zoom Presets", "View", "Zoom")
                    )
                )
            )
        )
    )
}
