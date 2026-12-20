package shree.office.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.opendocument.core.DecodedFile
import app.opendocument.core.Document
import app.opendocument.core.Html
import app.opendocument.core.HtmlColorScheme
import app.opendocument.core.HtmlConfig
import app.opendocument.core.HtmlEditSession
import app.opendocument.core.HtmlEditingScope
import app.opendocument.core.HtmlPageLayout
import app.opendocument.core.HtmlService
import app.opendocument.core.HtmlTableGridlines
import app.opendocument.core.HtmlViewportMode
import app.opendocument.core.HttpServer
import app.opendocument.core.Odr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.rememberAdaptiveAccent
import java.io.File

private val SUPPORTED_EXACT_EXTENSIONS = setOf(
    "docx", "doc", "odt", "rtf", "pdf", "txt", "md",
    "xlsx", "xls", "ods", "csv", "tsv",
    "pptx", "ppt", "odp"
)

private data class DesktopViewTab(
    val index: Int,
    val name: String,
    val path: String
)

private class ExactEngineHandle(
    val resolvedFile: File,
    val isTempFile: Boolean,
    val decoded: DecodedFile,
    val document: Document?,
    val service: HtmlService,
    val editSession: HtmlEditSession?,
    val server: HttpServer?,
    val port: Int,
    val views: List<DesktopViewTab>,
    val canEdit: Boolean,
    val canSave: Boolean
) {
    fun dispose() {
        runCatching { server?.stop() }
        runCatching { editSession?.close() }
        runCatching { service.close() }
        runCatching { decoded.close() }
        if (isTempFile) {
            runCatching { resolvedFile.delete() }
        }
    }
}

private sealed interface ExactEngineUiState {
    data object Loading : ExactEngineUiState
    data class NeedsPassword(val message: String?) : ExactEngineUiState
    data class Ready(val handle: ExactEngineHandle) : ExactEngineUiState
    data class Error(val message: String) : ExactEngineUiState
}

// High-fidelity offline desktop rendering & editing surface powered by OpenDocument.core (libodr_jni.so).
// Serves multi-sheet workbooks and paginated documents over a local 127.0.0.1 loopback server inside WebView.
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ExactDesktopViewer(
    title: String,
    sourceFilePath: String?,
    isDirty: Boolean,
    isSpreadsheet: Boolean,
    accentColor: Color,
    tempExportProvider: suspend (File) -> File,
    onSavedToPath: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val resolvedAccent = rememberAdaptiveAccent(accentColor)

    var useDarkPaper by remember { mutableStateOf(colors.background.luminance() < 0.5f) }
    var singlePageMode by remember { mutableStateOf(false) }
    var gridlinesMode by remember { mutableStateOf(HtmlTableGridlines.SOFT) }
    var editEnabled by remember { mutableStateOf(false) }
    var zoomPercent by remember { mutableIntStateOf(100) }
    var activeViewIndex by remember { mutableIntStateOf(0) }
    var passwordInput by remember { mutableStateOf("") }
    var submittedPassword by remember { mutableStateOf<String?>(null) }
    var hasEngineEdits by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var engineState by remember { mutableStateOf<ExactEngineUiState>(ExactEngineUiState.Loading) }
    var activeHandle by remember { mutableStateOf<ExactEngineHandle?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    BackHandler(onBack = onDismiss)

    // Ensure native engine resources and temp export files are always released on exit
    DisposableEffect(Unit) {
        onDispose {
            activeHandle?.dispose()
            activeHandle = null
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    // Re-open / re-translate whenever paper theme, layout, gridlines, edit mode, or submitted password changes
    LaunchedEffect(
        sourceFilePath,
        isDirty,
        useDarkPaper,
        singlePageMode,
        gridlinesMode,
        editEnabled,
        submittedPassword
    ) {
        engineState = ExactEngineUiState.Loading
        statusBanner = null

        val nextState = withContext(Dispatchers.IO) {
            try {
                // Prefer the untouched original file on disk for 100% identical formatting
                val originalCandidate = sourceFilePath?.let { File(it) }
                val canUseOriginal = !isDirty &&
                    originalCandidate != null &&
                    originalCandidate.exists() &&
                    originalCandidate.length() > 0L &&
                    originalCandidate.extension.lowercase() in SUPPORTED_EXACT_EXTENSIONS

                val (targetFile, isTemp) = if (canUseOriginal) {
                    originalCandidate!! to false
                } else {
                    val ext = if (isSpreadsheet) "xlsx" else "docx"
                    val out = File(context.cacheDir, "exact_desktop_${System.currentTimeMillis()}.$ext")
                    tempExportProvider(out) to true
                }

                var decoded = Odr.open(targetFile.absolutePath)
                if (decoded.passwordEncrypted()) {
                    val pwd = submittedPassword
                    if (pwd.isNullOrEmpty()) {
                        decoded.close()
                        if (isTemp) targetFile.delete()
                        return@withContext ExactEngineUiState.NeedsPassword(null)
                    }
                    decoded = try {
                        val decrypted = decoded.decrypt(pwd)
                        decoded.close()
                        decrypted
                    } catch (ex: Exception) {
                        decoded.close()
                        if (isTemp) targetFile.delete()
                        return@withContext ExactEngineUiState.NeedsPassword("Incorrect password. Please try again.")
                    }
                }

                val cfg = HtmlConfig().apply {
                    embedImages = true
                    embedShippedResources = true
                    allowExternalContent = false
                    colorScheme = if (useDarkPaper) HtmlColorScheme.DARK else HtmlColorScheme.LIGHT
                    pageLayout = if (singlePageMode) HtmlPageLayout.SINGLE else HtmlPageLayout.CONTINUOUS
                    textDocumentMargin = true
                    textDocumentPagination = true
                    textDocumentPageBreaks = true
                    textDocumentPageBorders = true
                    spreadsheetGrid = true
                    spreadsheetGridlines = gridlinesMode
                    viewportMode = HtmlViewportMode.FIT_WIDTH
                    spreadsheetViewportMode = HtmlViewportMode.FIT_WIDTH
                    keyboardNavigation = true
                    keyboardShortcuts = true
                    sheetEditOnClick = editEnabled
                    editable = editEnabled
                    editingScope = HtmlEditingScope.DOCUMENT
                    if (editEnabled) {
                        hostMessageHandler = "ShreeOdrHost"
                    }
                }

                val service = Html.translate(decoded, cfg)
                val views = service.listViews().map { v ->
                    DesktopViewTab(
                        index = v.index().toInt(),
                        name = v.name().ifBlank { if (isSpreadsheet) "Sheet ${v.index() + 1}" else "Page ${v.index() + 1}" },
                        path = v.path()
                    )
                }.ifEmpty {
                    listOf(DesktopViewTab(0, if (isSpreadsheet) "Sheet 1" else "Document", "index.html"))
                }

                val canEdit = service.isEditable()
                val editSession = if (editEnabled && canEdit) {
                    runCatching { service.editSession() }.getOrNull()
                } else null

                val document = runCatching {
                    if (decoded.isDocumentFile()) decoded.asDocumentFile().document() else null
                }.getOrNull()
                val canSave = !isTemp && document != null && runCatching { document.isSavable() }.getOrDefault(false)

                var server: HttpServer? = null
                var boundPort = -1
                if (Odr.hasHttpServer()) {
                    try {
                        val s = HttpServer()
                        s.connectService(service, "/doc")
                        boundPort = s.bind("127.0.0.1", 0)
                        if (boundPort > 0) {
                            Thread({ runCatching { s.listen() } }, "odr-local-http").apply {
                                isDaemon = true
                                start()
                            }
                            server = s
                        } else {
                            runCatching { s.stop() }
                        }
                    } catch (_: Exception) {
                        boundPort = -1
                        server = null
                    }
                }

                ExactEngineUiState.Ready(
                    ExactEngineHandle(
                        resolvedFile = targetFile,
                        isTempFile = isTemp,
                        decoded = decoded,
                        document = document,
                        service = service,
                        editSession = editSession,
                        server = server,
                        port = boundPort,
                        views = views,
                        canEdit = canEdit,
                        canSave = canSave
                    )
                )
            } catch (ex: Exception) {
                ExactEngineUiState.Error(ex.message ?: "Unable to render document with Exact Desktop Engine.")
            }
        }

        // Release previous handle before assigning the newly translated handle
        activeHandle?.dispose()
        activeHandle = (nextState as? ExactEngineUiState.Ready)?.handle
        if (nextState is ExactEngineUiState.Ready) {
            activeViewIndex = activeViewIndex.coerceIn(0, nextState.handle.views.lastIndex)
            hasEngineEdits = false
        }
        engineState = nextState
    }

    // Apply zoom level cleanly inside WebView whenever zoomPercent changes
    LaunchedEffect(zoomPercent, webViewRef) {
        val factor = zoomPercent.coerceIn(50, 260)
        webViewRef?.evaluateJavascript(
            "try{document.documentElement.style.zoom='${factor}%';}catch(e){}",
            null
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (useDarkPaper) Color(0xFF101318) else Color(0xFFECEFF4))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Desktop-style top bar with Back, Title, Paper Theme, Page/Grid toggle, Edit/Save
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(crystal.dockBg)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("exact_viewer_back_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Editor",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                Text(
                    text = title,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val readyHandle = (engineState as? ExactEngineUiState.Ready)?.handle
                val subtitleText = when {
                    hasEngineEdits -> "Desktop Engine • Unsaved edits"
                    editEnabled -> "Desktop Engine • Interactive Edit"
                    readyHandle != null && !readyHandle.isTempFile -> "Desktop Engine • Original Fidelity"
                    else -> "Desktop Engine • Exact Preview"
                }
                Text(
                    text = subtitleText,
                    color = resolvedAccent,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Light / Dark paper toggle
            IconButton(
                onClick = { useDarkPaper = !useDarkPaper },
                modifier = Modifier.testTag("exact_viewer_theme_btn")
            ) {
                Icon(
                    if (useDarkPaper) Icons.Default.LightMode else Icons.Default.DarkMode,
                    contentDescription = if (useDarkPaper) "Switch to Light Paper" else "Switch to Dark Paper",
                    tint = colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Layout toggle: Gridlines for Excel, Continuous/Single Page for Word
            if (isSpreadsheet) {
                IconButton(
                    onClick = {
                        gridlinesMode = when (gridlinesMode) {
                            HtmlTableGridlines.SOFT -> HtmlTableGridlines.HARD
                            HtmlTableGridlines.HARD -> HtmlTableGridlines.NONE
                            HtmlTableGridlines.NONE -> HtmlTableGridlines.SOFT
                        }
                    },
                    modifier = Modifier.testTag("exact_viewer_grid_btn")
                ) {
                    Icon(
                        Icons.Default.GridOn,
                        contentDescription = "Cycle Gridlines",
                        tint = if (gridlinesMode == HtmlTableGridlines.NONE) colors.onSurfaceVariant else resolvedAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = { singlePageMode = !singlePageMode },
                    modifier = Modifier.testTag("exact_viewer_layout_btn")
                ) {
                    Icon(
                        if (singlePageMode) Icons.Default.MenuBook else Icons.Default.ViewStream,
                        contentDescription = if (singlePageMode) "Single Page Mode" else "Continuous Page Mode",
                        tint = resolvedAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Toggle Desktop Interactive Edit vs View-Only
            IconButton(
                onClick = { editEnabled = !editEnabled },
                modifier = Modifier.testTag("exact_viewer_edit_btn")
            ) {
                Icon(
                    if (editEnabled) Icons.Default.Visibility else Icons.Default.Edit,
                    contentDescription = if (editEnabled) "Switch to Read-Only" else "Enable Desktop Editing",
                    tint = if (editEnabled) resolvedAccent else colors.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Save changes applied through HtmlEditSession back to the original file
            val ready = (engineState as? ExactEngineUiState.Ready)?.handle
            if (hasEngineEdits && ready?.canSave == true) {
                IconButton(
                    onClick = {
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching {
                                    ready.document?.save(ready.resolvedFile.absolutePath)
                                    true
                                }.getOrDefault(false)
                            }
                            if (saved) {
                                hasEngineEdits = false
                                statusBanner = "Saved changes to original file."
                                onSavedToPath?.invoke(ready.resolvedFile.absolutePath)
                            } else {
                                statusBanner = "Unable to save this format directly."
                            }
                        }
                    },
                    modifier = Modifier.testTag("exact_viewer_save_btn")
                ) {
                    Icon(
                        Icons.Default.Save,
                        contentDescription = "Save Desktop Edits",
                        tint = resolvedAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Optional status notification pill
        statusBanner?.let { msg ->
            Surface(
                color = resolvedAccent.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = msg,
                    color = resolvedAccent,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Main content area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = engineState) {
                is ExactEngineUiState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = resolvedAccent, strokeWidth = 2.5.dp)
                        Text(
                            text = "Rendering with desktop engine...",
                            color = if (useDarkPaper) Color(0xFFD5DCE6) else Color(0xFF28303D),
                            fontSize = 13.sp
                        )
                    }
                }

                is ExactEngineUiState.NeedsPassword -> {
                    AlertDialog(
                        onDismissRequest = onDismiss,
                        icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = resolvedAccent) },
                        title = { Text("Protected Document") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = state.message ?: "Enter password to open this encrypted file.",
                                    fontSize = 13.sp
                                )
                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it },
                                    singleLine = true,
                                    label = { Text("Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth().testTag("exact_viewer_password_input")
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = { submittedPassword = passwordInput },
                                enabled = passwordInput.isNotEmpty(),
                                modifier = Modifier.testTag("exact_viewer_password_unlock_btn")
                            ) {
                                Text("Unlock")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = onDismiss) { Text("Cancel") }
                        }
                    )
                }

                is ExactEngineUiState.Error -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = state.message,
                            color = colors.error,
                            fontSize = 13.5.sp
                        )
                        Button(onClick = onDismiss) {
                            Text("Return to Editor")
                        }
                    }
                }

                is ExactEngineUiState.Ready -> {
                    val handle = state.handle
                    val activeView = handle.views.getOrElse(activeViewIndex) { handle.views.first() }
                    val targetUrl = if (handle.server != null && handle.port > 0) {
                        "http://127.0.0.1:${handle.port}/doc/${activeView.path.trimStart('/')}"
                    } else null

                    AndroidView(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("exact_viewer_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    setSupportZoom(true)
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    cacheMode = WebSettings.LOAD_NO_CACHE
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val host = request?.url?.host ?: return true
                                        // Allow only local loopback navigation inside the offline document viewer
                                        return host != "127.0.0.1" && host != "localhost"
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        val factor = zoomPercent.coerceIn(50, 260)
                                        view?.evaluateJavascript(
                                            "try{document.documentElement.style.zoom='${factor}%';}catch(e){}",
                                            null
                                        )
                                    }
                                }
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun postMessage(payload: String) {
                                            val session = activeHandle?.editSession ?: return
                                            val applied = runCatching {
                                                session.apply(payload)
                                                true
                                            }.getOrDefault(false)
                                            if (applied) {
                                                post { hasEngineEdits = true }
                                            }
                                        }
                                    },
                                    "ShreeOdrHost"
                                )
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            val tagKey = "${handle.port}|${activeView.path}|$useDarkPaper|$singlePageMode|$gridlinesMode|$editEnabled"
                            if (wv.tag != tagKey) {
                                wv.tag = tagKey
                                if (targetUrl != null) {
                                    wv.loadUrl(targetUrl)
                                } else {
                                    val htmlContent = runCatching {
                                        handle.service.writeHtml(activeView.path).html
                                    }.getOrElse { "" }
                                    wv.loadDataWithBaseURL(
                                        "http://127.0.0.1/",
                                        htmlContent,
                                        "text/html",
                                        "UTF-8",
                                        null
                                    )
                                }
                            }
                        }
                    )

                    // Compact floating zoom controller (Zoom Out / Fit % / Zoom In)
                    Surface(
                        color = crystal.dockBg.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(0.8.dp, resolvedAccent.copy(alpha = 0.4f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { zoomPercent = (zoomPercent - 15).coerceAtLeast(50) },
                                modifier = Modifier.testTag("exact_viewer_zoom_out")
                            ) {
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
                            IconButton(
                                onClick = { zoomPercent = (zoomPercent + 15).coerceAtMost(260) },
                                modifier = Modifier.testTag("exact_viewer_zoom_in")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Sheet / Page switcher bar when multiple views exist (e.g., Excel workbook tabs or PDF pages)
        val views = (engineState as? ExactEngineUiState.Ready)?.handle?.views.orEmpty()
        if (views.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(crystal.dockBg)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                views.forEachIndexed { idx, viewTab ->
                    val selected = idx == activeViewIndex
                    Surface(
                        color = if (selected) resolvedAccent.copy(alpha = 0.22f) else colors.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            width = if (selected) 1.2.dp else 0.5.dp,
                            color = if (selected) resolvedAccent else colors.outline.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { activeViewIndex = idx }
                            .testTag("exact_viewer_tab_$idx")
                    ) {
                        Text(
                            text = viewTab.name,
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
