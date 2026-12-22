package shree.office.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import shree.office.model.OpenTab
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.renderNodeZoomLayer
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import java.io.File

// Reusable PDF viewing canvas with responsive scaling, lazy page rendering, night-mode invert,
// smooth pinch-to-zoom, double-tap reset, and dedicated 1-tap "Reset 100%" action.
@Composable
fun PdfViewerArea(
    file: File,
    title: String,
    modifier: Modifier = Modifier,
    onNightInvertToggle: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    onSavePdfCopy: (() -> Unit)? = null,
    onSharePdf: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val density = LocalDensity.current

    var zoomPercent by remember { mutableIntStateOf(100) }
    var livePinchScale by remember { mutableFloatStateOf(1f) }
    var invertForNight by remember { mutableStateOf(false) }
    var pageCount by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var rendererHolder by remember { mutableStateOf<PdfSession?>(null) }
    val listState = rememberLazyListState()

    val bitmapCache = remember(file.absolutePath) {
        object : LruCache<String, Bitmap>(24) {}
    }

    DisposableEffect(file.absolutePath) {
        var session: PdfSession? = null
        var openedFd: ParcelFileDescriptor? = null
        try {
            if (!file.exists() || file.length() == 0L) {
                errorMessage = "PDF file is empty or could not be found."
            } else {
                openedFd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(openedFd)
                session = PdfSession(openedFd, renderer, Mutex())
                openedFd = null
                rendererHolder = session
                pageCount = renderer.pageCount
                errorMessage = if (renderer.pageCount == 0) "This PDF has no pages." else null
            }
        } catch (_: SecurityException) {
            runCatching { openedFd?.close() }
            errorMessage = "This PDF is password-protected and cannot be opened here."
        } catch (e: Exception) {
            runCatching { openedFd?.close() }
            errorMessage = "Unable to open PDF: ${e.message ?: "Unsupported format"}"
        }

        onDispose {
            bitmapCache.evictAll()
            rendererHolder = null
            val toClose = session
            if (toClose != null) {
                toClose.isClosed = true
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    toClose.mutex.withLock {
                        runCatching { toClose.renderer.close() }
                        runCatching { toClose.descriptor.close() }
                    }
                }
            }
        }
    }

    val currentPageIndex by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceIn(1, pageCount.coerceAtLeast(1)) }
    }

    val invertFilter = remember(invertForNight) {
        if (!invertForNight) null
        else ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.90f, 0f, 0f, 0f, 232f,
                    0f, -0.90f, 0f, 0f, 235f,
                    0f, 0f, -0.90f, 0f, 240f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .crystalBackground()
    ) {
        val hPad = (maxWidth * 0.035f).coerceIn(10.dp, 24.dp)
        val contentWidthDp = (maxWidth - hPad * 2).coerceAtLeast(240.dp)
        val viewportWidthPx = with(density) { contentWidthDp.toPx() }.toInt().coerceAtLeast(360)

        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val activeSession = rendererHolder
                when {
                    errorMessage != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(hPad),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .widthIn(max = 420.dp)
                                    .crystalSurface(shape = RoundedCornerShape(22.dp), elevated = true, accentTint = OfficeTokens.DangerRed)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = OfficeTokens.DangerRed,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Couldn't Open PDF",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    fontSize = 13.sp,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }

                    activeSession != null && pageCount > 0 -> {
                        val hScroll = rememberScrollState()
                        val pageWidthDp = contentWidthDp * (zoomPercent / 100f)
                        val containerWidthDp = pageWidthDp + hPad * 2
                        val targetPageWidthPx = ((viewportWidthPx * (zoomPercent / 100f)).toInt()).coerceIn(480, 2400)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            livePinchScale = 1f
                                            zoomPercent = 100
                                        }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectTransformGestures { _, _, zoom, _ ->
                                        if (zoom != 1f) {
                                            livePinchScale = (livePinchScale * zoom).coerceIn(0.6f, 3.0f)
                                        }
                                    }
                                }
                                .let { if (zoomPercent > 100 || livePinchScale > 1.02f) it.horizontalScroll(hScroll) else it },
                            contentAlignment = Alignment.TopCenter
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(containerWidthDp)
                                    .renderNodeScrollLayer()
                                    .renderNodeZoomLayer(
                                        scaleProvider = { livePinchScale },
                                        origin = TransformOrigin(0.5f, 0f)
                                    ),
                                contentPadding = PaddingValues(
                                    start = hPad,
                                    end = hPad,
                                    top = 6.dp,
                                    bottom = 90.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                items(count = pageCount, key = { it }) { pageIndex ->
                                    PdfPageCard(
                                        session = activeSession,
                                        pageIndex = pageIndex,
                                        targetWidthPx = targetPageWidthPx,
                                        cache = bitmapCache,
                                        colorFilter = invertFilter,
                                        pageWidthDp = pageWidthDp,
                                        isDark = crystal.isDark
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.primary)
                        }
                    }
                }
            }

            // Floating Bottom Control Dock: Page counter, Night-reading toggle, Zoom presets & 1-tap "Reset 100%"
            if (pageCount > 0 && errorMessage == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = hPad, vertical = 8.dp)
                        .crystalSurface(shape = CircleShape, elevated = true)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = OfficeTokens.DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$currentPageIndex / $pageCount",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        IconButton(
                            onClick = {
                                invertForNight = !invertForNight
                                onNightInvertToggle?.invoke()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                if (invertForNight) Icons.Default.LightMode else Icons.Default.Contrast,
                                contentDescription = "Night reading mode",
                                tint = if (invertForNight) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Dedicated Reset 100% action chip
                        val isNonDefaultZoom = zoomPercent != 100 || livePinchScale != 1f
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (isNonDefaultZoom) OfficeTokens.DangerRed.copy(alpha = 0.16f) else Color.Transparent)
                                .border(
                                    width = if (isNonDefaultZoom) 1.dp else 0.5.dp,
                                    color = if (isNonDefaultZoom) OfficeTokens.DangerRed else crystal.hairlineBorder,
                                    shape = CircleShape
                                )
                                .clickable {
                                    zoomPercent = 100
                                    livePinchScale = 1f
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("pdf_reset_100_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "100% Reset",
                                fontSize = 11.sp,
                                fontWeight = if (isNonDefaultZoom) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isNonDefaultZoom) OfficeTokens.DangerRed else colors.onSurfaceVariant
                            )
                        }

                        listOf(125, 150, 200).forEach { pct ->
                            val selected = zoomPercent == pct && livePinchScale == 1f
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(if (selected) colors.primary.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable {
                                        zoomPercent = pct
                                        livePinchScale = 1f
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("pdf_zoom_$pct"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$pct%",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.primary else colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// Standalone full-screen PDF Viewer (with top app bar)
@Composable
fun PdfViewerScreen(
    tab: OpenTab,
    onGoHome: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdfCopy: () -> Unit,
    onPrintClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val hPad = 12.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .crystalBackground()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = hPad, vertical = 8.dp)
                .crystalSurface(shape = RoundedCornerShape(18.dp), elevated = true)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onGoHome, modifier = Modifier.testTag("pdf_back_home_btn")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = colors.onSurface
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = tab.fileEntry.title,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "PDF Viewer • Pinch Zoom & Double-Tap Reset",
                    color = OfficeTokens.DangerRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            if (onPrintClick != null) {
                IconButton(onClick = onPrintClick, modifier = Modifier.testTag("pdf_print_btn")) {
                    Icon(Icons.Default.Print, contentDescription = "Print PDF", tint = colors.onSurface)
                }
            }
            IconButton(onClick = onSavePdfCopy, modifier = Modifier.testTag("pdf_save_copy_btn")) {
                Icon(Icons.Default.Download, contentDescription = "Save PDF copy", tint = colors.onSurface)
            }
            IconButton(onClick = onSharePdf, modifier = Modifier.testTag("pdf_share_btn")) {
                Icon(Icons.Default.Share, contentDescription = "Share PDF", tint = OfficeTokens.DangerRed)
            }
        }

        PdfViewerArea(
            file = File(tab.fileEntry.path),
            title = tab.fileEntry.title,
            modifier = Modifier.weight(1f),
            onPrintClick = onPrintClick,
            onSavePdfCopy = onSavePdfCopy,
            onSharePdf = onSharePdf
        )
    }
}

// Pure view-only PDF Preview Modal Dialog with close 'X' button — does NOT add or save to workspace tabs
@Composable
fun PdfQuickPreviewDialog(
    file: File,
    title: String,
    onDismiss: () -> Unit,
    onPrint: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
                    .clip(RoundedCornerShape(24.dp))
                    .crystalSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                    .border(0.65.dp, crystal.hairlineBorder, RoundedCornerShape(24.dp))
            ) {
                // Header with title, "PREVIEW ONLY" badge and prominent 'X' button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(OfficeTokens.DangerRed.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = OfficeTokens.DangerRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "PREVIEW ONLY • No Workspace Tabs Added",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = OfficeTokens.DangerRed
                        )
                    }

                    if (onPrint != null) {
                        IconButton(onClick = onPrint, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Default.Print, contentDescription = "Print", tint = colors.onSurface)
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceVariant.copy(alpha = 0.5f))
                            .testTag("pdf_preview_close_btn")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close PDF Preview",
                            tint = colors.onSurface
                        )
                    }
                }

                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder)

                PdfViewerArea(
                    file = file,
                    title = title,
                    modifier = Modifier.weight(1f),
                    onPrintClick = onPrint
                )
            }
        }
    }
}

private data class PdfSession(
    val descriptor: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val mutex: Mutex,
    @Volatile var isClosed: Boolean = false
)

@Composable
private fun PdfPageCard(
    session: PdfSession,
    pageIndex: Int,
    targetWidthPx: Int,
    cache: LruCache<String, Bitmap>,
    colorFilter: ColorFilter?,
    pageWidthDp: androidx.compose.ui.unit.Dp,
    isDark: Boolean
) {
    val cacheKey = "${pageIndex}_$targetWidthPx"
    var bitmap by remember(cacheKey) { mutableStateOf(cache.get(cacheKey)) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(cacheKey, session) {
        if (bitmap != null || session.isClosed) return@LaunchedEffect
        val rendered = withContext(Dispatchers.IO) {
            cache.get(cacheKey) ?: session.mutex.withLock {
                if (session.isClosed) return@withLock null
                try {
                    session.renderer.openPage(pageIndex).use { page ->
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetWidthPx
                        val h = (w * aspect).toInt().coerceIn(200, 3200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (!session.isClosed) cache.put(cacheKey, bmp)
                        bmp
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }
        }
        if (!session.isClosed) {
            bitmap = rendered
        }
    }

    Box(
        modifier = Modifier
            .width(pageWidthDp)
            .gpu120HzScrollLayer()
            .shadow(elevation = if (isDark) 10.dp else 6.dp, shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "PDF Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(0.71f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.primary
                )
            }
        }
    }
}
