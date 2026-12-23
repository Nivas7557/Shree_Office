package shree.office.officesuite

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab

// Compact translucent left-side Open Tabs overlay drawer styled like the Backstage slide-in panel
// while mirroring the Home screen's active tabs controls.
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
    val shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp)
    val drawerBg = p.surfaceBg.copy(alpha = if (p.isDark) 0.62f else 0.72f)

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth(0.74f)
            .widthIn(min = 250.dp, max = 340.dp)
            .shadow(22.dp, shape)
            .clip(shape)
            .border(0.8.dp, p.glassRimColor, shape)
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
                .fillMaxHeight()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row: Layers badge + OPEN TABS count + Clear All + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(p.themeAccent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = p.themeAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "OPEN TABS (${openTabs.size}/$maxOpenTabs)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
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
                                text = "Clear All",
                                fontSize = 10.5.sp,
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = p.divider.copy(alpha = 0.7f))

            // Active open tabs list matching HomeScreen cards
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(openTabs, key = { it.tabId }) { tab ->
                    val isActive = tab.tabId == activeTabId
                    val accent = wsTabSuiteAccent(tab.type, p)
                    val icon = wsTabSuiteIcon(tab.type)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isActive) accent.copy(alpha = if (p.isDark) 0.18f else 0.11f)
                                else p.inputBg.copy(alpha = 0.78f)
                            )
                            .border(
                                width = if (isActive) 1.15.dp else 0.6.dp,
                                color = if (isActive) accent else p.divider,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable {
                                onDismiss()
                                if (!isActive) onSelectTab(tab.tabId)
                            }
                            .padding(start = 10.dp, end = 2.dp, top = 7.dp, bottom = 7.dp)
                            .testTag("drawer_open_tab_${tab.tabId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.type.displayName,
                                tint = accent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tab.fileEntry.title,
                                fontSize = 12.5.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(tab.type.shortBadge)
                                    if (tab.isSleeping) append(" • Sleeping")
                                    else if (isActive) append(" • Active")
                                    else append(" • Minimized")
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
                }
            }

            HorizontalDivider(thickness = 0.6.dp, color = p.divider.copy(alpha = 0.7f))

            // Quick new-file & home footer actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    Triple(OfficeFileType.DOC, "Doc", p.writerBlue),
                    Triple(OfficeFileType.SHEET, "Sheet", p.sheetsGreen),
                    Triple(OfficeFileType.SLIDE, "Slide", p.slidesOrange)
                ).forEach { (type, label, accent) ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = if (p.isDark) 0.16f else 0.10f))
                            .border(0.6.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable {
                                onDismiss()
                                onCreateNew(type)
                            }
                            .padding(horizontal = 6.dp, vertical = 9.dp)
                            .testTag("drawer_new_${type.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New $label",
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(p.inputBg.copy(alpha = 0.85f))
                    .border(0.6.dp, p.inputBorder, RoundedCornerShape(11.dp))
                    .clickable {
                        onDismiss()
                        onGoHome()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("drawer_go_home_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Home,
                    contentDescription = null,
                    tint = p.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Home Dashboard",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary
                )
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
