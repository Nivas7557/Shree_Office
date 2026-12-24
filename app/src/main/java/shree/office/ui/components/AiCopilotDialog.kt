package shree.office.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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

// Floating AI Copilot bubble rendered inside active document workspaces cleanly above the bottom status bar.
// Features gentle spring/hover bubble motion when Floating Bubble Motion is enabled + user-tuned transparency.
@Composable
fun WsAiFloatingFab(
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val crystal = LocalCrystalTheme.current
    val springEnabled = LocalSpringMotionEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val bubbleAlpha = (overlaySurfaceAlpha(transparencyPct) + 0.14f).coerceIn(0.28f, 0.96f)
    val secondaryStop = crystal.palette.swatchStops.lastOrNull() ?: accent

    val floatOffsetY = if (springEnabled) {
        val hoverTransition = rememberInfiniteTransition(label = "ai_bubble_float")
        val bob by hoverTransition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ai_bubble_bob_y"
        )
        bob
    } else 0f

    val pulseScale = if (springEnabled) {
        val pulseTransition = rememberInfiniteTransition(label = "ai_bubble_pulse")
        val scale by pulseTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ai_bubble_scale"
        )
        scale
    } else 1f

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = if (springEnabled) 7.dp else 4.dp,
        border = BorderStroke(0.65.dp, Color.White.copy(alpha = if (crystal.isDark) 0.34f else 0.62f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                translationY = floatOffsetY.dp.toPx()
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .springPressScale(pressedScale = 0.93f)
            .glossyPill(
                shape = CircleShape,
                colors = listOf(accent.copy(alpha = bubbleAlpha), secondaryStop.copy(alpha = bubbleAlpha)),
                borderColor = Color.White.copy(alpha = if (crystal.isDark) 0.34f else 0.62f),
                borderWidth = 0.65.dp
            )
            .testTag("officesuite_ai_fab")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                style = LocalTextStyle.current.copy(
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = Color.Black.copy(alpha = 0.45f),
                        offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                        blurRadius = 3f
                    )
                ),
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
    val springEnabled = LocalSpringMotionEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val highContrastText = LocalHighContrastOverlayText.current
    val surfaceAlpha = overlaySurfaceAlpha(transparencyPct)
    val effectiveAlpha = if (glassEnabled) surfaceAlpha else (surfaceAlpha + 0.14f).coerceAtMost(0.98f)
    val textShadow = overlayTextShadow(crystal.isDark, transparencyPct, highContrastText)
    val primaryInk = overlayInkColor(colors.onSurface, crystal.isDark, transparencyPct, highContrastText, isSecondary = false)
    val secondaryInk = overlayInkColor(colors.onSurfaceVariant, crystal.isDark, transparencyPct, highContrastText, isSecondary = true)

    val modalShape = RoundedCornerShape(20.dp)
    val modalBg = crystal.glassPopoverBg.copy(alpha = effectiveAlpha)
    val safeAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    val scope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }

    val animatedScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0.08f else 1f,
        animationSpec = if (springEnabled) {
            androidx.compose.animation.core.spring(
                dampingRatio = 0.78f,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
            )
        } else {
            tween(0)
        },
        label = "ai_bubble_scale"
    )
    val animatedAlpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isClosing) 0f else 1f,
        animationSpec = tween(if (springEnabled) 170 else 0),
        label = "ai_bubble_alpha"
    )

    fun handleAnimatedDismiss(action: () -> Unit) {
        if (!springEnabled) {
            action()
            return
        }
        if (!isClosing) {
            isClosing = true
            scope.launch {
                kotlinx.coroutines.delay(165)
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
                .background(crystal.scrimColor((if (crystal.isDark) 0.30f else 0.14f) * surfaceAlpha * animatedAlpha)),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.78f
            Surface(
                shape = modalShape,
                color = modalBg,
                shadowElevation = (16f * (0.4f + 0.6f * surfaceAlpha)).dp,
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
                                .background(safeAccent.copy(alpha = 0.22f))
                                .border(0.6.dp, safeAccent.copy(alpha = 0.42f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = safeAccent, modifier = Modifier.size(19.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = primaryInk,
                                style = LocalTextStyle.current.copy(shadow = textShadow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = safeAccent,
                                style = LocalTextStyle.current.copy(shadow = textShadow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        headerAction?.invoke()
                        if (onMinimize != null) {
                            IconButton(
                                onClick = { handleAnimatedDismiss(onMinimize) },
                                modifier = Modifier.testTag("ai_dialog_minimize_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Minimize AI Copilot",
                                    tint = secondaryInk,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { handleAnimatedDismiss(onDismiss) },
                            modifier = Modifier.testTag("ai_dialog_close_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = secondaryInk, modifier = Modifier.size(19.dp))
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
internal fun AiFallbackNoticeBanner(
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

private fun formatAiModeSummary(config: AiConfig): String {
    val hasCustomRemote = AiCopilotEngine.hasConfiguredRemote(config)
    return when (config.executionMode) {
        AiExecutionMode.OFFLINE_FIRST -> {
            val localTier = if (config.activeTier == AiTier.GEMINI_CLOUD || config.activeTier == AiTier.CUSTOM_API) {
                AiTier.ZERO_RAM.label
            } else {
                config.activeTier.label
            }
            "Offline Only • $localTier"
        }
        AiExecutionMode.HYBRID_AUTO -> {
            if (config.activeTier == AiTier.CUSTOM_API && hasCustomRemote) {
                "Smart Hybrid • Local + ${config.preset.displayName}"
            } else {
                "Smart Hybrid • Local + Built-in Gemini"
            }
        }
        AiExecutionMode.CLOUD_FIRST -> {
            if (config.activeTier == AiTier.GEMINI_CLOUD) {
                "Cloud First • Built-in Gemini"
            } else if (hasCustomRemote) {
                "Cloud First • ${config.preset.displayName}"
            } else {
                "Cloud First • Built-in Gemini"
            }
        }
    }
}

// In-editor Excel AI Copilot panel supporting multi-turn Telugu, Tanglish & English chat + formula generation + sheet actions
@Composable
fun SheetAiCopilotDialog(
    sheet: Worksheet,
    evaluated: Map<String, EvalValue>,
    activeRange: String,
    onInsertFormula: (String) -> Unit,
    onExecuteAction: ((AiSheetAction) -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    chatMessages: MutableList<AiChatMessage>? = null,
    chatRepository: AiChatRepository = LocalCopilotChatRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fallbackMessages = remember { mutableStateListOf<AiChatMessage>() }
    val messages = chatMessages ?: fallbackMessages
    var busy by remember { mutableStateOf(false) }
    val activeConfig = AiSettingsStore.load(context)
    val quickChips = listOf("Analyze sheet", "Filter 3rd row", "Add 2 rows", "Sort desc", "AutoFit", "Unique values", "GST 18%", "Loan EMI")

    fun sendTurn(text: String) {
        val q = text.trim()
        if (q.isEmpty() || busy) return
        val historySnapshot = messages.toList()
        messages.add(AiChatMessage(role = AiChatRole.USER, text = q))
        busy = true
        scope.launch {
            var streamingMsgId: String? = null
            val reply = chatRepository.sendSheetTurn(
                context = context,
                prompt = q,
                history = historySnapshot,
                sheet = sheet,
                evaluated = evaluated,
                activeRange = activeRange,
                onStreamDelta = { accumulated ->
                    val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
                    if (existingIdx >= 0) {
                        messages[existingIdx] = messages[existingIdx].copy(text = accumulated)
                    } else {
                        val draftMsg = AiChatMessage(
                            role = AiChatRole.ASSISTANT,
                            text = accumulated,
                            sourceLabel = "✨ Gemini Cloud • Streaming",
                            isStreaming = true
                        )
                        streamingMsgId = draftMsg.id
                        messages.add(draftMsg)
                    }
                }
            )
            val finalMsg = AiChatMessage(
                id = streamingMsgId ?: java.util.UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = reply.text,
                sourceLabel = reply.sourceTierLabel,
                suggestedFormula = reply.suggestedFormula,
                suggestedSheetAction = reply.suggestedAction,
                errorNotice = reply.errorNotice,
                isStreaming = false
            )
            val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
            if (existingIdx >= 0) messages[existingIdx] = finalMsg else messages.add(finalMsg)
            busy = false
        }
    }

    AiChatConversationPanel(
        title = "Sheets AI Copilot",
        subtitle = "${activeConfig.activeTier.label} • $activeRange",
        accent = OfficeTokens.SheetGreen,
        activeModeSummary = formatAiModeSummary(activeConfig),
        messages = messages,
        quickChips = quickChips,
        placeholder = "Ask formula, chart insight, or follow-up…",
        isBusy = busy,
        onSendPrompt = ::sendTurn,
        onClearChat = { messages.clear() },
        onOpenSettings = onOpenSettings,
        onMinimize = onMinimize,
        onDismiss = onDismiss,
        onInsertFormula = onInsertFormula,
        onExecuteSheetAction = onExecuteAction
    )
}

// In-editor Word AI Copilot multi-turn chat panel (Summarize, Action Items, Fix Grammar, Q&A, Rewrite, Word-to-Slides)
@Composable
fun DocsAiCopilotDialog(
    documentText: String,
    onInsertText: (String) -> Unit,
    onReplaceBlock: ((String) -> Unit)? = null,
    onGenerateSlidesDeck: (() -> Unit)? = null,
    onExecuteDocAction: ((AiDocAction) -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    chatMessages: MutableList<AiChatMessage>? = null,
    chatRepository: AiChatRepository = LocalCopilotChatRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fallbackMessages = remember { mutableStateListOf<AiChatMessage>() }
    val messages = chatMessages ?: fallbackMessages
    var busy by remember { mutableStateOf(false) }
    val activeConfig = AiSettingsStore.load(context)
    val quickChips = listOf("Summarize", "Action Items", "Bullet Points", "Fix Grammar", "Insert Table", "Page Break", "Make Concise")

    fun sendTurn(text: String) {
        val q = text.trim()
        if (q.isEmpty() || busy) return
        val historySnapshot = messages.toList()
        messages.add(AiChatMessage(role = AiChatRole.USER, text = q))
        busy = true
        scope.launch {
            var streamingMsgId: String? = null
            val reply = chatRepository.sendDocsTurn(
                context = context,
                prompt = q,
                history = historySnapshot,
                documentText = documentText,
                onStreamDelta = { accumulated ->
                    val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
                    if (existingIdx >= 0) {
                        messages[existingIdx] = messages[existingIdx].copy(text = accumulated)
                    } else {
                        val draftMsg = AiChatMessage(
                            role = AiChatRole.ASSISTANT,
                            text = accumulated,
                            sourceLabel = "✨ Gemini Cloud • Streaming",
                            isStreaming = true
                        )
                        streamingMsgId = draftMsg.id
                        messages.add(draftMsg)
                    }
                }
            )
            val finalMsg = AiChatMessage(
                id = streamingMsgId ?: java.util.UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = reply.text,
                sourceLabel = reply.sourceTierLabel,
                suggestedDocAction = reply.suggestedDocAction,
                errorNotice = reply.errorNotice,
                isStreaming = false
            )
            val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
            if (existingIdx >= 0) messages[existingIdx] = finalMsg else messages.add(finalMsg)
            busy = false
        }
    }

    AiChatConversationPanel(
        title = "Writer AI Copilot",
        subtitle = activeConfig.activeTier.label,
        accent = OfficeTokens.DocBlue,
        activeModeSummary = formatAiModeSummary(activeConfig),
        messages = messages,
        quickChips = quickChips,
        placeholder = "Summarize doc, rewrite, or ask follow-up…",
        isBusy = busy,
        onSendPrompt = ::sendTurn,
        onClearChat = { messages.clear() },
        onOpenSettings = onOpenSettings,
        onMinimize = onMinimize,
        onDismiss = onDismiss,
        onExecuteDocAction = onExecuteDocAction,
        onInsertDocText = onInsertText,
        onReplaceDocBlock = onReplaceBlock,
        onGenerateSlidesDeck = onGenerateSlidesDeck
    )
}

// In-editor PowerPoint Slides AI Copilot multi-turn chat panel (Speaker Notes, Tighten Bullets, Create Slide, Deck Review)
@Composable
fun SlidesAiCopilotDialog(
    deck: SlideDeck,
    activeSlideIndex: Int,
    onInsertSlide: (SlidePage) -> Unit,
    onSaveSpeakerNotes: (String) -> Unit,
    onAddTextToSlide: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    chatMessages: MutableList<AiChatMessage>? = null,
    chatRepository: AiChatRepository = LocalCopilotChatRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fallbackMessages = remember { mutableStateListOf<AiChatMessage>() }
    val messages = chatMessages ?: fallbackMessages
    var busy by remember { mutableStateOf(false) }
    val activeConfig = AiSettingsStore.load(context)
    val quickChips = listOf("Speaker Notes", "Tighten Bullets", "Review Deck", "Create Slide: Q4 Growth")

    fun sendTurn(text: String) {
        val q = text.trim()
        if (q.isEmpty() || busy) return
        val historySnapshot = messages.toList()
        messages.add(AiChatMessage(role = AiChatRole.USER, text = q))
        busy = true
        scope.launch {
            var streamingMsgId: String? = null
            val reply = chatRepository.sendSlidesTurn(
                context = context,
                prompt = q,
                history = historySnapshot,
                deck = deck,
                activeSlideIndex = activeSlideIndex,
                onStreamDelta = { accumulated ->
                    val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
                    if (existingIdx >= 0) {
                        messages[existingIdx] = messages[existingIdx].copy(text = accumulated)
                    } else {
                        val draftMsg = AiChatMessage(
                            role = AiChatRole.ASSISTANT,
                            text = accumulated,
                            sourceLabel = "✨ Gemini Cloud • Streaming",
                            isStreaming = true
                        )
                        streamingMsgId = draftMsg.id
                        messages.add(draftMsg)
                    }
                }
            )
            val finalMsg = AiChatMessage(
                id = streamingMsgId ?: java.util.UUID.randomUUID().toString(),
                role = AiChatRole.ASSISTANT,
                text = reply.text,
                sourceLabel = reply.sourceTierLabel,
                suggestedSlide = reply.suggestedSlide,
                suggestedNotes = reply.suggestedNotes,
                errorNotice = reply.errorNotice,
                isStreaming = false
            )
            val existingIdx = streamingMsgId?.let { id -> messages.indexOfFirst { it.id == id } } ?: -1
            if (existingIdx >= 0) messages[existingIdx] = finalMsg else messages.add(finalMsg)
            busy = false
        }
    }

    AiChatConversationPanel(
        title = "Slides AI Copilot",
        subtitle = "${activeConfig.activeTier.label} • Slide ${activeSlideIndex + 1}/${deck.slides.size}",
        accent = OfficeTokens.SlideOrange,
        activeModeSummary = formatAiModeSummary(activeConfig),
        messages = messages,
        quickChips = quickChips,
        placeholder = "Draft slide, notes, or tighten bullets…",
        isBusy = busy,
        onSendPrompt = ::sendTurn,
        onClearChat = { messages.clear() },
        onOpenSettings = onOpenSettings,
        onDismiss = onDismiss,
        onInsertSlide = onInsertSlide,
        onSaveSpeakerNotes = onSaveSpeakerNotes,
        onAddTextToSlide = onAddTextToSlide
    )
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
    var selectedSection by rememberSaveable {
        mutableIntStateOf(
            when (config.activeTier) {
                AiTier.ZERO_RAM -> 0
                AiTier.GEMINI_CLOUD -> 2
                AiTier.CUSTOM_API -> 3
                else -> 1
            }
        )
    }
    var expandedNotesTierName by rememberSaveable { mutableStateOf<String?>(null) }
    val transferStatuses by AiModelTransferManager.statuses.collectAsStateWithLifecycle()
    var pendingUploadSpec by remember { mutableStateOf<LocalModelSpec?>(null) }
    var testingApi by remember { mutableStateOf(false) }
    var apiTestMessage by remember { mutableStateOf<String?>(null) }
    var showApiKeyPlain by remember { mutableStateOf(false) }
    var modelDropdownExpanded by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var liveModelsByPreset by remember { mutableStateOf<Map<CustomApiPreset, List<String>>>(emptyMap()) }
    var modelFetchNotice by remember { mutableStateOf<String?>(null) }
    var activeToast by remember { mutableStateOf<Toast?>(null) }

    // Cancel any active toast notification when the settings dialog leaves composition.
    DisposableEffect(Unit) {
        onDispose {
            activeToast?.cancel()
            activeToast = null
        }
    }

    // Shows a short feedback toast while cancelling any superseded toast instance.
    fun showNotice(msg: String) {
        activeToast?.cancel()
        activeToast = Toast.makeText(context, msg, Toast.LENGTH_SHORT).also { it.show() }
    }

    // Fetches working models live from the user's selected API endpoint and caches per preset
    fun refreshWorkingModels(targetConfig: AiConfig, openDropdownAfter: Boolean = false) {
        if (fetchingModels) return
        if (targetConfig.apiKey.isBlank() && targetConfig.preset != CustomApiPreset.OLLAMA) {
            modelFetchNotice = "Showing built-in working models (enter API key to fetch live)"
            if (openDropdownAfter) modelDropdownExpanded = true
            return
        }
        fetchingModels = true
        modelFetchNotice = null
        scope.launch {
            val res = AiCopilotEngine.fetchAvailableModels(targetConfig)
            fetchingModels = false
            res.fold(
                onSuccess = { list ->
                    liveModelsByPreset = liveModelsByPreset + (targetConfig.preset to list)
                    modelFetchNotice = "${list.size} live working models loaded"
                    if (openDropdownAfter) modelDropdownExpanded = true
                },
                onFailure = { err ->
                    modelFetchNotice = "Using built-in list (${err.message ?: "offline"})"
                    if (openDropdownAfter) modelDropdownExpanded = true
                }
            )
        }
    }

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
                showNotice(msg)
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

    val tierTabs = listOf("Zero-RAM", "Local", "Gemini", "API")
    val tierIcons = listOf(Icons.Default.Bolt, Icons.Default.Memory, Icons.Default.AutoAwesome, Icons.Default.Key)
    val tierColors = listOf(OfficeTokens.SheetGreen, OfficeTokens.DocBlue, OfficeTokens.AccentViolet, OfficeTokens.SlideOrange)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Compact 1-row Execution Strategy segmented pill (Offline Priority | Smart Hybrid | Cloud)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("STRATEGY", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, color = colors.onSurfaceVariant)
            Text(config.executionMode.badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OfficeTokens.DocBlue)
        }
        val segBg = if (crystal.isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF0F172A).copy(alpha = 0.045f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(segBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (isSelected) {
                                if (crystal.isDark) modeColor.copy(alpha = 0.22f) else Color.White
                            } else Color.Transparent
                        )
                        .clickable { persist(config.copy(executionMode = mode)) }
                        .padding(vertical = 7.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) modeColor else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        // Compact single-row Response Precision & Style chips
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Precise Formula & Style", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text(config.responseStyle.hint, fontSize = 10.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        // Sleek flat segmented 3-tier pill bar matching Home & Settings chrome
        val flatBandBg = if (crystal.isDark) Color.White.copy(alpha = 0.045f) else Color.White.copy(alpha = 0.72f)
        val tierBarBg = if (crystal.isDark) Color.White.copy(alpha = 0.055f) else Color(0xFF0F172A).copy(alpha = 0.045f)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(tierBarBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tierTabs.forEachIndexed { idx, label ->
                val active = selectedSection == idx
                val tint = OfficeTokens.adaptiveAccent(tierColors[idx], crystal.isDark)
                val pillBg by animateColorAsState(
                    targetValue = if (active) {
                        if (crystal.isDark) tint.copy(alpha = 0.22f) else Color.White
                    } else Color.Transparent,
                    animationSpec = spring(stiffness = 500f),
                    label = "ai_tier_pill_bg"
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .springPressScale()
                        .clip(RoundedCornerShape(9.dp))
                        .background(pillBg)
                        .clickable { selectedSection = idx }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("ai_tier_tab_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tierIcons[idx],
                        contentDescription = null,
                        tint = if (active) tint else colors.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = label,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) tint else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Clip tier panel transitions and sequence fadeOut -> fadeIn to eliminate text overlap
        AnimatedContent(
            targetState = selectedSection,
            transitionSpec = {
                fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(110))
            },
            modifier = Modifier.fillMaxWidth().clipToBounds().gpuAcceleratedLayer(),
            label = "ai_tier_section"
        ) { section ->
            when (section) {
                0 -> {
                    val active = config.activeTier == AiTier.ZERO_RAM
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { persist(config.copy(activeTier = AiTier.ZERO_RAM)) }
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = sheetAccent, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(AiTier.ZERO_RAM.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.onSurface)
                                Text(
                                    text = "0 MB RAM • Offline • Telugu & EN",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = sheetAccent
                                )
                            }
                            if (active) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = sheetAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            text = AiTier.ZERO_RAM.description,
                            fontSize = 11.5.sp,
                            color = colors.onSurfaceVariant,
                            lineHeight = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!active) {
                            Button(
                                onClick = { persist(config.copy(activeTier = AiTier.ZERO_RAM)) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SheetGreen, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text("Activate Zero-RAM AI", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }

                1 -> {
                    // Clean unboxed hairline-divided model list
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AiSettingsStore.LOCAL_MODELS.forEachIndexed { idx, spec ->
                            if (idx > 0) {
                                HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)
                            }
                            val transfer = transferStatuses[spec.tier] ?: ModelTransferStatus()
                            val isDownloaded = transfer.state == ModelDownloadState.READY ||
                                AiSettingsStore.isModelDownloaded(context, spec)
                            val sizeText = AiSettingsStore.downloadedSizeMb(context, spec)
                            val isActive = config.activeTier == spec.tier
                            val isDownloading = transfer.state == ModelDownloadState.DOWNLOADING
                            val isPaused = transfer.state == ModelDownloadState.PAUSED
                            val isVerifying = transfer.state == ModelDownloadState.VERIFYING
                            val hasNotes = spec.noteSummary.isNotBlank() || spec.capabilityNotes.isNotEmpty()
                            val notesExpanded = expandedNotesTierName == spec.tier.name

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isActive) Modifier.background(docAccent.copy(alpha = 0.06f))
                                        else Modifier
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(docAccent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Memory, contentDescription = null, tint = docAccent, modifier = Modifier.size(17.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = spec.displayName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = when {
                                                isDownloaded -> {
                                                    if (LocalModelRuntimeBridge.isNativeRuntimeAvailable()) "Ready Offline • $sizeText"
                                                    else "Weights Cached • Semantic Mode ($sizeText)"
                                                }
                                                isDownloading -> "Downloading • ${spec.approxSizeLabel}"
                                                isPaused -> "Paused • Resumable"
                                                isVerifying -> "Verifying..."
                                                else -> spec.approxSizeLabel
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDownloaded) sheetAccent else docAccent
                                        )
                                    }
                                    if (hasNotes) {
                                        Text(
                                            text = if (notesExpanded) "Hide ▴" else "Notes ▾",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(CircleShape)
                                                .clickable {
                                                    expandedNotesTierName = if (notesExpanded) null else spec.tier.name
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    if (isActive && isDownloaded) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = docAccent, modifier = Modifier.size(18.dp))
                                    }
                                }

                                AnimatedVisibility(
                                    visible = notesExpanded,
                                    enter = expandVertically(animationSpec = MotionTokens.DockSizeSpring) + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 42.dp, bottom = 2.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(spec.instructions, fontSize = 10.5.sp, color = colors.onSurfaceVariant, lineHeight = 14.sp)
                                        if (spec.noteSummary.isNotBlank()) {
                                            Text(spec.noteSummary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, lineHeight = 14.sp)
                                        }
                                        spec.capabilityNotes.forEach { cap ->
                                            Text("• $cap", fontSize = 10.sp, color = colors.onSurfaceVariant, lineHeight = 13.sp)
                                        }
                                    }
                                }

                                // Live progress indicator for active, paused, or verifying transfers
                                if (isDownloading || isPaused || isVerifying) {
                                    if (transfer.progressPercent >= 0) {
                                        LinearProgressIndicator(
                                            progress = { (transfer.progressPercent / 100f).coerceIn(0f, 1f) },
                                            color = if (isPaused) OfficeTokens.FolderAmber else docAccent,
                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = if (isPaused) OfficeTokens.FolderAmber else docAccent,
                                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape)
                                        )
                                    }
                                    transfer.message?.let { msg ->
                                        Text(
                                            text = msg,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isPaused) OfficeTokens.adaptiveAccent(OfficeTokens.FolderAmber, crystal.isDark) else docAccent
                                        )
                                    }
                                } else if (!transfer.message.isNullOrBlank()) {
                                    Text(
                                        text = transfer.message,
                                        fontSize = 10.sp,
                                        color = if (transfer.state == ModelDownloadState.FAILED) dangerAccent else sheetAccent
                                    )
                                }

                                // Compact inline transfer controls (48dp touch targets preserved)
                                when {
                                    isDownloaded -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Button(
                                                onClick = { persist(config.copy(activeTier = spec.tier)) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) { Text(if (isActive) "Active" else "Use Model", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                                            IconButton(
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                modifier = Modifier.testTag("ai_replace_local_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = "Replace from local storage", tint = docAccent, modifier = Modifier.size(19.dp))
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
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete model", tint = dangerAccent, modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                    isDownloading -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.pauseDownload(spec) },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(0.6.dp, crystal.hairlineBorder),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_pause_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Pause", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.cancelDownload(context, spec) },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(0.6.dp, dangerAccent.copy(alpha = 0.45f)),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerAccent),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_cancel_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Cancel", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    isPaused -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Button(
                                                onClick = {
                                                    AiModelTransferManager.startOrResumeDownload(context, spec) { tier ->
                                                        persist(config.copy(activeTier = tier))
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DocBlue, contentColor = Color.White),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_continue_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Continue", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { AiModelTransferManager.cancelDownload(context, spec) },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(0.6.dp, dangerAccent.copy(alpha = 0.45f)),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = dangerAccent),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("ai_cancel_paused_${spec.tier.name}")
                                            ) {
                                                Text("Cancel", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                            IconButton(
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                modifier = Modifier.testTag("ai_upload_paused_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = "Upload local model", tint = docAccent, modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                    else -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                            Button(
                                                enabled = !isVerifying,
                                                onClick = {
                                                    AiModelTransferManager.startOrResumeDownload(context, spec) { tier ->
                                                        persist(config.copy(activeTier = tier))
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.DocBlue, contentColor = Color.White),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("ai_online_dl_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(5.dp))
                                                Text("Download", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                            OutlinedButton(
                                                enabled = !isVerifying,
                                                onClick = {
                                                    pendingUploadSpec = spec
                                                    localUploadLauncher.launch(arrayOf("*/*"))
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(0.6.dp, crystal.hairlineBorder),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_local_upload_${spec.tier.name}")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Local", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val geminiSelected = config.activeTier == AiTier.GEMINI_CLOUD
                    val geminiAccent = OfficeTokens.adaptiveAccent(OfficeTokens.AccentViolet, crystal.isDark)
                    val modeAllowsCloud = config.executionMode != AiExecutionMode.OFFLINE_FIRST
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = geminiAccent, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(AiTier.GEMINI_CLOUD.label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.onSurface)
                                Text(
                                    text = "0 MB RAM • Direct REST API • No Firebase",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = geminiAccent
                                )
                            }
                            if (geminiSelected && modeAllowsCloud) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = geminiAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                        Text(
                            text = if (modeAllowsCloud) {
                                "Streams multi-turn replies directly in Telugu, Tanglish & English over Gemini REST API (no google-services.json needed). Uses your saved API key or optional build-time GEMINI_API_KEY."
                            } else {
                                "Strategy is currently set to Offline Only. Activate below to switch to Smart Hybrid or Cloud First when online."
                            },
                            fontSize = 11.5.sp,
                            color = colors.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    persist(
                                        config.copy(
                                            activeTier = AiTier.GEMINI_CLOUD,
                                            executionMode = AiExecutionMode.HYBRID_AUTO
                                        )
                                    )
                                    showNotice("Smart Hybrid (Local + Gemini) active")
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.6.dp, if (geminiSelected && config.executionMode == AiExecutionMode.HYBRID_AUTO) geminiAccent else crystal.hairlineBorder),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_gemini_hybrid_btn")
                            ) { Text("Hybrid", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                            Button(
                                onClick = {
                                    persist(
                                        config.copy(
                                            activeTier = AiTier.GEMINI_CLOUD,
                                            executionMode = AiExecutionMode.CLOUD_FIRST
                                        )
                                    )
                                    showNotice("Built-in Gemini Cloud activated")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.AccentViolet, contentColor = Color.White),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ai_gemini_activate_btn")
                            ) {
                                Text(
                                    if (geminiSelected && config.executionMode == AiExecutionMode.CLOUD_FIRST) "Active" else "Cloud First",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                else -> {
                    val apiSelected = config.activeTier == AiTier.CUSTOM_API
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            CustomApiPreset.entries.forEach { preset ->
                                val picked = config.preset == preset
                                Text(
                                    text = preset.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium,
                                    color = if (picked) slideAccent else colors.onSurfaceVariant,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(if (picked) slideAccent.copy(alpha = 0.16f) else Color.Transparent)
                                        .clickable {
                                            persist(
                                                config.copy(
                                                    preset = preset,
                                                    apiBaseUrl = preset.baseUrl,
                                                    modelId = AiSettingsStore.loadModelForPreset(context, preset),
                                                    apiKey = AiSettingsStore.loadKeyForPreset(context, preset)
                                                )
                                            )
                                            apiTestMessage = null
                                            modelFetchNotice = null
                                            modelDropdownExpanded = false
                                        }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Text(config.preset.setupHint, fontSize = 10.5.sp, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedBorderColor = slideAccent,
                            unfocusedBorderColor = crystal.hairlineBorder
                        )
                        OutlinedTextField(
                            value = config.apiBaseUrl,
                            onValueChange = { persist(config.copy(apiBaseUrl = it)) },
                            label = { Text("Base URL") },
                            singleLine = true,
                            shape = RoundedCornerShape(11.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        // Editable Model ID selector with live API fetch and curated working models dropdown across all providers
                        val liveModels = liveModelsByPreset[config.preset].orEmpty()
                        val recommendedMap = remember(config.preset) {
                            config.preset.recommendedModels.associateBy { it.id }
                        }
                        val dropdownOptions = remember(config.preset, liveModels) {
                            val combined = LinkedHashMap<String, String>()
                            liveModels.forEach { id ->
                                val recBadge = recommendedMap[id]?.badge
                                combined[id] = if (recBadge != null) "Live • $recBadge" else "Live • Verified"
                            }
                            config.preset.recommendedModels.forEach { opt ->
                                if (!combined.containsKey(opt.id)) {
                                    combined[opt.id] = opt.badge
                                }
                            }
                            combined.entries.map { PresetModelOption(it.key, it.value) }
                        }
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = config.modelId,
                                    onValueChange = { persist(config.copy(modelId = it)) },
                                    label = { Text("Model ID") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(11.dp),
                                    colors = fieldColors,
                                    trailingIcon = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = !fetchingModels,
                                                onClick = { refreshWorkingModels(config, openDropdownAfter = true) },
                                                modifier = Modifier.testTag("ai_fetch_models_btn")
                                            ) {
                                                if (fetchingModels) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = slideAccent
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = Icons.Default.Refresh,
                                                        contentDescription = "Fetch working models",
                                                        tint = slideAccent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (!modelDropdownExpanded && liveModels.isEmpty() &&
                                                        (config.apiKey.isNotBlank() || config.preset == CustomApiPreset.OLLAMA)
                                                    ) {
                                                        refreshWorkingModels(config, openDropdownAfter = true)
                                                    } else {
                                                        modelDropdownExpanded = !modelDropdownExpanded
                                                    }
                                                },
                                                modifier = Modifier.testTag("ai_model_dropdown_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (modelDropdownExpanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                                    contentDescription = "Select working model",
                                                    tint = colors.onSurface,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().testTag("ai_model_id_field")
                                )
                                DropdownMenu(
                                    expanded = modelDropdownExpanded,
                                    onDismissRequest = { modelDropdownExpanded = false },
                                    modifier = Modifier
                                        .widthIn(min = 240.dp, max = 340.dp)
                                        .heightIn(max = 310.dp)
                                        .testTag("ai_model_dropdown_menu")
                                ) {
                                    dropdownOptions.forEach { option ->
                                        val isCurrent = config.modelId.trim().equals(option.id, ignoreCase = true)
                                        DropdownMenuItem(
                                            text = {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    Text(
                                                        text = option.id,
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isCurrent) slideAccent else colors.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = option.badge,
                                                        fontSize = 10.sp,
                                                        color = if (option.badge.startsWith("Live")) sheetAccent else colors.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            },
                                            trailingIcon = if (isCurrent) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Selected",
                                                        tint = slideAccent,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                persist(config.copy(modelId = option.id))
                                                modelDropdownExpanded = false
                                                apiTestMessage = null
                                            }
                                        )
                                    }
                                }
                            }
                            Text(
                                text = modelFetchNotice ?: "Tap ▾ to pick a working ${config.preset.displayName} model or ↻ to fetch from key",
                                fontSize = 10.sp,
                                color = if (modelFetchNotice?.contains("live", ignoreCase = true) == true) sheetAccent else colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                                shape = RoundedCornerShape(11.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = !testingApi,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.6.dp, crystal.hairlineBorder),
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
                                        if (liveModelsByPreset[config.preset].isNullOrEmpty()) {
                                            refreshWorkingModels(config, openDropdownAfter = false)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(if (testingApi) "Testing..." else "Test API", fontSize = 11.5.sp) }
                            Button(
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = OfficeTokens.SlideOrange, contentColor = Color.White),
                                onClick = {
                                    persist(config.copy(activeTier = AiTier.CUSTOM_API))
                                    showNotice("Custom AI activated")
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(if (apiSelected) "Active" else "Activate", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) }
                        }
                        apiTestMessage?.let {
                            Text(
                                it,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (it.startsWith("Connected")) sheetAccent else dangerAccent
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder)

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
