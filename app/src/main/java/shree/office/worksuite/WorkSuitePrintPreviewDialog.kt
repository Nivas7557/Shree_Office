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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.outlined.Margin
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import shree.office.model.PrintDuplexMode
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintOrder
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import shree.office.ui.components.suiteAccentColor
import java.io.File
import kotlin.math.roundToInt

private enum class PrintStudioTab(val label: String, val icon: ImageVector) {
    PRINT("Print", Icons.Outlined.Print),
    PAGE_SETUP("Page Setup", Icons.Outlined.Tune),
    MARGINS_SCALE("Margins", Icons.Outlined.Margin),
    HEADERS("Header/Sheet", Icons.Outlined.ViewHeadline)
}

private fun paperDimensionsLabel(size: PrintPaperSize, landscape: Boolean): String {
    val wMm = (size.widthPt * 0.352778f).roundToInt()
    val hMm = (size.heightPt * 0.352778f).roundToInt()
    return if (landscape) "$hMm × $wMm mm" else "$wMm × $hMm mm"
}

// Live-preview-first Print Preview & Complete Page Setup Studio
// Wired directly to real PDF rendering, Android PrintManager, and PDF export.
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
    var previewZoom by remember { mutableIntStateOf(0) } // 0 = Fit, 100, 140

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
        delay(90)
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
            // Crisp Desktop Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("print_close_btn")) {
                    Icon(Icons.Outlined.Close, "Close print preview", tint = p.iconTint)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Print Studio & Page Setup", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, maxLines = 1)
                    Text(
                        "${tab.fileEntry.title} • ${settings.paperSize.label} (${paperDimensionsLabel(settings.paperSize, settings.isLandscape)}) • $scaleSummary",
                        fontSize = 10.5.sp,
                        color = p.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                    Icon(Icons.Outlined.RestartAlt, "Reset print settings", tint = p.textSecondary)
                }
            }
            HorizontalDivider(color = p.divider)

            // Responsive Body: Side-by-side on wide screens, Live Preview + Tabbed Controls on phones
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= 700.dp

                val previewPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod
                            .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFDCE2EC))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top miniature badge bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(p.elevatedBg.copy(alpha = 0.88f))
                                    .border(0.6.dp, p.divider, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${if (settings.isLandscape) "Landscape" else "Portrait"} • ${if (settings.isColor) "Color" else "Grayscale"} • ${settings.pagesPerSheet}-Up",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.textSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(0 to "Fit", 100 to "100%", 140 to "140%").forEach { (z, lbl) ->
                                    val sel = previewZoom == z
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (sel) accent.copy(alpha = 0.22f) else p.elevatedBg.copy(alpha = 0.82f))
                                            .border(0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(6.dp))
                                            .clickable { previewZoom = z }
                                            .padding(horizontal = 7.dp, vertical = 3.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(lbl, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (sel) accent else p.textSecondary)
                                    }
                                }
                            }
                        }

                        // Paper preview sheet
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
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

                        // Page navigation pill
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
                                text = if (totalPages > 0) "Page ${currentPageIdx + 1} of $totalPages" else "—",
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
                        // Crisp 4-Tab Settings Strip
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
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when (tabState) {
                                    PrintStudioTab.PRINT -> {
                                        item {
                                            PrintCardSection("Copies & Collation") {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        listOf(1, 2, 5).forEach { quick ->
                                                            PrintMiniChip("${quick}×", settings.copies == quick, accent) {
                                                                settings = settings.copy(copies = quick)
                                                            }
                                                        }
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        IconButton(onClick = { settings = settings.copy(copies = (settings.copies - 1).coerceAtLeast(1)) }) {
                                                            Icon(Icons.Outlined.Remove, "Fewer copies", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                                                        }
                                                        Text("${settings.copies}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                                        IconButton(onClick = { settings = settings.copy(copies = (settings.copies + 1).coerceAtMost(99)) }) {
                                                            Icon(Icons.Outlined.Add, "More copies", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    PrintOrder.entries.forEach { order ->
                                                        PrintMiniChip(order.label, settings.printOrder == order, accent, modifier = Modifier.weight(1f)) {
                                                            settings = settings.copy(printOrder = order)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        item {
                                            PrintCardSection("Print Scope & Page Range") {
                                                if (isSheet) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        PrintMiniChip("Active Sheet", settings.rangeMode == PrintRangeMode.SELECTED_SHEET, accent, modifier = Modifier.weight(1f)) {
                                                            settings = settings.copy(rangeMode = PrintRangeMode.SELECTED_SHEET)
                                                        }
                                                        PrintMiniChip("Entire Workbook", settings.rangeMode == PrintRangeMode.ENTIRE_WORKBOOK, accent, modifier = Modifier.weight(1f)) {
                                                            settings = settings.copy(rangeMode = PrintRangeMode.ENTIRE_WORKBOOK)
                                                        }
                                                    }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedTextField(
                                                        value = fromPageTxt,
                                                        onValueChange = {
                                                            fromPageTxt = it.filter(Char::isDigit)
                                                            settings = settings.copy(pageRangeFrom = fromPageTxt.toIntOrNull() ?: 1)
                                                        },
                                                        label = { Text("From Page") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = toPageTxt,
                                                        onValueChange = {
                                                            toPageTxt = it.filter(Char::isDigit)
                                                            settings = settings.copy(pageRangeTo = toPageTxt.toIntOrNull() ?: 0)
                                                        },
                                                        label = { Text("To (All)") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                        item {
                                            PrintCardSection("Output, Sides & N-Up") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    PrintMiniChip("Color", settings.isColor, accent, modifier = Modifier.weight(1f)) { settings = settings.copy(isColor = true) }
                                                    PrintMiniChip("Grayscale", !settings.isColor, accent, modifier = Modifier.weight(1f)) { settings = settings.copy(isColor = false) }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    PrintDuplexMode.entries.forEach { d ->
                                                        PrintMiniChip(
                                                            when (d) {
                                                                PrintDuplexMode.ONE_SIDED -> "1-Sided"
                                                                PrintDuplexMode.DUPLEX_LONG -> "Long Edge"
                                                                PrintDuplexMode.DUPLEX_SHORT -> "Short Edge"
                                                            },
                                                            settings.duplexMode == d,
                                                            accent,
                                                            modifier = Modifier.weight(1f)
                                                        ) { settings = settings.copy(duplexMode = d) }
                                                    }
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("Pages / Sheet:", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textSecondary)
                                                    listOf(1, 2, 4, 6, 9).forEach { n ->
                                                        PrintMiniChip("$n", settings.pagesPerSheet == n, accent, modifier = Modifier.weight(1f)) {
                                                            settings = settings.copy(pagesPerSheet = n)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PrintStudioTab.PAGE_SETUP -> {
                                        item {
                                            PrintCardSection("Orientation") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(false to "Portrait", true to "Landscape").forEach { (land, label) ->
                                                        val sel = settings.isLandscape == land
                                                        Row(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(if (sel) accent.copy(alpha = 0.16f) else p.inputBg)
                                                                .border(if (sel) 1.2.dp else 0.7.dp, if (sel) accent else p.divider, RoundedCornerShape(10.dp))
                                                                .clickable { settings = settings.copy(isLandscape = land) }
                                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.Center
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(width = if (land) 26.dp else 18.dp, height = if (land) 18.dp else 26.dp)
                                                                    .clip(RoundedCornerShape(2.dp))
                                                                    .background(Color.White)
                                                                    .border(1.2.dp, if (sel) accent else p.strongDivider, RoundedCornerShape(2.dp))
                                                            )
                                                            Spacer(Modifier.width(8.dp))
                                                            Text(label, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        item {
                                            PrintCardSection("Paper Size") {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    PrintPaperSize.entries.forEach { sz ->
                                                        val sel = settings.paperSize == sz
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .minimumInteractiveComponentSize()
                                                                .clip(RoundedCornerShape(9.dp))
                                                                .background(if (sel) accent.copy(alpha = 0.15f) else p.inputBg)
                                                                .border(if (sel) 1.dp else 0.6.dp, if (sel) accent else p.divider, RoundedCornerShape(9.dp))
                                                                .clickable { settings = settings.copy(paperSize = sz) }
                                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(sz.label, fontSize = 12.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) accent else p.textPrimary)
                                                            Text(paperDimensionsLabel(sz, settings.isLandscape), fontSize = 11.sp, color = p.textSecondary)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (isSheet) {
                                            item {
                                                PrintCardSection("Worksheet Print Options") {
                                                    PrintToggleLine("Print Gridlines", Icons.Outlined.GridOn, settings.showGridlines) {
                                                        settings = settings.copy(showGridlines = it)
                                                    }
                                                    PrintToggleLine("Repeat Header Rows", Icons.Outlined.ViewHeadline, settings.repeatHeaders) {
                                                        settings = settings.copy(repeatHeaders = it)
                                                    }
                                                    PrintToggleLine("Shrink to Fit Cells", Icons.Outlined.Tune, settings.shrinkToFit) {
                                                        settings = settings.copy(shrinkToFit = it)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PrintStudioTab.MARGINS_SCALE -> {
                                        item {
                                            PrintCardSection("Margins Preset & Visual Box") {
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    PrintMarginPreset.entries.forEach { m ->
                                                        PrintMiniChip(m.label, settings.marginPreset == m, accent, modifier = Modifier.weight(1f)) {
                                                            settings = if (m == PrintMarginPreset.CUSTOM) {
                                                                settings.copy(marginPreset = m)
                                                            } else {
                                                                settings.copy(
                                                                    marginPreset = m,
                                                                    marginTopPt = m.topPt,
                                                                    marginBottomPt = m.bottomPt,
                                                                    marginLeftPt = m.leftPt,
                                                                    marginRightPt = m.rightPt
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                // Live miniature margin preview diagram
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(84.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (p.isDark) Color(0xFF0E121B) else Color(0xFFE7ECF3)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val boxW = if (settings.isLandscape) 112.dp else 72.dp
                                                    val boxH = if (settings.isLandscape) 64.dp else 68.dp
                                                    val padTop = (settings.marginTopPt / 6f).coerceIn(3f, 16f).dp
                                                    val padBot = (settings.marginBottomPt / 6f).coerceIn(3f, 16f).dp
                                                    val padL = (settings.marginLeftPt / 6f).coerceIn(3f, 16f).dp
                                                    val padR = (settings.marginRightPt / 6f).coerceIn(3f, 16f).dp
                                                    Box(
                                                        modifier = Modifier
                                                            .size(boxW, boxH)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(Color.White)
                                                            .border(1.dp, p.strongDivider, RoundedCornerShape(3.dp))
                                                            .padding(start = padL, end = padR, top = padTop, bottom = padBot)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .background(accent.copy(alpha = 0.14f))
                                                                .border(0.8.dp, accent.copy(alpha = 0.7f))
                                                        )
                                                    }
                                                }
                                                MarginSliderRow("Top", settings.marginTopPt, accent) {
                                                    settings = settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginTopPt = it)
                                                }
                                                MarginSliderRow("Bottom", settings.marginBottomPt, accent) {
                                                    settings = settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginBottomPt = it)
                                                }
                                                MarginSliderRow("Left", settings.marginLeftPt, accent) {
                                                    settings = settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginLeftPt = it)
                                                }
                                                MarginSliderRow("Right", settings.marginRightPt, accent) {
                                                    settings = settings.copy(marginPreset = PrintMarginPreset.CUSTOM, marginRightPt = it)
                                                }
                                            }
                                        }
                                        item {
                                            PrintCardSection("Scaling") {
                                                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                        PrintScalingMode.entries.forEach { sm ->
                                                            PrintMiniChip(
                                                                if (sm == PrintScalingMode.CUSTOM) "Custom ${settings.customScalePct}%" else sm.label,
                                                                settings.scalingMode == sm,
                                                                accent
                                                            ) { settings = settings.copy(scalingMode = sm) }
                                                        }
                                                    }
                                                    if (settings.scalingMode == PrintScalingMode.CUSTOM) {
                                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            Text("${settings.customScalePct}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.width(42.dp))
                                                            Slider(
                                                                value = settings.customScalePct.toFloat(),
                                                                onValueChange = { settings = settings.copy(customScalePct = it.roundToInt()) },
                                                                valueRange = 45f..200f,
                                                                colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    PrintStudioTab.HEADERS -> {
                                        item {
                                            PrintCardSection("Header & Footer") {
                                                PrintToggleLine("Show Header & Footer", Icons.Outlined.ViewHeadline, settings.showHeaderFooter) {
                                                    settings = settings.copy(showHeaderFooter = it)
                                                }
                                                if (settings.showHeaderFooter) {
                                                    OutlinedTextField(
                                                        value = settings.headerText,
                                                        onValueChange = { settings = settings.copy(headerText = it) },
                                                        label = { Text("Header Text") },
                                                        placeholder = { Text("e.g., Department Report • Confidential") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                    OutlinedTextField(
                                                        value = settings.footerText,
                                                        onValueChange = { settings = settings.copy(footerText = it) },
                                                        label = { Text("Footer Text") },
                                                        placeholder = { Text("e.g., Page Footer • Draft") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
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

                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        previewPane(Modifier.weight(1.1f).fillMaxHeight())
                        settingsPane(Modifier.weight(0.95f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        previewPane(Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 315.dp))
                        settingsPane(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            // Anchored Bottom Action Bar
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.elevatedBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        Text("Save PDF", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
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
                    Text("Print (${settings.copies} ${if (settings.copies == 1) "copy" else "copies"})", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PrintCardSection(title: String, content: @Composable () -> Unit) {
    val p = LocalWsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.ribbonBrush)
            .border(0.7.dp, p.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.textSecondary)
        content()
    }
}

@Composable
private fun PrintMiniChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalWsPalette.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else p.inputBg)
            .border(if (selected) 1.dp else 0.7.dp, if (selected) accent else p.divider, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) accent else p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PrintToggleLine(label: String, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalWsPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun MarginSliderRow(label: String, valuePt: Float, accent: Color, onChange: (Float) -> Unit) {
    val p = LocalWsPalette.current
    val inches = valuePt / 72f
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 11.sp, color = p.textSecondary, modifier = Modifier.width(44.dp))
        Slider(
            value = valuePt.coerceIn(10f, 96f),
            onValueChange = { onChange(it.roundToInt().toFloat()) },
            valueRange = 10f..96f,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f)
        )
        Text("${"%.2f".format(inches)}″", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
    }
}
