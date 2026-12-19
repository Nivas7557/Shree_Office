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

// Factory providing blank and feature-rich desktop-class starter templates for Docs, Sheets, and Slides
object OfficeTemplates {

    val CATALOG = listOf(
        OfficeTemplateItem("doc_blank", "Blank Document", "Clean A4 page with rich styles & tables", OfficeFileType.DOC, "Blank"),
        OfficeTemplateItem("doc_proposal", "Project Proposal", "Executive structure with headings, checklist & budget table", OfficeFileType.DOC, "Business"),
        OfficeTemplateItem("doc_resume", "Modern Resume", "Clean CV layout with skills, highlights & sections", OfficeFileType.DOC, "Career"),
        OfficeTemplateItem("doc_meeting", "Meeting Minutes", "Agenda, action checklist & decision callout", OfficeFileType.DOC, "Team"),
        OfficeTemplateItem("doc_invoice", "GST Tax Invoice", "Ready billing layout with itemized table & signature line", OfficeFileType.DOC, "Finance"),

        OfficeTemplateItem("xl_blank", "Blank Workbook", "Multi-sheet grid with 120+ live Excel formulas", OfficeFileType.SHEET, "Blank"),
        OfficeTemplateItem("xl_budget", "Monthly Budget & Chart", "Live SUM, SUMIF, IF, Data Bar & Bar Chart", OfficeFileType.SHEET, "Finance"),
        OfficeTemplateItem("xl_gst", "GST Sales Register", "Live CGST/SGST, UNIQUE/FILTER spill, Slicers & Data Bars", OfficeFileType.SHEET, "Tax/GST"),
        OfficeTemplateItem("xl_sales", "Dynamic KPI Dashboard", "Live UNIQUE, SORT, FILTER spill, Heatmap & Sparklines", OfficeFileType.SHEET, "Analytics"),
        OfficeTemplateItem("xl_emi", "Loan EMI & Amortization", "Financial PMT, IPMT, PPMT schedule & totals", OfficeFileType.SHEET, "Calculator"),

        OfficeTemplateItem("ppt_blank", "Blank Presentation", "16:9 deck with themes, shapes & slideshow", OfficeFileType.SLIDE, "Blank"),
        OfficeTemplateItem("ppt_pitch", "Startup Pitch Deck", "5 slides with KPI cards, chart, table & transitions", OfficeFileType.SLIDE, "Business"),
        OfficeTemplateItem("ppt_review", "Quarterly Review", "Executive milestones, two-column insights & roadmap", OfficeFileType.SLIDE, "Report"),
        OfficeTemplateItem("ppt_product", "Product Launch Deck", "Hero cover, feature grid & go-to-market timeline", OfficeFileType.SLIDE, "Launch")
    )

    // Builds a fresh DocDocument from a template ID
    fun createDoc(templateId: String): DocDocument = when (templateId) {
        "doc_proposal" -> DocDocument(
            pageSetup = PageSetup(
                headerText = "SHREE OFFICE • PROJECT PROPOSAL",
                footerText = "Confidential • 2026",
                showPageNumbers = true,
                paperTheme = PaperTheme.CRISP
            ),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "Next-Gen Mobile Productivity Suite", style = TextFormatStyle(fontSizeSp = 24f, bold = true, textColorHex = "#1E3A8A")),
                DocBlock(type = DocBlockType.SUBTITLE, text = "Prepared for Product Leadership • Q4 Initiative", style = TextFormatStyle(fontSizeSp = 14f, italic = true, textColorHex = "#64748B")),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(type = DocBlockType.HEADING_1, text = "1. Executive Summary", style = TextFormatStyle(fontSizeSp = 19f, bold = true)),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "This proposal outlines a thumb-ergonomic mobile office workspace combining Word processing, full spreadsheet formula evaluation, and visual presentation design in a single unified app."),
                DocBlock(type = DocBlockType.CALLOUT, text = "Key Target: Sub-50ms formula recalculation and full offline OOXML (.docx, .xlsx, .pptx) export compatibility."),
                DocBlock(type = DocBlockType.HEADING_2, text = "2. Milestones & Deliverables", style = TextFormatStyle(fontSizeSp = 17f, bold = true)),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Unified multi-tab workspace with File Manager", checked = true),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Excel-compatible formula engine with 70+ functions", checked = true),
                DocBlock(type = DocBlockType.CHECKLIST, text = "16:9 Slide designer with animated slideshow mode", checked = false),
                DocBlock(type = DocBlockType.HEADING_2, text = "3. Budget Allocation", style = TextFormatStyle(fontSizeSp = 17f, bold = true)),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Workstream", "Owner", "Timeline", "Estimate"),
                        listOf("Docs Engine", "Core UI", "Week 1-2", "₹1,20,000"),
                        listOf("Sheets Formula", "Compute", "Week 2-4", "₹1,80,000"),
                        listOf("Slides Canvas", "Graphics", "Week 4-5", "₹1,40,000")
                    )
                )
            )
        )
        "doc_resume" -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP, showPageNumbers = false),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "SRINIVAS RAO", style = TextFormatStyle(fontSizeSp = 24f, bold = true, align = HorizontalAlign.CENTER)),
                DocBlock(type = DocBlockType.SUBTITLE, text = "Senior Android & Kotlin Engineer • Hyderabad, IN • hello@example.com", style = TextFormatStyle(fontSizeSp = 12f, align = HorizontalAlign.CENTER, textColorHex = "#475569")),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(type = DocBlockType.HEADING_1, text = "Professional Summary", style = TextFormatStyle(fontSizeSp = 17f, bold = true, textColorHex = "#2563EB")),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Product-focused mobile engineer with 6+ years building high-performance Jetpack Compose apps, custom graphics engines, and offline-first productivity software."),
                DocBlock(type = DocBlockType.HEADING_1, text = "Experience", style = TextFormatStyle(fontSizeSp = 17f, bold = true, textColorHex = "#2563EB")),
                DocBlock(type = DocBlockType.BULLET, text = "Lead Android Architect — Designed multi-document tabbed workspace serving 500K+ users."),
                DocBlock(type = DocBlockType.BULLET, text = "Built custom spreadsheet parser supporting 70+ Excel functions with zero cloud latency."),
                DocBlock(type = DocBlockType.HEADING_1, text = "Technical Skills", style = TextFormatStyle(fontSizeSp = 17f, bold = true, textColorHex = "#2563EB")),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Category", "Technologies"),
                        listOf("Languages", "Kotlin, Java, C++, SQL"),
                        listOf("UI & Architecture", "Jetpack Compose, Material 3, MVVM, Coroutines/Flow")
                    )
                )
            )
        )
        "doc_meeting" -> DocDocument(
            pageSetup = PageSetup(headerText = "WEEKLY SYNC NOTES", paperTheme = PaperTheme.CRISP),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "Product Sync — Sprint 14", style = TextFormatStyle(fontSizeSp = 22f, bold = true)),
                DocBlock(type = DocBlockType.QUOTE, text = "Goal: Finalize thumb-zone ribbon ergonomics and spreadsheet formula bar usability."),
                DocBlock(type = DocBlockType.HEADING_2, text = "Agenda", style = TextFormatStyle(fontSizeSp = 16f, bold = true)),
                DocBlock(type = DocBlockType.NUMBERED, text = "Review open-tab switcher performance"),
                DocBlock(type = DocBlockType.NUMBERED, text = "Validate .docx, .xlsx, and .pptx export fidelity"),
                DocBlock(type = DocBlockType.HEADING_2, text = "Action Items", style = TextFormatStyle(fontSizeSp = 16f, bold = true)),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Add AutoSum quick button in Sheets ribbon", checked = false),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Verify Slideshow laser pointer touch gesture", checked = false)
            )
        )
        "doc_invoice" -> DocDocument(
            pageSetup = PageSetup(headerText = "TAX INVOICE • ORIGINAL FOR RECIPIENT", footerText = "Generated by Shree Office", showPageNumbers = true, paperTheme = PaperTheme.CRISP),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "TAX INVOICE", style = TextFormatStyle(fontSizeSp = 24f, bold = true, textColorHex = "#065F46")),
                DocBlock(type = DocBlockType.SUBTITLE, text = "Invoice #INV-2026-042  •  Date: 19 Dec 2026  •  GSTIN: 36ABCDE1234F1Z5", style = TextFormatStyle(fontSizeSp = 12f, textColorHex = "#475569")),
                DocBlock(type = DocBlockType.DIVIDER),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "Bill To: Shree Digital Solutions Pvt. Ltd., HITEC City, Hyderabad, Telangana — 500081"),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(
                        listOf("Item / Service", "HSN/SAC", "Qty", "Rate (₹)", "Amount (₹)"),
                        listOf("Mobile Suite License", "998314", "10", "₹2,500", "₹25,000"),
                        listOf("Cloud Setup & Training", "998316", "1", "₹15,000", "₹15,000"),
                        listOf("CGST @ 9% + SGST @ 9%", "-", "-", "-", "₹7,200"),
                        listOf("GRAND TOTAL", "-", "-", "-", "₹47,200")
                    )
                ),
                DocBlock(type = DocBlockType.CALLOUT, text = "Payment Terms: Net 15 Days via UPI / NEFT. Thank you for your business!"),
                DocBlock(type = DocBlockType.SIGNATURE, text = "Authorized Signatory\n____________________________\nShree Office Billing")
            )
        )
        else -> DocDocument(
            pageSetup = PageSetup(paperTheme = PaperTheme.CRISP),
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING_1, text = "Untitled Document", style = TextFormatStyle(fontSizeSp = 21f, bold = true)),
                DocBlock(type = DocBlockType.PARAGRAPH, text = "")
            )
        )
    }

    // Builds a fresh SheetWorkbook from a template ID with real working Excel formulas
    fun createSheet(templateId: String): SheetWorkbook = when (templateId) {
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
            val num = CellStyle(numberFormat = NumberFormatType.NUMBER, decimals = 0, align = HorizontalAlign.RIGHT)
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
                            "A6" to SheetCell("South"), "B6" to SheetCell("44000", cur), "C6" to SheetCell("52000", cur), "D6" to SheetCell("63000", cur), "E6" to SheetCell("72000", cur), "F6" to SheetCell("=SUM(B6:E6)", cur),
                            "A8" to SheetCell("Unique Regions", CellStyle(bold = true)),
                            "A9" to SheetCell("=UNIQUE(A2:A6)"),
                            "C8" to SheetCell("Sorted High→Low", CellStyle(bold = true)),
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
        "ppt_pitch" -> SlideDeck(
            themeId = "obsidian_glass",
            slides = listOf(
                SlidePage(
                    layout = SlideLayout.TITLE,
                    transition = SlideTransition.FADE,
                    speakerNotes = "Welcome everyone! Introduce Shree Office's thumb-first mobile productivity vision.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.14f, width = 0.24f, height = 0.09f, text = "SERIES A DECK", fontSizeSp = 10f, bold = true, fillColorHex = "#38BDF8", textColorHex = "#041421", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.28f, width = 0.88f, height = 0.28f, text = "Shree Office Studio", fontSizeSp = 30f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.58f, width = 0.82f, height = 0.18f, text = "Desktop-Class Docs, Sheets & Slides Reimagined for One-Handed Mobile Flow", fontSizeSp = 14f, textColorHex = "#94A3B8")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.BIG_METRIC,
                    transition = SlideTransition.SLIDE,
                    speakerNotes = "Highlight our three core performance benchmarks across offline suites.",
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Performance Highlights", fontSizeSp = 22f, bold = true, textColorHex = "#F8FAFC"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.30f, width = 0.27f, height = 0.45f, text = "70+\nExcel Formulas", fontSizeSp = 15f, bold = true, fillColorHex = "#10B981", textColorHex = "#032116", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.30f, width = 0.27f, height = 0.45f, text = "100%\nOffline OOXML", fontSizeSp = 15f, bold = true, fillColorHex = "#3B82F6", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.67f, y = 0.30f, width = 0.27f, height = 0.45f, text = "1-Thumb\nWPS Ribbon", fontSizeSp = 15f, bold = true, fillColorHex = "#F97316", textColorHex = "#FFFFFF", align = HorizontalAlign.CENTER)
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
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.28f, width = 0.84f, height = 0.26f, text = "Quarterly Business Review", fontSizeSp = 28f, bold = true, textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.56f, width = 0.80f, height = 0.16f, text = "Operations, Revenue & Strategic Priorities", fontSizeSp = 14f, textColorHex = "#F59E0B")
                    )
                ),
                SlidePage(
                    layout = SlideLayout.TWO_COLUMN,
                    transition = SlideTransition.SLIDE,
                    elements = listOf(
                        SlideElement(kind = SlideElementKind.TEXT, x = 0.06f, y = 0.08f, width = 0.88f, height = 0.14f, text = "Wins vs Next Quarter Focus", fontSizeSp = 20f, bold = true, textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.26f, width = 0.42f, height = 0.60f, text = "Key Wins\n• +42% YoY Growth\n• 99.9% Crash-Free\n• 4.9★ Store Rating", fontSizeSp = 13f, fillColorHex = "#142D55", borderColorHex = "#38BDF8", textColorHex = "#FFFFFF"),
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.52f, y = 0.26f, width = 0.42f, height = 0.60f, text = "Q1 Priorities\n• Real-time Sync\n• Pivot Summaries\n• Custom Fonts", fontSizeSp = 13f, fillColorHex = "#142D55", borderColorHex = "#F59E0B", textColorHex = "#FFFFFF")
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
                        SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.365f, y = 0.28f, width = 0.27f, height = 0.50f, text = "3-Tier\nAI Copilot\nZero-RAM", fontSizeSp = 13f, bold = true, fillColorHex = "#12352C", borderColorHex = "#10B981", textColorHex = "#ECFDF5", align = HorizontalAlign.CENTER),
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

    // Generates a new pre-populated SlidePage matching the chosen PowerPoint layout and deck theme
    fun createSlideFromLayout(layout: SlideLayout, theme: SlideThemePreset): SlidePage = when (layout) {
        SlideLayout.TITLE -> SlidePage(
            layout = layout,
            elements = listOf(
                SlideElement(kind = SlideElementKind.TEXT, x = 0.08f, y = 0.26f, width = 0.84f, height = 0.24f, text = "Click to add title", fontSizeSp = 28f, bold = true, textColorHex = theme.titleHex, align = HorizontalAlign.CENTER),
                SlideElement(kind = SlideElementKind.TEXT, x = 0.14f, y = 0.54f, width = 0.72f, height = 0.16f, text = "Click to add subtitle", fontSizeSp = 15f, textColorHex = theme.bodyHex, align = HorizontalAlign.CENTER)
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
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.06f, y = 0.27f, width = 0.42f, height = 0.58f, text = "Column A\nAdd details here", fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.bodyHex),
                SlideElement(kind = SlideElementKind.SHAPE, shapeKind = ShapeKind.ROUNDED_RECT, x = 0.52f, y = 0.27f, width = 0.42f, height = 0.58f, text = "Column B\nAdd details here", fontSizeSp = 13f, fillColorHex = theme.surfaceHex, borderColorHex = theme.accentHex, textColorHex = theme.bodyHex)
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
