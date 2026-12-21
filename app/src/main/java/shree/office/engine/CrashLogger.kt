package shree.office.engine

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Serializable
data class CrashLogEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestampMs: Long = System.currentTimeMillis(),
    val formattedTime: String = "",
    val threadName: String = "main",
    val exceptionClass: String = "",
    val message: String = "",
    val rootCauseClass: String = "",
    val rootCauseMessage: String = "",
    val appLocation: String = "",
    val breadcrumb: String = "",
    val isFatal: Boolean = true,
    val appVersion: String = "",
    val deviceInfo: String = "",
    val stackTrace: String = ""
)

// Synchronous file-backed crash & non-fatal error logger installed before Activity startup.
object CrashLogger {
    private const val DIR_NAME = "crash_logs"
    private const val FILE_NAME = "crash_history.json"
    private const val FALLBACK_FILE = "last_crash.txt"
    private const val MAX_ENTRIES = 30
    private const val MAX_STACK_CHARS = 16000

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val lock = Any()

    @Volatile
    private var appFilesDir: File? = null

    @Volatile
    private var installed: Boolean = false

    @Volatile
    private var previousHandler: Thread.UncaughtExceptionHandler? = null

    @Volatile
    private var appVersionLabel: String = "1.0"

    @Volatile
    private var deviceInfoLabel: String = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    @Volatile
    private var currentBreadcrumb: String = "App Startup"

    private val _logs = MutableStateFlow<List<CrashLogEntry>>(emptyList())
    val logs: StateFlow<List<CrashLogEntry>> = _logs.asStateFlow()

    fun install(context: Context) {
        val appCtx = context.applicationContext ?: context
        appFilesDir = appCtx.filesDir
        appVersionLabel = resolveAppVersion(appCtx)
        deviceInfoLabel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        reloadFromDisk()

        if (!installed) {
            synchronized(lock) {
                if (!installed) {
                    val existing = Thread.getDefaultUncaughtExceptionHandler()
                    if (existing !is ShreeCrashHandler) {
                        previousHandler = existing
                        Thread.setDefaultUncaughtExceptionHandler(ShreeCrashHandler())
                    }
                    installed = true
                }
            }
        }
    }

    fun setBreadcrumb(location: String) {
        if (location.isNotBlank()) {
            currentBreadcrumb = location
        }
    }

    fun currentBreadcrumb(): String = currentBreadcrumb

    fun currentEnvironmentSummary(): String = "$appVersionLabel • $deviceInfoLabel"

    fun reloadFromDisk() {
        val dir = appFilesDir ?: return
        synchronized(lock) {
            val loaded = readEntriesLocked(dir)
            _logs.value = loaded
        }
    }

    fun recordThrowable(
        throwable: Throwable,
        thread: Thread = Thread.currentThread(),
        isFatal: Boolean = true,
        tag: String? = null
    ) {
        try {
            val dir = appFilesDir?.let { File(it, DIR_NAME) }
            dir?.mkdirs()

            val now = System.currentTimeMillis()
            val timeFmt = SimpleDateFormat("dd MMM yyyy, HH:mm:ss.SSS", Locale.getDefault()).format(Date(now))
            val root = unwrapRootCause(throwable)
            val appFrame = findFirstAppFrame(throwable) ?: findFirstAppFrame(root) ?: "Unknown location"
            val rawTrace = runCatching { Log.getStackTraceString(throwable) }.getOrNull().orEmpty().ifBlank {
                throwable.stackTraceToString()
            }
            val clippedTrace = if (rawTrace.length > MAX_STACK_CHARS) {
                rawTrace.take(MAX_STACK_CHARS) + "\n... [truncated ${rawTrace.length - MAX_STACK_CHARS} chars]"
            } else rawTrace

            val crumb = if (tag.isNullOrBlank()) currentBreadcrumb else "$currentBreadcrumb [$tag]"

            val entry = CrashLogEntry(
                timestampMs = now,
                formattedTime = timeFmt,
                threadName = thread.name,
                exceptionClass = throwable::class.java.name,
                message = throwable.message.orEmpty().ifBlank { "(no message)" },
                rootCauseClass = root::class.java.name,
                rootCauseMessage = root.message.orEmpty().ifBlank { "(no message)" },
                appLocation = appFrame,
                breadcrumb = crumb,
                isFatal = isFatal,
                appVersion = appVersionLabel,
                deviceInfo = deviceInfoLabel,
                stackTrace = clippedTrace
            )

            synchronized(lock) {
                if (dir != null) {
                    val existing = readEntriesLocked(appFilesDir!!)
                    val updated = (listOf(entry) + existing).take(MAX_ENTRIES)
                    writeEntriesLocked(dir, updated)
                    writeFallbackTextLocked(dir, entry)
                    _logs.value = updated
                } else {
                    _logs.value = (listOf(entry) + _logs.value).take(MAX_ENTRIES)
                }
            }
        } catch (_: Throwable) {
            // Never throw from inside crash logging
        }
    }

    fun clearAll() {
        synchronized(lock) {
            appFilesDir?.let { base ->
                runCatching { File(base, "$DIR_NAME/$FILE_NAME").delete() }
                runCatching { File(base, "$DIR_NAME/$FALLBACK_FILE").delete() }
            }
            _logs.value = emptyList()
        }
    }

    fun formatForSharing(entry: CrashLogEntry): String = buildString {
        appendLine("=== Shree Office ${if (entry.isFatal) "CRASH" else "NON-FATAL"} REPORT ===")
        appendLine("Time: ${entry.formattedTime}")
        appendLine("Location: ${entry.appLocation}")
        appendLine("Breadcrumb: ${entry.breadcrumb}")
        appendLine("Thread: ${entry.threadName}")
        appendLine("Exception: ${entry.exceptionClass}: ${entry.message}")
        if (entry.rootCauseClass != entry.exceptionClass || entry.rootCauseMessage != entry.message) {
            appendLine("Root Cause: ${entry.rootCauseClass}: ${entry.rootCauseMessage}")
        }
        appendLine("Version: ${entry.appVersion}")
        appendLine("Device: ${entry.deviceInfo}")
        appendLine("--- Stack Trace ---")
        appendLine(entry.stackTrace)
    }

    fun formatAllForSharing(): String {
        val current = _logs.value
        if (current.isEmpty()) return "Shree Office Diagnostics: No crash logs recorded.\n${currentEnvironmentSummary()}"
        return current.joinToString("\n\n") { formatForSharing(it) }
    }

    private fun readEntriesLocked(baseDir: File): List<CrashLogEntry> {
        val jsonFile = File(baseDir, "$DIR_NAME/$FILE_NAME")
        if (jsonFile.exists() && jsonFile.length() > 0L) {
            val parsed = runCatching {
                json.decodeFromString<List<CrashLogEntry>>(jsonFile.readText())
            }.getOrNull()
            if (parsed != null) return parsed
        }
        val txtFile = File(baseDir, "$DIR_NAME/$FALLBACK_FILE")
        if (txtFile.exists() && txtFile.length() > 0L) {
            val raw = runCatching { txtFile.readText() }.getOrDefault("")
            if (raw.isNotBlank()) {
                return listOf(
                    CrashLogEntry(
                        formattedTime = SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()).format(Date(txtFile.lastModified())),
                        exceptionClass = "Recovered Crash Report",
                        message = raw.lineSequence().firstOrNull().orEmpty(),
                        rootCauseClass = "Recovered Crash Report",
                        rootCauseMessage = raw.lineSequence().firstOrNull().orEmpty(),
                        appLocation = "See stack trace",
                        breadcrumb = "Unknown",
                        isFatal = true,
                        appVersion = appVersionLabel,
                        deviceInfo = deviceInfoLabel,
                        stackTrace = raw
                    )
                )
            }
        }
        return emptyList()
    }

    private fun writeEntriesLocked(crashDir: File, entries: List<CrashLogEntry>) {
        val target = File(crashDir, FILE_NAME)
        val encoded = json.encodeToString(entries)
        FileOutputStream(target, false).use { fos ->
            fos.write(encoded.toByteArray(Charsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
    }

    private fun writeFallbackTextLocked(crashDir: File, entry: CrashLogEntry) {
        val target = File(crashDir, FALLBACK_FILE)
        val text = formatForSharing(entry)
        FileOutputStream(target, false).use { fos ->
            fos.write(text.toByteArray(Charsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
    }

    private fun unwrapRootCause(throwable: Throwable): Throwable {
        var cur: Throwable = throwable
        val seen = HashSet<Throwable>()
        var depth = 0
        while (cur.cause != null && cur.cause !== cur && seen.add(cur) && depth < 24) {
            cur = cur.cause!!
            depth++
        }
        return cur
    }

    private fun findFirstAppFrame(throwable: Throwable): String? {
        for (el in throwable.stackTrace) {
            if (el.className.startsWith("shree.office")) {
                val file = el.fileName ?: el.className.substringAfterLast('.')
                val line = if (el.lineNumber > 0) ":${el.lineNumber}" else ""
                return "$file$line (${el.methodName})"
            }
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun resolveAppVersion(context: Context): String = runCatching {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
        "v${info.versionName ?: "1.0"} ($code)"
    }.getOrDefault("v1.0")

    private class ShreeCrashHandler : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            recordThrowable(e, thread = t, isFatal = true)
            previousHandler?.uncaughtException(t, e)
        }
    }
}
