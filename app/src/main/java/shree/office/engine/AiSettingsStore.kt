package shree.office.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// 3-Tier AI Engine architecture requested by user:
// 1) ZERO_RAM -> Primary inbuilt 0 MB instant engine (no internet, no download, no RAM overhead)
// 2) LOCAL_TINY_NLP / LOCAL_MICRO_LLM -> Secondary open-source one-time downloadable or locally uploaded models
// 3) CUSTOM_API -> Tertiary private API-based BYOK providers (Gemini, Groq, OpenAI, DeepSeek, OpenRouter, Ollama)
enum class AiTier(val label: String, val badge: String, val description: String) {
    ZERO_RAM(
        "Built-in Zero-RAM AI",
        "0 MB • Primary",
        "Instant offline Telugu, Tanglish & English engine with zero RAM or storage cost."
    ),
    LOCAL_TINY_NLP(
        "MiniLM-L6-v2 (Open-Source)",
        "~23 MB • Local",
        "Quantized ONNX embedding/NLP pack downloaded once or imported locally for deeper offline semantic matching."
    ),
    LOCAL_MICRO_LLM(
        "SmolLM2-135M (Open-Source)",
        "~105 MB • Local",
        "Compact HuggingFace Q4 GGUF model downloaded once or uploaded locally for offline drafting & summarization."
    ),
    LOCAL_QWEN_SMALL(
        "Qwen2.5-0.5B (Open-Source)",
        "~390 MB • Local",
        "Apache-2.0 multilingual Q4 GGUF model for sharper spreadsheet formulas, clean rewrites, and bilingual assistance."
    ),
    LOCAL_LLAMA_1B(
        "Llama-3.2-1B (Open-Source)",
        "~770 MB • Local",
        "Meta Llama-3.2 1B Q4_K_M open-weight model for rich structured reports, slide decks, and long-document Q&A."
    ),
    GEMINI_CLOUD(
        "Built-in Gemini Cloud",
        "0 MB • Direct API",
        "Streaming Gemini REST API (no Firebase or google-services.json) using build secret or your saved API key."
    ),
    CUSTOM_API(
        "Custom Private AI (API)",
        "BYOK • Cloud/LAN",
        "Connect Gemini, Groq, OpenAI, DeepSeek, OpenRouter, or your home Ollama server."
    )
}

// Deterministic routing target derived strictly from user's AI settings preference
enum class AiRouteTarget {
    OFFLINE_LOCAL,
    BUILTIN_GEMINI,
    CUSTOM_PRIVATE_API
}

// Routes each AI turn strictly according to user's Execution Mode (Offline Only / Smart Hybrid / Cloud First)
// and active tier (Zero-RAM / Local / Built-in Gemini Cloud / Custom Private API).
fun resolveChatEngineRoute(
    config: AiConfig,
    isConnected: Boolean,
    hasCustomRemote: Boolean,
    isComplex: Boolean
): AiRouteTarget {
    if (config.executionMode == AiExecutionMode.OFFLINE_FIRST || !isConnected) {
        return AiRouteTarget.OFFLINE_LOCAL
    }
    if (config.executionMode == AiExecutionMode.HYBRID_AUTO && !isComplex) {
        return AiRouteTarget.OFFLINE_LOCAL
    }
    return when {
        config.activeTier == AiTier.CUSTOM_API && hasCustomRemote -> AiRouteTarget.CUSTOM_PRIVATE_API
        config.activeTier == AiTier.GEMINI_CLOUD -> AiRouteTarget.BUILTIN_GEMINI
        hasCustomRemote && config.executionMode == AiExecutionMode.CLOUD_FIRST -> AiRouteTarget.CUSTOM_PRIVATE_API
        hasCustomRemote && config.executionMode == AiExecutionMode.HYBRID_AUTO -> AiRouteTarget.CUSTOM_PRIVATE_API
        else -> AiRouteTarget.BUILTIN_GEMINI
    }
}

enum class AiResponseStyle(val label: String, val hint: String) {
    PRECISE("Precise", "Deterministic formulas & factual answers"),
    CONCISE("Concise", "Short bullets & ready-to-paste lines"),
    BALANCED("Balanced", "Clear explanation + direct output"),
    DETAILED("Detailed", "Thorough breakdowns & extra context")
}

// Represents a working model option with a short capability badge for dropdown selection
data class PresetModelOption(
    val id: String,
    val badge: String
)

enum class CustomApiPreset(
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String,
    val setupHint: String,
    val recommendedModels: List<PresetModelOption>
) {
    GEMINI(
        "Gemini Cloud AI",
        "https://generativelanguage.googleapis.com/v1beta",
        "gemini-2.5-flash",
        "Paste your Gemini API key below or pick/fetch working Gemini models.",
        listOf(
            PresetModelOption("gemini-2.5-flash", "Fast • Recommended"),
            PresetModelOption("gemini-2.5-pro", "Deep Reasoning"),
            PresetModelOption("gemini-2.0-flash", "Stable Classic"),
            PresetModelOption("gemini-2.5-flash-lite", "Ultra Light")
        )
    ),
    GROQ(
        "Groq (Fast Free Tier)",
        "https://api.groq.com/openai/v1/chat/completions",
        "llama-3.1-8b-instant",
        "Create a free key at console.groq.com for ultra-fast responses.",
        listOf(
            PresetModelOption("llama-3.1-8b-instant", "Ultra Fast • Free"),
            PresetModelOption("llama-3.3-70b-versatile", "High Quality"),
            PresetModelOption("meta-llama/llama-4-scout-17b-16e-instruct", "Llama 4 Scout"),
            PresetModelOption("qwen/qwen3-32b", "Reasoning & Code"),
            PresetModelOption("gemma2-9b-it", "Compact")
        )
    ),
    OPENAI(
        "OpenAI",
        "https://api.openai.com/v1/chat/completions",
        "gpt-4o-mini",
        "Use your private OpenAI key from platform.openai.com.",
        listOf(
            PresetModelOption("gpt-4o-mini", "Fast • Cost-Effective"),
            PresetModelOption("gpt-4.1-mini", "Balanced Modern"),
            PresetModelOption("gpt-4o", "Flagship Omni"),
            PresetModelOption("gpt-4.1", "Complex Tasks"),
            PresetModelOption("o4-mini", "Reasoning")
        )
    ),
    DEEPSEEK(
        "DeepSeek",
        "https://api.deepseek.com/chat/completions",
        "deepseek-chat",
        "Paste your DeepSeek API key from platform.deepseek.com.",
        listOf(
            PresetModelOption("deepseek-chat", "V3 • Recommended"),
            PresetModelOption("deepseek-reasoner", "R1 • Reasoning")
        )
    ),
    OPENROUTER(
        "OpenRouter",
        "https://openrouter.ai/api/v1/chat/completions",
        "meta-llama/llama-3.2-3b-instruct:free",
        "Supports free open-source models using an openrouter.ai key.",
        listOf(
            PresetModelOption("meta-llama/llama-3.2-3b-instruct:free", "Free Tier"),
            PresetModelOption("google/gemma-3-12b-it:free", "Free • Balanced"),
            PresetModelOption("qwen/qwen-2.5-72b-instruct:free", "Free • Powerful"),
            PresetModelOption("deepseek/deepseek-chat-v3-0324:free", "Free • Coding & Data"),
            PresetModelOption("mistralai/mistral-small-3.1-24b-instruct:free", "Free • Compact")
        )
    ),
    OLLAMA(
        "Local Ollama (LAN)",
        "http://192.168.1.10:11434/v1/chat/completions",
        "qwen2.5:1.5b",
        "Run 'ollama serve' on your PC on the same Wi-Fi (no API key needed).",
        listOf(
            PresetModelOption("qwen2.5:1.5b", "Fast • Low RAM"),
            PresetModelOption("qwen2.5:3b", "Balanced"),
            PresetModelOption("llama3.2:1b", "Lightweight"),
            PresetModelOption("llama3.2:3b", "General Purpose"),
            PresetModelOption("gemma3:4b", "Clean Drafting"),
            PresetModelOption("deepseek-r1:1.5b", "Local Reasoning")
        )
    )
}

// Lifecycle states for downloadable or locally imported AI model weights
enum class ModelDownloadState {
    IDLE,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    READY,
    FAILED
}

// Live transfer progress snapshot per downloadable AI tier
data class ModelTransferStatus(
    val state: ModelDownloadState = ModelDownloadState.IDLE,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val message: String? = null
)

data class LocalModelSpec(
    val tier: AiTier,
    val fileName: String,
    val displayName: String,
    val approxSizeLabel: String,
    val downloadUrl: String,
    val instructions: String,
    val noteSummary: String = "",
    val capabilityNotes: List<String> = emptyList()
)

enum class AiExecutionMode(val label: String, val badge: String, val hint: String) {
    OFFLINE_FIRST(
        "Offline Only",
        "Priority • 100% Private",
        "Runs 100% on-device using local weights & zero-RAM engine. Maximum privacy, zero internet needed."
    ),
    HYBRID_AUTO(
        "Smart Hybrid",
        "Auto Balanced",
        "Instant local engine for basic tasks; seamlessly routes complex queries to cloud AI when online."
    ),
    CLOUD_FIRST(
        "Cloud First",
        "Max Intelligence",
        "Prioritizes cloud AI for deep reasoning & Telugu language; falls back to offline when disconnected."
    )
}

enum class AiBackend(val label: String, val hint: String) {
    AUTO("Auto", "Automatically picks fastest available backend"),
    CPU_NEON("CPU NEON", "ARM SIMD threads — most compatible"),
    GPU_VULKAN("GPU Vulkan", "Uses mobile GPU shaders when supported"),
    NPU_NNAPI("NPU NNAPI", "Delegates to Android Neural Networks API")
}

data class AiConfig(
    val executionMode: AiExecutionMode = AiExecutionMode.OFFLINE_FIRST,
    val activeTier: AiTier = AiTier.ZERO_RAM,
    val preset: CustomApiPreset = CustomApiPreset.GEMINI,
    val apiBaseUrl: String = CustomApiPreset.GEMINI.baseUrl,
    val apiKey: String = "",
    val modelId: String = CustomApiPreset.GEMINI.defaultModel,
    val responseStyle: AiResponseStyle = AiResponseStyle.BALANCED,
    val preciseFormulaMode: Boolean = true,
    val executionBackend: AiBackend = AiBackend.AUTO,
    val cpuThreads: Int = 4,
    val contextWindow: Int = 1024,
    val autoUnloadIdle: Boolean = true
)

object AiSettingsStore {
    private const val PREFS = "shree_ai_settings_v1"
    private const val K_EXEC_MODE = "ai_execution_mode"
    private const val K_TIER = "active_tier"
    private const val K_PRESET = "api_preset"
    private const val K_URL = "api_base_url"
    private const val K_KEY = "api_key"
    private const val K_MODEL = "api_model"
    private const val K_STYLE = "response_style"
    private const val K_PRECISE_FORMULA = "precise_formula_mode"
    private const val K_BACKEND = "ai_execution_backend"
    private const val K_THREADS = "ai_cpu_threads"
    private const val K_CTX_LEN = "ai_context_window"
    private const val K_AUTO_UNLOAD = "ai_auto_unload_idle"

    val LOCAL_MODELS = listOf(
        LocalModelSpec(
            tier = AiTier.LOCAL_TINY_NLP,
            fileName = "minilm-l6-v2-q8.onnx",
            displayName = "All-MiniLM-L6-v2 (ONNX Q8)",
            approxSizeLabel = "~23 MB",
            downloadUrl = "https://huggingface.co/Xenova/all-MiniLM-L6-v2/resolve/main/onnx/model_quantized.onnx",
            instructions = "Ultra-light ONNX pack stored privately in app files for fast offline semantic search.",
            noteSummary = "Best for low-RAM devices — instant document Q&A, keyword search, and duplicate matching.",
            capabilityNotes = listOf(
                "Word Q&A & sentence similarity matching",
                "Smart file & header column detection",
                "Zero battery drain (< 60 MB RAM)"
            )
        ),
        LocalModelSpec(
            tier = AiTier.LOCAL_MICRO_LLM,
            fileName = "smollm2-135m-instruct-q4_k_m.gguf",
            displayName = "SmolLM2-135M-Instruct (GGUF)",
            approxSizeLabel = "~105 MB",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf",
            instructions = "Open-source Apache-2.0 micro LLM (supports Pause/Resume or local .gguf file upload).",
            noteSummary = "Fast starter offline model for quick formulas, bullet tightening, and short summaries.",
            capabilityNotes = listOf(
                "Excel formula & SUMIF/XLOOKUP suggestions",
                "Concise paragraph rewriting & slide bullets",
                "Runs comfortably on 3 GB+ RAM devices"
            )
        ),
        LocalModelSpec(
            tier = AiTier.LOCAL_QWEN_SMALL,
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            displayName = "Qwen2.5-0.5B-Instruct (GGUF Q4)",
            approxSizeLabel = "~390 MB",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            instructions = "Open-source Apache-2.0 Qwen2.5 quantized weights (Pause/Resume or local .gguf import).",
            noteSummary = "Precision powerhouse for complex Excel formulas, bilingual prompts, and clean grammar repair.",
            capabilityNotes = listOf(
                "Multi-condition SUMIFS, COUNTIFS & INDEX/MATCH formulas",
                "Formal letters, executive summaries & action extraction",
                "Clean structured slide deck drafts (4 GB+ RAM)"
            )
        ),
        LocalModelSpec(
            tier = AiTier.LOCAL_LLAMA_1B,
            fileName = "llama-3.2-1b-instruct-q4_k_m.gguf",
            displayName = "Llama-3.2-1B-Instruct (GGUF Q4)",
            approxSizeLabel = "~770 MB",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            instructions = "Meta Llama 3.2 1B quantized GGUF (download on Wi-Fi or upload a local .gguf file).",
            noteSummary = "Full-featured offline assistant for long documents, deep sheet audits, and speaker scripts.",
            capabilityNotes = listOf(
                "Long-document executive briefings & multi-step reasoning",
                "Full presentation speaker notes & deck audits",
                "Recommended on 6 GB+ RAM devices"
            )
        )
    )

    private const val KEYSTORE_ALIAS = "shree_ai_key_wrap_v1"
    private const val ENC_PREFIX = "enc_v1:"

    // Retrieves or generates a hardware-backed AES-256 GCM secret key from AndroidKeyStore.
    private fun getOrCreateAesKey(): javax.crypto.SecretKey? = runCatching {
        val ks = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = (ks.getEntry(KEYSTORE_ALIAS, null) as? java.security.KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return@runCatching existing
        val gen = javax.crypto.KeyGenerator.getInstance(
            android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )
        val spec = android.security.keystore.KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        gen.generateKey()
    }.getOrNull()

    // Encrypts an API key with a random 12-byte GCM IV; returns original trimmed string in headless test environments.
    private fun encryptApiKey(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return ""
        val key = getOrCreateAesKey() ?: return clean
        return runCatching {
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val ivB64 = android.util.Base64.encodeToString(iv, android.util.Base64.NO_WRAP)
            val dataB64 = android.util.Base64.encodeToString(cipherBytes, android.util.Base64.NO_WRAP)
            "$ENC_PREFIX$ivB64:$dataB64"
        }.getOrDefault(clean)
    }

    // Decrypts an AndroidKeyStore-wrapped key or returns legacy plaintext transparently.
    private fun decryptApiKey(stored: String?): String {
        val value = stored.orEmpty()
        if (value.isEmpty()) return ""
        if (!value.startsWith(ENC_PREFIX)) return value
        val payload = value.removePrefix(ENC_PREFIX)
        val splitIdx = payload.indexOf(':')
        if (splitIdx <= 0) return ""
        val key = getOrCreateAesKey() ?: return ""
        return runCatching {
            val iv = android.util.Base64.decode(payload.substring(0, splitIdx), android.util.Base64.NO_WRAP)
            val cipherBytes = android.util.Base64.decode(payload.substring(splitIdx + 1), android.util.Base64.NO_WRAP)
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    // Loads saved API key scoped to a specific provider preset and transparently migrates legacy plaintext entries.
    fun loadKeyForPreset(context: Context, preset: CustomApiPreset): String {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val scopedRaw = sp.getString("${K_KEY}_${preset.name}", null)
        if (scopedRaw != null) {
            val plain = decryptApiKey(scopedRaw)
            if (!scopedRaw.startsWith(ENC_PREFIX) && plain.isNotEmpty()) {
                val rewrapped = encryptApiKey(plain)
                if (rewrapped.startsWith(ENC_PREFIX)) {
                    sp.edit().putString("${K_KEY}_${preset.name}", rewrapped).apply()
                }
            }
            return plain
        }
        val activePresetName = sp.getString(K_PRESET, CustomApiPreset.GEMINI.name)
        if (activePresetName != preset.name) return ""
        val legacyRaw = sp.getString(K_KEY, null)
        val plain = decryptApiKey(legacyRaw)
        if (legacyRaw != null && !legacyRaw.startsWith(ENC_PREFIX) && plain.isNotEmpty()) {
            val rewrapped = encryptApiKey(plain)
            if (rewrapped.startsWith(ENC_PREFIX)) {
                sp.edit().putString(K_KEY, rewrapped).putString("${K_KEY}_${preset.name}", rewrapped).apply()
            }
        }
        return plain
    }

    // Loads saved model ID scoped to a specific provider preset with legacy migration fallback.
    fun loadModelForPreset(context: Context, preset: CustomApiPreset): String {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val scoped = sp.getString("${K_MODEL}_${preset.name}", null)?.trim()
        if (!scoped.isNullOrEmpty()) return scoped
        val activePresetName = sp.getString(K_PRESET, CustomApiPreset.GEMINI.name)
        if (activePresetName == preset.name) {
            val legacy = sp.getString(K_MODEL, null)?.trim()
            if (!legacy.isNullOrEmpty()) return legacy
        }
        return preset.defaultModel
    }

    // Loads persisted AI execution mode, tier, BYOK API, and precision/style preferences.
    fun load(context: Context): AiConfig {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val execMode = runCatching { AiExecutionMode.valueOf(sp.getString(K_EXEC_MODE, AiExecutionMode.OFFLINE_FIRST.name) ?: AiExecutionMode.OFFLINE_FIRST.name) }
            .getOrDefault(AiExecutionMode.OFFLINE_FIRST)
        val tier = runCatching { AiTier.valueOf(sp.getString(K_TIER, AiTier.ZERO_RAM.name) ?: AiTier.ZERO_RAM.name) }
            .getOrDefault(AiTier.ZERO_RAM)
        val preset = runCatching { CustomApiPreset.valueOf(sp.getString(K_PRESET, CustomApiPreset.GEMINI.name) ?: CustomApiPreset.GEMINI.name) }
            .getOrDefault(CustomApiPreset.GEMINI)
        val style = runCatching { AiResponseStyle.valueOf(sp.getString(K_STYLE, AiResponseStyle.BALANCED.name) ?: AiResponseStyle.BALANCED.name) }
            .getOrDefault(AiResponseStyle.BALANCED)
        val backend = runCatching { AiBackend.valueOf(sp.getString(K_BACKEND, AiBackend.AUTO.name) ?: AiBackend.AUTO.name) }
            .getOrDefault(AiBackend.AUTO)
        val maxCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val defaultThreads = (maxCores / 2).coerceIn(1, 4)
        val threads = sp.getInt(K_THREADS, defaultThreads).coerceIn(1, maxCores)
        val ctxLen = sp.getInt(K_CTX_LEN, 1024).let { if (it in listOf(512, 1024, 2048)) it else 1024 }
        // Auto-upgrade legacy Gemini root URL without version suffix to /v1beta so REST calls succeed.
        val rawUrl = sp.getString(K_URL, preset.baseUrl).orEmpty().ifBlank { preset.baseUrl }
        val resolvedUrl = if (preset == CustomApiPreset.GEMINI && rawUrl.trimEnd('/') == "https://generativelanguage.googleapis.com") {
            CustomApiPreset.GEMINI.baseUrl
        } else rawUrl
        val resolvedKey = loadKeyForPreset(context, preset)
        val resolvedModel = loadModelForPreset(context, preset)
        return AiConfig(
            executionMode = execMode,
            activeTier = tier,
            preset = preset,
            apiBaseUrl = resolvedUrl,
            apiKey = resolvedKey,
            modelId = resolvedModel,
            responseStyle = style,
            preciseFormulaMode = sp.getBoolean(K_PRECISE_FORMULA, true),
            executionBackend = backend,
            cpuThreads = threads,
            contextWindow = ctxLen,
            autoUnloadIdle = sp.getBoolean(K_AUTO_UNLOAD, true)
        )
    }

    // Persists active AI execution mode, tier, encrypted preset-scoped API key & model, and precision/style config.
    fun save(context: Context, config: AiConfig) {
        val cleanKey = config.apiKey.trim()
        val storedKey = encryptApiKey(cleanKey)
        val cleanModel = config.modelId.trim().ifBlank { config.preset.defaultModel }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(K_EXEC_MODE, config.executionMode.name)
            .putString(K_TIER, config.activeTier.name)
            .putString(K_PRESET, config.preset.name)
            .putString(K_URL, config.apiBaseUrl.trim())
            .putString(K_KEY, storedKey)
            .putString("${K_KEY}_${config.preset.name}", storedKey)
            .putString(K_MODEL, cleanModel)
            .putString("${K_MODEL}_${config.preset.name}", cleanModel)
            .putString(K_STYLE, config.responseStyle.name)
            .putBoolean(K_PRECISE_FORMULA, config.preciseFormulaMode)
            .putString(K_BACKEND, config.executionBackend.name)
            .putInt(K_THREADS, config.cpuThreads)
            .putInt(K_CTX_LEN, config.contextWindow)
            .putBoolean(K_AUTO_UNLOAD, config.autoUnloadIdle)
            .apply()
    }

    // Directory storing offline AI weights privately in internal storage
    fun modelsDir(context: Context): File = File(context.filesDir, "ai_models").apply { mkdirs() }

    // Final verified model file path for the given model spec
    fun modelFile(context: Context, spec: LocalModelSpec): File = File(modelsDir(context), spec.fileName)

    // Partial download staging file path enabling Pause & HTTP Range Resume
    fun partFile(context: Context, spec: LocalModelSpec): File = File(modelsDir(context), "${spec.fileName}.part")

    // Checks magic header bytes and rejects accidental HTML error responses
    fun hasValidModelHeader(file: File, spec: LocalModelSpec): Boolean {
        if (!file.exists() || file.length() < 512L * 1024L) return false
        return runCatching {
            file.inputStream().use { ins ->
                val head = ByteArray(16)
                val read = ins.read(head)
                if (read < 4) return@runCatching false
                val textHead = String(head, 0, read, Charsets.US_ASCII)
                if (textHead.trimStart().startsWith("<html", ignoreCase = true) ||
                    textHead.trimStart().startsWith("<!doc", ignoreCase = true)
                ) return@runCatching false
                if (spec.fileName.endsWith(".gguf", ignoreCase = true)) {
                    head[0] == 'G'.code.toByte() &&
                        head[1] == 'G'.code.toByte() &&
                        head[2] == 'U'.code.toByte() &&
                        head[3] == 'F'.code.toByte()
                } else {
                    true
                }
            }
        }.getOrDefault(false)
    }

    // Returns true if the local model is present and passes header validation
    fun isModelDownloaded(context: Context, spec: LocalModelSpec): Boolean =
        hasValidModelHeader(modelFile(context, spec), spec)

    // Formats installed model size cleanly for UI badges
    fun downloadedSizeMb(context: Context, spec: LocalModelSpec): String {
        val f = modelFile(context, spec)
        if (!f.exists()) return "0 MB"
        return String.format(Locale.US, "%.1f MB", f.length() / (1024.0 * 1024.0))
    }

    // Deletes both the installed model weights and any partial download file
    fun deleteModel(context: Context, spec: LocalModelSpec): Boolean {
        val f = modelFile(context, spec)
        val p = partFile(context, spec)
        if (p.exists()) p.delete()
        return !f.exists() || f.delete()
    }

    // Legacy direct download entry point kept for compatibility
    suspend fun downloadModel(
        context: Context,
        spec: LocalModelSpec,
        onProgress: (percent: Int, downloadedMb: Float, totalMb: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val target = modelFile(context, spec)
        val tmp = partFile(context, spec)
        var conn: HttpURLConnection? = null
        var activeConn: HttpURLConnection? = null
        try {
            var currentUrl = spec.downloadUrl
            var redirects = 0
            var verifiedConn: HttpURLConnection? = null
            while (redirects < 5) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "ShreeOffice-Android/1.0")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location header")
                    conn.disconnect()
                    conn = null
                    currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) error("HTTP $code downloading model")
                verifiedConn = conn
                break
            }
            activeConn = verifiedConn ?: error("Too many HTTP redirects downloading model")
            val rawTotalBytes = activeConn.contentLengthLong
            val knownTotal = rawTotalBytes > 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var done = 0L
                    var lastPct = -1
                    var lastReportBytes = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        done += read
                        if (knownTotal) {
                            val pct = ((done * 100L) / rawTotalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                withContext(Dispatchers.Main) {
                                    onProgress(pct, done / (1024f * 1024f), rawTotalBytes / (1024f * 1024f))
                                }
                            }
                        } else if (done - lastReportBytes >= 256 * 1024L) {
                            lastReportBytes = done
                            withContext(Dispatchers.Main) {
                                onProgress(-1, done / (1024f * 1024f), 0f)
                            }
                        }
                    }
                }
            }
            if (!tmp.exists() || !hasValidModelHeader(tmp, spec)) {
                tmp.delete()
                error("Downloaded file is incomplete or invalid format")
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            Result.success(target)
        } catch (ce: CancellationException) {
            tmp.delete()
            throw ce
        } catch (e: Exception) {
            tmp.delete()
            Result.failure(e)
        } finally {
            activeConn?.disconnect()
            if (conn !== activeConn) conn?.disconnect()
        }
    }
}

// App-scoped transfer manager supporting Pause, HTTP Range Resume (Continue), Cancel, and SAF Local Model Upload
object AiModelTransferManager {

    private enum class StopIntent { NONE, PAUSE, CANCEL }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<AiTier, Job>()
    private val stopIntents = ConcurrentHashMap<AiTier, StopIntent>()
    private val activeConnections = ConcurrentHashMap<AiTier, HttpURLConnection>()

    private val _statuses = MutableStateFlow<Map<AiTier, ModelTransferStatus>>(emptyMap())
    val statuses: StateFlow<Map<AiTier, ModelTransferStatus>> = _statuses.asStateFlow()

    // Synchronizes in-memory transfer state with installed models or paused .part files on disk
    fun syncFromDisk(context: Context) {
        val appCtx = context.applicationContext
        val next = mutableMapOf<AiTier, ModelTransferStatus>()
        AiSettingsStore.LOCAL_MODELS.forEach { spec ->
            val current = _statuses.value[spec.tier]
            if (current != null && (current.state == ModelDownloadState.DOWNLOADING || current.state == ModelDownloadState.VERIFYING)) {
                next[spec.tier] = current
                return@forEach
            }
            val modelFile = AiSettingsStore.modelFile(appCtx, spec)
            val partFile = AiSettingsStore.partFile(appCtx, spec)
            next[spec.tier] = when {
                AiSettingsStore.hasValidModelHeader(modelFile, spec) -> {
                    val size = AiSettingsStore.downloadedSizeMb(appCtx, spec)
                    val readyLabel = if (LocalModelRuntimeBridge.isNativeRuntimeAvailable()) {
                        "Ready offline ($size)"
                    } else {
                        "Weights Cached • Semantic Mode ($size)"
                    }
                    ModelTransferStatus(
                        state = ModelDownloadState.READY,
                        progressPercent = 100,
                        downloadedBytes = modelFile.length(),
                        totalBytes = modelFile.length(),
                        message = readyLabel
                    )
                }
                partFile.exists() && partFile.length() > 0L -> ModelTransferStatus(
                    state = ModelDownloadState.PAUSED,
                    progressPercent = -1,
                    downloadedBytes = partFile.length(),
                    totalBytes = 0L,
                    message = String.format(Locale.US, "Paused • %.1f MB saved", partFile.length() / (1024f * 1024f))
                )
                else -> ModelTransferStatus(state = ModelDownloadState.IDLE)
            }
        }
        _statuses.value = next
    }

    // Starts a fresh online download or resumes from an existing .part offset via HTTP Range
    fun startOrResumeDownload(context: Context, spec: LocalModelSpec, onActivated: ((AiTier) -> Unit)? = null) {
        val appCtx = context.applicationContext
        if (activeJobs[spec.tier]?.isActive == true) return
        stopIntents[spec.tier] = StopIntent.NONE

        val part = AiSettingsStore.partFile(appCtx, spec)
        val resumeFrom = if (part.exists()) part.length() else 0L
        updateStatus(
            spec.tier,
            ModelTransferStatus(
                state = ModelDownloadState.DOWNLOADING,
                progressPercent = if (resumeFrom > 0L) -1 else 0,
                downloadedBytes = resumeFrom,
                totalBytes = 0L,
                message = if (resumeFrom > 0L) "Resuming from ${formatMb(resumeFrom)}..." else "Connecting..."
            )
        )

        activeJobs[spec.tier] = scope.launch {
            var conn: HttpURLConnection? = null
            var activeConn: HttpURLConnection? = null
            try {
                val target = AiSettingsStore.modelFile(appCtx, spec)
                var currentUrl = spec.downloadUrl
                var redirects = 0
                var verifiedConn: HttpURLConnection? = null
                var requestOffset = resumeFrom

                while (redirects < 6) {
                    if (stopIntents[spec.tier] != StopIntent.NONE) throw CancellationException("User stopped")
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "ShreeOffice-Android/1.0")
                        if (requestOffset > 0L) {
                            setRequestProperty("Range", "bytes=$requestOffset-")
                        }
                    }
                    activeConnections[spec.tier] = conn
                    val code = conn.responseCode
                    if (code in listOf(301, 302, 303, 307, 308)) {
                        val loc = conn.getHeaderField("Location") ?: error("Redirect missing Location header")
                        conn.disconnect()
                        activeConnections.remove(spec.tier)
                        conn = null
                        currentUrl = if (loc.startsWith("http")) loc else URL(URL(currentUrl), loc).toString()
                        redirects++
                        continue
                    }
                    // Restart cleanly if range exceeded remote size
                    if (code == 416 && requestOffset > 0L) {
                        conn.disconnect()
                        activeConnections.remove(spec.tier)
                        conn = null
                        part.delete()
                        requestOffset = 0L
                        redirects++
                        continue
                    }
                    if (code !in 200..299 && code != 206) error("HTTP $code downloading model")
                    verifiedConn = conn
                    break
                }
                activeConn = verifiedConn ?: error("Too many HTTP redirects")
                val responseCode = activeConn.responseCode
                val appendMode = responseCode == 206 && requestOffset > 0L
                val existingBytes = if (appendMode) requestOffset else 0L
                val contentRangeHeader = activeConn.getHeaderField("Content-Range")
                val rangeTotal = contentRangeHeader?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                val totalBytes = when {
                    rangeTotal > 0L -> rangeTotal
                    activeConn.contentLengthLong > 0L -> existingBytes + activeConn.contentLengthLong
                    else -> 0L
                }

                activeConn.inputStream.use { input ->
                    FileOutputStream(part, appendMode).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var done = existingBytes
                        var lastEmitBytes = done
                        var lastPct = if (totalBytes > 0L) ((done * 100L) / totalBytes).toInt() else -1
                        while (true) {
                            if (stopIntents[spec.tier] != StopIntent.NONE) throw CancellationException("User stopped")
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            done += read
                            val pct = if (totalBytes > 0L) ((done * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                            if ((pct >= 0 && pct != lastPct) || (done - lastEmitBytes >= 192L * 1024L)) {
                                lastPct = pct
                                lastEmitBytes = done
                                val msg = if (totalBytes > 0L) {
                                    "${formatMb(done)} / ${formatMb(totalBytes)} ($pct%)"
                                } else {
                                    "${formatMb(done)} downloaded..."
                                }
                                updateStatus(
                                    spec.tier,
                                    ModelTransferStatus(
                                        state = ModelDownloadState.DOWNLOADING,
                                        progressPercent = pct,
                                        downloadedBytes = done,
                                        totalBytes = totalBytes,
                                        message = msg
                                    )
                                )
                            }
                        }
                    }
                }

                if (stopIntents[spec.tier] != StopIntent.NONE) throw CancellationException("User stopped")
                updateStatus(
                    spec.tier,
                    ModelTransferStatus(
                        state = ModelDownloadState.VERIFYING,
                        progressPercent = 100,
                        downloadedBytes = part.length(),
                        totalBytes = totalBytes.coerceAtLeast(part.length()),
                        message = "Verifying model file..."
                    )
                )
                if (!AiSettingsStore.hasValidModelHeader(part, spec)) {
                    part.delete()
                    error("Downloaded file is incomplete or invalid format")
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                val cfg = AiSettingsStore.load(appCtx).copy(activeTier = spec.tier)
                AiSettingsStore.save(appCtx, cfg)
                val sizeLabel = AiSettingsStore.downloadedSizeMb(appCtx, spec)
                val readyMsg = if (LocalModelRuntimeBridge.isNativeRuntimeAvailable()) {
                    "Ready offline ($sizeLabel)"
                } else {
                    "Weights Cached • Semantic Mode ($sizeLabel)"
                }
                updateStatus(
                    spec.tier,
                    ModelTransferStatus(
                        state = ModelDownloadState.READY,
                        progressPercent = 100,
                        downloadedBytes = target.length(),
                        totalBytes = target.length(),
                        message = readyMsg
                    )
                )
                withContext(Dispatchers.Main) {
                    onActivated?.invoke(spec.tier)
                }
            } catch (_: CancellationException) {
                when (stopIntents[spec.tier]) {
                    StopIntent.PAUSE -> {
                        val savedBytes = if (part.exists()) part.length() else 0L
                        val prevTotal = _statuses.value[spec.tier]?.totalBytes ?: 0L
                        val pct = if (prevTotal > 0L) ((savedBytes * 100L) / prevTotal).toInt().coerceIn(0, 99) else -1
                        updateStatus(
                            spec.tier,
                            ModelTransferStatus(
                                state = ModelDownloadState.PAUSED,
                                progressPercent = pct,
                                downloadedBytes = savedBytes,
                                totalBytes = prevTotal,
                                message = "Paused at ${formatMb(savedBytes)} • Tap Continue to resume"
                            )
                        )
                    }
                    else -> {
                        if (part.exists()) part.delete()
                        updateStatus(spec.tier, ModelTransferStatus(state = ModelDownloadState.IDLE, message = "Cancelled"))
                    }
                }
            } catch (e: Exception) {
                // Keep partial file on transient network drop if >= 64 KB so user can tap Continue
                val savedBytes = if (part.exists()) part.length() else 0L
                val canResume = savedBytes >= 64L * 1024L
                if (!canResume && part.exists()) part.delete()
                updateStatus(
                    spec.tier,
                    ModelTransferStatus(
                        state = if (canResume) ModelDownloadState.PAUSED else ModelDownloadState.FAILED,
                        progressPercent = -1,
                        downloadedBytes = if (canResume) savedBytes else 0L,
                        totalBytes = _statuses.value[spec.tier]?.totalBytes ?: 0L,
                        message = if (canResume) "Paused (${e.message ?: "Network drop"}) • Tap Continue"
                        else "Failed: ${e.message ?: "Check Wi-Fi"}"
                    )
                )
            } finally {
                activeConnections.remove(spec.tier)
                activeConn?.disconnect()
                if (conn !== activeConn) conn?.disconnect()
                activeJobs.remove(spec.tier)
                stopIntents.remove(spec.tier)
            }
        }
    }

    // Pauses an active download while preserving partial bytes on disk for Continue/Resume
    fun pauseDownload(spec: LocalModelSpec) {
        stopIntents[spec.tier] = StopIntent.PAUSE
        activeJobs[spec.tier]?.cancel()
        runCatching { activeConnections.remove(spec.tier)?.disconnect() }
    }

    // Cancels an active or paused download and removes partial bytes cleanly
    fun cancelDownload(context: Context, spec: LocalModelSpec) {
        val appCtx = context.applicationContext
        stopIntents[spec.tier] = StopIntent.CANCEL
        activeJobs[spec.tier]?.cancel()
        runCatching { activeConnections.remove(spec.tier)?.disconnect() }
        val part = AiSettingsStore.partFile(appCtx, spec)
        if (part.exists()) part.delete()
        updateStatus(spec.tier, ModelTransferStatus(state = ModelDownloadState.IDLE, message = "Download cancelled"))
    }

    // Imports a locally stored .onnx or .gguf model file chosen via Android document picker
    fun importLocalModel(
        context: Context,
        spec: LocalModelSpec,
        uri: Uri,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        activeJobs[spec.tier]?.cancel()
        updateStatus(
            spec.tier,
            ModelTransferStatus(state = ModelDownloadState.VERIFYING, progressPercent = -1, message = "Importing local file...")
        )
        scope.launch {
            val part = AiSettingsStore.partFile(appCtx, spec)
            val target = AiSettingsStore.modelFile(appCtx, spec)
            try {
                appCtx.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(part).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                } ?: error("Unable to open selected file")

                if (!AiSettingsStore.hasValidModelHeader(part, spec)) {
                    part.delete()
                    val expected = if (spec.fileName.endsWith(".gguf")) ".gguf model (>512 KB)" else ".onnx model (>512 KB)"
                    error("Invalid local model file — expected $expected")
                }
                if (target.exists()) target.delete()
                if (!part.renameTo(target)) {
                    part.copyTo(target, overwrite = true)
                    part.delete()
                }
                val cfg = AiSettingsStore.load(appCtx).copy(activeTier = spec.tier)
                AiSettingsStore.save(appCtx, cfg)
                val sizeMsg = AiSettingsStore.downloadedSizeMb(appCtx, spec)
                val importedMsg = if (LocalModelRuntimeBridge.isNativeRuntimeAvailable()) {
                    "Imported locally ($sizeMsg)"
                } else {
                    "Imported • Semantic Mode ($sizeMsg)"
                }
                updateStatus(
                    spec.tier,
                    ModelTransferStatus(
                        state = ModelDownloadState.READY,
                        progressPercent = 100,
                        downloadedBytes = target.length(),
                        totalBytes = target.length(),
                        message = importedMsg
                    )
                )
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(true, "${spec.displayName} imported & activated")
                }
            } catch (e: Exception) {
                if (part.exists()) part.delete()
                val msg = e.message ?: "Local import failed"
                updateStatus(spec.tier, ModelTransferStatus(state = ModelDownloadState.FAILED, message = msg))
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(false, msg)
                }
            }
        }
    }

    // Deletes an installed local model and refreshes status
    fun deleteModel(context: Context, spec: LocalModelSpec) {
        val appCtx = context.applicationContext
        cancelDownload(appCtx, spec)
        AiSettingsStore.deleteModel(appCtx, spec)
        updateStatus(spec.tier, ModelTransferStatus(state = ModelDownloadState.IDLE))
    }

    private fun updateStatus(tier: AiTier, status: ModelTransferStatus) {
        _statuses.update { it + (tier to status) }
    }

    private fun formatMb(bytes: Long): String =
        String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
}
