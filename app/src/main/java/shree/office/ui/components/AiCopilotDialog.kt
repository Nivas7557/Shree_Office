package shree.office.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import shree.office.engine.*
import shree.office.model.SlideDeck
import shree.office.model.SlidePage
import shree.office.model.Worksheet
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.crystalSurface
import shree.office.ui.theme.glossyPill
import java.util.Locale

// Floating AI Copilot FAB rendered inside active document workspaces cleanly above the bottom status bar
@Composable
fun WsAiFloatingFab(
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val secondaryStop = crystal.palette.swatchStops.lastOrNull() ?: accent
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 5.dp,
        border = BorderStroke(0.55.dp, Color.White.copy(alpha = if (crystal.isDark) 0.28f else 0.55f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .glossyPill(
                shape = CircleShape,
                colors = listOf(accent.copy(alpha = 0.94f), secondaryStop.copy(alpha = 0.92f)),
                borderColor = Color.White.copy(alpha = if (crystal.isDark) 0.30f else 0.58f),
                borderWidth = 0.6.dp
            )
            .testTag("worksuite_ai_fab")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "Open AI Studio",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "AI",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

// Sleek %-based crystal floating dialog shell used across AI Copilot & Settings panels
@Composable
private fun CrystalModalShell(
    title: String,
    subtitle: String,
    accent: Color,
    headerAction: (@Composable () -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val modalShape = RoundedCornerShape(20.dp)
    val modalBg = if (crystal.isDark) {
        Color(0xFF0C1322).copy(alpha = if (glassEnabled) 0.97f else 0.99f)
    } else {
        if (glassEnabled) crystal.glassPopoverBg else crystal.popoverBg
    }
    val safeAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }

    val animatedScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0.05f else 1f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = 0.82f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
        ),
        label = "ai_bubble_scale"
    )
    val animatedAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0f else 1f,
        animationSpec = androidx.compose.animation.core.tween(180),
        label = "ai_bubble_alpha"
    )

    fun handleAnimatedDismiss(action: () -> Unit) {
        if (!isClosing) {
            isClosing = true
            scope.launch {
                kotlinx.coroutines.delay(175)
                action()
            }
        }
    }

    Dialog(
        onDismissRequest = { handleAnimatedDismiss(onDismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (crystal.isDark) 0.56f else 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.78f
            Surface(
                shape = modalShape,
                color = modalBg,
                shadowElevation = 18.dp,
                border = BorderStroke(if (glassEnabled) 1.dp else 0.8.dp, if (glassEnabled) crystal.glassRimColor else crystal.hairlineBorder),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 420.dp)
                    .heightIn(max = maxDialogHeight)
                    .graphicsLayer {
                        scaleX = animatedScale
                        scaleY = animatedScale
                        alpha = animatedAlpha
                        transformOrigin = TransformOrigin(0.92f, 0.92f)
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(safeAccent.copy(alpha = 0.16f))
                                .border(0.6.dp, safeAccent.copy(alpha = 0.38f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = safeAccent, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(subtitle, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = safeAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        headerAction?.invoke()
                        if (onMinimize != null) {
                            IconButton(
                                onClick = { handleAnimatedDismiss(onMinimize) },
                                modifier = Modifier.size(36.dp).testTag("ai_dialog_minimize_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Minimize AI Copilot",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { handleAnimatedDismiss(onDismiss) },
                            modifier = Modifier.size(36.dp).testTag("ai_dialog_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant, modifier = Modifier.size(19.dp))
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = content
                    )

                    if (footer != null) {
                        HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            content = footer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiFallbackNoticeBanner(
    notice: String,
    onOpenEngine: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val warnAccent = OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(warnAccent.copy(alpha = 0.14f))
            .border(0.55.dp, warnAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = warnAccent, modifier = Modifier.size(17.dp))
        Text(
            text = notice,
            fontSize = 11.sp,
            color = colors.onSurface,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "Fix",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = warnAccent,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(warnAccent.copy(alpha = 0.16f))
                .clickable(onClick = onOpenEngine)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

// In-editor Excel AI Copilot panel supporting Telugu, Tanglish & English formula generation + sheet analysis + direct action execution
@Composable
fun SheetAiCopilotDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    activeRange: String,
    onInsertFormula: (String) -> Unit,
    onExecuteAction: ((AiSheetAction) -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf<AiReply?>(null) }
    val activeConfig = remember { AiSettingsStore.load(context) }

    val quickChips = listOf("Analyze sheet", "Filter 3rd row", "Add 2 rows", "Sort desc", "AutoFit", "Unique values", "GST 18%", "Loan EMI")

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

    val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)

    CrystalModalShell(
        title = "Sheets AI Copilot",
        subtitle = "${activeConfig.activeTier.label} • $activeRange",
        accent = OfficeTokens.SheetGreen,
        headerAction = {
            Text(
                text = "Engine",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = sheetAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(sheetAccent.copy(alpha = 0.16f))
                    .clickable { onDismiss(); onOpenSettings() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        },
        onMinimize = onMinimize,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickChips.forEach { chip ->
                Text(
                    text = chip,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .crystalSurface(shape = CircleShape, accentTint = sheetAccent)
                        .clickable { runPrompt(chip) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Ask in English / Telugu / Tanglish") },
            placeholder = { Text("e.g., 3rd row lo filter pettu, add 3 rows, or total sales") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = crystal.cardBg,
                unfocusedContainerColor = crystal.cardBg,
                focusedBorderColor = sheetAccent,
                unfocusedBorderColor = crystal.hairlineBorder
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { runPrompt(prompt) },
            enabled = !busy && prompt.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OfficeTokens.SheetGreen,
                contentColor = Color.White,
                disabledContainerColor = sheetAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.18f),
                disabledContentColor = colors.onSurface.copy(alpha = 0.72f)
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
            else Text("Ask Copilot", fontWeight = FontWeight.Bold)
        }

        reply?.let { r ->
            r.errorNotice?.let { err ->
                AiFallbackNoticeBanner(notice = err) {
                    onDismiss()
                    onOpenSettings()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalAuraSurface(shape = RoundedCornerShape(16.dp), accent = OfficeTokens.SheetGreen, selected = true)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(r.sourceTierLabel.uppercase(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = OfficeTokens.SheetGreen, modifier = Modifier.weight(1f))
                    Text(
                        text = "Copy",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OfficeTokens.SheetGreen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(CircleShape)
                            .background(OfficeTokens.SheetGreen.copy(alpha = 0.14f))
                            .clickable {
                                clipboard.setText(AnnotatedString(r.suggestedFormula ?: r.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Text(r.text, fontSize = 12.5.sp, color = colors.onSurface)

                r.suggestedAction?.let { act ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OfficeTokens.SheetGreen.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, OfficeTokens.SheetGreen.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("ai_action_execute_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = OfficeTokens.SheetGreen, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ready to Execute", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.SheetGreen)
                                Text(act.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            }
                            Button(
                                onClick = {
                                    onExecuteAction?.invoke(act)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("ai_execute_action_btn")
                            ) {
                                Text("Execute ⚡", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                r.suggestedFormula?.let { f ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .crystalSurface(shape = RoundedCornerShape(10.dp), elevated = true)
                            .padding(10.dp)
                    ) {
                        Text(f, fontFamily = JetBrainsMonoFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                    Button(
                        onClick = {
                            onInsertFormula(f)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Insert Formula", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// In-editor Word AI Copilot panel (Summarize, Action Items, Fix Grammar, Q&A, Formal Letter, Bullet Points, Word-to-Slides)
@Composable
fun DocsAiCopilotDialog(
    documentText: String,
    onInsertText: (String) -> Unit,
    onReplaceBlock: ((String) -> Unit)? = null,
    onGenerateSlidesDeck: (() -> Unit)? = null,
    onExecuteDocAction: ((AiDocAction) -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf<AiReply?>(null) }
    val activeConfig = remember { AiSettingsStore.load(context) }

    val quickChips = listOf("Summarize", "Insert Table", "Page Break", "Action Items", "Fix Grammar", "Bullet Points", "Make Concise")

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

    val docAccentHeader = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, crystal.isDark)

    CrystalModalShell(
        title = "Writer AI Copilot",
        subtitle = activeConfig.activeTier.label,
        accent = OfficeTokens.DocBlue,
        headerAction = {
            Text(
                text = "Engine",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = docAccentHeader,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(docAccentHeader.copy(alpha = 0.16f))
                    .clickable { onDismiss(); onOpenSettings() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        },
        onMinimize = onMinimize,
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickChips.forEach { chip ->
                Text(
                    text = chip,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .crystalSurface(shape = CircleShape, accentTint = OfficeTokens.DocBlue)
                        .clickable { runPrompt(chip) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        if (onGenerateSlidesDeck != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .crystalAuraSurface(shape = RoundedCornerShape(14.dp), accent = OfficeTokens.SlideOrange)
                    .clickable { onDismiss(); onGenerateSlidesDeck() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Slideshow, contentDescription = null, tint = OfficeTokens.SlideOrange, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Convert Doc → Slides Auto-Deck", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
            }
        }
        val docAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, crystal.isDark)
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Ask about doc, rewrite, or draft...") },
            placeholder = { Text("e.g., summarize, insert 4x3 table, or page break") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = crystal.cardBg,
                unfocusedContainerColor = crystal.cardBg,
                focusedBorderColor = docAccent,
                unfocusedBorderColor = crystal.hairlineBorder
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { runPrompt(prompt) },
            enabled = !busy && prompt.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OfficeTokens.DocBlue,
                contentColor = Color.White,
                disabledContainerColor = docAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.18f),
                disabledContentColor = colors.onSurface.copy(alpha = 0.72f)
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
            else Text("Generate", fontWeight = FontWeight.Bold)
        }
        reply?.let { r ->
            r.errorNotice?.let { err ->
                AiFallbackNoticeBanner(notice = err) {
                    onDismiss()
                    onOpenSettings()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalAuraSurface(shape = RoundedCornerShape(16.dp), accent = docAccent, selected = true)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(r.sourceTierLabel.uppercase(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = docAccent, modifier = Modifier.weight(1f))
                    Text(
                        text = "Copy",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = docAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(CircleShape)
                            .background(docAccent.copy(alpha = 0.14f))
                            .clickable {
                                clipboard.setText(AnnotatedString(r.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Text(r.text, fontSize = 12.5.sp, color = colors.onSurface)

                r.suggestedDocAction?.let { docAct ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = docAccent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, docAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("ai_doc_action_execute_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = docAccent, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Ready to Execute", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = docAccent)
                                Text(docAct.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            }
                            Button(
                                onClick = {
                                    onExecuteDocAction?.invoke(docAct)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = docAccent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("ai_execute_doc_action_btn")
                            ) {
                                Text("Execute ⚡", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onReplaceBlock != null) {
                        OutlinedButton(
                            onClick = { onReplaceBlock(r.text); onDismiss() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Replace Block", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                    }
                    Button(
                        onClick = { onInsertText(r.text); onDismiss() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Insert Below", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }
    }
}

// In-editor PowerPoint Slides AI Copilot (Speaker Notes, Tighten Bullets, Create New Slide, Deck Review)
@Composable
fun SlidesAiCopilotDialog(
    deck: SlideDeck,
    activeSlideIndex: Int,
    onInsertSlide: (SlidePage) -> Unit,
    onSaveSpeakerNotes: (String) -> Unit,
    onAddTextToSlide: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf<AiReply?>(null) }
    val activeConfig = remember { AiSettingsStore.load(context) }
    val slideAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SlideOrange, crystal.isDark)

    val quickChips = listOf("Speaker Notes", "Tighten Bullets", "Review Deck", "Create Slide: Q4 Growth")

    fun runPrompt(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        prompt = q
        busy = true
        scope.launch {
            reply = AiCopilotEngine.askSlidesCopilot(context, q, deck, activeSlideIndex)
            busy = false
        }
    }

    CrystalModalShell(
        title = "Slides AI Copilot",
        subtitle = "${activeConfig.activeTier.label} • Slide ${activeSlideIndex + 1}/${deck.slides.size}",
        accent = OfficeTokens.SlideOrange,
        headerAction = {
            Text(
                text = "Engine",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = slideAccent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(slideAccent.copy(alpha = 0.14f))
                    .clickable { onDismiss(); onOpenSettings() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        },
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickChips.forEach { chip ->
                Text(
                    text = chip,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .crystalSurface(shape = CircleShape, accentTint = OfficeTokens.SlideOrange)
                        .clickable { runPrompt(chip) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("Create a slide, speaker notes, or polish...") },
            placeholder = { Text("e.g., Create slide on Product Launch") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = crystal.cardBg,
                unfocusedContainerColor = crystal.cardBg,
                focusedBorderColor = slideAccent,
                unfocusedBorderColor = crystal.hairlineBorder
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { runPrompt(prompt) },
            enabled = !busy && prompt.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OfficeTokens.SlideOrange,
                contentColor = Color.White,
                disabledContainerColor = slideAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.18f),
                disabledContentColor = colors.onSurface.copy(alpha = 0.72f)
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
            else Text("Generate", fontWeight = FontWeight.Bold)
        }
        reply?.let { r ->
            r.errorNotice?.let { err ->
                AiFallbackNoticeBanner(notice = err) {
                    onDismiss()
                    onOpenSettings()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalAuraSurface(shape = RoundedCornerShape(16.dp), accent = slideAccent, selected = true)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(r.sourceTierLabel.uppercase(), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, color = slideAccent, modifier = Modifier.weight(1f))
                    Text(
                        text = "Copy",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = slideAccent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(CircleShape)
                            .background(slideAccent.copy(alpha = 0.14f))
                            .clickable {
                                clipboard.setText(AnnotatedString(r.text))
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Text(r.text, fontSize = 12.5.sp, color = colors.onSurface)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (r.suggestedSlide != null) {
                        Button(
                            onClick = { onInsertSlide(r.suggestedSlide); onDismiss() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SlideOrange, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Add New Slide", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    } else if (r.suggestedNotes != null) {
                        Button(
                            onClick = { onSaveSpeakerNotes(r.suggestedNotes); onDismiss() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SlideOrange, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Save Notes", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                    OutlinedButton(
                        onClick = { onAddTextToSlide(r.text); onDismiss() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Add Text Box", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
            }
        }
    }
}

// Reusable interactive 3-tier AI Engine selector (shared between ToolsScreen's inline AI tab & in-editor modal)
@Composable
fun AiEngineInteractivePanel(
    onConfigChanged: ((AiConfig) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var config by remember { mutableStateOf(AiSettingsStore.load(context)) }
    var selectedSection by remember {
        mutableIntStateOf(
            when (config.activeTier) {
                AiTier.ZERO_RAM -> 0
                AiTier.CUSTOM_API -> 2
                else -> 1
            }
        )
    }
    val transferStatuses by AiModelTransferManager.statuses.collectAsStateWithLifecycle()
    var pendingUploadSpec by remember { mutableStateOf<LocalModelSpec?>(null) }
    var testingApi by remember { mutableStateOf(false) }
    var apiTestMessage by remember { mutableStateOf<String?>(null) }
    var showApiKeyPlain by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AiModelTransferManager.syncFromDisk(context)
    }

    // SAF launcher allowing offline model upload (.onnx / .gguf) directly from device storage
    val localUploadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val spec = pendingUploadSpec
        pendingUploadSpec = null
        if (uri != null && spec != null) {
            AiModelTransferManager.importLocalModel(context, spec, uri) { ok, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                if (ok) {
                    config = config.copy(activeTier = spec.tier)
                    onConfigChanged?.invoke(config)
                }
            }
        }
    }

    fun persist(next: AiConfig) {
        config = next
        AiSettingsStore.save(context, next)
        onConfigChanged?.invoke(next)
    }

    val latestConfig by rememberUpdatedState(config)
    DisposableEffect(Unit) {
        onDispose {
            AiSettingsStore.save(context, latestConfig)
        }
    }

    val sheetAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SheetGreen, crystal.isDark)
    val docAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DocBlue, crystal.isDark)
    val slideAccent = OfficeTokens.adaptiveAccent(OfficeTokens.SlideOrange, crystal.isDark)
    val dangerAccent = OfficeTokens.adaptiveAccent(OfficeTokens.DangerRed, crystal.isDark)

    val tierTabs = listOf("Zero-RAM", "Local", "Private API")
    val tierIcons = listOf(Icons.Default.Bolt, Icons.Default.Memory, Icons.Default.AutoAwesome)
    val tierColors = listOf(OfficeTokens.SheetGreen, OfficeTokens.DocBlue, OfficeTokens.SlideOrange)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Primary Execution Mode selector: Offline Only (Priority) vs Smart Hybrid vs Cloud First
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .crystalSurface(shape = RoundedCornerShape(16.dp), accentTint = OfficeTokens.DocBlue)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Execution Strategy", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text(config.executionMode.hint, fontSize = 10.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = config.executionMode.badge,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OfficeTokens.DocBlue,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OfficeTokens.DocBlue.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiExecutionMode.entries.forEach { mode ->
                    val isSelected = config.executionMode == mode
                    val modeColor = when (mode) {
                        AiExecutionMode.OFFLINE_FIRST -> OfficeTokens.SheetGreen
                        AiExecutionMode.HYBRID_AUTO -> OfficeTokens.DocBlue
                        AiExecutionMode.CLOUD_FIRST -> OfficeTokens.SlideOrange
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) modeColor.copy(alpha = 0.16f) else colors.surfaceContainerHighest.copy(alpha = 0.35f))
                            .border(
                                width = if (isSelected) 1.2.dp else 0.5.dp,
                                color = if (isSelected) modeColor else colors.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { persist(config.copy(executionMode = mode)) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = mode.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) modeColor else colors.onSurface,
                                maxLines = 1
                            )
                            if (mode == AiExecutionMode.OFFLINE_FIRST) {
                                Text("★ 1st Priority", fontSize = 8.5.sp, color = OfficeTokens.SheetGreen, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Precision & Response Style configuration (applies across Zero-RAM, Local & Private API)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .crystalSurface(shape = RoundedCornerShape(16.dp), accentTint = OfficeTokens.AccentViolet)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Response Precision & Style", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text(config.responseStyle.hint, fontSize = 10.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Switch(
                    checked = config.preciseFormulaMode,
                    onCheckedChange = { persist(config.copy(preciseFormulaMode = it)) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiResponseStyle.entries.forEach { st ->
                    val picked = config.responseStyle == st
                    val styleAccent = OfficeTokens.adaptiveAccent(OfficeTokens.AccentViolet, crystal.isDark)
                    Text(
                        text = st.label,
                        fontSize = 11.sp,
                        fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                        color = if (picked) styleAccent else colors.onSurfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springPressScale()
                            .clip(CircleShape)
                            .background(if (picked) styleAccent.copy(alpha = 0.16f) else Color.Transparent)
                            .border(0.6.dp, if (picked) styleAccent else crystal.hairlineBorder, CircleShape)
                            .clickable { persist(config.copy(responseStyle = st)) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Modern segmented 3-tier pill bar with crisp icons matching AI Studio style
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (crystal.isDark) Color.White.copy(alpha = 0.06f)
                    else Color(0xFF0F172A).copy(alpha = 0.05f)
                )
                .border(0.55.dp, crystal.hairlineBorder, RoundedCornerShape(14.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tierTabs.forEachIndexed { idx, label ->
                val active = selectedSection == idx
                val tint = tierColors[idx]
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .springPressScale()
                        .then(
                            if (active) {
                                if (crystal.glossyPolymorphic) {
                                    Modifier.glossyPill(
                                        shape = RoundedCornerShape(11.dp),
                                        colors = listOf(tint, tint.copy(alpha = 0.80f)),
                                        borderColor = Color.White.copy(alpha = 0.35f),
                                        borderWidth = 0.6.dp
                                    )
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(tint)
                                }
                            } else {
                                Modifier.clip(RoundedCornerShape(11.dp))
                            }
                        )
                        .clickable { selectedSection = idx }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("ai_tier_tab_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tierIcons[idx],
                        contentDescription = null,
                        tint = if (active) Color.White else colors.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedContent(
            targetState = selectedSection,
            transitionSpec = {
                val forward = targetState > initialState
                MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
            },
            label = "ai_tier_section"
        ) { section ->
            when (section) {
                0 -> {
                    val active = config.activeTier == AiTier.ZERO_RAM
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .crystalAuraSurface(shape = RoundedCornerShape(20.dp), accent = sheetAccent, selected = active)
                            .clickable { persist(config.copy(activeTier = AiTier.ZERO_RAM)) }
                            .padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(sheetAccent.copy(alpha = 0.20f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Bolt, contentDescription = null, tint = sheetAccent, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(AiTier.ZERO_RAM.label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = colors.onSurface)
                                Text(AiTier.ZERO_RAM.badge, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = sheetAccent)
                            }
                            if (active) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = sheetAccent, modifier = Modifier.size(22.dp))
                            }
                        }
                        Text(AiTier.ZERO_RAM.description, fontSize = 12.sp, color = colors.onSurfaceVariant, lineHeight = 17.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("0 MB RAM", "Offline", "Telugu • EN").forEach { tag ->
                                Text(
                                    text = tag,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = sheetAccent,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(sheetAccent.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (!active) {
                            Button(
                                onClick = { persist(config.copy(activeTier = AiTier.ZERO_RAM)) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Activate Zero-RAM AI", fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AiSettingsStore.LOCAL_MODELS.forEach { spec ->
                            val transfer = transferStatuses[spec.tier] ?: ModelTransferStatus()
                            val isDownloaded = transfer.state == ModelDownloadState.READY ||
                                AiSettingsStore.isModelDownloaded(context, spec)
                            val sizeText = AiSettingsStore.downloadedSizeMb(context, spec)
                            val isActive = config.activeTier == spec.tier
                            val isDownloading = transfer.state == ModelDownloadState.DOWNLOADING
                            val isPaused = transfer.state == ModelDownloadState.PAUSED
                            val isVerifying = transfer.state == ModelDownloadState.VERIFYING

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .crystalAuraSurface(shape = RoundedCornerShape(14.dp), accent = docAccent, selected = isActive)
                                    .padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(docAccent.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Memory, contentDescription = null, tint = docAccent, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(spec.displayName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.onSurface)
                                        Text(
                                            text = when {
                                                isDownloaded -> "Ready Offline • $sizeText"
                                                isDownloading -> "Downloading • ${spec.approxSizeLabel}"
                                                isPaused -> "Paused • Resumable"
                                                isVerifying -> "Verifying Model..."
                                                else -> "Online or Local Upload • ${spec.approxSizeLabel}"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDownloaded) sheetAccent else docAccent
                                        )
                                    }
                                    if (isActive && isDownloaded) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = docAccent, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Text(spec.instructions, fontSize = 11.5.sp, color = colors.onSurfaceVariant, lineHeight = 16.sp)

                                // Pre-download model capabilities & notes card so users know exact model strengths first
                                if (spec.noteSummary.isNotBlank() || spec.capabilityNotes.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(docAccent.copy(alpha = if (crystal.isDark) 0.14f else 0.08f))
                                            .border(0.5.dp, docAccent.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (spec.noteSummary.isNotBlank()) {
                                            Text(
                                                text = spec.noteSummary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.onSurface,
                                                lineHeight = 15.sp
                                            )
                                        }
                                        spec.capabilityNotes.forEach { cap ->
                                            Text(
                                                text = "• $cap",
                                                fontSize = 10.5.sp,
                                                color = colors.onSurfaceVariant,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }

                                // Live progress indicator for active, paused, or verifying transfers
                                if (isDownloading || isPaused || isVerifying) {
                                    if (transfer.progressPercent >= 0) {
                                        LinearProgressIndicator(
                                            progress = { (transfer.progressPercent / 100f).coerceIn(0f, 1f) },
                                            color = if (isPaused) OfficeTokens.FolderAmber else docAccent,
                                            modifier = Modifier.fillMaxWidth().clip(CircleShape)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = if (isPaused) OfficeTokens.FolderAmber else docAccent,
                                            modifier = Modifier.fillMaxWidth().clip(CircleShape)
                                        )
                                    }
                                    transfer.message?.let { msg ->
                                        Text(
                                            text = msg,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isPaused) OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark) else docAccent
                                        )
                                    }
                                } else if (!transfer.message.isNullOrBlank()) {
                                    Text(
                                        text = transfer.message,
                                        fontSize = 10.5.sp,
                                        color = if (transfer.state == ModelDownloadState.FAILED) dangerAccent else sheetAccent
                                    )
                                }

                                // Transfer controls: Online Download / Pause / Continue / Cancel / Local Upload
                                when {
                                    isDownloaded -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = { persist(config.copy(activeTier = spec.tier)) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text(if (isActive) "Active" else "Use Model", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                            IconButton(
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                modifier = Modifier.testTag("ai_replace_local_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = "Replace from local storage", tint = docAccent)
                                            }
                                            IconButton(
                                                onClick = {
                                                    AiModelTransferManager.deleteModel(context, spec)
                                                    if (config.activeTier == spec.tier) {
                                                        persist(config.copy(activeTier = AiTier.ZERO_RAM))
                                                    }
                                                },
                                                modifier = Modifier.testTag("ai_delete_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete model", tint = dangerAccent)
                                            }
                                        }
                                    }
                                    isDownloading -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.pauseDownload(spec) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_pause_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Pause", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.cancelDownload(context, spec) },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerAccent),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_cancel_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    isPaused -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                onClick = {
                                                    AiModelTransferManager.startOrResumeDownload(context, spec) { tier ->
                                                        persist(config.copy(activeTier = tier))
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DocBlue, contentColor = Color.White),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_continue_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Continue", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.cancelDownload(context, spec) },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerAccent),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("ai_cancel_paused_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            IconButton(
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                modifier = Modifier.testTag("ai_upload_paused_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = "Upload local model", tint = docAccent)
                                            }
                                        }
                                    }
                                    else -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                enabled = !isVerifying,
                                                onClick = {
                                                    AiModelTransferManager.startOrResumeDownload(context, spec) { tier ->
                                                        persist(config.copy(activeTier = tier))
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DocBlue, contentColor = Color.White),
                                                modifier = Modifier.weight(1.35f).heightIn(min = 48.dp).testTag("ai_online_dl_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Online (${spec.approxSizeLabel})", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                enabled = !isVerifying,
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_local_upload_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Local File", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val apiSelected = config.activeTier == AiTier.CUSTOM_API
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .crystalAuraSurface(shape = RoundedCornerShape(13.dp), accent = slideAccent, selected = apiSelected)
                            .padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CustomApiPreset.entries.forEach { preset ->
                                val picked = config.preset == preset
                                Text(
                                    text = preset.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                    color = if (picked) slideAccent else colors.onSurface,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(if (picked) slideAccent.copy(alpha = 0.20f) else crystal.cardBg)
                                        .border(0.55.dp, if (picked) slideAccent else crystal.hairlineBorder, CircleShape)
                                        .clickable {
                                            persist(
                                                config.copy(
                                                    preset = preset,
                                                    apiBaseUrl = preset.baseUrl,
                                                    modelId = preset.defaultModel
                                                )
                                            )
                                            apiTestMessage = null
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Text(config.preset.setupHint, fontSize = 11.sp, color = colors.onSurfaceVariant)
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = crystal.cardBg,
                            unfocusedContainerColor = crystal.cardBg,
                            focusedBorderColor = slideAccent,
                            unfocusedBorderColor = crystal.hairlineBorder
                        )
                        OutlinedTextField(
                            value = config.apiBaseUrl,
                            onValueChange = { persist(config.copy(apiBaseUrl = it)) },
                            label = { Text("Base URL") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = config.modelId,
                            onValueChange = { persist(config.copy(modelId = it)) },
                            label = { Text("Model ID") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (config.preset != CustomApiPreset.OLLAMA) {
                            OutlinedTextField(
                                value = config.apiKey,
                                onValueChange = { persist(config.copy(apiKey = it)) },
                                label = { Text("Your Private API Key") },
                                visualTransformation = if (showApiKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKeyPlain = !showApiKeyPlain }) {
                                        Icon(
                                            if (showApiKeyPlain) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showApiKeyPlain) "Hide key" else "Show key"
                                        )
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = !testingApi,
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    persist(config)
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
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(if (testingApi) "Testing..." else "Test API", fontSize = 12.sp) }
                            Button(
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SlideOrange, contentColor = Color.White),
                                onClick = {
                                    persist(config.copy(activeTier = AiTier.CUSTOM_API))
                                    Toast.makeText(context, "Custom AI activated", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(if (apiSelected) "Active" else "Activate", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                        apiTestMessage?.let {
                            Text(
                                it,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (it.startsWith("Connected")) sheetAccent else dangerAccent
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Offline AI Runtime, Live RAM/CPU Monitor, and Cache/Model Storage Manager
        AiOfflineSettingsPanel(
            config = config,
            onConfigChange = { persist(it) }
        )
    }
}

// Compact in-editor modal wrapping the shared interactive 3-tier AI Engine panel
@Composable
fun AiEngineSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var latestConfig by remember { mutableStateOf(AiSettingsStore.load(context)) }
    CrystalModalShell(
        title = "AI Engine Studio",
        subtitle = "Active: ${latestConfig.activeTier.label}",
        accent = OfficeTokens.AccentViolet,
        onDismiss = {
            AiSettingsStore.save(context, latestConfig)
            onDismiss()
        },
        footer = {
            Button(
                onClick = {
                    AiSettingsStore.save(context, latestConfig)
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp)
            ) { Text("Done", fontWeight = FontWeight.Bold) }
        }
    ) {
        AiEngineInteractivePanel(onConfigChanged = { latestConfig = it })
    }
}
