package shree.office.officesuite

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StayCurrentLandscape
import androidx.compose.material.icons.outlined.StayCurrentPortrait
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatShapes
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import shree.office.engine.FormulaCatalog
import shree.office.engine.PrintEngine
import shree.office.engine.SheetPageBreakPlan
import shree.office.model.SheetCell
import shree.office.model.Worksheet
import shree.office.ui.components.CrystalFloatingPopup
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalTapAgainContextEnabled
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme
import kotlin.math.abs
import kotlin.math.roundToInt


// Exact Formula Bar synced to Glossy/Light/Dark theme with Google Sheets-style active argument tips,
// autocomplete cursor placement, live preview value, and off-screen floating elevation
@Composable
fun WsFormulaBar(
    cellAddress: String,
    formulaText: String,
    onFormulaChange: (String) -> Unit,
    onCommit: () -> Unit,
    onCancel: () -> Unit,
    onInsertFx: () -> Unit,
    onJumpToCell: ((String) -> Unit)? = null,
    onFocusChanged: (Boolean) -> Unit = {},
    onEscKey: () -> Unit = {},
    onTabKey: () -> Unit = {},
    showFormulaKeyboardBtn: Boolean = true,
    cursorPos: Int = formulaText.length,
    onCursorPosChange: ((Int) -> Unit)? = null,
    onApplySuggestion: ((String, Int) -> Unit)? = null,
    isActivelyEditing: Boolean = false,
    isDirty: Boolean = false,
    isOffscreenEditing: Boolean = false,
    isRefModeActive: Boolean = false,
    livePreviewValue: String? = null,
    onScrollToActiveCell: (() -> Unit)? = null,
    showQuickKeys: Boolean = false,
    onToggleQuickKeys: (() -> Unit)? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onInterceptSoftChange: ((oldText: String, newText: String, newCursor: Int) -> Pair<String, Int>?)? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    var showJumpDialog by remember { mutableStateOf(false) }
    var isInputFocused by remember { mutableStateOf(false) }
    var visualLineCount by remember { mutableIntStateOf(1) }
    val safeCursor = cursorPos.coerceIn(0, formulaText.length)
    var fieldValue by remember {
        mutableStateOf(TextFieldValue(text = formulaText, selection = TextRange(safeCursor)))
    }
    LaunchedEffect(formulaText, safeCursor) {
        if (fieldValue.text != formulaText || fieldValue.selection.start != safeCursor || fieldValue.selection.end != safeCursor) {
            fieldValue = TextFieldValue(
                text = formulaText,
                selection = TextRange(safeCursor.coerceIn(0, formulaText.length))
            )
        }
    }

    val showEditControls = isActivelyEditing || isInputFocused || isDirty || isRefModeActive
    val isExpandedBox = (isInputFocused || isActivelyEditing) &&
        (formulaText.contains('\n') || formulaText.length > 26 || visualLineCount > 1)
    LaunchedEffect(isExpandedBox) {
        onExpandedChange?.invoke(isExpandedBox)
    }

    val expandScrollState = rememberScrollState()
    LaunchedEffect(formulaText, isExpandedBox) {
        if (isExpandedBox && expandScrollState.maxValue > 0) {
            expandScrollState.scrollTo(expandScrollState.maxValue)
        }
    }

    val elevated = isOffscreenEditing || isRefModeActive || isExpandedBox
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (elevated) Modifier.shadow(if (isExpandedBox) 8.dp else 4.dp) else Modifier)
            .background(p.surfaceBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 5.dp, vertical = 0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isCrossSheetAddr = cellAddress.contains('!')
            Row(
                modifier = Modifier
                    .widthIn(min = 54.dp, max = if (isCrossSheetAddr) 100.dp else 68.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isOffscreenEditing || isCrossSheetAddr) p.activeTabBg else p.inputBg)
                    .border(
                        width = if (isOffscreenEditing || isCrossSheetAddr) 1.2.dp else 0.8.dp,
                        color = if (isOffscreenEditing || isCrossSheetAddr) p.themeAccent else p.inputBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable {
                        if (isOffscreenEditing && onScrollToActiveCell != null) onScrollToActiveCell()
                        else if (onJumpToCell != null) showJumpDialog = true
                    }
                    .padding(horizontal = 5.dp)
                    .testTag("ws_name_box"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    cellAddress,
                    fontSize = if (isCrossSheetAddr) 10.sp else 11.sp,
                    color = if (isOffscreenEditing || isCrossSheetAddr) p.themeAccent else p.textPrimary,
                    fontWeight = if (isOffscreenEditing || isCrossSheetAddr) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(12.dp))
            }

            // Tightly packed action icon cluster while preserving 48.dp interactive touch bounds
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy((-18).dp),
                modifier = Modifier.padding(start = 1.dp, end = 2.dp)
            ) {
                if (showEditControls) {
                    Box(
                        Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCancel),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Cancel", tint = p.textMuted, modifier = Modifier.size(15.dp))
                    }
                    if (isRefModeActive) {
                        Box(
                            Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp))
                                .background(p.themeAccent.copy(alpha = 0.14f))
                                .clickable {
                                    val newText = formulaText + ")"
                                    onFormulaChange(newText)
                                    onCursorPosChange?.invoke(newText.length)
                                }
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(")", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.themeAccent)
                        }
                    }
                    Box(
                        Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onCommit),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Check, contentDescription = "Commit", tint = p.themeAccent, modifier = Modifier.size(15.dp))
                    }
                }
                Box(
                    Modifier.minimumInteractiveComponentSize().size(26.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onInsertFx),
                    contentAlignment = Alignment.Center
                ) {
                    Text("fx", fontSize = 12.5.sp, fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif, color = p.textSecondary)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 0.dp)
                    .heightIn(min = 26.dp, max = if (isExpandedBox) 62.dp else 28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(p.inputBg)
                    .border(
                        width = if (isRefModeActive || isExpandedBox) 1.2.dp else 0.8.dp,
                        color = if (isRefModeActive || isExpandedBox) p.themeAccent else p.inputBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .then(if (isExpandedBox) Modifier.verticalScroll(expandScrollState) else Modifier)
                    .padding(horizontal = 7.dp, vertical = if (isExpandedBox) 3.dp else 2.dp),
                contentAlignment = if (isExpandedBox) Alignment.TopStart else Alignment.CenterStart
            ) {
                val refHighlights = remember(formulaText) { extractFormulaRefHighlights(formulaText) }
                val formulaColorTransform = remember(refHighlights, p.textPrimary) {
                    if (refHighlights.isEmpty()) {
                        VisualTransformation.None
                    } else {
                        VisualTransformation { input ->
                            val styled = buildColoredFormulaAnnotatedString(input.text, refHighlights, p.textPrimary)
                            val out = if (styled.length == input.text.length) styled else input
                            TransformedText(out, safeIdentityOffsetMapping(input.text.length, out.length))
                        }
                    }
                }
                BasicTextField(
                    value = fieldValue,
                    onValueChange = { nextTv ->
                        val intercepted = if (onInterceptSoftChange != null && nextTv.text != fieldValue.text) {
                            onInterceptSoftChange(fieldValue.text, nextTv.text, nextTv.selection.end)
                        } else {
                            nextTv.text to nextTv.selection.end
                        }
                        if (intercepted != null) {
                            val (resolvedText, resolvedCursor) = intercepted
                            val updatedTv = if (resolvedText == nextTv.text && resolvedCursor == nextTv.selection.end) {
                                nextTv
                            } else {
                                TextFieldValue(resolvedText, TextRange(resolvedCursor.coerceIn(0, resolvedText.length)))
                            }
                            val textChanged = updatedTv.text != formulaText
                            fieldValue = updatedTv
                            onCursorPosChange?.invoke(updatedTv.selection.end)
                            if (textChanged) {
                                onFormulaChange(updatedTv.text)
                            }
                        }
                    },
                    singleLine = false,
                    maxLines = if (isExpandedBox) Int.MAX_VALUE else 1,
                    onTextLayout = { layout -> visualLineCount = layout.lineCount },
                    visualTransformation = formulaColorTransform,
                    textStyle = TextStyle(fontSize = 12.5.sp, lineHeight = 16.5.sp, color = p.textPrimary),
                    cursorBrush = SolidColor(p.themeAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    keyboardActions = KeyboardActions.Default,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged {
                            isInputFocused = it.isFocused
                            onFocusChanged(it.isFocused)
                        }
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyDown) {
                                when (ev.key) {
                                    Key.Escape -> { onEscKey(); true }
                                    Key.Tab -> { onTabKey(); true }
                                    Key.Enter, Key.NumPadEnter -> {
                                        if (ev.isAltPressed) {
                                            val curText = fieldValue.text
                                            val pos = fieldValue.selection.end.coerceIn(0, curText.length)
                                            val nextText = curText.substring(0, pos) + "\n" + curText.substring(pos)
                                            fieldValue = TextFieldValue(nextText, TextRange(pos + 1))
                                            onCursorPosChange?.invoke(pos + 1)
                                            onFormulaChange(nextText)
                                            true
                                        } else {
                                            onCommit()
                                            true
                                        }
                                    }
                                    else -> false
                                }
                            } else false
                        }
                        .testTag("ws_formula_input")
                )
            }

            // Optional quick formula symbol keypad toggle shown while editing or active
            if (showFormulaKeyboardBtn && onToggleQuickKeys != null && (showEditControls || showQuickKeys)) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (showQuickKeys) p.activeTabBg else p.inputBg)
                        .border(0.8.dp, if (showQuickKeys) p.themeAccent else p.inputBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleQuickKeys)
                        .testTag("ws_formula_keypad_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = if (showQuickKeys) "Hide formula symbols" else "Show formula symbols",
                        tint = if (showQuickKeys) p.themeAccent else p.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = if (elevated) 1.dp else 0.75.dp,
            color = if (elevated) p.themeAccent.copy(alpha = 0.55f) else p.divider
        )
    }

    if (showJumpDialog && onJumpToCell != null) {
        var addr by remember { mutableStateOf(cellAddress) }
        WsDialogShell("Go To Cell", { showJumpDialog = false }) {
            OutlinedTextField(
                value = addr,
                onValueChange = { addr = it.uppercase() },
                singleLine = true,
                placeholder = { Text("e.g., D12") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = { showJumpDialog = false }) { Text("Cancel", color = p.textPrimary) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onJumpToCell(addr.trim()); showJumpDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = p.themeAccent, contentColor = Color.White)
                ) { Text("Go") }
            }
        }
    }
}

// Floating Google Sheets-style overlay rendered ABOVE the grid so suggestions, active argument syntax hints,
// live preview pills, and off-screen edit banners NEVER resize or jitter the spreadsheet grid.
@Composable
internal fun WsFormulaFloatingOverlay(
    cellAddress: String,
    formulaText: String,
    cursorPos: Int,
    isActivelyEditing: Boolean,
    isOffscreenEditing: Boolean,
    isRefModeActive: Boolean,
    livePreviewValue: String?,
    showQuickKeys: Boolean,
    onApplySuggestion: (String, Int) -> Unit,
    onScrollToActiveCell: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val safeCursor = cursorPos.coerceIn(0, formulaText.length)
    val isFormula = formulaText.trimStart().startsWith("=")

    val activeCall = remember(formulaText, safeCursor, isActivelyEditing, isFormula) {
        if (isActivelyEditing && isFormula) FormulaCatalog.activeFunctionCall(formulaText, safeCursor) else null
    }
    val autoComplete = remember(formulaText, safeCursor, isActivelyEditing, isFormula) {
        if (isActivelyEditing && isFormula) FormulaCatalog.suggestFunctions(formulaText, safeCursor) else null
    }

    val showOffscreenBanner = isOffscreenEditing
    val showSuggestions = autoComplete != null && autoComplete.suggestions.isNotEmpty()
    val showSyntax = activeCall != null && !showSuggestions

    // Adapt translucent overlay tint & text halo to actual grid surface (grid stays light even in dark mode)
    val gridIsLight = p.gridBg.luminance() > 0.5f
    val haloColor = if (gridIsLight) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.88f)
    val contrastInk = if (gridIsLight) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val contrastMuted = if (gridIsLight) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val contrastGreen = if (gridIsLight) Color(0xFF047857) else Color(0xFF34D399)
    val textHalo = remember(haloColor) {
        Shadow(color = haloColor, offset = Offset.Zero, blurRadius = 6f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // 1. Off-screen editing jump chip ONLY (no duplicate "Live preview" bar)
        AnimatedVisibility(
            visible = showOffscreenBanner,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 }
        ) {
            Row(
                modifier = Modifier
                    .wrapContentWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2563EB).copy(alpha = 0.14f))
                    .border(1.dp, Color(0xFF2563EB).copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("ws_floating_formula_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2563EB))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = cellAddress,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                }
                Text(
                    text = "Off-screen",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = contrastInk,
                        shadow = textHalo
                    ),
                    maxLines = 1
                )
                Text(
                    text = "Jump",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF2563EB))
                        .clickable(onClick = onScrollToActiveCell)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                        .testTag("ws_jump_active_cell_btn")
                )
            }
        }

        // 2. Google Sheets-style solid, high-readability floating active function guide & syntax card
        AnimatedVisibility(
            visible = showSyntax,
            enter = fadeIn() + slideInVertically { -it / 3 },
            exit = fadeOut() + slideOutVertically { -it / 3 }
        ) {
            activeCall?.let { call ->
                val syntaxAnnotated = remember(call, contrastInk, contrastGreen) {
                    buildFormulaSyntaxAnnotatedString(
                        call = call,
                        baseColor = p.textPrimary,
                        activeColor = Color(0xFF059669),
                        activeBgColor = Color(0xFF10B981).copy(alpha = 0.18f)
                    )
                }
                val activeArgLabel = call.argLabels.getOrNull(call.activeArgIndex)
                Column(
                    modifier = Modifier
                        .widthIn(min = 260.dp, max = 340.dp)
                        .shadow(6.dp, RoundedCornerShape(9.dp))
                        .clip(RoundedCornerShape(9.dp))
                        .background(p.elevatedBg)
                        .border(1.dp, Color(0xFF10B981).copy(alpha = 0.65f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("ws_formula_syntax_hint"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Header row: Function badge, category, live preview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF059669))
                                    .padding(horizontal = 6.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = call.info.name,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = call.info.category,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.textSecondary
                            )
                        }
                        if (!livePreviewValue.isNullOrBlank()) {
                            Text(
                                text = "= $livePreviewValue",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF059669),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF10B981).copy(alpha = 0.14f))
                                    .border(0.6.dp, Color(0xFF10B981).copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }

                    // Syntax line with active argument highlighted
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(5.dp))
                            .background(p.inputBg)
                            .border(0.6.dp, p.inputBorder, RoundedCornerShape(5.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = syntaxAnnotated,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Active argument guide & description
                    if (!activeArgLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Argument ${(call.activeArgIndex + 1)}:",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF059669)
                            )
                            Text(
                                text = activeArgLabel,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.textPrimary
                            )
                        }
                    }
                    Text(
                        text = call.info.description,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = p.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Airy high-contrast transparent autocomplete dropdown (interactive only while picking a function name)
        AnimatedVisibility(
            visible = showSuggestions,
            enter = fadeIn() + slideInVertically { -it / 4 },
            exit = fadeOut() + slideOutVertically { -it / 4 }
        ) {
            autoComplete?.let { result ->
                Column(
                    modifier = Modifier
                        .widthIn(min = 200.dp, max = 285.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(p.gridBg.copy(alpha = 0.58f))
                        .border(1.dp, contrastGreen.copy(alpha = 0.72f), RoundedCornerShape(9.dp))
                        .testTag("ws_formula_autocomplete_strip")
                ) {
                    result.suggestions.take(5).forEachIndexed { idx, fn ->
                        val isTop = idx == 0
                        if (idx > 0) {
                            HorizontalDivider(thickness = 0.5.dp, color = contrastInk.copy(alpha = 0.16f))
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isTop) contrastGreen.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable {
                                    val before = formulaText.substring(0, result.tokenStart)
                                    val after = formulaText.substring(result.tokenEnd)
                                    val cleanAfter = after.removePrefix("(")
                                    val inserted = "$before${fn.name}($cleanAfter"
                                    val newCursor = before.length + fn.name.length + 1
                                    onApplySuggestion(inserted, newCursor)
                                }
                                .padding(horizontal = 10.dp, vertical = if (isTop) 6.dp else 5.dp)
                                .testTag("ws_formula_suggest_${fn.name}"),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = fn.name,
                                    style = TextStyle(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isTop) contrastGreen else contrastInk,
                                        shadow = textHalo
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = fn.category,
                                    style = TextStyle(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = contrastMuted,
                                        shadow = textHalo
                                    ),
                                    maxLines = 1
                                )
                            }
                            if (isTop) {
                                Text(
                                    text = fn.description,
                                    style = TextStyle(
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = contrastMuted,
                                        shadow = textHalo
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Optional quick formula symbols row overlaid cleanly
        AnimatedVisibility(visible = showQuickKeys) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(p.surfaceBg.copy(alpha = 0.86f))
                    .border(0.75.dp, p.inputBorder, RoundedCornerShape(9.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("=", "(", ")", ":", ",", "$", "\"", "+", "-", "*", "/").forEach { token ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(p.hoverBg)
                            .border(0.6.dp, p.inputBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                val pos = safeCursor.coerceIn(0, formulaText.length)
                                val next = formulaText.substring(0, pos) + token + formulaText.substring(pos)
                                onApplySuggestion(next, pos + token.length)
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(token, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    }
                }
            }
        }
    }
}
