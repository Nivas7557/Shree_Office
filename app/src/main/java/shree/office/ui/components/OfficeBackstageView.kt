package shree.office.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import shree.office.data.OfficeTemplateItem
import shree.office.data.OfficeTemplates
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.ui.theme.LocalCrystalTheme
import java.util.Calendar

// Full-screen WorkSuite-exact File Backstage overlay:
// Left branded sidebar (Word Blue / Excel Green / Slides Orange) + Right Templates & Document Info pane
@Composable
fun OfficeBackstageOverlay(
    visible: Boolean,
    tab: OpenTab,
    liveStatsSummary: String,
    nativeExtLabel: String,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onSave: () -> Unit,
    onSaveCopy: () -> Unit,
    onExportPdfShare: () -> Unit,
    onSavePdfToDevice: () -> Unit,
    onExportNative: () -> Unit,
    onExportCsv: (() -> Unit)? = null,
    onOpenExportDialog: () -> Unit,
    onRenameClick: () -> Unit,
    onPropertiesClick: () -> Unit,
    onNewSameType: () -> Unit,
    onCreateFromTemplate: ((OfficeTemplateItem) -> Unit)? = null,
    onLocalShare: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    onCloseTab: () -> Unit
) {
    BackHandler(enabled = visible, onBack = onBack)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        val colors = MaterialTheme.colorScheme
        val crystal = LocalCrystalTheme.current
        val suiteBrand = suiteBrandColor(tab.type)
        val sidebarGradient = remember(tab.type) {
            when (tab.type) {
                OfficeFileType.DOC -> Brush.verticalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF185ABD), Color(0xFF1E3A8A)))
                OfficeFileType.SHEET -> Brush.verticalGradient(listOf(Color(0xFF0E8A48), Color(0xFF107C41), Color(0xFF065F46)))
                OfficeFileType.SLIDE -> Brush.verticalGradient(listOf(Color(0xFFEA580C), Color(0xFFC43E1C), Color(0xFF9A3412)))
                OfficeFileType.PDF -> Brush.verticalGradient(listOf(Color(0xFFDC2626), Color(0xFFB91C1C), Color(0xFF7F1D1D)))
            }
        }
        val paneBg = if (crystal.isDark) Color(0xFF0D1422) else Color(0xFFF8FAFC)
        val templates = remember(tab.type) {
            OfficeTemplates.CATALOG.filter { it.type == tab.type }
        }
        val greeting = remember {
            val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            when {
                h < 12 -> "Good morning"
                h < 17 -> "Good afternoon"
                else -> "Good evening"
            }
        }
        var showInfoPane by remember(visible) { mutableStateOf(false) }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(paneBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("office_backstage_view")
        ) {
            // Left branded sidebar (exact WorkSuite File menu look)
            Column(
                modifier = Modifier
                    .widthIn(min = 128.dp, max = 164.dp)
                    .fillMaxHeight()
                    .background(sidebarGradient)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("backstage_back_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to document",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Back", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(6.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BackstageSidebarItem(Icons.Default.Home, "Home", active = false, onClick = onGoHome)
                    BackstageSidebarItem(Icons.AutoMirrored.Filled.NoteAdd, "New", active = !showInfoPane, onClick = { showInfoPane = false })
                    BackstageSidebarItem(Icons.Default.FolderOpen, "Open", active = false, onClick = onGoHome)
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f), modifier = Modifier.padding(vertical = 4.dp))
                    BackstageSidebarItem(Icons.Default.Save, "Save", onClick = onSave)
                    BackstageSidebarItem(Icons.Default.FileCopy, "Save As", onClick = onSaveCopy)
                    BackstageSidebarItem(Icons.Default.IosShare, nativeExtLabel.uppercase(), onClick = onExportNative)
                    if (onExportCsv != null) {
                        BackstageSidebarItem(Icons.Default.TableView, "CSV", onClick = onExportCsv)
                    }
                    BackstageSidebarItem(Icons.Default.PictureAsPdf, "Export PDF", onClick = onExportPdfShare)
                    BackstageSidebarItem(Icons.Default.Download, "Save PDF", onClick = onSavePdfToDevice)
                    if (onPrintClick != null) {
                        BackstageSidebarItem(Icons.Default.Print, "Print", onClick = onPrintClick)
                    }
                    if (onLocalShare != null) {
                        BackstageSidebarItem(Icons.Default.WifiTethering, "Wi-Fi Share", onClick = onLocalShare)
                    }
                    BackstageSidebarItem(Icons.Default.Share, "Share...", onClick = onOpenExportDialog)
                    HorizontalDivider(color = Color.White.copy(alpha = 0.22f), modifier = Modifier.padding(vertical = 4.dp))
                    BackstageSidebarItem(Icons.Default.DriveFileRenameOutline, "Rename", onClick = onRenameClick)
                    BackstageSidebarItem(Icons.Default.Info, "Info", active = showInfoPane, onClick = { showInfoPane = true })
                    BackstageSidebarItem(Icons.Default.Close, "Close", onClick = onCloseTab)
                }

                Text(
                    text = "Shree Office",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Right crystal content pane (greeting + live thumbnail cards + current file info)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greeting,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "${tab.fileEntry.title} • $liveStatsSummary",
                            fontSize = 11.5.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (showInfoPane) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Document Info",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (crystal.isDark) Color(0xFF161F30) else Color.White)
                                .border(0.85.dp, if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(tab.fileEntry.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                            Text("Format: ${nativeExtLabel.uppercase()} • ${if (tab.isDirty) "Unsaved changes" else "Saved"}", fontSize = 12.sp, color = suiteBrand, fontWeight = FontWeight.SemiBold)
                            Text(liveStatsSummary, fontSize = 12.sp, color = colors.onSurfaceVariant)
                            HorizontalDivider(color = colors.outline.copy(alpha = 0.22f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onRenameClick) {
                                    Text("Rename", fontSize = 12.sp)
                                }
                                Button(
                                    onClick = onPropertiesClick,
                                    colors = ButtonDefaults.buttonColors(containerColor = suiteBrand, contentColor = Color.White)
                                ) {
                                    Text("Full Properties", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "New",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurfaceVariant
                        )
                        TextButton(onClick = onNewSameType) {
                            Text("Blank +", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = suiteBrand)
                        }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(templates, key = { it.id }) { tpl ->
                            BackstageTemplateCard(
                                item = tpl,
                                brandColor = suiteBrand,
                                onClick = {
                                    if (onCreateFromTemplate != null) onCreateFromTemplate(tpl)
                                    else onNewSameType()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackstageSidebarItem(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(if (active) Color.White.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BackstageTemplateCard(
    item: OfficeTemplateItem,
    brandColor: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (crystal.isDark) Color(0xFF161F30) else Color.White)
                .border(0.9.dp, if (crystal.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            // Miniature crisp geometric document/grid/slide preview artwork
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                when (item.type) {
                    OfficeFileType.DOC -> {
                        val isBlank = item.id.contains("blank")
                        if (!isBlank) {
                            drawRoundRect(brandColor.copy(alpha = 0.78f), Offset.Zero, Size(w * 0.65f, 5.dp.toPx()), CornerRadius(2f, 2f))
                            for (i in 1..6) {
                                val y = i * h / 7.5f
                                val lineW = if (i % 3 == 0) w * 0.55f else w * 0.92f
                                drawRoundRect(Color(0xFF94A3B8).copy(alpha = 0.55f), Offset(0f, y), Size(lineW, 3.dp.toPx()), CornerRadius(1.5f, 1.5f))
                            }
                        }
                    }
                    OfficeFileType.SHEET -> {
                        val isBlank = item.id.contains("blank")
                        val cols = 5
                        val rows = 6
                        for (c in 0..cols) {
                            val x = w * c / cols
                            drawLine(Color(0xFF94A3B8).copy(alpha = 0.35f), Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                        }
                        for (r in 0..rows) {
                            val y = h * r / rows
                            drawLine(Color(0xFF94A3B8).copy(alpha = 0.35f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                        }
                        if (!isBlank) {
                            for (r in 1..4) {
                                val barW = w * (0.28f + (r * 0.16f).coerceAtMost(0.62f))
                                drawRoundRect(brandColor.copy(alpha = 0.72f), Offset(4f, r * h / rows + 3f), Size(barW, h / rows - 6f), CornerRadius(2f, 2f))
                            }
                        }
                    }
                    OfficeFileType.SLIDE -> {
                        drawRoundRect(brandColor.copy(alpha = 0.14f), Offset.Zero, size, CornerRadius(4f, 4f))
                        drawRoundRect(brandColor.copy(alpha = 0.85f), Offset(6f, h * 0.25f), Size(w * 0.55f, 7.dp.toPx()), CornerRadius(2f, 2f))
                        drawRoundRect(Color(0xFF94A3B8).copy(alpha = 0.55f), Offset(6f, h * 0.55f), Size(w * 0.75f, 4.dp.toPx()), CornerRadius(2f, 2f))
                    }
                    OfficeFileType.PDF -> Unit
                }
            }
        }
        Text(
            text = item.title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
