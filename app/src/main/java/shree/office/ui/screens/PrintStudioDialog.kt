package shree.office.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import shree.office.model.*
import shree.office.ui.components.EditorResetZoomChip
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.gpuAcceleratedLayer
import shree.office.ui.components.suiteAccentColor
import shree.office.ui.components.twoFingerPinchZoom
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import java.io.File
import kotlin.math.roundToInt

private enum class PrintStudioTab(val label: String, val icon: ImageVector) {
    SETUP("Print Setup", Icons.Default.Tune),
    PREVIEW("Print Preview", Icons.Default.Preview)
}

// Unified full-screen WPS-style Print Setup & Live Print Preview Studio for Excel, Word, PowerPoint, and PDF.
// - Left tab: Print Setup (complete desktop options + Excel multi-worksheet picker popup)
// - Right tab: Live Print Preview (PdfRenderer, Excel sheet strip, pinch-to-zoom, printer launch)
@Composable
fun PrintStudioDialog(
    tab: OpenTab,
    onSavePdfToDevice: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val accent = suiteAccentColor(tab.type)
    val isExcel = tab.type == OfficeFileType.SHEET
    val workbook = tab.sheetWorkbook

    var activeTab by remember { mutableStateOf(PrintStudioTab.SETUP) }
    var settings by remember(tab.tabId) {
        val initialSheet = workbook?.activeSheetIndex ?: 0
        val ws = workbook?.sheets?.getOrNull(initialSheet)
        val wsSetup = ws?.pageSetup
        val resolvedPaper = wsSetup?.paperSize?.let { key ->
            PrintPaperSize.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        } ?: PrintPaperSize.A4
        val resolvedMargin = wsSetup?.marginPreset?.let { key ->
            PrintMarginPreset.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        } ?: PrintMarginPreset.NORMAL
        mutableStateOf(
            PrintSettings(
                paperSize = resolvedPaper,
                isLandscape = tab.type == OfficeFileType.SLIDE ||
                    (tab.docDocument?.pageSetup?.isLandscape == true) ||
                    (wsSetup?.isLandscape == true),
                marginPreset = resolvedMargin,
                marginTopPt = if (wsSetup != null && wsSetup.marginPreset.equals("CUSTOM", ignoreCase = true)) wsSetup.marginTopPt else resolvedMargin.topPt,
                marginBottomPt = if (wsSetup != null && wsSetup.marginPreset.equals("CUSTOM", ignoreCase = true)) wsSetup.marginBottomPt else resolvedMargin.bottomPt,
                marginLeftPt = if (wsSetup != null && wsSetup.marginPreset.equals("CUSTOM", ignoreCase = true)) wsSetup.marginLeftPt else resolvedMargin.leftPt,
                marginRightPt = if (wsSetup != null && wsSetup.marginPreset.equals("CUSTOM", ignoreCase = true)) wsSetup.marginRightPt else resolvedMargin.rightPt,
                scalingMode = if (wsSetup?.fitToOnePage == true) PrintScalingMode.FIT_SHEET else PrintScalingMode.NO_SCALING,
                showGridlines = ws?.showGridlines ?: true,
                repeatHeaders = wsSetup?.repeatHeaderRow ?: true,
                rangeMode = if (isExcel) PrintRangeMode.SELECTED_SHEET else PrintRangeMode.ALL_PAGES,
                selectedSheetIndices = setOf(initialSheet),
                headerText = tab.docDocument?.pageSetup?.headerText.orEmpty(),
                footerText = tab.docDocument?.pageSetup?.footerText.orEmpty()
            )
        )
    }

    // Track active sheet preview index for Excel sheet tabs strip
    var previewSheetTabIdx by remember(tab.tabId) { mutableIntStateOf(workbook?.activeSheetIndex ?: 0) }
    var showMultiSheetPicker by remember { mutableStateOf(false) }
    var showManualMargins by remember { mutableStateOf(false) }

    // Live generated preview PDF file & bitmap rendering state
    val previewPdfFile = remember(tab.tabId) { File(context.cacheDir, "shree_print_preview_${tab.tabId.hashCode()}.pdf") }
    var totalPages by remember { mutableIntStateOf(0) }
    var currentPageIdx by remember { mutableIntStateOf(0) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var pdfVersion by remember { mutableIntStateOf(0) }

    DisposableEffect(previewPdfFile) {
        onDispose {
            previewBitmap = null
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching { previewPdfFile.delete() }
            }
        }
    }

    // Regenerate PDF whenever PrintSettings change (debounced slightly for smooth slider drags)
    LaunchedEffect(tab.tabId, settings) {
        isRendering = true
        delay(120)
        val count = withContext(Dispatchers.IO) {
            try {
                PrintEngine.renderConfiguredPdf(context, tab, settings, previewPdfFile)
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

    // Render current page bitmap whenever page index or generated PDF version changes
    LaunchedEffect(pdfVersion, currentPageIdx, activeTab) {
        if (totalPages <= 0 || !previewPdfFile.exists()) {
            previewBitmap = null
            return@LaunchedEffect
        }
        val bmp = withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(previewPdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        val safeIdx = currentPageIdx.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIdx).use { p ->
                            val scale = 2.0f
                            val w = (p.width * scale).roundToInt().coerceIn(500, 1500)
                            val h = (p.height * scale).roundToInt().coerceIn(500, 1800)
                            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            out.eraseColor(AndroidColor.WHITE)
                            p.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            out
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            }
        }
        previewBitmap = bmp
    }

    fun launchSystemPrint() {
        if (!previewPdfFile.exists() || totalPages <= 0) {
            Toast.makeText(context, "Preparing document for printing...", Toast.LENGTH_SHORT).show()
            return
        }
        PrintEngine.printWithSystemManager(context, tab.fileEntry.title, previewPdfFile, settings)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .crystalBackground()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Compact Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Print, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Print Studio",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text(
                        text = "${tab.fileEntry.title} • ${if (isRendering) "Updating..." else "$totalPages page(s)"} • ${settings.paperSize.label} ${if (settings.isLandscape) "Land" else "Port"}",
                        fontSize = 10.5.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("print_exit_btn")
                ) {
                    Text("Exit", fontWeight = FontWeight.Bold, color = colors.onSurface)
                }
            }

            // Tabbed Main Content: Left = Print Setup | Right = Print Preview
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    MotionTokens.horizontalTabEnter(forward).togetherWith(MotionTokens.horizontalTabExit(forward))
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .gpuAcceleratedLayer(),
                label = "print_studio_tab_content"
            ) { currentTab ->
                when (currentTab) {
                    PrintStudioTab.SETUP -> PrintSetupTabContent(
                        tab = tab,
                        accent = accent,
                        settings = settings,
                        isExcel = isExcel,
                        workbook = workbook,
                        showManualMargins = showManualMargins,
                        onToggleManualMargins = { showManualMargins = !showManualMargins },
                        onOpenMultiSheetPicker = { showMultiSheetPicker = true },
                        onUpdateSettings = { settings = it },
                        onSelectPrinter = { launchSystemPrint() },
                        onSyncSheets = {
                            if (workbook != null) {
                                settings = settings.copy(
                                    rangeMode = PrintRangeMode.ENTIRE_WORKBOOK,
                                    selectedSheetIndices = workbook.sheets.indices.toSet()
                                )
                                Toast.makeText(context, "Applied settings to all ${workbook.sheets.size} sheets", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )

                    PrintStudioTab.PREVIEW -> PrintPreviewTabContent(
                        accent = accent,
                        isExcel = isExcel,
                        workbook = workbook,
                        activePreviewSheetIdx = previewSheetTabIdx,
                        onSelectSheetTab = { idx ->
                            previewSheetTabIdx = idx
                            settings = settings.copy(
                                rangeMode = PrintRangeMode.SELECTED_SHEET,
                                selectedSheetIndices = setOf(idx)
                            )
                            currentPageIdx = 0
                        },
                        previewBitmap = previewBitmap,
                        isRendering = isRendering,
                        totalPages = totalPages,
                        currentPageIdx = currentPageIdx,
                        zoomScale = zoomScale,
                        onZoomFactor = { f -> zoomScale = (zoomScale * f).coerceIn(0.6f, 2.5f) },
                        onResetZoom = { zoomScale = 1f },
                        onPrevPage = { if (currentPageIdx > 0) currentPageIdx-- },
                        onNextPage = { if (currentPageIdx < totalPages - 1) currentPageIdx++ },
                        onSelectPrinter = { launchSystemPrint() }
                    )
                }
            }

            // Bottom Thumb-Zone Dock: [ Print Setup (Left) | Print Preview (Right) ] + Primary Print Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(crystal.dockBg)
                    .border(0.6.dp, crystal.hairlineBorder)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .crystalSurface(shape = CircleShape)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PrintStudioTab.entries.forEach { t ->
                        val selected = activeTab == t
                        val bg by animateColorAsState(
                            targetValue = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "print_tab_bg"
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (selected) 0.9.dp else 0.dp,
                                    color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { activeTab = t }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(t.icon, contentDescription = t.label, tint = if (selected) accent else colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = t.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onSurface else colors.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { launchSystemPrint() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = OfficeTokens.contrastInkOn(accent)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("print_submit_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Print (${settings.copies} ${if (settings.copies == 1) "copy" else "copies"})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }

                    if (onSavePdfToDevice != null) {
                        OutlinedButton(
                            onClick = { onDismiss(); onSavePdfToDevice() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("print_save_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Save PDF", tint = OfficeTokens.DangerRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = colors.onSurface)
                        }
                    }
                }
            }
        }
    }

    // Multi-Worksheet Checkbox Picker Popup (matches WPS Print Range -> Multiple Worksheets!)
    if (showMultiSheetPicker && workbook != null) {
        var draftSelection by remember { mutableStateOf(settings.selectedSheetIndices.ifEmpty { setOf(workbook.activeSheetIndex) }) }
        AlertDialog(
            onDismissRequest = { showMultiSheetPicker = false },
            title = { Text("Select Worksheets to Print", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    workbook.sheets.forEachIndexed { idx, ws ->
                        val checked = idx in draftSelection
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    draftSelection = if (checked && draftSelection.size > 1) draftSelection - idx
                                    else draftSelection + idx
                                }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    draftSelection = if (!isChecked && draftSelection.size > 1) draftSelection - idx
                                    else if (isChecked) draftSelection + idx else draftSelection
                                }
                            )
                            Text(ws.name, fontSize = 13.5.sp, color = colors.onSurface)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    settings = settings.copy(
                        rangeMode = PrintRangeMode.MULTIPLE_SHEETS,
                        selectedSheetIndices = draftSelection
                    )
                    showMultiSheetPicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showMultiSheetPicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PrintSetupTabContent(
    tab: OpenTab,
    accent: Color,
    settings: PrintSettings,
    isExcel: Boolean,
    workbook: SheetWorkbook?,
    showManualMargins: Boolean,
    onToggleManualMargins: () -> Unit,
    onOpenMultiSheetPicker: () -> Unit,
    onUpdateSettings: (PrintSettings) -> Unit,
    onSelectPrinter: () -> Unit,
    onSyncSheets: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Printer Selection Row
        item(key = "printer") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .crystalSurface(shape = RoundedCornerShape(14.dp))
                    .clickable(onClick = onSelectPrinter)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Print, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Printer / Output", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text("Tap to choose system printer or Save as PDF", fontSize = 10.5.sp, color = colors.onSurfaceVariant)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }

        // Copies & Print Order
        item(key = "copies_order") {
            PrintSectionCard(title = "Copies & Order") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Copies", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                        IconButton(onClick = { onUpdateSettings(settings.copy(copies = (settings.copies - 1).coerceAtLeast(1))) }) {
                            Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease copies", modifier = Modifier.size(20.dp))
                        }
                        Text("${settings.copies}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent)
                        IconButton(onClick = { onUpdateSettings(settings.copy(copies = (settings.copies + 1).coerceAtMost(99))) }) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase copies", modifier = Modifier.size(20.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        PrintOrder.entries.forEach { order ->
                            SmallSelectPill(
                                label = order.label,
                                selected = settings.printOrder == order,
                                accent = accent,
                                onClick = { onUpdateSettings(settings.copy(printOrder = order)) }
                            )
                        }
                    }
                }
            }
        }

        // Paper Size & Orientation
        item(key = "paper_orientation") {
            PrintSectionCard(title = "Paper Info") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintPaperSize.entries.forEach { ps ->
                        SmallSelectPill(
                            label = ps.label,
                            selected = settings.paperSize == ps,
                            accent = accent,
                            onClick = { onUpdateSettings(settings.copy(paperSize = ps)) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Portrait", true to "Landscape").forEach { (land, label) ->
                        val active = settings.isLandscape == land
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(0.9.dp, if (active) accent else crystal.hairlineBorder, RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings(settings.copy(isLandscape = land)) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (land) Icons.Default.StayCurrentLandscape else Icons.Default.StayCurrentPortrait,
                                contentDescription = label,
                                tint = if (active) accent else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(label, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) accent else colors.onSurface)
                        }
                    }
                }
            }
        }

        // Print Mode (One Sided / Double Sided) & Color Mode
        item(key = "mode_color") {
            PrintSectionCard(title = "Print Mode & Color") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintDuplexMode.entries.forEach { dm ->
                        SmallSelectPill(
                            label = dm.label,
                            selected = settings.duplexMode == dm,
                            accent = accent,
                            onClick = { onUpdateSettings(settings.copy(duplexMode = dm)) }
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Black & White", true to "Colorful").forEach { (col, label) ->
                        val active = settings.isColor == col
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(0.9.dp, if (active) accent else crystal.hairlineBorder, RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings(settings.copy(isColor = col)) }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (col) Icons.Default.Palette else Icons.Default.Contrast,
                                contentDescription = label,
                                tint = if (active) accent else colors.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(label, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) accent else colors.onSurface)
                        }
                    }
                }
            }
        }

        // Print Range (Excel Multi-Sheet picker + Page Range From/To)
        item(key = "print_range") {
            PrintSectionCard(title = "Print Range") {
                val rangeOptions = if (isExcel) {
                    listOf(PrintRangeMode.SELECTED_SHEET, PrintRangeMode.MULTIPLE_SHEETS, PrintRangeMode.ENTIRE_WORKBOOK)
                } else {
                    listOf(PrintRangeMode.ALL_PAGES, PrintRangeMode.CUSTOM_RANGE)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rangeOptions.forEach { rm ->
                        SmallSelectPill(
                            label = if (rm == PrintRangeMode.MULTIPLE_SHEETS && settings.rangeMode == rm) {
                                "Sheets (${settings.selectedSheetIndices.size})"
                            } else rm.label,
                            selected = settings.rangeMode == rm,
                            accent = accent,
                            onClick = {
                                if (rm == PrintRangeMode.MULTIPLE_SHEETS && workbook != null) {
                                    onOpenMultiSheetPicker()
                                } else {
                                    onUpdateSettings(settings.copy(rangeMode = rm))
                                }
                            }
                        )
                    }
                }

                // Page Range From / To fields
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Pages", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    OutlinedTextField(
                        value = if (settings.pageRangeFrom <= 1 && settings.pageRangeTo == 0) "" else "${settings.pageRangeFrom}",
                        onValueChange = { txt ->
                            val v = txt.filter { it.isDigit() }.toIntOrNull() ?: 1
                            onUpdateSettings(settings.copy(pageRangeFrom = v.coerceAtLeast(1)))
                        },
                        placeholder = { Text("1", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    Text("to", fontSize = 12.sp, color = colors.onSurfaceVariant)
                    OutlinedTextField(
                        value = if (settings.pageRangeTo <= 0) "" else "${settings.pageRangeTo}",
                        onValueChange = { txt ->
                            val v = txt.filter { it.isDigit() }.toIntOrNull() ?: 0
                            onUpdateSettings(settings.copy(pageRangeTo = v))
                        },
                        placeholder = { Text("End", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pages Per Sheet (1 / 2 / 4 / 6 / 9 N-Up)
        item(key = "pages_per_sheet") {
            PrintSectionCard(title = "Pages Per Sheet") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 4, 6, 9).forEach { n ->
                        val active = settings.pagesPerSheet == n
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accent.copy(alpha = 0.18f) else Color.Transparent)
                                .border(0.9.dp, if (active) accent else crystal.hairlineBorder, RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings(settings.copy(pagesPerSheet = n)) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                when (n) {
                                    1 -> Icons.Default.CropSquare
                                    2 -> Icons.Default.ViewAgenda
                                    4 -> Icons.Default.GridView
                                    else -> Icons.Default.Apps
                                },
                                contentDescription = "$n pages per sheet",
                                tint = if (active) accent else colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "$n",
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) accent else colors.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Print Zoom / Scaling
        item(key = "scaling") {
            PrintSectionCard(title = "Print Zoom & Scaling") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrintScalingMode.entries.forEach { sm ->
                        SmallSelectPill(
                            label = if (sm == PrintScalingMode.CUSTOM) "${settings.customScalePct}%" else sm.label,
                            selected = settings.scalingMode == sm,
                            accent = accent,
                            onClick = { onUpdateSettings(settings.copy(scalingMode = sm)) }
                        )
                    }
                }
                if (settings.scalingMode == PrintScalingMode.CUSTOM) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${settings.customScalePct}%", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(42.dp))
                        Slider(
                            value = settings.customScalePct.toFloat(),
                            onValueChange = { onUpdateSettings(settings.copy(customScalePct = it.roundToInt())) },
                            valueRange = 50f..200f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Page Margins + Manual Adjustment Sliders
        item(key = "margins") {
            PrintSectionCard(title = "Page Margins") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrintMarginPreset.entries.forEach { preset ->
                        SmallSelectPill(
                            label = preset.label,
                            selected = settings.marginPreset == preset,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (preset == PrintMarginPreset.CUSTOM) {
                                    onUpdateSettings(settings.copy(marginPreset = preset))
                                    if (!showManualMargins) onToggleManualMargins()
                                } else {
                                    onUpdateSettings(
                                        settings.copy(
                                            marginPreset = preset,
                                            marginTopPt = preset.topPt,
                                            marginBottomPt = preset.bottomPt,
                                            marginLeftPt = preset.leftPt,
                                            marginRightPt = preset.rightPt
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
                Text(
                    text = if (showManualMargins) "Hide Manual Adjustments" else "Manual Adjustment (Top/Bottom/Left/Right)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onToggleManualMargins)
                        .padding(vertical = 4.dp)
                )
                if (showManualMargins) {
                    MarginSliderRow("Top", settings.marginTopPt) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginTopPt = it)) }
                    MarginSliderRow("Bottom", settings.marginBottomPt) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginBottomPt = it)) }
                    MarginSliderRow("Left", settings.marginLeftPt) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginLeftPt = it)) }
                    MarginSliderRow("Right", settings.marginRightPt) { onUpdateSettings(settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginRightPt = it)) }
                }
            }
        }

        // View, Gridlines, Header/Footer, Print Titles & Smart Layout
        item(key = "view_options") {
            PrintSectionCard(title = "View, Page & Smart Options") {
                if (isExcel) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "Normal View", true to "Page Break Preview").forEach { (pb, lbl) ->
                            SmallSelectPill(
                                label = lbl,
                                selected = settings.pageBreakPreview == pb,
                                accent = accent,
                                modifier = Modifier.weight(1f),
                                onClick = { onUpdateSettings(settings.copy(pageBreakPreview = pb)) }
                            )
                        }
                    }
                    PrintCheckRow("Show Gridlines", settings.showGridlines) { onUpdateSettings(settings.copy(showGridlines = it)) }
                    PrintCheckRow("Repeat Header Row on Every Page", settings.repeatHeaders) { onUpdateSettings(settings.copy(repeatHeaders = it)) }
                    PrintCheckRow("Reduce font size to prevent overflow", settings.shrinkToFit) { onUpdateSettings(settings.copy(shrinkToFit = it)) }
                }
                PrintCheckRow("Header & Footer", settings.showHeaderFooter) { onUpdateSettings(settings.copy(showHeaderFooter = it)) }
                if (settings.showHeaderFooter) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = settings.headerText,
                            onValueChange = { onUpdateSettings(settings.copy(headerText = it)) },
                            label = { Text("Header", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = settings.footerText,
                            onValueChange = { onUpdateSettings(settings.copy(footerText = it)) },
                            label = { Text("Footer", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (isExcel && (workbook?.sheets?.size ?: 0) > 1) {
                    OutlinedButton(
                        onClick = onSyncSheets,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CopyAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply settings to other worksheets", fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrintPreviewTabContent(
    accent: Color,
    isExcel: Boolean,
    workbook: SheetWorkbook?,
    activePreviewSheetIdx: Int,
    onSelectSheetTab: (Int) -> Unit,
    previewBitmap: Bitmap?,
    isRendering: Boolean,
    totalPages: Int,
    currentPageIdx: Int,
    zoomScale: Float,
    onZoomFactor: (Float) -> Unit,
    onResetZoom: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onSelectPrinter: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    Column(modifier = Modifier.fillMaxSize()) {
        // Live Zoomable Preview Stage
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (crystal.isDark) Color(0xFF0E1420) else Color(0xFFE5E9F0))
                .border(0.8.dp, crystal.hairlineBorder, RoundedCornerShape(16.dp))
                .twoFingerPinchZoom(onZoomFactor),
            contentAlignment = Alignment.Center
        ) {
            when {
                previewBitmap != null -> {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Print preview page ${currentPageIdx + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                            }
                            .padding(10.dp)
                            .shadow(6.dp, RoundedCornerShape(4.dp))
                            .background(Color.White)
                    )
                }
                isRendering -> CircularProgressIndicator(color = accent)
                else -> Text("No printable content", color = colors.onSurfaceVariant, fontSize = 13.sp)
            }

            if (isRendering && previewBitmap != null) {
                LinearProgressIndicator(
                    color = accent,
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                )
            }

            // Conditional Reset Zoom chip (appears strictly when zoom != 100%)
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                EditorResetZoomChip(zoomScale = zoomScale, accentColor = accent, onReset = onResetZoom)
            }
        }

        // Excel Sheet Tab Strip right underneath preview (matches WPS desktop screenshot!)
        if (isExcel && workbook != null && workbook.sheets.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                workbook.sheets.forEachIndexed { idx, ws ->
                    SmallSelectPill(
                        label = ws.name,
                        selected = idx == activePreviewSheetIdx,
                        accent = accent,
                        onClick = { onSelectSheetTab(idx) }
                    )
                }
            }
        }

        // Compact Page Navigation & Quick Printer Picker Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevPage, enabled = currentPageIdx > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                }
                Text(
                    text = if (totalPages == 0) "0 / 0" else "Page ${currentPageIdx + 1} / $totalPages",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                IconButton(onClick = onNextPage, enabled = currentPageIdx < totalPages - 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                }
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(0.7.dp, accent.copy(alpha = 0.4f), CircleShape)
                    .clickable(onClick = onSelectPrinter)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Default.Print, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                Text("Select Printer", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accent)
            }
        }
    }
}

@Composable
private fun PrintSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .crystalSurface(shape = RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = colors.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun SmallSelectPill(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(0.85.dp, if (selected) accent else crystal.hairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) accent else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PrintCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MarginSliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 11.sp, color = colors.onSurfaceVariant, modifier = Modifier.width(48.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 10f..72f,
            modifier = Modifier.weight(1f)
        )
        Text("${value.roundToInt()}pt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, modifier = Modifier.width(36.dp))
    }
}
