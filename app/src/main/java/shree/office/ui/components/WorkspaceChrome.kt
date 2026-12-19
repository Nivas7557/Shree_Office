package shree.office.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.ui.theme.OfficeTokens

// Returns the signature brand color for a given office suite file type
fun suiteAccentColor(type: OfficeFileType): Color = when (type) {
    OfficeFileType.DOC -> OfficeTokens.DocBlue
    OfficeFileType.SHEET -> OfficeTokens.SheetGreen
    OfficeFileType.SLIDE -> OfficeTokens.SlideOrange
}

// Returns the primary Material Symbol icon for a given office suite file type
fun suiteIcon(type: OfficeFileType): ImageVector = when (type) {
    OfficeFileType.DOC -> Icons.Default.Description
    OfficeFileType.SHEET -> Icons.Default.TableChart
    OfficeFileType.SLIDE -> Icons.Default.Slideshow
}

// Material 3 Emphasized Motion curves for silky-smooth, jitter-free roll-ups & transitions
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

// Memoized glossy translucent surface & specular rim brushes (zero per-frame allocations)
@Composable
private fun rememberGlassBrushes(accentColor: Color): Pair<Brush, Brush> {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return remember(isDark, accentColor) {
        val surface = if (isDark) {
            Brush.verticalGradient(listOf(Color(0xE0172136), Color(0xD80D1422)))
        } else {
            Brush.verticalGradient(listOf(Color(0xF0FFFFFF), Color(0xE2F1F5F9)))
        }
        val rim = Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.34f else 0.92f),
                accentColor.copy(alpha = 0.62f),
                Color.White.copy(alpha = if (isDark) 0.12f else 0.45f)
            )
        )
        surface to rim
    }
}

// Compact editor top action header (edge-to-edge statusBarsPadding) with Save, Export, and optional suite action
@Composable
fun EditorTopActionBar(
    title: String,
    subtitle: String,
    accentColor: Color,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onSave: () -> Unit,
    onExport: () -> Unit,
    showTopUndoRedo: Boolean = false,
    extraActionIcon: ImageVector? = null,
    extraActionDesc: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.96f))
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = accentColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showTopUndoRedo) {
            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("editor_top_undo_btn")) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("editor_top_redo_btn")) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (extraActionIcon != null && onExtraAction != null) {
            IconButton(onClick = onExtraAction, modifier = Modifier.testTag("editor_extra_btn")) {
                Icon(extraActionIcon, contentDescription = extraActionDesc ?: "Action", tint = accentColor, modifier = Modifier.size(20.dp))
            }
        }
        IconButton(onClick = onSave, modifier = Modifier.testTag("editor_save_btn")) {
            Icon(Icons.Default.Save, contentDescription = "Save Document", tint = colors.onSurface, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onExport, modifier = Modifier.testTag("editor_export_btn")) {
            Icon(Icons.Default.IosShare, contentDescription = "Export or Share", tint = accentColor, modifier = Modifier.size(20.dp))
        }
    }
}

// ============================================================================
// HOME BOTTOM-RIGHT `+` GLOSSY ROLL-UP CREATION MENU (WORD, EXCEL, PPT)
// ============================================================================

// Floating glossy translucent roll-up menu anchored above the Home bottom-right `+` FAB
@Composable
fun BoxScope.HomeCreateRollupOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onCreateDoc: () -> Unit,
    onCreateSheet: () -> Unit,
    onCreateSlide: () -> Unit,
    onImportFile: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val (glassSurface, glassRim) = rememberGlassBrushes(colors.primary)

    // Tap-outside translucent scrim
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(130)),
        exit = fadeOut(tween(110))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDark) 0.32f else 0.16f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    // Roll-up card hovering cleanly above the bottom-right `+` button without shifting Home content
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(220, easing = EmphasizedDecelerate)) { it / 3 } +
            scaleIn(tween(220, easing = EmphasizedDecelerate), initialScale = 0.94f) +
            fadeIn(tween(180)),
        exit = slideOutVertically(tween(150, easing = EmphasizedAccelerate)) { it / 3 } +
            scaleOut(tween(150, easing = EmphasizedAccelerate), targetScale = 0.95f) +
            fadeOut(tween(120)),
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 84.dp)
    ) {
        Column(
            modifier = Modifier
                .width(232.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(glassSurface)
                .border(1.2.dp, glassRim, RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CREATE NEW",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
            RollupCreateItem(
                title = "Word Document",
                subtitle = ".docx • Rich Writer",
                icon = Icons.Default.Description,
                accent = OfficeTokens.DocBlue,
                tag = "rollup_create_word",
                onClick = { onDismiss(); onCreateDoc() }
            )
            RollupCreateItem(
                title = "Excel Workbook",
                subtitle = ".xlsx • 190+ Excel 2021 Formulas",
                icon = Icons.Default.TableChart,
                accent = OfficeTokens.SheetGreen,
                tag = "rollup_create_excel",
                onClick = { onDismiss(); onCreateSheet() }
            )
            RollupCreateItem(
                title = "PowerPoint PPT",
                subtitle = ".pptx • 16:9 Slides",
                icon = Icons.Default.Slideshow,
                accent = OfficeTokens.SlideOrange,
                tag = "rollup_create_ppt",
                onClick = { onDismiss(); onCreateSlide() }
            )
            HorizontalDivider(color = colors.outline.copy(alpha = 0.3f))
            RollupCreateItem(
                title = "Import File",
                subtitle = "Open from device",
                icon = Icons.Default.UploadFile,
                accent = colors.primary,
                tag = "rollup_import_file",
                onClick = { onDismiss(); onImportFile() }
            )
        }
    }
}

@Composable
private fun RollupCreateItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = colors.onSurface, maxLines = 1)
            Text(subtitle, fontSize = 10.sp, color = colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

// ============================================================================
// GLOSSY TRANSLUCENT FLOATING ROLL-UP SUBMENU + WPS BOTTOM-LEFT WINDOW STACK
// ============================================================================

// Hosts the stable editor canvas beneath:
// 1) WPS-style bottom-left Roll-Up Window Switcher (Active Windows stacked above Home 🏠 at the bottom)
// 2) Authentic MS Office Ribbon Titles (Home, Insert, Layout/Formulas/Design, etc.) with glossy translucent roll-up submenus
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlayThumbRibbonHost(
    modifier: Modifier = Modifier,
    tabs: List<Pair<String, ImageVector>>,
    selectedTabIndex: Int,
    isMenuOpen: Boolean,
    accentColor: Color,
    openTabs: List<OpenTab>,
    activeTabId: String?,
    onGoHome: () -> Unit,
    onSelectOpenTab: (String) -> Unit,
    onCloseOpenTab: (String) -> Unit,
    onQuickCreateTab: (OfficeFileType) -> Unit,
    onSelectTab: (Int) -> Unit,
    onDismissMenu: () -> Unit,
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onRedo: (() -> Unit)? = null,
    hideBottomDockWhenImeVisible: Boolean = false,
    bottomAccessoryBar: (@Composable () -> Unit)? = null,
    mainCanvas: @Composable BoxScope.() -> Unit,
    rollupMenuContent: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val (glassSurfaceBrush, glassRimBrush) = rememberGlassBrushes(accentColor)
    val isImeVisible = WindowInsets.isImeVisible

    // Independent toggle for the WPS bottom-left Window Switcher roll-up stack
    var windowSwitcherOpen by remember { mutableStateOf(false) }
    val anyOverlayOpen = isMenuOpen || windowSwitcherOpen

    Column(modifier = modifier.fillMaxSize()) {
        // Stable full-height canvas container — neither Ribbon Roll-Up nor Window Switcher shrinks or reflows the pane
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            mainCanvas()

            // Floating bottom-right glossy Undo / Redo thumb capsule (always reachable on right side)
            if (onUndo != null && onRedo != null) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !anyOverlayOpen,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(100)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 10.dp, bottom = 10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(glassSurfaceBrush)
                            .border(1.1.dp, glassRimBrush, CircleShape)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            modifier = Modifier.testTag("editor_undo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canUndo) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.34f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(18.dp)
                                .background(colors.outline.copy(alpha = 0.35f))
                        )
                        IconButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            modifier = Modifier.testTag("editor_redo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canRedo) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.34f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Subtle tap-outside dismiss scrim hovering over the editor canvas
            androidx.compose.animation.AnimatedVisibility(
                visible = anyOverlayOpen,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(100))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (isDark) 0.26f else 0.14f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                windowSwitcherOpen = false
                                onDismissMenu()
                            }
                        )
                )
            }

            // 1) WPS-STYLE BOTTOM-LEFT ROLL-UP WINDOW STACK (Active Windows above, 🏠 Home at bottom-most)
            androidx.compose.animation.AnimatedVisibility(
                visible = windowSwitcherOpen,
                enter = slideInVertically(tween(220, easing = EmphasizedDecelerate)) { it / 3 } +
                    scaleIn(tween(220, easing = EmphasizedDecelerate), initialScale = 0.95f) +
                    fadeIn(tween(170)),
                exit = slideOutVertically(tween(150, easing = EmphasizedAccelerate)) { it / 3 } +
                    scaleOut(tween(150, easing = EmphasizedAccelerate), targetScale = 0.96f) +
                    fadeOut(tween(120)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, end = 24.dp, bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 248.dp, max = 310.dp)
                        .heightIn(max = 370.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(glassSurfaceBrush)
                        .border(1.2.dp, glassRimBrush, RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Quick-create row at top of Window Stack (+W, +X, +P)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "OPEN WINDOWS (${openTabs.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiniQuickNewPill("W", OfficeTokens.DocBlue) {
                                windowSwitcherOpen = false
                                onQuickCreateTab(OfficeFileType.DOC)
                            }
                            MiniQuickNewPill("X", OfficeTokens.SheetGreen) {
                                windowSwitcherOpen = false
                                onQuickCreateTab(OfficeFileType.SHEET)
                            }
                            MiniQuickNewPill("P", OfficeTokens.SlideOrange) {
                                windowSwitcherOpen = false
                                onQuickCreateTab(OfficeFileType.SLIDE)
                            }
                        }
                    }

                    // Active Open Document Windows stacked vertically right above Home
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        openTabs.forEach { win ->
                            val isCurrent = win.tabId == activeTabId
                            val winAccent = suiteAccentColor(win.type)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(
                                        if (isCurrent) winAccent.copy(alpha = 0.22f)
                                        else colors.surfaceVariant.copy(alpha = 0.68f)
                                    )
                                    .border(
                                        width = if (isCurrent) 1.3.dp else 1.dp,
                                        color = if (isCurrent) winAccent else colors.outline.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(13.dp)
                                    )
                                    .clickable {
                                        windowSwitcherOpen = false
                                        onSelectOpenTab(win.tabId)
                                    }
                                    .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                                    .testTag("window_stack_tab_${win.tabId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = suiteIcon(win.type),
                                    contentDescription = win.type.displayName,
                                    tint = winAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = win.fileEntry.title,
                                        fontSize = 12.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = win.type.shortBadge + if (win.isDirty) " • Edited" else " • Saved",
                                        fontSize = 10.sp,
                                        color = if (isCurrent) winAccent else colors.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = { onCloseOpenTab(win.tabId) },
                                    modifier = Modifier.testTag("window_close_${win.tabId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close ${win.fileEntry.title}",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.35f))

                    // Bottom-most anchored item: 🏠 Home (WPS style — fastest thumb reach!)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.primary.copy(alpha = 0.18f))
                            .border(1.dp, colors.primary.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .clickable {
                                windowSwitcherOpen = false
                                onGoHome()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("window_switcher_home_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Go to Home",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Home",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "All Files",
                            fontSize = 11.sp,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 2) FLOATING GLOSSY TRANSLUCENT MS OFFICE ROLL-UP RIBBON PANEL
            androidx.compose.animation.AnimatedVisibility(
                visible = isMenuOpen,
                enter = slideInVertically(tween(210, easing = EmphasizedDecelerate)) { it / 3 } +
                    scaleIn(tween(210, easing = EmphasizedDecelerate), initialScale = 0.96f) +
                    fadeIn(tween(160)),
                exit = slideOutVertically(tween(145, easing = EmphasizedAccelerate)) { it / 3 } +
                    scaleOut(tween(145, easing = EmphasizedAccelerate), targetScale = 0.96f) +
                    fadeOut(tween(115)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .heightIn(max = 380.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(glassSurfaceBrush)
                        .border(1.2.dp, glassRimBrush, RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    // Compact glossy header strip showing active MS Office Ribbon title & roll-down button
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val activePair = tabs.getOrNull(selectedTabIndex)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (activePair != null) {
                                Icon(activePair.second, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                Text(
                                    text = activePair.first,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colors.onSurface
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.16f))
                                .clickable(onClick = onDismissMenu)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Close", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accentColor)
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close Ribbon", tint = accentColor, modifier = Modifier.size(16.dp))
                        }
                    }

                    // Vertically scrollable dynamic multi-column grid content — ZERO horizontal scroll lag
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = rollupMenuContent
                    )
                }
            }
        }

        // Bottom IME-aware stack: optional keyboard-attached accessory (Excel Formula Bar + Autocomplete)
        // plus the Fixed Compact Bottom Thumb-Zone Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            bottomAccessoryBar?.invoke()

            val showRibbonDock = !(hideBottomDockWhenImeVisible && isImeVisible)
            AnimatedVisibility(
                visible = showRibbonDock,
                enter = expandVertically(tween(200, easing = EmphasizedDecelerate)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(150, easing = EmphasizedAccelerate)) + fadeOut(tween(110))
            ) {
                // Fixed Compact Bottom Thumb-Zone Dock:
                // [Bottom-Left Tab Switcher Icon (with badge)] | [MS Office Ribbon Titles: Home, Insert, Layout/Formulas/Design, ...]
                Surface(
                    color = colors.surface.copy(alpha = 0.97f),
                    tonalElevation = 8.dp,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = colors.outline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Far-Left WPS Window/Tab Switcher Button (rolls up Active Windows + 🏠 Home)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (windowSwitcherOpen) colors.primary.copy(alpha = 0.22f)
                                    else colors.surfaceVariant.copy(alpha = 0.72f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (windowSwitcherOpen) colors.primary else colors.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (!windowSwitcherOpen) onDismissMenu()
                                    windowSwitcherOpen = !windowSwitcherOpen
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("editor_window_switcher_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FilterNone,
                                        contentDescription = "Open Windows & Home",
                                        tint = if (windowSwitcherOpen) colors.primary else colors.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${openTabs.size}",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (windowSwitcherOpen) colors.primary else accentColor
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Tabs",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (windowSwitcherOpen) colors.primary else colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        // Subtle vertical hairline separating Window Switcher from MS Office Ribbon titles
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(30.dp)
                                .background(colors.outline.copy(alpha = 0.4f))
                        )

                        // Authentic MS Office Desktop Ribbon Titles
                        tabs.forEachIndexed { idx, (title, icon) ->
                            val active = isMenuOpen && idx == selectedTabIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(if (active) accentColor.copy(alpha = 0.20f) else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (active) accentColor.copy(alpha = 0.72f) else Color.Transparent,
                                        shape = RoundedCornerShape(13.dp)
                                    )
                                    .clickable {
                                        windowSwitcherOpen = false
                                        if (active) onDismissMenu() else onSelectTab(idx)
                                    }
                                    .padding(vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = title,
                                    tint = if (active) accentColor else colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = title,
                                    color = if (active) accentColor else colors.onSurfaceVariant,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip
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
private fun MiniQuickNewPill(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text("+$label", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = accent)
    }
}

// Section header label inside a glossy roll-up submenu
@Composable
fun SubmenuSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 2.dp, top = 1.dp)
    )
}

// Declarative descriptor for a single compact command cell inside the dynamic multi-column ribbon grid
data class RibbonAction(
    val label: String,
    val icon: ImageVector? = null,
    val glyph: String? = null,
    val accent: Color? = null,
    val active: Boolean = false,
    val colorDot: Color? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

// Dynamic adaptive column grid (4 to 8 columns) computed from real available container width (never fixed!)
// Keeps every option compact, breathable, and properly aligned without giant pills or cramped squishing
@Composable
fun SubmenuActionGrid(
    items: List<RibbonAction>,
    defaultAccent: Color = MaterialTheme.colorScheme.primary,
    minTileWidthDp: Float = 46f,
    maxColumns: Int = 8
) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gapDp = 3.dp
        val availableWidth = maxWidth.value
        // Compute dynamic column count from real width: ~6 on narrow phones, 7-8 on standard/large phones & tablets
        val dynamicCols = ((availableWidth + gapDp.value) / (minTileWidthDp + gapDp.value))
            .toInt()
            .coerceIn(4, maxColumns)
        val rows = items.chunked(dynamicCols)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gapDp)
                ) {
                    rowItems.forEach { action ->
                        CompactRibbonGridTile(
                            action = action,
                            accent = action.accent ?: defaultAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Trailing spacers preserve crisp column alignment across uneven final rows
                    val trailing = dynamicCols - rowItems.size
                    if (trailing > 0) {
                        repeat(trailing) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

// Compact vertical icon-above-label ribbon button sized comfortably for dynamic 4-to-8 column layouts
@Composable
private fun CompactRibbonGridTile(
    action: RibbonAction,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val contentAlpha = if (action.enabled) 1f else 0.36f
    val fgColor = (if (action.active) accent else colors.onSurface).copy(alpha = contentAlpha)

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    !action.enabled -> colors.surfaceVariant.copy(alpha = 0.35f)
                    action.active -> accent.copy(alpha = 0.22f)
                    else -> colors.surfaceVariant.copy(alpha = 0.65f)
                }
            )
            .border(
                width = if (action.active) 1.2.dp else 0.7.dp,
                color = if (action.active) accent else colors.outline.copy(alpha = 0.36f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        when {
            action.colorDot != null && action.colorDot != Color.Transparent -> {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(action.colorDot)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                )
            }
            action.icon != null -> {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = fgColor,
                    modifier = Modifier.size(17.dp)
                )
            }
            action.glyph != null -> {
                Text(
                    text = action.glyph,
                    color = fgColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = action.label,
            color = if (action.active) accent else colors.onSurfaceVariant.copy(alpha = contentAlpha),
            fontSize = 8.5.sp,
            lineHeight = 10.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = if (action.active) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// Compact wrapping grid for dialog chips and inline mini-toolbars
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmenuGrid(
    content: @Composable () -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        content()
    }
}

// Compact tactile chip button used inside dialogs and inline mini-toolbars (accessible 48dp touch target)
@Composable
fun SubmenuTile(
    label: String,
    icon: ImageVector? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    active: Boolean = false,
    colorDot: Color? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (active) accent.copy(alpha = 0.22f)
                else colors.surfaceVariant.copy(alpha = 0.70f)
            )
            .border(
                width = 1.dp,
                color = if (active) accent else colors.outline.copy(alpha = 0.42f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else colors.onSurface,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        if (colorDot != null && colorDot != Color.Transparent) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colorDot)
                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = if (active) accent else colors.onSurface,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

// Accessible 48dp touch-target compact icon toggle button
@Composable
fun RibbonToggleBtn(
    icon: ImageVector,
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.24f) else colors.surfaceVariant.copy(alpha = 0.70f))
            .border(1.dp, if (active) accent else colors.outline.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) accent else colors.onSurface,
            modifier = Modifier.size(18.dp)
        )
    }
}

// Horizontal swatch picker used in formatting dialogs across Docs, Sheets, and Slides
@Composable
fun ColorSwatchRow(
    selectedHex: String,
    allowClear: Boolean = true,
    onSelectHex: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (allowClear) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        width = if (selectedHex.isBlank()) 2.dp else 1.dp,
                        color = if (selectedHex.isBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    )
                    .clickable { onSelectHex("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FormatColorReset, contentDescription = "Reset Color", modifier = Modifier.size(16.dp))
            }
        }
        OfficeTokens.ColorPaletteHex.forEach { hex ->
            val selected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(OfficeTokens.parseHexColor(hex, Color.Gray))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                        shape = CircleShape
                    )
                    .clickable { onSelectHex(hex) }
            )
        }
    }
}

// Export dialog offering native OOXML (.docx, .xlsx, .pptx), CSV, and multi-page PDF export
@Composable
fun ExportDocumentDialog(
    type: OfficeFileType,
    title: String,
    onDismiss: () -> Unit,
    onExport: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Export \"$title\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Choose an export format compatible with Microsoft Office & Google Workspace:", style = MaterialTheme.typography.bodyMedium)
                val options = when (type) {
                    OfficeFileType.DOC -> listOf("DOCX" to "Microsoft Word (.docx)", "PDF" to "Multi-Page PDF (.pdf)")
                    OfficeFileType.SHEET -> listOf("XLSX" to "Microsoft Excel (.xlsx)", "CSV" to "Comma Separated (.csv)", "PDF" to "Tabular PDF (.pdf)")
                    OfficeFileType.SLIDE -> listOf("PPTX" to "Microsoft PowerPoint (.pptx)", "PDF" to "16:9 Slide Deck PDF (.pdf)")
                }
                options.forEach { (fmt, desc) ->
                    ElevatedCard(
                        onClick = { onExport(fmt); onDismiss() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.IosShare, contentDescription = null, tint = suiteAccentColor(type))
                            Spacer(Modifier.width(12.dp))
                            Text(desc, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
