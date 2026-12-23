package shree.office.officesuite

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.model.FileEntry

// Interactive left-side File overlay drawer styled after desktop Backstage without closing the live editor workspace
@Composable
fun WsBackstageView(
    suite: WsSuiteApp,
    documentTitle: String,
    documentSummary: String,
    pageSetupSummary: String,
    autoSave: Boolean,
    activeSection: WsBackstageSection,
    recentDocs: List<WsRecentDoc>,
    onBack: () -> Unit,
    onSelectSection: (WsBackstageSection) -> Unit,
    onOpenRecentDoc: (tabId: String) -> Unit,
    onOpenRecentFile: (FileEntry) -> Unit,
    onImportDeviceFile: () -> Unit,
    onPickTemplate: (suite: WsSuiteApp, templateId: String) -> Unit,
    onSaveNow: () -> Unit,
    onRenameSaveAs: (String) -> Unit,
    onOpenSaveAsFolderPicker: (() -> Unit)? = null,
    currentFolderLabel: String = "App Workspace",
    onOpenPrintPreview: () -> Unit,
    onShareOriginal: () -> Unit,
    onExportPdf: () -> Unit,
    onSavePdfCopy: (() -> Unit)?,
    onOpenExportOptions: (() -> Unit)? = null,
    onToggleAutoSave: () -> Unit,
    onCloseDocument: () -> Unit
) {
    val p = LocalWsPalette.current
    // Follow the user's active crystal UI theme instead of solid hardcoded green/blue/orange blocks
    val accent = p.themeAccent
    val sidebarColor = p.chromeBg

    // Suite-specific Blank + 4 predefined starter templates mapped directly to OfficeTemplates.kt IDs
    val templates = when (suite) {
        WsSuiteApp.WRITER -> listOf(
            "doc_blank" to "Blank Document",
            "doc_welcome_guide" to "Feature & Usage Guide",
            "doc_exec_brief" to "Executive Brief",
            "doc_proposal" to "Official Letter",
            "doc_resume" to "Modern Resume (CV)"
        )
        WsSuiteApp.SHEETS -> listOf(
            "xl_blank" to "Blank Workbook",
            "xl_project_tracker" to "Project Budget & KPI",
            "xl_budget" to "Monthly Budget",
            "xl_gst" to "GST Sales Register",
            "xl_emi" to "Loan EMI Schedule"
        )
        WsSuiteApp.SLIDES -> listOf(
            "ppt_blank" to "Blank Presentation",
            "ppt_strategy_deck" to "Feature & Strategy Deck",
            "ppt_pitch" to "Executive Brief Deck",
            "ppt_review" to "Quarterly Review",
            "ppt_product" to "Release Overview"
        )
        WsSuiteApp.PDF -> emptyList()
    }

    val suiteRecentDocs = remember(recentDocs, suite) {
        recentDocs.filter { it.suite == suite }
    }

    var saveAsTitle by remember(documentTitle) { mutableStateOf(documentTitle) }

    Row(modifier = Modifier.fillMaxSize().background(p.surfaceBg)) {
        // Theme-matched left File overlay rail with Back Arrow + hairline accent active indicators
        Column(
            modifier = Modifier
                .width(130.dp)
                .fillMaxHeight()
                .background(p.chromeBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.elevatedBg)
                    .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("backstage_back_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to editor",
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "Back",
                    color = p.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.55.dp, color = p.divider)
            Spacer(Modifier.height(8.dp))

            val navItems: List<Pair<WsBackstageSection, ImageVector>> = listOf(
                WsBackstageSection.SAVE to Icons.Outlined.Save,
                WsBackstageSection.SAVE_AS to Icons.Outlined.SaveAs,
                WsBackstageSection.OPEN to Icons.Outlined.FolderOpen,
                WsBackstageSection.RECENT to Icons.Outlined.History,
                WsBackstageSection.NEW to Icons.Outlined.AddBox,
                WsBackstageSection.PRINT_PREVIEW to Icons.Outlined.Print,
                WsBackstageSection.SHARE to Icons.Outlined.IosShare,
                WsBackstageSection.INFO to Icons.Outlined.Info,
                WsBackstageSection.CLOSE to Icons.Outlined.Close
            )

            navItems.forEach { (section, icon) ->
                val isSelected = activeSection == section
                val isDestructive = section == WsBackstageSection.CLOSE
                val itemTint = when {
                    isSelected -> accent
                    isDestructive -> p.dangerRed
                    else -> p.iconTint
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .border(
                            width = if (isSelected) 0.55.dp else 0.dp,
                            color = if (isSelected) accent.copy(alpha = 0.42f) else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            when (section) {
                                WsBackstageSection.SAVE -> {
                                    onSaveNow()
                                    onBack()
                                }
                                WsBackstageSection.CLOSE -> onCloseDocument()
                                else -> onSelectSection(section)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("backstage_nav_${section.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(18.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) accent else Color.Transparent)
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = section.label,
                        tint = itemTint,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = section.label,
                        color = if (isSelected) accent else if (isDestructive) p.dangerRed else p.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        VerticalDivider(thickness = 0.55.dp, color = p.divider)

        // Interactive right pane updating smoothly based on active File section
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(p.surfaceBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (activeSection) {
                            WsBackstageSection.RECENT -> "Recent ${suite.label}"
                            WsBackstageSection.NEW -> "New ${suite.label}"
                            WsBackstageSection.OPEN -> "Open Document"
                            WsBackstageSection.SAVE_AS -> "Save As / Rename"
                            WsBackstageSection.PRINT_PREVIEW -> "Print & Page Setup"
                            WsBackstageSection.SHARE -> "Share & Export"
                            WsBackstageSection.INFO -> "Document Info"
                            else -> activeSection.label
                        },
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.textPrimary
                    )
                    Text(
                        text = documentTitle,
                        fontSize = 12.sp,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.55.dp, color = p.divider)
            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = activeSection,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "backstage_pane_transition"
            ) { current ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (current) {
                        WsBackstageSection.RECENT -> {
                            if (suiteRecentDocs.isEmpty()) {
                                WsOverlayActionCard(
                                    title = "No recent ${suite.label} files yet",
                                    subtitle = "Create from templates or import from device storage.",
                                    icon = Icons.Outlined.History,
                                    accent = accent,
                                    onClick = { onSelectSection(WsBackstageSection.NEW) }
                                )
                            } else {
                                suiteRecentDocs.forEach { doc ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(p.elevatedBg)
                                            .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
                                            .clickable {
                                                val entry = doc.fileEntry
                                                if (entry != null) onOpenRecentFile(entry) else onOpenRecentDoc(doc.id)
                                                onBack()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("backstage_recent_${doc.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                                    ) {
                                        WsSuiteBadgeIcon(doc.suite, size = 24.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = doc.title,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${doc.subtitle} • ${doc.timestampLabel}",
                                                fontSize = 11.5.sp,
                                                color = p.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        WsBackstageSection.NEW -> {
                            templates.forEachIndexed { idx, (tplId, label) ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(p.elevatedBg)
                                        .border(0.55.dp, p.divider, RoundedCornerShape(14.dp))
                                        .clickable {
                                            onPickTemplate(suite, tplId)
                                        }
                                        .padding(10.dp)
                                        .testTag("backstage_template_$tplId")
                                ) {
                                    val thumbHeight = if (suite == WsSuiteApp.WRITER) 118.dp else 92.dp
                                    WsTemplateThumbnail(
                                        suite = suite,
                                        index = idx % 4,
                                        templateId = tplId,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(thumbHeight)
                                            .clip(RoundedCornerShape(6.dp))
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = p.textPrimary
                                    )
                                }
                            }
                        }

                        WsBackstageSection.OPEN -> {
                            WsOverlayActionCard(
                                title = "Browse Device Storage",
                                subtitle = "Import .docx, .xlsx, .pptx, .csv, or .pdf directly",
                                icon = Icons.Outlined.FolderOpen,
                                accent = accent,
                                tag = "backstage_browse_device_btn",
                                onClick = {
                                    onBack()
                                    onImportDeviceFile()
                                }
                            )
                            if (suiteRecentDocs.isNotEmpty()) {
                                Text(
                                    text = "Open & Recent ${suite.label}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.textSecondary
                                )
                                suiteRecentDocs.take(6).forEach { doc ->
                                    WsOverlayActionCard(
                                        title = doc.title,
                                        subtitle = "${doc.subtitle} • ${doc.timestampLabel}",
                                        icon = Icons.Outlined.Description,
                                        accent = accent,
                                        onClick = {
                                            val entry = doc.fileEntry
                                            if (entry != null) onOpenRecentFile(entry) else onOpenRecentDoc(doc.id)
                                            onBack()
                                        }
                                    )
                                }
                            }
                        }

                        WsBackstageSection.SAVE_AS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(p.elevatedBg)
                                    .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Rename & Save Document",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.textPrimary
                                )
                                OutlinedTextField(
                                    value = saveAsTitle,
                                    onValueChange = { saveAsTitle = it },
                                    singleLine = true,
                                    label = { Text("Document Name") },
                                    modifier = Modifier.fillMaxWidth().testTag("backstage_save_as_input")
                                )
                                Text(
                                    text = "Current folder: $currentFolderLabel",
                                    fontSize = 11.5.sp,
                                    color = p.textSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val clean = saveAsTitle.trim()
                                            if (clean.isNotEmpty()) {
                                                onRenameSaveAs(clean)
                                                onBack()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                            .testTag("backstage_save_as_confirm")
                                    ) {
                                        Text("Save Now", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    }
                                    if (onOpenSaveAsFolderPicker != null) {
                                        OutlinedButton(
                                            onClick = { onOpenSaveAsFolderPicker() },
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                                .testTag("backstage_save_as_folder_btn")
                                        ) {
                                            Text("Choose Folder…")
                                        }
                                    } else if (onSavePdfCopy != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onBack()
                                                onSavePdfCopy()
                                            },
                                            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Save PDF")
                                        }
                                    }
                                }
                                if (onOpenSaveAsFolderPicker != null && onSavePdfCopy != null) {
                                    OutlinedButton(
                                        onClick = {
                                            onBack()
                                            onSavePdfCopy()
                                        },
                                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text("Export Copy as PDF")
                                    }
                                }
                            }
                        }

                        WsBackstageSection.PRINT_PREVIEW -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(p.elevatedBg)
                                    .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Print,
                                        contentDescription = "Print setup",
                                        tint = accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Print Studio & Page Layout",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = p.textPrimary
                                        )
                                        Text(
                                            text = "Android System Print & High-Res PDF",
                                            fontSize = 11.5.sp,
                                            color = p.textMuted
                                        )
                                    }
                                }
                                HorizontalDivider(color = p.divider)
                                Text(
                                    text = pageSetupSummary,
                                    fontSize = 12.5.sp,
                                    color = p.textSecondary,
                                    lineHeight = 18.sp
                                )
                                Button(
                                    onClick = {
                                        onBack()
                                        onOpenPrintPreview()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("backstage_open_print_preview_btn")
                                ) {
                                    Icon(Icons.Outlined.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Open Print Preview", color = Color.White, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        WsBackstageSection.SHARE -> {
                            WsOverlayActionCard(
                                title = "Share Original Office File",
                                subtitle = "Send native OOXML (.docx / .xlsx / .pptx)",
                                icon = Icons.Outlined.Share,
                                accent = accent,
                                tag = "backstage_share_ooxml_btn",
                                onClick = {
                                    onBack()
                                    onShareOriginal()
                                }
                            )
                            WsOverlayActionCard(
                                title = "Share Exported PDF",
                                subtitle = "Render paginated PDF and open Android Share sheet",
                                icon = Icons.Outlined.PictureAsPdf,
                                accent = accent,
                                tag = "backstage_share_pdf_btn",
                                onClick = {
                                    onBack()
                                    onExportPdf()
                                }
                            )
                            if (onSavePdfCopy != null) {
                                WsOverlayActionCard(
                                    title = "Save PDF Copy to Device",
                                    subtitle = "Choose folder to export a high-res PDF file",
                                    icon = Icons.Outlined.SaveAs,
                                    accent = accent,
                                    tag = "backstage_save_pdf_copy_btn",
                                    onClick = {
                                        onBack()
                                        onSavePdfCopy()
                                    }
                                )
                            }
                            if (onOpenExportOptions != null) {
                                WsOverlayActionCard(
                                    title = "Export & Format Options...",
                                    subtitle = "Export as PDF, DOCX, HTML, Markdown, or TXT",
                                    icon = Icons.Outlined.IosShare,
                                    accent = accent,
                                    tag = "backstage_export_options_btn",
                                    onClick = {
                                        onBack()
                                        onOpenExportOptions()
                                    }
                                )
                            }
                        }

                        WsBackstageSection.INFO -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(p.elevatedBg)
                                    .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Document Properties",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.textPrimary
                                )
                                Text(
                                    text = documentSummary,
                                    fontSize = 12.5.sp,
                                    color = p.textSecondary,
                                    lineHeight = 19.sp
                                )
                                HorizontalDivider(color = p.divider)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Auto-Save",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.textPrimary
                                        )
                                        Text(
                                            text = "Persist edits to disk automatically",
                                            fontSize = 11.5.sp,
                                            color = p.textMuted
                                        )
                                    }
                                    Switch(checked = autoSave, onCheckedChange = { onToggleAutoSave() })
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

// Interactive action row card inside the right pane of the File drawer overlay
@Composable
private fun WsOverlayActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String? = null,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.elevatedBg)
            .border(0.55.dp, p.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(19.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = p.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
