package shree.office.worksuite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Fully live Backstage File View connected to real Save, Save As, Export PDF, Open Tab, Close Document, and real Templates!
@Composable
fun WsBackstageView(
    suite: WsSuiteApp,
    activeSection: WsBackstageSection,
    recentDocs: List<WsRecentDoc>,
    onBack: () -> Unit,
    onSelectSection: (WsBackstageSection) -> Unit,
    onOpenRecentDoc: (tabId: String) -> Unit,
    onPickTemplate: (suite: WsSuiteApp, templateId: String) -> Unit,
    onSaveNow: () -> Unit,
    onSaveAs: () -> Unit,
    onExportPdf: () -> Unit,
    onCloseDocument: () -> Unit = onBack,
    @Suppress("UNUSED_PARAMETER") onActionToast: (String) -> Unit = {}
) {
    val p = LocalWsPalette.current
    var showAboutDialog by remember { mutableStateOf(false) }
    val sidebarColor = when (suite) {
        WsSuiteApp.SHEETS -> p.sheetsSidebar
        WsSuiteApp.WRITER -> p.writerSidebar
        WsSuiteApp.SLIDES -> p.slidesSidebar
    }
    val greeting = when (suite) {
        WsSuiteApp.SHEETS -> "Home"
        else -> "Good afternoon"
    }
    // Mapped directly to real Shree Office built-in template IDs in OfficeTemplates.kt!
    val templates = when (suite) {
        WsSuiteApp.SHEETS -> listOf(
            "xl_blank" to "Blank Workbook",
            "xl_budget" to "Monthly Budget",
            "xl_gst" to "GST Sales Register",
            "xl_sales" to "KPI Tracker",
            "xl_emi" to "Loan EMI Schedule"
        )
        WsSuiteApp.WRITER -> listOf(
            "doc_blank" to "Blank Document",
            "doc_proposal" to "Official Letter",
            "doc_resume" to "Resume (CV)",
            "doc_meeting" to "Meeting Minutes",
            "doc_invoice" to "GST Tax Invoice"
        )
        WsSuiteApp.SLIDES -> listOf(
            "ppt_blank" to "Blank Presentation",
            "ppt_pitch" to "Business Deck",
            "ppt_review" to "Quarterly Review",
            "ppt_product" to "Project Overview"
        )
    }

    Row(modifier = Modifier.fillMaxSize().background(p.surfaceBg)) {
        Column(
            modifier = Modifier
                .width(152.dp)
                .fillMaxHeight()
                .background(sidebarColor)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(14.dp))
                }
                Text("Back", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }

            Spacer(Modifier.height(10.dp))

            val items: List<Pair<WsBackstageSection, ImageVector>> = listOf(
                WsBackstageSection.HOME to Icons.Outlined.Home,
                WsBackstageSection.NEW to Icons.Outlined.AddBox,
                WsBackstageSection.OPEN to Icons.Outlined.FolderOpen,
                WsBackstageSection.SAVE to Icons.Outlined.Save,
                WsBackstageSection.SAVE_AS to Icons.Outlined.SaveAs,
                WsBackstageSection.EXPORT to Icons.Outlined.IosShare,
                WsBackstageSection.CLOSE to Icons.Outlined.Close
            )

            items.forEach { (section, icon) ->
                val isSelected = activeSection == section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable {
                            when (section) {
                                // Close active document tab instead of merely dismissing backstage
                                WsBackstageSection.CLOSE -> onCloseDocument()
                                WsBackstageSection.SAVE -> { onSaveNow(); onBack() }
                                WsBackstageSection.SAVE_AS -> onSaveAs()
                                WsBackstageSection.EXPORT -> { onExportPdf(); onBack() }
                                else -> onSelectSection(section)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(icon, contentDescription = section.label, tint = Color.White, modifier = Modifier.size(17.dp))
                    Text(section.label, color = Color.White, fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showAboutDialog = true }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.Info, contentDescription = "About", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                Text("About", color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(p.surfaceBg)
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Text(
                text = when (activeSection) {
                    WsBackstageSection.NEW -> "New"
                    WsBackstageSection.OPEN -> "Open Tabs & Recent"
                    else -> greeting
                },
                fontSize = 22.sp,
                fontWeight = FontWeight.Normal,
                color = p.textPrimary
            )

            Spacer(Modifier.height(14.dp))

            if (activeSection == WsBackstageSection.OPEN) {
                if (recentDocs.isEmpty()) {
                    Text("No open documents yet.", fontSize = 13.sp, color = p.textMuted)
                } else {
                    recentDocs.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenRecentDoc(doc.id); onBack() }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WsSuiteBadgeIcon(doc.suite, size = 24.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                                Text("${doc.subtitle} • ${doc.timestampLabel}", fontSize = 11.5.sp, color = p.textMuted)
                            }
                        }
                    }
                }
            } else {
                Text("Templates", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary)
                Spacer(Modifier.height(10.dp))

                templates.forEachIndexed { idx, (tplId, label) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clickable { onPickTemplate(suite, tplId) }
                    ) {
                        val thumbHeight = if (suite == WsSuiteApp.WRITER) 150.dp else 108.dp
                        WsTemplateThumbnail(
                            suite = suite,
                            index = idx % 4,
                            templateId = tplId,
                            modifier = Modifier.fillMaxWidth().height(thumbHeight).clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(label, fontSize = 12.5.sp, color = p.textPrimary)
                    }
                }
            }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("Shree Office") },
            text = {
                Text(
                    "Desktop-grade mobile productivity suite supporting DOCX, XLSX, PPTX, CSV, and PDF.\n\n" +
                        "Includes offline 190+ spreadsheet formulas, paginated document layout, slide decks, PDF export, and system printing."
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
