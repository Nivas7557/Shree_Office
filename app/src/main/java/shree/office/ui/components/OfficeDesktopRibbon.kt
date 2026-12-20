package shree.office.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.RibbonDockPosition
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.rememberAdaptiveAccent

// ============================================================================
// WORKSUITE-STYLE TWO-TIER DESKTOP OFFICE RIBBON ENGINE (Glossy Crystal UI)
// Supports both Top (Exact Desktop) & Bottom (Thumb Zone) hybrid docking!
// ============================================================================

// A single compact control rendered inside a stacked ribbon row or mini list
sealed interface RibbonCellControl {
    data class IconBtn(
        val action: RibbonAction,
        val widthDp: Dp = 28.dp
    ) : RibbonCellControl

    data class TextCombo(
        val label: String,
        val widthDp: Dp = 84.dp,
        val icon: ImageVector? = null,
        val enabled: Boolean = true,
        val bubbleTitle: String,
        val bubbleOptions: List<BubbleOption>,
        val accent: Color? = null,
        val testTag: String? = null
    ) : RibbonCellControl

    data class MiniAction(
        val action: RibbonAction,
        val showDropdownCaret: Boolean = false
    ) : RibbonCellControl

    data object MiniDivider : RibbonCellControl
}

// High-level slot inside a RibbonDeckGroup matching authentic MS Office / WorkSuite layouts
sealed interface RibbonDeckSlot {
    // Tall ~60dp hero button (Paste, PivotTable, Table, AutoSum, Margins, Orientation, Size, Sort, Filter, etc.)
    data class Hero(
        val action: RibbonAction,
        val minWidthDp: Dp = 50.dp
    ) : RibbonDeckSlot

    // Authentic 2-row stacked control block (Font picker + B/I/U/Color, Alignment top/mid/bot + L/C/R/Wrap/Merge, Number combo + $/%/,/.0)
    data class DualRow(
        val topRow: List<RibbonCellControl>,
        val bottomRow: List<RibbonCellControl>
    ) : RibbonDeckSlot

    // Authentic 3-row stacked mini list (Cut/Copy/Painter, Recently Used/Financial/Logical, Clear/Reapply/Advanced)
    data class TripleList(
        val items: List<RibbonCellControl.MiniAction>
    ) : RibbonDeckSlot
}

data class RibbonDeckGroup(
    val name: String,
    val slots: List<RibbonDeckSlot>
)

// Converts any legacy RibbonUiGroup list into an authentic WorkSuite two-tier RibbonDeckGroup list automatically
// (used as fallback for any custom/secondary tab not manually arranged into custom Hero + DualRow layouts)
fun List<RibbonUiGroup>.toAutoDeckGroups(): List<RibbonDeckGroup> {
    return filter { it.items.isNotEmpty() }.map { group ->
        val items = group.items
        val slots = buildList {
            if (items.size <= 3) {
                items.forEach { add(RibbonDeckSlot.Hero(it)) }
            } else {
                // First action as tall Hero button if >= 4 items, rest packed cleanly into 2-row or 3-row compact lists
                val hero = items.first()
                add(RibbonDeckSlot.Hero(hero))
                val rest = items.drop(1)
                rest.chunked(3).forEach { chunk ->
                    add(
                        RibbonDeckSlot.TripleList(
                            chunk.map { RibbonCellControl.MiniAction(it, showDropdownCaret = !it.bubbleOptions.isNullOrEmpty()) }
                        )
                    )
                }
            }
        }
        RibbonDeckGroup(name = group.name, slots = slots)
    }
}

// Crisp single-row WorkSuite Tab Strip: [File] [Home] [Insert] [Draw] [Page Layout] ... [⇅ Dock] [▾/▴]
@Composable
fun WorkSuiteRibbonTabStrip(
    tabs: List<Pair<String, ImageVector>>,
    selectedTabIndex: Int,
    ribbonExpanded: Boolean,
    dockPosition: RibbonDockPosition,
    accentColor: Color,
    isBackstageOpen: Boolean = false,
    onSelectTab: (Int) -> Unit,
    onToggleExpanded: () -> Unit,
    onToggleDockPosition: () -> Unit,
    leadingContent: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val adaptiveAccent = rememberAdaptiveAccent(accentColor)
    val isBottom = dockPosition == RibbonDockPosition.BOTTOM

    val stripBg = if (crystal.isDark) {
        Color(0xFF0C121E).copy(alpha = 0.88f)
    } else {
        Color(0xFFF3F6FA).copy(alpha = 0.94f)
    }

    Surface(
        color = stripBg,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.75.dp,
                color = crystal.hairlineBorder.copy(alpha = if (isBottom) 0.75f else 0.55f)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            leadingContent?.invoke(this)

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                tabs.forEachIndexed { idx, (label, _) ->
                    val isFile = label.equals("File", ignoreCase = true)
                    val isActive = if (isFile) isBackstageOpen else (!isBackstageOpen && ribbonExpanded && idx == selectedTabIndex)
                    val pillBg by animateColorAsState(
                        targetValue = when {
                            isFile && isActive -> accentColor
                            isFile -> Color.Transparent
                            isActive && crystal.isDark -> Color(0xFF1F2B3F)
                            isActive -> Color.White
                            else -> Color.Transparent
                        },
                        animationSpec = tween(140),
                        label = "tab_pill_bg"
                    )
                    val textColor = when {
                        isFile && isActive -> Color.White
                        isFile -> adaptiveAccent
                        isActive -> colors.onSurface
                        else -> colors.onSurfaceVariant
                    }
                    val borderMod = when {
                        isActive && !isFile -> Modifier.border(
                            width = 0.8.dp,
                            color = if (crystal.isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF0F172A).copy(alpha = 0.10f),
                            shape = RoundedCornerShape(9.dp)
                        )
                        isActive && isFile -> Modifier.border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(9.dp)
                        )
                        else -> Modifier
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(pillBg)
                            .then(borderMod)
                            .clickable { onSelectTab(idx) }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("ws_ribbon_tab_${label.lowercase().replace(" ", "_")}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isActive || isFile) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1
                            )
                            if (isActive && !isFile) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .width(18.dp)
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(adaptiveAccent)
                                )
                            }
                        }
                    }
                }
            }

            // 1-tap Hybrid Dock Toggle (Top Desktop <-> Bottom Thumb)
            IconButton(
                onClick = onToggleDockPosition,
                modifier = Modifier.testTag("ws_ribbon_dock_toggle_btn")
            ) {
                Icon(
                    imageVector = if (isBottom) Icons.Default.VerticalAlignTop else Icons.Default.VerticalAlignBottom,
                    contentDescription = if (isBottom) "Move Ribbon to Top" else "Move Ribbon to Bottom",
                    tint = adaptiveAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Collapse / Expand Ribbon chevron
            IconButton(
                onClick = onToggleExpanded,
                modifier = Modifier.testTag("ws_ribbon_collapse_btn")
            ) {
                val showDown = if (isBottom) ribbonExpanded else !ribbonExpanded
                Icon(
                    imageVector = if (showDown) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                    contentDescription = if (ribbonExpanded) "Collapse Ribbon" else "Expand Ribbon",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// The glossy rounded two-tier desktop Ribbon card matching WorkSuite's exact layout
@Composable
fun OfficeDesktopRibbonCard(
    groups: List<RibbonDeckGroup>,
    defaultAccent: Color,
    dockPosition: RibbonDockPosition,
    modifier: Modifier = Modifier
) {
    val nonEmpty = remember(groups) { groups.filter { it.slots.isNotEmpty() } }
    if (nonEmpty.isEmpty()) return

    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val adaptiveAccent = rememberAdaptiveAccent(defaultAccent)

    val cardBrush = remember(crystal.isDark, crystal.cardElevatedBg) {
        if (crystal.isDark) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF131C2B).copy(alpha = 0.94f),
                    Color(0xFF0E1522).copy(alpha = 0.94f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFFF6F8FC).copy(alpha = 0.96f)
                )
            )
        }
    }
    val rimColor = if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f)
    val outerBg = if (crystal.isDark) Color(0xFF0A0F1A).copy(alpha = 0.85f) else Color(0xFFEDF2F7).copy(alpha = 0.95f)

    val bubbleDirection = if (dockPosition == RibbonDockPosition.TOP) BubbleDirection.ROLL_DOWN else BubbleDirection.ROLL_UP

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(outerBg)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(cardBrush)
                .border(0.85.dp, rimColor, RoundedCornerShape(14.dp))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            nonEmpty.forEachIndexed { idx, group ->
                if (idx > 0) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 7.dp)
                            .width(1.dp)
                            .height(58.dp)
                            .background(rimColor)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.height(62.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        group.slots.forEach { slot ->
                            when (slot) {
                                is RibbonDeckSlot.Hero -> RibbonHeroSplitButton(
                                    action = slot.action,
                                    accent = slot.action.accent ?: adaptiveAccent,
                                    minWidthDp = slot.minWidthDp,
                                    bubbleDirection = bubbleDirection
                                )
                                is RibbonDeckSlot.DualRow -> RibbonDualRowCluster(
                                    topRow = slot.topRow,
                                    bottomRow = slot.bottomRow,
                                    accent = adaptiveAccent,
                                    bubbleDirection = bubbleDirection
                                )
                                is RibbonDeckSlot.TripleList -> RibbonTripleListCluster(
                                    items = slot.items,
                                    accent = adaptiveAccent,
                                    bubbleDirection = bubbleDirection
                                )
                            }
                        }
                    }
                    if (group.name.isNotBlank()) {
                        Text(
                            text = group.name,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RibbonHeroSplitButton(
    action: RibbonAction,
    accent: Color,
    minWidthDp: Dp,
    bubbleDirection: BubbleDirection
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = rememberAdaptiveAccent(accent)
    val contentAlpha = if (action.enabled) 1f else 0.36f
    val hasBubble = !action.bubbleOptions.isNullOrEmpty()
    var bubbleOpen by remember { mutableStateOf(false) }
    val highlighted = action.active || bubbleOpen
    val fgColor = (if (highlighted) resolvedAccent else colors.onSurface).copy(alpha = contentAlpha)

    val bg = when {
        highlighted -> resolvedAccent.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)
        else -> Color.Transparent
    }

    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(min = minWidthDp, max = 78.dp)
                .height(60.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bg)
                .then(
                    if (highlighted) {
                        Modifier.border(0.8.dp, resolvedAccent.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    } else Modifier
                )
                .clickable(enabled = action.enabled) {
                    if (hasBubble) bubbleOpen = true else action.onClick()
                }
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                when {
                    action.colorDot != null && action.colorDot != Color.Transparent -> Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(action.colorDot)
                            .border(0.8.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(5.dp))
                    )
                    action.glyph != null -> Text(
                        text = action.glyph,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = fgColor,
                        maxLines = 1
                    )
                    action.icon != null -> Icon(
                        imageVector = action.icon,
                        contentDescription = action.label,
                        tint = fgColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = action.label,
                    fontSize = 9.5.sp,
                    fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                    color = fgColor,
                    lineHeight = 10.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hasBubble) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant.copy(alpha = contentAlpha),
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        if (hasBubble) {
            ContextualBubbleMenu(
                expanded = bubbleOpen,
                onDismissRequest = { bubbleOpen = false },
                title = action.bubbleTitle ?: action.label,
                options = action.bubbleOptions.orEmpty(),
                direction = bubbleDirection,
                layoutMode = action.bubbleLayout,
                accentColor = resolvedAccent
            )
        }
    }
}

@Composable
private fun RibbonDualRowCluster(
    topRow: List<RibbonCellControl>,
    bottomRow: List<RibbonCellControl>,
    accent: Color,
    bubbleDirection: BubbleDirection
) {
    Column(
        modifier = Modifier.height(60.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            topRow.forEach { ctrl ->
                RenderRibbonCellControl(ctrl, accent, bubbleDirection)
            }
        }
        Row(
            modifier = Modifier.height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            bottomRow.forEach { ctrl ->
                RenderRibbonCellControl(ctrl, accent, bubbleDirection)
            }
        }
    }
}

@Composable
private fun RibbonTripleListCluster(
    items: List<RibbonCellControl.MiniAction>,
    accent: Color,
    bubbleDirection: BubbleDirection
) {
    Column(
        modifier = Modifier.height(60.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.Start
    ) {
        items.forEach { item ->
            RenderRibbonCellControl(item, accent, bubbleDirection)
        }
    }
}

@Composable
private fun RenderRibbonCellControl(
    control: RibbonCellControl,
    defaultAccent: Color,
    bubbleDirection: BubbleDirection
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    when (control) {
        RibbonCellControl.MiniDivider -> {
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .width(1.dp)
                    .height(18.dp)
                    .background(if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.12f))
            )
        }

        is RibbonCellControl.IconBtn -> {
            val action = control.action
            val resolved = rememberAdaptiveAccent(action.accent ?: defaultAccent)
            val hasBubble = !action.bubbleOptions.isNullOrEmpty()
            var bubbleOpen by remember { mutableStateOf(false) }
            val highlighted = action.active || bubbleOpen
            val alpha = if (action.enabled) 1f else 0.36f
            val fg = (if (highlighted) resolved else colors.onSurface).copy(alpha = alpha)

            Box(contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .height(27.dp)
                        .widthIn(min = if (hasBubble) control.widthDp + 8.dp else control.widthDp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (highlighted) resolved.copy(alpha = if (crystal.isDark) 0.24f else 0.14f)
                            else Color.Transparent
                        )
                        .then(
                            if (highlighted) Modifier.border(0.75.dp, resolved.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                            else Modifier
                        )
                        .clickable(enabled = action.enabled) {
                            if (hasBubble) bubbleOpen = true else action.onClick()
                        }
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    when {
                        action.colorDot != null && action.colorDot != Color.Transparent && action.glyph == null && action.icon == null -> Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(action.colorDot)
                                .border(0.8.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                        )
                        action.glyph != null -> Text(
                            text = action.glyph,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1
                        )
                        action.icon != null -> Icon(
                            imageVector = action.icon,
                            contentDescription = action.label,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (action.colorDot != null && action.colorDot != Color.Transparent && (action.glyph != null || action.icon != null)) {
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(action.colorDot)
                        )
                    }
                    if (hasBubble) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = alpha),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                if (hasBubble) {
                    ContextualBubbleMenu(
                        expanded = bubbleOpen,
                        onDismissRequest = { bubbleOpen = false },
                        title = action.bubbleTitle ?: action.label,
                        options = action.bubbleOptions.orEmpty(),
                        direction = bubbleDirection,
                        layoutMode = action.bubbleLayout,
                        accentColor = resolved
                    )
                }
            }
        }

        is RibbonCellControl.TextCombo -> {
            val resolved = rememberAdaptiveAccent(control.accent ?: defaultAccent)
            var open by remember { mutableStateOf(false) }
            val alpha = if (control.enabled) 1f else 0.40f
            val boxBg = if (crystal.isDark) Color(0xFF0A101B).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.92f)
            val boxBorder = if (open) resolved else if (crystal.isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF0F172A).copy(alpha = 0.14f)

            Box(contentAlignment = Alignment.CenterStart) {
                Row(
                    modifier = Modifier
                        .width(control.widthDp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(boxBg)
                        .border(0.8.dp, boxBorder, RoundedCornerShape(6.dp))
                        .clickable(enabled = control.enabled) { open = true }
                        .padding(horizontal = 6.dp)
                        .let { m -> if (control.testTag != null) m.testTag(control.testTag) else m },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (control.icon != null) {
                        Icon(
                            imageVector = control.icon,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = alpha),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = control.label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurface.copy(alpha = alpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = control.bubbleTitle,
                        tint = colors.onSurfaceVariant.copy(alpha = alpha),
                        modifier = Modifier.size(13.dp)
                    )
                }
                ContextualBubbleMenu(
                    expanded = open,
                    onDismissRequest = { open = false },
                    title = control.bubbleTitle,
                    options = control.bubbleOptions,
                    direction = bubbleDirection,
                    accentColor = resolved
                )
            }
        }

        is RibbonCellControl.MiniAction -> {
            val action = control.action
            val resolved = rememberAdaptiveAccent(action.accent ?: defaultAccent)
            val hasBubble = !action.bubbleOptions.isNullOrEmpty()
            var bubbleOpen by remember { mutableStateOf(false) }
            val highlighted = action.active || bubbleOpen
            val alpha = if (action.enabled) 1f else 0.36f
            val fg = (if (highlighted) resolved else colors.onSurface).copy(alpha = alpha)

            Box(contentAlignment = Alignment.CenterStart) {
                Row(
                    modifier = Modifier
                        .height(19.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (highlighted) resolved.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)
                            else Color.Transparent
                        )
                        .clickable(enabled = action.enabled) {
                            if (hasBubble) bubbleOpen = true else action.onClick()
                        }
                        .padding(horizontal = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when {
                        action.colorDot != null && action.colorDot != Color.Transparent && action.glyph == null && action.icon == null -> Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(action.colorDot)
                                .border(0.75.dp, colors.outline.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                        )
                        action.glyph != null -> Text(
                            text = action.glyph,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            maxLines = 1
                        )
                        action.icon != null -> Icon(
                            imageVector = action.icon,
                            contentDescription = action.label,
                            tint = fg,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = action.label,
                        fontSize = 9.5.sp,
                        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (control.showDropdownCaret || hasBubble) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = alpha),
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                if (hasBubble) {
                    ContextualBubbleMenu(
                        expanded = bubbleOpen,
                        onDismissRequest = { bubbleOpen = false },
                        title = action.bubbleTitle ?: action.label,
                        options = action.bubbleOptions.orEmpty(),
                        direction = bubbleDirection,
                        layoutMode = action.bubbleLayout,
                        accentColor = resolved
                    )
                }
            }
        }
    }
}
