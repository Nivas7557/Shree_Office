package shree.office.data

import shree.office.model.*

// Metadata descriptor for each built-in starter template in the Templates gallery
data class OfficeTemplateItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: OfficeFileType,
    val badge: String
)

// Factory providing blank and ready-to-edit desktop-class starter templates for Writer, Sheets, and Slides
object OfficeTemplates {

    val CATALOG = listOf(
        OfficeTemplateItem("doc_blank", "Blank Document", "Clean A4 desktop page", OfficeFileType.DOC, "Blank"),
        OfficeTemplateItem("doc_welcome_guide", "Feature & Usage Guide", "Complete handbook for tools, AI & shortcuts", OfficeFileType.DOC, "Guide"),
        OfficeTemplateItem("doc_exec_brief", "Executive Brief", "Structured summary, metrics table & callouts", OfficeFileType.DOC, "Business"),
        OfficeTemplateItem("doc_proposal", "Official Letter", "Formal correspondence with ref & sign-off", OfficeFileType.DOC, "Official"),
        OfficeTemplateItem("doc_resume", "Modern Resume (CV)", "Clean typographic experience & skills", OfficeFileType.DOC, "Career"),
        OfficeTemplateItem("doc_meeting", "Meeting Minutes", "Agenda, attendees & action checklist", OfficeFileType.DOC, "Office"),
        OfficeTemplateItem("doc_invoice", "GST Tax Invoice", "Itemized billing table & tax breakdown", OfficeFileType.DOC, "Finance"),

        OfficeTemplateItem("xl_blank", "Blank Workbook", "Clean spreadsheet with formula bar", OfficeFileType.SHEET, "Blank"),
        OfficeTemplateItem("xl_project_tracker", "Project Budget & KPI", "Multi-tab live budget + formula quick guide", OfficeFileType.SHEET, "Tracker"),
        OfficeTemplateItem("xl_budget", "Monthly Budget", "Income vs expense with SUM, IF & charts", OfficeFileType.SHEET, "Finance"),
        OfficeTemplateItem("xl_gst", "GST Sales Register", "Auto CGST/SGST & dynamic FILTER", OfficeFileType.SHEET, "Tax/GST"),
        OfficeTemplateItem("xl_sales", "Regional KPI Matrix", "Targets, sparklines & leaderboard", OfficeFileType.SHEET, "Analytics"),
        OfficeTemplateItem("xl_emi", "Loan EMI Schedule", "PMT, IPMT & PPMT amortization table", OfficeFileType.SHEET, "Finance"),

        OfficeTemplateItem("ppt_blank", "Blank Presentation", "Clean 16:9 widescreen slide", OfficeFileType.SLIDE, "Blank"),
        OfficeTemplateItem("ppt_strategy_deck", "Feature & Strategy Deck", "Clean widescreen workflow & KPI slides", OfficeFileType.SLIDE, "Guide"),
        OfficeTemplateItem("ppt_pitch", "Executive Brief Deck", "Title, KPI cards & quarterly chart", OfficeFileType.SLIDE, "Business"),
        OfficeTemplateItem("ppt_review", "Quarterly Review", "Highlights, comparisons & Q1 focus", OfficeFileType.SLIDE, "Report"),
        OfficeTemplateItem("ppt_product", "Release Overview", "Architecture pillars & deliverables", OfficeFileType.SLIDE, "Project")
    )

    // Builds a fresh DocDocument from a template ID with realistic, ready-to-edit content
    fun createDoc(templateId: String): DocDocument = when (templateId) {
        // Authentic desktop-grade Feature & Usage Handbook (2 clean structured pages)
        "doc_welcome_guide", "pdf_welcome_guide" -> DocDocument(
            pageSetup = PageSetup(
                paperTheme = PaperTheme.CRISP,
                showPageNumbers = true,
                headerText = "Shree Office • Desktop Suite Handbook",
                footerText = "Writer • Sheets • Slides • PDF • Hybrid AI"
            ),
            blocks = listOf(
                DocBlock(
                    type = DocBlockType.TITLE,
                    text = "SHREE OFFICE — USER & FEATURE GUIDE",
                    style = TextFormatStyle(fontSizeSp = 21f, bold = true, textColorHex = "#0F172A", spaceAfterDp = 3)
                ),
                DocBlock(
                    type = DocBlockType.SUBTITLE,
                    text = "Desktop-Class Documents, Spreadsheets, Presentations & Hybrid AI — Built for Zero-Lag Mobile Flow",
                    style = TextFormatStyle(fontSizeSp = 11.5f, italic = true, textColorHex = "#475569", spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(
                    type = DocBlockType.HEADING_1,
                    text = "1. Core Suites & Capabilities",
                    style = TextFormatStyle(fontSizeSp = 14.5f, bold = true, textColorHex = "#1D4ED8", spaceBeforeDp = 4f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Module", "Key Features", "Formats & Export"),
                        listOf("Writer (Docs)", "Rich paragraph styles, tables, rulers, page breaks & comments", ".docx / .txt -> DOCX, Multi-Page PDF"),
                        listOf("Sheets (Grid)", "Live DAG recalculation, 190+ formulas, charts & sparklines", ".xlsx / .csv -> XLSX, CSV, Scaled PDF"),
                        listOf("Slides (Decks)", "16:9 canvas, shapes, charts, speaker notes & Slide Show", ".pptx -> PPTX, Widescreen PDF"),
                        listOf("PDF Studio", "Hardware-accelerated 120 FPS pinch-zoom & page jump", ".pdf -> Print, Share & Instant Reopen")
                    )
                ),
                DocBlock(
                    type = DocBlockType.HEADING_1,
                    text = "2. Hybrid AI Copilot (How to Use)",
                    style = TextFormatStyle(fontSizeSp = 14.5f, bold = true, textColorHex = "#6D28D9", spaceBeforeDp = 8f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.BULLET,
                    text = "Tap the floating AI bubble (bottom-right inside any editor) to open a compact floating overlay without blocking your document.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.BULLET,
                    text = "Switch AI strategy anytime via Engine -> Offline Only (0 MB Zero-RAM or Local weights), Smart Hybrid (Local + Built-in Gemini), Cloud First (Built-in Gemini), or Custom Private API.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.BULLET,
                    text = "In Sheets, ask for formulas (=SUM, =XLOOKUP, =FILTER, =PMT) or direct grid actions (Sort, AutoFit, Filter) and tap Insert / Run directly.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 6)
                ),
                DocBlock(type = DocBlockType.PAGE_BREAK),
                DocBlock(
                    type = DocBlockType.HEADING_1,
                    text = "3. Workspace Navigation, Visuals & Performance",
                    style = TextFormatStyle(fontSizeSp = 14.5f, bold = true, textColorHex = "#047857", spaceAfterDp = 6)
                ),
                DocBlock(
                    type = DocBlockType.NUMBERED,
                    text = "Multi-Tab Windowing: Open multiple documents simultaneously. Minimized tabs stay accessible from the Home left overlay without losing unsaved edits.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.NUMBERED,
                    text = "Overlay Transparency & Contrast: Open Tools -> Themes & Visuals to adjust popup transparency (10%–90%), high-contrast text visuals, and floating bubble spring motion.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.NUMBERED,
                    text = "Ribbon Density & Backstage File Menu: Switch between Essential, Advanced, and Custom toolbars in Tools -> Settings, or tap File inside an editor for Save As, Print Preview, and Share.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.NUMBERED,
                    text = "Instant Reopen & Low-RAM Sleep: Binary mmap snapshots and Room caching reopen files in milliseconds while Tab Sleep preserves RAM automatically.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.CALLOUT,
                    text = "Quick Tip: Long-press or re-tap an active spreadsheet cell to pop up fast Fill, Sort, Format & Formula actions right above your finger.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 6)
                ),
                DocBlock(
                    type = DocBlockType.CHECKLIST,
                    text = "Explore Tools -> Settings -> Templates to start from Executive Brief, GST Register, Loan EMI, or Strategy Deck.",
                    checked = false,
                    style = TextFormatStyle(fontSizeSp = 11f)
                )
            )
        )
        "doc_exec_brief" -> DocDocument(
            pageSetup = PageSetup(
                paperTheme = PaperTheme.CRISP,
                showPageNumbers = true,
                headerText = "Executive Operations Brief",
                footerText = "FY 2026–27"
            ),
            blocks = listOf(
                DocBlock(
                    type = DocBlockType.TITLE,
                    text = "EXECUTIVE BRIEF: Q2 OPERATIONS & DELIVERY",
                    style = TextFormatStyle(fontSizeSp = 19.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 3)
                ),
                DocBlock(
                    type = DocBlockType.SUBTITLE,
                    text = "Prepared for Leadership Review   •   Status: On Track",
                    style = TextFormatStyle(fontSizeSp = 11f, italic = true, textColorHex = "#475569", spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(
                    type = DocBlockType.HEADING_2,
                    text = "Summary",
                    style = TextFormatStyle(fontSizeSp = 13.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Core workflow migrations across regional teams completed ahead of schedule, improving document turnaround and spreadsheet calculation accuracy with deterministic offline exports.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Workstream", "Owner", "Target", "Current Status"),
                        listOf("Finance Reporting", "R. Kulkarni", "Week 4", "Completed"),
                        listOf("Template Standardization", "A. Deshmukh", "Week 6", "In Progress"),
                        listOf("Client PDF Rollout", "S. Nair", "Week 8", "Scheduled")
                    )
                ),
                DocBlock(
                    type = DocBlockType.CALLOUT,
                    text = "Key Decision Required: Approve Q3 automation budget allocation before Friday EOD.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceBeforeDp = 8f)
                )
            )
        )
        "doc_proposal" -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP, showPageNumbers = false),
            blocks = listOf(
                DocBlock(type = DocBlockType.PARAGRAPH, text = "To,", style = TextFormatStyle(fontSizeSp = 11.5f, bold = true, spaceAfterDp = 2)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "The Director, Facility Operations\nCivic Infrastructure Directorate, Hyderabad 500032",
                    style = TextFormatStyle(fontSizeSp = 11.5f, spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Sub: Annual Campus Maintenance & Energy Audit Proposal — FY 2026–27",
                    style = TextFormatStyle(fontSizeSp = 11.5f, bold = true, spaceAfterDp = 6)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Ref: OPS/2026/048   •   Date: 20 March 2026",
                    style = TextFormatStyle(fontSizeSp = 10.5f, textColorHex = "#475569", spaceAfterDp = 10)
                ),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Respected Sir / Madam,", style = TextFormatStyle(fontSizeSp = 11.5f, spaceAfterDp = 6)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "With reference to the annual maintenance cycle, we submit our consolidated operational plan covering preventive HVAC servicing, solar inverter inspection, and LED retrofitting across Blocks A through D.",
                    style = TextFormatStyle(fontSizeSp = 11.5f, spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Implementing the proposed schedule is projected to reduce peak utility load by 18% while maintaining uninterrupted facility uptime throughout the fiscal year. Kindly review and accord approval at your earliest convenience.",
                    style = TextFormatStyle(fontSizeSp = 11.5f, spaceAfterDp = 14)
                ),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Yours faithfully,", style = TextFormatStyle(fontSizeSp = 11.5f, align = HorizontalAlign.RIGHT, spaceAfterDp = 18)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Rohan Kulkarni\nLead Operations Coordinator • +91 98490 22104",
                    style = TextFormatStyle(fontSizeSp = 11.5f, bold = true, align = HorizontalAlign.RIGHT)
                )
            )
        )
        "doc_resume" -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP, showPageNumbers = false),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "ANANYA DESHMUKH", style = TextFormatStyle(fontSizeSp = 20f, bold = true, align = HorizontalAlign.CENTER, spaceAfterDp = 2)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "+91 98490 12480   |   ananya.deshmukh@mail.org   |   Hyderabad, TS",
                    style = TextFormatStyle(fontSizeSp = 10.5f, align = HorizontalAlign.CENTER, textColorHex = "#475569", spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(type = DocBlockType.HEADING_2, text = "PROFESSIONAL SUMMARY", style = TextFormatStyle(fontSizeSp = 12.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 3)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Product systems engineer with 5+ years of experience building offline-first productivity software, high-throughput rendering pipelines, and clean accessible interfaces.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.HEADING_2, text = "EXPERIENCE", style = TextFormatStyle(fontSizeSp = 12.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 3)),
                DocBlock(
                    type = DocBlockType.BULLET,
                    text = "Senior Software Engineer — Deccan Systems (2023–Present): Led core document pagination and vector PDF export engine, cutting export latency by 42%.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 4)
                ),
                DocBlock(
                    type = DocBlockType.BULLET,
                    text = "Software Developer — Narmada Cloud Labs (2021–2023): Built formula parser and multi-sheet dependency graph supporting 190+ spreadsheet functions.",
                    style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.HEADING_2, text = "EDUCATION", style = TextFormatStyle(fontSizeSp = 12.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "B.Tech in Computer Science — National Institute of Technology (2021)", style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)),
                DocBlock(type = DocBlockType.HEADING_2, text = "CORE SKILLS", style = TextFormatStyle(fontSizeSp = 12.5f, bold = true, textColorHex = "#1E3A8A", spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Kotlin • Jetpack Compose • OOXML Parsers • Canvas Rendering • SQLite • Automated Testing", style = TextFormatStyle(fontSizeSp = 11f))
            )
        )
        "doc_meeting" -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "Q2 Sprint & Release Sync", style = TextFormatStyle(fontSizeSp = 18f, bold = true, spaceAfterDp = 4)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Date: 20 Mar 2026   •   Venue: Studio Room B\nAttendees: Vikram Rao, Meera Nair, Karthik Varma, Sneha Iyer",
                    style = TextFormatStyle(fontSizeSp = 11f, textColorHex = "#475569", spaceAfterDp = 8)
                ),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(type = DocBlockType.HEADING_2, text = "Agenda", style = TextFormatStyle(fontSizeSp = 13f, bold = true, spaceAfterDp = 4)),
                DocBlock(type = DocBlockType.NUMBERED, text = "Print Studio scaling & page-break synchronization review", style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.NUMBERED, text = "OOXML round-trip fidelity validation for multi-sheet workbooks", style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.NUMBERED, text = "Release candidate packaging & accessibility verification", style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 8)),
                DocBlock(type = DocBlockType.HEADING_2, text = "Action Items", style = TextFormatStyle(fontSizeSp = 13f, bold = true, spaceAfterDp = 4)),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Finalize A4 landscape gridline export — Vikram — 24 Mar", checked = true, style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Verify touch target coverage across all ribbon popovers — Meera — 25 Mar", checked = false, style = TextFormatStyle(fontSizeSp = 11f, spaceAfterDp = 3)),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Publish updated offline help index — Karthik — 27 Mar", checked = false, style = TextFormatStyle(fontSizeSp = 11f))
            )
        )
        "doc_invoice" -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP, showPageNumbers = false),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "TAX INVOICE", style = TextFormatStyle(fontSizeSp = 19f, bold = true, textColorHex = "#065F46", spaceAfterDp = 2)),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Invoice No: INV-2026-0412   |   Date: 20 Mar 2026   |   GSTIN: 36AABCS1429B1Z",
                    style = TextFormatStyle(fontSizeSp = 10.5f, textColorHex = "#475569", spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Bill To: Deccan Precision Works Pvt. Ltd., Plot 14, Madhapur, Hyderabad 500081",
                    style = TextFormatStyle(fontSizeSp = 11f, bold = true, spaceAfterDp = 8)
                ),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Item / Description", "Qty", "Rate (₹)", "Amount (₹)"),
                        listOf("Workspace UI Architecture Audit", "1", "32,000.00", "32,000.00"),
                        listOf("Offline Vector PDF Engine Setup", "1", "28,000.00", "28,000.00"),
                        listOf("Subtotal", "-", "-", "60,000.00"),
                        listOf("CGST (9%) + SGST (9%)", "-", "-", "10,800.00"),
                        listOf("GRAND TOTAL", "-", "-", "70,800.00")
                    )
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Payment Terms: Net 15 Days • Account: 40920018294 (IFSC: SBIN0004120)",
                    style = TextFormatStyle(fontSizeSp = 10.5f, textColorHex = "#475569", spaceBeforeDp = 10f)
                ),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Authorized Signatory: S. Raghavan",
                    style = TextFormatStyle(fontSizeSp = 11f, bold = true, align = HorizontalAlign.RIGHT, spaceBeforeDp = 16f)
                )
            )
        )
        else -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP, showPageNumbers = false),
            blocks = listOf(
                DocBlock(type = DocBlockType.PARAGRAPH, text = "", style = TextFormatStyle())
            )
        )
    }

    // Builds a fresh SheetWorkbook from a template ID with real working formulas
    fun createSheet(templateId: String): SheetWorkbook = when (templateId) {
        // Clean desktop-class 2-tab Excel workbook combining Formula Usage Reference + Live Project Budget
        "xl_project_tracker" -> {
            val hdr = CellStyle(bold = true, bgColorHex = "#0F172A", textColorHex = "#F8FAFC", align = HorizontalAlign.CENTER)
            val subHdr = CellStyle(bold = true, bgColorHex = "#ECFDF5", textColorHex = "#065F46")
            val cur = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            val tot = CellStyle(bold = true, bgColorHex = "#064E3B", textColorHex = "#ECFDF5", numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            val budgetCells = mapOf(
                "A1" to SheetCell("Department / Stream", hdr), "B1" to SheetCell("Allocated", hdr), "C1" to SheetCell("Actual Spend", hdr), "D1" to SheetCell("Remaining", hdr), "E1" to SheetCell("Status", hdr),
                "A2" to SheetCell("Product Engineering"), "B2" to SheetCell("145000", cur), "C2" to SheetCell("136500", cur), "D2" to SheetCell("=B2-C2", cur), "E2" to SheetCell("=IF(C2<=B2,\"On Track\",\"Over\")"),
                "A3" to SheetCell("Design Systems"), "B3" to SheetCell("55000", cur), "C3" to SheetCell("51200", cur), "D3" to SheetCell("=B3-C3", cur), "E3" to SheetCell("=IF(C3<=B3,\"On Track\",\"Over\")"),
                "A4" to SheetCell("Infrastructure & QA"), "B4" to SheetCell("38000", cur), "C4" to SheetCell("40400", cur), "D4" to SheetCell("=B4-C4", cur), "E4" to SheetCell("=IF(C4<=B4,\"On Track\",\"Over\")"),
                "A5" to SheetCell("Operations"), "B5" to SheetCell("24000", cur), "C5" to SheetCell("21800", cur), "D5" to SheetCell("=B5-C5", cur), "E5" to SheetCell("=IF(C5<=B5,\"On Track\",\"Over\")"),
                "A6" to SheetCell("GRAND TOTAL", tot), "B6" to SheetCell("=SUM(B2:B5)", tot), "C6" to SheetCell("=SUM(C2:C5)", tot), "D6" to SheetCell("=SUM(D2:D5)", tot), "E6" to SheetCell("=COUNTIF(E2:E5,\"On Track\")&\"/4 OK\"", tot)
            )
            val usageCells = mapOf(
                "A1" to SheetCell("Action / Formula", hdr), "B1" to SheetCell("How It Works", hdr), "C1" to SheetCell("Live Demo Result", hdr),
                "A2" to SheetCell("=SUM(Range)", subHdr), "B2" to SheetCell("Totals all numeric values in range"), "C2" to SheetCell("=SUM(14500,28500,12000)"),
                "A3" to SheetCell("=IF(Cond, T, F)", subHdr), "B3" to SheetCell("Flags budget status automatically"), "C3" to SheetCell("=IF(C2>50000,\"Approved\",\"Review\")"),
                "A4" to SheetCell("=ROUND(Val, 2)", subHdr), "B4" to SheetCell("Calculates 18% GST cleanly"), "C4" to SheetCell("=ROUND(C2*0.18,2)"),
                "A5" to SheetCell("=PMT(Rate, N, P)", subHdr), "B5" to SheetCell("Monthly EMI on ₹5L @ 9% / 60m"), "C5" to SheetCell("=ROUND(ABS(PMT(0.09/12,60,500000)),0)"),
                "A7" to SheetCell("Desktop Shortcuts:", CellStyle(bold = true)),
                "A8" to SheetCell("• Re-tap any selected cell for instant Sort, Fill, or AI Formula."),
                "A9" to SheetCell("• Drag column/row edges or tap AutoFit in the Format tab."),
                "A10" to SheetCell("• Open AI bubble to ask Telugu/English formula questions.")
            )
            SheetWorkbook(
                sheets = listOf(
                    Worksheet(
                        name = "Budget Model",
                        cells = budgetCells,
                        colWidthsDp = mapOf(0 to 160f, 1 to 105f, 2 to 105f, 3 to 105f, 4 to 95f),
                        frozenRows = 1,
                        conditionalRules = listOf(
                            ConditionalRule(colIndex = 4, operator = "=", threshold = "Over", fillHex = "#7F1D1D", textHex = "#FCA5A5"),
                            ConditionalRule(colIndex = 4, operator = "=", threshold = "On Track", fillHex = "#14532D", textHex = "#86EFAC")
                        ),
                        charts = listOf(
                            SheetChart(title = "Department Spend", kind = ChartKind.BAR, labelCol = 0, valueCol = 2, startRow = 1, endRow = 4)
                        )
                    ),
                    Worksheet(
                        name = "Formula Guide",
                        cells = usageCells,
                        colWidthsDp = mapOf(0 to 145f, 1 to 220f, 2 to 135f),
                        frozenRows = 1
                    )
                )
            )
        }
        "xl_budget" -> {
            val headerStyle = CellStyle(bold = true, bgColorHex = "#1E3A8A", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER)
            val moneyStyle = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            val pctStyle = CellStyle(numberFormat = NumberFormatType.PERCENT, decimals = 1, align = HorizontalAlign.RIGHT)
            val totalStyle = CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7", numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)

            val cells = mutableMapOf(
                "A1" to SheetCell("Category", headerStyle),
                "B1" to SheetCell("Budget", headerStyle),
                "C1" to SheetCell("Actual", headerStyle),
                "D1" to SheetCell("Variance", headerStyle),
                "E1" to SheetCell("Used %", headerStyle),
                "F1" to SheetCell("Status", headerStyle),

                "A2" to SheetCell("Housing & Rent"),
                "B2" to SheetCell("25000", moneyStyle),
                "C2" to SheetCell("25000", moneyStyle),
                "D2" to SheetCell("=B2-C2", moneyStyle),
                "E2" to SheetCell("=C2/B2", pctStyle),
                "F2" to SheetCell("=IF(C2<=B2,\"On Track\",\"Over\")"),

                "A3" to SheetCell("Groceries"),
                "B3" to SheetCell("12000", moneyStyle),
                "C3" to SheetCell("10850", moneyStyle),
                "D3" to SheetCell("=B3-C3", moneyStyle),
                "E3" to SheetCell("=C3/B3", pctStyle),
                "F3" to SheetCell("=IF(C3<=B3,\"On Track\",\"Over\")"),

                "A4" to SheetCell("Transport"),
                "B4" to SheetCell("6000", moneyStyle),
                "C4" to SheetCell("6750", moneyStyle),
                "D4" to SheetCell("=B4-C4", moneyStyle),
                "E4" to SheetCell("=C4/B4", pctStyle),
                "F4" to SheetCell("=IF(C4<=B4,\"On Track\",\"Over\")"),

                "A5" to SheetCell("Utilities & Net"),
                "B5" to SheetCell("4500", moneyStyle),
                "C5" to SheetCell("4200", moneyStyle),
                "D5" to SheetCell("=B5-C5", moneyStyle),
                "E5" to SheetCell("=C5/B5", pctStyle),
                "F5" to SheetCell("=IF(C5<=B5,\"On Track\",\"Over\")"),

                "A6" to SheetCell("Dining & Leisure"),
                "B6" to SheetCell("5500", moneyStyle),
                "C6" to SheetCell("4900", moneyStyle),
                "D6" to SheetCell("=B6-C6", moneyStyle),
                "E6" to SheetCell("=C6/B6", pctStyle),
                "F6" to SheetCell("=IF(C6<=B6,\"On Track\",\"Over\")"),

                "A7" to SheetCell("TOTAL", CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7")),
                "B7" to SheetCell("=SUM(B2:B6)", totalStyle),
                "C7" to SheetCell("=SUM(C2:C6)", totalStyle),
                "D7" to SheetCell("=SUM(D2:D6)", totalStyle),
                "E7" to SheetCell("=C7/B7", CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7", numberFormat = NumberFormatType.PERCENT, decimals = 1, align = HorizontalAlign.RIGHT)),
                "F7" to SheetCell("=COUNTIF(F2:F6,\"Over\")&\" Over\"", CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7")),

                "A9" to SheetCell("Average Spend", CellStyle(bold = true)),
                "B9" to SheetCell("=AVERAGE(C2:C6)", moneyStyle),
                "A10" to SheetCell("Highest Spend", CellStyle(bold = true)),
                "B10" to SheetCell("=MAX(C2:C6)", moneyStyle)
            )
            SheetWorkbook(
                sheets = listOf(
                    Worksheet(
                        name = "Monthly Budget",
                        cells = cells,
                        frozenRows = 1,
                        conditionalRules = listOf(
                            ConditionalRule(colIndex = 5, operator = "=", threshold = "Over", fillHex = "#7F1D1D", textHex = "#FCA5A5"),
                            ConditionalRule(colIndex = 5, operator = "=", threshold = "On Track", fillHex = "#14532D", textHex = "#86EFAC")
                        ),
                        charts = listOf(
                            SheetChart(title = "Actual Spend by Category", kind = ChartKind.BAR, labelCol = 0, valueCol = 2, startRow = 1, endRow = 5)
                        )
                    ),
                    Worksheet(
                        name = "Summary",
                        cells = mapOf(
                            "A1" to SheetCell("Metric", headerStyle),
                            "B1" to SheetCell("Value", headerStyle),
                            "A2" to SheetCell("Total Planned"),
                            "B2" to SheetCell("='Monthly Budget'!B7", moneyStyle),
                            "A3" to SheetCell("Total Spent"),
                            "B3" to SheetCell("='Monthly Budget'!C7", moneyStyle),
                            "A4" to SheetCell("Net Savings"),
                            "B4" to SheetCell("=B2-B3", totalStyle)
                        )
                    )
                )
            )
        }
        "xl_gst" -> {
            val hdr = CellStyle(bold = true, bgColorHex = "#1E3A8A", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER)
            val cur = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            val tot = CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7", numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            val cells = mapOf(
                "A1" to SheetCell("Invoice", hdr),
                "B1" to SheetCell("Region", hdr),
                "C1" to SheetCell("Party", hdr),
                "D1" to SheetCell("Taxable", hdr),
                "E1" to SheetCell("CGST 9%", hdr),
                "F1" to SheetCell("SGST 9%", hdr),
                "G1" to SheetCell("Total", hdr),

                "A2" to SheetCell("INV-101"), "B2" to SheetCell("Telangana"), "C2" to SheetCell("Arjun Tech"), "D2" to SheetCell("42000", cur), "E2" to SheetCell("=D2*0.09", cur), "F2" to SheetCell("=D2*0.09", cur), "G2" to SheetCell("=D2+E2+F2", cur),
                "A3" to SheetCell("INV-102"), "B3" to SheetCell("Andhra"), "C3" to SheetCell("Kiran Traders"), "D3" to SheetCell("28500", cur), "E3" to SheetCell("=D3*0.09", cur), "F3" to SheetCell("=D3*0.09", cur), "G3" to SheetCell("=D3+E3+F3", cur),
                "A4" to SheetCell("INV-103"), "B4" to SheetCell("Telangana"), "C4" to SheetCell("Deccan Corp"), "D4" to SheetCell("65000", cur), "E4" to SheetCell("=D4*0.09", cur), "F4" to SheetCell("=D4*0.09", cur), "G4" to SheetCell("=D4+E4+F4", cur),
                "A5" to SheetCell("INV-104"), "B5" to SheetCell("Karnataka"), "C5" to SheetCell("Metro Mart"), "D5" to SheetCell("19000", cur), "E5" to SheetCell("=D5*0.09", cur), "F5" to SheetCell("=D5*0.09", cur), "G5" to SheetCell("=D5+E5+F5", cur),
                "A6" to SheetCell("INV-105"), "B6" to SheetCell("Telangana"), "C6" to SheetCell("Sai Infra"), "D6" to SheetCell("51000", cur), "E6" to SheetCell("=D6*0.09", cur), "F6" to SheetCell("=D6*0.09", cur), "G6" to SheetCell("=D6+E6+F6", cur),

                "A7" to SheetCell("TOTAL", CellStyle(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7")),
                "D7" to SheetCell("=SUM(D2:D6)", tot),
                "E7" to SheetCell("=SUM(E2:E6)", tot),
                "F7" to SheetCell("=SUM(F2:F6)", tot),
                "G7" to SheetCell("=SUM(G2:G6)", tot),

                "A9" to SheetCell("Unique Regions", CellStyle(bold = true)),
                "A10" to SheetCell("=UNIQUE(B2:B6)"),
                "C9" to SheetCell("High Value (>40k)", CellStyle(bold = true)),
                "C10" to SheetCell("=FILTER(A2:D6,D2:D6>40000)")
            )
            SheetWorkbook(
                sheets = listOf(
                    Worksheet(
                        name = "GST Register",
                        cells = cells,
                        frozenRows = 1,
                        slicerCols = listOf(1),
                        conditionalRules = listOf(
                            ConditionalRule(colIndex = 6, operator = "DATA_BAR", threshold = "", fillHex = "#10B981", textHex = "#FFFFFF")
                        ),
                        charts = listOf(
                            SheetChart(title = "Invoice Totals", kind = ChartKind.BAR, labelCol = 2, valueCol = 6, startRow = 1, endRow = 5)
                        )
                    )
                )
            )
        }
        "xl_sales" -> {
            val hdr = CellStyle(bold = true, bgColorHex = "#065F46", textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER)
            val cur = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 0, align = HorizontalAlign.RIGHT)
            SheetWorkbook(
                sheets = listOf(
                    Worksheet(
                        name = "Q4 Sales",
                        cells = mapOf(
                            "A1" to SheetCell("Region", hdr),
                            "B1" to SheetCell("Q1", hdr),
                            "C1" to SheetCell("Q2", hdr),
                            "D1" to SheetCell("Q3", hdr),
                            "E1" to SheetCell("Q4", hdr),
                            "F1" to SheetCell("Total", hdr),
                            "G1" to SheetCell("Trend", hdr),
                            "A2" to SheetCell("South"), "B2" to SheetCell("82000", cur), "C2" to SheetCell("94000", cur), "D2" to SheetCell("108000", cur), "E2" to SheetCell("125000", cur), "F2" to SheetCell("=SUM(B2:E2)", cur),
                            "A3" to SheetCell("West"), "B3" to SheetCell("96000", cur), "C3" to SheetCell("89000", cur), "D3" to SheetCell("114000", cur), "E3" to SheetCell("139000", cur), "F3" to SheetCell("=SUM(B3:E3)", cur),
                            "A4" to SheetCell("North"), "B4" to SheetCell("71000", cur), "C4" to SheetCell("78000", cur), "D4" to SheetCell("85000", cur), "E4" to SheetCell("98000", cur), "F4" to SheetCell("=SUM(B4:E4)", cur),
                            "A5" to SheetCell("East"), "B5" to SheetCell("58000", cur), "C5" to SheetCell("64000", cur), "D5" to SheetCell("61000", cur), "E5" to SheetCell("79000", cur), "F5" to SheetCell("=SUM(B5:E5)", cur),
                            "A6" to SheetCell("Central"), "B6" to SheetCell("44000", cur), "C6" to SheetCell("52000", cur), "D6" to SheetCell("63000", cur), "E6" to SheetCell("72000", cur), "F6" to SheetCell("=SUM(B6:E6)", cur),
                            "A8" to SheetCell("Unique Regions", CellStyle(bold = true)),
                            "A9" to SheetCell("=UNIQUE(A2:A6)"),
                            "C8" to SheetCell("Sorted High->Low", CellStyle(bold = true)),
                            "C9" to SheetCell("=SORT(F2:F6,1,-1)"),
                            "E8" to SheetCell("Total Sum", CellStyle(bold = true)),
                            "E9" to SheetCell("=SUM(F2:F6)", cur.copy(bold = true))
                        ),
                        sparklines = mapOf(
                            "G2" to "LINE:B2:E2",
                            "G3" to "BAR:B3:E3",
                            "G4" to "LINE:B4:E4",
                            "G5" to "WINLOSS:B5:E5",
                            "G6" to "BAR:B6:E6"
                        ),
                        slicerCols = listOf(0),
                        conditionalRules = listOf(
                            ConditionalRule(colIndex = 5, operator = "HEATMAP", threshold = "", fillHex = "#10B981", textHex = "#FFFFFF")
                        ),
                        charts = listOf(
                            SheetChart(title = "Regional Revenue", kind = ChartKind.PIE, labelCol = 0, valueCol = 5, startRow = 1, endRow = 4)
                        )
                    )
                )
            )
        }
        "xl_emi" -> {
            val hdr = CellStyle(bold = true, bgColorHex = "#312E81", textColorHex = "#E0E7FF")
            val cur = CellStyle(numberFormat = NumberFormatType.CURRENCY_INR, decimals = 2, align = HorizontalAlign.RIGHT)
            val pct = CellStyle(numberFormat = NumberFormatType.PERCENT, decimals = 2, align = HorizontalAlign.RIGHT)
            val cells = mutableMapOf(
                "A1" to SheetCell("Loan Parameter", hdr), "B1" to SheetCell("Value", hdr),
                "A2" to SheetCell("Principal Amount"), "B2" to SheetCell("1000000", cur),
                "A3" to SheetCell("Annual Interest Rate"), "B3" to SheetCell("0.085", pct),
                "A4" to SheetCell("Tenure (Months)"), "B4" to SheetCell("60", CellStyle(align = HorizontalAlign.RIGHT)),
                "A6" to SheetCell("Monthly EMI", CellStyle(bold = true)), "B6" to SheetCell("=ABS(PMT(B3/12,B4,B2))", cur.copy(bold = true, bgColorHex = "#14532D", textColorHex = "#DCFCE7")),
                "A7" to SheetCell("Total Payment", CellStyle(bold = true)), "B7" to SheetCell("=B6*B4", cur),
                "A8" to SheetCell("Total Interest", CellStyle(bold = true)), "B8" to SheetCell("=B7-B2", cur),

                "A10" to SheetCell("Month", hdr), "B10" to SheetCell("Interest (IPMT)", hdr), "C10" to SheetCell("Principal (PPMT)", hdr), "D10" to SheetCell("EMI Check", hdr)
            )
            for (m in 1..12) {
                val r = 10 + m
                cells["A$r"] = SheetCell("$m", CellStyle(align = HorizontalAlign.CENTER))
                cells["B$r"] = SheetCell("=ABS(IPMT(\$B\$3/12,A$r,\$B\$4,\$B\$2))", cur)
                cells["C$r"] = SheetCell("=ABS(PPMT(\$B\$3/12,A$r,\$B\$4,\$B\$2))", cur)
                cells["D$r"] = SheetCell("=B$r+C$r", cur)
            }
            SheetWorkbook(
                sheets = listOf(
                    Worksheet(
                        name = "EMI Calculator",
                        cells = cells,
                        conditionalRules = listOf(
                            ConditionalRule(colIndex = 2, operator = "DATA_BAR", threshold = "", fillHex = "#38BDF8", textHex = "#FFFFFF")
                        )
                    )
                )
            )
        }
        else -> SheetWorkbook(sheets = listOf(Worksheet(name = "Sheet1")))
    }

    // Builds a fresh SlideDeck from a template ID with multi-slide visual layouts
    fun createSlideDeck(templateId: String): SlideDeck = when (templateId) {
        // Clean desktop-class 3-slide Strategy & Feature Guide deck
        "ppt_strategy_deck" -> SlideDeck(
            themeId = "executive_navy",
            slides = listOf(
                SlidePage(
                    layout = SlideLayout.TITLE,
                    transition = SlideTransition.FADE,
                    speakerNotes = "Overview slide introducing the desktop-grade Shree Office workflow across mobile & tablet.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.14f, width = 0.28f, height = 0.09f, text = "WORKSPACE GUIDE", fontSizeSp = 10f, bold = true, fillColorHex = "#38BDF8", textColorHex = "#041421", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.28f, width = 0.88f, height = 0.26f, text = "Product Strategy & Studio", fontSizeSp = 29f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.56f, width = 0.84f, height = 0.18f, text = "Author Docs, Live Formula Workbooks, Presentations & Hybrid AI Offline", fontSizeSp = 14f, textColorHex = "#CBD5E1")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.TWO_COLUMN,
                    transition = SlideTransition.SLIDE,
                    speakerNotes = "Walk through editing, floating AI assistance, and one-tap PDF/OOXML export.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "How to Use This Studio", fontSizeSp = 21f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.26f, width = 0.42f, height = 0.60f, text = "1. Author & Design\n• Tap any block to edit text\n• Switch Essential / Pro ribbon\n• Customize Glass Transparency", fontSizeSp = 12.5f, fillColorHex = "#142D55", borderColorHex = "#38BDF8", textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.52f, y = 0.26f, width = 0.42f, height = 0.60f, text = "2. AI & Export\n• Open AI bubble for notes/rewrites\n• Present full-screen Slide Show\n• Export .pptx or Crisp PDF", fontSizeSp = 12.5f, fillColorHex = "#142D55", borderColorHex = "#F59E0B", textColorHex = "#F8FAFC")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.BIG_METRIC,
                    transition = SlideTransition.ZOOM,
                    speakerNotes = "Summary KPI cards covering formula coverage, speed, and hybrid AI.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Studio Capabilities Snapshot", fontSizeSp = 22f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.30f, width = 0.27f, height = 0.45f, text = "190+\nLive Formulas", fontSizeSp = 14.5f, bold = true, fillColorHex = "#10B981", textColorHex = "#032116", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.30f, width = 0.27f, height = 0.45f, text = "Hybrid AI\nLocal + Gemini", fontSizeSp = 14.5f, bold = true, fillColorHex = "#3B82F6", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.67f, y = 0.30f, width = 0.27f, height = 0.45f, text = "120 FPS\nRenderNode", fontSizeSp = 14.5f, bold = true, fillColorHex = "#F97316", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER)
                    )
                )
            )
        )
        "ppt_pitch" -> SlideDeck(
            themeId = "obsidian_glass",
            slides = listOf(
                SlidePage(
                    layout = SlideLayout.TITLE,
                    transition = SlideTransition.FADE,
                    speakerNotes = "Welcome everyone! Introduce Shree Office's thumb-first mobile productivity vision.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.14f, width = 0.24f, height = 0.09f, text = "QUARTERLY BRIEF", fontSizeSp = 10f, bold = true, fillColorHex = "#38BDF8", textColorHex = "#041421", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.28f, width = 0.88f, height = 0.28f, text = "Shree Office Studio", fontSizeSp = 30f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.58f, width = 0.82f, height = 0.18f, text = "Desktop-Class Writer, Sheets & Slides Built for Offline Flow", fontSizeSp = 14f, textColorHex = "#94A3B8")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.BIG_METRIC,
                    transition = SlideTransition.SLIDE,
                    speakerNotes = "Highlight our three core performance benchmarks across offline suites.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Performance Highlights", fontSizeSp = 22f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.30f, width = 0.27f, height = 0.45f, text = "190+\nSheet Formulas", fontSizeSp = 15f, bold = true, fillColorHex = "#10B981", textColorHex = "#032116", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.30f, width = 0.27f, height = 0.45f, text = "100%\nOffline OOXML", fontSizeSp = 15f, bold = true, fillColorHex = "#3B82F6", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.67f, y = 0.30f, width = 0.27f, height = 0.45f, text = "1-Tap\nDesktop Ribbon", fontSizeSp = 15f, bold = true, fillColorHex = "#F97316", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER)
                    )
                ),
                SlidePage(
                    layout = SlideLayout.TITLE_CONTENT,
                    transition = SlideTransition.ZOOM,
                    speakerNotes = "Walk through user adoption growth over the last four quarters.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Quarterly Active Workspaces", fontSizeSp = 20f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(
                            kind = SlideElementKind.CHART,
                            x = 0.08f, y = 0.26f, width = 0.84f, height = 0.60f,
                            text = "Growth (Thousands)",
                            chartLabels = listOf("Q1", "Q2", "Q3", "Q4"),
                            chartValues = listOf(18.0, 34.0, 62.0, 108.0),
                            fillColorHex = "#1E293B",
                            textColorHex = "#38BDF8"
                        )
                    )
                )
            )
        )
        "ppt_review" -> SlideDeck(
            themeId = "executive_navy",
            slides = listOf(
                SlidePage(
                    layout = SlideLayout.TITLE,
                    transition = SlideTransition.FADE,
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.28f, width = 0.84f, height = 0.26f, text = "Quarterly Operations Review", fontSizeSp = 28f, bold = true, textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.56f, width = 0.80f, height = 0.16f, text = "Operations, Revenue & Strategic Priorities", fontSizeSp = 14f, textColorHex = "#F59E0B")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.TWO_COLUMN,
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Wins vs Next Quarter Focus", fontSizeSp = 20f, bold = true, textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.26f, width = 0.42f, height = 0.60f, text = "Key Wins\n• +42% YoY Growth\n• 99.9% Crash-Free\n• Fast PDF Export", fontSizeSp = 13f, fillColorHex = "#142D55", borderColorHex = "#38BDF8", textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.52f, y = 0.26f, width = 0.42f, height = 0.60f, text = "Q1 Priorities\n• Real-time Layout\n• Pivot Summaries\n• Custom Fonts", fontSizeSp = 13f, fillColorHex = "#142D55", borderColorHex = "#F59E0B", textColorHex = "#FFFFFF")
                    )
                )
            )
        )
        "ppt_product" -> SlideDeck(
            themeId = "emerald_slate",
            slides = listOf(
                SlidePage(
                    layout = SlideLayout.TITLE,
                    transition = SlideTransition.ZOOM,
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.25f, width = 0.84f, height = 0.26f, text = "Product Launch 2026", fontSizeSp = 30f, bold = true, textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.12f, y = 0.56f, width = 0.76f, height = 0.16f, text = "Faster • Offline-First • Built for Scale", fontSizeSp = 15f, textColorHex = "#10B981", align = HorizontalAlign.CENTER)
                    )
                ),
                SlidePage(
                    layout = SlideLayout.TITLE_CONTENT,
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "What's New", fontSizeSp = 22f, bold = true, textColorHex = "#ECFDF5"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.28f, width = 0.27f, height = 0.50f, text = "Dynamic\nArrays\nUNIQUE/FILTER", fontSizeSp = 13f, bold = true, fillColorHex = "#12352C", borderColorHex = "#10B981", textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.28f, width = 0.27f, height = 0.50f, text = "Smart\nStudio\nZero-RAM", fontSizeSp = 13f, bold = true, fillColorHex = "#12352C", borderColorHex = "#10B981", textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.67f, y = 0.28f, width = 0.27f, height = 0.50f, text = "Wi-Fi P2P\nQR Share\nZero Net", fontSizeSp = 13f, bold = true, fillColorHex = "#12352C", borderColorHex = "#10B981", textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER)
                    )
                )
            )
        )
        else -> SlideDeck(
            themeId = "obsidian_glass",
            slides = listOf(createSlideFromLayout(SlideLayout.TITLE, SlideThemes.byId("obsidian_glass")))
        )
    }

    // Generates a new pre-populated SlidePage matching the chosen slide layout and deck theme
    fun createSlideFromLayout(layout: SlideLayout, theme: SlideThemePreset): SlidePage = when (layout) {
        SlideLayout.TITLE -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.26f, width = 0.84f, height = 0.24f, text = "Presentation Title", fontSizeSp = 28f, bold = true, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.14f, y = 0.54f, width = 0.72f, height = 0.16f, text = "Subtitle or presenter details", fontSizeSp = 15f, textColorHex = theme.bodyHex, align = HorizontalAlign.CENTER)
            )
        )
        SlideLayout.TITLE_CONTENT -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.16f, text = "Slide Title", fontSizeSp = 22f, bold = true, textColorHex = theme.titleHex),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.28f, width = 0.88f, height = 0.58f, text = "• Key point one\n• Key point two\n• Key point three", fontSizeSp = 14f, textColorHex = theme.bodyHex)
            )
        )
        SlideLayout.TWO_COLUMN -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.15f, text = "Comparison Title", fontSizeSp = 20f, bold = true, textColorHex = theme.titleHex),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.27f, width = 0.42f, height = 0.58f, text = "Column A\nPrimary details", fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.bodyHex),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.52f, y = 0.27f, width = 0.42f, height = 0.58f, text = "Column B\nSecondary details", fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.bodyHex)
            )
        )
        SlideLayout.SECTION_HEADER -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.RECTANGLE, x = 0.08f, y = 0.36f, width = 0.12f, height = 0.03f, fillColorHex = theme.accentHex),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.42f, width = 0.84f, height = 0.22f, text = "Section Header", fontSizeSp = 26f, bold = true, textColorHex = theme.titleHex)
            )
        )
        SlideLayout.BIG_METRIC -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.12f, width = 0.84f, height = 0.14f, text = "Key Metric Spotlight", fontSizeSp = 18f, bold = true, textColorHex = theme.bodyHex, align = HorizontalAlign.CENTER),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.12f, y = 0.32f, width = 0.76f, height = 0.32f, text = "98.4%", fontSizeSp = 40f, bold = true, textColorHex = theme.accentHex, align = HorizontalAlign.CENTER),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.16f, y = 0.66f, width = 0.68f, height = 0.16f, text = "Customer satisfaction across active mobile users", fontSizeSp = 13f, textColorHex = theme.bodyHex, align = HorizontalAlign.CENTER)
            )
        )
        SlideLayout.BLANK -> SlidePage(layout = layout, elements = emptyList())
    }
}
