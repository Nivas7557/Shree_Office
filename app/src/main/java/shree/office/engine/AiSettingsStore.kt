package shree.office.engine

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

// 3-Tier AI Engine architecture requested by user:
// 1) ZERO_RAM -> Primary inbuilt 0 MB instant engine (no internet, no download, no RAM overhead)
// 2) LOCAL_TINY_NLP / LOCAL_MICRO_LLM -> Secondary open-source one-time downloadable models in Settings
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
        "Quantized ONNX embedding/NLP pack downloaded once for deeper offline semantic matching."
    ),
    LOCAL_MICRO_LLM(
        "SmolLM2-135M (Open-Source)",
        "~105 MB • Local",
        "Compact HuggingFace Q4 GGUF model downloaded once for offline drafting & summarization."
    ),
    CUSTOM_API(
        "Custom Private AI (API)",
        "BYOK • Cloud/LAN",
        "Connect Gemini, Groq, OpenAI, DeepSeek, OpenRouter, or your home Ollama server."
    )
}

enum class CustomApiPreset(
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String,
    val setupHint: String
) {
    GEMINI(
        "Google Gemini",
        "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        "gemini-2.5-flash",
        "Get a free API key from aistudio.google.com and paste it below."
    ),
    GROQ(
        "Groq (Fast Free Tier)",
        "https://api.groq.com/openai/v1/chat/completions",
        "llama-3.1-8b-instant",
        "Create a free key at console.groq.com for ultra-fast responses."
    ),
    OPENAI(
        "OpenAI",
        "https://api.openai.com/v1/chat/completions",
        "gpt-4o-mini",
        "Use your private OpenAI key from platform.openai.com."
    ),
    DEEPSEEK(
        "DeepSeek",
        "https://api.deepseek.com/chat/completions",
        "deepseek-chat",
        "Paste your DeepSeek API key from platform.deepseek.com."
    ),
    OPENROUTER(
        "OpenRouter",
        "https://openrouter.ai/api/v1/chat/completions",
        "meta-llama/llama-3.2-3b-instruct:free",
        "Supports free open-source models using an openrouter.ai key."
    ),
    OLLAMA(
        "Local Ollama (LAN)",
        "http://192.168.1.10:11434/v1/chat/completions",
        "qwen2.5:1.5b",
        "Run 'ollama serve' on your PC on the same Wi-Fi (no API key needed)."
    )
}

data class LocalModelSpec(
    val tier: AiTier,
    val fileName: String,
    val displayName: String,
    val approxSizeLabel: String,
    val downloadUrl: String,
    val instructions: String
)

data class AiConfig(
    val activeTier: AiTier = AiTier.ZERO_RAM,
    val preset: CustomApiPreset = CustomApiPreset.GEMINI,
    val apiBaseUrl: String = CustomApiPreset.GEMINI.baseUrl,
    val apiKey: String = "",
    val modelId: String = CustomApiPreset.GEMINI.defaultModel
)

object AiSettingsStore {
    private const val PREFS = "shree_ai_settings_v1"
    private const val K_TIER = "active_tier"
    private const val K_PRESET = "api_preset"
    private const val K_URL = "api_base_url"
    private const val K_KEY = "api_key"
    private const val K_MODEL = "api_model"

    val LOCAL_MODELS = listOf(
        LocalModelSpec(
            tier = AiTier.LOCAL_TINY_NLP,
            fileName = "minilm-l6-v2-q8.onnx",
            displayName = "All-MiniLM-L6-v2 (ONNX Q8)",
            approxSizeLabel = "~23 MB",
            downloadUrl = "https://huggingface.co/Xenova/all-MiniLM-L6-v2/resolve/main/onnx/model_quantized.onnx",
            instructions = "One-time Wi-Fi download stored privately in app files. Used for semantic formula lookup and document search without sending any data online."
        ),
        LocalModelSpec(
            tier = AiTier.LOCAL_MICRO_LLM,
            fileName = "smollm2-135m-instruct-q4_k_m.gguf",
            displayName = "SmolLM2-135M-Instruct (GGUF)",
            approxSizeLabel = "~105 MB",
            downloadUrl = "https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/resolve/main/SmolLM2-135M-Instruct-Q4_K_M.gguf",
            instructions = "Open-source Apache-2.0 micro LLM from HuggingFace. Download once on Wi-Fi; works fully offline afterwards. You can also place a custom .gguf file in ShreeWorkspace/Models."
        )
    )

    fun load(context: Context): AiConfig {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val tier = runCatching { AiTier.valueOf(sp.getString(K_TIER, AiTier.ZERO_RAM.name) ?: AiTier.ZERO_RAM.name) }
            .getOrDefault(AiTier.ZERO_RAM)
        val preset = runCatching { CustomApiPreset.valueOf(sp.getString(K_PRESET, CustomApiPreset.GEMINI.name) ?: CustomApiPreset.GEMINI.name) }
            .getOrDefault(CustomApiPreset.GEMINI)
        return AiConfig(
            activeTier = tier,
            preset = preset,
            apiBaseUrl = sp.getString(K_URL, preset.baseUrl).orEmpty().ifBlank { preset.baseUrl },
            apiKey = sp.getString(K_KEY, "").orEmpty(),
            modelId = sp.getString(K_MODEL, preset.defaultModel).orEmpty().ifBlank { preset.defaultModel }
        )
    }

    fun save(context: Context, config: AiConfig) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(K_TIER, config.activeTier.name)
            .putString(K_PRESET, config.preset.name)
            .putString(K_URL, config.apiBaseUrl.trim())
            .putString(K_KEY, config.apiKey.trim())
            .putString(K_MODEL, config.modelId.trim())
            .apply()
    }

    fun modelsDir(context: Context): File = File(context.filesDir, "ai_models").apply { mkdirs() }

    fun modelFile(context: Context, spec: LocalModelSpec): File = File(modelsDir(context), spec.fileName)

    fun hasValidModelHeader(file: File, spec: LocalModelSpec): Boolean {
        if (!file.exists() || file.length() < 1024L * 1024L) return false
        return runCatching {
            file.inputStream().use { ins ->
                val head = ByteArray(16)
                val read = ins.read(head)
                if (read < 4) return@runCatching false
                val textHead = String(head, 0, read, Charsets.US_ASCII)
                // Reject HTML error pages mistakenly saved during redirects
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

    fun isModelDownloaded(context: Context, spec: LocalModelSpec): Boolean =
        hasValidModelHeader(modelFile(context, spec), spec)

    fun downloadedSizeMb(context: Context, spec: LocalModelSpec): String {
        val f = modelFile(context, spec)
        if (!f.exists()) return "0 MB"
        return String.format(java.util.Locale.US, "%.1f MB", f.length() / (1024.0 * 1024.0))
    }

    fun deleteModel(context: Context, spec: LocalModelSpec): Boolean {
        val f = modelFile(context, spec)
        return !f.exists() || f.delete()
    }

    // Real streaming HTTP downloader for one-time open-source local model weights (supports redirects)
    suspend fun downloadModel(
        context: Context,
        spec: LocalModelSpec,
        onProgress: (percent: Int, downloadedMb: Float, totalMb: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val target = modelFile(context, spec)
        val tmp = File(target.parentFile, "${spec.fileName}.part")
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
