// SettingsScreen.kt - Settings Screen for Shree Office
// Original Open Source style - Local Storage Only, No Cloud, Offline First
// No other brand names, no cloud storage promotion

package shree.office.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen() {
    // State for Offline Mode toggle - Default is ON for open source privacy
    var isOfflineMode by remember { mutableStateOf(true) }
    // State for Dark Mode toggle
    var isDarkMode by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))

        // Section 1: Storage - Local Only, No Cloud
        Text("Storage", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        // Card showing local storage usage
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Local storage info - Original open source approach
                Text("Local Storage Only")
                Text("No Cloud Sync - Your files stay on your phone")
                Spacer(modifier = Modifier.height(8.dp))
                // Progress bar for storage - 1.8 GB used out of 5 GB
                LinearProgressIndicator(
                    progress = 0.36f, // 1.8 / 5.0 = 0.36
                    modifier = Modifier.fillMaxWidth()
                )
                Text("1.8 GB / 5.0 GB Used")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 2: Privacy & Offline
        Text("Privacy", style = MaterialTheme.typography.titleMedium)
        // Offline Mode Switch - When ON, app never uses internet
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Offline Mode")
            // Toggle for Offline Mode - TODO: Save to preferences
            Switch(checked = isOfflineMode, onCheckedChange = { isOfflineMode = it })
        }
        // Dark Mode Switch
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Dark Mode")
            // Toggle for Dark Mode
            Switch(checked = isDarkMode, onCheckedChange = { isDarkMode = it })
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 3: About - Open Source Info
        Text("About", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Shree Office")
                Text("Version 1.0.0")
                Text("Package: shree.office")
                // Open source license info - Important for open source trust
                Text("Open Source - Apache 2.0 License")
                Text("Source code is open for everyone to audit")
                // Button to view licenses - TODO: Open licenses screen
                TextButton(onClick = { /* TODO: Show open source licenses */ }) {
                    Text("View Open Source Licenses")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Section 4: Danger Zone - Clear Cache in thumbzone
        Button(
            // When clicked, clear app cache - TODO: Implement clear cache logic
            onClick = { },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("Clear Cache - Free Up Space")
        }
    }
}
