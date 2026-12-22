package shree.office.officesuite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// Sub-option chip inside a master command (nested Level 3 -> Level 4 sub-action)
data class WsSubCommandOption(
    val label: String,
    val isActive: Boolean = false,
    val onExecute: () -> Unit
)

// Single command leaf in the nested Master Command Index (Tab -> Group -> Sub-Command -> Sub-Options)
data class WsCommandNode(
    val id: String,
    val tab: String,
    val group: String,
    val label: String,
    val subtitle: String = "",
    val icon: ImageVector? = null,
    val isActive: Boolean = false,
    val subOptions: List<WsSubCommandOption> = emptyList(),
    val onExecute: () -> Unit = {}
)

// Reusable drill-down back header used inside nested ribbon popovers
@Composable
fun WsNestedMenuHeader(
    title: String,
    onBack: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onBack)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to menu", tint = p.textPrimary, modifier = Modifier.size(16.dp))
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider(color = p.divider)
}

// Interactive 3-Level Nested Master Command Browser (Tab Chips -> Group Sections -> Commands & Sub-Option Chips)
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WsMasterCommandDialog(
    title: String,
    accent: Color,
    commands: List<WsCommandNode>,
    onDismiss: () -> Unit
) {
    val p = LocalWsPalette.current
    var query by remember { mutableStateOf("") }
    var selectedTabFilter by remember { mutableStateOf<String?>(null) }
    val expandedTabs = remember { mutableStateMapOf<String, Boolean>() }

    val allTabs = remember(commands) { commands.map { it.tab }.distinct() }

    val filtered = remember(commands, query, selectedTabFilter) {
        val q = query.trim()
        commands.filter { cmd ->
            val tabOk = selectedTabFilter == null || cmd.tab == selectedTabFilter
            val queryOk = q.isEmpty() ||
                cmd.label.contains(q, true) ||
                cmd.group.contains(q, true) ||
                cmd.tab.contains(q, true) ||
                cmd.subtitle.contains(q, true) ||
                cmd.subOptions.any { it.label.contains(q, true) }
            tabOk && queryOk
        }
    }

    val groupedByTab = remember(filtered) { filtered.groupBy { it.tab } }
    val tabsList = remember(groupedByTab) { groupedByTab.keys.toList() }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(min = 340.dp, max = 660.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(p.elevatedBg)
                .border(0.9.dp, p.divider, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text("${filtered.size} interactive commands • ${allTabs.size} ribbon tabs", fontSize = 10.5.sp, color = p.textSecondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "Close command list", tint = p.iconTint)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search command, group, or tab...", fontSize = 12.5.sp) },
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = p.textSecondary, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, "Clear search", modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier.fillMaxWidth().testTag("master_cmd_search")
            )

            // Interactive Level-1 Tab Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PrintIconChip(
                    label = "All",
                    icon = null,
                    selected = selectedTabFilter == null,
                    accent = accent
                ) { selectedTabFilter = null }

                allTabs.forEach { tabName ->
                    PrintIconChip(
                        label = tabName,
                        icon = null,
                        selected = selectedTabFilter == tabName,
                        accent = accent
                    ) {
                        selectedTabFilter = if (selectedTabFilter == tabName) null else tabName
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                contentPadding = PaddingValues(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (tabsList.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text("No matching commands", fontSize = 12.5.sp, color = p.textMuted)
                        }
                    }
                } else {
                    items(tabsList, key = { it }) { tabName ->
                        val tabCmds = groupedByTab[tabName].orEmpty()
                        val byGroup = tabCmds.groupBy { it.group }
                        val isOpen = query.isNotBlank() || selectedTabFilter == tabName || (expandedTabs[tabName] ?: (tabsList.firstOrNull() == tabName))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(p.ribbonBrush)
                                .border(0.7.dp, p.divider, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { expandedTabs[tabName] = !isOpen }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(accent)
                                    )
                                    Text(tabName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                                    Text("(${tabCmds.size})", fontSize = 11.sp, color = p.textSecondary)
                                }
                                Icon(
                                    if (isOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (isOpen) "Collapse $tabName" else "Expand $tabName",
                                    tint = p.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            AnimatedVisibility(visible = isOpen) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    byGroup.forEach { (groupName, leafCmds) ->
                                        HorizontalDivider(color = p.divider.copy(alpha = 0.7f))
                                        Text(
                                            text = groupName.uppercase(),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp,
                                            color = accent,
                                            modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                        )
                                        leafCmds.forEach { cmd ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (cmd.isActive) accent.copy(alpha = 0.13f) else Color.Transparent)
                                                    .clickable {
                                                        if (cmd.subOptions.isEmpty()) {
                                                            onDismiss()
                                                            cmd.onExecute()
                                                        } else {
                                                            cmd.onExecute()
                                                        }
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (cmd.icon != null) {
                                                        Icon(cmd.icon, null, tint = if (cmd.isActive) accent else p.textSecondary, modifier = Modifier.size(16.dp))
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            cmd.label,
                                                            fontSize = 12.sp,
                                                            fontWeight = if (cmd.isActive) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (cmd.isActive) accent else p.textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (cmd.subtitle.isNotBlank()) {
                                                            Text(cmd.subtitle, fontSize = 10.sp, color = p.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        }
                                                    }
                                                    if (cmd.isActive) {
                                                        Text("ON", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = accent)
                                                    }
                                                }
                                                if (cmd.subOptions.isNotEmpty()) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        cmd.subOptions.forEach { sub ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .minimumInteractiveComponentSize()
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .background(if (sub.isActive) accent.copy(alpha = 0.18f) else p.inputBg)
                                                                    .border(if (sub.isActive) 1.dp else 0.6.dp, if (sub.isActive) accent else p.divider, RoundedCornerShape(6.dp))
                                                                    .clickable {
                                                                        onDismiss()
                                                                        sub.onExecute()
                                                                    }
                                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(
                                                                    sub.label,
                                                                    fontSize = 10.sp,
                                                                    fontWeight = if (sub.isActive) FontWeight.Bold else FontWeight.Medium,
                                                                    color = if (sub.isActive) accent else p.textPrimary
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
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}
