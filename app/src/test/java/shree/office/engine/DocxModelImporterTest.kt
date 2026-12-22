package shree.office.engine

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xmlpull.v1.XmlPullParser
import shree.office.model.DocBlockType
import shree.office.model.DocDocument
import shree.office.ui.screens.estimateDocBlockHeightDp
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.Reader
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory

class DocxModelImporterTest {

    private lateinit var originalParserProvider: (ByteArray) -> XmlPullParser
    private lateinit var originalStreamParserProvider: (InputStream) -> XmlPullParser

    @Before
    fun setUp() {
        originalParserProvider = DocxThemeAndStyles.parserProvider
        originalStreamParserProvider = DocxThemeAndStyles.streamParserProvider
        DocxThemeAndStyles.parserProvider = { bytes -> JdkDomPullParser(bytes) }
        DocxThemeAndStyles.streamParserProvider = { input -> JdkDomPullParser(input.readBytes()) }
    }

    @After
    fun tearDown() {
        DocxThemeAndStyles.parserProvider = originalParserProvider
        DocxThemeAndStyles.streamParserProvider = originalStreamParserProvider
    }

    private fun buildDocxBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, bytes) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun importFromEntries(
        entries: Map<String, Any>,
        mediaCacheDir: File? = null
    ): DocDocument {
        val byteMap = entries.mapValues { (_, v) ->
            when (v) {
                is ByteArray -> v
                is String -> v.toByteArray(Charsets.UTF_8)
                else -> error("Unsupported entry type")
            }
        }
        val bytes = buildDocxBytes(byteMap)
        return DocxModelImporter.importDocx(ByteArrayInputStream(bytes), mediaCacheDir)
    }

    @Test
    fun alternateContentUsesChoiceOnlyAndNeverDuplicatesFallback() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006"
                        xmlns:wps="http://schemas.microsoft.com/office/word/2010/wordprocessingShape"
                        xmlns:v="urn:schemas-microsoft-com:vml">
              <w:body>
                <w:p>
                  <mc:AlternateContent>
                    <mc:Choice Requires="wps">
                      <w:drawing>
                        <wps:wsp>
                          <wps:spPr>
                            <a:solidFill xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                              <a:srgbClr val="E2E8F0"/>
                            </a:solidFill>
                          </wps:spPr>
                          <wps:txbx>
                            <w:txbxContent>
                              <w:p><w:r><w:t>MS WORD READING MATERIAL</w:t></w:r></w:p>
                            </w:txbxContent>
                          </wps:txbx>
                        </wps:wsp>
                      </w:drawing>
                    </mc:Choice>
                    <mc:Fallback>
                      <w:pict>
                        <v:shape>
                          <v:textbox>
                            <w:txbxContent>
                              <w:p><w:r><w:t>MS WORD READING MATERIAL</w:t></w:r></w:p>
                            </w:txbxContent>
                          </v:textbox>
                        </v:shape>
                      </w:pict>
                    </mc:Fallback>
                  </mc:AlternateContent>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(mapOf("word/document.xml" to docXml))
        val matches = doc.blocks.filter { it.text.contains("MS WORD READING MATERIAL") }
        assertEquals("AlternateContent fallback must be skipped to prevent duplicate text", 1, matches.size)
        assertTrue(matches.first().isExplicitStyle)
        assertEquals("#E2E8F0", matches.first().style.paragraphShadingHex)
        assertEquals("", doc.pageSetup.watermarkText)
    }

    @Test
    fun decorativeKeyboardTextureIsDroppedAndNeverCreatesFakeDraftWatermark() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:v="urn:schemas-microsoft-com:vml">
              <w:body>
                <w:p>
                  <w:pict>
                    <v:shape>
                      <v:textbox>
                        <w:txbxContent>
                          <w:p><w:r><w:t>qwertyuiopasdfghjklzxcvbnmqwertyuiopasdfghjklzxcvbnm</w:t></w:r></w:p>
                        </w:txbxContent>
                      </v:textbox>
                    </v:shape>
                  </w:pict>
                </w:p>
                <w:p><w:r><w:t>Clean Cover Content</w:t></w:r></w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(mapOf("word/document.xml" to docXml))
        assertEquals("Must never invent a fake DRAFT watermark", "", doc.pageSetup.watermarkText)
        assertTrue(doc.blocks.none { it.text.contains("qwertyuiop", ignoreCase = true) })
        assertTrue(doc.blocks.any { it.text == "Clean Cover Content" })
    }

    @Test
    fun themeColorsTintShadeAndMajorMinorFontsResolveCorrectly() {
        val themeXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <a:theme xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <a:themeElements>
                <a:clrScheme name="Custom">
                  <a:dk1><a:srgbClr val="102030"/></a:dk1>
                  <a:lt1><a:srgbClr val="FFFFFF"/></a:lt1>
                  <a:accent1><a:srgbClr val="2060A0"/></a:accent1>
                </a:clrScheme>
                <a:fontScheme name="CustomFonts">
                  <a:majorFont><a:latin typeface="Cambria"/></a:majorFont>
                  <a:minorFont><a:latin typeface="Arial"/></a:minorFont>
                </a:fontScheme>
              </a:themeElements>
            </a:theme>
        """.trimIndent()

        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:r>
                    <w:rPr>
                      <w:rFonts w:asciiTheme="majorHAnsi"/>
                      <w:color w:val="2060A0" w:themeColor="accent1" w:themeShade="BF"/>
                    </w:rPr>
                    <w:t>Shaded Accent Heading</w:t>
                  </w:r>
                </w:p>
                <w:p>
                  <w:r>
                    <w:rPr>
                      <w:rFonts w:asciiTheme="minorHAnsi"/>
                      <w:color w:val="2060A0" w:themeColor="accent1" w:themeTint="80"/>
                    </w:rPr>
                    <w:t>Tinted Body</w:t>
                  </w:r>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(
            mapOf(
                "word/theme/theme1.xml" to themeXml,
                "word/document.xml" to docXml
            )
        )
        val first = doc.blocks.first { it.text == "Shaded Accent Heading" }
        val second = doc.blocks.first { it.text == "Tinted Body" }
        assertEquals("Cambria", first.style.fontFamily)
        assertEquals("Arial", second.style.fontFamily)
        // Shade BF (~75% of 0x2060A0) -> darker than base #2060A0
        assertFalse(first.style.textColorHex.equals("#2060A0", true))
        assertTrue(first.style.textColorHex.startsWith("#"))
        // Tint 80 (~50% toward white) -> lighter than base #2060A0
        assertFalse(second.style.textColorHex.equals("#2060A0", true))
        assertFalse(second.style.textColorHex.equals(first.style.textColorHex, true))
    }

    @Test
    fun stylesInheritanceAndCharacterStyleApplyCleanly() {
        val stylesXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:docDefaults>
                <w:rPrDefault>
                  <w:rPr>
                    <w:rFonts w:ascii="Times New Roman"/>
                    <w:sz w:val="24"/>
                  </w:rPr>
                </w:rPrDefault>
                <w:pPrDefault>
                  <w:pPr>
                    <w:spacing w:after="120"/>
                  </w:pPr>
                </w:pPrDefault>
              </w:docDefaults>
              <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
                <w:name w:val="Normal"/>
              </w:style>
              <w:style w:type="paragraph" w:styleId="BaseCall">
                <w:basedOn w:val="Normal"/>
                <w:rPr>
                  <w:color w:val="1E3A8A"/>
                </w:rPr>
              </w:style>
              <w:style w:type="paragraph" w:styleId="SubCall">
                <w:basedOn w:val="BaseCall"/>
                <w:rPr>
                  <w:b/>
                </w:rPr>
              </w:style>
              <w:style w:type="character" w:styleId="EmphRed">
                <w:rPr>
                  <w:i/>
                  <w:color w:val="DC2626"/>
                </w:rPr>
              </w:style>
            </w:styles>
        """.trimIndent()

        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p>
                  <w:pPr><w:pStyle w:val="SubCall"/></w:pPr>
                  <w:r><w:t>Hello </w:t></w:r>
                  <w:r><w:rPr><w:rStyle w:val="EmphRed"/></w:rPr><w:t>World</w:t></w:r>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(
            mapOf(
                "word/styles.xml" to stylesXml,
                "word/document.xml" to docXml
            )
        )
        val blk = doc.blocks.first { it.text == "Hello World" }
        assertTrue(blk.isExplicitStyle)
        assertEquals("Times New Roman", blk.style.fontFamily)
        assertEquals(12f, blk.style.fontSizeSp, 0.01f)
        assertTrue(blk.style.bold)
        assertEquals("#1E3A8A", blk.style.textColorHex)
        val span = blk.inlineSpans.firstOrNull { it.start == 6 && it.end == 11 }
        assertNotNull("rStyle inline span must be preserved", span)
        assertEquals(true, span?.italic)
        assertEquals("#DC2626", span?.textColorHex)
    }

    @Test
    fun numberingXmlResolvesMultiLevelMarkersAndResetsChildCounters() {
        val numberingXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:abstractNum w:abstractNumId="1">
                <w:lvl w:ilvl="0">
                  <w:start w:val="1"/>
                  <w:numFmt w:val="decimal"/>
                  <w:lvlText w:val="%1."/>
                </w:lvl>
                <w:lvl w:ilvl="1">
                  <w:start w:val="1"/>
                  <w:numFmt w:val="lowerLetter"/>
                  <w:lvlText w:val="%2)"/>
                </w:lvl>
              </w:abstractNum>
              <w:abstractNum w:abstractNumId="2">
                <w:lvl w:ilvl="0">
                  <w:numFmt w:val="bullet"/>
                  <w:lvlText w:val="▪"/>
                </w:lvl>
              </w:abstractNum>
              <w:num w:numId="10"><w:abstractNumId w:val="1"/></w:num>
              <w:num w:numId="20"><w:abstractNumId w:val="2"/></w:num>
            </w:numbering>
        """.trimIndent()

        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="10"/></w:numPr></w:pPr><w:r><w:t>One</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="1"/><w:numId w:val="10"/></w:numPr></w:pPr><w:r><w:t>Sub A</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="1"/><w:numId w:val="10"/></w:numPr></w:pPr><w:r><w:t>Sub B</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="10"/></w:numPr></w:pPr><w:r><w:t>Two</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="1"/><w:numId w:val="10"/></w:numPr></w:pPr><w:r><w:t>Sub A Again</w:t></w:r></w:p>
                <w:p><w:pPr><w:numPr><w:ilvl w:val="0"/><w:numId w:val="20"/></w:numPr></w:pPr><w:r><w:t>Square Bullet</w:t></w:r></w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(
            mapOf(
                "word/numbering.xml" to numberingXml,
                "word/document.xml" to docXml
            )
        )
        assertEquals("1.", doc.blocks.first { it.text == "One" }.listMarker)
        assertEquals("a)", doc.blocks.first { it.text == "Sub A" }.listMarker)
        assertEquals("b)", doc.blocks.first { it.text == "Sub B" }.listMarker)
        assertEquals("2.", doc.blocks.first { it.text == "Two" }.listMarker)
        assertEquals("a)", doc.blocks.first { it.text == "Sub A Again" }.listMarker)
        val bul = doc.blocks.first { it.text == "Square Bullet" }
        assertEquals(DocBlockType.BULLET, bul.type)
        assertEquals("▪", bul.listMarker)
    }

    @Test
    fun richTablePreservesGridColWidthsGridSpanVMergeFillsAndBorders() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:tbl>
                  <w:tblPr>
                    <w:tblBorders>
                      <w:top w:val="single" w:sz="8" w:color="1F4E79"/>
                      <w:left w:val="single" w:sz="4" w:color="94A3B8"/>
                      <w:bottom w:val="single" w:sz="8" w:color="1F4E79"/>
                      <w:right w:val="single" w:sz="4" w:color="94A3B8"/>
                      <w:insideH w:val="single" w:sz="4" w:color="CBD5E1"/>
                      <w:insideV w:val="single" w:sz="4" w:color="CBD5E1"/>
                    </w:tblBorders>
                  </w:tblPr>
                  <w:tblGrid>
                    <w:gridCol w:w="1500"/>
                    <w:gridCol w:w="7000"/>
                    <w:gridCol w:w="1500"/>
                  </w:tblGrid>
                  <w:tr>
                    <w:trPr><w:tblHeader/></w:trPr>
                    <w:tc><w:tcPr><w:shd w:fill="DBEAFE"/></w:tcPr><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>LESSON</w:t></w:r></w:p></w:tc>
                    <w:tc><w:tcPr><w:gridSpan w:val="2"/><w:shd w:fill="DBEAFE"/></w:tcPr><w:p><w:r><w:rPr><w:b/></w:rPr><w:t>TITLE &amp; PAGE</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:tcPr><w:vMerge w:val="restart"/></w:tcPr><w:p><w:r><w:t>1</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>Introduction to Word Processing</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>1-4</w:t></w:r></w:p></w:tc>
                  </w:tr>
                  <w:tr>
                    <w:tc><w:tcPr><w:vMerge/></w:tcPr><w:p/></w:tc>
                    <w:tc><w:p><w:r><w:t>Formatting Paragraphs and Styles</w:t></w:r></w:p></w:tc>
                    <w:tc><w:p><w:r><w:t>5-9</w:t></w:r></w:p></w:tc>
                  </w:tr>
                </w:tbl>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(mapOf("word/document.xml" to docXml))
        val tbl = doc.blocks.first { it.type == DocBlockType.TABLE }
        assertTrue(tbl.isExplicitStyle)
        assertEquals(3, tbl.tableColWidthsPct.size)
        assertEquals(0.15f, tbl.tableColWidthsPct[0], 0.01f)
        assertEquals(0.70f, tbl.tableColWidthsPct[1], 0.01f)
        assertEquals(0.15f, tbl.tableColWidthsPct[2], 0.01f)

        val row0 = tbl.tableCells[0]
        assertEquals(2, row0.size)
        assertEquals("#DBEAFE", row0[0].bgColorHex)
        assertEquals(2, row0[1].colSpan)
        assertEquals(3, row0.sumOf { it.colSpan })

        val row1 = tbl.tableCells[1]
        val row2 = tbl.tableCells[2]
        assertEquals(2, row1[0].rowSpan)
        assertTrue(row2[0].isMergedContinuation)
        assertTrue(row0[0].borderTop.startsWith("#1F4E79"))
        assertFalse(tbl.tableBandedRows)

        val height = estimateDocBlockHeightDp(tbl, 404f)
        assertTrue("Rich table height must be positive & proportional", height > 40f)
    }

    @Test
    fun titlePgSeparatesFirstPageFooterAndExtractsGenuineHeaderWatermark() {
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdHdrDef" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>
              <Relationship Id="rIdFtrDef" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>
              <Relationship Id="rIdFtrFirst" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer2.xml"/>
            </Relationships>
        """.trimIndent()
        val hdr1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:hdr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                   xmlns:v="urn:schemas-microsoft-com:vml">
              <w:p><w:r><w:t>ISTM Training Manual</w:t></w:r></w:p>
              <w:p><w:pict><v:shape><v:textpath string="CONFIDENTIAL"/></v:shape></w:pict></w:p>
            </w:hdr>
        """.trimIndent()
        val ftr1Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:p><w:r><w:t>ii</w:t></w:r></w:p>
            </w:ftr>
        """.trimIndent()
        val ftr2Xml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:p/>
            </w:ftr>
        """.trimIndent()
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <w:body>
                <w:p><w:r><w:t>Cover Page</w:t></w:r></w:p>
                <w:sectPr>
                  <w:titlePg/>
                  <w:headerReference w:type="default" r:id="rIdHdrDef"/>
                  <w:footerReference w:type="default" r:id="rIdFtrDef"/>
                  <w:footerReference w:type="first" r:id="rIdFtrFirst"/>
                  <w:pgBorders>
                    <w:top w:val="single" w:sz="12" w:color="1F4E79"/>
                  </w:pgBorders>
                </w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(
            mapOf(
                "word/_rels/document.xml.rels" to relsXml,
                "word/header1.xml" to hdr1Xml,
                "word/footer1.xml" to ftr1Xml,
                "word/footer2.xml" to ftr2Xml,
                "word/document.xml" to docXml
            )
        )
        assertTrue(doc.pageSetup.differentFirstPage)
        assertEquals("ISTM Training Manual", doc.pageSetup.headerText)
        assertEquals("ii", doc.pageSetup.footerText)
        assertEquals("", doc.pageSetup.firstPageFooterText)
        assertEquals("CONFIDENTIAL", doc.pageSetup.watermarkText)
        assertTrue(doc.pageSetup.showPageBorder)
        assertEquals("#1F4E79", doc.pageSetup.pageBorderColorHex)
    }

    @Test
    fun embeddedImageExtractsToCacheWithAspectRatioAndHyperlinkResolves() {
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/logo.png"/>
              <Relationship Id="rIdLink1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink" Target="https://example.org/docs" TargetMode="External"/>
            </Relationships>
        """.trimIndent()
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                        xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                        xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
              <w:body>
                <w:p>
                  <w:r>
                    <w:drawing>
                      <wp:inline>
                        <wp:extent cx="3657600" cy="1828800"/>
                        <a:graphic>
                          <a:graphicData>
                            <pic:pic>
                              <pic:blipFill>
                                <a:blip r:embed="rIdImg1"/>
                              </pic:blipFill>
                            </pic:pic>
                          </a:graphicData>
                        </a:graphic>
                      </wp:inline>
                    </w:drawing>
                  </w:r>
                </w:p>
                <w:p>
                  <w:hyperlink r:id="rIdLink1">
                    <w:r><w:t>Read documentation</w:t></w:r>
                  </w:hyperlink>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val cacheDir = File.createTempFile("shree_media_test_", "").apply { delete(); mkdirs() }
        try {
            val doc = importFromEntries(
                mapOf(
                    "word/_rels/document.xml.rels" to relsXml,
                    "word/media/logo.png" to fakePng,
                    "word/document.xml" to docXml
                ),
                mediaCacheDir = cacheDir
            )
            val imgBlk = doc.blocks.first { it.type == DocBlockType.IMAGE }
            assertNotNull(imgBlk.imageUri)
            assertTrue(imgBlk.imageUri!!.startsWith("file://"))
            assertEquals(2.0f, imgBlk.imageAspectRatio, 0.05f)
            assertTrue(imgBlk.imageWidthRatio in 0.4f..1.0f)

            val linkBlk = doc.blocks.first { it.text == "Read documentation" }
            assertEquals("https://example.org/docs", linkBlk.hyperlinkUrl)
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun zipFileStreamingImportExtractsMediaAndParsesDocument() {
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4)
        val relsXml = """
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdImg1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/banner.png"/>
            </Relationships>
        """.trimIndent()
        val docXml = """
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                        xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Streamed heading line</w:t></w:r></w:p>
                <w:p>
                  <w:r>
                    <w:drawing>
                      <wp:inline>
                        <wp:extent cx="3810000" cy="1905000"/>
                        <a:graphic><a:graphicData><a:blip r:embed="rIdImg1"/></a:graphicData></a:graphic>
                      </wp:inline>
                    </w:drawing>
                  </w:r>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val bytes = buildDocxBytes(
            mapOf(
                "word/_rels/document.xml.rels" to relsXml.toByteArray(Charsets.UTF_8),
                "word/media/banner.png" to fakePng,
                "word/document.xml" to docXml.toByteArray(Charsets.UTF_8)
            )
        )
        val tmpDocx = File.createTempFile("shree_stream_test_", ".docx").apply { writeBytes(bytes) }
        val cacheDir = File.createTempFile("shree_stream_media_", "").apply { delete(); mkdirs() }
        try {
            val doc = DocxModelImporter.importDocx(tmpDocx, cacheDir)
            assertTrue(doc.blocks.any { it.text == "Streamed heading line" })
            val imgBlk = doc.blocks.first { it.type == DocBlockType.IMAGE }
            assertNotNull(imgBlk.imageUri)
            assertTrue(imgBlk.imageUri!!.startsWith("file://"))
            val extractedFile = File(imgBlk.imageUri!!.removePrefix("file://"))
            assertTrue("Expected streamed media file to exist on disk", extractedFile.exists())
            assertEquals(fakePng.size.toLong(), extractedFile.length())
        } finally {
            tmpDocx.delete()
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun editableVectorShapePreservesPresetGradientStrokeShadowRotationAndMultiLineText() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                        xmlns:wps="http://schemas.microsoft.com/office/word/2010/wordprocessingShape"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
              <w:body>
                <w:p>
                  <w:r>
                    <w:drawing>
                      <wp:anchor>
                        <wp:positionH><wp:align>center</wp:align></wp:positionH>
                        <wp:extent cx="3810000" cy="1270000"/>
                        <a:graphic>
                          <a:graphicData>
                            <wps:wsp>
                              <wps:spPr>
                                <a:xfrm rot="300000"/>
                                <a:prstGeom prst="roundRect"/>
                                <a:gradFill>
                                  <a:gsLst>
                                    <a:gs pos="0"><a:srgbClr val="1D4ED8"/></a:gs>
                                    <a:gs pos="100000"><a:srgbClr val="6366F1"/></a:gs>
                                  </a:gsLst>
                                </a:gradFill>
                                <a:ln w="19050"><a:solidFill><a:srgbClr val="0F172A"/></a:solidFill></a:ln>
                                <a:effectLst><a:outerShdw/></a:effectLst>
                              </wps:spPr>
                              <wps:txbx>
                                <w:txbxContent>
                                  <w:p><w:r><w:t>Line One Title</w:t></w:r></w:p>
                                  <w:p><w:r><w:t>Line Two Subtitle</w:t></w:r></w:p>
                                </w:txbxContent>
                              </wps:txbx>
                            </wps:wsp>
                          </a:graphicData>
                        </a:graphic>
                      </wp:anchor>
                    </w:drawing>
                  </w:r>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(mapOf("word/document.xml" to docXml))
        val shapeBlocks = doc.blocks.filter { it.type == DocBlockType.TEXT_BOX }
        assertEquals("Multi-line shape must collapse into one unified editable TEXT_BOX", 1, shapeBlocks.size)
        val shape = shapeBlocks.first()
        assertEquals("roundRect", shape.shapePreset)
        assertEquals("#1D4ED8", shape.shapeFillHex)
        assertEquals("#6366F1", shape.shapeGradientEndHex)
        assertEquals("#0F172A", shape.shapeStrokeHex)
        assertTrue("Shape stroke width must be parsed from EMU", shape.shapeStrokeWidthDp > 1f)
        assertTrue("Shape outer shadow must be detected", shape.shapeHasShadow)
        assertEquals(5f, shape.shapeRotationDeg, 0.1f)
        assertTrue("Shape width ratio must be proportional", shape.shapeWidthRatio in 0.4f..1f)
        assertTrue("Shape height must be parsed from wp:extent", shape.shapeHeightDp > 40f)
        assertEquals("center", shape.floatingAlign)
        assertEquals("Line One Title\nLine Two Subtitle", shape.text)
        assertTrue(estimateDocBlockHeightDp(shape, 400f) >= shape.shapeHeightDp)
    }

    @Test
    fun bodyWordArtTextpathImportsAsEditableWordArtBlock() {
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:v="urn:schemas-microsoft-com:vml">
              <w:body>
                <w:p>
                  <w:pict>
                    <v:shape fillcolor="#2563EB">
                      <v:textpath string="PROJECT REPORT"/>
                    </v:shape>
                  </w:pict>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val doc = importFromEntries(mapOf("word/document.xml" to docXml))
        val art = doc.blocks.first { it.text == "PROJECT REPORT" }
        assertEquals(DocBlockType.TEXT_BOX, art.type)
        assertTrue(art.isWordArt)
        assertEquals("#2563EB", art.shapeFillHex)
        assertTrue(estimateDocBlockHeightDp(art, 400f) >= 28f)
    }

    @Test
    fun floatingAnchoredImagePreservesRightAlignment() {
        val fakePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rIdFloat" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/stamp.png"/>
            </Relationships>
        """.trimIndent()
        val docXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"
                        xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
                        xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"
                        xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
              <w:body>
                <w:p>
                  <w:r>
                    <w:drawing>
                      <wp:anchor>
                        <wp:positionH><wp:align>right</wp:align></wp:positionH>
                        <wp:extent cx="1828800" cy="1828800"/>
                        <a:graphic>
                          <a:graphicData>
                            <pic:pic>
                              <pic:blipFill><a:blip r:embed="rIdFloat"/></pic:blipFill>
                            </pic:pic>
                          </a:graphicData>
                        </a:graphic>
                      </wp:anchor>
                    </w:drawing>
                  </w:r>
                </w:p>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val cacheDir = File.createTempFile("shree_float_img_", "").apply { delete(); mkdirs() }
        try {
            val doc = importFromEntries(
                mapOf(
                    "word/_rels/document.xml.rels" to relsXml,
                    "word/media/stamp.png" to fakePng,
                    "word/document.xml" to docXml
                ),
                mediaCacheDir = cacheDir
            )
            val img = doc.blocks.first { it.type == DocBlockType.IMAGE }
            assertEquals("right", img.floatingAlign)
            assertEquals(shree.office.model.HorizontalAlign.RIGHT, img.style.align)
        } finally {
            cacheDir.deleteRecursively()
        }
    }
}

// Lightweight JDK DOM-backed XmlPullParser adapter so pure JVM unit tests run the exact
// production DocxModelImporter & DocxThemeAndStyles code without Android runtime stubs.
private class JdkDomPullParser(bytes: ByteArray) : XmlPullParser {
    private sealed class Ev {
        data object StartDoc : Ev()
        data class StartTag(val name: String, val attrs: List<Pair<String, String>>) : Ev()
        data class TextEv(val text: String) : Ev()
        data class EndTag(val name: String) : Ev()
        data object EndDoc : Ev()
    }

    private val events = mutableListOf<Ev>()
    private var idx = 0

    init {
        val doc = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
        }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
        events.add(Ev.StartDoc)
        walk(doc.documentElement)
        events.add(Ev.EndDoc)
    }

    private fun walk(node: Node) {
        when (node.nodeType) {
            Node.ELEMENT_NODE -> {
                val el = node as Element
                val attrMap = el.attributes
                val attrs = List(attrMap.length) { i ->
                    val a = attrMap.item(i)
                    a.nodeName to (a.nodeValue ?: "")
                }
                events.add(Ev.StartTag(el.tagName, attrs))
                val children = el.childNodes
                for (i in 0 until children.length) {
                    walk(children.item(i))
                }
                events.add(Ev.EndTag(el.tagName))
            }
            Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> {
                val t = node.nodeValue ?: ""
                if (t.isNotEmpty()) events.add(Ev.TextEv(t))
            }
        }
    }

    private val cur get() = events.getOrElse(idx) { Ev.EndDoc }

    override fun next(): Int {
        if (idx < events.lastIndex) idx++
        return eventType
    }

    override fun getEventType(): Int = when (cur) {
        is Ev.StartDoc -> 0 // START_DOCUMENT
        is Ev.EndDoc -> 1 // END_DOCUMENT
        is Ev.StartTag -> 2 // START_TAG
        is Ev.EndTag -> 3 // END_TAG
        is Ev.TextEv -> 4 // TEXT
    }

    override fun getName(): String? = when (val e = cur) {
        is Ev.StartTag -> e.name
        is Ev.EndTag -> e.name
        else -> null
    }

    override fun getText(): String? = (cur as? Ev.TextEv)?.text

    override fun getAttributeCount(): Int = (cur as? Ev.StartTag)?.attrs?.size ?: -1
    override fun getAttributeName(index: Int): String = (cur as Ev.StartTag).attrs[index].first
    override fun getAttributeValue(index: Int): String = (cur as Ev.StartTag).attrs[index].second
    override fun getAttributeValue(namespace: String?, name: String): String? =
        (cur as? Ev.StartTag)?.attrs?.firstOrNull { it.first == name || it.first.substringAfter(':') == name }?.second

    override fun setFeature(name: String?, state: Boolean) = Unit
    override fun getFeature(name: String?): Boolean = false
    override fun setProperty(name: String?, value: Any?) = Unit
    override fun getProperty(name: String?): Any? = null
    override fun setInput(`in`: Reader?) = Unit
    override fun setInput(inputStream: InputStream?, inputEncoding: String?) = Unit
    override fun getInputEncoding(): String? = "UTF-8"
    override fun defineEntityReplacementText(entityName: String?, replacementText: String?) = Unit
    override fun getNamespaceCount(depth: Int): Int = 0
    override fun getNamespacePrefix(pos: Int): String? = null
    override fun getNamespaceUri(pos: Int): String? = null
    override fun getNamespace(prefix: String?): String? = null
    override fun getDepth(): Int = 0
    override fun getPositionDescription(): String = "event#$idx"
    override fun getLineNumber(): Int = 1
    override fun getColumnNumber(): Int = 1
    override fun isWhitespace(): Boolean = text?.isBlank() ?: false
    override fun getTextCharacters(holderForStartAndLength: IntArray?): CharArray = CharArray(0)
    override fun getNamespace(): String = ""
    override fun getPrefix(): String? = null
    override fun isEmptyElementTag(): Boolean = false
    override fun getAttributeNamespace(index: Int): String = ""
    override fun getAttributePrefix(index: Int): String? = null
    override fun getAttributeType(index: Int): String = "CDATA"
    override fun isAttributeDefault(index: Int): Boolean = false
    override fun nextToken(): Int = next()
    override fun require(type: Int, namespace: String?, name: String?) = Unit
    override fun nextText(): String {
        val nextEv = next()
        return if (nextEv == 4) {
            val t = text ?: ""
            next()
            t
        } else ""
    }
    override fun nextTag(): Int {
        var ev = next()
        while (ev == 4 && isWhitespace) ev = next()
        return ev
    }
}
