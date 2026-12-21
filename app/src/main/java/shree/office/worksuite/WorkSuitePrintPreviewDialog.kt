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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import shree.office.engine.CrashLogger
import shree.office.engine.PrintEngine
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.twoFingerPinchZoom
import java.io.File

private enum class PrintStudioTab(val label: String, val icon: ImageVector) {
    PRINT("Print", Icons.Outlined.Print),
    PAGE_SETUP("Setup", Icons.Outlined.Tune),
    MARGINS_SCALE("Margins", Icons.Outlined.Margin),
    HEADERS("Header", Icons.Outlined.ViewHeadline)
}

// Desktop 2-Pane Interactive Print Preview & Page Setup Studio:
// Left Pane: 4 tabbed controls (Print, Setup, Margins, Header)
// Right Pane: Top Preview toolbar, scrollable/zoomable live PDF bitmap + margin guides, and bottom Share / Printer / Print bar
@Composable
fun WsPrintPreviewDialog(
    tab: OpenTab,
    onShareFile: () -> Unit = {},
    onSharePdf: () -> Unit = {},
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
    val printerTargets = remember { PrintEngine.discoverPrintTargets(context) }

    val initialSettings = remember(tab.tabId) {
        val activeSheet = tab.sheetWorkbook?.let { wb ->
            wb.sheets.getOrNull(wb.activeSheetIndex) ?: wb.sheets.firstOrNull()
        }
        val sheetSetup = activeSheet?.pageSetup
        val docSetup = tab.docDocument?.pageSetup
        val paperKey = if (isSheet) sheetSetup?.paperSize else docSetup?.paperSize
        val paper = paperKey?.let { key ->
            PrintPaperSize.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        } ?: PrintPaperSize.A4
        val marginPreset = if (isSheet && sheetSetup != null) {
            PrintMarginPreset.entries.firstOrNull { it.name.equals(sheetSetup.marginPreset, ignoreCase = true) }
                ?: PrintMarginPreset.NORMAL
        } else {
            PrintMarginPreset.NORMAL
        }
        PrintSettings(
            paperSize = paper,
            isLandscape = tab.type == OfficeFileType.SLIDE ||
                (if (isSheet) sheetSetup?.isLandscape == true else docSetup?.isLandscape == true),
            marginPreset = marginPreset,
            marginTopPt = if (isSheet && sheetSetup != null && marginPreset == PrintMarginPreset.CUSTOM) sheetSetup.marginTopPt else marginPreset.topPt,
            marginBottomPt = if (isSheet && sheetSetup != null && marginPreset == PrintMarginPreset.CUSTOM) sheetSetup.marginBottomPt else marginPreset.bottomPt,
            marginLeftPt = if (isSheet && sheetSetup != null && marginPreset == PrintMarginPreset.CUSTOM) sheetSetup.marginLeftPt else marginPreset.leftPt,
            marginRightPt = if (isSheet && sheetSetup != null && marginPreset == PrintMarginPreset.CUSTOM) sheetSetup.marginRightPt else marginPreset.rightPt,
            scalingMode = if (isSheet && sheetSetup?.fitToOnePage == true) PrintScalingMode.FIT_SHEET else PrintScalingMode.NO_SCALING,
            showGridlines = activeSheet?.showGridlines ?: true,
            showRowColHeadings = false,
            repeatHeaders = sheetSetup?.repeatHeaderRow ?: true,
            showHeaderFooter = true,
            rangeMode = if (isSheet) PrintRangeMode.SELECTED_SHEET else PrintRangeMode.ALL_PAGES,
            selectedSheetIndices = setOf(tab.sheetWorkbook?.activeSheetIndex ?: 0),
            headerText = if (isSheet) sheetSetup?.headerText.orEmpty() else docSetup?.headerText.orEmpty(),
            footerText = if (isSheet) sheetSetup?.footerText.orEmpty() else docSetup?.footerText.orEmpty()
        )
    }

    var settings by remember(tab.tabId) { mutableStateOf(initialSettings) }
    var activeTab by remember { mutableStateOf(PrintStudioTab.PRINT) }
    var previewScale by remember { mutableFloatStateOf(1f) }
    var showMarginGuides by remember { mutableStateOf(false) }
    var selectedPrinter by remember { mutableStateOf(printerTargets.first()) }
    var showPrinterMenu by remember { mutableStateOf(false) }
    var showShareMenu by remember { mutableStateOf(false) }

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
        delay(70)
        val count = withContext(Dispatchers.IO) {
            try {
                PrintEngine.renderConfiguredPdf(context, tab, settings, previewFile)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CrashLogger.recordThrowable(t, isFatal = false, tag = "PrintPreviewRender")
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
                            val w = 960
                            val h = (w * (pg.height.toFloat() / pg.width.coerceAtLeast(1))).toInt().coerceIn(320, 1520)
                            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            out.eraseColor(AndroidColor.WHITE)
                            pg.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            out
                        } finally {
                            pg.close()
                        }
                    }
                }
            } catch (t: Throwable) {
                CrashLogger.recordThrowable(t, isFatal = false, tag = "PrintPreviewBitmap")
                null
            }
        }
        previewBitmap = bmp
    }

    fun executePrintOrSavePdf() {
        if (selectedPrinter.isSavePdf) {
            if (onSavePdf != null) {
                onDismiss()
                onSavePdf()
            } else {
                onDismiss()
                onSharePdf()
            }
        } else if (previewFile.exists() && previewFile.length() > 0L) {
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
            // Compact Studio Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("print_close_btn")) {
                    Icon(Icons.Outlined.Close, "Close", tint = p.iconTint)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Print Studio", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                    Text(
                        "${settings.paperSize.label} (${paperDimensionsLabel(settings.paperSize, settings.isLandscape)} mm) • $scaleSummary",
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
                        previewScale = 1f
                    },
                    modifier = Modifier.testTag("print_reset_btn")
                ) {
                    Icon(Icons.Outlined.RestartAlt, "Reset", tint = p.textSecondary)
                }
            }
            HorizontalDivider(color = p.divider)

            // Always 2-Pane Desktop Split: Left Controls | Right Live Preview + Bottom Share/Printer/Print
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // LEFT PANE: 4-tab controls
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .background(p.chromeBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.elevatedBg)
                            .padding(horizontal = 5.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        PrintStudioTab.entries.forEach { st ->
                            val sel = activeTab == st
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (sel) accent.copy(alpha = 0.17f) else p.inputBg)
                                    .border(if (sel) 1.dp else 0.6.dp, if (sel) accent else p.divider, RoundedCornerShape(7.dp))
                                    .clickable { activeTab = st }
                                    .padding(vertical = 5.dp, horizontal = 2.dp)
                                    .testTag("print_tab_${st.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(st.icon, null, tint = if (sel) accent else p.textSecondary, modifier = Modifier.size(14.dp))
                                Text(
                                    st.label,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sel) accent else p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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

                VerticalDivider(color = p.divider)

                // RIGHT PANE: Preview Canvas + Top Controls + Bottom Share/Printer/Print Bar
                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFDCE2EC))
                ) {
                    // Preview Top Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.elevatedBg.copy(alpha = 0.72f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PrintIconChip(
                            label = "Guides",
                            icon = Icons.Outlined.Margin,
                            selected = showMarginGuides,
                            accent = accent
                        ) { showMarginGuides = !showMarginGuides }

                        listOf(1f to "Fit", 1.35f to "135%", 1.8f to "180%").forEach { (z, lbl) ->
                            val selected = kotlin.math.abs(previewScale - z) < 0.08f
                            PrintIconChip(lbl, null, selected, accent) { previewScale = z }
                        }
                    }
                    HorizontalDivider(color = p.divider)

                    // Center Scrollable & Pinch-Zoomable PDF Sheet Canvas
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .twoFingerPinchZoom { factor ->
                                previewScale = (previewScale * factor).coerceIn(0.8f, 2.5f)
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val fitWidth = (maxWidth - 8.dp).coerceAtLeast(120.dp)
                        val fitHeight = (maxHeight - 8.dp).coerceAtLeast(160.dp)
                        val zoomActive = previewScale > 1.05f

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (zoomActive) Modifier.horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState()) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                previewBitmap != null -> {
                                    val bmp = previewBitmap!!
                                    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                                    val baseW = if (fitWidth / aspect <= fitHeight) fitWidth else fitHeight * aspect
                                    val baseH = baseW / aspect
                                    val dispW = baseW * previewScale
                                    val dispH = baseH * previewScale

                                    Surface(
                                        shadowElevation = 6.dp,
                                        shape = RoundedCornerShape(3.dp),
                                        color = Color.White,
                                        modifier = Modifier
                                            .size(dispW, dispH)
                                            .border(0.6.dp, Color.Black.copy(alpha = 0.16f), RoundedCornerShape(3.dp))
                                    ) {
                                        Box(Modifier.fillMaxSize()) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Print preview page ${currentPageIdx + 1}",
                                                contentScale = ContentScale.FillBounds,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            if (showMarginGuides) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(
                                                            start = (settings.marginLeftPt / 4.2f * previewScale).coerceIn(4f, 44f).dp,
                                                            end = (settings.marginRightPt / 4.2f * previewScale).coerceIn(4f, 44f).dp,
                                                            top = (settings.marginTopPt / 4.2f * previewScale).coerceIn(4f, 44f).dp,
                                                            bottom = (settings.marginBottomPt / 4.2f * previewScale).coerceIn(4f, 44f).dp
                                                        )
                                                        .border(1.dp, accent.copy(alpha = 0.72f))
                                                )
                                            }
                                        }
                                    }
                                }
                                isRendering -> {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                                        Text("Rendering PDF...", fontSize = 11.sp, color = p.textSecondary)
                                    }
                                }
                                else -> Text("No preview pages", fontSize = 12.sp, color = p.textMuted)
                            }
                        }

                        // Floating compact page pager
                        if (totalPages > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(1.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .clip(CircleShape)
                                    .background(p.elevatedBg.copy(alpha = 0.94f))
                                    .border(0.7.dp, p.divider, CircleShape)
                                    .padding(horizontal = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { currentPageIdx = 0 },
                                    enabled = currentPageIdx > 0,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.FirstPage, "First", tint = if (currentPageIdx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { currentPageIdx-- },
                                    enabled = currentPageIdx > 0,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Prev", tint = if (currentPageIdx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = "${currentPageIdx + 1}/$totalPages",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.textPrimary,
                                    modifier = Modifier.padding(horizontal = 3.dp)
                                )
                                IconButton(
                                    onClick = { currentPageIdx++ },
                                    enabled = currentPageIdx < totalPages - 1,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next", tint = if (currentPageIdx < totalPages - 1) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { currentPageIdx = (totalPages - 1).coerceAtLeast(0) },
                                    enabled = currentPageIdx < totalPages - 1,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.LastPage, "Last", tint = if (currentPageIdx < totalPages - 1) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = p.divider)

                    // Preview Bottom Bar: Share Dropdown | Printers Dropdown | Print Action Button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(p.elevatedBg)
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Printers Dropdown Selector (System print services + Print to PDF)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(p.inputBg)
                                    .border(0.8.dp, p.divider, RoundedCornerShape(8.dp))
                                    .clickable { showPrinterMenu = true }
                                    .padding(horizontal = 9.dp, vertical = 7.dp)
                                    .testTag("print_printer_dropdown"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    if (selectedPrinter.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                                    null,
                                    tint = if (selectedPrinter.isSavePdf) Color(0xFFDC2626) else accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(selectedPrinter.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(selectedPrinter.subtitle, fontSize = 9.sp, color = p.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Outlined.KeyboardArrowDown, "Choose printer", tint = p.textSecondary, modifier = Modifier.size(16.dp))
                            }

                            DropdownMenu(
                                expanded = showPrinterMenu,
                                onDismissRequest = { showPrinterMenu = false },
                                containerColor = p.elevatedBg
                            ) {
                                printerTargets.forEach { target ->
                                    WsMenuItem(
                                        text = target.label,
                                        onClick = {
                                            selectedPrinter = target
                                            showPrinterMenu = false
                                        },
                                        leading = {
                                            Icon(
                                                if (target.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                                                null,
                                                tint = if (target.isSavePdf) Color(0xFFDC2626) else accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        },
                                        selected = selectedPrinter.id == target.id,
                                        subtitle = target.subtitle
                                    )
                                }
                            }
                        }

                        // Share Dropdown + Primary Print Button Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                OutlinedButton(
                                    onClick = { showShareMenu = true },
                                    shape = RoundedCornerShape(9.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.height(48.dp).testTag("print_share_menu_btn")
                                ) {
                                    Icon(Icons.Outlined.IosShare, null, tint = p.iconTint, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = p.textMuted, modifier = Modifier.size(14.dp))
                                }
                                DropdownMenu(
                                    expanded = showShareMenu,
                                    onDismissRequest = { showShareMenu = false },
                                    containerColor = p.elevatedBg
                                ) {
                                    WsMenuItem(
                                        text = "Share as File",
                                        onClick = {
                                            showShareMenu = false
                                            onDismiss()
                                            onShareFile()
                                        },
                                        leading = { Icon(Icons.Outlined.Description, null, tint = accent, modifier = Modifier.size(17.dp)) },
                                        subtitle = tab.type.displayName
                                    )
                                    WsMenuItem(
                                        text = "Share as PDF",
                                        onClick = {
                                            showShareMenu = false
                                            onDismiss()
                                            onSharePdf()
                                        },
                                        leading = { Icon(Icons.Outlined.PictureAsPdf, null, tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp)) },
                                        subtitle = "Export & send rendered PDF"
                                    )
                                }
                            }

                            Button(
                                onClick = { executePrintOrSavePdf() },
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                shape = RoundedCornerShape(9.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("print_confirm_btn")
                            ) {
                                Icon(
                                    if (selectedPrinter.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                                    null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    if (selectedPrinter.isSavePdf) "Save PDF" else "Print (${settings.copies}×)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
