package shree.office.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.layout
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.zIndex
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import shree.office.model.OpenTab
import shree.office.ui.components.MotionTokens
import shree.office.ui.components.LocalGlassPopupsEnabled
import shree.office.ui.components.LocalOverlayTransparencyPct
import shree.office.ui.components.gpu120HzScrollLayer
import shree.office.ui.components.overlaySurfaceAlpha
import shree.office.ui.components.renderNodeScrollLayer
import shree.office.ui.components.renderNodeZoomLayer
import shree.office.ui.components.springPressScale
import shree.office.ui.theme.JetBrainsMonoFamily
import shree.office.ui.theme.LocalCrystalTheme
import shree.office.ui.theme.OfficeTokens
import shree.office.ui.theme.SrinivasSignatureWatermark
import shree.office.ui.theme.crystalBackground
import shree.office.ui.theme.crystalSurface
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Reading tone presets for comfortable long-form PDF reading.
private enum class PdfReadMode(val label: String, val icon: ImageVector) {
    CRISP("Crisp", Icons.Default.LightMode),
    SEPIA("Warm", Icons.AutoMirrored.Filled.MenuBook),
    NIGHT("Night", Icons.Default.Contrast)
}

private data class PdfPageMetrics(val widthPt: Int, val heightPt: Int)

private data class PdfSession(
    val descriptor: ParcelFileDescriptor,
    val renderer: PdfRenderer,
    val mutex: Mutex,
    @Volatile var isClosed: Boolean = false
)

// Computes a safe byte budget from the runtime heap so PDF caches never starve low-RAM devices.
private fun computePdfCacheBudgetBytes(fractionDivisor: Long, minMb: Int, maxMb: Int): Int {
    val maxHeapBytes = Runtime.getRuntime().maxMemory().coerceAtLeast(64L * 1024L * 1024L)
    val minBytes = minMb * 1024L * 1024L
    val maxBytes = maxMb * 1024L * 1024L
    return (maxHeapBytes / fractionDivisor).coerceIn(minBytes, maxBytes).toInt()
}

// Byte-capped LRU bitmap cache preventing OOM crashes on large multi-page PDFs.
private fun createPdfBitmapCache(maxBytes: Int): LruCache<String, Bitmap> =
    object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
    }

// Formats a file byte count into a short human-readable string (B, KB, MB).
private fun formatFileSizeReadable(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${(bytes / 1024.0).roundToInt()} KB"
    else -> String.format(Locale.getDefault(), "%.2f MB", bytes / (1024.0 * 1024.0))
}

// Streamlined Material 3 PDF Viewer: full-bleed uninterrupted reading canvas with a single compact
// floating bottom thumb-zone capsule (page counter, reading tone, conditional 100% reset chip, and
// a clean roll-up menu for Find/Jump, Print, Share, Save Copy, Rotate, Pages, and Info).
@Composable
fun PdfViewerArea(
    file: File,
    title: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") showStudioToolbar: Boolean = false,
    onNightInvertToggle: (() -> Unit)? = null,
    onPrintClick: (() -> Unit)? = null,
    onSavePdfCopy: (() -> Unit)? = null,
    onSharePdf: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // English: Pure 3-float GPU camera model (TopLeft affine: screen = doc * camScale + camOffset).
    // Zero LazyColumn relayout, zero coordinate fighting, zero zoom-% flicker.
    var camScale by remember { mutableFloatStateOf(1f) }
    var camOffsetX by remember { mutableFloatStateOf(0f) }
    var camOffsetY by remember { mutableFloatStateOf(0f) }
    var renderZoomBucket by remember { mutableIntStateOf(100) }
    var showZoomBadge by remember { mutableStateOf(false) }
    var isGestureActive by remember { mutableStateOf(false) }
    var camAnimJob by remember { mutableStateOf<Job?>(null) }
    var currentPageIndex by remember { mutableIntStateOf(1) }

    // Camera layout metrics refs used by jumpToPage / resetZoom outside BoxWithConstraints
    var camViewWidthPx by remember { mutableFloatStateOf(0f) }
    var camViewHeightPx by remember { mutableFloatStateOf(0f) }
    var camBasePageWidthPx by remember { mutableFloatStateOf(0f) }
    var camTotalDocHeightPx by remember { mutableFloatStateOf(0f) }
    var camPageTopsPx by remember { mutableStateOf(FloatArray(0)) }
    var camSidePadPx by remember { mutableFloatStateOf(24f) }
    var camTopPadPx by remember { mutableFloatStateOf(24f) }
    var camBottomPadPx by remember { mutableFloatStateOf(180f) }

    var readMode by remember { mutableStateOf(PdfReadMode.CRISP) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var showThumbnails by remember { mutableStateOf(false) }
    var showActionsMenu by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchMatches by remember { mutableStateOf<List<PdfSearchHit>>(emptyList()) }
    var activeMatchIndex by remember { mutableIntStateOf(0) }
    var isSearching by remember { mutableStateOf(false) }
    var extractedPageDocs by remember(file.absolutePath) { mutableStateOf<List<PdfExtractedPage>>(emptyList()) }
    var isChromeVisible by remember { mutableStateOf(true) }
    val searchFocusRequester = remember { FocusRequester() }

    var pageCount by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var rendererHolder by remember { mutableStateOf<PdfSession?>(null) }
    val pageMetricsMap = remember(file.absolutePath) { mutableStateMapOf<Int, PdfPageMetrics>() }

    val thumbListState = rememberLazyListState()
    val context = androidx.compose.ui.platform.LocalContext.current

    // Keep thumbnail LRU compact while sizing main page cache to device heap ceiling.
    val bitmapCache = remember(file.absolutePath) {
        createPdfBitmapCache(computePdfCacheBudgetBytes(fractionDivisor = 8L, minMb = 12, maxMb = 32))
    }
    val thumbCache = remember(file.absolutePath) {
        createPdfBitmapCache(computePdfCacheBudgetBytes(fractionDivisor = 36L, minMb = 2, maxMb = 5))
    }

    val fileSizeLabel = remember(file.absolutePath) {
        if (file.exists()) formatFileSizeReadable(file.length()) else "—"
    }

    // Release cached bitmaps and close PdfRenderer on shared application IO scope to avoid leaking a CoroutineScope.
    DisposableEffect(file.absolutePath) {
        onDispose {
            val toClose = rendererHolder
            bitmapCache.evictAll()
            thumbCache.evictAll()
            rendererHolder = null
            if (toClose != null) {
                toClose.isClosed = true
                shree.office.ShreeOfficeApplication.appScope.launch {
                    toClose.mutex.withLock {
                        runCatching { toClose.renderer.close() }
                        runCatching { toClose.descriptor.close() }
                    }
                }
            }
        }
    }

    LaunchedEffect(file.absolutePath) {
        errorMessage = null
        pageCount = 0
        val prev = rendererHolder
        rendererHolder = null
        if (prev != null) {
            prev.isClosed = true
            withContext(Dispatchers.IO) {
                prev.mutex.withLock {
                    runCatching { prev.renderer.close() }
                    runCatching { prev.descriptor.close() }
                }
            }
        }

        val bootWidthPx = rememberBootPageWidthPx(context)
        val openResult = withContext(Dispatchers.IO) {
            var openedFd: ParcelFileDescriptor? = null
            try {
                if (!file.exists() || file.length() == 0L) {
                    Result.failure<Pair<PdfSession, Map<Int, PdfPageMetrics>>>(IllegalStateException("PDF file is empty or could not be found."))
                } else {
                    openedFd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(openedFd)
                    val count = renderer.pageCount
                    if (count == 0) {
                        runCatching { renderer.close() }
                        runCatching { openedFd.close() }
                        Result.failure(IllegalStateException("This PDF has no pages."))
                    } else {
                        val session = PdfSession(openedFd, renderer, Mutex())
                        openedFd = null
                        val metrics = mutableMapOf<Int, PdfPageMetrics>()
                        session.mutex.withLock {
                            // Pre-measure first 8 pages and pre-render pages 0-1 before exposing the LazyColumn so zero blank white bounce occurs
                            val measureLimit = minOf(count, 8)
                            for (idx in 0 until measureLimit) {
                                session.renderer.openPage(idx).use { page ->
                                    metrics[idx] = PdfPageMetrics(page.width, page.height)
                                    if (idx <= 1) {
                                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                                        val w = bootWidthPx
                                        val h = (w * aspect).toInt().coerceIn(200, 2800)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        Canvas(bmp).drawColor(AndroidColor.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        bitmapCache.put("${idx}_${w}_0", bmp)
                                    }
                                }
                            }
                        }
                        Result.success(session to metrics)
                    }
                }
            } catch (_: SecurityException) {
                runCatching { openedFd?.close() }
                Result.failure(SecurityException("This PDF is password-protected and cannot be opened here."))
            } catch (ce: CancellationException) {
                runCatching { openedFd?.close() }
                throw ce
            } catch (e: Exception) {
                runCatching { openedFd?.close() }
                Result.failure(IllegalStateException("Unable to open PDF: ${e.message ?: "Unsupported format"}"))
            }
        }

        openResult.fold(
            onSuccess = { (session, metrics) ->
                pageMetricsMap.clear()
                pageMetricsMap.putAll(metrics)
                pageCount = session.renderer.pageCount
                rendererHolder = session
            },
            onFailure = { err ->
                errorMessage = err.message ?: "Unable to open PDF"
            }
        )
    }

    // Thumbnail strip auto-scrolls smoothly whenever active page changes

    LaunchedEffect(currentPageIndex, showThumbnails) {
        if (showThumbnails && pageCount > 0) {
            thumbListState.animateScrollToItem((currentPageIndex - 1).coerceIn(0, pageCount - 1))
        }
    }

    val activeColorFilter = remember(readMode) {
        when (readMode) {
            PdfReadMode.CRISP -> null
            PdfReadMode.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.95f, 0.04f, 0.01f, 0f, 8f,
                        0.02f, 0.90f, 0.02f, 0f, 3f,
                        0.00f, 0.02f, 0.78f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            PdfReadMode.NIGHT -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.88f, 0f, 0f, 0f, 228f,
                        0f, -0.88f, 0f, 0f, 232f,
                        0f, 0f, -0.86f, 0f, 238f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
    }

    val glassEnabled = LocalGlassPopupsEnabled.current
    val overlayAlpha = overlaySurfaceAlpha(LocalOverlayTransparencyPct.current)
    val themedGlassBg = if (glassEnabled) {
        crystal.glassPopoverBg.copy(alpha = overlayAlpha)
    } else {
        crystal.popoverBg
    }
    val themedBorder = if (glassEnabled) crystal.specularRim else androidx.compose.ui.graphics.SolidColor(crystal.hairlineBorder)
    val themeTint = crystal.glowStops.firstOrNull() ?: crystal.accent

    val paperBg by animateColorAsState(
        targetValue = when (readMode) {
            PdfReadMode.CRISP -> Color.White
            PdfReadMode.SEPIA -> Color(0xFFF6EFE0)
            PdfReadMode.NIGHT -> lerp(Color(0xFF141A26), themeTint, 0.16f)
        },
        animationSpec = tween(220),
        label = "pdf_paper_bg"
    )

    val effectiveZoomPct by remember {
        derivedStateOf { (camScale * 100f).roundToInt().coerceIn(100, 500) }
    }
    val isZoomed by remember {
        derivedStateOf { camScale > 1.02f }
    }
    val animatedBottomPadding by animateDpAsState(
        targetValue = when {
            isSearchOpen -> 164.dp
            showThumbnails && pageCount > 1 -> 196.dp
            isChromeVisible -> 96.dp
            else -> 28.dp
        },
        animationSpec = spring(dampingRatio = 0.92f, stiffness = 400f),
        label = "pdf_bottom_pad"
    )

    // English: Strictly clamp camera offsets so zoomed PDF pages stay reachable corner-to-corner and never drift into blank space.
    fun clampCamera(nextScale: Float, nextX: Float, nextY: Float): Triple<Float, Float, Float> {
        val s = nextScale.coerceIn(1f, 5f)
        val vw = camViewWidthPx.coerceAtLeast(1f)
        val vh = camViewHeightPx.coerceAtLeast(1f)
        val scaledW = camBasePageWidthPx * s
        val scaledH = camTotalDocHeightPx * s
        val clampedX = if (scaledW <= vw) {
            (vw - scaledW) / 2f
        } else {
            val minX = vw - scaledW - camSidePadPx
            val maxX = camSidePadPx
            nextX.coerceIn(minX, maxX)
        }
        val clampedY = if (scaledH + camTopPadPx + camBottomPadPx <= vh) {
            (vh - scaledH) / 2f
        } else {
            val minY = vh - scaledH - camBottomPadPx
            val maxY = camTopPadPx
            nextY.coerceIn(minY, maxY)
        }
        return Triple(s, clampedX, clampedY)
    }

    // English: Smoothly animate camera (scale, offsetX, offsetY) together in one atomic frame loop.
    fun animateCameraTo(targetScale: Float, targetX: Float, targetY: Float, durationMs: Int = 260) {
        camAnimJob?.cancel()
        val (cs, cx, cy) = clampCamera(targetScale, targetX, targetY)
        val startS = camScale
        val startX = camOffsetX
        val startY = camOffsetY
        camAnimJob = scope.launch {
            val startNs = withFrameNanos { it }
            val durNs = (durationMs * 1_000_000L).coerceAtLeast(1L)
            while (true) {
                val nowNs = withFrameNanos { it }
                val rawT = ((nowNs - startNs).toFloat() / durNs.toFloat()).coerceIn(0f, 1f)
                val eased = FastOutSlowInEasing.transform(rawT)
                camScale = startS + (cs - startS) * eased
                camOffsetX = startX + (cx - startX) * eased
                camOffsetY = startY + (cy - startY) * eased
                if (rawT >= 1f) break
            }
        }
    }

    // English: Quantize & debounce sharp PDF re-rendering ONLY after pinch settles (zero blank flash, zero CPU thrash).
    LaunchedEffect(camScale, isGestureActive) {
        if (isGestureActive) return@LaunchedEffect
        val targetBucket = when {
            camScale <= 1.18f -> 100
            camScale <= 1.85f -> 175
            camScale <= 2.95f -> 240
            else -> 300
        }
        if (targetBucket == renderZoomBucket) return@LaunchedEffect
        delay(190L)
        renderZoomBucket = targetBucket
    }

    LaunchedEffect(effectiveZoomPct, isGestureActive) {
        if (effectiveZoomPct > 102 && isGestureActive) {
            showZoomBadge = true
        } else if (effectiveZoomPct > 102) {
            showZoomBadge = true
            delay(950L)
            showZoomBadge = false
        } else {
            showZoomBadge = false
        }
    }

    fun jumpToPage(oneBased: Int) {
        if (pageCount <= 0 || camPageTopsPx.isEmpty()) return
        val idx = (oneBased - 1).coerceIn(0, camPageTopsPx.lastIndex)
        val targetY = camTopPadPx - camPageTopsPx[idx] * camScale
        animateCameraTo(camScale, camOffsetX, targetY, durationMs = 280)
    }

    fun resetZoom() {
        val anchorDocY = ((camViewHeightPx * 0.35f) - camOffsetY) / camScale.coerceAtLeast(1f)
        val nextY = (camViewHeightPx * 0.35f) - anchorDocY * 1f
        animateCameraTo(1f, camSidePadPx, nextY, durationMs = 240)
    }

    LaunchedEffect(file.absolutePath, pageCount) {
        if (pageCount > 0) {
            withContext(Dispatchers.IO) {
                extractedPageDocs = PdfTextSearchEngine.extractPages(file, pageCount)
            }
        }
    }

    LaunchedEffect(isSearchOpen) {
        if (isSearchOpen) {
            isChromeVisible = true
            delay(80L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(searchQuery, extractedPageDocs) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            searchMatches = emptyList()
            activeMatchIndex = 0
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(120)
        val hits = withContext(Dispatchers.IO) {
            PdfTextSearchEngine.search(
                query = q,
                pages = extractedPageDocs,
                pageCount = pageCount
            )
        }
        searchMatches = hits
        activeMatchIndex = 0
        isSearching = false
        if (hits.isNotEmpty()) {
            jumpToPage(hits[0].pageIndex + 1)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .crystalBackground()
    ) {
        SrinivasSignatureWatermark(alpha = if (crystal.isDark) 0.10f else 0.085f)
        val hPad = (maxWidth * 0.03f).coerceIn(10.dp, 24.dp)
        val contentWidthDp = (maxWidth - hPad * 2).coerceAtLeast(240.dp)
        val viewportWidthPx = with(density) { contentWidthDp.toPx() }.toInt().coerceAtLeast(360)

        val activeSession = rendererHolder
        when {
            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(hPad),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .widthIn(max = 420.dp)
                            .crystalSurface(
                                shape = RoundedCornerShape(24.dp),
                                elevated = true,
                                accentTint = OfficeTokens.DangerRed
                            )
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(OfficeTokens.DangerRed.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = OfficeTokens.DangerRed,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Text(
                            text = "Couldn't Open PDF",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            color = colors.onSurface
                        )
                        Text(
                            text = errorMessage.orEmpty(),
                            fontSize = 13.sp,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            activeSession != null && pageCount > 0 -> {
                val viewW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val viewH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val sidePadPx = with(density) { hPad.toPx() }
                val topPadPx = with(density) { 12.dp.toPx() }
                val botPadPx = with(density) { animatedBottomPadding.toPx() }
                val pageGapPx = with(density) { 16.dp.toPx() }
                val footerGapPx = with(density) { if (pageCount > 1) 20.dp.toPx() else 0f }
                val basePageWPx = (viewW - sidePadPx * 2f).coerceAtLeast(200f)
                val isQuarterTurn = (rotationDegrees % 180) != 0

                // Compute deterministic cumulative page positions in document-space pixels
                val pageMetricsSnapshot = pageMetricsMap.toMap()
                val pageTopsAndHeights = remember(pageCount, basePageWPx, pageGapPx, footerGapPx, isQuarterTurn, pageMetricsSnapshot) {
                    val tops = FloatArray(pageCount)
                    val heights = FloatArray(pageCount)
                    var y = 0f
                    for (i in 0 until pageCount) {
                        val m = pageMetricsSnapshot[i] ?: pageMetricsSnapshot[0]
                        val rawAspect = if (m != null && m.widthPt > 0 && m.heightPt > 0) {
                            (m.heightPt.toFloat() / m.widthPt.toFloat()).coerceIn(0.45f, 2.2f)
                        } else 1.414f
                        val aspect = if (isQuarterTurn) (1f / rawAspect) else rawAspect
                        val h = basePageWPx * aspect
                        tops[i] = y
                        heights[i] = h
                        y += h + footerGapPx + if (i < pageCount - 1) pageGapPx else 0f
                    }
                    Triple(tops, heights, y.coerceAtLeast(1f))
                }
                val pageTops = pageTopsAndHeights.first
                val pageHeights = pageTopsAndHeights.second
                val totalDocH = pageTopsAndHeights.third

                // Sync camera geometry metrics safely (initialize clean margins before first frame)
                if (camViewWidthPx == 0f) {
                    camOffsetX = sidePadPx
                    camOffsetY = topPadPx
                }
                camViewWidthPx = viewW
                camViewHeightPx = viewH
                camBasePageWidthPx = basePageWPx
                camTotalDocHeightPx = totalDocH
                camPageTopsPx = pageTops
                camSidePadPx = sidePadPx
                camTopPadPx = topPadPx
                camBottomPadPx = botPadPx

                LaunchedEffect(viewW, viewH, basePageWPx, totalDocH, rotationDegrees) {
                    val (cs, cx, cy) = clampCamera(camScale, camOffsetX, camOffsetY)
                    camScale = cs
                    camOffsetX = cx
                    camOffsetY = cy
                }

                // Keep currentPageIndex synced smoothly from visible viewport center
                LaunchedEffect(camOffsetY, camScale, pageTops, pageHeights) {
                    if (pageTops.isEmpty()) return@LaunchedEffect
                    val centerDocY = (viewH * 0.4f - camOffsetY) / camScale.coerceAtLeast(1f)
                    var found = 0
                    for (i in pageTops.indices) {
                        if (centerDocY >= pageTops[i] - pageGapPx * 0.5f) found = i else break
                    }
                    val oneBased = (found + 1).coerceIn(1, pageCount)
                    if (oneBased != currentPageIndex) currentPageIndex = oneBased
                }

                // Match pre-rendered bootWidthPx at 100% zoom for instant frame-1 LRU cache hit
                val targetPageWidthPx = if (renderZoomBucket <= 105) {
                    rememberBootPageWidthPx(context)
                } else {
                    (basePageWPx * (renderZoomBucket / 100f)).roundToInt().coerceIn(720, 2400)
                }

                // Compute visible virtualized page indices (with generous overscan so pages never pop in mid-fling)
                val visibleRange = remember(pageTops, pageHeights, camOffsetY, camScale, viewH) {
                    if (pageTops.isEmpty()) 0..-1
                    else {
                        val overscanDoc = (viewH * 0.55f) / camScale.coerceAtLeast(1f)
                        val docTopVis = (-camOffsetY) / camScale.coerceAtLeast(1f) - overscanDoc
                        val docBotVis = (viewH - camOffsetY) / camScale.coerceAtLeast(1f) + overscanDoc
                        var s = 0
                        while (s < pageTops.lastIndex && (pageTops[s] + pageHeights[s]) < docTopVis) s++
                        var e = s
                        while (e < pageTops.lastIndex && pageTops[e] <= docBotVis) e++
                        s..e
                    }
                }

                // English: Single unified GPU camera surface — handles pinch zoom, 360° 2D pan, momentum fling, tap & focal double-tap with zero fighting detectors.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    if (showActionsMenu) {
                                        showActionsMenu = false
                                    } else {
                                        isChromeVisible = !isChromeVisible
                                    }
                                },
                                onDoubleTap = { tapOffset ->
                                    if (camScale > 1.08f) {
                                        val docY = (tapOffset.y - camOffsetY) / camScale
                                        val targetY = tapOffset.y - docY
                                        animateCameraTo(1f, camSidePadPx, targetY, durationMs = 260)
                                    } else {
                                        val targetScale = 2.5f
                                        val docX = (tapOffset.x - camOffsetX) / camScale
                                        val docY = (tapOffset.y - camOffsetY) / camScale
                                        val targetX = tapOffset.x - docX * targetScale
                                        val targetY = tapOffset.y - docY * targetScale
                                        animateCameraTo(targetScale, targetX, targetY, durationMs = 260)
                                    }
                                }
                            )
                        }
                        .pointerInput(pageCount, rotationDegrees) {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                camAnimJob?.cancel()
                                var didTransform = false
                                var didPan = false
                                var totalMove = 0f
                                var lastSinglePos = firstDown.position
                                var chromeStartOffsetY = camOffsetY
                                val velocityTracker = VelocityTracker()
                                velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

                                try {
                                    do {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.size >= 2) {
                                            didTransform = true
                                            isGestureActive = true
                                            val zoomFactor = event.calculateZoom()
                                            val pan = event.calculatePan()
                                            val centroid = event.calculateCentroid(useCurrent = true)
                                            val oldS = camScale
                                            val docX = (centroid.x - camOffsetX) / oldS
                                            val docY = (centroid.y - camOffsetY) / oldS
                                            val nextS = (oldS * zoomFactor).coerceIn(1f, 5f)
                                            val rawX = centroid.x - docX * nextS + pan.x
                                            val rawY = centroid.y - docY * nextS + pan.y
                                            val (cs, cx, cy) = clampCamera(nextS, rawX, rawY)
                                            camScale = cs
                                            camOffsetX = cx
                                            camOffsetY = cy
                                            event.changes.forEach { it.consume() }
                                        } else if (pressed.size == 1 && !didTransform) {
                                            val ch = pressed[0]
                                            val delta = ch.position - lastSinglePos
                                            lastSinglePos = ch.position
                                            totalMove += delta.getDistance()
                                            velocityTracker.addPosition(ch.uptimeMillis, ch.position)
                                            if (totalMove > touchSlop) {
                                                didPan = true
                                                isGestureActive = true
                                            }
                                            if (didPan) {
                                                val (cs, cx, cy) = clampCamera(camScale, camOffsetX + delta.x, camOffsetY + delta.y)
                                                camScale = cs
                                                camOffsetX = cx
                                                camOffsetY = cy
                                                // Auto-hide bottom pill smoothly when scrolling down at 100% zoom
                                                if (cs <= 1.05f && !isSearchOpen && !showActionsMenu && !showThumbnails) {
                                                    val scrollDelta = cy - chromeStartOffsetY
                                                    if (cy >= topPadPx - 12f) {
                                                        isChromeVisible = true
                                                    } else if (scrollDelta < -48f) {
                                                        isChromeVisible = false
                                                        chromeStartOffsetY = cy
                                                    } else if (scrollDelta > 36f) {
                                                        isChromeVisible = true
                                                        chromeStartOffsetY = cy
                                                    }
                                                }
                                                ch.consume()
                                            }
                                        } else if (pressed.size == 1 && didTransform) {
                                            // English: Keep single remaining finger anchored smoothly after lifting one finger from a pinch.
                                            val ch = pressed[0]
                                            lastSinglePos = ch.position
                                            velocityTracker.resetTracking()
                                            velocityTracker.addPosition(ch.uptimeMillis, ch.position)
                                            didTransform = false
                                        }
                                    } while (event.changes.any { it.pressed })
                                } finally {
                                    isGestureActive = false
                                }

                                if (didPan && !didTransform) {
                                    val vel = velocityTracker.calculateVelocity()
                                    if (abs(vel.x) > 100f || abs(vel.y) > 100f) {
                                        camAnimJob = scope.launch {
                                            var vx = vel.x.coerceIn(-5200f, 5200f)
                                            var vy = vel.y.coerceIn(-5200f, 5200f)
                                            var lastNs = 0L
                                            while (abs(vx) > 20f || abs(vy) > 20f) {
                                                val dt = withFrameNanos { ns ->
                                                    val d = if (lastNs == 0L) 0.016f else ((ns - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.032f)
                                                    lastNs = ns
                                                    d
                                                }
                                                val prevX = camOffsetX
                                                val prevY = camOffsetY
                                                val (_, cx, cy) = clampCamera(camScale, prevX + vx * dt, prevY + vy * dt)
                                                camOffsetX = cx
                                                camOffsetY = cy
                                                if (abs(cx - prevX) < 0.1f && abs(vx * dt) > 1f) vx = 0f
                                                if (abs(cy - prevY) < 0.1f && abs(vy * dt) > 1f) vy = 0f
                                                val friction = 0.91f
                                                vx *= friction
                                                vy *= friction
                                            }
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    val activeHit = searchMatches.getOrNull(activeMatchIndex)
                    for (pageIndex in visibleRange) {
                        key(pageIndex) {
                            val matchOnPage = searchMatches.filter { it.pageIndex == pageIndex }
                            val pageTopDocPx = pageTops[pageIndex]
                            Box(
                                modifier = Modifier
                                    .layout { measurable, constraints ->
                                        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                                        layout(p.width, p.height) { p.place(0, 0) }
                                    }
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        translationX = camOffsetX
                                        translationY = camOffsetY + pageTopDocPx * camScale
                                        scaleX = camScale
                                        scaleY = camScale
                                    }
                            ) {
                                PdfPageCard(
                                    session = activeSession,
                                    pageIndex = pageIndex,
                                    totalPages = pageCount,
                                    targetWidthPx = targetPageWidthPx,
                                    rotationDegrees = rotationDegrees,
                                    cache = bitmapCache,
                                    colorFilter = activeColorFilter,
                                    paperBg = paperBg,
                                    pageWidthDp = contentWidthDp,
                                    isDark = crystal.isDark,
                                    knownMetrics = pageMetricsMap[pageIndex] ?: pageMetricsMap[0],
                                    pageHits = matchOnPage,
                                    activeHit = activeHit,
                                    onMetricsMeasured = { m ->
                                        if (pageMetricsMap[pageIndex] == null) {
                                            pageMetricsMap[pageIndex] = m
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Sleek translucent zoom-level indicator pill shown while pinching/zooming
                    AnimatedVisibility(
                        visible = showZoomBadge && isZoomed,
                        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.9f),
                        exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp)
                            .zIndex(25f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = themedGlassBg,
                            shadowElevation = 8.dp,
                            border = BorderStroke(0.8.dp, themedBorder)
                        ) {
                            Text(
                                text = "$effectiveZoomPct%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFamily,
                                color = colors.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Scrim for dismissing the thumb-zone menu cleanly
                AnimatedVisibility(
                    visible = showActionsMenu,
                    enter = fadeIn(tween(140)),
                    exit = fadeOut(tween(110))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(crystal.scrimColor(if (crystal.isDark) 0.34f else 0.16f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { showActionsMenu = false }
                            )
                    )
                }

                // Unified Thumb-Zone Bottom Dock (auto-hides on scroll down, reveals on tap / scroll up / top):
                // houses optional search bar, thumbnail strip, roll-up actions menu, and single cohesive bottom pill ribbon
                AnimatedVisibility(
                    visible = isChromeVisible || isSearchOpen || showActionsMenu || showThumbnails,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(190)),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(150)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .zIndex(20f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Collapsible compact page thumbnail strip hovering directly above the capsule
                        AnimatedVisibility(
                            visible = showThumbnails && pageCount > 1 && !showActionsMenu,
                            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 460f)) + fadeIn(),
                            exit = shrinkVertically(tween(150)) + fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = themedGlassBg,
                                shadowElevation = 12.dp,
                                border = BorderStroke(0.85.dp, themedBorder),
                                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LazyRow(
                                        state = thumbListState,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(count = pageCount, key = { "thumb_$it" }) { idx ->
                                            PdfThumbnailTile(
                                                session = activeSession,
                                                pageIndex = idx,
                                                selected = (idx + 1) == currentPageIndex,
                                                cache = thumbCache,
                                                colorFilter = activeColorFilter,
                                                paperBg = paperBg,
                                                onClick = { jumpToPage(idx + 1) }
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showThumbnails = false },
                                        modifier = Modifier.padding(end = 2.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Hide thumbnails",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Clean Material 3 floating roll-up actions menu for secondary tools
                        AnimatedVisibility(
                            visible = showActionsMenu,
                            enter = MotionTokens.rollupEnter(pivotY = 1f, pivotX = 0.85f),
                            exit = MotionTokens.rollupExit(pivotY = 1f, pivotX = 0.85f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = themedGlassBg,
                                shadowElevation = 18.dp,
                                border = BorderStroke(0.9.dp, themedBorder),
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .widthIn(min = 220.dp, max = 290.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                                        .padding(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    PdfMenuRow(
                                        icon = Icons.AutoMirrored.Filled.MenuBook,
                                        label = "Go to Page",
                                        tint = colors.onSurface,
                                        tag = "pdf_menu_jump_btn"
                                    ) {
                                        showActionsMenu = false
                                        showJumpDialog = true
                                    }
                                    if (pageCount > 1) {
                                        PdfMenuRow(
                                            icon = Icons.Default.ViewCarousel,
                                            label = if (showThumbnails) "Hide Pages" else "Pages",
                                            tint = if (showThumbnails) OfficeTokens.DangerRed else colors.onSurface,
                                            tag = "pdf_menu_pages_btn"
                                        ) {
                                            showActionsMenu = false
                                            showThumbnails = !showThumbnails
                                        }
                                    }
                                    if (onPrintClick != null || onSharePdf != null || onSavePdfCopy != null) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                            thickness = 0.55.dp,
                                            color = crystal.hairlineBorder
                                        )
                                    }
                                    if (onPrintClick != null) {
                                        PdfMenuRow(
                                            icon = Icons.Default.Print,
                                            label = "Print",
                                            tint = colors.onSurface,
                                            tag = "pdf_menu_print_btn"
                                        ) {
                                            showActionsMenu = false
                                            onPrintClick()
                                        }
                                    }
                                    if (onSharePdf != null) {
                                        PdfMenuRow(
                                            icon = Icons.Default.Share,
                                            label = "Share PDF",
                                            tint = OfficeTokens.DangerRed,
                                            tag = "pdf_menu_share_btn"
                                        ) {
                                            showActionsMenu = false
                                            onSharePdf()
                                        }
                                    }
                                    if (onSavePdfCopy != null) {
                                        PdfMenuRow(
                                            icon = Icons.Default.Download,
                                            label = "Save a Copy",
                                            tint = colors.onSurface,
                                            tag = "pdf_menu_save_copy_btn"
                                        ) {
                                            showActionsMenu = false
                                            onSavePdfCopy()
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                        thickness = 0.55.dp,
                                        color = crystal.hairlineBorder
                                    )
                                    PdfMenuRow(
                                        icon = Icons.Default.Info,
                                        label = "Document Info",
                                        tint = colors.onSurfaceVariant,
                                        tag = "pdf_menu_info_btn"
                                    ) {
                                        showActionsMenu = false
                                        showInfoDialog = true
                                    }
                                }
                            }
                        }

                        // Thumb-Zone Live Search Bar directly above the bottom capsule
                        AnimatedVisibility(
                            visible = isSearchOpen,
                            enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = 460f)) + fadeIn(tween(150)),
                            exit = shrinkVertically(tween(140)) + fadeOut(tween(110))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = themedGlassBg,
                                shadowElevation = 14.dp,
                                border = BorderStroke(1.dp, themedBorder),
                                modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = crystal.accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(fontSize = 14.sp, color = colors.onSurface, fontWeight = FontWeight.Medium),
                                        cursorBrush = SolidColor(crystal.accent),
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(searchFocusRequester)
                                            .testTag("pdf_search_input"),
                                        decorationBox = { innerTextField ->
                                            if (searchQuery.isEmpty()) {
                                                Text(
                                                    "Find in document…",
                                                    fontSize = 13.5.sp,
                                                    color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                                                )
                                            }
                                            innerTextField()
                                        }
                                    )
                                    if (searchQuery.isNotEmpty()) {
                                        if (isSearching) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp), color = crystal.accent)
                                        } else if (searchMatches.isNotEmpty()) {
                                            Text(
                                                text = "${activeMatchIndex + 1}/${searchMatches.size}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = JetBrainsMonoFamily,
                                                color = crystal.accent
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (searchMatches.isNotEmpty()) {
                                                        activeMatchIndex = if (activeMatchIndex > 0) activeMatchIndex - 1 else searchMatches.size - 1
                                                        jumpToPage(searchMatches[activeMatchIndex].pageIndex + 1)
                                                    }
                                                },
                                                modifier = Modifier.testTag("pdf_search_prev_btn")
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match", tint = colors.onSurface)
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (searchMatches.isNotEmpty()) {
                                                        activeMatchIndex = (activeMatchIndex + 1) % searchMatches.size
                                                        jumpToPage(searchMatches[activeMatchIndex].pageIndex + 1)
                                                    }
                                                },
                                                modifier = Modifier.testTag("pdf_search_next_btn")
                                            ) {
                                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match", tint = colors.onSurface)
                                            }
                                        } else {
                                            Text("0/0", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            isSearchOpen = false
                                            searchQuery = ""
                                            searchMatches = emptyList()
                                        },
                                        modifier = Modifier.testTag("pdf_search_close_btn")
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Close search", tint = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        // Single Cohesive Bottom Thumb-Zone Pill Ribbon (Search, Page Jump, conditional 100%, Mode, Rotate, Overflow)
                        Surface(
                            shape = CircleShape,
                            color = themedGlassBg,
                            shadowElevation = if (crystal.isDark) 14.dp else 10.dp,
                            border = BorderStroke(0.85.dp, themedBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Thumb-zone Live Search toggle
                                IconButton(
                                    onClick = {
                                        showActionsMenu = false
                                        isSearchOpen = !isSearchOpen
                                        if (!isSearchOpen) {
                                            searchQuery = ""
                                            searchMatches = emptyList()
                                        }
                                    },
                                    modifier = Modifier.springPressScale().testTag("pdf_search_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search document",
                                        tint = if (isSearchOpen) crystal.accent else colors.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Interactive PDF badge + Page Counter pill (tap to jump)
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .springPressScale(pressedScale = 0.94f)
                                        .clip(CircleShape)
                                        .clickable {
                                            showActionsMenu = false
                                            if (pageCount > 1) showJumpDialog = true
                                            else showInfoDialog = true
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                        .testTag("pdf_page_counter_btn"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(19.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(OfficeTokens.DangerRed.copy(alpha = if (crystal.isDark) 0.22f else 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.PictureAsPdf,
                                            contentDescription = "PDF",
                                            tint = OfficeTokens.DangerRed,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                    Text(
                                        text = "$currentPageIndex / $pageCount",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = colors.onSurface
                                    )
                                }

                                // Conditional 100% Reset pill — smoothly expands capsule ONLY when zoomed away from 100%
                                AnimatedVisibility(
                                    visible = isZoomed,
                                    enter = expandHorizontally(
                                        animationSpec = MotionTokens.DockSizeSpring,
                                        expandFrom = Alignment.CenterHorizontally
                                    ) + fadeIn(tween(180, easing = MotionTokens.FluidDecelEasing)) + scaleIn(
                                        animationSpec = MotionTokens.FloatingPillSpring,
                                        initialScale = 0.88f
                                    ),
                                    exit = shrinkHorizontally(
                                        animationSpec = tween(150, easing = MotionTokens.FluidExitEasing),
                                        shrinkTowards = Alignment.CenterHorizontally
                                    ) + fadeOut(tween(110, easing = MotionTokens.FluidExitEasing)) + scaleOut(
                                        animationSpec = tween(140, easing = MotionTokens.FluidExitEasing),
                                        targetScale = 0.88f
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .springPressScale(pressedScale = 0.92f)
                                            .clip(CircleShape)
                                            .background(OfficeTokens.DangerRed.copy(alpha = if (crystal.isDark) 0.20f else 0.12f))
                                            .clickable { resetZoom() }
                                            .padding(horizontal = 9.dp, vertical = 7.dp)
                                            .testTag("pdf_reset_100_btn"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Reset zoom to 100%",
                                            tint = OfficeTokens.DangerRed,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$effectiveZoomPct%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = JetBrainsMonoFamily,
                                            color = OfficeTokens.DangerRed
                                        )
                                    }
                                }

                                // Reading mode cycle icon (Crisp / Warm / Night)
                                val modeTint by animateColorAsState(
                                    targetValue = when (readMode) {
                                        PdfReadMode.SEPIA -> Color(0xFFD97706)
                                        PdfReadMode.NIGHT -> colors.primary
                                        PdfReadMode.CRISP -> colors.onSurfaceVariant
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "pdf_mode_tint"
                                )
                                IconButton(
                                    onClick = {
                                        val prev = readMode
                                        val next = PdfReadMode.entries[(prev.ordinal + 1) % PdfReadMode.entries.size]
                                        readMode = next
                                        if (next == PdfReadMode.NIGHT || prev == PdfReadMode.NIGHT) {
                                            onNightInvertToggle?.invoke()
                                        }
                                    },
                                    modifier = Modifier.springPressScale().testTag("pdf_read_mode_btn")
                                ) {
                                    Icon(
                                        imageVector = readMode.icon,
                                        contentDescription = "Reading mode: ${readMode.label}",
                                        tint = modeTint,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Quick Rotate 90° toggle inline
                                IconButton(
                                    onClick = { rotationDegrees = (rotationDegrees + 90) % 360 },
                                    modifier = Modifier.springPressScale().testTag("pdf_rotate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                        contentDescription = "Rotate 90°",
                                        tint = if (rotationDegrees != 0) crystal.accent else colors.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }

                                // Compact overflow menu button (`⋮`) for Pages, Print, Share, Save Copy, Info
                                IconButton(
                                    onClick = { showActionsMenu = !showActionsMenu },
                                    modifier = Modifier.springPressScale().testTag("pdf_actions_menu_btn")
                                ) {
                                    Icon(
                                        imageVector = if (showActionsMenu) Icons.Default.Close else Icons.Default.MoreVert,
                                        contentDescription = if (showActionsMenu) "Close menu" else "PDF options",
                                        tint = if (showActionsMenu) OfficeTokens.DangerRed else colors.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = OfficeTokens.DangerRed, strokeWidth = 2.5.dp)
                        Text("Opening PDF…", fontSize = 12.5.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }

    // Theme-based Frosted Crystal Jump to Page dialog
    if (showJumpDialog && pageCount > 0) {
        var sliderVal by remember(showJumpDialog) { mutableFloatStateOf(currentPageIndex.toFloat()) }
        Dialog(onDismissRequest = { showJumpDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = themedGlassBg,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, themedBorder),
                modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp)
            ) {
                Column(
                    modifier = Modifier
                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(crystal.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                tint = crystal.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Go to Page",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Page ${sliderVal.roundToInt()} of $pageCount",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = JetBrainsMonoFamily,
                                color = crystal.accent
                            )
                        }
                    }
                    if (pageCount > 1) {
                        Slider(
                            value = sliderVal.coerceIn(1f, pageCount.toFloat()),
                            onValueChange = { sliderVal = it },
                            valueRange = 1f..pageCount.toFloat(),
                            steps = (pageCount - 2).coerceAtLeast(0),
                            colors = SliderDefaults.colors(
                                thumbColor = crystal.accent,
                                activeTrackColor = crystal.accent
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showJumpDialog = false },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Cancel", color = colors.onSurfaceVariant, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                jumpToPage(sliderVal.roundToInt())
                                showJumpDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = crystal.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Go", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Theme-based Frosted Crystal Document Info dialog
    if (showInfoDialog) {
        val firstPage = pageMetricsMap[0]
        val dimText = if (firstPage != null) {
            val wMm = (firstPage.widthPt * 25.4 / 72.0).roundToInt()
            val hMm = (firstPage.heightPt * 25.4 / 72.0).roundToInt()
            "${firstPage.widthPt} × ${firstPage.heightPt} pt ($wMm × $hMm mm)"
        } else "Standard PDF"
        Dialog(onDismissRequest = { showInfoDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = themedGlassBg,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, themedBorder),
                modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp)
            ) {
                Column(
                    modifier = Modifier
                        .then(if (glassEnabled) Modifier.background(crystal.cardGradient) else Modifier)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(crystal.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = crystal.accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PdfInfoRow("Format", "PDF Document (.pdf)")
                        PdfInfoRow("Pages", pageCount.toString())
                        PdfInfoRow("File Size", fileSizeLabel)
                        PdfInfoRow("Page Size", dimText)
                        PdfInfoRow("Reading Mode", readMode.label)
                        PdfInfoRow("Zoom", "$effectiveZoomPct%")
                        PdfInfoRow("Rotation", "$rotationDegrees°")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = { showInfoDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = crystal.accent, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .springPressScale(pressedScale = 0.97f)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = tint
        )
    }
}

@Composable
private fun PdfInfoRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.5.sp, color = colors.onSurfaceVariant)
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// Standalone full-screen PDF Viewer with sleek minimal top bar & compact bottom thumb-zone capsule
@Composable
fun PdfViewerScreen(
    tab: OpenTab,
    onGoHome: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdfCopy: () -> Unit,
    onPrintClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val file = remember(tab.fileEntry.path) { File(tab.fileEntry.path) }
    val sizeText = remember(tab.fileEntry.sizeBytes) { formatFileSizeReadable(tab.fileEntry.sizeBytes) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .crystalBackground()
    ) {
        Surface(
            color = crystal.dockBg,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onGoHome, modifier = Modifier.testTag("pdf_back_home_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = colors.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(OfficeTokens.DangerRed.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = OfficeTokens.DangerRed,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tab.fileEntry.title,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "PDF • $sizeText",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                HorizontalDivider(thickness = 0.55.dp, color = crystal.hairlineBorder)
            }
        }

        PdfViewerArea(
            file = file,
            title = tab.fileEntry.title,
            modifier = Modifier.weight(1f),
            onPrintClick = onPrintClick,
            onSavePdfCopy = onSavePdfCopy,
            onSharePdf = onSharePdf
        )
    }
}

// Sleek view-only PDF Quick Preview Modal Dialog with compact bottom thumb-zone capsule
@Composable
fun PdfQuickPreviewDialog(
    file: File,
    title: String,
    onDismiss: () -> Unit,
    onPrint: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val crystal = LocalCrystalTheme.current
    val sizeLabel = remember(file.absolutePath) {
        if (file.exists()) formatFileSizeReadable(file.length()) else ""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(crystal.scrimColor(if (crystal.isDark) 0.62f else 0.34f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = crystal.glassPopoverBg,
                tonalElevation = 0.dp,
                shadowElevation = 20.dp,
                border = BorderStroke(0.9.dp, crystal.specularRim),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.95f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(crystal.cardGradient)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(OfficeTokens.DangerRed.copy(alpha = 0.14f)),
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
                                text = if (sizeLabel.isNotEmpty()) "Quick Preview • $sizeLabel" else "Quick Preview",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = OfficeTokens.DangerRed
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.springPressScale().testTag("pdf_preview_close_btn")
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
}

@Composable
private fun PdfThumbnailTile(
    session: PdfSession,
    pageIndex: Int,
    selected: Boolean,
    cache: LruCache<String, Bitmap>,
    colorFilter: ColorFilter?,
    paperBg: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val key = "thumb_$pageIndex"
    var bmp by remember(key) { mutableStateOf(cache.get(key)) }

    LaunchedEffect(key, session) {
        if (bmp != null || session.isClosed) return@LaunchedEffect
        val rendered = withContext(Dispatchers.IO) {
            cache.get(key) ?: session.mutex.withLock {
                if (session.isClosed) return@withLock null
                try {
                    session.renderer.openPage(pageIndex).use { page ->
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        // PdfRenderer requires ARGB_8888; use lean 96px width (~52 KB per tile) to minimize thumbnail RAM.
                        val w = 96
                        val h = (w * aspect).toInt().coerceIn(64, 154)
                        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(out).drawColor(AndroidColor.WHITE)
                        page.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (!session.isClosed) cache.put(key, out)
                        out
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }
        }
        if (!session.isClosed) bmp = rendered
    }

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .springPressScale(pressedScale = 0.94f)
            .clickable(onClick = onClick)
            .testTag("pdf_thumb_${pageIndex + 1}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(62.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(paperBg)
                .border(
                    width = if (selected) 2.dp else 0.7.dp,
                    color = if (selected) OfficeTokens.DangerRed else colors.outline.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(7.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val activeBmp = bmp
            if (activeBmp != null) {
                Image(
                    bitmap = activeBmp.asImageBitmap(),
                    contentDescription = "Thumbnail page ${pageIndex + 1}",
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 1.8.dp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
        Text(
            text = "${pageIndex + 1}",
            fontSize = 9.5.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            fontFamily = JetBrainsMonoFamily,
            color = if (selected) OfficeTokens.DangerRed else colors.onSurfaceVariant
        )
    }
}

// Computes deterministic initial page render width matching 100% zoom so pre-rendered page 0 hits LRU immediately
private fun rememberBootPageWidthPx(context: android.content.Context): Int {
    val metrics = context.resources.displayMetrics
    val padPx = (metrics.density * 24f).toInt()
    return (metrics.widthPixels - padPx).coerceIn(480, 1360)
}

@Composable
private fun PdfPageCard(
    session: PdfSession,
    pageIndex: Int,
    totalPages: Int,
    targetWidthPx: Int,
    rotationDegrees: Int,
    cache: LruCache<String, Bitmap>,
    colorFilter: ColorFilter?,
    paperBg: Color,
    pageWidthDp: Dp,
    isDark: Boolean,
    knownMetrics: PdfPageMetrics?,
    pageHits: List<PdfSearchHit>,
    activeHit: PdfSearchHit?,
    onMetricsMeasured: (PdfPageMetrics) -> Unit
) {
    val cacheKey = "${pageIndex}_${targetWidthPx}_${rotationDegrees}"
    // English: Key bitmap state by pageIndex + rotationDegrees so zoom upgrades keep the previous image on screen with zero spinner flash.
    var bitmap by remember(pageIndex, rotationDegrees) { mutableStateOf(cache.get(cacheKey)) }
    val colors = MaterialTheme.colorScheme
    val bitmapAlpha by animateFloatAsState(
        targetValue = if (bitmap != null) 1f else 0f,
        animationSpec = tween(160),
        label = "pdf_page_reveal"
    )
    val crystal = LocalCrystalTheme.current
    val placeholderBg = remember(isDark, crystal.accent, crystal.glowStops) {
        val tint = crystal.glowStops.firstOrNull() ?: crystal.accent
        if (isDark) lerp(Color(0xFF182234), tint, 0.18f) else lerp(Color(0xFFE9EFF6), tint, 0.08f)
    }

    LaunchedEffect(cacheKey, session) {
        if (session.isClosed) return@LaunchedEffect
        val cached = cache.get(cacheKey)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        var measured: PdfPageMetrics? = null
        val rendered = withContext(Dispatchers.IO) {
            cache.get(cacheKey) ?: session.mutex.withLock {
                if (session.isClosed) return@withLock null
                try {
                    session.renderer.openPage(pageIndex).use { page ->
                        measured = PdfPageMetrics(page.width, page.height)
                        val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = targetWidthPx
                        val h = (w * aspect).toInt().coerceIn(200, 3000)
                        val rawBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        Canvas(rawBmp).drawColor(AndroidColor.WHITE)
                        page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        // English: Rotate the rendered bitmap directly so landscape-rotated pages size cleanly without overlapping neighbors.
                        val finalBmp = if (rotationDegrees % 360 != 0) {
                            val matrix = AndroidMatrix().apply { postRotate(rotationDegrees.toFloat()) }
                            val rotated = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
                            if (rotated !== rawBmp) rawBmp.recycle()
                            rotated
                        } else {
                            rawBmp
                        }
                        if (!session.isClosed) cache.put(cacheKey, finalBmp)
                        finalBmp
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            }
        }
        measured?.let(onMetricsMeasured)
        if (!session.isClosed && rendered != null) {
            bitmap = rendered
        }
    }

    val isQuarterTurn = (rotationDegrees % 180) != 0
    val aspectRatio = remember(knownMetrics, isQuarterTurn) {
        val base = if (knownMetrics != null && knownMetrics.heightPt > 0) {
            (knownMetrics.widthPt.toFloat() / knownMetrics.heightPt.toFloat()).coerceIn(0.45f, 2.2f)
        } else 0.707f
        if (isQuarterTurn) 1f / base else base
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(pageWidthDp)
                .gpu120HzScrollLayer()
                .shadow(
                    elevation = if (isDark) 12.dp else 6.dp,
                    shape = RoundedCornerShape(10.dp),
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.14f)
                )
                .clip(RoundedCornerShape(10.dp))
                .background(if (bitmap != null) paperBg else placeholderBg),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF Page ${pageIndex + 1}",
                        contentScale = ContentScale.FillWidth,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = bitmapAlpha }
                    )
                    if (pageHits.isNotEmpty()) {
                        BoxWithConstraints(modifier = Modifier.matchParentSize()) {
                            val pageW = maxWidth
                            val pageH = maxHeight
                            pageHits.forEach { hit ->
                                val isActive = activeHit != null && activeHit == hit
                                val hlColor = if (isActive) crystal.accent else Color(0xFFFACC15)
                                val safePageW = pageW.coerceAtLeast(1.dp)
                                val safePageH = pageH.coerceAtLeast(1.dp)
                                val maxHitW = (safePageW * 0.94f).coerceAtLeast(1.dp)
                                val minHitW = minOf(22.dp, maxHitW)
                                val boxW = (safePageW * hit.normW).coerceIn(minHitW, maxHitW)
                                val maxHitH = (safePageH * 0.12f).coerceAtLeast(1.dp)
                                val minHitH = minOf(13.dp, maxHitH)
                                val boxH = (safePageH * hit.normH).coerceIn(minHitH, maxHitH)
                                val boxX = (safePageW * hit.normX.coerceIn(0.01f, 0.96f))
                                    .coerceAtMost((safePageW - boxW).coerceAtLeast(0.dp))
                                val boxY = (safePageH * hit.normY.coerceIn(0.01f, 0.96f))
                                    .coerceAtMost((safePageH - boxH).coerceAtLeast(0.dp))
                                Box(
                                    modifier = Modifier
                                        .offset(x = boxX, y = boxY)
                                        .width(boxW)
                                        .height(boxH)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(hlColor.copy(alpha = if (isActive) 0.36f else 0.30f))
                                        .border(
                                            width = if (isActive) 1.8.dp else 1.dp,
                                            color = hlColor.copy(alpha = if (isActive) 0.95f else 0.72f),
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = OfficeTokens.DangerRed.copy(alpha = 0.65f)
                    )
                }
            }
        }
        if (totalPages > 1) {
            Text(
                text = "${pageIndex + 1} / $totalPages",
                fontSize = 10.sp,
                fontFamily = JetBrainsMonoFamily,
                color = colors.onSurfaceVariant.copy(alpha = 0.58f)
            )
        }
    }
}

internal data class PdfTextSpan(
    val text: String,
    val normX: Float,
    val normY: Float,
    val normW: Float,
    val normH: Float
)

internal data class PdfExtractedPage(
    val pageIndex: Int,
    val spans: List<PdfTextSpan>,
    val fullText: String
)

internal data class PdfSearchHit(
    val pageIndex: Int,
    val snippet: String,
    val normX: Float = 0.08f,
    val normY: Float = 0.14f,
    val normW: Float = 0.44f,
    val normH: Float = 0.035f
)

internal object PdfTextSearchEngine {
    private data class MediaBox(val left: Float, val bottom: Float, val width: Float, val height: Float)
    private data class PdfObj(val id: Int, val body: String, val streamBytes: ByteArray?, val isFlate: Boolean)

    // Maximum PDF size loaded into RAM for pure-Kotlin text indexing to prevent OOM crashes on huge scans.
    private const val MAX_INDEXABLE_BYTES = 16 * 1024 * 1024L

    // Reads PDF objects up to MAX_INDEXABLE_BYTES and extracts positioned text spans across pages.
    fun extractPages(file: File, maxPages: Int): List<PdfExtractedPage> {
        val count = maxPages.coerceAtLeast(1)
        if (!file.exists()) return (0 until count).map { PdfExtractedPage(it, emptyList(), "") }
        if (file.length() > MAX_INDEXABLE_BYTES) {
            return (0 until count).map { PdfExtractedPage(it, emptyList(), "") }
        }
        return try {
            val bytes = file.inputStream().buffered().use { input ->
                val out = java.io.ByteArrayOutputStream(minOf(file.length().toInt(), 512 * 1024))
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_INDEXABLE_BYTES) return (0 until count).map { PdfExtractedPage(it, emptyList(), "") }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            val rawAscii = String(bytes, Charsets.ISO_8859_1)
            val objs = parsePdfObjects(bytes, rawAscii)
            val pageRefsOrder = collectOrderedPageIds(objs)
            val pageObjs: List<PdfObj> = if (pageRefsOrder.isNotEmpty()) {
                pageRefsOrder.mapNotNull { objs[it] }
            } else {
                objs.values.filter {
                    it.body.contains(Regex("""/Type\s*/Page\b""")) && !it.body.contains(Regex("""/Type\s*/Pages\b"""))
                }
            }

            if (pageObjs.isNotEmpty()) {
                (0 until count).map { idx ->
                    val pageObj = pageObjs.getOrNull(idx)
                    if (pageObj == null) {
                        PdfExtractedPage(idx, emptyList(), "")
                    } else {
                        val mb = parseMediaBox(pageObj.body)
                        val contentIds = parseContentRefs(pageObj.body)
                        val spans = mutableListOf<PdfTextSpan>()
                        contentIds.forEach { cid ->
                            val cObj = objs[cid]
                            if (cObj?.streamBytes != null) {
                                val decoded = decodeStream(cObj.streamBytes, cObj.isFlate)
                                spans += extractPositionedSpans(decoded, mb)
                            }
                        }
                        if (spans.isEmpty() && pageObj.streamBytes != null) {
                            spans += extractPositionedSpans(decodeStream(pageObj.streamBytes, pageObj.isFlate), mb)
                        }
                        PdfExtractedPage(idx, spans, spans.joinToString(" ") { it.text })
                    }
                }
            } else {
                val streamPages = objs.values.filter { it.streamBytes != null }.mapNotNull { obj ->
                    val decoded = decodeStream(obj.streamBytes!!, obj.isFlate)
                    val spans = extractPositionedSpans(decoded, MediaBox(0f, 0f, 612f, 792f))
                    if (spans.isEmpty()) null else spans
                }
                (0 until count).map { idx ->
                    val spans = streamPages.getOrNull(idx).orEmpty()
                    PdfExtractedPage(idx, spans, spans.joinToString(" ") { it.text })
                }
            }
        } catch (_: Exception) {
            (0 until count).map { PdfExtractedPage(it, emptyList(), "") }
        }
    }

    fun search(query: String, pages: List<PdfExtractedPage>, pageCount: Int): List<PdfSearchHit> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val hits = mutableListOf<PdfSearchHit>()
        pages.forEach { page ->
            if (page.spans.isEmpty()) return@forEach
            val matchedInSpans = mutableListOf<PdfSearchHit>()
            page.spans.forEach { span ->
                var from = 0
                while (from < span.text.length) {
                    val idx = span.text.indexOf(q, startIndex = from, ignoreCase = true)
                    if (idx < 0) break
                    val fracStart = idx.toFloat() / span.text.length.coerceAtLeast(1).toFloat()
                    val fracLen = (q.length.toFloat() / span.text.length.coerceAtLeast(1).toFloat()).coerceIn(0.08f, 1f)
                    val (hitX, hitW) = clampSearchHighlightBounds(span.normX, span.normW, fracStart, fracLen)
                    val s = (idx - 12).coerceAtLeast(0)
                    val e = (idx + q.length + 18).coerceAtMost(span.text.length)
                    matchedInSpans += PdfSearchHit(
                        pageIndex = page.pageIndex,
                        snippet = span.text.substring(s, e),
                        normX = hitX,
                        normY = span.normY,
                        normW = hitW,
                        normH = span.normH
                    )
                    from = idx + q.length.coerceAtLeast(1)
                }
            }
            if (matchedInSpans.isNotEmpty()) {
                hits += matchedInSpans
            } else {
                // Fallback match across joined fullText (when phrase spans two adjacent Tj calls)
                var from = 0
                while (from < page.fullText.length) {
                    val idx = page.fullText.indexOf(q, startIndex = from, ignoreCase = true)
                    if (idx < 0) break
                    val ratio = idx.toFloat() / page.fullText.length.coerceAtLeast(1).toFloat()
                    val s = (idx - 12).coerceAtLeast(0)
                    val e = (idx + q.length + 18).coerceAtMost(page.fullText.length)
                    hits += PdfSearchHit(
                        pageIndex = page.pageIndex,
                        snippet = page.fullText.substring(s, e),
                        normX = 0.08f,
                        normY = (0.08f + ratio * 0.80f).coerceIn(0.06f, 0.90f),
                        normW = 0.42f,
                        normH = 0.032f
                    )
                    from = idx + q.length.coerceAtLeast(1)
                }
            }
        }
        if (hits.isEmpty() && q.all { it.isDigit() }) {
            val p = q.toIntOrNull()
            if (p != null && p in 1..pageCount) {
                hits += PdfSearchHit(
                    pageIndex = p - 1,
                    snippet = "Page $p",
                    normX = 0.04f,
                    normY = 0.04f,
                    normW = 0.92f,
                    normH = 0.05f
                )
            }
        }
        return hits
    }

    internal fun clampSearchHighlightBounds(
        normX: Float,
        normW: Float,
        fracStart: Float,
        fracLen: Float
    ): Pair<Float, Float> {
        val safeNormX = if (normX.isFinite()) normX else 0.02f
        val safeNormW = if (normW.isFinite()) normW.coerceAtLeast(0f) else 0.1f
        val safeFracStart = if (fracStart.isFinite()) fracStart.coerceIn(0f, 1f) else 0f
        val safeFracLen = if (fracLen.isFinite()) fracLen.coerceIn(0.01f, 1f) else 0.08f
        val hitX = (safeNormX + safeNormW * safeFracStart).coerceIn(0.02f, 0.90f)
        val maxW = (0.98f - hitX).coerceAtLeast(0.02f)
        val minW = minOf(0.07f, maxW)
        val hitW = (safeNormW * safeFracLen).coerceIn(minW, maxW)
        return hitX to hitW
    }

    private fun parsePdfObjects(bytes: ByteArray, ascii: String): Map<Int, PdfObj> {
        val map = LinkedHashMap<Int, PdfObj>()
        val objRegex = Regex("""(\d+)\s+\d+\s+obj\b""")
        val matches = objRegex.findAll(ascii).toList()
        matches.forEachIndexed { idx, m ->
            val id = m.groupValues[1].toIntOrNull() ?: return@forEachIndexed
            val start = m.range.last + 1
            val nextStart = if (idx + 1 < matches.size) matches[idx + 1].range.first else ascii.length
            val endObjIdx = ascii.indexOf("endobj", startIndex = start).let { if (it in start..nextStart) it else nextStart }
            val body = ascii.substring(start, endObjIdx)
            val streamTagIdx = body.indexOf("stream")
            val endStreamIdx = if (streamTagIdx >= 0) body.indexOf("endstream", startIndex = streamTagIdx + 6) else -1
            var streamSlice: ByteArray? = null
            val isFlate = if (streamTagIdx >= 0) body.substring(0, streamTagIdx).contains("/FlateDecode") else false
            if (streamTagIdx >= 0 && endStreamIdx > streamTagIdx) {
                var cStart = start + streamTagIdx + 6
                if (cStart < bytes.size && bytes[cStart] == '\r'.code.toByte()) cStart++
                if (cStart < bytes.size && bytes[cStart] == '\n'.code.toByte()) cStart++
                var cEnd = start + endStreamIdx
                if (cEnd > cStart && bytes[cEnd - 1] == '\n'.code.toByte()) cEnd--
                if (cEnd > cStart && bytes[cEnd - 1] == '\r'.code.toByte()) cEnd--
                if (cEnd > cStart && cEnd <= bytes.size) {
                    streamSlice = bytes.copyOfRange(cStart, cEnd)
                }
            }
            map[id] = PdfObj(id = id, body = body, streamBytes = streamSlice, isFlate = isFlate)
        }
        return map
    }

    private fun collectOrderedPageIds(objs: Map<Int, PdfObj>): List<Int> {
        val rootPages = objs.values.firstOrNull {
            it.body.contains(Regex("""/Type\s*/Pages\b""")) && it.body.contains("/Kids")
        } ?: return emptyList()
        val out = mutableListOf<Int>()
        val visited = HashSet<Int>()
        fun walk(objId: Int) {
            if (!visited.add(objId)) return
            val obj = objs[objId] ?: return
            if (obj.body.contains(Regex("""/Type\s*/Pages\b"""))) {
                val kidsMatch = Regex("""/Kids\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).find(obj.body)
                if (kidsMatch != null) {
                    Regex("""(\d+)\s+\d+\s+R""").findAll(kidsMatch.groupValues[1]).forEach { km ->
                        km.groupValues[1].toIntOrNull()?.let { walk(it) }
                    }
                }
            } else {
                out.add(objId)
            }
        }
        walk(rootPages.id)
        return out
    }

    private fun parseMediaBox(body: String): MediaBox {
        val m = Regex("""/MediaBox\s*\[\s*([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s*]""").find(body)
        return if (m != null) {
            val x0 = m.groupValues[1].toFloatOrNull() ?: 0f
            val y0 = m.groupValues[2].toFloatOrNull() ?: 0f
            val x1 = m.groupValues[3].toFloatOrNull() ?: 612f
            val y1 = m.groupValues[4].toFloatOrNull() ?: 792f
            MediaBox(x0, y0, (x1 - x0).coerceAtLeast(100f), (y1 - y0).coerceAtLeast(100f))
        } else {
            MediaBox(0f, 0f, 612f, 792f)
        }
    }

    private fun parseContentRefs(body: String): List<Int> {
        val arrMatch = Regex("""/Contents\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).find(body)
        if (arrMatch != null) {
            return Regex("""(\d+)\s+\d+\s+R""").findAll(arrMatch.groupValues[1]).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        }
        val singleMatch = Regex("""/Contents\s+(\d+)\s+\d+\s+R""").find(body)
        return listOfNotNull(singleMatch?.groupValues?.get(1)?.toIntOrNull())
    }

    private fun decodeStream(data: ByteArray, isFlate: Boolean): String {
        if (!isFlate) return String(data, Charsets.ISO_8859_1)
        fun tryInflate(nowrap: Boolean): String? = try {
            val inf = java.util.zip.Inflater(nowrap)
            inf.setInput(data)
            val buf = ByteArray(4096)
            val out = java.io.ByteArrayOutputStream()
            var guard = 0
            while (!inf.finished() && guard < 256) {
                val c = inf.inflate(buf)
                if (c == 0) {
                    if (inf.needsInput() || inf.needsDictionary()) break
                } else {
                    out.write(buf, 0, c)
                }
                guard++
            }
            inf.end()
            val bytesOut = out.toByteArray()
            if (bytesOut.isEmpty()) null else String(bytesOut, Charsets.ISO_8859_1)
        } catch (_: Exception) {
            null
        }
        return tryInflate(nowrap = false) ?: tryInflate(nowrap = true) ?: String(data, Charsets.ISO_8859_1)
    }

    private fun extractPositionedSpans(content: String, mb: MediaBox): List<PdfTextSpan> {
        val spans = mutableListOf<PdfTextSpan>()
        val opRegex = Regex(
            """([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+Tm""" +
                """|([-+]?\d*\.?\d+)\s+([-+]?\d*\.?\d+)\s+T[dD]""" +
                """|/[^\s]+\s+([-+]?\d*\.?\d+)\s+Tf""" +
                """|\bT\*|\bBT\b""" +
                """|\(((?:\\.|[^\\)])*)\)\s*Tj""" +
                """|\[((?:\\.|[^\]])*?)\]\s*TJ""" +
                """|<([0-9A-Fa-f]+)>\s*Tj"""
        )

        var tx = 72f
        var ty = mb.height - 72f
        var lineOriginX = 72f
        var fontSize = 12f
        var leading = 14f

        opRegex.findAll(content).forEach { m ->
            val whole = m.value
            when {
                whole == "BT" -> {
                    tx = 72f
                    ty = mb.height - 72f
                    lineOriginX = 72f
                }
                whole == "T*" -> {
                    ty -= leading
                    tx = lineOriginX
                }
                m.groupValues[1].isNotEmpty() -> {
                    tx = m.groupValues[5].toFloatOrNull() ?: tx
                    ty = m.groupValues[6].toFloatOrNull() ?: ty
                    lineOriginX = tx
                }
                m.groupValues[7].isNotEmpty() -> {
                    val dx = m.groupValues[7].toFloatOrNull() ?: 0f
                    val dy = m.groupValues[8].toFloatOrNull() ?: 0f
                    if (whole.endsWith("TD") && dy != 0f) leading = kotlin.math.abs(dy)
                    tx += dx
                    ty += dy
                    lineOriginX = tx
                }
                m.groupValues[9].isNotEmpty() -> {
                    fontSize = (m.groupValues[9].toFloatOrNull() ?: 12f).coerceIn(5f, 72f)
                    if (leading <= 0f) leading = fontSize * 1.25f
                }
                m.groupValues[10].isNotEmpty() -> {
                    val txt = unescapePdfLiteral(m.groupValues[10]).trim()
                    if (txt.isNotEmpty()) {
                        val approxW = ((txt.length * fontSize * 0.52f) / mb.width).coerceIn(0.05f, 0.90f)
                        val nx = ((tx - mb.left) / mb.width).coerceIn(0.02f, 0.94f)
                        val ny = (1f - ((ty - mb.bottom) / mb.height) - (fontSize / mb.height)).coerceIn(0.02f, 0.95f)
                        val nh = ((fontSize * 1.35f) / mb.height).coerceIn(0.022f, 0.09f)
                        spans += PdfTextSpan(txt, nx, ny, approxW, nh)
                        tx += txt.length * fontSize * 0.50f
                    }
                }
                m.groupValues[11].isNotEmpty() -> {
                    val inner = m.groupValues[11]
                    val sb = StringBuilder()
                    Regex("""\(((?:\\.|[^\\)])*)\)""").findAll(inner).forEach { pm ->
                        sb.append(unescapePdfLiteral(pm.groupValues[1]))
                    }
                    Regex("""<([0-9A-Fa-f]+)>""").findAll(inner).forEach { hm ->
                        sb.append(decodePdfHex(hm.groupValues[1]))
                    }
                    val txt = sb.toString().trim()
                    if (txt.isNotEmpty()) {
                        val approxW = ((txt.length * fontSize * 0.52f) / mb.width).coerceIn(0.05f, 0.90f)
                        val nx = ((tx - mb.left) / mb.width).coerceIn(0.02f, 0.94f)
                        val ny = (1f - ((ty - mb.bottom) / mb.height) - (fontSize / mb.height)).coerceIn(0.02f, 0.95f)
                        val nh = ((fontSize * 1.35f) / mb.height).coerceIn(0.022f, 0.09f)
                        spans += PdfTextSpan(txt, nx, ny, approxW, nh)
                        tx += txt.length * fontSize * 0.50f
                    }
                }
                m.groupValues[12].isNotEmpty() -> {
                    val txt = decodePdfHex(m.groupValues[12]).trim()
                    if (txt.isNotEmpty()) {
                        val approxW = ((txt.length * fontSize * 0.52f) / mb.width).coerceIn(0.05f, 0.90f)
                        val nx = ((tx - mb.left) / mb.width).coerceIn(0.02f, 0.94f)
                        val ny = (1f - ((ty - mb.bottom) / mb.height) - (fontSize / mb.height)).coerceIn(0.02f, 0.95f)
                        val nh = ((fontSize * 1.35f) / mb.height).coerceIn(0.022f, 0.09f)
                        spans += PdfTextSpan(txt, nx, ny, approxW, nh)
                        tx += txt.length * fontSize * 0.50f
                    }
                }
            }
        }
        return spans
    }

    private fun unescapePdfLiteral(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    'n' -> { sb.append(' '); i += 2 }
                    'r' -> { sb.append(' '); i += 2 }
                    't' -> { sb.append(' '); i += 2 }
                    '(', ')', '\\' -> { sb.append(next); i += 2 }
                    in '0'..'7' -> {
                        var oct = 0
                        var k = 0
                        while (k < 3 && i + 1 + k < raw.length && raw[i + 1 + k] in '0'..'7') {
                            oct = oct * 8 + (raw[i + 1 + k] - '0')
                            k++
                        }
                        if (oct in 32..126) sb.append(oct.toChar()) else sb.append(' ')
                        i += 1 + k
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun decodePdfHex(hex: String): String {
        val clean = hex.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
        if (clean.length < 2) return ""
        val bytes = ByteArray(clean.length / 2)
        for (i in bytes.indices) {
            bytes[i] = clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val str = if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            String(bytes, Charsets.ISO_8859_1)
        }
        return str.filter { it.code in 32..126 || it.code >= 160 }
    }
}
