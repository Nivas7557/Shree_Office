package shree.office.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.launch
import shree.office.ShreeOfficeApplication
import shree.office.data.cache.ShreeCacheDatabase
import java.io.File
import kotlin.math.roundToInt

// Snapshot of real-time device memory, CPU utilization, local caches, and offline AI model footprint
data class AiResourceSnapshot(
    val appPssMb: Float,
    val deviceUsedRamMb: Long,
    val deviceTotalRamMb: Long,
    val deviceRamPct: Float,
    val cpuUsagePct: Float,
    val cpuCores: Int,
    val cacheSizeMb: Float,
    val docxMediaCacheMb: Float,
    val pdfCacheMb: Float,
    val modelsTotalMb: Float,
    val modelSizesMb: Map<AiTier, Float>,
    val nativeRuntimeAvailable: Boolean,
    val runtimeStatusLabel: String,
    val isModelLoaded: Boolean,
    val loadedModelName: String
)

// Probes optional native C++ llama.cpp runtime (libllama.so) and tracks active offline model lifecycle
object LocalModelRuntimeBridge {
    @Volatile
    private var nativeProbed: Boolean = false

    @Volatile
    private var nativeAvailable: Boolean = false

    @Volatile
    var loadedModelName: String = ""
        private set

    @Volatile
    var lastUsedAtMs: Long = 0L
        private set

    val isModelLoaded: Boolean
        get() = loadedModelName.isNotEmpty()

    // Probes libllama.so once and caches the result; never throws when native library is not bundled.
    fun isNativeRuntimeAvailable(): Boolean {
        if (!nativeProbed) {
            synchronized(this) {
                if (!nativeProbed) {
                    nativeAvailable = runCatching {
                        System.loadLibrary("llama")
                        true
                    }.getOrDefault(false)
                    nativeProbed = true
                }
            }
        }
        return nativeAvailable
    }

    // Updates active model name and last-used timestamp for idle tracking.
    fun markUsed(modelDisplayName: String) {
        loadedModelName = modelDisplayName
        lastUsedAtMs = SystemClock.elapsedRealtime()
    }

    // Clears active model state without invoking System.gc() to prevent UI frame stalls.
    fun unloadModel() {
        loadedModelName = ""
        lastUsedAtMs = 0L
    }

    // Automatically releases active model tracking after idle timeout when smart hibernation is enabled.
    fun unloadIfIdle(maxIdleMs: Long = 120_000L): Boolean {
        if (!isModelLoaded) return false
        val idleMs = SystemClock.elapsedRealtime() - lastUsedAtMs
        if (idleMs >= maxIdleMs) {
            unloadModel()
            return true
        }
        return false
    }
}

// Monitors real process CPU delta, PSS/system RAM, local app caches, and downloaded offline AI weights
object AiRuntimeMonitor {
    private var lastCpuTimeMs: Long = -1L
    private var lastWallTimeMs: Long = -1L

    // Estimates Room SQLite database + WAL/SHM footprint synchronously without blocking threads with runBlocking.
    private fun estimateRoomDbFileBytes(appCtx: Context): Long = runCatching {
        val mainDb = appCtx.getDatabasePath("shree_office_cache.db") ?: return@runCatching 0L
        val walDb = File(mainDb.absolutePath + "-wal")
        val shmDb = File(mainDb.absolutePath + "-shm")
        (if (mainDb.exists()) mainDb.length() else 0L) +
            (if (walDb.exists()) walDb.length() else 0L) +
            (if (shmDb.exists()) shmDb.length() else 0L)
    }.getOrDefault(0L)

    // Samples device memory, app CPU utilization, cache directories, and offline model sizes safely.
    fun sample(context: Context): AiResourceSnapshot {
        val appCtx = context.applicationContext
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        // Read total and available RAM via ActivityManager.
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val deviceTotalMb: Long
        val deviceUsedMb: Long
        val deviceRamPct: Float
        if (am != null) {
            am.getMemoryInfo(memInfo)
            deviceTotalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
            val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
            deviceUsedMb = (deviceTotalMb - availMb).coerceAtLeast(0L)
            deviceRamPct = (deviceUsedMb.toFloat() / deviceTotalMb.toFloat()).coerceIn(0f, 1f)
        } else {
            deviceTotalMb = 1L
            deviceUsedMb = 0L
            deviceRamPct = 0f
        }

        // Read process PSS memory (falling back to JVM heap used if Debug.MemoryInfo is unavailable).
        val appPssMb = runCatching {
            val dbg = Debug.MemoryInfo()
            Debug.getMemoryInfo(dbg)
            val pssKb = dbg.totalPss
            if (pssKb > 0) pssKb / 1024f else {
                val rt = Runtime.getRuntime()
                (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
            }
        }.getOrElse {
            val rt = Runtime.getRuntime()
            (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
        }.coerceAtLeast(0f)

        // Compute normalized process CPU percentage delta since previous sample.
        val nowCpuMs = Process.getElapsedCpuTime()
        val nowWallMs = SystemClock.elapsedRealtime()
        val cpuPct = if (lastCpuTimeMs >= 0L && lastWallTimeMs >= 0L) {
            val wallDelta = (nowWallMs - lastWallTimeMs).coerceAtLeast(1L)
            val cpuDelta = (nowCpuMs - lastCpuTimeMs).coerceAtLeast(0L)
            ((cpuDelta.toFloat() / (wallDelta.toFloat() * cores.toFloat())) * 100f).coerceIn(0f, 100f)
        } else {
            0f
        }
        lastCpuTimeMs = nowCpuMs
        lastWallTimeMs = nowWallMs

        // Measure cache directory breakdowns plus SQLite parse cache file bytes without blocking.
        val cacheDir = appCtx.cacheDir
        val docxMediaDir = File(cacheDir, "docx_media")
        val pdfCacheDir = File(cacheDir, "pdf_cache")
        val roomCacheBytes = estimateRoomDbFileBytes(appCtx)
        val totalCacheBytes = dirSizeBytes(cacheDir) + roomCacheBytes
        val docxMediaBytes = dirSizeBytes(docxMediaDir)
        val pdfCacheBytes = dirSizeBytes(pdfCacheDir)

        // Measure downloaded offline model weights and partial transfer files.
        val modelSizes = linkedMapOf<AiTier, Float>()
        var totalModelsBytes = 0L
        AiSettingsStore.LOCAL_MODELS.forEach { spec ->
            val modelBytes = AiSettingsStore.modelFile(appCtx, spec).let { if (it.exists()) it.length() else 0L }
            val partBytes = AiSettingsStore.partFile(appCtx, spec).let { if (it.exists()) it.length() else 0L }
            val combined = modelBytes + partBytes
            if (combined > 0L) {
                modelSizes[spec.tier] = combined / (1024f * 1024f)
                totalModelsBytes += combined
            }
        }

        val nativeOk = LocalModelRuntimeBridge.isNativeRuntimeAvailable()
        val statusLabel = when {
            nativeOk && LocalModelRuntimeBridge.isModelLoaded ->
                "Native C++ Active • ${LocalModelRuntimeBridge.loadedModelName}"
            nativeOk ->
                "Native C++ Runtime Ready (Idle)"
            else ->
                "Native Runtime Not Bundled (Semantic Fallback)"
        }

        return AiResourceSnapshot(
            appPssMb = (appPssMb * 10f).roundToInt() / 10f,
            deviceUsedRamMb = deviceUsedMb,
            deviceTotalRamMb = deviceTotalMb,
            deviceRamPct = deviceRamPct,
            cpuUsagePct = (cpuPct * 10f).roundToInt() / 10f,
            cpuCores = cores,
            cacheSizeMb = bytesToMb(totalCacheBytes),
            docxMediaCacheMb = bytesToMb(docxMediaBytes),
            pdfCacheMb = bytesToMb(pdfCacheBytes),
            modelsTotalMb = bytesToMb(totalModelsBytes),
            modelSizesMb = modelSizes,
            nativeRuntimeAvailable = nativeOk,
            runtimeStatusLabel = statusLabel,
            isModelLoaded = LocalModelRuntimeBridge.isModelLoaded,
            loadedModelName = LocalModelRuntimeBridge.loadedModelName
        )
    }

    // Clears docx_media, pdf_cache, temporary cache files, and dispatches Room DB cleanup asynchronously; returns MB freed.
    fun clearAppCaches(context: Context): Float {
        val appCtx = context.applicationContext
        val cacheDir = appCtx.cacheDir ?: return 0f
        val roomBeforeBytes = estimateRoomDbFileBytes(appCtx)
        val beforeBytes = dirSizeBytes(cacheDir) + roomBeforeBytes
        // Clear Room parse cache asynchronously on application IO scope to avoid runBlocking deadlocks.
        ShreeOfficeApplication.appScope.launch {
            runCatching { ShreeCacheDatabase.getInstance(appCtx).documentCacheDao().clearAll() }
        }
        runCatching {
            val docxMedia = File(cacheDir, "docx_media")
            val pdfCache = File(cacheDir, "pdf_cache")
            if (docxMedia.exists()) docxMedia.deleteRecursively()
            if (pdfCache.exists()) pdfCache.deleteRecursively()
            cacheDir.listFiles()?.forEach { child ->
                // Preserve system WebView or hidden dot-caches while removing user preview/export caches.
                if (!child.name.equals("WebView", ignoreCase = true) && !child.name.startsWith(".")) {
                    child.deleteRecursively()
                }
            }
        }
        val afterBytes = dirSizeBytes(cacheDir)
        return bytesToMb((beforeBytes - afterBytes).coerceAtLeast(0L))
    }

    // Suspend variant that awaits Room DB clearing before computing exact reclaimed MB.
    suspend fun clearAppCachesSuspend(context: Context): Float {
        val appCtx = context.applicationContext
        val cacheDir = appCtx.cacheDir ?: return 0f
        val roomBefore = runCatching {
            ShreeCacheDatabase.getInstance(appCtx).documentCacheDao().getTotalCacheBytes() ?: 0L
        }.getOrDefault(0L)
        val beforeBytes = dirSizeBytes(cacheDir) + roomBefore
        runCatching { ShreeCacheDatabase.getInstance(appCtx).documentCacheDao().clearAll() }
        runCatching {
            File(cacheDir, "docx_media").deleteRecursively()
            File(cacheDir, "pdf_cache").deleteRecursively()
            cacheDir.listFiles()?.forEach { child ->
                if (!child.name.equals("WebView", ignoreCase = true) && !child.name.startsWith(".")) {
                    child.deleteRecursively()
                }
            }
        }
        val afterBytes = dirSizeBytes(cacheDir)
        return bytesToMb((beforeBytes - afterBytes).coerceAtLeast(0L))
    }

    // Deletes all downloaded offline AI model weights & partial downloads, unloads runtime bridge, syncs UI state
    fun clearAllDownloadedModels(context: Context): Int {
        val appCtx = context.applicationContext
        var deletedCount = 0
        AiSettingsStore.LOCAL_MODELS.forEach { spec ->
            val hadAny = AiSettingsStore.modelFile(appCtx, spec).exists() ||
                AiSettingsStore.partFile(appCtx, spec).exists()
            AiModelTransferManager.cancelDownload(appCtx, spec)
            if (AiSettingsStore.deleteModel(appCtx, spec) && hadAny) {
                deletedCount++
            }
        }
        LocalModelRuntimeBridge.unloadModel()
        AiModelTransferManager.syncFromDisk(appCtx)
        return deletedCount
    }

    private fun dirSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        val children = dir.listFiles() ?: return 0L
        for (c in children) {
            total += dirSizeBytes(c)
        }
        return total
    }

    private fun bytesToMb(bytes: Long): Float =
        ((bytes / (1024f * 1024f)) * 100f).roundToInt() / 100f
}
