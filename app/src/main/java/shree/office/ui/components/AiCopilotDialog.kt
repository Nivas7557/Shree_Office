package shree.office.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import shree.office.engine.*
import shree.office.model.Worksheet
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.OfficeTokens

// In-editor Excel AI Copilot dialog supporting Telugu, Tanglish & English formula generation + instant sheet analysis
@Composable
fun SheetAiCopilotDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    activeRange: String,
    onInsertFormula: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf<AiReply?>(null) }

    val quickChips = listOf(
        "Unique values",
        "Filter > 5000",
        "Sort desc",
        "Analyze sheet",
        "GST 18%",
        "Loan EMI"
    )

    fun runPrompt(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        prompt = q
        busy = true
        scope.launch {
            reply = AiCopilotEngine.askExcelCopilot(context, q, sheet, evaluated, activeRange)
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OfficeTokens.SheetGreen)
                Text("Excel AI Copilot", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDismiss(); onOpenSettings() }) { Text("Engine", fontSize = 11.sp) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Active: ${AiSettingsStore.load(context).activeTier.label} • Range $activeRange",
                    fontSize = 11.sp,
                    color = OfficeTokens.SheetGreen
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickChips.forEach { chip ->
                        AssistChip(
                            onClick = { runPrompt(chip) },
                            label = { Text(chip, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Ask in English / Telugu / Tanglish") },
                    placeholder = { Text("e.g., unique values in C2:C7 or mottam sum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { runPrompt(prompt) },
                    enabled = !busy && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Ask Copilot")
                }

                reply?.let { r ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, OfficeTokens.SheetGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(r.sourceTierLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                        Text(r.text, fontSize = 12.sp)
                        r.suggestedFormula?.let { f ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(8.dp)
                            ) {
                                Text(f, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.AccentCyan)
                            }
                            Button(
                                onClick = {
                                    onInsertFormula(f)
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Insert Formula") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// In-editor Word AI Copilot dialog (Summarize, Fix Grammar, Formal Letter, Bullet Points, Word-to-Slides Auto-Deck)
@Composable
fun DocsAiCopilotDialog(
    documentText: String,
    onInsertText: (String) -> Unit,
    onGenerateSlidesDeck: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf<AiReply?>(null) }

    val quickChips = listOf("Summarize", "Fix Grammar", "Bullet Points", "Formal Letter")

    fun runPrompt(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        prompt = q
        busy = true
        scope.launch {
            reply = AiCopilotEngine.askDocsCopilot(context, q, documentText)
            busy = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OfficeTokens.DocBlue)
                Text("Word AI Copilot", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { onDismiss(); onOpenSettings() }) { Text("Engine", fontSize = 11.sp) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Active: ${AiSettingsStore.load(context).activeTier.label}", fontSize = 11.sp, color = OfficeTokens.DocBlue)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickChips.forEach { chip ->
                        AssistChip(onClick = { runPrompt(chip) }, label = { Text(chip, fontSize = 11.sp) })
                    }
                }
                if (onGenerateSlidesDeck != null) {
                    OutlinedButton(
                        onClick = { onDismiss(); onGenerateSlidesDeck() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Slideshow, contentDescription = null, tint = OfficeTokens.SlideOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Convert Doc → Slides Auto-Deck")
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Write, summarize, or polish...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { runPrompt(prompt) },
                    enabled = !busy && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Generate")
                }
                reply?.let { r ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, OfficeTokens.DocBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(r.sourceTierLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
                        Text(r.text, fontSize = 12.sp)
                        Button(
                            onClick = { onInsertText(r.text); onDismiss() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Insert into Document") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Complete 3-Tier AI Engine Settings Dialog:
// 1) Primary Built-in Zero-RAM AI (0 MB)
// 2) Two Open-Source One-Time Downloadable Local Models (with instructions, download progress, delete)
// 3) Custom Private AI (API-based BYOK: Gemini, Groq, OpenAI, DeepSeek, OpenRouter, LAN Ollama)
@Composable
fun AiEngineSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var config by remember { mutableStateOf(AiSettingsStore.load(context)) }
    var downloadProgress by remember { mutableStateOf<Map<AiTier, Int>>(emptyMap()) }
    var downloadStatus by remember { mutableStateOf<Map<AiTier, String>>(emptyMap()) }
    var downloadedVersion by remember { mutableIntStateOf(0) }
    var testingApi by remember { mutableStateOf(false) }
    var apiTestMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = OfficeTokens.AccentViolet)
                Text("AI Engine Settings", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // TIER 1: Primary Zero-RAM Built-in Engine
                val zSelected = config.activeTier == AiTier.ZERO_RAM
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (zSelected) OfficeTokens.SheetGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.2.dp, if (zSelected) OfficeTokens.SheetGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .clickable {
                            config = config.copy(activeTier = AiTier.ZERO_RAM)
                            AiSettingsStore.save(context, config)
                        }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("1. ${AiTier.ZERO_RAM.label}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        if (zSelected) Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = OfficeTokens.SheetGreen, modifier = Modifier.size(18.dp))
                    }
                    Text(AiTier.ZERO_RAM.badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                    Text(AiTier.ZERO_RAM.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // TIER 2: Two Open-Source One-Time Downloadable Local Models
                Text("2. OPEN-SOURCE LOCAL MODELS (ONE-TIME DOWNLOAD)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                AiSettingsStore.LOCAL_MODELS.forEachIndexed { idx, spec ->
                    val isDownloaded = remember(downloadedVersion) { AiSettingsStore.isModelDownloaded(context, spec) }
                    val sizeText = remember(downloadedVersion) { AiSettingsStore.downloadedSizeMb(context, spec) }
                    val isActive = config.activeTier == spec.tier
                    val pct = downloadProgress[spec.tier]
                    val status = downloadStatus[spec.tier]

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) OfficeTokens.DocBlue.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.1.dp, if (isActive) OfficeTokens.DocBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("2${'a' + idx}. ${spec.displayName}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                Text(
                                    if (isDownloaded) "Downloaded • $sizeText (Ready Offline)" else "One-time Wi-Fi • ${spec.approxSizeLabel}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDownloaded) OfficeTokens.SheetGreen else OfficeTokens.DocBlue
                                )
                            }
                            if (isActive) Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = OfficeTokens.DocBlue, modifier = Modifier.size(18.dp))
                        }
                        Text(spec.instructions, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (pct != null) {
                            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                            Text(status ?: "Downloading $pct%...", fontSize = 10.sp, color = OfficeTokens.DocBlue)
                        } else if (!status.isNullOrBlank()) {
                            Text(status, fontSize = 10.sp, color = if (status.startsWith("Failed")) OfficeTokens.DangerRed else OfficeTokens.SheetGreen)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isDownloaded) {
                                Button(
                                    onClick = {
                                        config = config.copy(activeTier = spec.tier)
                                        AiSettingsStore.save(context, config)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text(if (isActive) "Active" else "Use Model", fontSize = 11.sp) }
                                OutlinedButton(
                                    onClick = {
                                        AiSettingsStore.deleteModel(context, spec)
                                        if (config.activeTier == spec.tier) {
                                            config = config.copy(activeTier = AiTier.ZERO_RAM)
                                            AiSettingsStore.save(context, config)
                                        }
                                        downloadedVersion++
                                    }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = OfficeTokens.DangerRed, modifier = Modifier.size(16.dp))
                                }
                            } else {
                                Button(
                                    onClick = {
                                        downloadProgress = downloadProgress + (spec.tier to 0)
                                        downloadStatus = downloadStatus + (spec.tier to "Connecting...")
                                        scope.launch {
                                            val res = AiSettingsStore.downloadModel(context, spec) { p, doneMb, totMb ->
                                                downloadProgress = downloadProgress + (spec.tier to p)
                                                downloadStatus = downloadStatus + (spec.tier to String.format(java.util.Locale.US, "%.1f / %.1f MB (%d%%)", doneMb, totMb, p))
                                            }
                                            downloadProgress = downloadProgress - spec.tier
                                            res.onSuccess {
                                                downloadStatus = downloadStatus + (spec.tier to "Downloaded & ready offline!")
                                                config = config.copy(activeTier = spec.tier)
                                                AiSettingsStore.save(context, config)
                                                downloadedVersion++
                                            }.onFailure { err ->
                                                downloadStatus = downloadStatus + (spec.tier to "Failed: ${err.message ?: "Check Wi-Fi"}")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download Once (${spec.approxSizeLabel})", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // TIER 3: Custom Private API-based AI (BYOK)
                Text("3. CUSTOM PRIVATE AI (API / BYOK)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SlideOrange)
                val apiSelected = config.activeTier == AiTier.CUSTOM_API
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (apiSelected) OfficeTokens.SlideOrange.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.1.dp, if (apiSelected) OfficeTokens.SlideOrange else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CustomApiPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = config.preset == preset,
                                onClick = {
                                    config = config.copy(
                                        preset = preset,
                                        apiBaseUrl = preset.baseUrl,
                                        modelId = preset.defaultModel
                                    )
                                },
                                label = { Text(preset.displayName, fontSize = 10.5.sp) }
                            )
                        }
                    }
                    Text(config.preset.setupHint, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = config.apiBaseUrl,
                        onValueChange = { config = config.copy(apiBaseUrl = it) },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = config.modelId,
                        onValueChange = { config = config.copy(modelId = it) },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (config.preset != CustomApiPreset.OLLAMA) {
                        OutlinedTextField(
                            value = config.apiKey,
                            onValueChange = { config = config.copy(apiKey = it) },
                            label = { Text("Your Private API Key") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = !testingApi,
                            onClick = {
                                testingApi = true
                                apiTestMessage = null
                                scope.launch {
                                    val res = AiCopilotEngine.testConnection(config)
                                    testingApi = false
                                    apiTestMessage = res.fold(
                                        onSuccess = { "Connected: $it" },
                                        onFailure = { "Error: ${it.message}" }
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (testingApi) "Testing..." else "Test API", fontSize = 11.sp) }
                        Button(
                            onClick = {
                                config = config.copy(activeTier = AiTier.CUSTOM_API)
                                AiSettingsStore.save(context, config)
                                Toast.makeText(context, "Custom AI activated", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (apiSelected) "Active" else "Activate", fontSize = 11.sp) }
                    }
                    apiTestMessage?.let {
                        Text(
                            it,
                            fontSize = 10.5.sp,
                            color = if (it.startsWith("Connected")) OfficeTokens.SheetGreen else OfficeTokens.DangerRed
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                AiSettingsStore.save(context, config)
                onDismiss()
            }) { Text("Save & Close") }
        }
    )
}
