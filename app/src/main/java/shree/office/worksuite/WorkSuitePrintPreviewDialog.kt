package shree.office.worksuite

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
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
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import shree.office.model.OfficeFileType
import shree.office.model.OpenTab
import shree.office.model.PrintDuplexMode
import shree.office.model.PrintMarginPreset
import shree.office.model.PrintPaperSize
import shree.office.model.PrintRangeMode
import shree.office.model.PrintScalingMode
import shree.office.model.PrintSettings
import shree.office.ui.components.suiteAccentColor
import java.io.File

// Sleek, live-preview-first Print Preview & Setup Dialog wired to real Android PrintManager + PDF export!
@Composable
fun WsPrintPreviewDialog(
    tab: OpenTab,
    onSavePdf: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val p = LocalWsPalette.current
    val accent = suiteAccentColor(tab.type)
    val isExcel = tab.type == OfficeFileType.SHEET

    var settings by remember(tab.tabId) {
        val docSetup = tab.docDocument?.pageSetup
        val paper = docSetup?.paperSize?.let { key ->
            PrintPaperSize.entries.firstOrNull { it.name.equals(key, ignoreCase = true) }
        } ?: PrintPaperSize.A4
        mutableStateOf(
            PrintSettings(
                paperSize = paper,
                isLandscape = tab.type == OfficeFileType.SLIDE || (docSetup?.isLandscape == true),
                marginPreset = PrintMarginPreset.NORMAL,
                showGridlines = true,
                showHeaderFooter = true,
                rangeMode = if (isExcel) PrintRangeMode.SELECTED_SHEET else PrintRangeMode.ALL_PAGES,
                selectedSheetIndices = setOf(tab.sheetWorkbook?.activeSheetIndex ?: 0),
                headerText = docSetup?.headerText.orEmpty(),
                footerText = docSetup?.footerText.orEmpty()
            )
        )
    }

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
        delay(100)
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
        if (totalPages <= 0 || !previewFile.exists()) { previewBitmap = null; return@LaunchedEffect }
        val bmp = withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(previewFile, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { r ->
                        val safe = currentPageIdx.coerceIn(0, (r.pageCount - 1).coerceAtLeast(0))
                        val pg = r.openPage(safe)
                        try {
                            val w = 780
                            val h = (w * (pg.height.toFloat() / pg.width.coerceAtLeast(1))).toInt().coerceIn(320, 1280)
                            val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            out.eraseColor(AndroidColor.WHITE)
                            pg.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            out
                        } finally { pg.close() }
                    }
                }
            } catch (_: Exception) { null }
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(p.chromeBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Compact Top Bar
            Row(
                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, "Close print preview", tint = p.iconTint)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Print Preview", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                    Text(
                        "${tab.fileEntry.title} • ${settings.paperSize.label} ${if (settings.isLandscape) "Landscape" else "Portrait"} • ${if (totalPages > 0) "$totalPages pg" else "Rendering..."}",
                        fontSize = 10.5.sp, color = p.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider(color = p.divider)

            // Responsive Body: Side-by-side on wide tablets, Preview-top + Settings-bottom on phones
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= 680.dp
                val previewPane: @Composable (Modifier) -> Unit = { mod ->
                    Column(
                        modifier = mod.background(if (p.isDark) Color(0xFF10141D) else Color(0xFFE4E9F1)).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (previewBitmap != null) {
                                Surface(shadowElevation = 5.dp, shape = RoundedCornerShape(3.dp), color = Color.White) {
                                    Image(
                                        bitmap = previewBitmap!!.asImageBitmap(),
                                        contentDescription = "Print preview page ${currentPageIdx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.heightIn(max = if (wide) 520.dp else 290.dp).padding(1.dp)
                                    )
                                }
                            } else if (isRendering) {
                                CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp)
                            } else {
                                Text("No preview pages", fontSize = 12.sp, color = p.textMuted)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.clip(CircleShape).background(p.elevatedBg).border(0.7.dp, p.divider, CircleShape).padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Box(Modifier.size(30.dp).clip(CircleShape).clickable(enabled = currentPageIdx > 0) { currentPageIdx-- }, contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous page", tint = if (currentPageIdx > 0) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                if (totalPages > 0) "Page ${currentPageIdx + 1} of $totalPages" else "—",
                                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary
                            )
                            Box(Modifier.size(30.dp).clip(CircleShape).clickable(enabled = currentPageIdx < totalPages - 1) { currentPageIdx++ }, contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next page", tint = if (currentPageIdx < totalPages - 1) p.textPrimary else p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                val settingsPane: @Composable (Modifier) -> Unit = { mod ->
                    LazyColumn(
                        modifier = mod,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            PrintCardSection("Copies & Page Range") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Copies", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(30.dp).clip(CircleShape).background(p.inputBg).border(0.7.dp, p.divider, CircleShape).clickable { settings = settings.copy(copies = (settings.copies - 1).coerceAtLeast(1)) }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Remove, "Fewer copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                                        }
                                        Text("${settings.copies}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = accent)
                                        Box(Modifier.size(30.dp).clip(CircleShape).background(p.inputBg).border(0.7.dp, p.divider, CircleShape).clickable { settings = settings.copy(copies = (settings.copies + 1).coerceAtMost(99)) }, contentAlignment = Alignment.Center) {
                                            Icon(Icons.Outlined.Add, "More copies", tint = p.textPrimary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = fromPageTxt,
                                        onValueChange = {
                                            fromPageTxt = it.filter(Char::isDigit)
                                            settings = settings.copy(pageRangeFrom = fromPageTxt.toIntOrNull() ?: 1)
                                        },
                                        label = { Text("From") },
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
                                if (isExcel) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PrintMiniChip("Active Sheet", settings.rangeMode == PrintRangeMode.SELECTED_SHEET, accent) {
                                            settings = settings.copy(rangeMode = PrintRangeMode.SELECTED_SHEET)
                                        }
                                        PrintMiniChip("Entire Workbook", settings.rangeMode == PrintRangeMode.ENTIRE_WORKBOOK, accent) {
                                            settings = settings.copy(rangeMode = PrintRangeMode.ENTIRE_WORKBOOK)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            PrintCardSection("Layout & Paper") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PrintMiniChip("Portrait", !settings.isLandscape, accent) { settings = settings.copy(isLandscape = false) }
                                    PrintMiniChip("Landscape", settings.isLandscape, accent) { settings = settings.copy(isLandscape = true) }
                                    PrintMiniChip("Color", settings.isColor, accent) { settings = settings.copy(isColor = true) }
                                    PrintMiniChip("Gray", !settings.isColor, accent) { settings = settings.copy(isColor = false) }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    PrintPaperSize.entries.forEach { sz ->
                                        PrintMiniChip(sz.label, settings.paperSize == sz, accent) { settings = settings.copy(paperSize = sz) }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    listOf(PrintMarginPreset.NORMAL, PrintMarginPreset.NARROW, PrintMarginPreset.WIDE).forEach { m ->
                                        PrintMiniChip(m.label, settings.marginPreset == m, accent) {
                                            settings = settings.copy(marginPreset = m, marginTopPt = m.topPt, marginBottomPt = m.bottomPt, marginLeftPt = m.leftPt, marginRightPt = m.rightPt)
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            PrintCardSection("Scaling, N-Up & Duplex") {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    PrintMiniChip("Actual Size", settings.scalingMode == PrintScalingMode.NO_SCALING, accent) { settings = settings.copy(scalingMode = PrintScalingMode.NO_SCALING) }
                                    PrintMiniChip("Fit Sheet", settings.scalingMode == PrintScalingMode.FIT_SHEET, accent) { settings = settings.copy(scalingMode = PrintScalingMode.FIT_SHEET) }
                                    PrintMiniChip("Fit Columns", settings.scalingMode == PrintScalingMode.FIT_COLUMNS, accent) { settings = settings.copy(scalingMode = PrintScalingMode.FIT_COLUMNS) }
                                    PrintMiniChip("Fit Rows", settings.scalingMode == PrintScalingMode.FIT_ROWS, accent) { settings = settings.copy(scalingMode = PrintScalingMode.FIT_ROWS) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("N-Up:", fontSize = 11.sp, color = p.textSecondary)
                                    listOf(1, 2, 4, 6, 9).forEach { n ->
                                        PrintMiniChip("$n", settings.pagesPerSheet == n, accent) { settings = settings.copy(pagesPerSheet = n) }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    PrintDuplexMode.entries.forEach { d ->
                                        PrintMiniChip(
                                            when (d) { PrintDuplexMode.ONE_SIDED -> "1-Sided"; PrintDuplexMode.DUPLEX_LONG -> "2-Side Long"; PrintDuplexMode.DUPLEX_SHORT -> "2-Side Short" },
                                            settings.duplexMode == d,
                                            accent
                                        ) { settings = settings.copy(duplexMode = d) }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Header & Footer", fontSize = 12.sp, color = p.textPrimary)
                                    Switch(checked = settings.showHeaderFooter, onCheckedChange = { settings = settings.copy(showHeaderFooter = it) })
                                }
                                if (isExcel) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Print Gridlines", fontSize = 12.sp, color = p.textPrimary)
                                        Switch(checked = settings.showGridlines, onCheckedChange = { settings = settings.copy(showGridlines = it) })
                                    }
                                }
                            }
                        }
                    }
                }

                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        previewPane(Modifier.weight(1.1f).fillMaxHeight())
                        settingsPane(Modifier.weight(0.9f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        previewPane(Modifier.fillMaxWidth().heightIn(min = 250.dp, max = 330.dp))
                        settingsPane(Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }

            // Anchored Bottom Action Bar
            HorizontalDivider(color = p.divider)
            Row(
                modifier = Modifier.fillMaxWidth().background(p.elevatedBg).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onSavePdf != null) {
                    OutlinedButton(onClick = { onDismiss(); onSavePdf() }, shape = RoundedCornerShape(10.dp), modifier = Modifier.height(44.dp)) {
                        Icon(Icons.Outlined.PictureAsPdf, null, tint = Color(0xFFDC2626), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save PDF", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    }
                }
                Button(
                    onClick = { launchPrint() },
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(44.dp)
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
private fun PrintMiniChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val p = LocalWsPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else p.inputBg)
            .border(if (selected) 1.dp else 0.7.dp, if (selected) accent else p.divider, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) accent else p.textPrimary, maxLines = 1)
    }
}
