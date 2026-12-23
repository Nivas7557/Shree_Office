package shree.office.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import shree.office.model.*
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalAuraSurface
import shree.office.ui.theme.glossyPill
import shree.office.ui.theme.glossySurface

// Full "Ribbon & Workspace Settings" modal with independent Word (#185ABD) & Excel (#107C41) configuration:
// - 3 Workspace Modes: Essential (Basic), Pro (Advanced), Custom (Modular Checkbox Builder)
// - Expandable Tab → Group → Tool tree where Essential tools are pre-checked & locked
// - Quick actions: "Select All Pro" & "Reset to Essential"
// - Real-time state updates immediately propagate to the live Ribbon UI
@Composable
fun RibbonSettingsModal(
    initialSuite: OfficeFileType = OfficeFileType.DOC,
    wordConfig: SuiteRibbonConfig,
    excelConfig: SuiteRibbonConfig,
    onSetWordMode: (WorkspaceRibbonMode) -> Unit,
    onToggleWordProTool: (String) -> Unit,
    onToggleWordProBatch: (Collection<String>, Boolean) -> Unit,
    onSelectAllWordPro: () -> Unit,
    onResetWordToEssential: () -> Unit,
    onSetExcelMode: (WorkspaceRibbonMode) -> Unit,
    onToggleExcelProTool: (String) -> Unit,
    onToggleExcelProBatch: (Collection<String>, Boolean) -> Unit,
    onSelectAllExcelPro: () -> Unit,
    onResetExcelToEssential: () -> Unit,
    onToggleExcelKeyboardBtn: () -> Unit = {},
    ribbonDockPosition: RibbonDockPosition = RibbonDockPosition.TOP,
    onSetRibbonDockPosition: (RibbonDockPosition) -> Unit = {},
    showAiFloatingBubble: Boolean = true,
    onToggleAiFloatingBubble: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    var selectedSuite by remember(initialSuite) {
        mutableStateOf(if (initialSuite == OfficeFileType.SHEET) OfficeFileType.SHEET else OfficeFileType.DOC)
    }

    val isWord = selectedSuite == OfficeFileType.DOC
    val suiteAccent = if (isWord) OfficeTokens.DocBlue else OfficeTokens.SheetGreen
    val suiteInk = if (crystal.isDark) {
        if (isWord) OfficeTokens.DocBlueSoft else OfficeTokens.SheetGreenSoft
    } else {
        suiteAccent
    }
    val activeConfig = if (isWord) wordConfig else excelConfig
    val activeTree = if (isWord) RibbonRegistry.WORD_TREE else RibbonRegistry.EXCEL_TREE
    val activeTabsCount = activeConfig.activeTabsFor(activeTree).size
    val activeToolsCount = activeConfig.activeToolCount(activeTree)
    val totalToolsCount = activeConfig.totalToolCount(activeTree)

    var expandedTabs by remember(selectedSuite) { mutableStateOf(setOf(activeTree.firstOrNull()?.name.orEmpty())) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (crystal.isDark) 0.56f else 0.34f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 680.dp)
                    .heightIn(max = maxHeight * 0.88f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(crystal.popoverBg)
                    .border(0.9.dp, suiteAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .clickable(enabled = false) {}
                    .padding(horizontal = 13.dp, vertical = 11.dp)
                    .testTag("ribbon_settings_modal"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .glossyPill(
                                shape = RoundedCornerShape(11.dp),
                                colors = listOf(suiteInk, suiteAccent),
                                borderColor = Color.White.copy(alpha = 0.50f),
                                borderWidth = 0.9.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Ribbon Settings",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ribbon & Workspace Settings",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (isWord) "Word" else "Excel"} • $activeTabsCount/${activeTree.size} tabs • $activeToolsCount/$totalToolsCount tools active",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = suiteInk,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("ribbon_settings_close")) {
                        Icon(Icons.Default.Close, contentDescription = "Close Settings", tint = colors.onSurfaceVariant)
                    }
                }

                // Hybrid Ribbon Position Selector: Desktop Top (OfficeSuite exact) | Thumb Bottom
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "RIBBON POSITION",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple(
                                RibbonDockPosition.TOP,
                                "Desktop Top",
                                Icons.Default.VerticalAlignTop
                            ),
                            Triple(
                                RibbonDockPosition.BOTTOM,
                                "Thumb Bottom",
                                Icons.Default.VerticalAlignBottom
                            )
                        ).forEach { (pos, title, icon) ->
                            val selected = ribbonDockPosition == pos
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .crystalAuraSurface(
                                        shape = RoundedCornerShape(13.dp),
                                        accent = suiteInk,
                                        selected = selected
                                    )
                                    .clickable { onSetRibbonDockPosition(pos) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("ribbon_dock_pos_${pos.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = title,
                                    tint = if (selected) suiteInk else colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) suiteInk else colors.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (pos == RibbonDockPosition.TOP) "OfficeSuite layout" else "One-hand reach",
                                        fontSize = 9.5.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = suiteInk,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating AI shortcut bubble visibility toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (showAiFloatingBubble) suiteAccent.copy(alpha = if (crystal.isDark) 0.14f else 0.08f)
                            else if (crystal.isDark) Color.White.copy(alpha = 0.04f) else Color(0xFF0F172A).copy(alpha = 0.04f)
                        )
                        .border(
                            0.8.dp,
                            if (showAiFloatingBubble) suiteAccent.copy(alpha = 0.45f) else crystal.hairlineBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onToggleAiFloatingBubble() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("ribbon_modal_ai_bubble_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (showAiFloatingBubble) suiteInk else colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating AI Bubble",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Quick AI shortcut overlay in editor canvas",
                            fontSize = 10.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = showAiFloatingBubble,
                        onCheckedChange = { onToggleAiFloatingBubble() }
                    )
                }

                // Independent Suite Switcher: Word (#185ABD) | Excel (#107C41)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glossySurface(shape = RoundedCornerShape(12.dp), elevated = true)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    listOf(
                        Triple(OfficeFileType.DOC, "Writer (${wordConfig.mode.label})", OfficeTokens.DocBlue to OfficeTokens.DocBlueSoft),
                        Triple(OfficeFileType.SHEET, "Sheets (${excelConfig.mode.label})", OfficeTokens.SheetGreen to OfficeTokens.SheetGreenSoft)
                    ).forEach { (type, label, pair) ->
                        val (accent, softAccent) = pair
                        val active = selectedSuite == type
                        val inactiveTint = if (crystal.isDark) softAccent else accent
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .then(
                                    if (active) {
                                        Modifier.glossyPill(
                                            shape = RoundedCornerShape(9.dp),
                                            colors = listOf(softAccent, accent),
                                            borderColor = Color.White.copy(alpha = 0.55f),
                                            borderWidth = 0.9.dp
                                        )
                                    } else {
                                        Modifier.clip(RoundedCornerShape(9.dp))
                                    }
                                )
                                .clickable { selectedSuite = type }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("ribbon_cfg_suite_${type.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (type == OfficeFileType.DOC) Icons.Default.Description else Icons.Default.TableChart,
                                contentDescription = label,
                                tint = if (active) Color.White else inactiveTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (active) Color.White else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3-Mode Selector: Essential | Pro | Custom
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    WorkspaceRibbonMode.entries.forEach { mode ->
                        val selected = activeConfig.mode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .crystalAuraSurface(
                                    shape = RoundedCornerShape(14.dp),
                                    accent = suiteInk,
                                    selected = selected
                                )
                                .clickable {
                                    if (isWord) onSetWordMode(mode) else onSetExcelMode(mode)
                                }
                                .padding(horizontal = 8.dp, vertical = 9.dp)
                                .testTag("ribbon_mode_${mode.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = when (mode) {
                                    WorkspaceRibbonMode.ESSENTIAL -> "Essential"
                                    WorkspaceRibbonMode.PRO -> "Pro"
                                    WorkspaceRibbonMode.CUSTOM -> "Custom"
                                },
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) suiteInk else colors.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = when (mode) {
                                    WorkspaceRibbonMode.ESSENTIAL -> "Basic"
                                    WorkspaceRibbonMode.PRO -> "All tools"
                                    WorkspaceRibbonMode.CUSTOM -> "Modular"
                                },
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Excel-only ergonomic toggle: Keyboard icon button inside Formula Bar (OK tick always shows while editing)
                if (!isWord) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant.copy(alpha = 0.45f))
                            .clickable(onClick = onToggleExcelKeyboardBtn)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("settings_excel_keyboard_btn_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Formula Bar Keyboard Button",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Shows ⌨ icon to open keyboard on single-tap (OK ✓ always appears when editing)",
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = excelConfig.showFormulaKeyboardBtn,
                            onCheckedChange = { onToggleExcelKeyboardBtn() },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = OfficeTokens.SheetGreen),
                            modifier = Modifier.testTag("settings_excel_keyboard_btn_switch")
                        )
                    }
                }

                // Quick actions strip when in Custom Mode
                AnimatedVisibility(visible = activeConfig.mode == WorkspaceRibbonMode.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { if (isWord) onSelectAllWordPro() else onSelectAllExcelPro() },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(suiteInk.copy(alpha = 0.16f))
                                .testTag("ribbon_select_all_pro")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, tint = suiteInk, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Select All Pro", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = suiteInk)
                        }
                        TextButton(
                            onClick = { if (isWord) onResetWordToEssential() else onResetExcelToEssential() },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (crystal.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.05f))
                                .testTag("ribbon_reset_essential")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Reset to Essential", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        }
                    }
                }

                // Expandable Feature Tree-List grouped by Tab → Group → Tools
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(activeTree, key = { "${selectedSuite.name}_${it.name}" }) { tabSpec ->
                        val isExpanded = tabSpec.name in expandedTabs
                        val proTools = tabSpec.proTools
                        val enabledProCount = proTools.count { activeConfig.isToolActive(it) }
                        val activeInTab = tabSpec.allTools.count { activeConfig.isToolActive(it) }
                        val allProEnabled = proTools.isNotEmpty() && enabledProCount == proTools.size

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (crystal.isDark) Color.White.copy(alpha = 0.045f) else Color(0xFF0F172A).copy(alpha = 0.032f))
                        ) {
                            // Tab header row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        expandedTabs = if (isExpanded) expandedTabs - tabSpec.name else expandedTabs + tabSpec.name
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ChevronRight,
                                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tabSpec.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeInTab > 0) colors.onSurface else colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (tabSpec.isProOnlyTab) {
                                    Text(
                                        text = "PRO TAB",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (activeInTab > 0) suiteInk else colors.onSurfaceVariant,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(suiteInk.copy(alpha = if (activeInTab > 0) 0.16f else 0.08f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = "$activeInTab/${tabSpec.allTools.size}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (activeInTab > 0) suiteInk else colors.onSurfaceVariant
                                )
                                if (activeConfig.mode == WorkspaceRibbonMode.CUSTOM && proTools.isNotEmpty()) {
                                    Checkbox(
                                        checked = allProEnabled,
                                        onCheckedChange = { wantEnable ->
                                            val ids = proTools.map { it.id }
                                            if (isWord) onToggleWordProBatch(ids, wantEnable)
                                            else onToggleExcelProBatch(ids, wantEnable)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = suiteInk)
                                    )
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    tabSpec.groups.forEach { group ->
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = group.name.uppercase(),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp,
                                                color = colors.onSurfaceVariant,
                                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp, start = 4.dp)
                                            )
                                            group.tools.forEach { tool ->
                                                val checked = activeConfig.isToolActive(tool)
                                                val isLocked = tool.isEssential || activeConfig.mode != WorkspaceRibbonMode.CUSTOM
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(9.dp))
                                                        .clickable(enabled = !tool.isEssential) {
                                                            if (isWord) onToggleWordProTool(tool.id)
                                                            else onToggleExcelProTool(tool.id)
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = checked,
                                                        enabled = !tool.isEssential,
                                                        onCheckedChange = {
                                                            if (!tool.isEssential) {
                                                                if (isWord) onToggleWordProTool(tool.id)
                                                                else onToggleExcelProTool(tool.id)
                                                            }
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = suiteInk,
                                                            disabledCheckedColor = suiteInk.copy(alpha = 0.56f)
                                                        )
                                                    )
                                                    Text(
                                                        text = tool.label,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                                                        color = if (checked) colors.onSurface else colors.onSurfaceVariant,
                                                        modifier = Modifier.weight(1f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (tool.isEssential) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                            modifier = Modifier
                                                                .clip(CircleShape)
                                                                .background(suiteInk.copy(alpha = 0.14f))
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Lock,
                                                                contentDescription = "Essential base tool",
                                                                tint = suiteInk,
                                                                modifier = Modifier.size(10.dp)
                                                            )
                                                            Text(
                                                                text = "Base",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = suiteInk
                                                            )
                                                        }
                                                    } else if (isLocked && activeConfig.mode == WorkspaceRibbonMode.ESSENTIAL) {
                                                        Text(
                                                            text = "Pro",
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = colors.onSurfaceVariant,
                                                            modifier = Modifier.padding(end = 4.dp)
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

                // Bottom footer bar confirming live instant persistence
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Changes apply & save instantly",
                        fontSize = 10.5.sp,
                        color = colors.onSurfaceVariant
                    )
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = suiteAccent, contentColor = Color.White),
                        shape = CircleShape,
                        modifier = Modifier.testTag("ribbon_settings_done")
                    ) {
                        Text("Done", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
