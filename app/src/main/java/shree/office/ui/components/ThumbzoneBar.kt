// ThumbzoneBar.kt - Thumbzone focused bottom bar
// All important actions are in bottom 1/3 of screen for one-hand use
// Thumb can easily reach all buttons without stretching to top

package shree.office.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ThumbzoneBar(
    // List of quick actions to show in thumbzone - Example: New Doc, Scan, Import
    onNewDocClick: () -> Unit,
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    // Bottom sheet style bar - Rounded top corners for thumb friendly feel
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = Color.White,
        // Shadow for floating effect above content
        shadowElevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            // Button 1: New Doc - Most used action, big touch target 56dp for thumb
            Button(
                // When clicked, create new document
                onClick = onNewDocClick,
                modifier = Modifier.height(56.dp)
            ) {
                Text("New Doc")
            }
            // Button 2: Scan - Second most used action
            OutlinedButton(
                // When clicked, open camera scanner
                onClick = onScanClick,
                modifier = Modifier.height(56.dp)
            ) {
                Text("Scan")
            }
            // Button 3: Import - Import existing file
            OutlinedButton(
                // When clicked, open file picker
                onClick = onImportClick,
                modifier = Modifier.height(56.dp)
            ) {
                Text("Import")
            }
        }
    }
}
