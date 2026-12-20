package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Exact Backstage File view matching frames 00:02 (Writer blue sidebar) & 00:06 (Sheets green sidebar)
@Composable
fun WsBackstageView(
    suite: WsSuiteApp,
    activeSection: WsBackstageSection,
    recentDocs: List<WsRecentDoc>,
    onBack: () -> Unit,
    onSelectSection: (WsBackstageSection) -> Unit,
    onPickTemplate: (WsSuiteApp, String) -> Unit,
    onActionToast: (String) -> Unit
) {
    val p = LocalWsPalette.current
    val sidebarColor = when (suite) {
        WsSuiteApp.SHEETS -> p.sheetsSidebar
        WsSuiteApp.WRITER -> p.writerSidebar
        WsSuiteApp.SLIDES -> p.slidesSidebar
    }
    val greeting = when (suite) {
        WsSuiteApp.SHEETS -> "Home"
        WsSuiteApp.WRITER -> "Good afternoon"
        WsSuiteApp.SLIDES -> "Good afternoon"
    }
    val templates = when (suite) {
        WsSuiteApp.SHEETS -> listOf(
            "Blank workbook",
            "Household Budget",
            "Quarterly Sales Dashboard",
            "Gradebook"
        )
        WsSuiteApp.WRITER -> listOf(
            "Blank document",
            "Studio handbook (sample)",
            "Letter",
            "Resume"
        )
        WsSuiteApp.SLIDES -> listOf(
            "Blank presentation",
            "Startup Pitch Deck",
            "Quarterly Review",
            "Project Proposal"
        )
    }

    Row(modifier = Modifier.fillMaxSize().background(p.surfaceBg)) {
        // Left vibrant colored Office sidebar (exact match to frames 00:02 & 00:06)
        Column(
            modifier = Modifier
                .width(152.dp)
                .fillMaxHeight()
                .background(sidebarColor)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            // Back button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (suite == WsSuiteApp.SHEETS) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text("Back", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                } else {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val items: List<Triple<WsBackstageSection, ImageVector, Boolean>> = listOf(
                Triple(WsBackstageSection.HOME, Icons.Outlined.Home, true),
                Triple(WsBackstageSection.NEW, Icons.Outlined.AddBox, true),
                Triple(WsBackstageSection.OPEN, Icons.Outlined.FolderOpen, true),
                Triple(WsBackstageSection.SAVE, Icons.Outlined.Save, false),
                Triple(WsBackstageSection.SAVE_AS, Icons.Outlined.SaveAs, false),
                Triple(WsBackstageSection.EXPORT, Icons.Outlined.IosShare, false),
                Triple(WsBackstageSection.CLOSE, Icons.Outlined.Close, true)
            )

            items.forEach { (section, icon, enabled) ->
                val isSelected = activeSection == section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable {
                            when (section) {
                                WsBackstageSection.CLOSE -> onBack()
                                WsBackstageSection.SAVE -> onActionToast("Saved successfully")
                                WsBackstageSection.SAVE_AS -> onActionToast("Save As ready")
                                WsBackstageSection.EXPORT -> onActionToast("Exporting ${suite.label}...")
                                else -> onSelectSection(section)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        icon,
                        contentDescription = section.label,
                        tint = Color.White.copy(alpha = if (enabled || isSelected) 1f else 0.7f),
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = section.label,
                        color = Color.White.copy(alpha = if (enabled || isSelected) 1f else 0.72f),
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onActionToast("Shree Office — WorkSuite Desktop UI") }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = "About", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                Text("About", color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
            }
        }

        // Right clean white Backstage workspace
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(p.surfaceBg)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Text(
                text = when (activeSection) {
                    WsBackstageSection.NEW -> "New"
                    WsBackstageSection.OPEN -> "Open"
                    else -> greeting
                },
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                color = p.textPrimary
            )

            Spacer(Modifier.height(14.dp))

            if (activeSection == WsBackstageSection.OPEN) {
                Text("Recent files", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))
                val filtered = recentDocs.filter { it.suite == suite }
                if (filtered.isEmpty()) {
                    Text(
                        text = if (suite == WsSuiteApp.SHEETS) "No recent workbooks yet." else "No recent documents yet.",
                        fontSize = 13.sp,
                        color = p.textMuted
                    )
                } else {
                    filtered.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPickTemplate(suite, doc.title) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WsSuiteBadgeIcon(suite, size = 24.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                                Text("${doc.subtitle} • ${doc.timestampLabel}", fontSize = 11.5.sp, color = p.textMuted)
                            }
                        }
                    }
                }
            } else {
                Text("New", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))

                templates.forEachIndexed { idx, label ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .clickable { onPickTemplate(suite, label) }
                    ) {
                        val thumbHeight = if (suite == WsSuiteApp.WRITER) 180.dp else 118.dp
                        WsTemplateThumbnail(
                            suite = suite,
                            index = idx,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(thumbHeight)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label,
                            fontSize = 12.5.sp,
                            color = p.textPrimary,
                            fontWeight = FontWeight.Normal
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Recent", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Spacer(Modifier.height(6.dp))
                val recents = recentDocs.filter { it.suite == suite }
                if (recents.isEmpty()) {
                    Text(
                        text = if (suite == WsSuiteApp.SHEETS) "No recent workbooks yet." else "No recent documents yet.",
                        fontSize = 12.5.sp,
                        color = p.textMuted
                    )
                } else {
                    recents.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPickTemplate(suite, doc.title) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WsSuiteBadgeIcon(suite, size = 20.dp)
                            Column {
                                Text(doc.title, fontSize = 13.sp, color = p.textPrimary, fontWeight = FontWeight.Medium)
                                Text(doc.timestampLabel, fontSize = 11.sp, color = p.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
