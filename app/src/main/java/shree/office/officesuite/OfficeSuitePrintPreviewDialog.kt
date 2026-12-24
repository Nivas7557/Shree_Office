package shree.office.officesuite

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import shree.office.ShreeOfficeApplication
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.twoFingerPinchZoom
import java.io.File
import kotlin.math.abs

private enum class PrintStudioPane(val label: String, val icon: ImageVector) {
    SETTINGS("Print Settings", Icons.Outlined.Tune),
    PREVIEW("Print Preview", Icons.Outlined.Preview)
}

// Adaptive Print Studio:
// - Compact/Mobile: clean bottom-tabbed layout switching smoothly between Print Settings and Print Preview
// - Expanded/Tablet: spacious side-by-side split with hairline crystal borders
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
    val accent = p.themeAccent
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
    var activePane by remember { mutableStateOf(PrintStudioPane.PREVIEW) }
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

    // Clean up temporary preview PDF on application IO scope so closing dialog never leaks a CoroutineScope.
    DisposableEffect(previewFile) {
        onDispose {
            previewBitmap = null
            val toDelete = previewFile
            ShreeOfficeApplication.appScope.launch { runCatching { toDelete.delete() } }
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
        // Release stale page bitmap before decoding next page to avoid holding two large bitmaps concurrently.
        previewBitmap = null
        val bmp = withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(previewFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { r ->
                        val safe = currentPageIdx.coerceIn(0, (r.pageCount - 1).coerceAtLeast(0))
                        val pg = r.openPage(safe)
                        try {
                            val w = 960
                            val h = (w * (pg.height.toFloat() / pg.width.coerceAtLeast(1))).toInt().coerceIn(320, 1440)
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

    val settingsScrollContent: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp)
        ) {
            CompactPrintSettingsForm(
                settings = settings,
                isSheet = isSheet,
                sheetNames = sheetNames,
                printerTargets = printerTargets,
                selectedPrinter = selectedPrinter,
                fromPageTxt = fromPageTxt,
                toPageTxt = toPageTxt,
                accent = accent,
                onSelectPrinter = { selectedPrinter = it },
                onOpenAdvancedPageSetup = {
                    if (previewFile.exists() && previewFile.length() > 0L) {
                        PrintEngine.printWithSystemManager(context, tab.fileEntry.title, previewFile, settings)
                    }
                },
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
        }
    }

    val previewCanvasContent: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFE5EAF2))
        ) {
            // Slim toolbar: Guides toggle + Fit / 135% / 180% presets + conditional Reset 100% chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.elevatedBg.copy(alpha = 0.85f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrintIconChip(
                    label = "Guides",
                    icon = Icons.Outlined.Margin,
                    selected = showMarginGuides,
                    accent = accent
                ) { showMarginGuides = !showMarginGuides }

                listOf(1f to "Fit", 1.35f to "135%", 1.8f to "180%").forEach { (z, lbl) ->
                    val selected = abs(previewScale - z) < 0.08f
                    PrintIconChip(lbl, null, selected, accent) { previewScale = z }
                }

                AnimatedVisibility(visible = abs(previewScale - 1f) > 0.05f, enter = fadeIn(), exit = fadeOut()) {
                    PrintIconChip("Reset 100%", Icons.Outlined.RestartAlt, true, accent) { previewScale = 1f }
                }
            }
            HorizontalDivider(thickness = 0.55.dp, color = p.divider)
            if (isRendering && previewBitmap != null) {
                LinearProgressIndicator(color = accent, modifier = Modifier.fillMaxWidth().height(2.dp))
            }

            // Pinch-zoomable PDF page stage
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .twoFingerPinchZoom { factor ->
                        previewScale = (previewScale * factor).coerceIn(0.8f, 2.5f)
                    }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                val fitWidth = (maxWidth - 12.dp).coerceAtLeast(120.dp)
                val fitHeight = (maxHeight - 16.dp).coerceAtLeast(160.dp)
                val zoomActive = previewScale > 1.05f

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (zoomActive) Modifier.horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())
                            else Modifier
                        ),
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
                                shadowElevation = 8.dp,
                                shape = RoundedCornerShape(4.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .size(dispW, dispH)
                                    .border(0.55.dp, Color.Black.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Print preview page ${currentPageIdx + 1}",
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    // Scale margin guide padding accurately from actual paper point dimensions to rendered dp size.
                                    if (showMarginGuides) {
                                        val isLandscape = settings.isLandscape
                                        val pageWidthPt = (if (isLandscape) settings.paperSize.heightPt else settings.paperSize.widthPt)
                                            .toFloat().coerceAtLeast(1f)
                                        val pageHeightPt = (if (isLandscape) settings.paperSize.widthPt else settings.paperSize.heightPt)
                                            .toFloat().coerceAtLeast(1f)
                                        val padStartDp = (dispW * (settings.marginLeftPt / pageWidthPt)).coerceIn(0.dp, dispW * 0.45f)
                                        val padEndDp = (dispW * (settings.marginRightPt / pageWidthPt)).coerceIn(0.dp, dispW * 0.45f)
                                        val padTopDp = (dispH * (settings.marginTopPt / pageHeightPt)).coerceIn(0.dp, dispH * 0.45f)
                                        val padBottomDp = (dispH * (settings.marginBottomPt / pageHeightPt)).coerceIn(0.dp, dispH * 0.45f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    start = padStartDp,
                                                    end = padEndDp,
                                                    top = padTopDp,
                                                    bottom = padBottomDp
                                                )
                                                .border(1.dp, accent.copy(alpha = 0.72f))
                                        )
                                    }
                                }
                            }
                        }
                        isRendering -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                                Text("Rendering preview...", fontSize = 12.sp, color = p.textSecondary)
                            }
                        }
                        else -> Text("No preview pages", fontSize = 13.sp, color = p.textMuted)
                    }
                }

                // Floating page pager pill
                if (totalPages > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .clip(CircleShape)
                            .background(p.elevatedBg.copy(alpha = 0.94f))
                            .border(0.55.dp, p.divider, CircleShape)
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
                            text = "${currentPageIdx + 1} / $totalPages",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.textPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp)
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
        }
    }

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
                    .height(52.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("print_close_btn")) {
                    Icon(Icons.Outlined.Close, "Close", tint = p.iconTint)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Print Studio", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                    Text(
                        "${settings.paperSize.label} (${paperDimensionsLabel(settings.paperSize, settings.isLandscape)} mm) • $scaleSummary • ${if (isRendering) "Updating..." else "$totalPages pg"}",
                        fontSize = 10.5.sp,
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
            HorizontalDivider(thickness = 0.55.dp, color = p.divider)

            // Responsive Body: tabbed full-width on mobile, spacious side-by-side split on tablets
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 720.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        settingsScrollContent(
                            Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .background(p.surfaceBg)
                        )
                        VerticalDivider(thickness = 0.55.dp, color = p.divider)
                        previewCanvasContent(
                            Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    AnimatedContent(
                        targetState = activePane,
                        transitionSpec = {
                            val forward = targetState.ordinal > initialState.ordinal
                            MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "print_studio_mobile_pane"
                    ) { pane ->
                        when (pane) {
                            PrintStudioPane.SETTINGS -> settingsScrollContent(Modifier.background(p.surfaceBg))
                            PrintStudioPane.PREVIEW -> previewCanvasContent(Modifier)
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.55.dp, color = p.divider)

            // Unified Bottom Thumb-Zone Dock: Printer Dropdown + Print/Share CTA + Two Tabs (Print Settings | Print Preview)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.elevatedBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Sleek printer selector + Share + Primary Print pill action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(p.inputBg)
                                .border(0.55.dp, p.divider, CircleShape)
                                .clickable { showPrinterMenu = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("print_printer_dropdown"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (selectedPrinter.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                                null,
                                tint = if (selectedPrinter.isSavePdf) Color(0xFFDC2626) else accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                selectedPrinter.label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Outlined.KeyboardArrowDown, "Choose printer", tint = p.textSecondary, modifier = Modifier.size(15.dp))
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
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    selected = selectedPrinter.id == target.id,
                                    subtitle = target.subtitle
                                )
                            }
                        }
                    }

                    Box {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(p.inputBg)
                                .border(0.55.dp, p.divider, CircleShape)
                                .clickable { showShareMenu = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("print_share_menu_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.IosShare, "Share", tint = p.iconTint, modifier = Modifier.size(16.dp))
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
                                leading = { Icon(Icons.Outlined.Description, null, tint = accent, modifier = Modifier.size(16.dp)) },
                                subtitle = tab.type.displayName
                            )
                            WsMenuItem(
                                text = "Share as PDF",
                                onClick = {
                                    showShareMenu = false
                                    onDismiss()
                                    onSharePdf()
                                },
                                leading = { Icon(Icons.Outlined.PictureAsPdf, null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp)) },
                                subtitle = "Export & send rendered PDF"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(accent)
                            .clickable { executePrintOrSavePdf() }
                            .padding(horizontal = 13.dp, vertical = 8.dp)
                            .testTag("print_confirm_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            if (selectedPrinter.isSavePdf) Icons.Outlined.PictureAsPdf else Icons.Outlined.Print,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            if (selectedPrinter.isSavePdf) "Save PDF" else "Print (${settings.copies}×)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Bottom 2-tab pill switcher (Print Settings | Print Preview) for compact screens
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth < 720.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(p.inputBg)
                                .border(0.55.dp, p.divider, CircleShape)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PrintStudioPane.entries.forEach { pane ->
                                val selected = activePane == pane
                                val bg by animateColorAsState(
                                    targetValue = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "print_bottom_tab_bg"
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(bg)
                                        .border(
                                            width = if (selected) 0.55.dp else 0.dp,
                                            color = if (selected) accent.copy(alpha = 0.48f) else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { activePane = pane }
                                        .padding(vertical = 8.dp)
                                        .testTag("print_bottom_tab_${pane.name.lowercase()}"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        pane.icon,
                                        contentDescription = pane.label,
                                        tint = if (selected) accent else p.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = pane.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else p.textSecondary,
                                        maxLines = 1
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
