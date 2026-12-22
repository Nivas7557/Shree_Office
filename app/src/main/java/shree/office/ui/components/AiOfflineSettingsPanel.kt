package shree.office.ui.components

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shree.office.engine.AiBackend
import shree.office.engine.AiConfig
import shree.office.engine.AiModelTransferManager
import shree.office.engine.AiResourceSnapshot
import shree.office.engine.AiRuntimeMonitor
import shree.office.engine.AiSettingsStore
import shree.office.engine.LocalModelRuntimeBridge
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalSurface
import java.util.Locale
import kotlin.math.roundToInt

// Dedicated offline AI settings panel with live RAM/CPU sparkline monitor, execution backend selector, and cache/model manager
@Composable
fun AiOfflineSettingsPanel(
    config: AiConfig,
    onConfigChange: (AiConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    val maxCores = remember { Runtime.getRuntime().availableProcessors().coerceAtLeast(1) }
    var snapshot by remember { mutableStateOf<AiResourceSnapshot?>(null) }
    val ramHistory = remember { mutableStateListOf<Float>() }
    val cpuHistory = remember { mutableStateListOf<Float>() }
    var confirmClearModels by remember { mutableStateOf(false) }
    var isClearingCache by remember { mutableStateOf(false) }

    val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)
    val docAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, crystal.isDark)
    val slideAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SlideOrange, crystal.isDark)
    val dangerAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)
    val violetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.AccentViolet, crystal.isDark)

    suspend fun refreshSampleNow() {
        val next = withContext(Dispatchers.IO) { AiRuntimeMonitor.sample(context) }
        snapshot = next
        ramHistory.add(next.deviceRamPct.coerceIn(0f, 1f))
        if (ramHistory.size > 20) ramHistory.removeAt(0)
        cpuHistory.add((next.cpuUsagePct / 100f).coerceIn(0f, 1f))
        if (cpuHistory.size > 20) cpuHistory.removeAt(0)
    }

    // Live polling every 1500ms while the panel is visible
    LaunchedEffect(Unit) {
        while (true) {
            refreshSampleNow()
            delay(1500L)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Real-Time RAM & CPU Monitor Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .crystalSurface(shape = RoundedCornerShape(18.dp), accentTint = docAccent)
                .padding(14.dp)
                .testTag("ai_resource_monitor_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(docAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = docAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Live Resource Monitor",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = snapshot?.runtimeStatusLabel ?: "Measuring runtime...",
                            fontSize = 10.sp,
                            color = if (snapshot?.nativeRuntimeAvailable == true) sheetAccent else colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val badgeColor = if (snapshot?.nativeRuntimeAvailable == true) sheetAccent else slideAccent
                Text(
                    text = if (snapshot?.nativeRuntimeAvailable == true) "Native OK" else "Semantic",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            val cur = snapshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // RAM Meter & Sparkline
                ResourceSparkCard(
                    title = "RAM USAGE",
                    primaryValue = if (cur != null) String.format(Locale.US, "%.0f MB", cur.appPssMb) else "--",
                    subValue = if (cur != null) {
                        String.format(Locale.US, "App PSS • %.0f%% sys", cur.deviceRamPct * 100f)
                    } else "Polling...",
                    progress = cur?.deviceRamPct ?: 0f,
                    samples = ramHistory,
                    accent = docAccent,
                    modifier = Modifier.weight(1f)
                )
                // CPU Meter & Sparkline
                ResourceSparkCard(
                    title = "CPU LOAD",
                    primaryValue = if (cur != null) String.format(Locale.US, "%.1f%%", cur.cpuUsagePct) else "--",
                    subValue = "${cur?.cpuCores ?: maxCores} cores active",
                    progress = ((cur?.cpuUsagePct ?: 0f) / 100f).coerceIn(0f, 1f),
                    samples = cpuHistory,
                    accent = violetAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            if (cur != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device RAM: ${cur.deviceUsedRamMb} / ${cur.deviceTotalRamMb} MB",
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFamily,
                        color = colors.onSurfaceVariant
                    )
                    if (cur.isModelLoaded) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(dangerAccent.copy(alpha = 0.14f))
                                .border(0.6.dp, dangerAccent.copy(alpha = 0.45f), CircleShape)
                                .clickable {
                                    LocalModelRuntimeBridge.unloadModel()
                                    Toast.makeText(context, "Model unloaded from memory", Toast.LENGTH_SHORT).show()
                                    scope.launch { refreshSampleNow() }
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("ai_unload_model_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Unload Now",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = dangerAccent
                            )
                        }
                    }
                }
            }
        }

        // 2. Offline AI Runtime Preferences Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .crystalSurface(shape = RoundedCornerShape(18.dp), accentTint = violetAccent)
                .padding(14.dp)
                .testTag("ai_offline_prefs_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(violetAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = violetAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = "Offline Runtime Preferences",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Text(
                        text = config.executionBackend.hint,
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Execution Backend Selector
            Text(
                text = "Execution Backend",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiBackend.entries.forEach { backend ->
                    val selected = config.executionBackend == backend
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) violetAccent.copy(alpha = 0.16f)
                                else colors.surfaceContainerHighest.copy(alpha = 0.35f)
                            )
                            .border(
                                width = if (selected) 1.2.dp else 0.55.dp,
                                color = if (selected) violetAccent else crystal.hairlineBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onConfigChange(config.copy(executionBackend = backend)) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("ai_backend_${backend.name.lowercase(Locale.US)}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = backend.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) violetAccent else colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // CPU Thread Count Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CPU Threads",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "${config.cpuThreads} / $maxCores",
                        fontSize = 11.sp,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        color = docAccent
                    )
                }
                if (maxCores > 1) {
                    Slider(
                        value = config.cpuThreads.coerceIn(1, maxCores).toFloat(),
                        onValueChange = { value ->
                            onConfigChange(config.copy(cpuThreads = value.roundToInt().coerceIn(1, maxCores)))
                        },
                        valueRange = 1f..maxCores.toFloat(),
                        steps = (maxCores - 2).coerceAtLeast(0),
                        modifier = Modifier.fillMaxWidth().testTag("ai_cpu_threads_slider")
                    )
                }
            }

            // Context Window Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Context Window",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(512, 1024, 2048).forEach { ctx ->
                        val picked = config.contextWindow == ctx
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (picked) docAccent.copy(alpha = 0.16f)
                                    else colors.surfaceContainerHighest.copy(alpha = 0.3f)
                                )
                                .border(
                                    width = if (picked) 1.dp else 0.55.dp,
                                    color = if (picked) docAccent else crystal.hairlineBorder,
                                    shape = CircleShape
                                )
                                .clickable { onConfigChange(config.copy(contextWindow = ctx)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ai_ctx_$ctx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$ctx",
                                fontSize = 10.5.sp,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                color = if (picked) docAccent else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)

            // Smart Hibernation Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Smart Hibernation",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Auto-unload idle local models after 2 minutes to save RAM.",
                        fontSize = 10.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                Switch(
                    checked = config.autoUnloadIdle,
                    onCheckedChange = { onConfigChange(config.copy(autoUnloadIdle = it)) },
                    modifier = Modifier.testTag("ai_auto_unload_switch")
                )
            }
        }

        // 3. Storage & Cache Manager Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .crystalSurface(shape = RoundedCornerShape(18.dp), accentTint = sheetAccent)
                .padding(14.dp)
                .testTag("ai_storage_manager_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(sheetAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storage,
                            contentDescription = null,
                            tint = sheetAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Local Cache & AI Weights",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Manage disk footprint inside private app storage",
                            fontSize = 10.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            val cur = snapshot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StorageStatChip(
                    label = "App Cache",
                    value = formatMbLabel(cur?.cacheSizeMb ?: 0f),
                    accent = docAccent,
                    modifier = Modifier.weight(1f)
                )
                StorageStatChip(
                    label = "DOCX Media",
                    value = formatMbLabel(cur?.docxMediaCacheMb ?: 0f),
                    accent = slideAccent,
                    modifier = Modifier.weight(1f)
                )
                StorageStatChip(
                    label = "AI Models",
                    value = formatMbLabel(cur?.modelsTotalMb ?: 0f),
                    accent = sheetAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            // Per-model footprint breakdown rows
            val installedEntries = AiSettingsStore.LOCAL_MODELS.mapNotNull { spec ->
                val sizeMb = cur?.modelSizesMb?.get(spec.tier)
                if (sizeMb != null && sizeMb > 0f) spec to sizeMb else null
            }
            if (installedEntries.isEmpty()) {
                Text(
                    text = "No offline model weights downloaded yet (0 MB footprint).",
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    installedEntries.forEach { (spec, sizeMb) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceContainerHighest.copy(alpha = 0.28f))
                                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Memory,
                                    contentDescription = null,
                                    tint = sheetAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = spec.displayName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = formatMbLabel(sizeMb),
                                        fontSize = 10.sp,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    AiModelTransferManager.deleteModel(context, spec)
                                    Toast.makeText(context, "Deleted ${spec.displayName}", Toast.LENGTH_SHORT).show()
                                    scope.launch { refreshSampleNow() }
                                },
                                modifier = Modifier.testTag("ai_delete_model_${spec.tier.name.lowercase(Locale.US)}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${spec.displayName}",
                                    tint = dangerAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Cache & Model cleanup action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (isClearingCache) return@OutlinedButton
                        isClearingCache = true
                        scope.launch {
                            val freed = withContext(Dispatchers.IO) { AiRuntimeMonitor.clearAppCaches(context) }
                            isClearingCache = false
                            Toast.makeText(
                                context,
                                String.format(Locale.US, "Cleared %.2f MB cache", freed),
                                Toast.LENGTH_SHORT
                            ).show()
                            refreshSampleNow()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, docAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_clear_cache_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = docAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isClearingCache) "Clearing..." else "Clear Cache",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = docAccent,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { confirmClearModels = true },
                    enabled = installedEntries.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        0.8.dp,
                        if (installedEntries.isNotEmpty()) dangerAccent.copy(alpha = 0.6f)
                        else crystal.hairlineBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_clear_all_models_btn")
                ) {
                    Text(
                        text = "Clear Models",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (installedEntries.isNotEmpty()) dangerAccent else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (confirmClearModels) {
        AlertDialog(
            onDismissRequest = { confirmClearModels = false },
            title = { Text("Delete all offline AI models?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "All downloaded .gguf and .onnx weights will be removed from app storage. Your documents and the built-in Zero-RAM engine remain safe."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearModels = false
                        scope.launch {
                            val removed = withContext(Dispatchers.IO) {
                                AiRuntimeMonitor.clearAllDownloadedModels(context)
                            }
                            Toast.makeText(
                                context,
                                "Deleted $removed model${if (removed == 1) "" else "s"}",
                                Toast.LENGTH_SHORT
                            ).show()
                            refreshSampleNow()
                        }
                    },
                    modifier = Modifier.testTag("ai_confirm_clear_models_btn")
                ) {
                    Text("Delete All", color = dangerAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearModels = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ResourceSparkCard(
    title: String,
    primaryValue: String,
    subValue: String,
    progress: Float,
    samples: List<Float>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 420),
        label = "metric_progress"
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerHighest.copy(alpha = 0.28f))
            .border(0.55.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = title,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = colors.onSurfaceVariant
        )
        Text(
            text = primaryValue,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFamily,
            color = colors.onSurface,
            maxLines = 1
        )
        // Compact animated sparkline graph
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val w = size.width
            val h = size.height
            if (samples.size < 2 || w <= 0f || h <= 0f) {
                val y = h * (1f - animatedProgress.coerceIn(0.05f, 0.95f))
                drawLine(
                    color = accent.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 2.dp.toPx()
                )
            } else {
                val stepX = w / (samples.size - 1).coerceAtLeast(1)
                val linePath = Path()
                val fillPath = Path()
                samples.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = (h - 2.dp.toPx()) * (1f - v.coerceIn(0.02f, 1f)) + 1.dp.toPx()
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.02f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = accent,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        LinearProgressIndicator(
            progress = { animatedProgress },
            color = accent,
            trackColor = accent.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
        )
        Text(
            text = subValue,
            fontSize = 9.5.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StorageStatChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.09f))
            .border(0.55.dp, accent.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFamily,
            color = colors.onSurface,
            maxLines = 1
        )
    }
}

private fun formatMbLabel(mb: Float): String =
    if (mb < 0.05f) "0 MB" else String.format(Locale.US, "%.1f MB", mb)
