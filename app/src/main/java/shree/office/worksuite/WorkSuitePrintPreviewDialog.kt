package shree.office.worksuite

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shree.office.engine.PrintEngine
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import shree.office.ui.components.suiteAccentColor
import java.io.File

private enum class PrintStudioTab(val label: String, val icon: ImageVector) {
    PRINT("Print", Icons.Outlined.Print),
    PAGE_SETUP("Setup", Icons.Outlined.Tune),
    MARGINS_SCALE("Margins", Icons.Outlined.Margin),
    HEADERS("Header", Icons.Outlined.ViewHeadline)
}

// Desktop-style Interactive Print Preview & Page Setup Studio
@Composable
fun WsPrintPreviewDialog(
    tab: OpenTab,
    onSavePdf: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalWsPalette.current
    val accent = suiteAccentColor(tab.type)
    val isSheet = tab.type == OfficeFileType.SHEET
    val sheetNames = remember(tab.sheetWorkbook) {
        tab.sheetWorkbook?.sheets?.map { it.name }.orEmpty()
    }

    val initialSettings = remember(tab.tabId) {
        val docSetup = tab.docDocument?.pageSetup
        val paper = docSetup?.paperSize?.let { key ->
            PrintPaperSize.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        } ?: PrintPaperSize.A4
        PrintSettings(
            paperSize = paper,
            isLandscape = tab.type == OfficeFileType.SLIDE || (docSetup?.isLandscape == true),
            marginPreset = PrintMarginPreset.NORMAL,
            showGridlines = true,
            showHeaderFooter = true,
            rangeMode = if (isSheet) PrintRangeMode.SELECTED_SHEET else PrintRangeMode.ALL_PAGES,
            selectedSheetIndices = setOf(tab.sheetWorkbook?.activeSheetIndex ?: 0),
            headerText = docSetup?.headerText.orEmpty(),
            footerText = docSetup?.footerText.orEmpty()
        )
    }

    var settings by remember(tab.tabId) { mutableStateOf(initialSettings) }
    var activeTab by remember { mutableStateOf(PrintStudioTab.PRINT) }
    var previewZoom by remember { mutableIntStateOf(0) }
    var showMarginGuides by remember { mutableStateOf(false) }

    val previewFile = remember(tab.tabId) { File(context.cacheDir, "ws_print_prev_${tab.tabId.hashCode()}.pdf") }
    var totalPages by remember { mutableIntStateOf(0) }
    var currentPageIdx by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(true) }
    var pdfVersion by remember { mutableIntStateOf(0) }
    var fromPageTxt by remember { mutableStateOf("1") }
    var toPageTxt by remember { mutableStateOf("") }

    DisposableEffect(previewFile) {
        onDispose {
            previewBitmap = null
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { previewFile.delete() } }
        }
    }

    LaunchedEffect(tab.tabId, settings) {
        isRendering = true
        delay(80)
        val count = withContext(Dispatchers.IO) {
            try {
                PrintEngine.renderConfiguredPdf(context, tab, settings, previewFile)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                0
            }
        }
        totalPages = count
        if (currentPageIdx >= count) currentPageIdx = (count - 1).coerceAtLeast(0)
        pdfVersion++
        isRendering = false
    }

    LaunchedEffect(pdfVersion, currentPageIdx) {
        if (totalPages <= 0 || !previewFile.exists()) {
            previewBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(previewFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { r ->
                        val safe = currentPageIdx.coerceIn(0, (r.pageCount - 1).coerceAtLeast(0))
                        val pg = r.openPage(safe)
                        try {
                            val w = 860
                            val h = (w * (pg.height.toFloat() / pg.width.coerceAtLeast(1))).toInt().coerceIn(320, 1400)
                            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            out.eraseColor(AndroidColor.WHITE)
                            pg.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            out
                        } finally {
                            pg.close()
                        }
                    }
                }
            } catch (_: Exception) {
                null
            }
        }
        previewBitmap = bmp
    }

    fun launchPrint() {
        if (previewFile.exists() && previewFile.length() > 0L) {
            PrintEngine.printWithSystemManager(context, tab.fileEntry.title, previewFile, settings)
        } else {
            Toast.makeText(context, "Preview still rendering...", Toast.LENGTH_SHORT).show()
        }
    }

    val scaleSummary = if (settings.scalingMode == PrintScalingMode.CUSTOM) "${settings.customScalePct}%" else settings.scalingMode.label

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.chromeBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Desktop Quick Print Toolbar (icon-first interactive strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("print_close_btn")) {
                    Icon(Icons.Outlined.Close, "Close", tint = p.iconTint)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Print Studio", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                    Text(
                        "${settings.paperSize.label} (${paperDimensionsLabel(settings.paperSize, settings.isLandscape)}) • $scaleSummary",
                        fontSize = 10.sp,
                        color = p.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { settings = settings.copy(isLandscape = !settings.isLandscape) },
                    modifier = Modifier.testTag("print_quick_orient")
                ) {
                    Icon(Icons.Outlined.ScreenRotation, "Flip Orientation", tint = if (settings.isLandscape) accent else p.textSecondary)
                }
                IconButton(
                    onClick = { settings = settings.copy(isColor = !settings.isColor) },
                    modifier = Modifier.testTag("print_quick_color")
                ) {
                    Icon(if (settings.isColor) Icons.Outlined.ColorLens else Icons.Outlined.Palette, "Color Mode", tint = if (settings.isColor) accent else p.textSecondary)
                }
                if (isSheet) {
                    IconButton(onClick = { settings = settings.copy(showGridlines = !settings.showGridlines) }) {
                        Icon(Icons.Outlined.GridOn, "Gridlines", tint = if (settings.showGridlines) accent else p.textMuted)
                    }
                }
                IconButton(
                    onClick = {
                        settings = initialSettings
                        fromPageTxt = "1"
                        toPageTxt = ""
                        previewZoom = 0
                    },
                    modifier = Modifier.testTag("print_reset_btn")
                ) {
                    Icon(Icons.Outlined.RestartAlt, "Reset", tint = p.textSecondary)
                }
            }
            HorizontalDivider(color = p.divider)

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= 700.dp

                val previewPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod
                            .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFDCE2EC))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrintIconChip(
                                label = "Guides",
                                icon = Icons.Outlined.Margin,
                                selected = showMarginGuides,
                                accent = accent
                            ) { showMarginGuides = !showMarginGuides }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(0 to "Fit", 100 to "100%", 140 to "140%").forEach { (z, lbl) ->
                                    PrintIconChip(lbl, null, previewZoom == z, accent) { previewZoom = z }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .then(if (previewZoom > 0) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                previewBitmap != null -> {
                                    Surface(
                                        shadowElevation = 6.dp,
                                        shape = RoundedCornerShape(3.dp),
                                        color = Color.White,
                                        modifier = Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.14f), RoundedCornerShape(3.dp))
                                    ) {
                                        Box {
                                            val imgMod = when (previewZoom) {
                                                100 -> Modifier.width(340.dp).heightIn(max = if (wide) 560.dp else 300.dp)
                                                140 -> Modifier.width(480.dp).heightIn(max = if (wide) 620.dp else 320.dp)
                                                else -> Modifier.heightIn(max = if (wide) 520.dp else 245.dp)
                                            }
                                            Image(
                                                bitmap = previewBitmap!!.asImageBitmap(),
                                                contentDescription = "Print preview page ${currentPageIdx + 1}",
                                                contentScale = ContentScale.Fit,
                                                modifier = imgMod.padding(1.dp)
                                            )
                                            if (showMarginGuides) {
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .padding(
                                                            start = (settings.marginLeftPt / 4f).coerceIn(6f, 28f).dp,
                                                            end = (settings.marginRightPt / 4f).coerceIn(6f, 28f).dp,
                                                            top = (settings.marginTopPt / 4f).coerceIn(6f, 28f).dp,
                                                            bottom = (settings.marginBottomPt / 4f).coerceIn(6f, 28f).dp
                                                        )
                                                        .border(1.dp, accent.copy(alpha = 0.65f))
                                                )
                                            }
                                        }
                                    }
                                }
                                isRendering -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                                        Text("Rendering preview...", fontSize = 11.sp, color = p.textSecondary)
                                    }
                                }
                                else -> Text("No preview pages", fontSize = 12.sp, color = p.textMuted)
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(p.elevatedBg)
                                .border(0.7.dp, p.divider, CircleShape)
                                .padding(horizontal = 4.dp)
                        ) {
                            IconButton(onClick = { currentPageIdx = 0 }, enabled = currentPageIdx > 0) {
                                Icon(Icons.Outlined.FirstPage, "First page", tint = if (currentPageIdx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { currentPageIdx-- }, enabled = currentPageIdx > 0) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page", tint = if (currentPageIdx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = if (totalPages > 0) "${currentPageIdx + 1} / $totalPages" else "—",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = p.textPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(onClick = { currentPageIdx++ }, enabled = currentPageIdx < totalPages - 1) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page", tint = if (currentPageIdx < totalPages - 1) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { currentPageIdx = (totalPages - 1).coerceAtLeast(0) }, enabled = currentPageIdx < totalPages - 1) {
                                Icon(Icons.AutoMirrored.Outlined.LastPage, "Last page", tint = if (currentPageIdx < totalPages - 1) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                val settingsPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(modifier = mod) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.elevatedBg)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            PrintStudioTab.entries.forEach { st ->
                                val sel = activeTab == st
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                                        .border(if (sel) 1.dp else 0.6.dp, if (sel) accent else p.divider, RoundedCornerShape(8.dp))
                                        .clickable { activeTab = st }
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                        .testTag("print_tab_${st.name.lowercase()}"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(st.icon, null, tint = if (sel) accent else p.textSecondary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(st.label, fontSize = 10.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        HorizontalDivider(color = p.divider)

                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            label = "print_studio_tab"
                        ) { tabState ->
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(11.dp),
                                verticalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                item {
                                    when (tabState) {
                                        PrintStudioTab.PRINT -> PrintTabContent(
                                            settings = settings,
                                            isSheet = isSheet,
                                            sheetNames = sheetNames,
                                            fromPageTxt = fromPageTxt,
                                            toPageTxt = toPageTxt,
                                            accent = accent,
                                            onUpdateSettings = { settings = it },
                                            onFromPageChange = { clean ->
                                                fromPageTxt = clean
                                                settings = settings.copy(pageRangeFrom = clean.toIntOrNull() ?: 1)
                                            },
                                            onToPageChange = { clean ->
                                                toPageTxt = clean
                                                settings = settings.copy(pageRangeTo = clean.toIntOrNull() ?: 0)
                                            }
                                        )
                                        PrintStudioTab.PAGE_SETUP -> PageSetupTabContent(
                                            settings = settings,
                                            isSheet = isSheet,
                                            accent = accent,
                                            onUpdateSettings = { settings = it }
                                        )
                                        PrintStudioTab.MARGINS_SCALE -> MarginsScaleTabContent(
                                            settings = settings,
                                            accent = accent,
                                            onUpdateSettings = { settings = it }
                                        )
                                        PrintStudioTab.HEADERS -> HeadersLayoutTabContent(
                                            settings = settings,
                                            accent = accent,
                                            onUpdateSettings = { settings = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        previewPane(Modifier.weight(1.12f).fillMaxHeight())
                        settingsPane(Modifier.weight(0.95f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        previewPane(Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 320.dp))
                        settingsPane(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.elevatedBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onSavePdf != null) {
                    OutlinedButton(
                        onClick = { onDismiss(); onSavePdf() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("print_save_pdf_btn")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, null, tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("PDF", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    }
                }
                Button(
                    onClick = { launchPrint() },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("print_confirm_btn")
                ) {
                    Icon(Icons.Outlined.Print, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print (${settings.copies}×)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
