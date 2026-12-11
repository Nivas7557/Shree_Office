// DocEditorScreen.kt - Document Editor with Thumbzone Ribbon
// Ribbon is at BOTTOM, not top - So thumb can reach Bold, Italic easily

package shree.office.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DocEditorScreen() {
    // State for document text - User typed content
    var docText by remember { mutableStateOf("") }
    // State for Bold toggle
    var isBold by remember { mutableStateOf(false) }
    // State for Italic toggle
    var isItalic by remember { mutableStateOf(false) }

    // Main layout - Column with TextField on top, Ribbon at bottom
    Column(modifier = Modifier.fillMaxSize()) {
        // Document Text Area - Takes most of screen, top part
        TextField(
            value = docText,
            // When user types, update docText state
            onValueChange = { docText = it },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
            placeholder = { Text("Type here... Shree Office Docs") }
        )

        // Thumbzone Ribbon Bar - At bottom, within thumb reach
        // This is the key change - Controls are in thumbzone
        Surface(
            shadowElevation = 12.dp,
            color = androidx.compose.ui.graphics.Color.White
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Bold Button - Large 56dp touch target for thumb
                IconButton(
                    // Toggle Bold ON/OFF
                    onClick = { isBold = !isBold },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Filled.FormatBold, contentDescription = "Bold")
                }
                // Italic Button
                IconButton(
                    // Toggle Italic ON/OFF
                    onClick = { isItalic = !isItalic },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Filled.FormatItalic, contentDescription = "Italic")
                }
                // Underline Button
                IconButton(
                    // TODO: Toggle underline
                    onClick = { },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Filled.FormatUnderlined, contentDescription = "Underline")
                }
                // Align Left Button
                IconButton(
                    // TODO: Align Left
                    onClick = { },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Filled.FormatAlignLeft, contentDescription = "Align Left")
                }
                // Align Center Button
                IconButton(
                    // TODO: Align Center
                    onClick = { },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(Icons.Filled.FormatAlignCenter, contentDescription = "Align Center")
                }
            }
        }
    }
}
