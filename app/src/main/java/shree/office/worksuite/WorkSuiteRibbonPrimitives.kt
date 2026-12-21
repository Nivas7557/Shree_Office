package shree.office.worksuite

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Floating rounded Ribbon Deck card with subtle hairline border and horizontal scroll hint
@Composable
fun WsRibbonCard(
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
                        .height(102.dp)
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
                // Right-edge scroll hint chevron when content overflows horizontally
                if (scrollState.canScrollForward) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .height(82.dp)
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
            modifier = Modifier.height(90.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.height(72.dp),
                content = content
            )
            Text(
                text = title,
                fontSize = 9.sp,
                lineHeight = 10.sp,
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
            .padding(horizontal = 7.dp)
            .width(0.75.dp)
            .height(74.dp)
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
    val bg = if (active) (activeTint ?: p.sheetsPillBg) else Color.Transparent
    val borderColor = if (active) p.sheetsGreen.copy(alpha = 0.4f) else Color.Transparent
    Box(contentAlignment = Alignment.TopStart) {
        Column(
            modifier = Modifier
                .height(68.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
                .border(0.8.dp, borderColor, RoundedCornerShape(7.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.height(26.dp), contentAlignment = Alignment.Center) {
                when {
                    customIcon != null -> customIcon()
                    icon != null -> Icon(
                        imageVector = icon,
                        contentDescription = label.replace("\n", " "),
                        tint = if (active) p.sheetsGreen else p.iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    fontSize = 10.5.sp,
                    lineHeight = 12.sp,
                    color = if (active) p.sheetsGreen else p.textPrimary,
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
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) p.sheetsPillBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        when {
            leadingText != null -> Text(
                text = leadingText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = leadingColor ?: p.iconTint
            )
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) p.sheetsGreen else (leadingColor ?: p.iconTint),
                modifier = Modifier.size(14.dp)
            )
        }
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 11.sp,
                color = if (active) p.sheetsGreen else p.textPrimary,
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

// Tiny square icon button (e.g., B, I, U, Align, Cut, Copy)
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
                    fontSize = 13.sp,
                    fontWeight = if (glyphBold) FontWeight.Bold else FontWeight.Medium,
                    fontStyle = if (glyphItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                    textDecoration = if (deco.isEmpty()) androidx.compose.ui.text.style.TextDecoration.None else androidx.compose.ui.text.style.TextDecoration.combine(deco),
                    color = if (active) p.sheetsGreen else p.iconTint
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) p.sheetsGreen else p.iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (underlineBarColor != null) {
                Box(
                    modifier = Modifier
                        .width(13.dp)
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
                modifier = Modifier.size(11.dp)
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
            .height(26.dp)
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
            modifier = Modifier.size(13.dp)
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
                    color = if (selected) p.sheetsGreen else p.textPrimary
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
        modifier = Modifier.background(if (selected) p.sheetsPillBg else Color.Transparent)
    )
}
