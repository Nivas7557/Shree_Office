package shree.office.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.*
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// MS Word Insert -> Equation Builder dialog with desktop math presets and custom Unicode expression editor
@Composable
fun DocEquationBuilderDialog(
    onDismiss: () -> Unit,
    onInsertEquation: (String) -> Unit
) {
    val presets = remember {
        listOf(
            "Quadratic Formula" to "x = (-b ± √(b² - 4ac)) / 2a",
            "Pythagorean Theorem" to "a² + b² = c²",
            "Area of Circle" to "A = πr²",
            "Definite Integral" to "∫₀^∞ e^(-x²) dx = √π / 2",
            "Summation Series" to "∑ (i = 1 → n) i = n(n + 1) / 2",
            "Euler Identity" to "e^(iπ) + 1 = 0",
            "Binomial Expansion" to "(x + y)ⁿ = ∑ C(n, k) · x^(n-k) · y^k",
            "Standard Deviation" to "σ = √( (1/N) ∑ (xᵢ - μ)² )"
        )
    }
    var customEq by remember { mutableStateOf("x = (-b ± √(b² - 4ac)) / 2a") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Equation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customEq,
                    onValueChange = { customEq = it },
                    label = { Text("Equation expression") },
                    textStyle = LocalTextStyle.current.copy(fontFamily = JetBrainsMonoFamily),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Built-in Math Presets", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(presets) { (name, eq) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { customEq = eq }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                            Text(eq, fontSize = 12.sp, fontFamily = JetBrainsMonoFamily)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = customEq.isNotBlank(),
                onClick = { onInsertEquation(customEq.trim()); onDismiss() }
            ) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Word Insert -> Cover Page Gallery inserting a styled Title, Subtitle, Metadata & Page Break at document start
@Composable
fun DocCoverPageDialog(
    onDismiss: () -> Unit,
    onInsertCover: (List<DocBlock>) -> Unit
) {
    var title by remember { mutableStateOf("Annual Strategy Report") }
    var subtitle by remember { mutableStateOf("Executive Analysis & Roadmap") }
    var author by remember { mutableStateOf("Prepared by Shree Office") }
    val today = remember { SimpleDateFormat("MMMM dd, yyyy", Locale.getDefault()).format(Date()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Cover Page") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Document Title") }, singleLine = true)
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") }, singleLine = true)
                OutlinedTextField(value = author, onValueChange = { author = it }, label = { Text("Author / Organization") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val coverBlocks = listOf(
                    DocBlock(
                        type = DocBlockType.TITLE,
                        text = title.ifBlank { "Document Title" },
                        style = TextFormatStyle(fontSizeSp = 28f, bold = true, align = HorizontalAlign.CENTER, textColorHex = "#2563EB")
                    ),
                    DocBlock(
                        type = DocBlockType.SUBTITLE,
                        text = subtitle,
                        style = TextFormatStyle(fontSizeSp = 16f, italic = true, align = HorizontalAlign.CENTER)
                    ),
                    DocBlock(type = DocBlockType.DIVIDER),
                    DocBlock(
                        type = DocBlockType.PARAGRAPH,
                        text = "$author\n$today",
                        style = TextFormatStyle(fontSizeSp = 13f, align = HorizontalAlign.CENTER, paragraphBorder = true)
                    ),
                    DocBlock(type = DocBlockType.PAGE_BREAK)
                )
                onInsertCover(coverBlocks)
                onDismiss()
            }) { Text("Insert Cover") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Word Insert -> Signature Line dialog adding an executive signature block
@Composable
fun DocSignatureLineDialog(
    onDismiss: () -> Unit,
    onInsertSignature: (String) -> Unit
) {
    var signer by remember { mutableStateOf("Authorized Signatory") }
    var role by remember { mutableStateOf("Director, Operations") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Signature Line") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = signer, onValueChange = { signer = it }, label = { Text("Signer Name") }, singleLine = true)
                OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Title / Role") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onInsertSignature("X _______________________________\n$signer\n$role")
                onDismiss()
            }) { Text("Insert") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// MS Word Insert/View -> Bookmarks manager allowing named jump points on any block
@Composable
fun DocBookmarksDialog(
    blocks: List<DocBlock>,
    activeBlock: DocBlock?,
    onDismiss: () -> Unit,
    onSetBookmark: (blockId: String, name: String?) -> Unit,
    onJumpToBlock: (blockId: String) -> Unit
) {
    var draftName by remember(activeBlock?.id) { mutableStateOf(activeBlock?.bookmarkName.orEmpty()) }
    val bookmarked = remember(blocks) { blocks.filter { !it.bookmarkName.isNullOrBlank() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bookmarks (${bookmarked.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeBlock != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it },
                            label = { Text("Bookmark active block") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            onSetBookmark(activeBlock.id, draftName.trim().ifEmpty { null })
                        }) { Text("Save") }
                    }
                }
                if (bookmarked.isEmpty()) {
                    Text("No bookmarks yet. Name the active block above to create a quick jump point.", fontSize = 12.sp)
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookmarked, key = { it.id }) { blk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onJumpToBlock(blk.id); onDismiss() }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Bookmark, contentDescription = null, tint = OfficeTokens.DocBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(blk.bookmarkName.orEmpty(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(blk.text.take(45).ifBlank { blk.type.label }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// MS Word Review -> Proofing & Spell/Grammar Scanner detecting common typos, repeated words, double spaces, and case issues
@Composable
fun DocProofingDialog(
    doc: DocDocument,
    onDismiss: () -> Unit,
    onAutoFixAll: () -> Unit
) {
    // Runs deterministic local proofing rules across all text blocks
    val issues = remember(doc.blocks) {
        val found = mutableListOf<String>()
        val typoMap = mapOf(
            "teh" to "the", "recieve" to "receive", "seperate" to "separate", "occured" to "occurred",
            "definately" to "definitely", "untill" to "until", "wich" to "which", "thier" to "their",
            "adress" to "address", "acheive" to "achieve", "goverment" to "government", "calender" to "calendar"
        )
        val repeatedWordRegex = Regex("\\b(\\w+)\\s+\\1\\b", RegexOption.IGNORE_CASE)
        doc.blocks.forEachIndexed { idx, blk ->
            val t = blk.text
            if (t.contains("  ")) found.add("Block ${idx + 1}: Extra double spaces detected")
            repeatedWordRegex.find(t)?.let { found.add("Block ${idx + 1}: Repeated word \"${it.value}\"") }
            if (t.isNotBlank() && t.first().isLowerCase() && blk.type == DocBlockType.PARAGRAPH) {
                found.add("Block ${idx + 1}: Sentence starts with lowercase '${t.first()}'")
            }
            val words = t.split(Regex("[^A-Za-z']+"))
            words.forEach { w ->
                val fix = typoMap[w.lowercase(Locale.US)]
                if (fix != null) found.add("Block ${idx + 1}: Spelling \"$w\" → \"$fix\"")
            }
        }
        found
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spelling & Grammar Check") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (issues.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OfficeTokens.SheetGreen)
                        Text("No spelling or grammar issues found! Your document looks clean.", fontSize = 13.sp)
                    }
                } else {
                    Text("${issues.size} proofing suggestion(s) found:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    LazyColumn(modifier = Modifier.heightIn(max = 220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(issues) { msg ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = OfficeTokens.FolderAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(msg, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (issues.isNotEmpty()) {
                Button(onClick = { onAutoFixAll(); onDismiss() }) { Text("Fix All (${issues.size})") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
