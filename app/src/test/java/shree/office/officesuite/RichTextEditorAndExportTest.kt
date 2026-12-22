package shree.office.officesuite

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import shree.office.engine.OoxmlEngine
import shree.office.model.DocBlock
import shree.office.model.DocBlockType
import shree.office.model.DocComment
import shree.office.model.DocDocument
import shree.office.model.InlineSpan
import shree.office.model.PageSetup
import shree.office.model.TextFormatStyle
import java.io.ByteArrayOutputStream

// Unit tests covering inline selection rich-text span formatting and HTML/Markdown/Text document exports
class RichTextEditorAndExportTest {

    @Test
    fun applyStyleDeltaToRangeSplitsAndMergesInlineSpansCorrectly() {
        val base = DocBlock(text = "Hello rich world")
        val bolded = applyStyleDeltaToRange(base, 6, 10) { copy(bold = true) }
        assertEquals(1, bolded.inlineSpans.size)
        assertEquals(6, bolded.inlineSpans[0].start)
        assertEquals(10, bolded.inlineSpans[0].end)
        assertEquals(true, bolded.inlineSpans[0].bold)

        val resolvedMid = resolveEffectiveStyleForSelection(bolded, 6, 10)
        assertTrue(resolvedMid.bold)

        // Applying italic onto an overlapping sub-range splits cleanly and preserves bold
        val italicSub = applyStyleDeltaToRange(bolded, 8, 12) { copy(italic = true) }
        val resolvedOverlap = resolveEffectiveStyleForSelection(italicSub, 8, 10)
        assertTrue(resolvedOverlap.bold)
        assertTrue(resolvedOverlap.italic)

        // Clearing inline formatting over [8, 10) removes only that range without dropping [6, 8)
        val cleared = clearInlineSpansInRange(italicSub, 8, 10)
        assertTrue(cleared.inlineSpans.any { it.start == 6 && it.end == 8 && it.bold == true })
        assertFalse(cleared.inlineSpans.any { it.start < 10 && it.end > 8 })
    }

    @Test
    fun adjustInlineSpansShiftsOffsetsOnTextInsertionAndDeletion() {
        val spans = listOf(InlineSpan(start = 6, end = 10, bold = true))
        val inserted = adjustInlineSpansOnTextEdit(spans, "Hello rich world", "Hello very rich world")
        assertEquals(11, inserted[0].start)
        assertEquals(15, inserted[0].end)

        val deleted = adjustInlineSpansOnTextEdit(inserted, "Hello very rich world", "Hello rich world")
        assertEquals(6, deleted[0].start)
        assertEquals(10, deleted[0].end)
    }

    @Test
    fun buildEditableBlockAnnotatedStringKeepsOneToOneCharacterOffsets() {
        val blk = DocBlock(
            text = "Welcome Shree Office",
            inlineSpans = listOf(
                InlineSpan(start = 8, end = 13, bold = true, italic = true, textColorHex = "#185ABD")
            )
        )
        val annotated = buildEditableBlockAnnotatedString(
            block = blk,
            baseColor = Color.Black,
            defaultFont = FontFamily.SansSerif,
            searchQuery = "Office"
        )
        assertEquals(blk.text, annotated.text)
        assertTrue(
            annotated.spanStyles.any {
                it.start == 8 && it.end == 13 &&
                    it.item.fontWeight == FontWeight.Bold &&
                    it.item.fontStyle == FontStyle.Italic
            }
        )
    }

    @Test
    fun safeIdentityOffsetMappingClampsOutOfRangeOffsetsIntoTransformedBounds() {
        val mapping = safeIdentityOffsetMapping(originalLength = 1, transformedLength = 0)
        assertEquals(0, mapping.originalToTransformed(1))
        assertEquals(0, mapping.originalToTransformed(5))
        assertEquals(0, mapping.originalToTransformed(-1))
        assertEquals(1, mapping.transformedToOriginal(4))
        assertEquals(0, mapping.transformedToOriginal(-2))
    }

    @Test
    fun sanitizeTextFieldValueClearsStaleCompositionAndClampsSelection() {
        val stale = TextFieldValue(
            text = "a",
            selection = TextRange(1, 1),
            composition = TextRange(0, 1)
        )
        val sanitized = sanitizeTextFieldValue(stale, targetText = "")
        assertEquals("", sanitized.text)
        assertEquals(TextRange.Zero, sanitized.selection)
        assertNull(sanitized.composition)
    }

    @Test
    fun buildEditableBlockAnnotatedStringRespectsOverrideTextWhenShrinking() {
        val blk = DocBlock(
            text = "A",
            inlineSpans = listOf(InlineSpan(start = 0, end = 1, bold = true))
        )
        val annotated = buildEditableBlockAnnotatedString(
            block = blk,
            baseColor = Color.Black,
            defaultFont = FontFamily.SansSerif,
            overrideText = ""
        )
        assertEquals("", annotated.text)
        assertTrue(annotated.spanStyles.isEmpty())
    }

    @Test
    fun exportDocHtmlPreservesSpansTablesHeadersAndCommentsFlags() {
        val doc = DocDocument(
            pageSetup = PageSetup(
                headerText = "Quarterly Brief",
                footerText = "Confidential",
                showPageNumbers = true
            ),
            blocks = listOf(
                DocBlock(type = DocBlockType.TITLE, text = "Roadmap 2027"),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Launch Alpha build",
                    inlineSpans = listOf(InlineSpan(start = 7, end = 12, bold = true, highlightColorHex = "#FEF08A"))
                ),
                DocBlock(
                    type = DocBlockType.TABLE,
                    tableRows = listOf(listOf("Item", "Status"), listOf("Writer", "Ready"))
                )
            ),
            comments = listOf(DocComment(blockId = "b1", author = "Reviewer", message = "Looks crisp"))
        )

        val withExtras = ByteArrayOutputStream().use { baos ->
            OoxmlEngine.exportDocHtml(doc, "Roadmap", baos, includeHeaderFooter = true, includeComments = true)
            baos.toString(Charsets.UTF_8.name())
        }
        assertTrue(withExtras.contains("<!DOCTYPE html>"))
        assertTrue(withExtras.contains("Quarterly Brief"))
        assertTrue(withExtras.contains("Confidential"))
        assertTrue(withExtras.contains("<strong>Alpha</strong>"))
        assertTrue(withExtras.contains("<th"))
        assertTrue(withExtras.contains("Looks crisp"))

        val cleanBody = ByteArrayOutputStream().use { baos ->
            OoxmlEngine.exportDocHtml(doc, "Roadmap", baos, includeHeaderFooter = false, includeComments = false)
            baos.toString(Charsets.UTF_8.name())
        }
        assertFalse(cleanBody.contains("Quarterly Brief"))
        assertFalse(cleanBody.contains("Looks crisp"))
    }

    @Test
    fun exportDocMarkdownAndPlainTextFormatStructureCleanly() {
        val doc = DocDocument(
            blocks = listOf(
                DocBlock(type = DocBlockType.HEADING_1, text = "Summary"),
                DocBlock(
                    type = DocBlockType.PARAGRAPH,
                    text = "Ship fast today",
                    style = TextFormatStyle(),
                    inlineSpans = listOf(
                        InlineSpan(start = 5, end = 9, bold = true),
                        InlineSpan(start = 10, end = 15, strikethrough = true)
                    )
                ),
                DocBlock(type = DocBlockType.CHECKLIST, text = "Export PDF", checked = true),
                DocBlock(type = DocBlockType.TABLE, tableRows = listOf(listOf("Format", "Ext"), listOf("Markdown", ".md")))
            ),
            comments = listOf(DocComment(blockId = "b2", author = "QA", message = "Verified export"))
        )

        val md = ByteArrayOutputStream().use { baos ->
            OoxmlEngine.exportDocMarkdown(doc, baos, includeComments = true)
            baos.toString(Charsets.UTF_8.name())
        }
        assertTrue(md.contains("# Summary"))
        assertTrue(md.contains("**fast**"))
        assertTrue(md.contains("~~today~~"))
        assertTrue(md.contains("- [x] Export PDF"))
        assertTrue(md.contains("| Format | Ext |"))
        assertTrue(md.contains("Verified export"))

        val txt = ByteArrayOutputStream().use { baos ->
            OoxmlEngine.exportDocPlainText(doc, baos, includeComments = false)
            baos.toString(Charsets.UTF_8.name())
        }
        assertTrue(txt.contains("Summary"))
        assertTrue(txt.contains("[x] Export PDF"))
        assertFalse(txt.contains("Verified export"))
    }
}
