// AppBottomNav.kt - Bottom Navigation for Shree Office
// Designed for thumbzone - Large touch targets, bottom placement only

package shree.office.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*

@Composable
fun AppBottomNav(
    // Current selected tab index - 0=Home, 1=Files, 2=Tools, 3=Mine
    selectedIndex: Int,
    // Callback when user taps a tab
    onTabSelected: (Int) -> Unit
) {
    NavigationBar(
        // White glossy container
        containerColor = androidx.compose.ui.graphics.Color.White,
        // Height is larger for thumb - 80dp instead of default 64dp
        modifier = androidx.compose.ui.Modifier.height(androidx.compose.ui.unit.dp(80.dp))
    ) {
        // Tab 1: Home
        NavigationBarItem(
            icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
            label = { Text("Home") },
            selected = selectedIndex == 0,
            // When tapped, set selected index to 0
            onClick = { onTabSelected(0) }
        )
        // Tab 2: Files
        NavigationBarItem(
            icon = { Icon(Icons.Filled.Folder, contentDescription = "Files") },
            label = { Text("Files") },
            selected = selectedIndex == 1,
            // When tapped, set selected index to 1
            onClick = { onTabSelected(1) }
        )
        // Tab 3: Tools
        NavigationBarItem(
            icon = { Icon(Icons.Filled.Build, contentDescription = "Tools") },
            label = { Text("Tools") },
            selected = selectedIndex == 2,
            // When tapped, set selected index to 2
            onClick = { onTabSelected(2) }
        )
        // Tab 4: Mine
        NavigationBarItem(
            icon = { Icon(Icons.Filled.Person, contentDescription = "Mine") },
            label = { Text("Mine") },
            selected = selectedIndex == 3,
            // When tapped, set selected index to 3
            onClick = { onTabSelected(3) }
        )
    }
}
