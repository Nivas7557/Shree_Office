package shree.office.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import shree.office.engine.AiChatMessage
import shree.office.engine.AiChatRole
import shree.office.engine.AiDocAction
import shree.office.engine.AiSheetAction
import shree.office.model.SlidePage
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.glossyPill
import shree.office.ui.theme.glossySurface

// Compact floating spring-animated glossy AI Copilot overlay anchored above the bottom-right AI bubble.
// Follows the user's active Crystal theme palette + glossy/glass appearance and leaves the active document visible behind it.
@Composable
fun AiChatConversationPanel(
    title: String,
    subtitle: String,
    accent: Color,
    activeModeSummary: String,
    messages: List<AiChatMessage>,
    quickChips: List<String>,
    placeholder: String,
    isBusy: Boolean,
    onSendPrompt: (String) -> Unit,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onInsertFormula: ((String) -> Unit)? = null,
    onExecuteSheetAction: ((AiSheetAction) -> Unit)? = null,
    onExecuteDocAction: ((AiDocAction) -> Unit)? = null,
    onInsertDocText: ((String) -> Unit)? = null,
    onReplaceDocBlock: ((String) -> Unit)? = null,
    onGenerateSlidesDeck: (() -> Unit)? = null,
    onInsertSlide: ((SlidePage) -> Unit)? = null,
    onSaveSpeakerNotes: ((String) -> Unit)? = null,
    onAddTextToSlide: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val glassEnabled = LocalGlassPopupsEnabled.current
    val springEnabled = LocalSpringMotionEnabled.current
    val transparencyPct = LocalOverlayTransparencyPct.current
    val highContrastText = LocalHighContrastOverlayText.current
    val surfaceAlpha = overlaySurfaceAlpha(transparencyPct)
    val capsuleAlpha = overlayInnerCapsuleAlpha(surfaceAlpha, highContrastText)
    val textShadow = overlayTextShadow(crystal.isDark, transparencyPct, highContrastText)
    val crispPrimaryInk = overlayInkColor(colors.onSurface, crystal.isDark, transparencyPct, highContrastText, isSecondary = false)
    val crispSecondaryInk = overlayInkColor(colors.onSurfaceVariant, crystal.isDark, transparencyPct, highContrastText, isSecondary = true)

    // Prioritize the active Crystal theme accent & swatch stops so the popup matches Light / Dark / Glossy + chosen palette
    val themeAccent = OfficeTokens.adaptiveAccent(crystal.accent, crystal.isDark)
    val suiteAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    val jewelStops = remember(crystal.palette, themeAccent, suiteAccent) {
        val stops = crystal.palette.swatchStops
        if (stops.size >= 2) stops else listOf(themeAccent, suiteAccent)
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var isShown by remember { mutableStateOf(!springEnabled) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isShown = true
    }

    val targetExpanded = isShown && !isClosing
    val popScale by animateFloatAsState(
        targetValue = if (targetExpanded) 1f else 0.14f,
        animationSpec = if (isClosing || !springEnabled) {
            tween(durationMillis = if (springEnabled) 150 else 0)
        } else {
            spring(dampingRatio = 0.76f, stiffness = 420f)
        },
        label = "ai_popup_scale"
    )
    val popAlpha by animateFloatAsState(
        targetValue = if (targetExpanded) 1f else 0f,
        animationSpec = tween(durationMillis = if (!springEnabled) 0 else if (isClosing) 130 else 180),
        label = "ai_popup_alpha"
    )
    val popTranslateY by animateFloatAsState(
        targetValue = if (targetExpanded) 0f else 42f,
        animationSpec = if (isClosing || !springEnabled) {
            tween(durationMillis = if (springEnabled) 150 else 0)
        } else {
            spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
        },
        label = "ai_popup_offset_y"
    )

    fun animateAndRun(action: () -> Unit) {
        if (!springEnabled) {
            action()
            return
        }
        if (!isClosing) {
            isClosing = true
            scope.launch {
                delay(150)
                action()
            }
        }
    }

    val lastMessage = messages.lastOrNull()
    val hasActiveStream = lastMessage?.isStreaming == true
    val lastTextLen = lastMessage?.text?.length ?: 0

    // Scroll cleanly to the latest turn or typing indicator when messages arrive or stream
    LaunchedEffect(messages.size, isBusy) {
        val targetCount = messages.size + if (isBusy && !hasActiveStream) 1 else 0
        if (targetCount > 0) {
            runCatching { listState.animateScrollToItem(targetCount - 1) }
        }
    }
    LaunchedEffect(hasActiveStream, lastTextLen) {
        if (hasActiveStream && messages.isNotEmpty()) {
            runCatching { listState.scrollToItem(messages.size - 1) }
        }
    }

    fun submit() {
        val q = draft.trim()
        if (q.isEmpty() || isBusy) return
        draft = ""
        onSendPrompt(q)
    }

    val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val popupShape = RoundedCornerShape(22.dp)
    val effectiveWindowAlpha = if (glassEnabled) surfaceAlpha else (surfaceAlpha + 0.14f).coerceAtMost(0.98f)
    val windowBaseBg = if (crystal.isDark) {
        lerp(Color(0xFF0A1220), themeAccent, 0.08f).copy(alpha = effectiveWindowAlpha)
    } else {
        lerp(Color(0xFFF9FBFF), themeAccent, 0.05f).copy(alpha = effectiveWindowAlpha)
    }
    val capsuleBg = if (crystal.isDark) {
        lerp(Color(0xFF0F172A), themeAccent, 0.08f).copy(alpha = capsuleAlpha)
    } else {
        lerp(Color(0xFFFFFFFF), themeAccent, 0.04f).copy(alpha = capsuleAlpha)
    }
    val rimBrush = if (glassEnabled) {
        crystal.specularRim
    } else {
        Brush.verticalGradient(listOf(crystal.hairlineBorder, crystal.hairlineBorder))
    }

    Dialog(
        onDismissRequest = { animateAndRun(onDismiss) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (if (crystal.isDark) 0.22f else 0.10f) * surfaceAlpha * popAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { animateAndRun(onDismiss) }
                .imePadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomEnd
        ) {
            val maxPopupHeight = if (imeOpen) {
                (maxHeight * 0.78f).coerceAtLeast(220.dp)
            } else {
                (maxHeight * 0.58f).coerceIn(260.dp, 470.dp)
            }

            Surface(
                shape = popupShape,
                color = windowBaseBg,
                tonalElevation = 0.dp,
                shadowElevation = (18f * (0.4f + 0.6f * surfaceAlpha)).dp,
                border = BorderStroke(if (glassEnabled) 1.dp else 0.75.dp, rimBrush),
                modifier = Modifier
                    .padding(
                        start = 16.dp,
                        end = 14.dp,
                        top = 42.dp,
                        bottom = if (imeOpen) 10.dp else 72.dp
                    )
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 392.dp)
                    .heightIn(min = 240.dp, max = maxPopupHeight)
                    .graphicsLayer {
                        scaleX = popScale
                        scaleY = popScale
                        alpha = popAlpha
                        translationY = popTranslateY
                        // Origin pinned directly to the bottom-right AI bubble corner
                        transformOrigin = TransformOrigin(0.92f, 1.0f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .testTag("ai_copilot_chat_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (glassEnabled) {
                                // Subtle glossy top-right ambient halo scaled gently so high transparency reveals the workspace cleanly
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(themeAccent.copy(alpha = (if (crystal.isDark) 0.20f else 0.14f) * (0.45f + 0.55f * surfaceAlpha)), Color.Transparent),
                                        center = Offset(size.width * 0.88f, 0f),
                                        radius = size.width * 0.72f
                                    ),
                                    radius = size.width * 0.72f,
                                    center = Offset(size.width * 0.88f, 0f)
                                )
                                // Crisp top specular rim line
                                drawLine(
                                    color = crystal.glossTopHighlight,
                                    start = Offset(22.dp.toPx(), 1f),
                                    end = Offset(size.width - 22.dp.toPx(), 1f),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                ) {
                    // Compact glossy header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .glossyPill(
                                    shape = CircleShape,
                                    colors = jewelStops,
                                    borderColor = Color.White.copy(alpha = if (crystal.isDark) 0.34f else 0.65f),
                                    borderWidth = 0.6.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = crispPrimaryInk,
                                style = LocalTextStyle.current.copy(shadow = textShadow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = themeAccent,
                                style = LocalTextStyle.current.copy(shadow = textShadow),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (messages.isNotEmpty()) {
                            IconButton(
                                onClick = onClearChat,
                                modifier = Modifier.testTag("ai_chat_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "New chat",
                                    tint = crispSecondaryInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { animateAndRun { onOpenSettings() } },
                            modifier = Modifier.testTag("ai_chat_engine_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "AI Engine settings",
                                tint = themeAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (onMinimize != null) {
                            IconButton(
                                onClick = { animateAndRun(onMinimize) },
                                modifier = Modifier.testTag("ai_chat_minimize_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Minimize,
                                    contentDescription = "Minimize Copilot",
                                    tint = crispSecondaryInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { animateAndRun(onDismiss) },
                            modifier = Modifier.testTag("ai_chat_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close Copilot",
                                tint = crispSecondaryInk,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Live frosted preference strip showing active AI mode + quick Engine switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(capsuleBg)
                            .border(0.55.dp, themeAccent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                            .padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = activeModeSummary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = crispPrimaryInk,
                            style = LocalTextStyle.current.copy(shadow = textShadow),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { animateAndRun { onOpenSettings() } }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("ai_chat_mode_switch_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Engine",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeAccent,
                                style = LocalTextStyle.current.copy(shadow = textShadow)
                            )
                        }
                    }

                    // Compact scrollable multi-turn conversation feed (wraps concisely when empty, caps smoothly at popup max height)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .renderNodeScrollLayer(),
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (messages.isEmpty() && !isBusy) {
                            item(key = "welcome_empty") {
                                AiChatWelcomeBlock(
                                    accent = themeAccent,
                                    jewelStops = jewelStops,
                                    quickChips = quickChips,
                                    capsuleBg = capsuleBg,
                                    primaryInk = crispPrimaryInk,
                                    secondaryInk = crispSecondaryInk,
                                    textShadow = textShadow,
                                    onSelectChip = onSendPrompt,
                                    onGenerateSlidesDeck = onGenerateSlidesDeck?.let { gen ->
                                        { animateAndRun(gen) }
                                    }
                                )
                            }
                        } else {
                            items(messages, key = { it.id }) { msg ->
                                if (msg.role == AiChatRole.USER) {
                                    UserChatBubble(
                                        text = msg.text,
                                        jewelStops = jewelStops,
                                        isDark = crystal.isDark
                                    )
                                } else {
                                    AssistantChatBubble(
                                        message = msg,
                                        accent = themeAccent,
                                        jewelStops = jewelStops,
                                        capsuleBg = capsuleBg,
                                        primaryInk = crispPrimaryInk,
                                        secondaryInk = crispSecondaryInk,
                                        textShadow = textShadow,
                                        onCopy = { payload ->
                                            clipboard.setText(AnnotatedString(payload))
                                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                        },
                                        onOpenSettings = { animateAndRun(onOpenSettings) },
                                        onInsertFormula = onInsertFormula?.let { cb ->
                                            { f -> cb(f); animateAndRun(onDismiss) }
                                        },
                                        onExecuteSheetAction = onExecuteSheetAction?.let { cb ->
                                            { a -> cb(a); animateAndRun(onDismiss) }
                                        },
                                        onExecuteDocAction = onExecuteDocAction?.let { cb ->
                                            { a -> cb(a); animateAndRun(onDismiss) }
                                        },
                                        onInsertDocText = onInsertDocText?.let { cb ->
                                            { t -> cb(t); animateAndRun(onDismiss) }
                                        },
                                        onReplaceDocBlock = onReplaceDocBlock?.let { cb ->
                                            { t -> cb(t); animateAndRun(onDismiss) }
                                        },
                                        onInsertSlide = onInsertSlide?.let { cb ->
                                            { s -> cb(s); animateAndRun(onDismiss) }
                                        },
                                        onSaveSpeakerNotes = onSaveSpeakerNotes?.let { cb ->
                                            { n -> cb(n); animateAndRun(onDismiss) }
                                        },
                                        onAddTextToSlide = onAddTextToSlide?.let { cb ->
                                            { t -> cb(t); animateAndRun(onDismiss) }
                                        }
                                    )
                                }
                            }
                            if (isBusy && !hasActiveStream) {
                                item(key = "typing_indicator") {
                                    AiTypingBubble(accent = themeAccent, capsuleBg = capsuleBg, secondaryInk = crispSecondaryInk, textShadow = textShadow)
                                }
                            }
                        }
                    }

                    // Compact quick-prompt rail when conversation is underway
                    AnimatedVisibility(
                        visible = messages.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column {
                            HorizontalDivider(thickness = 0.5.dp, color = crystal.hairlineBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val followUps = remember(quickChips) {
                                    (listOf("Shorter", "Bullets") + quickChips).distinct()
                                }
                                followUps.forEach { chip ->
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .springPressScale()
                                            .clip(CircleShape)
                                            .background(capsuleBg)
                                            .border(0.55.dp, themeAccent.copy(alpha = 0.30f), CircleShape)
                                            .clickable(enabled = !isBusy) { onSendPrompt(chip) }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = chip,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = crispPrimaryInk,
                                            style = LocalTextStyle.current.copy(shadow = textShadow)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Pinned bottom glossy chat composer
                    HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            textStyle = TextStyle(color = crispPrimaryInk, fontSize = 13.sp, shadow = textShadow),
                            placeholder = {
                                Text(
                                    text = placeholder,
                                    fontSize = 12.5.sp,
                                    color = crispSecondaryInk,
                                    style = LocalTextStyle.current.copy(shadow = textShadow),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = capsuleBg,
                                unfocusedContainerColor = capsuleBg,
                                focusedBorderColor = themeAccent,
                                unfocusedBorderColor = crystal.hairlineBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_chat_input_field")
                        )
                        val canSend = !isBusy && draft.isNotBlank()
                        Surface(
                            onClick = { submit() },
                            enabled = canSend,
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(48.dp)
                                .springPressScale(enabled = canSend)
                                .glossyPill(
                                    shape = CircleShape,
                                    colors = if (canSend) jewelStops else listOf(
                                        themeAccent.copy(alpha = 0.25f),
                                        themeAccent.copy(alpha = 0.18f)
                                    ),
                                    borderColor = Color.White.copy(alpha = if (canSend) 0.45f else 0.12f),
                                    borderWidth = 0.6.dp
                                )
                                .testTag("ai_chat_send_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatWelcomeBlock(
    accent: Color,
    jewelStops: List<Color>,
    quickChips: List<String>,
    capsuleBg: Color,
    primaryInk: Color,
    secondaryInk: Color,
    textShadow: Shadow?,
    onSelectChip: (String) -> Unit,
    onGenerateSlidesDeck: (() -> Unit)?
) {
    val crystal = LocalCrystalTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Ask in English, Telugu, or Tanglish",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = primaryInk,
                style = LocalTextStyle.current.copy(shadow = textShadow)
            )
            Text(
                text = "Tap a quick crystal action or type below — your workspace stays visible behind.",
                fontSize = 11.sp,
                color = secondaryInk,
                style = LocalTextStyle.current.copy(shadow = textShadow),
                lineHeight = 14.5.sp
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickChips.take(6).chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { chip ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .springPressScale()
                                .clip(RoundedCornerShape(12.dp))
                                .background(capsuleBg)
                                .border(0.55.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                .clickable { onSelectChip(chip) }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = chip,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryInk,
                                    style = LocalTextStyle.current.copy(shadow = textShadow),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (onGenerateSlidesDeck != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .springPressScale()
                    .glossyPill(
                        shape = RoundedCornerShape(12.dp),
                        colors = listOf(jewelStops.first().copy(alpha = 0.28f), jewelStops.last().copy(alpha = 0.22f)),
                        borderColor = accent.copy(alpha = if (crystal.isDark) 0.50f else 0.38f),
                        borderWidth = 0.65.dp
                    )
                    .clickable(onClick = onGenerateSlidesDeck)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Slideshow,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = "Convert Doc → Slides Auto-Deck",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryInk,
                        style = LocalTextStyle.current.copy(shadow = textShadow)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(
    text: String,
    jewelStops: List<Color>,
    isDark: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .glossyPill(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
                    colors = jewelStops,
                    borderColor = Color.White.copy(alpha = if (isDark) 0.30f else 0.55f),
                    borderWidth = 0.55.dp
                )
        ) {
            Text(
                text = text,
                fontSize = 12.5.sp,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun AssistantChatBubble(
    message: AiChatMessage,
    accent: Color,
    jewelStops: List<Color>,
    capsuleBg: Color,
    primaryInk: Color,
    secondaryInk: Color,
    textShadow: Shadow?,
    onCopy: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onInsertFormula: ((String) -> Unit)?,
    onExecuteSheetAction: ((AiSheetAction) -> Unit)?,
    onExecuteDocAction: ((AiDocAction) -> Unit)?,
    onInsertDocText: ((String) -> Unit)?,
    onReplaceDocBlock: ((String) -> Unit)?,
    onInsertSlide: ((SlidePage) -> Unit)?,
    onSaveSpeakerNotes: ((String) -> Unit)?,
    onAddTextToSlide: ((String) -> Unit)?
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val bubbleShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        message.errorNotice?.let { err ->
            AiFallbackNoticeBanner(notice = err, onOpenEngine = onOpenSettings)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(bubbleShape)
                .background(capsuleBg)
                .border(0.6.dp, accent.copy(alpha = 0.28f), bubbleShape)
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (message.isStreaming) {
                        val streamTransition = rememberInfiniteTransition(label = "stream_dot")
                        val dotAlpha by streamTransition.animateFloat(
                            initialValue = 0.3f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(animation = tween(500), repeatMode = RepeatMode.Reverse),
                            label = "stream_dot_alpha"
                        )
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                    Text(
                        text = (message.sourceLabel ?: "COPILOT").uppercase(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = accent,
                        style = LocalTextStyle.current.copy(shadow = textShadow),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!message.isStreaming && message.text.isNotBlank()) {
                    IconButton(onClick = { onCopy(message.suggestedFormula ?: message.text) }) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy response",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = if (message.isStreaming && message.text.isEmpty()) "Connecting…" else message.text,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = if (message.isStreaming && message.text.isEmpty()) secondaryInk else primaryInk,
                style = LocalTextStyle.current.copy(shadow = textShadow)
            )

            if (message.isStreaming) {
                return@Column
            }

            // Direct executable Sheet action
            message.suggestedSheetAction?.let { act ->
                if (onExecuteSheetAction != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glossySurface(shape = RoundedCornerShape(11.dp), accentTint = accent, borderWidth = 0.6.dp)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("ai_action_execute_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(act.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onExecuteSheetAction(act) },
                            colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ai_execute_action_btn")
                        ) { Text("Run", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    }
                }
            }

            // Direct executable Doc action
            message.suggestedDocAction?.let { act ->
                if (onExecuteDocAction != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glossySurface(shape = RoundedCornerShape(11.dp), accentTint = accent, borderWidth = 0.6.dp)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("ai_doc_action_execute_card"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(act.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onExecuteDocAction(act) },
                            colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("ai_execute_doc_action_btn")
                        ) { Text("Run", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    }
                }
            }

            // Monospace formula preview + one-tap Insert Formula
            message.suggestedFormula?.let { formula ->
                if (onInsertFormula != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (crystal.isDark) Color(0xFF0A101D) else colors.surface)
                            .border(0.5.dp, crystal.hairlineBorder, RoundedCornerShape(9.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = formula,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                    Button(
                        onClick = { onInsertFormula(formula) },
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Insert Formula", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }

            // Docs quick actions (Insert Below / Replace Block)
            if (onInsertDocText != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onReplaceDocBlock != null) {
                        OutlinedButton(
                            onClick = { onReplaceDocBlock(message.text) },
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Replace", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                    }
                    Button(
                        onClick = { onInsertDocText(message.text) },
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Insert", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }

            // Slides quick actions
            if (onAddTextToSlide != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (message.suggestedSlide != null && onInsertSlide != null) {
                        Button(
                            onClick = { onInsertSlide(message.suggestedSlide) },
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Add Slide", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    } else if (message.suggestedNotes != null && onSaveSpeakerNotes != null) {
                        Button(
                            onClick = { onSaveSpeakerNotes(message.suggestedNotes) },
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = jewelStops.first(), contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Save Notes", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    }
                    OutlinedButton(
                        onClick = { onAddTextToSlide(message.text) },
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Text Box", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun AiTypingBubble(
    accent: Color,
    capsuleBg: Color,
    secondaryInk: Color,
    textShadow: Shadow?
) {
    val transition = rememberInfiniteTransition(label = "ai_typing")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(550), repeatMode = RepeatMode.Reverse),
        label = "ai_typing_pulse"
    )
    val bubbleShape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    Row(
        modifier = Modifier
            .clip(bubbleShape)
            .background(capsuleBg)
            .border(0.55.dp, accent.copy(alpha = 0.25f), bubbleShape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        repeat(3) { idx ->
            Box(
                modifier = Modifier
                    .size(6.5.dp)
                    .alpha(((pulse + idx * 0.25f) % 1f).coerceIn(0.3f, 1f))
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "Thinking…",
            fontSize = 11.5.sp,
            color = secondaryInk,
            style = LocalTextStyle.current.copy(shadow = textShadow)
        )
    }
}
