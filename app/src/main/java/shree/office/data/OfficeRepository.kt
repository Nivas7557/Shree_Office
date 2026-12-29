package shree.office.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.os.Environment
import android.os.Looper
import android.os.StatFs
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import shree.office.ShreeOfficeApplication
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import shree.office.data.cache.BinarySnapshotCache
import shree.office.data.cache.DocumentCacheRepository
import shree.office.data.cache.RoomCacheSyncState
import shree.office.data.cache.ShreeCacheDatabase
import shree.office.engine.CrashLogger
import shree.office.engine.DocxLoadChunk
import shree.office.engine.OoxmlEngine
import shree.office.engine.SheetLoadChunk
import shree.office.model.*
import shree.office.officesuite.WsBottomBarSizePreset
import shree.office.officesuite.WsBottomPanelConfig
import shree.office.ui.theme.CustomDiyTheme
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

// Local filesystem repository powering the Shree Office File Manager, Recents, Pinning, and Export/Import
class OfficeRepository(private val context: Context) {

    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Cancels repository background caching coroutines when the owning ViewModel is cleared.
    fun close() {
        cacheScope.cancel()
    }

    // Room-backed local parse cache for instant zero-reparse reopening of .docx and .xlsx files
    val cacheRepository: DocumentCacheRepository by lazy {
        DocumentCacheRepository(ShreeCacheDatabase.getInstance(context).documentCacheDao(), json)
    }

    // Zero-dependency memory-mapped (mmap) binary snapshot cache for <15ms repeat opens
    val snapshotCache: BinarySnapshotCache by lazy {
        BinarySnapshotCache(context.cacheDir, json)
    }

    private fun isOnMainThread(): Boolean =
        runCatching { Looper.myLooper() == Looper.getMainLooper() }.getOrDefault(false)

    private val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val prefs = context.getSharedPreferences("shree_office_prefs", Context.MODE_PRIVATE)
    private val fileHashMemo = ConcurrentHashMap<String, Triple<Long, Long, String>>()

    // Memoizes SHA-256 digests keyed by (sizeBytes, lastModified) so repeated Recents refreshes stay O(1)
    private fun cachedSha256(file: File): String? {
        val size = file.length()
        val mod = file.lastModified()
        val path = file.absolutePath
        val memo = fileHashMemo[path]
        if (memo != null && memo.first == size && memo.second == mod) return memo.third
        val computed = runCatching { ImportDedupeHelper.sha256Hex(file) }.getOrNull() ?: return null
        fileHashMemo[path] = Triple(size, mod, computed)
        return computed
    }

    // Root workspace directory inside app-private storage (zero broad storage permissions needed)
    val workspaceRoot: File
        get() = File(context.filesDir, "ShreeWorkspace").apply { if (!exists()) mkdirs() }

    // Seeds fresh desktop-authentic Welcome & Usage Guide + ready workbooks across Docs, Sheets, Slides, and PDF
    fun ensureStarterWorkspace() {
        if (prefs.getBoolean("seeded_v4", false)) return
        val guidesFolder = File(workspaceRoot, "Guides")
        val legacyWorkDir = File(workspaceRoot, "Work")
        listOf(
            File(legacyWorkDir, "Project Proposal.omnidoc"),
            File(workspaceRoot, "Monthly Budget.omnixl"),
            File(workspaceRoot, "Startup Pitch Deck.omnippt"),
            File(workspaceRoot, "Project Proposal & Docs Guide.docx"),
            File(workspaceRoot, "Sheets Startup & Budget Guide.xlsx"),
            File(guidesFolder, "Slides Startup & Pitch Guide.pptx"),
            File(guidesFolder, "Shree Office Startup Guide.pdf")
        ).forEach { oldFile ->
            if (oldFile.exists()) runCatching { oldFile.delete() }
        }
        if (legacyWorkDir.exists() && legacyWorkDir.isDirectory && (legacyWorkDir.listFiles()?.isEmpty() == true)) {
            runCatching { legacyWorkDir.delete() }
        }

        guidesFolder.mkdirs()
        saveDoc(File(workspaceRoot, "Shree Office Welcome & Guide.docx"), OfficeTemplates.createDoc("doc_welcome_guide"))
        saveSheet(File(workspaceRoot, "Project Budget & KPI Tracker.xlsx"), OfficeTemplates.createSheet("xl_project_tracker"))
        saveSlideDeck(File(guidesFolder, "Product Strategy Deck.pptx"), OfficeTemplates.createSlideDeck("ppt_strategy_deck"))
        createStarterGuidePdf(File(guidesFolder, "Quick Reference Guide.pdf"))
        prefs.edit().putBoolean("seeded_v2", true).putBoolean("seeded_v3", true).putBoolean("seeded_v4", true).apply()
    }

    // Generates the 2-page PDF reference guide with a pure-Kotlin fallback when Android PdfDocument is stubbed in tests
    private fun createStarterGuidePdf(outFile: File) {
        val doc = OfficeTemplates.createDoc("pdf_welcome_guide")
        val generated = runCatching {
            OoxmlEngine.exportDocPdf(doc, outFile)
            outFile.exists() && outFile.length() > 128L
        }.getOrDefault(false)
        if (!generated) {
            outFile.writeBytes(buildMinimalTwoPageFallbackPdf())
        }
    }

    // Builds a valid 2-page fallback PDF byte payload for headless test environments
    private fun buildMinimalTwoPageFallbackPdf(): ByteArray {
        val pdf = """
            %PDF-1.4
            1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
            2 0 obj << /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >> endobj
            3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 5 0 R /Resources << /Font << /F1 6 0 R >> >> >> endobj
            4 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 7 0 R /Resources << /Font << /F1 6 0 R >> >> >> endobj
            5 0 obj << /Length 68 >> stream
            BT /F1 18 Tf 50 760 Td (Shree Office Startup Guide - Page 1) Tj ET
            endstream endobj
            6 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj
            7 0 obj << /Length 68 >> stream
            BT /F1 18 Tf 50 760 Td (Shree Office Startup Guide - Page 2) Tj ET
            endstream endobj
            xref
            0 8
            0000000000 65535 f 
            trailer << /Size 8 /Root 1 0 R >>
            startxref
            520
            %%EOF
        """.trimIndent()
        return pdf.toByteArray(Charsets.US_ASCII)
    }

    // Persists and retrieves user Dark/Light mode and Theme Palette choices
    fun getIsDarkTheme(): Boolean = prefs.getBoolean("is_dark_theme", true)
    fun setIsDarkTheme(dark: Boolean) { prefs.edit().putBoolean("is_dark_theme", dark).apply() }

    fun getGlossyPolymorphic(): Boolean = prefs.getBoolean("glossy_polymorphic", true)
    fun setGlossyPolymorphic(enabled: Boolean) { prefs.edit().putBoolean("glossy_polymorphic", enabled).apply() }

    fun getThemePaletteId(): String = prefs.getString("theme_palette_id", "AURORA_MIST") ?: "AURORA_MIST"
    fun setThemePaletteId(id: String) { prefs.edit().putString("theme_palette_id", id).apply() }

    // Persists up to 6 user-created DIY Solid/Gradient themes and active DIY theme ID
    fun getCustomDiyThemes(): List<CustomDiyTheme> {
        val raw = prefs.getString("custom_diy_themes_json", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<CustomDiyTheme>>(raw).take(6)
        }.getOrDefault(emptyList())
    }

    fun saveCustomDiyThemes(themes: List<CustomDiyTheme>) {
        val safe = themes.take(6)
        prefs.edit().putString("custom_diy_themes_json", json.encodeToString(safe)).apply()
    }

    fun getActiveDiyThemeId(): String? = prefs.getString("active_diy_theme_id", null)?.takeIf { it.isNotBlank() }
    fun setActiveDiyThemeId(id: String?) {
        if (id.isNullOrBlank()) prefs.edit().remove("active_diy_theme_id").apply()
        else prefs.edit().putString("active_diy_theme_id", id).apply()
    }

    // Persists user choice across Essential, Advanced, and Custom suite modes
    fun getRibbonLayoutMode(): String = prefs.getString("ribbon_layout_mode", "ESSENTIAL") ?: "ESSENTIAL"
    fun setRibbonLayoutMode(mode: String) { prefs.edit().putString("ribbon_layout_mode", mode).apply() }

    // Persists Hybrid Ribbon dock position: TOP (Desktop OfficeSuite) or BOTTOM (Thumb Zone)
    fun getRibbonDockPosition(): RibbonDockPosition =
        RibbonDockPosition.fromId(prefs.getString("ribbon_dock_position", RibbonDockPosition.TOP.name))
    fun setRibbonDockPosition(position: RibbonDockPosition) {
        prefs.edit().putString("ribbon_dock_position", position.name).apply()
    }

    // Persists maximum allowed simultaneous open document tabs (clamped 2..12)
    fun getMaxOpenTabs(): Int = prefs.getInt("max_open_tabs", 6).coerceIn(2, 12)
    fun setMaxOpenTabs(count: Int) {
        prefs.edit().putInt("max_open_tabs", count.coerceIn(2, 12)).apply()
    }

    // Persists background tab sleep / RAM conservation mode
    fun getTabSleepMode(): TabSleepMode =
        TabSleepMode.fromId(prefs.getString("tab_sleep_mode", TabSleepMode.SMART.name))
    fun setTabSleepMode(mode: TabSleepMode) {
        prefs.edit().putString("tab_sleep_mode", mode.name).apply()
    }

    // Persists Smart Auto-Save, custom save interval, tab-switch flush, AI auto-naming, and Default Paper preferences
    fun getAutoSaveEnabled(): Boolean = prefs.getBoolean("auto_save_enabled", true)
    fun setAutoSaveEnabled(enabled: Boolean) { prefs.edit().putBoolean("auto_save_enabled", enabled).apply() }

    fun getShowAiFloatingBubble(): Boolean = prefs.getBoolean("show_ai_floating_bubble", true)
    fun setShowAiFloatingBubble(enabled: Boolean) { prefs.edit().putBoolean("show_ai_floating_bubble", enabled).apply() }

    fun getAutoSaveIntervalSec(): Int = prefs.getInt("auto_save_interval_sec", 1).let {
        if (it in listOf(1, 5, 15, 30)) it else 1
    }
    fun setAutoSaveIntervalSec(seconds: Int) {
        val safe = if (seconds in listOf(1, 5, 15, 30)) seconds else 1
        prefs.edit().putInt("auto_save_interval_sec", safe).apply()
    }

    fun getAutoSaveOnTabSwitch(): Boolean = prefs.getBoolean("auto_save_on_tab_switch", true)
    fun setAutoSaveOnTabSwitch(enabled: Boolean) {
        prefs.edit().putBoolean("auto_save_on_tab_switch", enabled).apply()
    }

    fun getAiAutoNamingEnabled(): Boolean = prefs.getBoolean("ai_auto_naming_enabled", true)
    fun setAiAutoNamingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("ai_auto_naming_enabled", enabled).apply()
    }

    fun getDefaultPaperTheme(): PaperTheme {
        val raw = prefs.getString("default_paper_theme", PaperTheme.CRISP.name)
        return PaperTheme.entries.find { it.name.equals(raw, ignoreCase = true) } ?: PaperTheme.CRISP
    }
    fun setDefaultPaperTheme(theme: PaperTheme) {
        prefs.edit().putString("default_paper_theme", theme.name).apply()
    }

    // Persists spring micro-animations, crystal translucent popups, and tap-again quick menu behavior
    fun getSpringAnimationsEnabled(): Boolean = prefs.getBoolean("spring_animations_enabled", true)
    fun setSpringAnimationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("spring_animations_enabled", enabled).apply()
    }

    fun getGlassPopupsEnabled(): Boolean = prefs.getBoolean("glass_popups_enabled", true)
    fun setGlassPopupsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("glass_popups_enabled", enabled).apply()
    }

    fun getTapAgainContextMenuEnabled(): Boolean = prefs.getBoolean("tap_again_context_menu", true)
    fun setTapAgainContextMenuEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("tap_again_context_menu", enabled).apply()
    }

    fun getExcelDoubleTapToEditEnabled(): Boolean = prefs.getBoolean("excel_double_tap_edit", true)
    fun setExcelDoubleTapToEditEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("excel_double_tap_edit", enabled).apply()
    }

    fun getExcelDoubleTapWindowMs(): Int = prefs.getInt("excel_double_tap_window_ms", 500).coerceIn(100, 1000)
    fun setExcelDoubleTapWindowMs(ms: Int) {
        prefs.edit().putInt("excel_double_tap_window_ms", ms.coerceIn(100, 1000)).apply()
    }

    fun getExcelDelayedTapMs(): Int = prefs.getInt("excel_delayed_tap_ms", 2000).coerceIn(500, 5000)
    fun setExcelDelayedTapMs(ms: Int) {
        prefs.edit().putInt("excel_delayed_tap_ms", ms.coerceIn(500, 5000)).apply()
    }

    // Persists floating fast-scroll slider auto-hide timeout (0 = Off, 1000..10000ms, default 5000ms)
    fun getExcelScrollSliderTimeoutMs(): Int =
        prefs.getInt("excel_scroll_slider_timeout_ms", 5000).let { if (it <= 0) 0 else it.coerceIn(1000, 10000) }
    fun setExcelScrollSliderTimeoutMs(ms: Int) {
        val safe = if (ms <= 0) 0 else ms.coerceIn(1000, 10000)
        prefs.edit().putInt("excel_scroll_slider_timeout_ms", safe).apply()
    }

    // Persists overlay/popup background transparency (10%..90%) and high-contrast overlay text visuals
    fun getOverlayTransparencyPct(): Int = prefs.getInt("overlay_transparency_pct", 22).coerceIn(10, 90)
    fun setOverlayTransparencyPct(pct: Int) {
        prefs.edit().putInt("overlay_transparency_pct", pct.coerceIn(10, 90)).apply()
    }

    // Persists Excel/Sheets row, column & range selection tint opacity (1%..30%, default 7%)
    fun getSelectionTintOpacityPct(): Int = prefs.getInt("selection_tint_opacity_pct", 7).coerceIn(1, 30)
    fun setSelectionTintOpacityPct(pct: Int) {
        prefs.edit().putInt("selection_tint_opacity_pct", pct.coerceIn(1, 30)).apply()
    }

    fun getHighContrastOverlayText(): Boolean = prefs.getBoolean("high_contrast_overlay_text", true)
    fun setHighContrastOverlayText(enabled: Boolean) {
        prefs.edit().putBoolean("high_contrast_overlay_text", enabled).apply()
    }

    // Persists bottom panel height scale preset and optional button toggles
    fun getBottomBarSizePreset(): WsBottomBarSizePreset =
        WsBottomBarSizePreset.fromId(prefs.getString("bottom_bar_size_preset", WsBottomBarSizePreset.NORMAL.name))

    fun setBottomBarSizePreset(preset: WsBottomBarSizePreset) {
        prefs.edit().putString("bottom_bar_size_preset", preset.name).apply()
    }

    fun getBottomPanelConfig(): WsBottomPanelConfig {
        val raw = prefs.getString("bottom_panel_config_json", null) ?: return WsBottomPanelConfig()
        return runCatching { json.decodeFromString<WsBottomPanelConfig>(raw) }.getOrDefault(WsBottomPanelConfig())
    }

    fun setBottomPanelConfig(config: WsBottomPanelConfig) {
        prefs.edit().putString("bottom_panel_config_json", json.encodeToString(config)).apply()
    }

    // Persists user-granted SAF system/SD folder tree URIs for direct File Manager browsing
    fun getMountedTreeUris(): List<String> {
        val raw = prefs.getString("mounted_tree_uris_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun addMountedTreeUri(uriString: String) {
        val current = getMountedTreeUris().toMutableList()
        if (uriString.isNotBlank() && uriString !in current) {
            current.add(uriString)
            prefs.edit().putString("mounted_tree_uris_json", json.encodeToString(current)).apply()
        }
    }

    fun removeMountedTreeUri(uriString: String) {
        val next = getMountedTreeUris().filterNot { it == uriString }
        prefs.edit().putString("mounted_tree_uris_json", json.encodeToString(next)).apply()
    }

    // Reads real device internal storage capacity via StatFs (safe fallback if unavailable)
    fun getDeviceStorageStats(): DeviceStorageStats = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        DeviceStorageStats(totalBytes = total, usedBytes = used, freeBytes = free)
    }.getOrDefault(DeviceStorageStats(totalBytes = 0L, usedBytes = 0L, freeBytes = 0L))

    // Persists independent Word & Excel Ribbon modes (Essential / Pro / Custom) and Custom Pro tool IDs
    fun getWordRibbonConfig(): SuiteRibbonConfig = loadRibbonConfig(
        jsonKey = "word_ribbon_config_json",
        modeKey = "word_ribbon_mode",
        idsKey = "word_ribbon_pro_ids"
    )

    fun setWordRibbonConfig(config: SuiteRibbonConfig) {
        saveRibbonConfig(
            config = config,
            jsonKey = "word_ribbon_config_json",
            modeKey = "word_ribbon_mode",
            idsKey = "word_ribbon_pro_ids"
        )
    }

    fun getExcelRibbonConfig(): SuiteRibbonConfig = loadRibbonConfig(
        jsonKey = "excel_ribbon_config_json",
        modeKey = "excel_ribbon_mode",
        idsKey = "excel_ribbon_pro_ids"
    )

    fun setExcelRibbonConfig(config: SuiteRibbonConfig) {
        saveRibbonConfig(
            config = config,
            jsonKey = "excel_ribbon_config_json",
            modeKey = "excel_ribbon_mode",
            idsKey = "excel_ribbon_pro_ids"
        )
    }

    private fun loadRibbonConfig(jsonKey: String, modeKey: String, idsKey: String): SuiteRibbonConfig {
        val rawJson = prefs.getString(jsonKey, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                return json.decodeFromString<SuiteRibbonConfig>(rawJson)
            } catch (_: Exception) {
                // Fall back to legacy string keys below
            }
        }
        val mode = WorkspaceRibbonMode.fromId(prefs.getString(modeKey, "ESSENTIAL"))
        val raw = prefs.getString(idsKey, "") ?: ""
        val ids = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return SuiteRibbonConfig(mode = mode, enabledProToolIds = ids)
    }

    private fun saveRibbonConfig(config: SuiteRibbonConfig, jsonKey: String, modeKey: String, idsKey: String) {
        val encoded = json.encodeToString(config)
        prefs.edit()
            .putString(jsonKey, encoded)
            .putString(modeKey, config.mode.name)
            .putString(idsKey, config.enabledProToolIds.joinToString(","))
            .apply()
    }

    // Returns the set of pinned file absolute paths stored in SharedPreferences
    fun getPinnedPaths(): Set<String> =
        prefs.getStringSet("pinned_paths", emptySet()) ?: emptySet()

    // Toggles pin/favorite status for any workspace file
    fun togglePin(path: String): Boolean {
        val next = getPinnedPaths().toMutableSet()
        val pinned = if (next.contains(path)) {
            next.remove(path); false
        } else {
            next.add(path); true
        }
        prefs.edit().putStringSet("pinned_paths", next).apply()
        return pinned
    }

    // Persists user-configured max Recent Files display count (5, 10, 15, 25, 50)
    fun getMaxRecentFiles(): Int = prefs.getInt("max_recent_files", 25).let {
        if (it in listOf(5, 10, 15, 25, 50)) it else 25
    }
    fun setMaxRecentFiles(limit: Int) {
        val safe = if (limit in listOf(5, 10, 15, 25, 50)) limit else 25
        prefs.edit().putInt("max_recent_files", safe).apply()
    }

    // Paths removed from the Home Recents feed (files remain safely stored on disk in Folders)
    fun getHiddenRecentPaths(): Set<String> =
        prefs.getStringSet("hidden_recent_paths", emptySet()) ?: emptySet()

    fun hideFromRecents(path: String) {
        val next = getHiddenRecentPaths().toMutableSet()
        if (next.add(path)) prefs.edit().putStringSet("hidden_recent_paths", next).apply()
    }

    fun unhideFromRecents(path: String) {
        val cur = getHiddenRecentPaths()
        if (path in cur) {
            val next = cur.toMutableSet().apply { remove(path) }
            prefs.edit().putStringSet("hidden_recent_paths", next).apply()
        }
    }

    fun clearAllRecents(paths: Collection<String>) {
        if (paths.isEmpty()) return
        val next = getHiddenRecentPaths().toMutableSet().apply { addAll(paths) }
        prefs.edit().putStringSet("hidden_recent_paths", next).apply()
    }

    fun restoreAllRecents() {
        prefs.edit().remove("hidden_recent_paths").apply()
    }

    private fun updatePinnedPathsOnMoveOrRename(oldFile: File, newFile: File) {
        updatePathPrefSetOnMoveOrRename("pinned_paths", oldFile, newFile)
        updatePathPrefSetOnMoveOrRename("hidden_recent_paths", oldFile, newFile)
        updatePathMappingsOnMoveOrRename(oldFile, newFile)
    }

    private fun updatePathPrefSetOnMoveOrRename(key: String, oldFile: File, newFile: File) {
        val current = prefs.getStringSet(key, emptySet()) ?: emptySet()
        if (current.isEmpty()) return
        val oldPath = oldFile.absolutePath
        val newPath = newFile.absolutePath
        val oldPrefix = oldPath + File.separator
        var changed = false
        val updated = current.mapTo(LinkedHashSet()) { p ->
            when {
                p == oldPath -> { changed = true; newPath }
                p.startsWith(oldPrefix) -> { changed = true; newPath + File.separator + p.removePrefix(oldPrefix) }
                else -> p
            }
        }
        if (changed) prefs.edit().putStringSet(key, updated).apply()
    }

    private fun removePinnedPaths(targetFile: File) {
        removePathFromPrefSet("pinned_paths", targetFile)
        removePathFromPrefSet("hidden_recent_paths", targetFile)
        removePathMappings(targetFile)
    }

    private fun removePathFromPrefSet(key: String, targetFile: File) {
        val current = prefs.getStringSet(key, emptySet()) ?: emptySet()
        if (current.isEmpty()) return
        val targetPath = targetFile.absolutePath
        val prefix = targetPath + File.separator
        val updated = current.filterNotTo(LinkedHashSet()) { it == targetPath || it.startsWith(prefix) }
        if (updated.size != current.size) {
            prefs.edit().putStringSet(key, updated).apply()
        }
    }

    // Tracks last-opened epoch ms per file path so reopening bumps Recents without altering disk lastModified / invalidating mmap cache
    private fun getRecentOpenedAtMap(): MutableMap<String, Long> {
        val raw = prefs.getString(PREF_RECENT_OPENED_AT, null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<MutableMap<String, Long>>(raw) }.getOrElse { mutableMapOf() }
    }

    fun markRecentlyOpened(path: String, timestampMs: Long = System.currentTimeMillis()) {
        val map = getRecentOpenedAtMap()
        map[path] = timestampMs
        if (map.size > 200) {
            val trimmed = map.entries.sortedByDescending { it.value }.take(150).associate { it.key to it.value }
            prefs.edit().putString(PREF_RECENT_OPENED_AT, json.encodeToString(trimmed)).apply()
        } else {
            prefs.edit().putString(PREF_RECENT_OPENED_AT, json.encodeToString(map)).apply()
        }
    }

    // Maps original incoming content SHA-256 -> imported workspace absolute path (prevents (2) copies on reopen)
    private fun getImportedHashMap(): MutableMap<String, String> {
        val raw = prefs.getString(PREF_IMPORTED_HASHES, null) ?: return mutableMapOf()
        return runCatching { json.decodeFromString<MutableMap<String, String>>(raw) }.getOrElse { mutableMapOf() }
    }

    private fun recordImportedHash(hash: String, path: String) {
        val map = getImportedHashMap()
        map[hash] = path
        if (map.size > 300) {
            val existingOnly = map.filterValues { File(it).exists() }
            prefs.edit().putString(PREF_IMPORTED_HASHES, json.encodeToString(existingOnly)).apply()
        } else {
            prefs.edit().putString(PREF_IMPORTED_HASHES, json.encodeToString(map)).apply()
        }
    }

    private fun updatePathMappingsOnMoveOrRename(oldFile: File, newFile: File) {
        val oldPath = oldFile.absolutePath
        val newPath = newFile.absolutePath
        val oldPrefix = oldPath + File.separator
        val opened = getRecentOpenedAtMap()
        var openedChanged = false
        val nextOpened = mutableMapOf<String, Long>()
        opened.forEach { (k, v) ->
            when {
                k == oldPath -> { nextOpened[newPath] = v; openedChanged = true }
                k.startsWith(oldPrefix) -> { nextOpened[newPath + File.separator + k.removePrefix(oldPrefix)] = v; openedChanged = true }
                else -> nextOpened[k] = v
            }
        }
        val hashes = getImportedHashMap()
        var hashChanged = false
        val nextHashes = mutableMapOf<String, String>()
        hashes.forEach { (h, p) ->
            when {
                p == oldPath -> { nextHashes[h] = newPath; hashChanged = true }
                p.startsWith(oldPrefix) -> { nextHashes[h] = newPath + File.separator + p.removePrefix(oldPrefix); hashChanged = true }
                else -> nextHashes[h] = p
            }
        }
        if (openedChanged || hashChanged) {
            prefs.edit().apply {
                if (openedChanged) putString(PREF_RECENT_OPENED_AT, json.encodeToString(nextOpened))
                if (hashChanged) putString(PREF_IMPORTED_HASHES, json.encodeToString(nextHashes))
            }.apply()
        }
    }

    private fun removePathMappings(targetFile: File) {
        val targetPath = targetFile.absolutePath
        val prefix = targetPath + File.separator
        val opened = getRecentOpenedAtMap()
        val nextOpened = opened.filterKeys { it != targetPath && !it.startsWith(prefix) }
        val hashes = getImportedHashMap()
        val nextHashes = hashes.filterValues { it != targetPath && !it.startsWith(prefix) }
        if (nextOpened.size != opened.size || nextHashes.size != hashes.size) {
            prefs.edit().apply {
                if (nextOpened.size != opened.size) putString(PREF_RECENT_OPENED_AT, json.encodeToString(nextOpened))
                if (nextHashes.size != hashes.size) putString(PREF_IMPORTED_HASHES, json.encodeToString(nextHashes))
            }.apply()
        }
    }

    // Computes total app cache bytes on disk (mmap snapshots, media cache, export temp files, and SQLite parse DB) without blocking threads.
    fun computeCacheBytes(): Long {
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            if (dir.isFile) return dir.length()
            var sum = 0L
            dir.listFiles()?.forEach { sum += dirSize(it) }
            return sum
        }
        val fsCache = dirSize(context.cacheDir)
        val roomCache = runCatching {
            val dbFile = context.getDatabasePath("shree_office_cache.db") ?: return@runCatching 0L
            val wal = File(dbFile.absolutePath + "-wal")
            val shm = File(dbFile.absolutePath + "-shm")
            (if (dbFile.exists()) dbFile.length() else 0L) +
                (if (wal.exists()) wal.length() else 0L) +
                (if (shm.exists()) shm.length() else 0L)
        }.getOrDefault(0L)
        return fsCache + roomCache
    }

    // Computes full StorageBreakdown from a list of all workspace FileEntry items.
    fun computeStorageBreakdown(allFiles: List<FileEntry>): StorageBreakdown {
        var docs = 0L
        var sheets = 0L
        var slides = 0L
        var pdfs = 0L
        for (entry in allFiles) {
            when (entry.type) {
                OfficeFileType.DOC -> docs += entry.sizeBytes
                OfficeFileType.SHEET -> sheets += entry.sizeBytes
                OfficeFileType.SLIDE -> slides += entry.sizeBytes
                OfficeFileType.PDF -> pdfs += entry.sizeBytes
                null -> Unit
            }
        }
        return StorageBreakdown(
            docsBytes = docs,
            sheetsBytes = sheets,
            slidesBytes = slides,
            pdfsBytes = pdfs,
            cacheBytes = computeCacheBytes(),
            totalFilesCount = allFiles.size
        )
    }

    // Clears mmap snapshots, Room parse cache asynchronously, DOCX media temp cache, and share export cache; returns freed bytes.
    fun clearAllCaches(): Long {
        val before = computeCacheBytes()
        runCatching { snapshotCache.clearAll() }
        // Run Room cache eviction on application scope instead of blocking calling thread with runBlocking.
        ShreeOfficeApplication.appScope.launch {
            runCatching { cacheRepository.clearAll() }
        }
        listOf("docx_media", "exports", "pdf_cache").forEach { sub ->
            runCatching { File(context.cacheDir, sub).deleteRecursively() }
        }
        val after = computeCacheBytes()
        return (before - after).coerceAtLeast(0L)
    }

    // Lists all office files recursively across all folders sorted by most recently opened/modified, deduplicating identical duplicate copies in Recents
    fun listAllRecentFiles(): List<FileEntry> {
        val pinned = getPinnedPaths()
        val openedAt = getRecentOpenedAtMap()
        val result = mutableListOf<FileEntry>()
        fun walk(dir: File, rel: String) {
            dir.listFiles()?.forEach { f ->
                if (f.isDirectory) {
                    val sub = if (rel.isEmpty()) f.name else "$rel/${f.name}"
                    walk(f, sub)
                } else {
                    val type = OfficeFileType.fromExtension(f.extension) ?: return@forEach
                    val effectiveTs = maxOf(f.lastModified(), openedAt[f.absolutePath] ?: 0L)
                    result.add(
                        FileEntry(
                            path = f.absolutePath,
                            name = f.name,
                            title = f.nameWithoutExtension,
                            relativeFolder = rel.ifEmpty { "My Files" },
                            isFolder = false,
                            type = type,
                            sizeBytes = f.length(),
                            lastModified = effectiveTs,
                            isPinned = f.absolutePath in pinned
                        )
                    )
                }
            }
        }
        walk(workspaceRoot, "")
        val sorted = result.sortedWith(compareByDescending<FileEntry> { it.isPinned }.thenByDescending { it.lastModified })
        return ImportDedupeHelper.deduplicateRecentEntries(sorted) { entry ->
            cachedSha256(File(entry.path))
        }
    }

    // Lists folders and files directly inside a specific relative folder path in the File Manager
    fun listFolderContents(relativeFolder: String): List<FileEntry> {
        val pinned = getPinnedPaths()
        val dir = resolveFolder(relativeFolder)
        val entries = dir.listFiles()?.mapNotNull { f ->
            if (f.isDirectory) {
                FileEntry(
                    path = f.absolutePath,
                    name = f.name,
                    title = f.name,
                    relativeFolder = relativeFolder,
                    isFolder = true,
                    lastModified = f.lastModified(),
                    childCount = f.listFiles()?.size ?: 0
                )
            } else {
                val type = OfficeFileType.fromExtension(f.extension) ?: return@mapNotNull null
                FileEntry(
                    path = f.absolutePath,
                    name = f.name,
                    title = f.nameWithoutExtension,
                    relativeFolder = relativeFolder.ifEmpty { "My Files" },
                    isFolder = false,
                    type = type,
                    sizeBytes = f.length(),
                    lastModified = f.lastModified(),
                    isPinned = f.absolutePath in pinned
                )
            }
        } ?: emptyList()
        return entries.sortedWith(compareByDescending<FileEntry> { it.isFolder }.thenByDescending { it.lastModified })
    }

    // Resolves a relative folder path safely inside workspaceRoot using canonical boundary checks
    fun resolveFolder(relativeFolder: String): File {
        val rootCanonical = workspaceRoot.canonicalFile
        val segments = relativeFolder
            .replace('\\', '/')
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
        val candidate = if (segments.isEmpty()) rootCanonical else File(rootCanonical, segments.joinToString(File.separator)).canonicalFile
        val inside = candidate.path == rootCanonical.path || candidate.path.startsWith(rootCanonical.path + File.separator)
        val target = if (inside) candidate else rootCanonical
        if (!target.exists()) target.mkdirs()
        return target
    }

    private fun isInsideWorkspace(file: File): Boolean {
        val rootCanonical = workspaceRoot.canonicalFile
        val targetCanonical = file.canonicalFile
        return targetCanonical.path == rootCanonical.path ||
            targetCanonical.path.startsWith(rootCanonical.path + File.separator)
    }

    // Creates a new subfolder inside the current File Manager folder
    fun createFolder(parentRelativeFolder: String, folderName: String): Boolean {
        val safe = sanitizeName(folderName).ifBlank { "New Folder" }
        val dir = File(resolveFolder(parentRelativeFolder), safe)
        return dir.mkdirs()
    }

    // Returns the smallest available formal default title in the folder (Document 1, Book 1, Presentation 1)
    private fun nextDefaultTitle(dir: File, type: OfficeFileType): String {
        val prefix = when (type) {
            OfficeFileType.DOC -> "Document"
            OfficeFileType.SHEET -> "Book"
            OfficeFileType.SLIDE -> "Presentation"
            OfficeFileType.PDF -> "Document"
        }
        var n = 1
        while (File(dir, "$prefix $n.${type.nativeExt}").exists()) {
            n++
        }
        return "$prefix $n"
    }

    // Creates a new Doc, Sheet, or Slide file from any template ID inside the target folder
    fun createFile(
        title: String,
        type: OfficeFileType,
        templateId: String = "",
        relativeFolder: String = ""
    ): FileEntry {
        val dir = resolveFolder(relativeFolder)
        val sanitized = sanitizeName(title)
        val base = sanitized.ifBlank { nextDefaultTitle(dir, type) }
        var candidate = File(dir, "$base.${type.nativeExt}")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base ($suffix).${type.nativeExt}")
            suffix++
        }
        when (type) {
            OfficeFileType.DOC -> saveDoc(candidate, OfficeTemplates.createDoc(templateId))
            OfficeFileType.SHEET -> saveSheet(candidate, OfficeTemplates.createSheet(templateId))
            OfficeFileType.SLIDE -> saveSlideDeck(candidate, OfficeTemplates.createSlideDeck(templateId))
            OfficeFileType.PDF -> candidate.createNewFile()
        }
        return toFileEntry(candidate, relativeFolder)
    }

    // Saves a generated SlideDeck (e.g., from Word -> Slides Auto-Deck) as a new presentation file
    fun createCustomSlideDeckFile(
        title: String,
        deck: SlideDeck,
        relativeFolder: String = ""
    ): FileEntry {
        val dir = resolveFolder(relativeFolder)
        val base = sanitizeName(title).ifBlank { nextDefaultTitle(dir, OfficeFileType.SLIDE) }
        var candidate = File(dir, "$base.${OfficeFileType.SLIDE.nativeExt}")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base ($suffix).${OfficeFileType.SLIDE.nativeExt}")
            suffix++
        }
        saveSlideDeck(candidate, deck)
        return toFileEntry(candidate, relativeFolder)
    }

    // Renames a file or folder inside the File Manager
    fun renameEntry(path: String, newTitle: String): FileEntry? {
        val src = File(path)
        if (!src.exists() || !isInsideWorkspace(src)) return null
        val safe = sanitizeName(newTitle).ifBlank { return null }
        val dst = if (src.isDirectory) File(src.parentFile, safe) else File(src.parentFile, "$safe.${src.extension}")
        if (!isInsideWorkspace(dst) || dst.exists()) return null
        if (src.renameTo(dst)) {
            updatePinnedPathsOnMoveOrRename(src, dst)
            return toFileEntry(dst, relativeFolderOf(dst))
        }
        return null
    }

    // Renames a file using an automatically generated title, appending a numeric suffix if another file holds the same name
    fun renameEntryUnique(path: String, preferredTitle: String): FileEntry? {
        val src = File(path)
        if (!src.exists() || src.isDirectory || !isInsideWorkspace(src)) return null
        val base = sanitizeName(preferredTitle).ifBlank { return null }
        var candidate = File(src.parentFile, "$base.${src.extension}")
        if (candidate.absolutePath == src.absolutePath) return toFileEntry(src, relativeFolderOf(src))
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(src.parentFile, "${base}_$suffix.${src.extension}")
            suffix++
        }
        if (!isInsideWorkspace(candidate)) return null
        if (src.renameTo(candidate)) {
            updatePinnedPathsOnMoveOrRename(src, candidate)
            return toFileEntry(candidate, relativeFolderOf(candidate))
        }
        return null
    }

    // Duplicates an existing office file in the same directory
    fun duplicateFile(path: String): FileEntry? {
        val src = File(path)
        if (!src.exists() || src.isDirectory || !isInsideWorkspace(src)) return null
        var copy = File(src.parentFile, "${src.nameWithoutExtension} Copy.${src.extension}")
        var n = 2
        while (copy.exists()) {
            copy = File(src.parentFile, "${src.nameWithoutExtension} Copy $n.${src.extension}")
            n++
        }
        src.copyTo(copy, overwrite = false)
        return toFileEntry(copy, relativeFolderOf(copy))
    }

    // Moves a file to another relative folder inside workspaceRoot
    fun moveFile(path: String, targetRelativeFolder: String): Boolean {
        val src = File(path)
        if (!src.exists() || src.isDirectory || !isInsideWorkspace(src)) return false
        val dst = File(resolveFolder(targetRelativeFolder), src.name)
        if (!isInsideWorkspace(dst) || dst.exists()) return false
        val moved = src.renameTo(dst)
        if (moved) {
            updatePinnedPathsOnMoveOrRename(src, dst)
        }
        return moved
    }

    // Moves a file into targetRelativeFolder with auto-unique suffixing (used by Save As folder sync)
    fun moveFileUnique(path: String, targetRelativeFolder: String): FileEntry? {
        val src = File(path)
        if (!src.exists() || src.isDirectory || !isInsideWorkspace(src)) return null
        val targetDir = resolveFolder(targetRelativeFolder)
        val srcCanonical = src.canonicalFile
        val sameDir = src.parentFile?.canonicalFile == targetDir.canonicalFile
        if (sameDir) return toFileEntry(srcCanonical, targetRelativeFolder)
        val baseName = src.nameWithoutExtension
        val ext = src.extension
        var dst = File(targetDir, src.name)
        var idx = 2
        while (dst.exists()) {
            val candidateName = if (ext.isNotEmpty()) "$baseName ($idx).$ext" else "$baseName ($idx)"
            dst = File(targetDir, candidateName)
            idx++
        }
        if (!isInsideWorkspace(dst)) return null
        val moved = src.renameTo(dst)
        if (moved) {
            updatePinnedPathsOnMoveOrRename(src, dst)
            return toFileEntry(dst, targetRelativeFolder)
        }
        return null
    }

    // Deletes a file or recursively deletes a folder inside workspaceRoot (never deletes workspaceRoot itself)
    fun deleteEntry(path: String): Boolean {
        val f = File(path)
        if (!isInsideWorkspace(f) || f.canonicalFile == workspaceRoot.canonicalFile) return false
        val deleted = if (f.isDirectory) f.deleteRecursively() else f.delete()
        if (deleted) {
            removePinnedPaths(f)
        }
        return deleted
    }

    // Permanently deletes all user files and subfolders inside workspaceRoot while keeping workspaceRoot intact
    fun deleteAllWorkspaceFiles(): Int {
        var count = 0
        fun countFiles(f: File): Int {
            if (!f.exists()) return 0
            if (!f.isDirectory) return 1
            return f.listFiles()?.sumOf { countFiles(it) } ?: 0
        }
        workspaceRoot.listFiles()?.forEach { child ->
            val filesHere = countFiles(child)
            val removed = if (child.isDirectory) child.deleteRecursively() else child.delete()
            if (removed) count += filesHere.coerceAtLeast(1)
        }
        prefs.edit()
            .remove("pinned_paths")
            .remove("hidden_recent_paths")
            .remove(PREF_RECENT_OPENED_AT)
            .remove(PREF_IMPORTED_HASHES)
            .apply()
        return count
    }

    // Lists all available folders (relative paths) for the Move-to-Folder dialog
    fun listAllFolders(): List<String> {
        val out = mutableListOf("")
        fun walk(dir: File, rel: String) {
            dir.listFiles()?.filter { it.isDirectory }?.forEach { sub ->
                val next = if (rel.isEmpty()) sub.name else "$rel/${sub.name}"
                out.add(next)
                walk(sub, next)
            }
        }
        walk(workspaceRoot, "")
        return out
    }

    // ========================================================================
    // SERIALIZATION (LOAD & SAVE NATIVE DOC / SHEET / SLIDE FILES)
    // ========================================================================

    // Persists a DocDocument unless it originated from a failed parse (protects original DOCX on disk)
    fun saveDoc(file: File, doc: DocDocument) {
        if (doc.hasLoadError) return
        if (file.extension.equals("docx", ignoreCase = true)) {
            OoxmlEngine.exportDocx(doc, file)
            snapshotCache.putDoc(file, doc)
            cacheScope.launch { cacheRepository.putDoc(file, doc) }
        } else {
            file.writeText(json.encodeToString(doc))
        }
    }

    // Loads a .docx or legacy document; checks mmap snapshot first, then streams ZipFile without runBlocking deadlocks.
    fun loadDoc(file: File): DocDocument {
        if (!file.exists()) return DocDocument()
        if (file.extension.equals("docx", ignoreCase = true)) {
            snapshotCache.getFreshDoc(file)?.let { return it }
            return try {
                val mediaCache = File(context.cacheDir, "docx_media")
                val parsed = OoxmlEngine.importDocx(file, mediaCache)
                if (!parsed.hasLoadError) {
                    cacheScope.launch {
                        snapshotCache.putDoc(file, parsed)
                        cacheRepository.putDoc(file, parsed)
                    }
                }
                parsed
            } catch (_: Exception) {
                DocDocument(
                    blocks = listOf(DocBlock(text = "Unable to parse ${file.name}. Opened in read-only recovery mode.")),
                    isReadOnly = true,
                    hasLoadError = true
                )
            }
        }
        val raw = file.readText()
        return try {
            json.decodeFromString<DocDocument>(raw)
        } catch (_: Exception) {
            // Backward compatibility with legacy plain-text .omni files
            val blocks = raw.split("\n").map { DocBlock(text = it) }.ifEmpty { listOf(DocBlock()) }
            DocDocument(blocks = blocks)
        }
    }

    // Progressive loader: returns mmap/Room cache in a single instant chunk, or streams .docx page 1 first
    fun loadDocProgressive(
        file: File,
        initialBatchSize: Int = 60,
        chunkSize: Int = 80
    ): Flow<DocxLoadChunk> = flow {
        if (!file.exists()) {
            emit(DocxLoadChunk(DocDocument(), isComplete = true, loadedBlocks = 0))
            return@flow
        }
        if (!file.extension.equals("docx", ignoreCase = true)) {
            val loaded = loadDoc(file)
            emit(DocxLoadChunk(loaded, isComplete = true, loadedBlocks = loaded.blocks.size))
            return@flow
        }
        snapshotCache.getFreshDoc(file)?.let { snap ->
            emit(DocxLoadChunk(snap, isComplete = true, loadedBlocks = snap.blocks.size))
            return@flow
        }
        val roomCached = runCatching { cacheRepository.getFreshDoc(file) }.getOrNull()
        if (roomCached != null) {
            cacheScope.launch { snapshotCache.putDoc(file, roomCached) }
            emit(DocxLoadChunk(roomCached, isComplete = true, loadedBlocks = roomCached.blocks.size))
            return@flow
        }
        try {
            val mediaCache = File(context.cacheDir, "docx_media")
            OoxmlEngine.importDocxProgressive(file, mediaCache, initialBatchSize, chunkSize).collect { chunk ->
                if (chunk.isComplete && !chunk.document.hasLoadError) {
                    cacheScope.launch {
                        snapshotCache.putDoc(file, chunk.document)
                        cacheRepository.putDoc(file, chunk.document)
                    }
                }
                emit(chunk)
            }
        } catch (_: Exception) {
            val recovery = DocDocument(
                blocks = listOf(DocBlock(text = "Unable to parse ${file.name}. Opened in read-only recovery mode.")),
                isReadOnly = true,
                hasLoadError = true
            )
            emit(DocxLoadChunk(recovery, isComplete = true, loadedBlocks = recovery.blocks.size))
        }
    }.flowOn(Dispatchers.IO)

    fun saveSheet(file: File, workbook: SheetWorkbook) {
        if (file.extension.equals("xlsx", ignoreCase = true)) {
            OoxmlEngine.exportXlsx(workbook, file)
            snapshotCache.putSheet(file, workbook)
            cacheScope.launch { cacheRepository.putSheetChunked(file, workbook) }
        } else {
            file.writeText(json.encodeToString(workbook))
            cacheScope.launch { cacheRepository.putSheetChunked(file, workbook) }
        }
    }

    // Progressive lazy loader for spreadsheets:
    // 1) Room chunked cache hit emits top ~350 cells of active sheet in ~3ms, then streams remaining chunks in background
    // 2) Fallback mmap cache or OOXML progressive parser emits initial chunk immediately, then chunks to Room in background
    fun loadSheetProgressive(
        file: File,
        initialCellBatch: Int = 350,
        chunkCellBatch: Int = 600
    ): Flow<SheetLoadChunk> = flow {
        if (!file.exists()) {
            emit(SheetLoadChunk(SheetWorkbook(), isComplete = true, loadedCells = 0, isInitialChunk = true))
            return@flow
        }

        // Step 1: Room chunked cache (fast initial row slice + background chunk streaming)
        val roomInitial = runCatching { cacheRepository.loadSheetInitialChunk(file) }.getOrNull()
        if (roomInitial != null && roomInitial.workbook.sheets.isNotEmpty()) {
            emit(roomInitial)
            if (!roomInitial.isComplete) {
                cacheRepository.streamRemainingSheetChunks(file, roomInitial).collect { nextChunk ->
                    emit(nextChunk)
                }
            }
            return@flow
        }

        // Step 2: Native non-OOXML JSON workbook fallback
        if (!file.extension.equals("xlsx", ignoreCase = true)) {
            val loaded = loadSheet(file)
            val totalCells = loaded.sheets.sumOf { it.cells.size }
            emit(SheetLoadChunk(loaded, isComplete = true, loadedCells = totalCells, isInitialChunk = true))
            if (loaded.sheets.isNotEmpty() && totalCells > 0) {
                cacheScope.launch { cacheRepository.putSheetChunked(file, loaded) }
            }
            return@flow
        }

        // Step 3: Warm mmap snapshot fallback -> emit fast then backfill Room chunks in background
        snapshotCache.getFreshSheet(file)?.takeIf { it.sheets.isNotEmpty() }?.let { snap ->
            val totalCells = snap.sheets.sumOf { it.cells.size }
            emit(SheetLoadChunk(snap, isComplete = true, loadedCells = totalCells, isInitialChunk = true))
            cacheScope.launch { cacheRepository.putSheetChunked(file, snap) }
            return@flow
        }

        // Step 4: Cold .xlsx open -> progressive OOXML chunk stream + background Room chunk indexing
        try {
            OoxmlEngine.importXlsxProgressive(file, initialCellBatch, chunkCellBatch).collect { chunk ->
                if (chunk.isComplete && chunk.workbook.sheets.isNotEmpty()) {
                    cacheScope.launch {
                        cacheRepository.putSheetChunked(file, chunk.workbook)
                        snapshotCache.putSheet(file, chunk.workbook)
                    }
                }
                emit(chunk)
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            CrashLogger.recordThrowable(oom, isFatal = false, tag = "LoadSheetProgressiveOOM")
            emit(SheetLoadChunk(SheetWorkbook(), isComplete = true, loadedCells = 0, isInitialChunk = true))
        } catch (t: Throwable) {
            CrashLogger.recordThrowable(t, isFatal = false, tag = "LoadSheetProgressive")
            emit(SheetLoadChunk(SheetWorkbook(), isComplete = true, loadedCells = 0, isInitialChunk = true))
        }
    }.flowOn(Dispatchers.IO)

    // Observes live Room cache sync status, chunk count, and cached timestamp for a file path
    fun observeFileSyncState(filePath: String): Flow<RoomCacheSyncState> =
        cacheRepository.observeFileSyncState(filePath)

    // Lazy viewport cell loader backed by Room row-indexed chunks
    suspend fun loadSheetCellWindow(
        file: File,
        sheetIndex: Int,
        startRow: Int,
        endRow: Int
    ): Map<String, SheetCell> = cacheRepository.loadSheetCellWindow(file, sheetIndex, startRow, endRow)

    // Synchronous full-workbook loader (for export/share/non-streaming callers); checks mmap cache, then Room/OOXML.
    fun loadSheet(file: File): SheetWorkbook {
        if (!file.exists()) return SheetWorkbook()
        if (file.extension.equals("xlsx", ignoreCase = true)) {
            snapshotCache.getFreshSheet(file)?.takeIf { it.sheets.isNotEmpty() }?.let { return it }
            return try {
                val parsed = OoxmlEngine.importXlsx(file)
                if (parsed.sheets.isNotEmpty()) {
                    cacheScope.launch {
                        snapshotCache.putSheet(file, parsed)
                        cacheRepository.putSheetChunked(file, parsed)
                    }
                }
                parsed
            } catch (oom: OutOfMemoryError) {
                CrashLogger.recordThrowable(oom, isFatal = false, tag = "LoadSheetOOM")
                SheetWorkbook()
            } catch (t: Throwable) {
                CrashLogger.recordThrowable(t, isFatal = false, tag = "LoadSheet")
                SheetWorkbook()
            }
        }
        return try {
            json.decodeFromString<SheetWorkbook>(file.readText()).let {
                if (it.sheets.isEmpty()) SheetWorkbook() else it
            }
        } catch (t: Throwable) {
            CrashLogger.recordThrowable(t, isFatal = false, tag = "LoadSheetJson")
            SheetWorkbook()
        }
    }

    fun saveSlideDeck(file: File, deck: SlideDeck) {
        if (file.extension.equals("pptx", ignoreCase = true)) {
            OoxmlEngine.exportPptx(deck, file)
        } else {
            file.writeText(json.encodeToString(deck))
        }
    }

    fun loadSlideDeck(file: File): SlideDeck {
        if (!file.exists()) return OfficeTemplates.createSlideDeck("ppt_blank")
        if (file.extension.equals("pptx", ignoreCase = true)) {
            return try {
                file.inputStream().use { OoxmlEngine.importPptx(it) }
            } catch (_: Exception) {
                OfficeTemplates.createSlideDeck("ppt_blank")
            }
        }
        return try {
            json.decodeFromString<SlideDeck>(file.readText())
        } catch (_: Exception) {
            OfficeTemplates.createSlideDeck("ppt_blank")
        }
    }

    // ========================================================================
    // IMPORT VIA ANDROID SAF (ZERO BROAD STORAGE PERMISSIONS) & EXPORT/SHARE
    // ========================================================================

    // Resolves a fast display-name and file-type hint for external Open With loading UI before streaming starts
    fun queryDisplayNameHint(uri: Uri): Pair<String, OfficeFileType?> {
        val rawName = runCatching { queryDisplayName(uri) }.getOrNull().orEmpty()
        val mime = runCatching { context.contentResolver.getType(uri)?.lowercase() }.getOrNull().orEmpty()
        var ext = rawName.substringAfterLast('.', "").lowercase()
        if (ext.isBlank() || OfficeFileType.fromExtension(ext) == null) {
            ext = inferExtensionFromMime(mime, ext)
        }
        val title = rawName.substringBeforeLast('.').takeIf { it.isNotBlank() }?.let {
            ImportDedupeHelper.stripDuplicateSuffix(sanitizeName(it))
        }.orEmpty()
        return title to OfficeFileType.fromExtension(ext)
    }

    private fun inferExtensionFromMime(mime: String, fallback: String): String = when {
        mime.contains("pdf") -> "pdf"
        mime.contains("spreadsheetml") || mime.contains("ms-excel") || mime.contains("x-excel") -> "xlsx"
        mime.contains("csv") || mime.contains("comma-separated") -> "csv"
        mime.contains("tab-separated") -> "tsv"
        mime.contains("wordprocessingml") || mime.contains("msword") -> "docx"
        mime.contains("presentationml") || mime.contains("ms-powerpoint") -> "pptx"
        mime.contains("text/") -> "txt"
        else -> fallback
    }

    // Finds an already-imported workspace file matching the incoming content hash or identical size+SHA-256 across all folders
    private fun findMatchingFileByHash(
        preferredDir: File,
        baseTitle: String,
        ext: String,
        targetSize: Long,
        targetHash: String
    ): File? {
        // 1. O(1) lookup from persistent incoming-content SHA-256 index (handles re-exported/legacy/renamed files too)
        getImportedHashMap()[targetHash]?.let { cachedPath ->
            val f = File(cachedPath)
            if (f.exists() && f.isFile && isInsideWorkspace(f)) return f
        }

        // 2. Fallback scan of existing workspace files with matching byte size & extension (handles pre-existing files imported before hash index)
        val normalizedTarget = ImportDedupeHelper.stripDuplicateSuffix(baseTitle).lowercase()
        val sameSizeCandidates = mutableListOf<File>()
        fun collect(dir: File) {
            dir.listFiles()?.forEach { f ->
                if (f.isDirectory) {
                    collect(f)
                } else if (f.isFile && f.extension.equals(ext, ignoreCase = true) && f.length() == targetSize) {
                    sameSizeCandidates.add(f)
                }
            }
        }
        collect(workspaceRoot)
        // Prioritize files in preferredDir and files sharing the normalized base title (e.g. "List" vs "List (2)")
        val ordered = sameSizeCandidates.sortedWith(
            compareByDescending<File> { it.parentFile?.absolutePath == preferredDir.absolutePath }
                .thenByDescending { ImportDedupeHelper.stripDuplicateSuffix(it.nameWithoutExtension).lowercase() == normalizedTarget }
                .thenBy { it.nameWithoutExtension.length }
        )
        val matched = ordered.firstOrNull { candidate ->
            cachedSha256(candidate) == targetHash
        }
        if (matched != null) {
            recordImportedHash(targetHash, matched.absolutePath)
        }
        return matched
    }

    private fun nextUniqueImportFile(dir: File, baseTitle: String, ext: String): File {
        var candidate = File(dir, "$baseTitle.$ext")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(dir, "$baseTitle ($suffix).$ext")
            suffix++
        }
        return candidate
    }

    private fun moveTempFileAtomically(tempFile: File, target: File) {
        try {
            if (!tempFile.renameTo(target)) {
                tempFile.inputStream().use { input ->
                    BufferedOutputStream(target.outputStream(), 32 * 1024).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                }
                tempFile.delete()
            }
        } catch (t: Throwable) {
            tempFile.delete()
            target.delete()
            throw t
        }
    }

    // Streams an external URI to a staged temp file while hashing in a single 32KB pass (zero full-file heap allocation)
    private fun streamUriToTempAndHash(uri: Uri): Pair<File, String>? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val stagingDir = File(context.cacheDir, "import_staging").apply { if (!exists()) mkdirs() }
        val tempFile = File.createTempFile("incoming_", ".tmp", stagingDir)
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32 * 1024)
        try {
            stream.use { input ->
                BufferedOutputStream(tempFile.outputStream(), 32 * 1024).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            return tempFile to hex
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    // Imports an external .pdf, .docx, .xlsx, .pptx, .csv, .tsv, .rtf, or .txt URI into the local Shree Office workspace
    // Streams directly to disk with single-pass SHA-256 deduplication so large files never stall GC or duplicate in Recents.
    fun importFromUri(uri: Uri, targetRelativeFolder: String = ""): FileEntry? {
        val rawName = queryDisplayName(uri) ?: "Imported_${System.currentTimeMillis() % 1000}"
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        var ext = rawName.substringAfterLast('.', "").lowercase()
        if (ext.isBlank() || OfficeFileType.fromExtension(ext) == null) {
            ext = inferExtensionFromMime(mime, ext)
        }
        val cleanBase = ImportDedupeHelper.stripDuplicateSuffix(sanitizeName(rawName.substringBeforeLast('.')))
            .ifBlank { "Imported_${System.currentTimeMillis() % 1000}" }
        val dir = resolveFolder(targetRelativeFolder)

        val (tempFile, incomingHash) = streamUriToTempAndHash(uri) ?: return null
        val fileSize = tempFile.length()

        try {
            // Reuse existing workspace entry immediately whenever identical file content was already imported
            findMatchingFileByHash(dir, cleanBase, ext, fileSize, incomingHash)?.let { existing ->
                tempFile.delete()
                val rel = relativeFolderOf(existing)
                markRecentlyOpened(existing.absolutePath)
                return toFileEntry(existing, rel)
            }
            // Also check native-extension matches for converted formats (e.g., .xls/.csv -> .xlsx, .doc -> .docx, .ppt/.txt -> .pptx/.docx)
            getImportedHashMap()[incomingHash]?.let { cachedPath ->
                val f = File(cachedPath)
                if (f.exists() && f.isFile && isInsideWorkspace(f)) {
                    tempFile.delete()
                    markRecentlyOpened(f.absolutePath)
                    return toFileEntry(f, relativeFolderOf(f))
                }
            }

            return when (ext) {
                "pdf", "docx", "xlsx", "pptx" -> {
                    // Move staged file directly into workspace (preserves 100% fidelity and eliminates redundant re-export lag)
                    val candidate = nextUniqueImportFile(dir, cleanBase, ext)
                    moveTempFileAtomically(tempFile, candidate)
                    fileHashMemo[candidate.absolutePath] = Triple(candidate.length(), candidate.lastModified(), incomingHash)
                    recordImportedHash(incomingHash, candidate.absolutePath)
                    markRecentlyOpened(candidate.absolutePath)
                    toFileEntry(candidate, targetRelativeFolder)
                }
                "doc" -> {
                    val bytes = tempFile.readBytes()
                    val doc = if (isOle2CompoundFile(bytes)) {
                        shree.office.engine.LegacyOle2Reader.parseDoc(bytes, rawName)
                    } else {
                        try {
                            val mediaCache = File(context.cacheDir, "docx_media")
                            OoxmlEngine.importDocx(ByteArrayInputStream(bytes), mediaCache)
                        } catch (_: Exception) {
                            DocDocument(blocks = listOf(DocBlock(text = "Imported file: $rawName")))
                        }
                    }
                    val entry = createFile(cleanBase, OfficeFileType.DOC, relativeFolder = targetRelativeFolder)
                    saveDoc(File(entry.path), doc)
                    recordImportedHash(incomingHash, entry.path)
                    markRecentlyOpened(entry.path)
                    entry
                }
                "xls" -> {
                    val bytes = tempFile.readBytes()
                    val wb = if (isOle2CompoundFile(bytes)) {
                        shree.office.engine.LegacyOle2Reader.parseXls(bytes, rawName)
                    } else {
                        try {
                            OoxmlEngine.importXlsx(ByteArrayInputStream(bytes))
                        } catch (_: Exception) {
                            SheetWorkbook()
                        }
                    }
                    val entry = createFile(cleanBase, OfficeFileType.SHEET, relativeFolder = targetRelativeFolder)
                    saveSheet(File(entry.path), wb)
                    recordImportedHash(incomingHash, entry.path)
                    markRecentlyOpened(entry.path)
                    entry
                }
                "csv", "tsv" -> {
                    val wb = tempFile.inputStream().use { OoxmlEngine.importCsv(it, cleanBase) }
                    val entry = createFile(cleanBase, OfficeFileType.SHEET, relativeFolder = targetRelativeFolder)
                    saveSheet(File(entry.path), wb)
                    recordImportedHash(incomingHash, entry.path)
                    markRecentlyOpened(entry.path)
                    entry
                }
                "ppt" -> {
                    val bytes = tempFile.readBytes()
                    val deck = if (isOle2CompoundFile(bytes)) {
                        shree.office.engine.LegacyOle2Reader.parsePpt(bytes, rawName, cleanBase)
                    } else {
                        try {
                            OoxmlEngine.importPptx(ByteArrayInputStream(bytes))
                        } catch (_: Exception) {
                            OfficeTemplates.createSlideDeck("ppt_blank")
                        }
                    }
                    val entry = createFile(cleanBase, OfficeFileType.SLIDE, relativeFolder = targetRelativeFolder)
                    saveSlideDeck(File(entry.path), deck)
                    recordImportedHash(incomingHash, entry.path)
                    markRecentlyOpened(entry.path)
                    entry
                }
                else -> {
                    val txt = tempFile.readText(Charsets.UTF_8)
                    val doc = DocDocument(blocks = txt.lines().map { DocBlock(text = it) }.ifEmpty { listOf(DocBlock()) })
                    val entry = createFile(cleanBase, OfficeFileType.DOC, relativeFolder = targetRelativeFolder)
                    saveDoc(File(entry.path), doc)
                    recordImportedHash(incomingHash, entry.path)
                    markRecentlyOpened(entry.path)
                    entry
                }
            }
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    // Detects Microsoft Compound Binary File (OLE2) magic bytes: D0 CF 11 E0 A1 B1 1A E1.
    private fun isOle2CompoundFile(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val magic = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A.toByte(), 0xE1.toByte()
        )
        return magic.indices.all { bytes[it] == magic[it] }
    }

    // Builds a safe notice document when a user imports a legacy binary .doc file instead of OOXML .docx.
    private fun extractLegacyOle2DocFallback(bytes: ByteArray, rawName: String): DocDocument {
        // Guard against allocating excessive text when scanning legacy binary headers.
        val sampleLimit = minOf(bytes.size, 256 * 1024)
        val asciiRuns = Regex("""[\x20-\x7E]{24,}""")
            .findAll(String(bytes, 0, sampleLimit, Charsets.ISO_8859_1))
            .map { it.value.trim() }
            .filter { run ->
                !run.contains("Microsoft Word", ignoreCase = true) &&
                    !run.contains("Times New Roman", ignoreCase = true) &&
                    !run.contains("Normal.dot", ignoreCase = true) &&
                    run.count { it.isLetter() } >= 12
            }
            .distinct()
            .take(12)
            .toList()
        val blocks = mutableListOf(
            DocBlock(
                text = "Legacy binary .doc file detected ($rawName). Re-save as .docx in Word or LibreOffice for full formatting fidelity."
            )
        )
        asciiRuns.forEach { snippet -> blocks.add(DocBlock(text = snippet)) }
        return DocDocument(blocks = blocks)
    }

    private fun pruneExportCache(exportDir: File) {
        val cutoff = System.currentTimeMillis() - 12L * 60L * 60L * 1000L
        val files = exportDir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.forEachIndexed { idx, file ->
            if (idx >= 20 || file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    // Exports an open tab to OOXML (.docx/.xlsx/.pptx), CSV, PDF, HTML, Markdown, or Plain Text and opens Android's Share Sheet
    fun exportAndShare(
        tab: OpenTab,
        format: String,
        includeHeaderFooter: Boolean = true,
        includeComments: Boolean = false
    ) {
        val title = sanitizeName(tab.fileEntry.title).ifBlank { "ShreeExport" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        pruneExportCache(exportDir)
        val (outFile, mime) = when (format.uppercase()) {
            "DOCX" -> File(exportDir, "$title.docx") to OfficeFileType.DOC.ooxmlMime
            "HTML" -> File(exportDir, "$title.html") to "text/html"
            "MD", "MARKDOWN" -> File(exportDir, "$title.md") to "text/markdown"
            "TXT", "TEXT" -> File(exportDir, "$title.txt") to "text/plain"
            "XLSX" -> File(exportDir, "$title.xlsx") to OfficeFileType.SHEET.ooxmlMime
            "CSV" -> File(exportDir, "$title.csv") to "text/csv"
            "PPTX" -> File(exportDir, "$title.pptx") to OfficeFileType.SLIDE.ooxmlMime
            "PDF" -> File(exportDir, "$title.pdf") to "application/pdf"
            else -> return
        }
        try {
            when (format.uppercase()) {
                "DOCX" -> OoxmlEngine.exportDocx(tab.docDocument ?: DocDocument(), outFile)
                "HTML" -> outFile.outputStream().use {
                    OoxmlEngine.exportDocHtml(
                        doc = tab.docDocument ?: DocDocument(),
                        title = tab.fileEntry.title,
                        output = it,
                        includeHeaderFooter = includeHeaderFooter,
                        includeComments = includeComments
                    )
                }
                "MD", "MARKDOWN" -> outFile.outputStream().use {
                    OoxmlEngine.exportDocMarkdown(tab.docDocument ?: DocDocument(), it, includeComments = includeComments)
                }
                "TXT", "TEXT" -> outFile.outputStream().use {
                    OoxmlEngine.exportDocPlainText(tab.docDocument ?: DocDocument(), it, includeComments = includeComments)
                }
                "XLSX" -> OoxmlEngine.exportXlsx(tab.sheetWorkbook ?: SheetWorkbook(), outFile)
                "CSV" -> OoxmlEngine.exportCsv(tab.sheetWorkbook ?: SheetWorkbook(), outFile)
                "PPTX" -> OoxmlEngine.exportPptx(tab.slideDeck ?: SlideDeck(), outFile)
                "PDF" -> when (tab.type) {
                    OfficeFileType.DOC -> OoxmlEngine.exportDocPdf(
                        applyExportHeaderFooterFlag(tab.docDocument ?: DocDocument(), includeHeaderFooter),
                        outFile
                    )
                    OfficeFileType.SHEET -> OoxmlEngine.exportSheetPdf(tab.sheetWorkbook ?: SheetWorkbook(), outFile)
                    OfficeFileType.SLIDE -> OoxmlEngine.exportSlidesPdf(tab.slideDeck ?: SlideDeck(), outFile)
                    OfficeFileType.PDF -> File(tab.fileEntry.path).copyTo(outFile, overwrite = true)
                }
            }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }

        val uri = FileProvider.getUriForFile(context, "shree.office.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Export ${outFile.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun applyExportHeaderFooterFlag(doc: DocDocument, includeHeaderFooter: Boolean): DocDocument =
        if (includeHeaderFooter) doc
        else doc.copy(pageSetup = doc.pageSetup.copy(headerText = "", footerText = "", showPageNumbers = false))

    // Converts any workspace FileEntry (Word, Excel, or PowerPoint) directly into a crisp PDF and opens Android Share Sheet
    fun exportFileEntryToPdfShare(entry: FileEntry, openTab: OpenTab? = null) {
        val fileType = entry.type ?: return
        val title = sanitizeName(entry.title).ifBlank { "ShreeExport" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        pruneExportCache(exportDir)
        val outFile = File(exportDir, "$title.pdf")
        try {
            writePdfToStream(fileType, File(entry.path), openTab, outFile.outputStream())
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }

        val uri = FileProvider.getUriForFile(context, "shree.office.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${outFile.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // Shares the saved native OOXML/PDF workspace file directly via Android Share Sheet
    fun shareFileEntryOriginal(entry: FileEntry, openTab: OpenTab? = null) {
        val fileType = entry.type ?: return
        val title = sanitizeName(entry.title).ifBlank { "ShreeDocument" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        pruneExportCache(exportDir)
        val ext = when (fileType) {
            OfficeFileType.DOC -> "docx"
            OfficeFileType.SHEET -> "xlsx"
            OfficeFileType.SLIDE -> "pptx"
            OfficeFileType.PDF -> "pdf"
        }
        val outFile = File(exportDir, "$title.$ext")
        try {
            when (fileType) {
                OfficeFileType.DOC -> OoxmlEngine.exportDocx(openTab?.docDocument ?: loadDoc(File(entry.path)), outFile)
                OfficeFileType.SHEET -> OoxmlEngine.exportXlsx(openTab?.sheetWorkbook ?: loadSheet(File(entry.path)), outFile)
                OfficeFileType.SLIDE -> OoxmlEngine.exportPptx(openTab?.slideDeck ?: loadSlideDeck(File(entry.path)), outFile)
                OfficeFileType.PDF -> {
                    val src = File(entry.path)
                    if (src.exists()) src.copyTo(outFile, overwrite = true)
                }
            }
        } catch (t: Throwable) {
            outFile.delete()
            throw t
        }
        val uri = FileProvider.getUriForFile(context, "shree.office.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = fileType.ooxmlMime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${outFile.name}").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // Writes a crisp PDF for any FileEntry or OpenTab directly to a user-chosen SAF destination URI (zero broad permissions)
    fun exportPdfToUri(entry: FileEntry, destinationUri: Uri, openTab: OpenTab? = null): Boolean {
        val type = entry.type ?: return false
        val out = context.contentResolver.openOutputStream(destinationUri) ?: return false
        writePdfToStream(type, File(entry.path), openTab, out)
        return true
    }

    // Writes a rich text document in PDF, DOCX, HTML, Markdown, or Plain Text directly to a user-chosen SAF URI
    fun exportDocumentToUri(
        entry: FileEntry,
        format: String,
        destinationUri: Uri,
        openTab: OpenTab? = null,
        includeHeaderFooter: Boolean = true,
        includeComments: Boolean = false
    ): Boolean {
        val doc = openTab?.docDocument ?: loadDoc(File(entry.path))
        val out = context.contentResolver.openOutputStream(destinationUri) ?: return false
        out.use { stream ->
            when (format.uppercase()) {
                "PDF" -> OoxmlEngine.exportDocPdf(applyExportHeaderFooterFlag(doc, includeHeaderFooter), stream)
                "DOCX" -> OoxmlEngine.exportDocx(doc, stream)
                "HTML" -> OoxmlEngine.exportDocHtml(doc, entry.title, stream, includeHeaderFooter, includeComments)
                "MD", "MARKDOWN" -> OoxmlEngine.exportDocMarkdown(doc, stream, includeComments)
                "TXT", "TEXT" -> OoxmlEngine.exportDocPlainText(doc, stream, includeComments)
                else -> return false
            }
        }
        return true
    }

    // Shared internal helper rendering Doc/Sheet/Slide content directly into any OutputStream as multi-page PDF
    private fun writePdfToStream(
        type: OfficeFileType,
        diskFile: File,
        openTab: OpenTab?,
        stream: java.io.OutputStream
    ) {
        stream.use { out ->
            when (type) {
                OfficeFileType.DOC -> {
                    val doc = openTab?.docDocument ?: loadDoc(diskFile)
                    OoxmlEngine.exportDocPdf(doc, out)
                }
                OfficeFileType.SHEET -> {
                    val wb = openTab?.sheetWorkbook ?: loadSheet(diskFile)
                    OoxmlEngine.exportSheetPdf(wb, out)
                }
                OfficeFileType.SLIDE -> {
                    val deck = openTab?.slideDeck ?: loadSlideDeck(diskFile)
                    OoxmlEngine.exportSlidesPdf(deck, out)
                }
                OfficeFileType.PDF -> {
                    if (diskFile.exists()) {
                        diskFile.inputStream().use { input -> input.copyTo(out) }
                    }
                }
            }
        }
    }

    // Queries the human-readable filename of a SAF Content URI
    private fun queryDisplayName(uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return uri.lastPathSegment
    }

    // Strips unsafe filesystem characters from user-entered file/folder names
    private fun sanitizeName(name: String): String =
        name.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")

    // Computes relative folder path under workspaceRoot for any File
    private fun relativeFolderOf(file: File): String {
        val parentPath = file.parentFile?.canonicalPath ?: return ""
        val rootPath = workspaceRoot.canonicalPath
        return when {
            parentPath == rootPath -> ""
            parentPath.startsWith(rootPath + File.separator) ->
                parentPath.removePrefix(rootPath + File.separator).replace(File.separatorChar, '/')
            else -> ""
        }
    }

    // Lightning-fast deep content search across ALL local Word, Excel, and PowerPoint files (using in-memory openTabs when available)
    fun searchAllLocalFiles(
        options: shree.office.engine.SearchOptions,
        openTabs: List<OpenTab>
    ): Pair<List<shree.office.engine.GlobalSearchHit>, String?> {
        val compiled = shree.office.engine.SearchEngine.compile(options)
        if (compiled is shree.office.engine.CompiledPattern.Invalid) {
            return emptyList<shree.office.engine.GlobalSearchHit>() to compiled.message
        }
        if (compiled !is shree.office.engine.CompiledPattern.Valid) {
            return emptyList<shree.office.engine.GlobalSearchHit>() to null
        }

        val openByPath = openTabs.associateBy { it.fileEntry.path }
        val allFiles = listAllRecentFiles()
        val hits = mutableListOf<shree.office.engine.GlobalSearchHit>()

        for (entry in allFiles) {
            if (hits.size >= 40) break
            val type = entry.type ?: continue
            val tab = openByPath[entry.path]
            val diskFile = File(entry.path)
            val fileHits = try {
                when (type) {
                    OfficeFileType.DOC -> {
                        val doc = tab?.docDocument ?: loadDoc(diskFile)
                        shree.office.engine.SearchEngine.searchDocument(entry, doc, compiled, maxHits = 3)
                    }
                    OfficeFileType.SHEET -> {
                        val wb = tab?.sheetWorkbook ?: loadSheet(diskFile)
                        shree.office.engine.SearchEngine.searchWorkbook(entry, wb, compiled, maxHits = 4)
                    }
                    OfficeFileType.SLIDE -> {
                        val deck = tab?.slideDeck ?: loadSlideDeck(diskFile)
                        shree.office.engine.SearchEngine.searchSlideDeck(entry, deck, compiled, maxHits = 3)
                    }
                    OfficeFileType.PDF -> emptyList()
                }
            } catch (_: Exception) {
                emptyList()
            }
            hits.addAll(fileHits)
        }
        return hits to null
    }

    // Converts a File into a FileEntry DTO
    private fun toFileEntry(file: File, relFolder: String): FileEntry = FileEntry(
        path = file.absolutePath,
        name = file.name,
        title = file.nameWithoutExtension,
        relativeFolder = relFolder.ifEmpty { "My Files" },
        isFolder = file.isDirectory,
        type = if (file.isDirectory) null else OfficeFileType.fromExtension(file.extension),
        sizeBytes = file.length(),
        lastModified = maxOf(file.lastModified(), getRecentOpenedAtMap()[file.absolutePath] ?: 0L),
        isPinned = file.absolutePath in getPinnedPaths()
    )

    companion object {
        private const val PREF_RECENT_OPENED_AT = "recent_opened_at_json"
        private const val PREF_IMPORTED_HASHES = "imported_content_hashes_json"
    }
}

// Pure JVM-testable helper for import filename normalization, streaming SHA-256 hashing, and Recents deduplication
internal object ImportDedupeHelper {
    private val DUPLICATE_SUFFIX_REGEX = Regex("""(?:\s*\(\d+\)|\s*-\s*Copy(?:\s*\d+)?|\s+Copy(?:\s*\d+)?|_\d+)$""", RegexOption.IGNORE_CASE)

    fun stripDuplicateSuffix(rawName: String): String {
        var current = rawName.trim()
        repeat(3) {
            val next = current.replace(DUPLICATE_SUFFIX_REGEX, "").trim()
            if (next.isEmpty() || next == current) return current
            current = next
        }
        return current
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val digits = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    fun sha256Hex(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        file.inputStream().use { ins ->
            while (true) {
                val read = ins.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        val digest = md.digest()
        val hex = CharArray(digest.size * 2)
        val digits = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    // Collapses duplicate Recent entries that share the same type, normalized title, byte size, and SHA-256 content hash
    fun deduplicateRecentEntries(
        sortedEntries: List<FileEntry>,
        hashProvider: (FileEntry) -> String?
    ): List<FileEntry> {
        if (sortedEntries.size <= 1) return sortedEntries
        val sizeBuckets = sortedEntries.groupBy {
            Triple(it.type, it.sizeBytes, stripDuplicateSuffix(it.title).lowercase())
        }
        val duplicatePaths = HashSet<String>()
        for ((_, group) in sizeBuckets) {
            if (group.size <= 1) continue
            val seenHashes = HashSet<String>()
            // sortedEntries is already ordered pinned-first then newest-first, so keep the first occurrence
            for (entry in group) {
                val h = hashProvider(entry) ?: continue
                if (!seenHashes.add(h)) {
                    duplicatePaths.add(entry.path)
                }
            }
        }
        return if (duplicatePaths.isEmpty()) sortedEntries else sortedEntries.filterNot { it.path in duplicatePaths }
    }
}

// Snapshot of device internal storage usage for the File Manager capacity gauge
data class DeviceStorageStats(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
)
