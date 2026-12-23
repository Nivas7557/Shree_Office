package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Coordinates per-tab collapsible ribbon group expand/collapse state for compact mobile productivity
@Stable
class WsRibbonGroupExpansionState(
    val allKeys: List<String>,
    private val expandedMap: SnapshotStateMap<String, Boolean>
) {
    fun isExpanded(key: String): Boolean = expandedMap[key] ?: true
    fun toggle(key: String) {
        expandedMap[key] = !(expandedMap[key] ?: true)
    }
    val allExpanded: Boolean get() = allKeys.all { expandedMap[it] != false }
    fun toggleAll() {
        val target = !allExpanded
        allKeys.forEach { expandedMap[it] = target }
    }
}

// Remembers group expansion states per tab key, defaulting primary groups open and secondary ones collapsed
@Composable
fun rememberWsRibbonGroupExpansion(
    tabKey: Any,
    groupKeys: List<String>,
    defaultExpanded: Set<String>
): WsRibbonGroupExpansionState {
    val map = remember(tabKey) {
        mutableStateMapOf<String, Boolean>().apply {
            groupKeys.forEach { key -> put(key, key in defaultExpanded) }
        }
    }
    LaunchedEffect(groupKeys) {
        groupKeys.forEach { key ->
            if (!map.containsKey(key)) map[key] = key in defaultExpanded
        }
    }
    return remember(tabKey, groupKeys) { WsRibbonGroupExpansionState(groupKeys, map) }
}

// Floating rounded Ribbon Deck card with optional Expand/Collapse All rail and horizontal scroll hint
@Composable
fun WsRibbonCard(
    allExpanded: Boolean = true,
    onToggleAll: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(p.chromeBrush)
            .padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 5.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            shadowElevation = if (p.isGlossy) 1.dp else 1.2.dp,
            border = BorderStroke(0.55.dp, p.ribbonBorder)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.ribbonBrush)
            ) {
                val scrollState = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onToggleAll != null) {
                        Column(
                            modifier = Modifier
                                .widthIn(min = 48.dp, max = 56.dp)
                                .height(76.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(p.inputBg.copy(alpha = 0.72f))
                                .border(0.75.dp, p.themeAccent.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
                                .clickable(onClick = onToggleAll)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("ws_ribbon_toggle_all_btn"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (allExpanded) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                                contentDescription = if (allExpanded) "Collapse toolbar groups" else "Expand all toolbar groups",
                                tint = p.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (allExpanded) "Compact" else "Expand\nAll",
                                fontSize = 8.5.sp,
                                lineHeight = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    content()
                }
                // Right-edge scroll hint chevron when content overflows horizontally
                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .height(72.dp)
                            .width(20.dp)
                            .background(p.ribbonBg.copy(alpha = 0.90f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Scroll right",
                            tint = p.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

// Collapsible mobile-friendly ribbon category group with spring expand/collapse transition
@Composable
fun WsCollapsibleRibbonGroup(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    icon: ImageVector? = null,
    accent: Color? = null,
    showDividerAfter: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val p = LocalWsPalette.current
    val resolvedAccent = accent ?: p.themeAccent
    val chevRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "ws_group_chev_$title"
    )
    val handleBg by animateColorAsState(
        targetValue = if (expanded) resolvedAccent.copy(alpha = if (p.isDark) 0.18f else 0.10f) else p.inputBg.copy(alpha = 0.85f),
        animationSpec = tween(180),
        label = "ws_group_bg_$title"
    )
    val handleBorder by animateColorAsState(
        targetValue = if (expanded) resolvedAccent.copy(alpha = 0.42f) else p.ribbonBorder,
        animationSpec = tween(180),
        label = "ws_group_border_$title"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.animateContentSize(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
        )
    ) {
        // Minimum >=48.dp interactive category header pill for instant thumb collapse/expand
        Column(
            modifier = Modifier
                .widthIn(min = if (expanded) 50.dp else 66.dp, max = if (expanded) 64.dp else 88.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(handleBg)
                .border(0.8.dp, handleBorder, RoundedCornerShape(9.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 5.dp, vertical = 4.dp)
                .testTag("ws_ribbon_group_${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon ?: Icons.Outlined.FolderOpen,
                contentDescription = if (expanded) "Collapse $title tools" else "Expand $title tools",
                tint = if (expanded) resolvedAccent else p.iconTint,
                modifier = Modifier.size(if (expanded) 18.dp else 21.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                fontSize = if (expanded) 8.5.sp else 9.5.sp,
                lineHeight = 10.sp,
                color = if (expanded) resolvedAccent else p.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(1.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = if (expanded) resolvedAccent else p.textMuted,
                modifier = Modifier
                    .size(13.dp)
                    .graphicsLayer { rotationZ = chevRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandHorizontally(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f),
                expandFrom = Alignment.Start
            ) + fadeIn(animationSpec = tween(180)),
            exit = shrinkHorizontally(
                animationSpec = tween(170),
                shrinkTowards = Alignment.Start
            ) + fadeOut(animationSpec = tween(130))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .height(76.dp)
                    .padding(start = 6.dp),
                content = content
            )
        }

        if (showDividerAfter) {
            WsRibbonDivider()
        }
    }
}

// Desktop-style labeled ribbon section stacking controls cleanly above a bottom caption
@Composable
fun WsRibbonGroup(
    title: String,
    showDividerAfter: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val p = LocalWsPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.height(78.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(62.dp),
                content = content
            )
            Text(
                text = title,
                fontSize = 8.5.sp,
                lineHeight = 9.5.sp,
                color = p.textMuted,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
        if (showDividerAfter) {
            WsRibbonDivider()
        }
    }
}

@Composable
fun WsRibbonDivider() {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .width(0.75.dp)
            .height(64.dp)
            .background(p.divider)
    )
}

// Large stacked vertical button (icon on top, label + optional dropdown chevron below)
@Composable
fun WsRibbonLargeBtn(
    label: String,
    icon: ImageVector? = null,
    customIcon: (@Composable () -> Unit)? = null,
    hasDropdown: Boolean = false,
    active: Boolean = false,
    activeTint: Color? = null,
    onClick: () -> Unit,
    menuContent: (@Composable (dismiss: () -> Unit) -> Unit)? = null,
    expanded: Boolean = false,
    onDismiss: () -> Unit = {}
) {
    val p = LocalWsPalette.current
    val bg = if (active) (activeTint ?: p.activeTabBg) else Color.Transparent
    val borderColor = if (active) p.themeAccent.copy(alpha = 0.45f) else Color.Transparent
    Box(contentAlignment = Alignment.TopStart) {
        Column(
            modifier = Modifier
                .height(60.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
                .border(0.8.dp, borderColor, RoundedCornerShape(7.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                when {
                    customIcon != null -> customIcon()
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = label.replace("\n", " "),
                        tint = if (active) p.themeAccent else p.iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.sp,
                    lineHeight = 11.sp,
                    color = if (active) p.themeAccent else p.textPrimary,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasDropdown) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        if (menuContent != null) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = onDismiss,
                containerColor = p.elevatedBg,
                shadowElevation = 6.dp
            ) {
                menuContent(onDismiss)
            }
        }
    }
}

// Compact single-line horizontal button inside 2-row or 3-row stacked Ribbon groups
@Composable
fun WsRibbonMiniRowBtn(
    label: String,
    icon: ImageVector? = null,
    leadingText: String? = null,
    leadingColor: Color? = null,
    hasDropdown: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) p.activeTabBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        when {
            leadingText != null -> Text(
                text = leadingText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = leadingColor ?: p.iconTint
            )
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) p.themeAccent else (leadingColor ?: p.iconTint),
                modifier = Modifier.size(17.dp)
            )
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = if (active) p.themeAccent else p.textPrimary,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1
            )
        }
        if (hasDropdown) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = p.textMuted,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

// Tiny square icon button (e.g., B, I, U, Align, Cut, Copy) with enlarged icons
@Composable
fun WsRibbonTinyIconBtn(
    icon: ImageVector? = null,
    glyph: String? = null,
    glyphBold: Boolean = false,
    glyphItalic: Boolean = false,
    glyphUnderline: Boolean = false,
    glyphStrikethrough: Boolean = false,
    underlineBarColor: Color? = null,
    hasDropdown: Boolean = false,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (active) p.activeTabBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (glyph != null) {
                val deco = buildList {
                    if (glyphUnderline) add(androidx.compose.ui.text.style.TextDecoration.Underline)
                    if (glyphStrikethrough) add(androidx.compose.ui.text.style.TextDecoration.LineThrough)
                }
                Text(
                    text = glyph,
                    fontSize = 14.sp,
                    fontWeight = if (glyphBold) FontWeight.Bold else FontWeight.Medium,
                    fontStyle = if (glyphItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                    textDecoration = if (deco.isEmpty()) androidx.compose.ui.text.style.TextDecoration.None else androidx.compose.ui.text.style.TextDecoration.combine(deco),
                    color = if (active) p.themeAccent else p.iconTint
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) p.themeAccent else p.iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (underlineBarColor != null) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(3.dp)
                        .background(underlineBarColor)
                )
            }
        }
        if (hasDropdown) {
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = null,
                tint = p.textMuted,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

// Compact bordered dropdown box inside ribbon (e.g., Calibri ▾, 11 ▾, General ▾)
@Composable
fun WsRibbonSelectBox(
    text: String,
    widthDp: Int,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .width(widthDp.dp)
            .height(25.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(p.inputBg)
            .border(0.8.dp, p.inputBorder, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = text,
            fontSize = 11.5.sp,
            color = p.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = p.textMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
fun WsMenuItem(
    text: String,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    selected: Boolean = false,
    subtitle: String? = null
) {
    val p = LocalWsPalette.current
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) p.themeAccent else p.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 10.5.sp,
                        color = p.textSecondary
                    )
                }
            }
        },
        leadingIcon = leading,
        onClick = onClick,
        modifier = Modifier.background(if (selected) p.activeTabBg else Color.Transparent)
    )
}
