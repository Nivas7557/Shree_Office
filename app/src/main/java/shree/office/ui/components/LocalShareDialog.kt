package shree.office.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shree.office.data.OfficeRepository
import shree.office.engine.LocalWifiShareServer
import shree.office.engine.QrCodeCanvas
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface

// Zero-Internet Local Wi-Fi / Hotspot P2P File Share crystal portal with responsive %-based QR display
@Composable
fun LocalShareDialog(
    repository: OfficeRepository,
    onFilesChanged: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val server = remember(appContext) { LocalWifiShareServer(appContext, repository, onFilesChanged) }
    var serverUrl by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val result = withContext(Dispatchers.IO) { server.start(8080) }
            result.onSuccess { serverUrl = it }.onFailure { errorMsg = it.message ?: "Unable to start local server" }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            errorMsg = e.message ?: "Unable to start local server"
        }
    }

    DisposableEffect(Unit) {
        onDispose { server.stop() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val qrSize = (minOf(maxWidth, maxHeight) * 0.48f).coerceIn(150.dp, 220.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(crystal.popoverBg)
                    .border(0.8.dp, crystal.specularRim, RoundedCornerShape(26.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)
                val dangerAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(sheetAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.WifiTethering, contentDescription = null, tint = sheetAccent, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Wi-Fi P2P Share", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.onSurface)
                        Text("Zero internet • Instant QR transfer", fontSize = 11.sp, color = sheetAccent)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    }
                }

                Text(
                    "Connect your PC or phone to the same Wi-Fi or Hotspot, then scan the QR code or open the link below.",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = dangerAccent, fontSize = 12.sp, textAlign = TextAlign.Center)
                } else if (serverUrl.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(10.dp)
                    ) {
                        QrCodeCanvas(payload = serverUrl, size = qrSize)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .crystalAuraSurface(shape = RoundedCornerShape(14.dp), accent = sheetAccent, selected = true)
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            serverUrl,
                            fontSize = 12.5.sp,
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = sheetAccent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Wi-Fi Share URL", serverUrl))
                            Toast.makeText(context, "Copied URL", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy URL", tint = sheetAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(
                        "Uploads land inside SharedInbox automatically while this portal stays open.",
                        fontSize = 10.5.sp,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                } else {
                    CircularProgressIndicator(color = sheetAccent, modifier = Modifier.padding(24.dp))
                }

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DangerRed, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) { Text("Stop Sharing", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
