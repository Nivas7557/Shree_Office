package shree.office.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.*
import shree.office.ui.components.ColorSwatchRow
import shree.office.ui.components.SubmenuGrid
import shree.office.ui.components.SubmenuTile
import shree.office.ui.theme.OfficeTokens

// Desktop PowerPoint Table Cell Editor Dialog (+Row, -Row, +Col, -Col & live cell text editing)
@Composable
fun SlideTableEditorDialog(
    initialRows: List<List<String>>,
    onDismiss: () -> Unit,
    onSave: (List<List<String>>) -> Unit
) {
    val safeInit = initialRows.ifEmpty { listOf(listOf("Col 1", "Col 2"), listOf("Val 1", "Val 2")) }
    var grid by remember(initialRows) { mutableStateOf(safeInit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Slide Table (${grid.size}×${grid.firstOrNull()?.size ?: 0})") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(onClick = {
                        val cols = (grid.firstOrNull()?.size ?: 2).coerceAtLeast(1)
                        grid = grid + listOf(List(cols) { "" })
                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("Row", fontSize = 11.sp)
                    }
                    FilledTonalButton(enabled = grid.size > 1, onClick = {
                        grid = grid.dropLast(1)
                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("Row", fontSize = 11.sp)
                    }
                    FilledTonalButton(onClick = {
                        grid = grid.mapIndexed { r, row -> row + if (r == 0) "Col ${row.size + 1}" else "" }
                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("Col", fontSize = 11.sp)
                    }
                    FilledTonalButton(enabled = (grid.firstOrNull()?.size ?: 1) > 1, onClick = {
                        grid = grid.map { it.dropLast(1) }
                    }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("Col", fontSize = 11.sp)
                    }
                }
                grid.forEachIndexed { rIdx, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEachIndexed { cIdx, cellVal ->
                            OutlinedTextField(
                                value = cellVal,
                                onValueChange = { updated ->
                                    grid = grid.mapIndexed { r, existingRow ->
                                        if (r != rIdx) existingRow
                                        else existingRow.mapIndexed { c, v -> if (c == cIdx) updated else v }
                                    }
                                },
                                singleLine = true,
                                label = { Text(if (rIdx == 0) "H${cIdx + 1}" else "R${rIdx}C${cIdx + 1}", fontSize = 9.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(grid); onDismiss() }) { Text("Save Table") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Desktop PowerPoint Solid & 2-Stop Gradient Slide Background Dialog
@Composable
fun SlideBackgroundDialog(
    currentStartHex: String?,
    currentEndHex: String?,
    onDismiss: () -> Unit,
    onApplyThisSlide: (startHex: String?, endHex: String?) -> Unit,
    onApplyAllSlides: (startHex: String?, endHex: String?) -> Unit
) {
    var startHex by remember { mutableStateOf(currentStartHex.orEmpty()) }
    var endHex by remember { mutableStateOf(currentEndHex.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Slide Background (Solid / Gradient)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Top / Solid Color (reset = Theme default):", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                ColorSwatchRow(selectedHex = startHex, onSelectHex = { startHex = it })
                Text("Bottom Gradient Color (optional):", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                ColorSwatchRow(selectedHex = endHex, onSelectHex = { endHex = it })
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    onApplyAllSlides(startHex.ifBlank { null }, endHex.ifBlank { null })
                    onDismiss()
                }) { Text("All Slides") }
                Button(onClick = {
                    onApplyThisSlide(startHex.ifBlank { null }, endHex.ifBlank { null })
                    onDismiss()
                }) { Text("This Slide") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Desktop PowerPoint Header & Footer Configuration Dialog (Footer text, Date, Slide Numbers)
@Composable
fun SlideHeaderFooterDialog(
    footerText: String,
    showDate: Boolean,
    showSlideNumbers: Boolean,
    onDismiss: () -> Unit,
    onSave: (footer: String, showDate: Boolean, showNumbersAll: Boolean) -> Unit
) {
    var footerDraft by remember { mutableStateOf(footerText) }
    var dateDraft by remember { mutableStateOf(showDate) }
    var numDraft by remember { mutableStateOf(showSlideNumbers) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Slide Footer & Numbers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = footerDraft,
                    onValueChange = { footerDraft = it },
                    label = { Text("Footer text (e.g. Company Confidential)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Today's Date", fontSize = 13.sp)
                    Switch(checked = dateDraft, onCheckedChange = { dateDraft = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Slide Numbers (All Slides)", fontSize = 13.sp)
                    Switch(checked = numDraft, onCheckedChange = { numDraft = it })
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(footerDraft, dateDraft, numDraft); onDismiss() }) { Text("Apply All") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// Desktop PowerPoint Deck-Wide Find & Replace Dialog
@Composable
fun SlideFindReplaceDialog(
    deck: SlideDeck,
    onDismiss: () -> Unit,
    onReplaceAll: (find: String, replace: String) -> Unit
) {
    var findQuery by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }

    val matchCount = remember(findQuery, deck.slides) {
        if (findQuery.isBlank()) 0
        else deck.slides.sumOf { slide ->
            slide.elements.count { it.text.contains(findQuery, ignoreCase = true) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Find & Replace in Deck") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    label = { Text("Find text across all slides") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = if (findQuery.isBlank()) "Enter text to scan ${deck.slides.size} slide(s)" else "Found in $matchCount object(s)",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                enabled = findQuery.isNotBlank() && matchCount > 0,
                onClick = { onReplaceAll(findQuery, replaceText); onDismiss() }
            ) { Text("Replace All") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Desktop PowerPoint Interactive Action Link Dialog (click object in Slideshow to jump to target slide)
@Composable
fun SlideActionLinkDialog(
    slideCount: Int,
    currentTargetIndex: Int?,
    onDismiss: () -> Unit,
    onSelectTarget: (Int?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Object Action Hyperlink") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("When tapped during Slideshow, jump directly to:", fontSize = 12.sp)
                SubmenuGrid {
                    SubmenuTile(
                        label = "None",
                        accent = OfficeTokens.SlideOrange,
                        active = currentTargetIndex == null
                    ) { onSelectTarget(null); onDismiss() }
                    for (i in 0 until slideCount) {
                        SubmenuTile(
                            label = "Slide ${i + 1}",
                            accent = OfficeTokens.SlideOrange,
                            active = currentTargetIndex == i
                        ) { onSelectTarget(i); onDismiss() }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
