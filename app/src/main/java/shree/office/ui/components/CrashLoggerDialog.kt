package shree.office.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import shree.office.engine.CrashLogEntry
import shree.office.engine.CrashLogger
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens

// Interactive Crash Logs & Diagnostics viewer accessible from Settings/Tools.
@Composable
fun CrashLoggerDialog(
    openTabCount: Int,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val logs by CrashLogger.logs.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        CrashLogger.reloadFromDisk()
    }

    val memSummary = remember(logs.size, openTabCount) {
        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)).coerceAtLeast(1)
        val maxMb = (rt.maxMemory() / (1024 * 1024)).coerceAtLeast(1)
        "Heap ${usedMb}MB / ${maxMb}MB • $openTabCount tab(s) • ${CrashLogger.currentEnvironmentSummary()}"
    }

    fun copyText(label: String, body: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, body))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Crash Log"))
        }.onFailure {
            Toast.makeText(context, "Unable to open share sheet", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("crash_logger_dialog"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.94f)
                    .widthIn(max = 600.dp)
                    .heightIn(max = maxHeight * 0.86f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(crystal.popoverBg)
                    .border(0.8.dp, crystal.specularRim, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (logs.isEmpty()) OfficeTokens.SheetGreen.copy(alpha = 0.16f)
                                else OfficeTokens.DangerRed.copy(alpha = 0.16f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (logs.isEmpty()) Icons.Default.VerifiedUser else Icons.Default.BugReport,
                            contentDescription = null,
                            tint = if (logs.isEmpty()) OfficeTokens.SheetGreen else OfficeTokens.DangerRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (logs.isEmpty()) "Crash Logs & Diagnostics" else "Crash Logs (${logs.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = colors.onSurface
                        )
                        Text(
                            text = memSummary,
                            fontSize = 10.5.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("crash_logger_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Crash Logs", tint = colors.onSurfaceVariant)
                    }
                }

                // Quick Toolbar when logs exist
                if (logs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CrashActionPill(
                            icon = Icons.Default.ContentCopy,
                            label = "Copy Latest",
                            accent = colors.primary,
                            tag = "crash_copy_latest_btn",
                            onClick = { copyText("Latest crash log", CrashLogger.formatForSharing(logs.first())) }
                        )
                        CrashActionPill(
                            icon = Icons.Default.Share,
                            label = "Share All",
                            accent = colors.primary,
                            tag = "crash_share_all_btn",
                            onClick = { shareText("Shree Office Crash Report", CrashLogger.formatAllForSharing()) }
                        )
                        Spacer(Modifier.weight(1f))
                        CrashActionPill(
                            icon = Icons.Default.DeleteSweep,
                            label = "Clear",
                            accent = OfficeTokens.DangerRed,
                            tag = "crash_clear_all_btn",
                            onClick = {
                                CrashLogger.clearAll()
                                Toast.makeText(context, "Crash logs cleared", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = crystal.hairlineBorder.copy(alpha = 0.55f))

                // Body
                if (logs.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = null,
                            tint = OfficeTokens.SheetGreen,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No crashes recorded",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Uncaught exceptions and rendering errors are automatically saved here with exact file lines and stack traces.",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            CrashEntryCard(
                                entry = entry,
                                initiallyExpanded = entry.id == logs.first().id,
                                onCopy = { copyText("Crash report", CrashLogger.formatForSharing(entry)) },
                                onShare = { shareText("Crash: ${entry.exceptionClass.substringAfterLast('.')}", CrashLogger.formatForSharing(entry)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CrashEntryCard(
    entry: CrashLogEntry,
    initiallyExpanded: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var expanded by remember(entry.id) { mutableStateOf(initiallyExpanded) }
    val severityAccent = if (entry.isFatal) OfficeTokens.DangerRed else Color(0xFFD97706)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (crystal.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF0F172A).copy(alpha = 0.04f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (entry.isFatal) "FATAL" else "NON-FATAL",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(severityAccent)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = entry.formattedTime,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy crash entry", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Share crash entry", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }

        Text(
            text = "${entry.rootCauseClass.substringAfterLast('.')}: ${entry.rootCauseMessage}",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = severityAccent
        )

        Text(
            text = "At ${entry.appLocation} • Screen: ${entry.breadcrumb} • Thread: ${entry.threadName}",
            fontSize = 11.5.sp,
            fontFamily = JetBrainsMonoFamily,
            color = colors.onSurface
        )

        if (entry.rootCauseClass != entry.exceptionClass || entry.rootCauseMessage != entry.message) {
            Text(
                text = "Outer: ${entry.exceptionClass.substringAfterLast('.')}: ${entry.message}",
                fontSize = 11.sp,
                color = colors.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Hide stack trace" else "Show stack trace",
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (expanded) "Hide full stack trace" else "Show full stack trace",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }

        AnimatedVisibility(visible = expanded) {
            SelectionContainer {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (crystal.isDark) Color.Black.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.06f))
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = entry.stackTrace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
        Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent)
    }
}
