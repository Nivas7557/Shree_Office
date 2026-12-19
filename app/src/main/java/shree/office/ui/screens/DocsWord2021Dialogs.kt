package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.*
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Preset describing an MS Word 2021 Design Style Set applied harmoniously across an entire document
data class WordStyleSetPreset(
    val id: String,
    val name: String,
    val description: String,
    val headingFont: String,
    val bodyFont: String,
    val accentHex: String,
    val paperTheme: PaperTheme,
    val lineSpacing: Float
)

val WORD_2021_STYLE_SETS = listOf(
    WordStyleSetPreset(
        id = "executive_blue",
        name = "Executive Modern",
        description = "Crisp Jakarta headings with royal blue accents & balanced spacing",
        headingFont = "Jakarta",
        bodyFont = "Jakarta",
        accentHex = "#1D4ED8",
        paperTheme = PaperTheme.CRISP,
        lineSpacing = 1.4f
    ),
    WordStyleSetPreset(
        id = "academic_serif",
        name = "Academic Classic",
        description = "Merriweather editorial serif on warm paper with 1.6x line spacing",
        headingFont = "Merriweather",
        bodyFont = "Merriweather",
        accentHex = "#1E293B",
        paperTheme = PaperTheme.SEPIA,
        lineSpacing = 1.6f
    ),
    WordStyleSetPreset(
        id = "technical_spec",
        name = "Technical Spec",
        description = "Clean sans headings paired with crisp spacing and teal highlights",
        headingFont = "Jakarta",
        bodyFont = "Jakarta",
        accentHex = "#0F766E",
        paperTheme = PaperTheme.CRISP,
        lineSpacing = 1.35f
    ),
    WordStyleSetPreset(
        id = "obsidian_focus",
        name = "Obsidian Night",
        description = "Low-glare dark paper with soft sky headings for night authoring",
        headingFont = "Jakarta",
        bodyFont = "Jakarta",
        accentHex = "#38BDF8",
        paperTheme = PaperTheme.DARK,
        lineSpacing = 1.45f
    )
)

// MS Word 2021 Design -> Style Set gallery dialog that applies cohesive typography and colors across all blocks
@Composable
fun DocStyleSetDialog(
    onDismiss: () -> Unit,
    onApplyStyleSet: (WordStyleSetPreset) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Word 2021 Style Sets") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Harmonize document fonts, heading colors, paper theme & spacing in one tap:",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant
                )
                WORD_2021_STYLE_SETS.forEach { preset ->
                    val accent = OfficeTokens.parseHexColor(preset.accentHex, OfficeTokens.DocBlue)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.10f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { onApplyStyleSet(preset); onDismiss() }
                            .padding(12.dp)
                    ) {
                        Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accent)
                        Spacer(Modifier.height(2.dp))
                        Text(preset.description, fontSize = 11.5.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Word 2021 Insert -> Quick Parts / Building Blocks picker
@Composable
fun DocQuickPartsDialog(
    docTitle: String,
    onDismiss: () -> Unit,
    onInsertBlocks: (List<DocBlock>, String) -> Unit
) {
    val today = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()) }
    val parts = remember(docTitle, today) {
        listOf(
            Triple("Executive Summary Box", "Framed summary card for reports") {
                listOf(
                    DocBlock(
                        type = DocBlockType.TEXT_BOX,
                        text = "EXECUTIVE SUMMARY\nKey objective, strategic impact, and primary deliverables summarized clearly for stakeholders.",
                        style = TextFormatStyle(fontSizeSp = 13.5f, paragraphShadingHex = "#DBEAFE", paragraphBorder = true)
                    )
                )
            },
            Triple("Meeting Action Table", "Owner, Task, Due Date & Status table") {
                listOf(
                    DocBlock(
                        type = DocBlockType.TABLE,
                        tableRows = listOf(
                            listOf("Action Item", "Owner", "Due Date", "Status"),
                            listOf("Finalize project scope", "Lead", today, "In Progress"),
                            listOf("Review milestone budget", "Finance", today, "Pending")
                        )
                    )
                )
            },
            Triple("Pros & Cons Matrix", "Structured 2-column comparison table") {
                listOf(
                    DocBlock(
                        type = DocBlockType.TABLE,
                        tableRows = listOf(
                            listOf("Advantages (Pros)", "Trade-offs (Cons)"),
                            listOf("Fast offline performance", "Initial setup required"),
                            listOf("Full PDF & DOCX export", "Manual review recommended")
                        )
                    )
                )
            },
            Triple("Confidentiality Notice", "Formal legal footer notice block") {
                listOf(
                    DocBlock(
                        type = DocBlockType.CALLOUT,
                        text = "CONFIDENTIAL: \"$docTitle\" prepared on $today is intended strictly for authorized recipients.",
                        style = TextFormatStyle(fontSizeSp = 12f, italic = true)
                    )
                )
            },
            Triple("Document Metadata Field", "Auto-inserts title, date & author line") {
                listOf(
                    DocBlock(
                        type = DocBlockType.SUBTITLE,
                        text = "Document: $docTitle  |  Date: $today  |  Prepared by: Author",
                        style = TextFormatStyle(fontSizeSp = 12.5f, italic = true)
                    )
                )
            },
            Triple("Endnote Reference", "Formatted numbered endnote block") {
                listOf(
                    DocBlock(
                        type = DocBlockType.FOOTNOTE,
                        text = "[Endnote] Additional source context and methodology notes referenced in the document.",
                        style = TextFormatStyle(fontSizeSp = 12f, italic = true)
                    )
                )
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Parts & Building Blocks") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                parts.forEach { (title, desc, builder) ->
                    ElevatedCard(
                        onClick = { onInsertBlocks(builder(), "Inserted Quick Part: $title"); onDismiss() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text(desc, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Word 2021 References -> Insert Citation (APA / MLA / IEEE formatter)
@Composable
fun DocCitationDialog(
    onDismiss: () -> Unit,
    onInsertCitation: (String) -> Unit
) {
    var author by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("2026") }
    var title by remember { mutableStateOf("") }
    var publisher by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("APA") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Citation & Bibliography") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("APA", "MLA", "IEEE").forEach { s ->
                        FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author (e.g. Sharma, R.)") }, singleLine = true)
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Year") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Work / Article Title") }, singleLine = true)
                OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("Journal / Publisher") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = author.ifBlank { "Author" }
                val y = year.ifBlank { "n.d." }
                val t = title.ifBlank { "Untitled Reference" }
                val p = publisher.ifBlank { "Publication" }
                val formatted = when (style) {
                    "MLA" -> "$a. \"$t.\" $p, $y."
                    "IEEE" -> "[1] $a, \"$t,\" $p, $y."
                    else -> "$a ($y). $t. $p."
                }
                onInsertCitation(formatted)
                onDismiss()
            }) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Word 2021 Review -> Readability & Flesch-Kincaid Document Analytics Dialog
@Composable
fun DocReadabilityDialog(
    doc: DocDocument,
    onDismiss: () -> Unit
) {
    val metrics = remember(doc.blocks) {
        val fullText = doc.blocks.joinToString("\n") { b ->
            if (b.type == DocBlockType.TABLE) b.tableRows.flatten().joinToString(" ") else b.text
        }
        val words = fullText.split(Regex("\\s+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val sentenceCount = fullText.split(Regex("[.!?]+")).count { it.isNotBlank() }.coerceAtLeast(1)
        val paragraphCount = doc.blocks.count { it.text.isNotBlank() || it.type == DocBlockType.TABLE }
        val uniqueWords = words.map { it.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "") }.filter { it.isNotBlank() }.distinct().size
        // Approximate English syllable count for Flesch Reading Ease
        val syllables = words.sumOf { w ->
            val clean = w.lowercase(Locale.US).replace(Regex("[^a-z]"), "")
            if (clean.length <= 3) 1
            else Regex("[aeiouy]+").findAll(clean.removeSuffix("e")).count().coerceAtLeast(1)
        }.coerceAtLeast(1)
        val avgWordsPerSentence = wordCount.toDouble() / sentenceCount.toDouble()
        val avgSyllablesPerWord = if (wordCount == 0) 1.0 else syllables.toDouble() / wordCount.toDouble()
        val flesch = (206.835 - 1.015 * avgWordsPerSentence - 84.6 * avgSyllablesPerWord).coerceIn(0.0, 100.0)
        val level = when {
            flesch >= 75 -> "Very Easy to Read"
            flesch >= 60 -> "Standard / Clear"
            flesch >= 45 -> "Professional / Executive"
            else -> "Technical / Academic"
        }
        val readMins = ((wordCount + 199) / 200).coerceAtLeast(1)
        val speakMins = ((wordCount + 129) / 130).coerceAtLeast(1)
        mapOf(
            "Words" to "$wordCount",
            "Unique Vocabulary" to "$uniqueWords words",
            "Sentences" to "$sentenceCount",
            "Paragraphs / Blocks" to "$paragraphCount",
            "Avg Words / Sentence" to String.format(Locale.US, "%.1f", avgWordsPerSentence),
            "Flesch Reading Ease" to "${flesch.roundToInt()} / 100 ($level)",
            "Reading Time" to "~$readMins min (200 wpm)",
            "Speaking Time" to "~$speakMins min (130 wpm)"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Readability & Document Insights") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                metrics.forEach { (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
