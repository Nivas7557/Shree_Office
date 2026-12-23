package shree.office.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NoteAdd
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.rememberAdaptiveAccent
import shree.office.officesuite.WsSuiteApp
import shree.office.officesuite.WsTemplateThumbnail

// Returns the raw signature brand color for solid button fills (with white foreground ink)
fun suiteBrandColor(type: OfficeFileType): Color = when (type) {
    OfficeFileType.DOC -> OfficeTokens.DocBlue
    OfficeFileType.SHEET -> OfficeTokens.SheetGreen
    OfficeFileType.SLIDE -> OfficeTokens.SlideOrange
    OfficeFileType.PDF -> OfficeTokens.DangerRed
}

// Returns the high-contrast adaptive suite accent color for text, icons, and borders in both Dark and Light modes
@Composable
@ReadOnlyComposable
fun suiteAccentColor(type: OfficeFileType): Color =
    OfficeTokens.adaptiveAccent(suiteBrandColor(type), LocalCrystalTheme.current.isDark)

// Returns the primary Material Symbol icon for a given office suite file type
fun suiteIcon(type: OfficeFileType): ImageVector = when (type) {
    OfficeFileType.DOC -> Icons.Default.Description
    OfficeFileType.SHEET -> Icons.Default.TableChart
    OfficeFileType.SLIDE -> Icons.Default.Slideshow
    OfficeFileType.PDF -> Icons.Default.PictureAsPdf
}

// Memoized clear crystal surface & luminous rim brushes tied to the active palette (zero per-frame allocations)
@Composable
private fun rememberGlassBrushes(accentColor: Color): Pair<Brush, Brush> {
    val crystal = LocalCrystalTheme.current
    return remember(crystal.isDark, crystal.popoverBg, crystal.hairlineBorder, accentColor) {
        val topTint = crystal.popoverBg
        val bottomTint = if (crystal.isDark) Color(0xFF0C121E).copy(alpha = 0.98f) else Color(0xFFF6F9FC).copy(alpha = 0.98f)
        val surface = Brush.verticalGradient(listOf(topTint, bottomTint))
        val rim = Brush.verticalGradient(
            listOf(crystal.hairlineBorder, crystal.hairlineBorder)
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
    onExtraAction: (() -> Unit)? = null,
    secondaryActionIcon: ImageVector? = null,
    secondaryActionDesc: String? = null,
    secondaryActionTestTag: String = "editor_secondary_btn",
    secondaryActionActive: Boolean = false,
    onSecondaryAction: (() -> Unit)? = null,
    secondaryActionMenu: (@Composable () -> Unit)? = null,
    ribbonModeBadge: String? = null,
    onOpenRibbonSettings: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = rememberAdaptiveAccent(accentColor)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(crystal.dockBg)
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
                color = resolvedAccent,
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
        if (secondaryActionIcon != null && onSecondaryAction != null) {
            Box(contentAlignment = Alignment.Center) {
                IconButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (secondaryActionActive) resolvedAccent.copy(alpha = 0.16f) else Color.Transparent)
                        .then(
                            if (secondaryActionActive) {
                                Modifier.border(0.8.dp, resolvedAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            } else Modifier
                        )
                        .testTag(secondaryActionTestTag)
                ) {
                    Icon(
                        secondaryActionIcon,
                        contentDescription = secondaryActionDesc ?: "Secondary Action",
                        tint = if (secondaryActionActive) resolvedAccent else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                secondaryActionMenu?.invoke()
            }
        }
        if (onOpenRibbonSettings != null) {
            IconButton(
                onClick = onOpenRibbonSettings,
                modifier = Modifier.testTag("editor_ribbon_settings_btn")
            ) {
                Icon(
                    Icons.Default.Tune,
                    contentDescription = "Ribbon & Workspace Settings${ribbonModeBadge?.let { " ($it)" } ?: ""}",
                    tint = resolvedAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (extraActionIcon != null && onExtraAction != null) {
            IconButton(onClick = onExtraAction, modifier = Modifier.testTag("editor_extra_btn")) {
                Icon(extraActionIcon, contentDescription = extraActionDesc ?: "Action", tint = resolvedAccent, modifier = Modifier.size(20.dp))
            }
        }
        IconButton(onClick = onSave, modifier = Modifier.testTag("editor_save_btn")) {
            Icon(Icons.Default.Save, contentDescription = "Save Document", tint = colors.onSurface, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onExport, modifier = Modifier.testTag("editor_export_btn")) {
            Icon(Icons.Default.IosShare, contentDescription = "Export or Share", tint = resolvedAccent, modifier = Modifier.size(20.dp))
        }
    }
}

// ============================================================================
// HOME BOTTOM-RIGHT `+` GLOSSY ROLL-UP CREATION MENU (WORD, EXCEL, PPT)
// ============================================================================

// Floating rounded creation sheet anchored seamlessly above the bottom studio dock (matches dock width & margins)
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
    val crystal = LocalCrystalTheme.current
    val isDark = crystal.isDark

    // Soft scrim dims the file list cleanly without harsh clipping
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)),
        exit = fadeOut(tween(130))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(crystal.scrimColor(if (isDark) 0.52f else 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )
    }

    // Symmetrical rounded sheet rising directly above the floating bottom dock
    AnimatedVisibility(
        visible = visible,
        enter = MotionTokens.rollupEnter(pivotY = 1f, pivotX = 0.5f),
        exit = MotionTokens.rollupExit(pivotY = 1f, pivotX = 0.5f),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 74.dp)
            .gpuAcceleratedLayer()
    ) {
        val sheetShape = RoundedCornerShape(28.dp)
        Surface(
            shape = sheetShape,
            color = crystal.popoverBg,
            tonalElevation = 0.dp,
            shadowElevation = if (isDark) 18.dp else 14.dp,
            border = androidx.compose.foundation.BorderStroke(
                width = 0.75.dp,
                color = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.08f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Subtle grab handle & minimal header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(colors.onSurfaceVariant.copy(alpha = 0.28f))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Create New",
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Blank document or open from device",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                // Balanced 3-column suite tile grid (clean tonal wash, zero heavy nested boxes)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreateSuiteGridTile(
                        title = "Word",
                        ext = ".docx",
                        icon = Icons.Default.Description,
                        accent = OfficeTokens.DocBlue,
                        tag = "rollup_create_word",
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onCreateDoc() }
                    )
                    CreateSuiteGridTile(
                        title = "Excel",
                        ext = ".xlsx",
                        icon = Icons.Default.TableChart,
                        accent = OfficeTokens.SheetGreen,
                        tag = "rollup_create_excel",
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onCreateSheet() }
                    )
                    CreateSuiteGridTile(
                        title = "PowerPoint",
                        ext = ".pptx",
                        icon = Icons.Default.Slideshow,
                        accent = OfficeTokens.SlideOrange,
                        tag = "rollup_create_ppt",
                        modifier = Modifier.weight(1f),
                        onClick = { onDismiss(); onCreateSlide() }
                    )
                }

                HorizontalDivider(
                    thickness = 0.55.dp,
                    color = crystal.hairlineBorder.copy(alpha = 0.7f)
                )

                // Clean borderless Import row anchored at the bottom
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .springPressScale(pressedScale = 0.98f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.primary.copy(alpha = if (isDark) 0.12f else 0.08f))
                        .clickable { onDismiss(); onImportFile() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("rollup_import_file"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Import from Device",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Import from Device",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "DOCX, XLSX, PPTX, or PDF",
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

// Single tactile vertical tile inside the 3-column Create New sheet (no clunky outer border box)
@Composable
private fun CreateSuiteGridTile(
    title: String,
    ext: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = OfficeTokens.adaptiveAccent(accent, crystal.isDark)
    val tileFill = if (crystal.isDark) {
        resolvedAccent.copy(alpha = 0.11f)
    } else {
        resolvedAccent.copy(alpha = 0.08f)
    }
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .springPressScale(pressedScale = 0.94f)
            .clip(RoundedCornerShape(20.dp))
            .background(tileFill)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (crystal.isDark) 0.92f else 0.95f),
                            accent.copy(alpha = if (crystal.isDark) 0.72f else 0.80f)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = colors.onSurface,
                maxLines = 1
            )
            Text(
                text = ext,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = resolvedAccent,
                maxLines = 1
            )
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
    statusBarText: String? = null,
    statusTrailingActions: (@Composable RowScope.() -> Unit)? = null,
    hideFloatingStatusBar: Boolean = false,
    hideBottomDockWhenImeVisible: Boolean = false,
    bottomAccessoryBar: (@Composable () -> Unit)? = null,
    topChrome: (@Composable (windowSwitcherOpen: Boolean, onToggleWindowSwitcher: () -> Unit) -> Unit)? = null,
    bottomRibbonOverride: (@Composable (windowSwitcherOpen: Boolean, onToggleWindowSwitcher: () -> Unit) -> Unit)? = null,
    mainCanvas: @Composable BoxScope.() -> Unit,
    rollupMenuContent: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.5f
    val adaptiveAccent = rememberAdaptiveAccent(accentColor)
    val (glassSurfaceBrush, glassRimBrush) = rememberGlassBrushes(adaptiveAccent)
    val isImeVisible = WindowInsets.isImeVisible

    // Independent toggle for the WPS bottom-left Window Switcher roll-up stack
    var windowSwitcherOpen by remember { mutableStateOf(false) }
    val anyOverlayOpen = isMenuOpen || windowSwitcherOpen
    val toggleWindowSwitcher: () -> Unit = {
        if (!windowSwitcherOpen) onDismissMenu()
        windowSwitcherOpen = !windowSwitcherOpen
    }

    // Hardware Back dismisses open ribbon/window switcher overlays before leaving the editor
    BackHandler(enabled = anyOverlayOpen) {
        if (windowSwitcherOpen) windowSwitcherOpen = false
        if (isMenuOpen) onDismissMenu()
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Optional OfficeSuite Desktop TOP Ribbon + Formula Bar above the canvas
        topChrome?.invoke(windowSwitcherOpen, toggleWindowSwitcher)

        // Stable full-height canvas container — neither Ribbon Roll-Up nor Window Switcher shrinks or reflows the pane
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            mainCanvas()

            val hasUndoRedo = onUndo != null && onRedo != null
            val showFloatingStatusText = !hideFloatingStatusBar && !statusBarText.isNullOrBlank()
            val showFloatingTrailing = !hideFloatingStatusBar && statusTrailingActions != null
            val hasStatusStrip = showFloatingStatusText || showFloatingTrailing || hasUndoRedo

            // Pure transparent floating bottom thumb cluster — ZERO solid pill slabs blocking the workspace!
            if (hasStatusStrip) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !anyOverlayOpen && !(hideBottomDockWhenImeVisible && isImeVisible),
                    enter = MotionTokens.floatingPillEnter(),
                    exit = MotionTokens.floatingPillExit(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .gpuAcceleratedLayer()
                ) {
                    val shadowColor = if (isDark) Color.Black.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.92f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: bare floating status text with crisp readability shadow (no opaque pill slab!)
                        if (showFloatingStatusText && !statusBarText.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = 8.dp, bottom = 6.dp)
                            ) {
                                Text(
                                    text = statusBarText,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF0F172A).copy(alpha = 0.90f),
                                    style = LocalTextStyle.current.copy(
                                        shadow = androidx.compose.ui.graphics.Shadow(
                                            color = shadowColor,
                                            offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                                            blurRadius = 6f
                                        )
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("editor_bottom_status_text")
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }

                        // Right: sleek single-border frosted floating controls (clean, compact, readable on any background)
                        val crystalPill = LocalCrystalTheme.current
                        val pillFill = crystalPill.popoverBg.copy(alpha = if (isDark) 0.88f else 0.92f)
                        val pillBorder = if (isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF0F172A).copy(alpha = 0.14f)
                        val pillIconTint = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (hasUndoRedo) {
                                Column(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pillFill)
                                        .border(0.75.dp, pillBorder, CircleShape),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconButton(
                                        onClick = onUndo!!,
                                        enabled = canUndo,
                                        modifier = Modifier.testTag("editor_undo_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = "Undo",
                                            tint = if (canUndo) pillIconTint else pillIconTint.copy(alpha = 0.30f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(0.6.dp)
                                            .background(pillBorder)
                                    )
                                    IconButton(
                                        onClick = onRedo!!,
                                        enabled = canRedo,
                                        modifier = Modifier.testTag("editor_redo_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Redo,
                                            contentDescription = "Redo",
                                            tint = if (canRedo) pillIconTint else pillIconTint.copy(alpha = 0.30f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (showFloatingTrailing) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pillFill)
                                        .border(0.75.dp, pillBorder, CircleShape)
                                        .padding(horizontal = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                    content = statusTrailingActions
                                )
                            }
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

            // 1) WPS-STYLE BOTTOM-LEFT ROLL-UP WINDOW STACK (Active Windows above, Home at bottom-most)
            androidx.compose.animation.AnimatedVisibility(
                visible = windowSwitcherOpen,
                enter = MotionTokens.rollupEnter(pivotY = 1f),
                exit = MotionTokens.rollupExit(pivotY = 1f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, end = 24.dp, bottom = 8.dp)
                    .gpuAcceleratedLayer()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .widthIn(min = 236.dp, max = 340.dp)
                        .heightIn(max = 380.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(glassSurfaceBrush)
                        .border(0.9.dp, glassRimBrush, RoundedCornerShape(22.dp))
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

            // 2) FLOATING CLEAR CRYSTAL MS OFFICE ROLL-UP RIBBON PANEL (%-based height & width!)
            androidx.compose.animation.AnimatedVisibility(
                visible = isMenuOpen,
                enter = MotionTokens.rollupEnter(pivotY = 1f),
                exit = MotionTokens.rollupExit(pivotY = 1f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .gpuAcceleratedLayer()
            ) {
                BoxWithConstraints(contentAlignment = Alignment.BottomCenter) {
                    val imeCompact = hideBottomDockWhenImeVisible && isImeVisible
                    val dynamicMaxH = if (imeCompact) {
                        (maxHeight * 0.36f).coerceIn(170.dp, 260.dp)
                    } else {
                        (maxHeight * 0.56f).coerceIn(240.dp, 420.dp)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                            .heightIn(max = dynamicMaxH)
                            .clip(RoundedCornerShape(12.dp))
                            .background(glassSurfaceBrush)
                            .border(0.7.dp, glassRimBrush, RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(horizontal = 8.dp, vertical = if (imeCompact) 5.dp else 8.dp)
                    ) {
                    // Compact glossy header strip showing active MS Office Ribbon title & roll-down button
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = if (imeCompact) 4.dp else 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val activePair = tabs.getOrNull(selectedTabIndex)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (activePair != null) {
                                Icon(activePair.second, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                                Text(
                                    text = activePair.first,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (imeCompact) 12.sp else 13.sp,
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

                    // When soft keyboard hides the bottom Ribbon dock, render a sleek compact Ribbon Tab capsule strip inside the roll-up
                    if (imeCompact && tabs.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            tabs.forEachIndexed { idx, (tabTitle, tabIcon) ->
                                val isSel = idx == selectedTabIndex
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(if (isSel) adaptiveAccent.copy(alpha = 0.22f) else colors.surfaceVariant.copy(alpha = 0.40f))
                                        .border(
                                            width = if (isSel) 1.dp else 0.7.dp,
                                            color = if (isSel) adaptiveAccent else colors.outline.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        )
                                        .clickable { onSelectTab(idx) }
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                        .testTag("ime_ribbon_tab_chip_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = tabTitle,
                                        tint = if (isSel) adaptiveAccent else colors.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = tabTitle,
                                        fontSize = 10.5.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) adaptiveAccent else colors.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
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
            if (bottomRibbonOverride != null) {
                bottomRibbonOverride.invoke(windowSwitcherOpen, toggleWindowSwitcher)
            } else if (topChrome == null) {
            AnimatedVisibility(
                visible = showRibbonDock,
                enter = MotionTokens.dockEnter(),
                exit = MotionTokens.dockExit()
            ) {
                // Fixed Compact Bottom Thumb-Zone Dock:
                // [Bottom-Left Tab Switcher Icon (with badge)] | [MS Office Ribbon Titles: Home, Insert, Layout/Formulas/Design, ...]
                val crystalDock = LocalCrystalTheme.current
                Surface(
                    color = crystalDock.dockBg,
                    tonalElevation = 0.dp,
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 0.85.dp,
                            color = crystalDock.hairlineBorder,
                            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Far-Left WPS Window/Tab Switcher Button (transparent glass — rolls up Active Windows + Home)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Transparent)
                                .then(
                                    if (windowSwitcherOpen) Modifier.border(0.85.dp, colors.primary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                    else Modifier
                                )
                                .clickable {
                                    if (!windowSwitcherOpen) onDismissMenu()
                                    windowSwitcherOpen = !windowSwitcherOpen
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("editor_window_switcher_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterNone,
                                        contentDescription = "Open Windows & Home",
                                        tint = if (windowSwitcherOpen) colors.primary else colors.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (windowSwitcherOpen) colors.primary else adaptiveAccent.copy(alpha = 0.20f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${openTabs.size}",
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (windowSwitcherOpen) OfficeTokens.contrastInkOn(colors.primary) else adaptiveAccent,
                                            maxLines = 1
                                        )
                                    }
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

                        // Authentic MS Office Desktop Ribbon Titles (smooth horizontal scroll when > 5 tabs so all full MS Office tabs stay crisp!)
                        if (tabs.size <= 5) {
                            tabs.forEachIndexed { idx, (title, icon) ->
                                val active = isMenuOpen && idx == selectedTabIndex
                                RibbonDockTabItem(
                                    title = title,
                                    icon = icon,
                                    active = active,
                                    accentColor = adaptiveAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        windowSwitcherOpen = false
                                        if (active) onDismissMenu() else onSelectTab(idx)
                                    }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEachIndexed { idx, (title, icon) ->
                                    val active = isMenuOpen && idx == selectedTabIndex
                                    RibbonDockTabItem(
                                        title = title,
                                        icon = icon,
                                        active = active,
                                        accentColor = adaptiveAccent,
                                        modifier = Modifier.widthIn(min = 58.dp),
                                        onClick = {
                                            windowSwitcherOpen = false
                                            if (active) onDismissMenu() else onSelectTab(idx)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

// Compact reusable WPS Window/Tab Switcher badge chip for OfficeSuite ribbon tab strips
@Composable
fun OfficeSuiteTabsSwitcherChip(
    openTabCount: Int,
    accentColor: Color,
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val adaptiveAccent = rememberAdaptiveAccent(accentColor)
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(if (isOpen) adaptiveAccent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (isOpen) 0.85.dp else 0.dp,
                color = if (isOpen) adaptiveAccent.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag("editor_window_switcher_btn"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Default.FilterNone,
            contentDescription = "Open Windows & Home",
            tint = if (isOpen) adaptiveAccent else colors.onSurface,
            modifier = Modifier.size(14.dp)
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isOpen) adaptiveAccent else adaptiveAccent.copy(alpha = 0.20f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$openTabCount",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isOpen) OfficeTokens.contrastInkOn(adaptiveAccent) else adaptiveAccent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RibbonDockTabItem(
    title: String,
    icon: ImageVector,
    active: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Transparent)
            .then(
                if (active) Modifier.border(0.85.dp, accentColor.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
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
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MiniQuickNewPill(label: String, accent: Color, onClick: () -> Unit) {
    val adaptiveAccent = rememberAdaptiveAccent(accent)
    // Reserve full 48dp touch target around the compact visual pill
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(adaptiveAccent.copy(alpha = 0.20f))
                .border(1.dp, adaptiveAccent.copy(alpha = 0.6f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("+$label", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = adaptiveAccent)
        }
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

// Declarative descriptor for a single compact command cell inside the dynamic multi-column ribbon grid.
// When bubbleOptions is supplied, tapping pops open a dynamic glossy speech-bubble popover right at the tile!
data class RibbonAction(
    val label: String,
    val icon: ImageVector? = null,
    val glyph: String? = null,
    val accent: Color? = null,
    val active: Boolean = false,
    val colorDot: Color? = null,
    val enabled: Boolean = true,
    val bubbleTitle: String? = null,
    val bubbleOptions: List<BubbleOption>? = null,
    val bubbleLayout: BubbleLayoutMode = BubbleLayoutMode.COMPACT_LIST,
    val onClick: () -> Unit = {}
)

// Dynamic adaptive column grid (4 to 8 columns) computed from real available container width (never fixed!)
// Keeps every option compact, breathable, and properly aligned without giant pills or cramped squishing
@Composable
fun SubmenuActionGrid(
    items: List<RibbonAction>,
    defaultAccent: Color = MaterialTheme.colorScheme.primary,
    minTileWidthDp: Float = 54f,
    maxColumns: Int = 7
) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gapDp = 5.dp
        val availableWidth = maxWidth.value
        // Compute clean adaptive column count so labels & icons always breathe without crowding
        val dynamicCols = ((availableWidth + gapDp.value) / (minTileWidthDp + gapDp.value))
            .toInt()
            .coerceIn(4, maxColumns)
        val rows = items.chunked(dynamicCols)

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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

// Authentic MS Office Ribbon Group model with subtle vertical divider and bottom group caption
data class RibbonUiGroup(
    val name: String,
    val items: List<RibbonAction>
)

// Horizontal MS Office-style grouped ribbon strip with clean vertical dividers and bottom group labels.
// Zero double borders — crisp translucent tiles inside the roll-up glass surface.
@Composable
fun GroupedRibbonStrip(
    groups: List<RibbonUiGroup>,
    defaultAccent: Color = MaterialTheme.colorScheme.primary
) {
    val nonEmpty = remember(groups) { groups.filter { it.items.isNotEmpty() } }
    if (nonEmpty.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        nonEmpty.forEachIndexed { idx, group ->
            if (idx > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .width(1.dp)
                        .height(66.dp)
                        .background(crystal.hairlineBorder.copy(alpha = 0.7f))
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    group.items.forEach { action ->
                        CompactRibbonGridTile(
                            action = action,
                            accent = action.accent ?: defaultAccent,
                            modifier = Modifier.width(56.dp)
                        )
                    }
                }
                Text(
                    text = group.name,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// Clean borderless-by-default icon-above-label tile (single accent ring only when active)
// to eliminate double-border noise inside translucent glass ribbon sheets.
@Composable
private fun CompactRibbonGridTile(
    action: RibbonAction,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val adaptiveAccent = rememberAdaptiveAccent(accent)
    val contentAlpha = if (action.enabled) 1f else 0.36f
    val hasBubble = !action.bubbleOptions.isNullOrEmpty()
    var bubbleOpen by remember { mutableStateOf(false) }
    val isHighlighted = action.active || bubbleOpen
    val fgColor = (if (isHighlighted) adaptiveAccent else colors.onSurface).copy(alpha = contentAlpha)

    val crystal = LocalCrystalTheme.current
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    when {
                        !action.enabled -> Color.Transparent
                        isHighlighted -> adaptiveAccent.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)
                        else -> if (crystal.isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF0F172A).copy(alpha = 0.038f)
                    }
                )
                .then(
                    if (isHighlighted) {
                        Modifier.border(1.dp, adaptiveAccent.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                    } else Modifier
                )
                .clickable(enabled = action.enabled) {
                    if (hasBubble) bubbleOpen = true else action.onClick()
                }
                .padding(horizontal = 3.dp, vertical = 6.dp),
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
                text = if (hasBubble) "${action.label}▾" else action.label,
                color = if (isHighlighted) adaptiveAccent else colors.onSurfaceVariant.copy(alpha = contentAlpha),
                fontSize = 8.5.sp,
                lineHeight = 10.sp,
                letterSpacing = (-0.2).sp,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (hasBubble) {
            ContextualBubbleMenu(
                expanded = bubbleOpen,
                onDismissRequest = { bubbleOpen = false },
                title = action.bubbleTitle ?: action.label,
                options = action.bubbleOptions.orEmpty(),
                accentColor = adaptiveAccent,
                direction = BubbleDirection.AUTO,
                layoutMode = action.bubbleLayout
            )
        }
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
    val crystal = LocalCrystalTheme.current
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (active) accent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f)
                else crystal.cardBg
            )
            .border(
                width = if (active) 1.dp else 0.6.dp,
                color = if (active) accent.copy(alpha = 0.70f) else crystal.hairlineBorder,
                shape = RoundedCornerShape(11.dp)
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
    val crystal = LocalCrystalTheme.current
    val adaptiveAccent = rememberAdaptiveAccent(accent)
    // Maintain 48dp interactive target while keeping the visual button tile 38dp
    Box(
        modifier = Modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (active) adaptiveAccent.copy(alpha = if (crystal.isDark) 0.24f else 0.16f) else crystal.cardBg)
                .border(if (active) 1.dp else 0.6.dp, if (active) adaptiveAccent.copy(alpha = 0.7f) else crystal.hairlineBorder, RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = if (active) adaptiveAccent else colors.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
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
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (allowClear) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectHex("") },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = if (selectedHex.isBlank()) 2.dp else 1.dp,
                            color = if (selectedHex.isBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.FormatColorReset, contentDescription = "Reset Color", modifier = Modifier.size(16.dp))
                }
            }
        }
        OfficeTokens.ColorPaletteHex.forEach { hex ->
            val selected = selectedHex.equals(hex, ignoreCase = true)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelectHex(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(OfficeTokens.parseHexColor(hex, Color.Gray))
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                )
            }
        }
    }
}

// Authentic MS Office "File" Ribbon Backstage panel shared seamlessly across Word, Excel, and PowerPoint
@Composable
fun FileBackstageRibbonContent(
    tab: OpenTab,
    accentColor: Color,
    liveStatsSummary: String,
    onSave: () -> Unit,
    onSaveCopy: () -> Unit,
    onExportPdfShare: () -> Unit,
    onSavePdfToDevice: () -> Unit,
    onExportNative: () -> Unit,
    onExportCsv: (() -> Unit)? = null,
    onOpenExportDialog: () -> Unit,
    onRenameClick: () -> Unit,
    onPropertiesClick: () -> Unit,
    onNewSameType: () -> Unit,
    onLocalShare: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    onCloseTab: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val resolvedAccent = rememberAdaptiveAccent(accentColor)
    val greenAccent = rememberAdaptiveAccent(OfficeTokens.SheetGreen)
    val nativeExtLabel = ".${tab.type.ooxmlExt}"

    // Compact live document summary banner inside File Backstage
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(resolvedAccent.copy(alpha = 0.12f))
            .border(1.dp, resolvedAccent.copy(alpha = 0.36f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(suiteIcon(tab.type), contentDescription = null, tint = resolvedAccent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.fileEntry.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${tab.fileEntry.relativeFolder} • $liveStatsSummary",
                fontSize = 10.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (tab.isDirty) OfficeTokens.FolderAmber.copy(alpha = 0.2f) else greenAccent.copy(alpha = 0.2f))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = if (tab.isDirty) "Edited" else "Saved",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (tab.isDirty) OfficeTokens.FolderAmber else greenAccent
            )
        }
    }

    SubmenuSectionLabel("Save, Print, PDF Convert & Export")
    SubmenuActionGrid(
        defaultAccent = accentColor,
        items = buildList {
            add(RibbonAction("Save", Icons.Default.Save) { onSave() })
            add(RibbonAction("Save Copy", Icons.Default.FileCopy) { onSaveCopy() })
            if (onPrintClick != null) {
                add(RibbonAction("Print", Icons.Default.Print, accent = accentColor) { onPrintClick() })
            }
            add(RibbonAction("To PDF", Icons.Default.PictureAsPdf, accent = OfficeTokens.DangerRed) { onExportPdfShare() })
            add(RibbonAction("Save PDF", Icons.Default.Download, accent = OfficeTokens.DangerRed) { onSavePdfToDevice() })
            add(RibbonAction(nativeExtLabel.uppercase(), Icons.Default.IosShare) { onExportNative() })
            if (onExportCsv != null) {
                add(RibbonAction("CSV", Icons.Default.TableView) { onExportCsv() })
            }
            add(RibbonAction("Share...", Icons.Default.Share) { onOpenExportDialog() })
            if (onLocalShare != null) {
                add(RibbonAction("Wi-Fi Share", Icons.Default.WifiTethering, accent = OfficeTokens.SheetGreen) { onLocalShare() })
            }
            add(RibbonAction("Rename", Icons.Default.DriveFileRenameOutline) { onRenameClick() })
            add(RibbonAction("Info", Icons.Default.Info) { onPropertiesClick() })
            add(RibbonAction("New ${tab.type.shortBadge}", Icons.AutoMirrored.Filled.NoteAdd) { onNewSameType() })
            add(RibbonAction("Close", Icons.Default.Close, accent = OfficeTokens.DangerRed) { onCloseTab() })
        }
    )
}

// Document Info & Properties dialog opened from the File Backstage tab
@Composable
fun DocumentPropertiesDialog(
    tab: OpenTab,
    liveStatsSummary: String,
    onDismiss: () -> Unit
) {
    val sizeLabel = if (tab.fileEntry.sizeBytes < 1024) "${tab.fileEntry.sizeBytes} B" else "${tab.fileEntry.sizeBytes / 1024} KB"
    val modifiedStr = remember(tab.fileEntry.lastModified) {
        java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault())
            .format(java.util.Date(tab.fileEntry.lastModified))
    }
    val crystal = LocalCrystalTheme.current
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = crystal.popoverBg,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        title = { Text("Document Properties") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Title: ${tab.fileEntry.title}", fontWeight = FontWeight.Bold)
                Text("Format: ${tab.type.displayName} (.${tab.type.ooxmlExt})")
                Text("Folder: ${tab.fileEntry.relativeFolder}")
                Text("Size: $sizeLabel")
                Text("Modified: $modifiedStr")
                Text("Summary: $liveStatsSummary")
                Text("Status: ${if (tab.isDirty) "Unsaved changes pending auto-save" else "All changes saved"}")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

// Non-blocking hardware-accelerated floating pill shown during asynchronous PDF conversion
@Composable
fun BoxScope.PdfExportStatusOverlay(message: String?) {
    val colors = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = message != null,
        enter = MotionTokens.floatingPillEnter(),
        exit = MotionTokens.floatingPillExit(),
        modifier = Modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(top = 56.dp)
            .gpuAcceleratedLayer()
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.surface.copy(alpha = 0.95f))
                .border(1.2.dp, OfficeTokens.DangerRed.copy(alpha = 0.7f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = OfficeTokens.DangerRed
            )
            Text(
                text = message.orEmpty(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
        }
    }
}

// Sleek %-based crystal Export / Share floating panel (replaces chunky ElevatedCard AlertDialog)
@Composable
fun ExportDocumentDialog(
    type: OfficeFileType,
    title: String,
    onDismiss: () -> Unit,
    onExport: (String) -> Unit,
    onSavePdfAs: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 440.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(crystal.popoverBg)
                    .border(0.8.dp, crystal.specularRim, RoundedCornerShape(24.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Print, Export & Share", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = colors.onSurface)
                        Text(title, fontSize = 12.sp, color = suiteAccentColor(type), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                    }
                }
                if (onPrintClick != null) {
                    ExportCrystalOptionRow(
                        label = "Print Preview & Setup",
                        subtitle = "Margins, scaling, sheets, B&W, N-up & printer",
                        icon = Icons.Default.Print,
                        accent = suiteAccentColor(type),
                        onClick = { onDismiss(); onPrintClick() }
                    )
                }
                if (onSavePdfAs != null) {
                    ExportCrystalOptionRow(
                        label = "Save as PDF (.pdf)",
                        subtitle = "Save directly to device storage",
                        icon = Icons.Default.PictureAsPdf,
                        accent = OfficeTokens.DangerRed,
                        onClick = { onDismiss(); onSavePdfAs() }
                    )
                }
                val options = when (type) {
                    OfficeFileType.DOC -> listOf("PDF" to "Convert & Share PDF (.pdf)", "DOCX" to "Rich Document (.docx)")
                    OfficeFileType.SHEET -> listOf("PDF" to "Convert & Share PDF (.pdf)", "XLSX" to "Open Spreadsheet (.xlsx)", "CSV" to "Comma Separated (.csv)")
                    OfficeFileType.SLIDE -> listOf("PDF" to "Convert & Share Slides PDF (.pdf)", "PPTX" to "Presentation Deck (.pptx)")
                    OfficeFileType.PDF -> listOf("PDF" to "Share PDF (.pdf)")
                }
                options.forEach { (fmt, desc) ->
                    val accent = if (fmt == "PDF") OfficeTokens.DangerRed else suiteAccentColor(type)
                    ExportCrystalOptionRow(
                        label = desc,
                        subtitle = if (fmt == "PDF") "Multi-page crisp PDF" else "Share compatible $fmt file",
                        icon = if (fmt == "PDF") Icons.Default.PictureAsPdf else Icons.Default.IosShare,
                        accent = accent,
                        onClick = { onExport(fmt); onDismiss() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportCrystalOptionRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.11f))
            .border(0.65.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = colors.onSurface)
            Text(subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun TemplatesGalleryDialog(
    onDismiss: () -> Unit,
    onSelectTemplate: (OfficeTemplateItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    var selectedSuite by remember { mutableStateOf<OfficeFileType?>(null) }
    val filteredTemplates = remember(selectedSuite) {
        if (selectedSuite == null) OfficeTemplates.CATALOG else OfficeTemplates.CATALOG.filter { it.type == selectedSuite }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().testTag("templates_gallery_dialog"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxHeight * 0.78f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(crystal.popoverBg)
                    .border(0.8.dp, crystal.specularRim, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Starter Templates",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("templates_dialog_close_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TemplateFilterChip("All", selectedSuite == null, colors.primary) { selectedSuite = null }
                    OfficeFileType.entries.filter { it != OfficeFileType.PDF }.forEach { suite ->
                        TemplateFilterChip(suite.shortBadge, selectedSuite == suite, suiteAccentColor(suite)) {
                            selectedSuite = if (selectedSuite == suite) null else suite
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredTemplates, key = { it.id }) { tpl ->
                        val accent = suiteAccentColor(tpl.type)
                        val wsSuite = when (tpl.type) {
                            OfficeFileType.SHEET -> WsSuiteApp.SHEETS
                            OfficeFileType.SLIDE -> WsSuiteApp.SLIDES
                            else -> WsSuiteApp.WRITER
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onDismiss()
                                    onSelectTemplate(tpl)
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("template_item_${tpl.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WsTemplateThumbnail(
                                suite = wsSuite,
                                index = 1,
                                templateId = tpl.id,
                                modifier = Modifier
                                    .width(62.dp)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(7.dp))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(tpl.title, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = colors.onSurface)
                                    Text(
                                        text = tpl.badge,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(tpl.subtitle, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateFilterChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Text(
        text = label,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .crystalAuraSurface(shape = CircleShape, accent = accent, selected = selected)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}


