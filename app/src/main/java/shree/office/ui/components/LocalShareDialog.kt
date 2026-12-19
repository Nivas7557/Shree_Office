package shree.office.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.data.OfficeRepository
import shree.office.engine.LocalWifiShareServer
import shree.office.engine.QrCodeCanvas
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// Zero-Internet Local Wi-Fi / Hotspot P2P File Share Dialog with scannable pure-Kotlin QR Code
@Composable
fun LocalShareDialog(
    repository: OfficeRepository,
    onFilesChanged: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val server = remember { LocalWifiShareServer(context, repository, onFilesChanged) }
    var serverUrl by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val result = server.start(8080)
        result.onSuccess { serverUrl = it }.onFailure { errorMsg = it.message ?: "Unable to start local server" }
    }

    DisposableEffect(Unit) {
        onDispose { server.stop() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.WifiTethering, contentDescription = null, tint = OfficeTokens.SheetGreen)
                Text("Local Wi-Fi P2P Share", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Connect PC or phone to the same Wi-Fi / Hotspot. Scan QR or open the URL in any browser — zero internet needed!",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = OfficeTokens.DangerRed, fontSize = 12.sp)
                } else if (serverUrl.isNotEmpty()) {
                    QrCodeCanvas(payload = serverUrl, size = 186.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, OfficeTokens.SheetGreen.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            serverUrl,
                            fontSize = 12.5.sp,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = OfficeTokens.SheetGreen,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Wi-Fi Share URL", serverUrl))
                            Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy URL", tint = OfficeTokens.SheetGreen)
                        }
                    }
                    Text(
                        "Uploaded files are saved inside SharedInbox folder. Keep this dialog open while transferring.",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    CircularProgressIndicator(color = OfficeTokens.SheetGreen)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DangerRed)
            ) { Text("Stop Sharing") }
        }
    )
}
