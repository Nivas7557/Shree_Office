package shree.office.officesuite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab

@Composable
private fun WsDrawerDottedDivider(
    color: Color,
    modifier: Modifier = Modifier
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f) }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        val y = size.height / 2f
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dashEffect
        )
    }
}

// Compact plain-list Open Tabs switcher with zero pill/pipe borders and dotted-line row separation
@Composable
internal fun WsOpenTabsOverlayDrawer(
    openTabs: List<OpenTab>,
    activeTabId: String,
    maxOpenTabs: Int,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAllTabs: (() -> Unit)? = null,
    onCreateNew: (OfficeFileType) -> Unit,
    onGoHome: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalWsPalette.current
    val shape = RoundedCornerShape(18.dp)
    val drawerBg = p.surfaceBg.copy(alpha = if (p.isDark) 0.94f else 0.97f)
    val dotColor = p.divider.copy(alpha = if (p.isDark) 0.55f else 0.72f)

    Surface(
        modifier = modifier
            .wrapContentHeight()
            .heightIn(max = 420.dp)
            .fillMaxWidth(0.76f)
            .widthIn(min = 248.dp, max = 336.dp)
            .shadow(20.dp, shape)
            .clip(shape)
            .border(0.75.dp, p.divider.copy(alpha = 0.85f), shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("open_tabs_overlay_drawer"),
        color = drawerBg,
        shape = shape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
        ) {
            // Plain unboxed header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = p.themeAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Open Tabs (${openTabs.size}/$maxOpenTabs)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onCloseAllTabs != null && openTabs.size > 1) {
                        TextButton(
                            onClick = {
                                onDismiss()
                                onCloseAllTabs()
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("open_tabs_drawer_clear_all")
                        ) {
                            Text(
                                text = "Clear",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFEF4444)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("open_tabs_drawer_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close tabs panel",
                            tint = p.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            WsDrawerDottedDivider(color = dotColor, modifier = Modifier.padding(end = 6.dp))

            // Plain borderless flat list of open tabs separated strictly by dotted lines
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                itemsIndexed(openTabs, key = { _, tab -> tab.tabId }) { idx, tab ->
                    val isActive = tab.tabId == activeTabId
                    val accent = wsTabSuiteAccent(tab.type, p)
                    val icon = wsTabSuiteIcon(tab.type)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isActive) accent.copy(alpha = if (p.isDark) 0.11f else 0.07f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onDismiss()
                                    if (!isActive) onSelectTab(tab.tabId)
                                }
                                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                .testTag("drawer_open_tab_${tab.tabId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height(18.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) accent else Color.Transparent)
                            )
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.type.displayName,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.fileEntry.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(tab.type.shortBadge)
                                        if (tab.isSleeping) append(" • Sleeping")
                                        else if (isActive) append(" • Active")
                                        if (tab.isDirty && tab.type != OfficeFileType.PDF) append(" • Edited")
                                    },
                                    fontSize = 10.sp,
                                    color = if (tab.isSleeping) Color(0xFFF59E0B) else p.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    onCloseTab(tab.tabId)
                                    if (openTabs.size <= 1) onDismiss()
                                },
                                modifier = Modifier.testTag("drawer_close_tab_${tab.tabId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close ${tab.fileEntry.title}",
                                    tint = p.textMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        if (idx < openTabs.lastIndex) {
                            WsDrawerDottedDivider(
                                color = dotColor,
                                modifier = Modifier.padding(start = 26.dp, end = 8.dp)
                            )
                        }
                    }
                }
            }

            WsDrawerDottedDivider(color = dotColor, modifier = Modifier.padding(end = 6.dp))

            // Compact unboxed inline bottom links: Home + +Doc / +Sheet / +Slide
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            onDismiss()
                            onGoHome()
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("drawer_go_home_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = "Home Dashboard",
                        tint = p.textPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Home",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(
                        Triple(OfficeFileType.DOC, "+Doc", p.writerBlue),
                        Triple(OfficeFileType.SHEET, "+Sheet", p.sheetsGreen),
                        Triple(OfficeFileType.SLIDE, "+Slide", p.slidesOrange)
                    ).forEach { (type, label, accent) ->
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    onDismiss()
                                    onCreateNew(type)
                                }
                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                .testTag("drawer_new_${type.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

private fun wsTabSuiteAccent(type: OfficeFileType, p: WsPalette): Color = when (type) {
    OfficeFileType.DOC -> p.writerBlue
    OfficeFileType.SHEET -> p.sheetsGreen
    OfficeFileType.SLIDE -> p.slidesOrange
    OfficeFileType.PDF -> Color(0xFFDC2626)
}

private fun wsTabSuiteIcon(type: OfficeFileType): ImageVector = when (type) {
    OfficeFileType.DOC -> Icons.Default.Description
    OfficeFileType.SHEET -> Icons.Default.TableChart
    OfficeFileType.SLIDE -> Icons.Default.Slideshow
    OfficeFileType.PDF -> Icons.Default.PictureAsPdf
}
