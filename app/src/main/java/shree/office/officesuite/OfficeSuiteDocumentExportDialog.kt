package shree.office.officesuite

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SaveAs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import shree.office.model.DocDocument
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.LocalCrystalTheme

enum class WsDocExportFormat(
    val id: String,
    val label: String,
    val ext: String,
    val mimeType: String,
    val description: String,
    val badgeColorHex: Long
) {
    PDF(
        id = "PDF",
        label = "PDF Document",
        ext = "pdf",
        mimeType = "application/pdf",
        description = "Paginated print-ready layout with fonts, tables & ink",
        badgeColorHex = 0xFFDC2626
    ),
    DOCX(
        id = "DOCX",
        label = "Word Document",
        ext = "docx",
        mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        description = "Editable OOXML (.docx) with rich styles & inline spans",
        badgeColorHex = 0xFF185ABD
    ),
    HTML(
        id = "HTML",
        label = "Web Page (HTML5)",
        ext = "html",
        mimeType = "text/html",
        description = "Self-contained styled HTML ready for browsers & email",
        badgeColorHex = 0xFF0F766E
    ),
    MD(
        id = "MD",
        label = "Markdown",
        ext = "md",
        mimeType = "text/markdown",
        description = "Clean GitHub-flavored Markdown with headings & tables",
        badgeColorHex = 0xFF6D28D9
    ),
    TXT(
        id = "TXT",
        label = "Plain Text",
        ext = "txt",
        mimeType = "text/plain",
        description = "Lightweight universal text without formatting markup",
        badgeColorHex = 0xFF475569
    );

    fun iconVector(): ImageVector = when (this) {
        PDF -> Icons.Outlined.PictureAsPdf
        DOCX -> Icons.Outlined.Description
        HTML -> Icons.Outlined.Language
        MD -> Icons.Outlined.Code
        TXT -> Icons.AutoMirrored.Outlined.Notes
    }
}

// Rich multi-format Export & Share modal for Writer documents (PDF, DOCX, HTML, Markdown, TXT)
@Composable
fun WsDocumentExportDialog(
    doc: DocDocument,
    documentTitle: String,
    pageCount: Int,
    onShareFormat: (format: String, includeHeaderFooter: Boolean, includeComments: Boolean) -> Unit,
    onSaveFormatToDevice: (format: String, mimeType: String, ext: String, includeHeaderFooter: Boolean, includeComments: Boolean) -> Unit,
    onOpenPrintPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalWsPalette.current
    val crystal = LocalCrystalTheme.current
    var selectedFormat by remember { mutableStateOf(WsDocExportFormat.PDF) }
    var includeHeaderFooter by remember {
        mutableStateOf(
            doc.pageSetup.headerText.isNotBlank() ||
                doc.pageSetup.footerText.isNotBlank() ||
                doc.pageSetup.showPageNumbers
        )
    }
    var includeComments by remember { mutableStateOf(doc.comments.isNotEmpty()) }

    val wordCount = remember(doc.blocks) {
        doc.blocks.sumOf { b -> b.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }
    }
    // Reflect actual exporter capabilities (DOCX now exports headers, footers, page numbers, and comments)
    val supportsHeaderFooter = selectedFormat == WsDocExportFormat.PDF ||
        selectedFormat == WsDocExportFormat.HTML ||
        selectedFormat == WsDocExportFormat.DOCX
    val supportsComments = doc.comments.isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = crystal.popoverBg,
            shadowElevation = 16.dp,
            border = BorderStroke(0.6.dp, crystal.hairlineBorder),
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 540.dp)
                .testTag("writer_export_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(p.writerBlue.copy(alpha = 0.14f))
                            .border(0.6.dp, p.writerBlue.copy(alpha = 0.32f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.IosShare,
                            contentDescription = "Export Document",
                            tint = p.writerBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Export Document",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.textPrimary
                        )
                        Text(
                            text = "$documentTitle.${selectedFormat.ext} • $wordCount words • ${pageCount.coerceAtLeast(1)} page(s)",
                            fontSize = 11.5.sp,
                            color = p.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("writer_export_close_btn")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Export Dialog", tint = p.textSecondary)
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = p.divider)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose Export Format",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textSecondary
                    )

                    WsDocExportFormat.entries.forEach { fmt ->
                        val isSelected = selectedFormat == fmt
                        val badgeColor = Color(fmt.badgeColorHex)
                        val cardBg by animateColorAsState(
                            targetValue = if (isSelected) p.writerBlue.copy(alpha = 0.11f) else p.elevatedBg,
                            label = "export_fmt_bg"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .springPressScale()
                                .clip(RoundedCornerShape(13.dp))
                                .background(cardBg)
                                .border(
                                    width = if (isSelected) 1.25.dp else 0.6.dp,
                                    color = if (isSelected) p.writerBlue else p.divider,
                                    shape = RoundedCornerShape(13.dp)
                                )
                                .clickable { selectedFormat = fmt }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("writer_export_fmt_${fmt.id.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(badgeColor.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = fmt.iconVector(),
                                    contentDescription = fmt.label,
                                    tint = badgeColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = fmt.label,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = p.textPrimary
                                    )
                                    Text(
                                        text = ".${fmt.ext}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(badgeColor.copy(alpha = 0.12f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = fmt.description,
                                    fontSize = 11.sp,
                                    color = p.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = p.writerBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Export Options",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textSecondary
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(p.elevatedBg)
                            .border(0.6.dp, p.divider, RoundedCornerShape(13.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include Header & Footer",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (supportsHeaderFooter) p.textPrimary else p.textMuted
                                )
                                Text(
                                    text = if (supportsHeaderFooter) {
                                        "Applies to PDF & HTML page output"
                                    } else {
                                        "Not included in ${selectedFormat.id} exports"
                                    },
                                    fontSize = 10.5.sp,
                                    color = p.textMuted
                                )
                            }
                            Switch(
                                checked = includeHeaderFooter && supportsHeaderFooter,
                                onCheckedChange = { includeHeaderFooter = it },
                                enabled = supportsHeaderFooter,
                                modifier = Modifier.testTag("writer_export_toggle_hf")
                            )
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = p.divider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include Comments (${doc.comments.size})",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (supportsComments) p.textPrimary else p.textMuted
                                )
                                Text(
                                    text = when {
                                        doc.comments.isEmpty() -> "No comments in this document"
                                        selectedFormat == WsDocExportFormat.DOCX -> "Saved inside .docx natively"
                                        else -> "Append review notes section on export"
                                    },
                                    fontSize = 10.5.sp,
                                    color = p.textMuted
                                )
                            }
                            Switch(
                                checked = includeComments && supportsComments,
                                onCheckedChange = { includeComments = it },
                                enabled = supportsComments,
                                modifier = Modifier.testTag("writer_export_toggle_comments")
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = p.divider)

                // Footer Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenPrintPreview()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("writer_export_print_btn")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Print", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onSaveFormatToDevice(
                                selectedFormat.id,
                                selectedFormat.mimeType,
                                selectedFormat.ext,
                                includeHeaderFooter,
                                includeComments
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("writer_export_save_btn")
                    ) {
                        Icon(Icons.Outlined.SaveAs, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save Copy", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            onDismiss()
                            onShareFormat(selectedFormat.id, includeHeaderFooter, includeComments)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = p.writerBlue),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("writer_export_share_btn")
                    ) {
                        Icon(Icons.Outlined.IosShare, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Share", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}
