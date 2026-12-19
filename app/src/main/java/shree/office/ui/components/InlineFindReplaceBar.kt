package shree.office.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens

// Compact, non-blocking, hardware-accelerated Regex Find & Replace Bar shared across Word, Excel & Slides.
// Keeps the full canvas visible so matches highlight INSTANTLY in real time as the user types!
@Composable
fun InlineFindReplaceBar(
    visible: Boolean,
    accentColor: Color,
    findQuery: String,
    replaceQuery: String,
    useRegex: Boolean,
    matchCase: Boolean,
    matchCount: Int,
    currentMatchIndex: Int,
    regexError: String?,
    onFindChange: (String) -> Unit,
    onReplaceChange: (String) -> Unit,
    onToggleRegex: () -> Unit,
    onToggleCase: () -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onReplaceCurrent: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var showReplaceRow by remember { mutableStateOf(true) }

    val crystal = LocalCrystalTheme.current
    AnimatedVisibility(
        visible = visible,
        enter = MotionTokens.dockEnter(),
        exit = MotionTokens.dockExit(),
        modifier = Modifier.fillMaxWidth().gpuAcceleratedLayer()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(crystal.popoverBg)
                .border(0.6.dp, accentColor.copy(alpha = 0.28f))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Row 1: Find input + Regex (.*) + Case (Aa) + Match Counter + Prev/Next + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = { showReplaceRow = !showReplaceRow },
                    modifier = Modifier.testTag("find_toggle_replace_row")
                ) {
                    Icon(
                        imageVector = if (showReplaceRow) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Toggle Replace Row",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(crystal.cardBg)
                        .border(
                            0.7.dp,
                            if (regexError != null) OfficeTokens.DangerRed else accentColor.copy(alpha = 0.36f),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    BasicTextField(
                        value = findQuery,
                        onValueChange = onFindChange,
                        singleLine = true,
                        cursorBrush = SolidColor(accentColor),
                        textStyle = TextStyle(color = colors.onSurface, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                        decorationBox = { inner ->
                            if (findQuery.isEmpty()) Text(
                                text = if (useRegex) "Regex pattern (e.g. \\d+)" else "Find in document...",
                                color = colors.onSurfaceVariant.copy(alpha = 0.55f),
                                fontSize = 11.5.sp
                            )
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("inline_find_input")
                    )
                }

                // Regex (.*) toggle
                CompactTogglePill(
                    label = ".*",
                    active = useRegex,
                    accent = accentColor,
                    tag = "inline_find_regex_btn",
                    onClick = onToggleRegex
                )
                // Case-Sensitive (Aa) toggle
                CompactTogglePill(
                    label = "Aa",
                    active = matchCase,
                    accent = accentColor,
                    tag = "inline_find_case_btn",
                    onClick = onToggleCase
                )

                Text(
                    text = if (findQuery.isEmpty()) "" else if (matchCount == 0) "0/0" else "${currentMatchIndex + 1}/$matchCount",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMonoFamily,
                    color = if (matchCount > 0) accentColor else OfficeTokens.DangerRed
                )

                IconButton(onClick = onPrevMatch, enabled = matchCount > 0) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onNextMatch, enabled = matchCount > 0) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("inline_find_close_btn")) {
                    Icon(Icons.Default.Close, contentDescription = "Close Find", modifier = Modifier.size(17.dp))
                }
            }

            if (regexError != null) {
                Text(
                    text = "Regex: $regexError",
                    fontSize = 10.sp,
                    color = OfficeTokens.DangerRed,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }

            // Row 2: Replace input + Replace + Replace All
            if (showReplaceRow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(crystal.cardBg)
                            .border(0.7.dp, crystal.hairlineBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        BasicTextField(
                            value = replaceQuery,
                            onValueChange = onReplaceChange,
                            singleLine = true,
                            cursorBrush = SolidColor(accentColor),
                            textStyle = TextStyle(color = colors.onSurface, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp),
                            decorationBox = { inner ->
                                if (replaceQuery.isEmpty()) Text(
                                    text = if (useRegex) "Replace (supports $1)..." else "Replace with...",
                                    color = colors.onSurfaceVariant.copy(alpha = 0.55f),
                                    fontSize = 11.5.sp
                                )
                                inner()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("inline_replace_input")
                        )
                    }

                    Text(
                        text = "Replace",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (matchCount > 0) accentColor else colors.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = if (matchCount > 0) 0.16f else 0.06f))
                            .clickable(enabled = matchCount > 0, onClick = onReplaceCurrent)
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("inline_replace_one_btn")
                    )

                    Text(
                        text = "All",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (matchCount > 0) Color.White else colors.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (matchCount > 0) accentColor else colors.surfaceVariant)
                            .clickable(enabled = matchCount > 0, onClick = onReplaceAll)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("inline_replace_all_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactTogglePill(
    label: String,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) accent.copy(alpha = 0.24f) else colors.surface)
            .border(1.dp, if (active) accent else colors.outline.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 5.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = JetBrainsMonoFamily,
            color = if (active) accent else colors.onSurfaceVariant
        )
    }
}
