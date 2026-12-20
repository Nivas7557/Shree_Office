package shree.office.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import shree.office.R
import shree.office.engine.DesktopGridlinesMode
import shree.office.engine.DesktopHtmlPage
import shree.office.engine.DesktopHtmlRenderer
import shree.office.engine.WordDesktopEngine
import shree.office.model.DocDocument
import shree.office.model.SheetWorkbook
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.rememberAdaptiveAccent
import java.io.File

private class ShreeDeskJsBridge(
    private val mainHandler: Handler,
    private val onDocMetricsCb: () -> ((Int) -> Unit)?,
    private val onSelectCellCb: () -> ((Int, Int) -> Unit)?,
    private val onSelectColCb: () -> ((Int) -> Unit)?,
    private val onSelectRowCb: () -> ((Int) -> Unit)?
) {
    @JavascriptInterface
    fun onDocMetrics(totalPages: Int) {
        mainHandler.post { onDocMetricsCb()?.invoke(totalPages.coerceAtLeast(1)) }
    }

    @JavascriptInterface
    fun onSelectCell(r: Int, c: Int) {
        mainHandler.post { onSelectCellCb()?.invoke(r, c) }
    }

    @JavascriptInterface
    fun onSelectCol(col: Int) {
        mainHandler.post { onSelectColCb()?.invoke(col) }
    }

    @JavascriptInterface
    fun onSelectRow(row: Int) {
        mainHandler.post { onSelectRowCb()?.invoke(row) }
    }
}

// Embedded Dual-Engine Smart Canvas that sits INSIDE OverlayThumbRibbonHost.mainCanvas
// so all Shree Office Ribbons, Top Bar, Toolbars, Undo/Redo & Floating Controls remain live.
@SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
@Composable
fun EmbeddedDesktopWebCanvas(
    sourceFilePath: String?,
    isDirty: Boolean,
    isSpreadsheet: Boolean,
    accentColor: Color,
    darkPaper: Boolean,
    singlePageMode: Boolean,
    gridlinesMode: DesktopGridlinesMode = DesktopGridlinesMode.SOFT,
    showHeadings: Boolean = true,
    zoomPercent: Int = 100,
    activeSheetIndex: Int = 0,
    activeRow: Int = 0,
    activeCol: Int = 0,
    docDocument: DocDocument? = null,
    sheetWorkbook: SheetWorkbook? = null,
    onDocPageCountChanged: ((Int) -> Unit)? = null,
    onSheetCellSelected: ((Int, Int) -> Unit)? = null,
    onSheetColSelected: ((Int) -> Unit)? = null,
    onSheetRowSelected: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val resolvedAccent = rememberAdaptiveAccent(accentColor)

    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pages by remember { mutableStateOf<List<DesktopHtmlPage>>(emptyList()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val latestDocPagesCb by rememberUpdatedState(onDocPageCountChanged)
    val latestCellCb by rememberUpdatedState(onSheetCellSelected)
    val latestColCb by rememberUpdatedState(onSheetColSelected)
    val latestRowCb by rememberUpdatedState(onSheetRowSelected)
    val latestZoomPercent by rememberUpdatedState(zoomPercent)
    val latestActiveRow by rememberUpdatedState(activeRow)
    val latestActiveCol by rememberUpdatedState(activeCol)
    val latestIsSpreadsheet by rememberUpdatedState(isSpreadsheet)

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val jsBridge = remember(mainHandler) {
        ShreeDeskJsBridge(
            mainHandler = mainHandler,
            onDocMetricsCb = { latestDocPagesCb },
            onSelectCellCb = { latestCellCb },
            onSelectColCb = { latestColCb },
            onSelectRowCb = { latestRowCb }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            webViewRef?.let { wv ->
                wv.removeJavascriptInterface("ShreeDeskBridge")
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.clearHistory()
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.removeAllViews()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    LaunchedEffect(
        sourceFilePath,
        isDirty,
        isSpreadsheet,
        darkPaper,
        singlePageMode,
        gridlinesMode,
        showHeadings,
        docDocument,
        sheetWorkbook
    ) {
        isLoading = pages.isEmpty()
        errorMsg = null
        try {
            val rendered = withContext(Dispatchers.IO) {
                if (isSpreadsheet) {
                    val wb = sheetWorkbook ?: error("Workbook unavailable")
                    DesktopHtmlRenderer.renderWorkbookPages(
                        workbook = wb,
                        darkPaper = darkPaper,
                        gridlines = gridlinesMode,
                        showHeadings = showHeadings,
                        pageBreakView = singlePageMode,
                        activeRow = activeRow,
                        activeCol = activeCol
                    )
                } else {
                    val original = sourceFilePath?.let { File(it) }
                    val canUseOriginalDocx = !isDirty &&
                        original != null &&
                        original.exists() &&
                        original.length() > 0L &&
                        original.extension.equals("docx", ignoreCase = true)
                    val page = if (canUseOriginalDocx) {
                        WordDesktopEngine.renderDocx(original!!, darkPaper, singlePageMode)
                    } else {
                        val doc = docDocument ?: error("Document unavailable")
                        WordDesktopEngine.renderModel(doc, darkPaper, singlePageMode)
                    }
                    listOf(page)
                }
            }
            pages = rendered
        } catch (ce: CancellationException) {
            throw ce
        } catch (ex: Exception) {
            errorMsg = ex.message ?: "Unable to render desktop view."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(zoomPercent, webViewRef) {
        val pct = zoomPercent.coerceIn(50, 260)
        webViewRef?.evaluateJavascript(
            "try{if(window.__setDeskZoom){window.__setDeskZoom($pct);}else{document.body.style.zoom='${pct}%';}}catch(e){}",
            null
        )
    }

    LaunchedEffect(activeRow, activeCol, isSpreadsheet, webViewRef) {
        if (isSpreadsheet) {
            webViewRef?.evaluateJavascript(
                "try{if(window.__setActiveCell){window.__setActiveCell($activeRow,$activeCol);}}catch(e){}",
                null
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (darkPaper) Color(0xFF0B0E14) else Color(0xFFDFE4EC))
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator(color = resolvedAccent, modifier = Modifier.align(Alignment.Center))
            }
            errorMsg != null -> {
                Text(
                    text = errorMsg.orEmpty(),
                    color = colors.error,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
            }
            pages.isNotEmpty() -> {
                val safeIdx = activeSheetIndex.coerceIn(0, pages.lastIndex)
                val activePage = pages[safeIdx]
                AndroidView(
                    modifier = Modifier.fillMaxSize().testTag("embedded_desktop_webview"),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(if (darkPaper) 0xFF0B0E14.toInt() else 0xFFDFE4EC.toInt())
                            settings.apply {
                                javaScriptEnabled = true
                                textZoom = 100
                                minimumFontSize = 1
                                minimumLogicalFontSize = 1
                                builtInZoomControls = false
                                displayZoomControls = false
                                setSupportZoom(false)
                                useWideViewPort = false
                                loadWithOverviewMode = false
                                layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                allowFileAccess = false
                                allowContentAccess = false
                            }
                            addJavascriptInterface(jsBridge, "ShreeDeskBridge")
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val uri = request?.url ?: return null
                                    if (uri.host == "shree.local" && uri.path?.startsWith("/font/") == true) {
                                        val resId = when (uri.lastPathSegment) {
                                            "carlito.ttf" -> R.font.carlito
                                            "caladea.ttf" -> R.font.caladea
                                            "arimo.ttf" -> R.font.arimo
                                            "tinos.ttf" -> R.font.tinos
                                            "open_sans.ttf" -> R.font.open_sans
                                            "roboto.ttf" -> R.font.roboto
                                            "lato.ttf" -> R.font.lato
                                            "plus_jakarta_sans.ttf" -> R.font.plus_jakarta_sans
                                            "merriweather.ttf" -> R.font.merriweather
                                            "jetbrains_mono.ttf" -> R.font.jetbrains_mono
                                            else -> null
                                        }
                                        if (resId != null) {
                                            return try {
                                                val stream = ctx.resources.openRawResource(resId)
                                                WebResourceResponse(
                                                    "font/ttf",
                                                    null,
                                                    200,
                                                    "OK",
                                                    mapOf("Access-Control-Allow-Origin" to "*"),
                                                    stream
                                                )
                                            } catch (_: Exception) {
                                                null
                                            }
                                        }
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val pct = latestZoomPercent.coerceIn(50, 260)
                                    val sheetFlag = latestIsSpreadsheet
                                    val r = latestActiveRow
                                    val c = latestActiveCol
                                    view?.evaluateJavascript(
                                        "try{if(window.__setDeskZoom){window.__setDeskZoom($pct);}" +
                                            (if (sheetFlag) "if(window.__setActiveCell){window.__setActiveCell($r,$c);}" else "") +
                                            "}catch(e){}",
                                        null
                                    )
                                }
                            }
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        wv.setBackgroundColor(if (darkPaper) 0xFF0B0E14.toInt() else 0xFFDFE4EC.toInt())
                        val tagKey = "$safeIdx|$darkPaper|$singlePageMode|$gridlinesMode|$showHeadings|${activePage.html.hashCode()}"
                        if (wv.tag != tagKey) {
                            wv.tag = tagKey
                            wv.loadDataWithBaseURL("https://shree.local/", activePage.html, "text/html", "UTF-8", null)
                        }
                    }
                )
            }
        }
    }
}

// Standalone fullscreen Desktop View modal (wraps EmbeddedDesktopWebCanvas cleanly when invoked directly)
@Composable
fun ExactDesktopViewer(
    title: String,
    sourceFilePath: String?,
    isDirty: Boolean,
    isSpreadsheet: Boolean,
    accentColor: Color,
    docDocument: DocDocument? = null,
    sheetWorkbook: SheetWorkbook? = null,
    initialDarkPaper: Boolean? = null,
    initialSinglePage: Boolean = false,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = rememberAdaptiveAccent(accentColor)

    var useDarkPaper by remember(initialDarkPaper) {
        mutableStateOf(initialDarkPaper ?: (colors.background.luminance() < 0.5f))
    }
    var singlePageMode by remember(initialSinglePage) { mutableStateOf(initialSinglePage) }
    var gridlinesMode by remember { mutableStateOf(DesktopGridlinesMode.SOFT) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var activeViewIndex by remember { mutableIntStateOf(sheetWorkbook?.activeSheetIndex ?: 0) }
    val sheetNames = remember(sheetWorkbook) {
        sheetWorkbook?.sheets?.mapIndexed { idx, ws -> ws.name.ifBlank { "Sheet ${idx + 1}" } } ?: emptyList()
    }

    BackHandler(onBack = onDismiss)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (useDarkPaper) Color(0xFF0B0E14) else Color(0xFFDFE4EC))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(crystal.dockBg)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onDismiss, modifier = Modifier.testTag("exact_viewer_back_btn")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Editor", tint = colors.onSurface, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                Text(title, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = if (isSpreadsheet) "Desktop Grid • ${gridlinesMode.label} lines" else "Desktop Print View",
                    color = resolvedAccent,
                    fontSize = 10.5.sp,
                    maxLines = 1
                )
            }
            IconButton(onClick = { useDarkPaper = !useDarkPaper }, modifier = Modifier.testTag("exact_viewer_theme_btn")) {
                Icon(
                    if (useDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = if (useDarkPaper) "Light Paper" else "Dark Paper",
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (isSpreadsheet) {
                IconButton(onClick = { gridlinesMode = gridlinesMode.next() }, modifier = Modifier.testTag("exact_viewer_grid_btn")) {
                    Icon(
                        Icons.Default.GridOn,
                        contentDescription = "Cycle Gridlines",
                        tint = if (gridlinesMode == DesktopGridlinesMode.NONE) colors.onSurfaceVariant else resolvedAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(onClick = { singlePageMode = !singlePageMode }, modifier = Modifier.testTag("exact_viewer_layout_btn")) {
                    Icon(
                        if (singlePageMode) Icons.AutoMirrored.Filled.MenuBook else Icons.Default.ViewStream,
                        contentDescription = if (singlePageMode) "Single Page" else "Continuous Page",
                        tint = resolvedAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            EmbeddedDesktopWebCanvas(
                sourceFilePath = sourceFilePath,
                isDirty = isDirty,
                isSpreadsheet = isSpreadsheet,
                accentColor = accentColor,
                darkPaper = useDarkPaper,
                singlePageMode = singlePageMode,
                gridlinesMode = gridlinesMode,
                zoomPercent = zoomPercent,
                activeSheetIndex = activeViewIndex,
                docDocument = docDocument,
                sheetWorkbook = sheetWorkbook
            )

            Surface(
                color = crystal.dockBg.copy(alpha = 0.92f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(0.8.dp, resolvedAccent.copy(alpha = 0.4f)),
                shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { zoomPercent = (zoomPercent - 15).coerceAtLeast(50) }, modifier = Modifier.testTag("exact_viewer_zoom_out")) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "$zoomPercent%",
                        color = resolvedAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { zoomPercent = 100 }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("exact_viewer_zoom_fit")
                    )
                    IconButton(onClick = { zoomPercent = (zoomPercent + 15).coerceAtMost(260) }, modifier = Modifier.testTag("exact_viewer_zoom_in")) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (isSpreadsheet && sheetNames.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(crystal.dockBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sheetNames.forEachIndexed { idx, name ->
                    val selected = idx == activeViewIndex
                    Surface(
                        color = if (selected) resolvedAccent.copy(alpha = 0.22f) else colors.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (selected) 1.2.dp else 0.5.dp, if (selected) resolvedAccent else colors.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activeViewIndex = idx }
                            .testTag("exact_viewer_tab_$idx")
                    ) {
                        Text(
                            text = name,
                            color = if (selected) resolvedAccent else colors.onSurface,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
