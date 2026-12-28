package me.priyanshu.vetrowave.desktop.voice.assistant

import com.music.bitchord.data.Http
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface SttResult {
    data class Success(val text: String, val remainingRequests: String?, val alternatives: List<String> = emptyList()) : SttResult
    data class RateLimited(val retryAfterSeconds: Int, val remainingRequests: String?) : SttResult
    data class Error(val message: String, val code: Int = 0) : SttResult
}

sealed interface KeyTestResult {
    data class Ok(val detail: String) : KeyTestResult
    data class Failed(val reason: String) : KeyTestResult
}

data class ResolvedDesktopAssistantResult(
    val intent: AssistantIntent,
    val customReply: String? = null,
)

object DesktopGroqWhisperAdapter {
    private const val TRANSCRIPTIONS_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
    private const val MODELS_URL = "https://api.groq.com/openai/v1/models"
    private const val MODEL_ID = "whisper-large-v3-turbo"
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var rateLimitResetAtMs: Long = 0L

    fun remainingCooldownSeconds(): Int =
        ((rateLimitResetAtMs - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)

    suspend fun testApiKey(apiKey: String): KeyTestResult = withContext(Dispatchers.IO) {
        val clean = apiKey.trim()
        if (clean.isEmpty()) return@withContext KeyTestResult.Failed("Enter a Groq API key first")
        val conn = (URL(MODELS_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 8_000; readTimeout = 8_000
            setRequestProperty("Authorization", "Bearer $clean")
            setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
        }
        try {
            val code = conn.responseCode
            val remaining = conn.getHeaderField("x-ratelimit-remaining-requests")
            return@withContext when (code) {
                in 200..299 -> KeyTestResult.Ok("Groq verified (whisper-large-v3-turbo ready${remaining?.let { " • Remaining: $it" } ?: ""})")
                401, 403 -> KeyTestResult.Failed("Invalid Groq API key (HTTP $code)")
                429 -> KeyTestResult.Failed("Rate limited (retry in ${parseRetryAfter(conn.getHeaderField("retry-after"))}s)")
                else -> KeyTestResult.Failed("Groq returned HTTP $code")
            }
        } catch (t: Throwable) {
            return@withContext KeyTestResult.Failed(t.message ?: "Network error")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun transcribe(wavBytes: ByteArray, wakeHint: String, languageCode: String = "auto"): SttResult = withContext(Dispatchers.IO) {
        val key = DesktopAssistantSettings.groqKey.value.trim()
        if (key.isEmpty()) return@withContext SttResult.Error("Add Groq API key in Settings -> Vio (Beta)")
        val wait = remainingCooldownSeconds()
        if (wait > 0) return@withContext SttResult.RateLimited(wait, "0")

        val boundary = "VetroDesktopVio-${UUID.randomUUID()}"
        val body = buildMultipart(boundary, wavBytes, wakeHint, languageCode)
        val conn = (URL(TRANSCRIPTIONS_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 10_000; readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $key")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setFixedLengthStreamingMode(body.size)
        }
        try {
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            val remaining = conn.getHeaderField("x-ratelimit-remaining-requests")
            if (code == 429) {
                val retry = parseRetryAfter(conn.getHeaderField("retry-after"))
                rateLimitResetAtMs = System.currentTimeMillis() + retry * 1000L
                DesktopAssistantSettings.log("Groq STT HTTP 429 retry=${retry}s")
                return@withContext SttResult.RateLimited(retry, remaining)
            }
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) return@withContext SttResult.Error("Groq STT error (HTTP $code)", code)
            val text = runCatching { json.parseToJsonElement(raw).jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }.getOrDefault("").trim()
            SttResult.Success(text, remaining)
        } catch (t: Throwable) {
            SttResult.Error(t.message ?: "Transcription failed")
        } finally {
            conn.disconnect()
        }
    }

    private fun parseRetryAfter(raw: String?): Int = raw?.trim()?.toDoubleOrNull()?.toInt()?.coerceIn(1, 300) ?: 15

    private fun buildMultipart(boundary: String, wavBytes: ByteArray, wakeHint: String, languageCode: String): ByteArray {
        val out = ByteArrayOutputStream(wavBytes.size + 1024)
        fun part(name: String, filename: String? = null, contentType: String? = null) {
            out.write("--$boundary\r\n".toByteArray())
            val disp = if (filename != null) "Content-Disposition: form-data; name=\"$name\"; filename=\"$filename\"\r\n" else "Content-Disposition: form-data; name=\"$name\"\r\n"
            out.write(disp.toByteArray())
            if (contentType != null) out.write("Content-Type: $contentType\r\n".toByteArray())
            out.write("\r\n".toByteArray())
        }
        part("model"); out.write(MODEL_ID.toByteArray()); out.write("\r\n".toByteArray())
        part("response_format"); out.write("json".toByteArray()); out.write("\r\n".toByteArray())
        if (languageCode != "auto" && languageCode.isNotBlank()) {
            part("language"); out.write(languageCode.toByteArray()); out.write("\r\n".toByteArray())
        }
        part("prompt"); out.write("VetroWave music assistant. Wake: $wakeHint. Commands may be English, Hindi, Urdu, Spanish, Portuguese, French or Arabic.".toByteArray()); out.write("\r\n".toByteArray())
        part("file", "command.wav", "audio/wav"); out.write(wavBytes); out.write("\r\n--$boundary--\r\n".toByteArray())
        return out.toByteArray()
    }
}

object DesktopGeminiSttAdapter {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var rateLimitResetAtMs: Long = 0L

    fun remainingCooldownSeconds(): Int = ((rateLimitResetAtMs - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)

    suspend fun transcribe(wavBytes: ByteArray, geminiKey: String, langLabel: String): SttResult = withContext(Dispatchers.IO) {
        val wait = remainingCooldownSeconds()
        if (wait > 0) return@withContext SttResult.RateLimited(wait, null)
        val b64 = Base64.getEncoder().encodeToString(wavBytes)
        val payload = """{"contents":[{"parts":[{"text":"Transcribe accurately in the spoken language ($langLabel). Output plain text only."},{"inline_data":{"mime_type":"audio/wav","data":"$b64"}}]}]}"""
        for (model in listOf("gemini-2.5-flash", "gemini-2.0-flash")) {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${geminiKey.trim()}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 15_000
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                conn.outputStream.use { it.write(payload.toByteArray()) }
                val code = conn.responseCode
                if (code == 404) continue
                if (code == 429) {
                    rateLimitResetAtMs = System.currentTimeMillis() + 20_000L
                    return@withContext SttResult.RateLimited(20, null)
                }
                if (code !in 200..299) return@withContext SttResult.Error("Gemini STT HTTP $code", code)
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val text = runCatching {
                    json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("text")?.jsonPrimitive?.content.orEmpty()
                }.getOrDefault("").trim()
                return@withContext SttResult.Success(text, null)
            } catch (t: Throwable) {
                return@withContext SttResult.Error(t.message ?: "Gemini STT failed")
            } finally {
                conn.disconnect()
            }
        }
        SttResult.Error("Gemini STT unavailable")
    }
}

object DesktopOpenAiSttAdapter {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var rateLimitResetAtMs: Long = 0L

    fun remainingCooldownSeconds(): Int = ((rateLimitResetAtMs - System.currentTimeMillis() + 999L) / 1000L).toInt().coerceAtLeast(0)

    suspend fun transcribe(wavBytes: ByteArray, openAiKey: String, wakeHint: String, languageCode: String): SttResult = withContext(Dispatchers.IO) {
        val wait = remainingCooldownSeconds()
        if (wait > 0) return@withContext SttResult.RateLimited(wait, null)
        val boundary = "VetroOai-${UUID.randomUUID()}"
        val out = ByteArrayOutputStream(wavBytes.size + 512)
        fun p(n: String, f: String? = null, c: String? = null) {
            out.write("--$boundary\r\n".toByteArray())
            out.write((if (f != null) "Content-Disposition: form-data; name=\"$n\"; filename=\"$f\"\r\n" else "Content-Disposition: form-data; name=\"$n\"\r\n").toByteArray())
            if (c != null) out.write("Content-Type: $c\r\n".toByteArray())
            out.write("\r\n".toByteArray())
        }
        p("model"); out.write("whisper-1".toByteArray()); out.write("\r\n".toByteArray())
        if (languageCode != "auto" && languageCode.isNotBlank()) {
            p("language"); out.write(languageCode.toByteArray()); out.write("\r\n".toByteArray())
        }
        p("prompt"); out.write("VetroWave music assistant. Wake: $wakeHint.".toByteArray()); out.write("\r\n".toByteArray())
        p("file", "cmd.wav", "audio/wav"); out.write(wavBytes); out.write("\r\n--$boundary--\r\n".toByteArray())
        val body = out.toByteArray()
        val conn = (URL("https://api.openai.com/v1/audio/transcriptions").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 18_000
            setRequestProperty("Authorization", "Bearer ${openAiKey.trim()}")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setFixedLengthStreamingMode(body.size)
        }
        try {
            conn.outputStream.use { it.write(body) }
            val code = conn.responseCode
            if (code == 429) {
                rateLimitResetAtMs = System.currentTimeMillis() + 30_000L
                return@withContext SttResult.RateLimited(30, null)
            }
            if (code !in 200..299) return@withContext SttResult.Error("OpenAI STT HTTP $code", code)
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val text = runCatching { json.parseToJsonElement(raw).jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }.getOrDefault("").trim()
            SttResult.Success(text, null)
        } catch (t: Throwable) {
            SttResult.Error(t.message ?: "OpenAI STT error")
        } finally {
            conn.disconnect()
        }
    }
}

object DesktopWhisperManager {
    private const val WIN_BIN_ZIP_URL = "https://github.com/ggml-org/whisper.cpp/releases/download/b5907/whisper-bin-x64.zip"

    fun vioDir(): File = File(
        System.getenv("LOCALAPPDATA") ?: File(System.getProperty("user.home"), ".vetrowave").absolutePath,
        "VetroWave/vio",
    ).apply { mkdirs() }

    fun cliExecutable(): File = File(vioDir(), "whisper-cli.exe")
    fun serverExecutable(): File = File(vioDir(), "whisper-server.exe")
    fun modelFile(tier: DesktopWhisperModelTier): File = File(vioDir(), tier.filename)
    fun isTierInstalled(tier: DesktopWhisperModelTier): Boolean = modelFile(tier).let { it.isFile && it.length() >= 30_000_000L }
    fun isAnyTierInstalled(): Boolean = DesktopWhisperModelTier.entries.any(::isTierInstalled)

    fun refreshStatus() {
        val binOk = serverExecutable().isFile || cliExecutable().isFile || File(DesktopAssistantSettings.localWhisperBinaryPath.value).isFile
        val tiers = DesktopWhisperModelTier.entries.filter(::isTierInstalled).map { it.id }.toSet()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(binaryInstalled = binOk, installedTiers = tiers)
        }
        DesktopSherpaTtsEngine.refreshStatus()
        DesktopLocalLlmEngine.refreshStatus()
    }

    @Volatile
    private var installInFlight = false
    @Volatile
    private var lastAutoInstallAttemptMs = 0L
    private val downloadMutex = Mutex()

    suspend fun ensureRecommendedOfflineDefaultAsync() {
        refreshStatus()
        val isWin = System.getProperty("os.name").orEmpty().lowercase().contains("win")
        val hasServerOrCli = !isWin || serverExecutable().isFile || cliExecutable().isFile
        if (hasServerOrCli && isAnyTierInstalled()) return
        val hasFastBase = isTierInstalled(DesktopWhisperModelTier.BASE_Q5)
        val hasAccurateSmall = isTierInstalled(DesktopWhisperModelTier.SMALL_Q5)
        if (LocalWhisperHookAdapter.isConfigured() && hasServerOrCli && hasFastBase && hasAccurateSmall) return
        val now = System.currentTimeMillis()
        if (installInFlight || (now - lastAutoInstallAttemptMs) < 60_000L) return
        installInFlight = true
        lastAutoInstallAttemptMs = now
        try {
            // Download ultra-fast BASE_Q5 (57 MB, ~0.5s) first so PC recognition works in seconds,
            // then follow immediately with SMALL_Q5 (181 MB, ~1.2s) for multilingual Hindi/Hinglish escalation.
            if (!hasFastBase || !hasServerOrCli) {
                downloadTier(DesktopWhisperModelTier.BASE_Q5)
            }
            if (!isTierInstalled(DesktopWhisperModelTier.SMALL_Q5)) {
                downloadTier(DesktopWhisperModelTier.SMALL_Q5)
            }
        } finally {
            installInFlight = false
        }
    }

    suspend fun downloadTier(tier: DesktopWhisperModelTier) = withContext(Dispatchers.IO) {
        downloadMutex.withLock {
        refreshStatus()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(downloading = true, progress = 0.02f, detail = "Preparing ${tier.label}...")
        }
        val dir = vioDir()
        val zipFile = File(dir, "whisper-bin-x64.zip.part")
        val modelPart = File(dir, "${tier.filename}.part")
        try {
            val needWinBin = System.getProperty("os.name").orEmpty().lowercase().contains("win") &&
                (!serverExecutable().isFile && !cliExecutable().isFile)
            if (needWinBin) {
                LocalWhisperHookAdapter.shutdownServer()
                DesktopAssistantSettings.updateWhisperStatus {
                    it.copy(downloading = true, progress = 0.04f, detail = "Downloading Whisper CPU engine...")
                }
                downloadFile(WIN_BIN_ZIP_URL, zipFile) { frac ->
                    DesktopAssistantSettings.updateWhisperStatus {
                        it.copy(downloading = true, progress = 0.04f + frac * 0.14f, detail = "Downloading Whisper engine (${(frac * 100).toInt()}%)...")
                    }
                }
                java.util.zip.ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val leaf = File(entry.name).name
                        if (!entry.isDirectory && (leaf.endsWith(".exe", true) || leaf.endsWith(".dll", true))) {
                            if (leaf.equals("whisper-cli.exe", true) || leaf.equals("main.exe", true) ||
                                leaf.equals("whisper-server.exe", true) || leaf.endsWith(".dll", true)
                            ) {
                                val outTarget = File(dir, leaf)
                                // Skip overwriting locked in-use binaries/DLLs if already present on disk.
                                if (!outTarget.isFile || outTarget.length() <= 0L) {
                                    runCatching {
                                        outTarget.outputStream().buffered().use { out -> zis.copyTo(out) }
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                zipFile.delete()
            }

            val dest = modelFile(tier)
            if (!isTierInstalled(tier)) {
                downloadFile(tier.downloadUrl, modelPart) { frac, gotMb, totalMb ->
                    DesktopAssistantSettings.updateWhisperStatus {
                        val totalText = if (totalMb > 0) " / $totalMb MB" else ""
                        it.copy(downloading = true, progress = 0.18f + frac * 0.80f, detail = "Downloading ${tier.id}: $gotMb MB$totalText")
                    }
                }
                if (dest.exists()) dest.delete()
                modelPart.renameTo(dest)
            }

            DesktopAssistantSettings.setDesktopWhisperTier(tier)
            val chosenBin = serverExecutable().takeIf { it.isFile } ?: cliExecutable().takeIf { it.isFile }
            if (chosenBin != null) {
                DesktopAssistantSettings.setLocalWhisperPaths(chosenBin.absolutePath, dest.absolutePath)
            }
            refreshStatus()
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(downloading = false, progress = 1f, detail = "${tier.label} Ready ✓")
            }
            DesktopAssistantSettings.log("Whisper ready offline: bin=${chosenBin?.name}, model=${dest.name}")
        } catch (t: Throwable) {
            zipFile.delete()
            modelPart.delete()
            DesktopAssistantSettings.log("Whisper download failed: ${t.message}")
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(downloading = false, progress = 0f, detail = "Download failed: ${t.message}")
            }
        }
        }
    }

    fun removeTier(tier: DesktopWhisperModelTier) {
        LocalWhisperHookAdapter.shutdownServer()
        val f = modelFile(tier)
        if (f.exists()) f.delete()
        if (DesktopAssistantSettings.localWhisperModelPath.value == f.absolutePath) {
            DesktopAssistantSettings.setLocalWhisperPaths(DesktopAssistantSettings.localWhisperBinaryPath.value, "")
        }
        refreshStatus()
    }

    private val downloadHttp = Http.client.newBuilder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    private fun downloadFile(url: String, dest: File, onFrac: (Float) -> Unit) =
        downloadFile(url, dest) { frac, _, _ -> onFrac(frac) }

    private fun downloadFile(url: String, dest: File, onProg: (Float, Long, Long) -> Unit) {
        dest.parentFile?.mkdirs()
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
                    .get()
                    .build()
                downloadHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} for $url")
                    }
                    val body = resp.body
                    val total = body.contentLength()
                    var got = 0L
                    body.byteStream().buffered().use { inp ->
                        dest.outputStream().buffered().use { out ->
                            val buf = ByteArray(65_536)
                            while (true) {
                                val n = inp.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n)
                                got += n
                                val frac = if (total > 0L) (got.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0.35f
                                onProg(frac, got / (1024L * 1024L), total.coerceAtLeast(0L) / (1024L * 1024L))
                            }
                        }
                    }
                }
                return
            } catch (t: Throwable) {
                lastError = t
                dest.delete()
                if (attempt == 0) Thread.sleep(1_200L)
            }
        }
        throw lastError ?: IllegalStateException("Download failed for $url")
    }
}

object LocalWhisperHookAdapter {
    private val json = Json { ignoreUnknownKeys = true }
    private val serverLock = Any()
    private val inferHttp = Http.client.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val serverPool = java.util.concurrent.ConcurrentHashMap<String, Pair<Process, Int>>()

    private fun resolvedCliBinary(): File? {
        val vioDir = DesktopWhisperManager.vioDir()
        val saved = File(DesktopAssistantSettings.localWhisperBinaryPath.value)
        if (saved.isFile && !saved.name.equals("whisper-server.exe", ignoreCase = true)) return saved
        return listOf("whisper-cli.exe", "main.exe").map { File(vioDir, it) }.firstOrNull { it.isFile }
    }

    private fun resolvedPrimaryModel(): File? {
        val chosenTier = DesktopAssistantSettings.desktopWhisperTier.value
        val baseModel = DesktopWhisperManager.modelFile(DesktopWhisperModelTier.BASE_Q5).takeIf { it.isFile && it.length() >= 30_000_000L }
        val smallModel = DesktopWhisperManager.modelFile(DesktopWhisperModelTier.SMALL_Q5).takeIf { it.isFile && it.length() >= 30_000_000L }
        val exactChosen = DesktopWhisperManager.modelFile(chosenTier).takeIf { it.isFile && it.length() >= 30_000_000L }
        // Fast BASE_Q5 primary (~300ms warm, <250ms infer) -> escalates automatically to SMALL_Q5 when confidence is weak
        return baseModel
            ?: exactChosen
            ?: smallModel
            ?: File(DesktopAssistantSettings.localWhisperModelPath.value).takeIf { it.isFile && it.length() >= 30_000_000L }
            ?: DesktopWhisperModelTier.entries.map(DesktopWhisperManager::modelFile).firstOrNull { it.isFile && it.length() >= 30_000_000L }
    }

    private fun resolvedAccurateFallbackModel(): File? =
        DesktopWhisperManager.modelFile(DesktopWhisperModelTier.SMALL_Q5).takeIf { it.isFile && it.length() >= 30_000_000L }
            ?: DesktopWhisperManager.modelFile(DesktopWhisperModelTier.COMPACT_TURBO).takeIf { it.isFile && it.length() >= 30_000_000L }

    fun hasSeparateAccurateFallback(): Boolean {
        val p = resolvedPrimaryModel() ?: return false
        val a = resolvedAccurateFallbackModel() ?: return false
        return p.absolutePath != a.absolutePath
    }

    private fun resolvedPair(): Pair<File, File>? {
        val bin = DesktopWhisperManager.serverExecutable().takeIf { it.isFile }
            ?: resolvedCliBinary()
            ?: return null
        val model = resolvedPrimaryModel() ?: return null
        return bin to model
    }

    fun isConfigured(): Boolean = resolvedPair() != null

    internal fun buildCleanWhisperPrompt(wakeHint: String, biasingStrings: List<String> = emptyList()): String {
        val cleanWake = wakeHint.trim().ifBlank { "Vio" }
        val biased = biasingStrings
            .map { it.trim() }
            .filter { it.length in 2..42 }
            .distinct()
            .take(16)
            .joinToString(", ")
        return if (biased.isNotEmpty()) {
            "Play song, Pause, Resume, Next, Previous, $biased. Hey $cleanWake. Hindi, Hinglish, English music."
        } else {
            "Play song, Pause, Resume, Next song, Previous, Like, Sleep timer. Hey $cleanWake. VetroWave music assistant in Hindi, Hinglish, and English."
        }
    }

    internal fun cleanWhisperTranscriptOutput(rawStdout: String): String {
        val lines = rawStdout.lines().map { it.trim() }.filter { line ->
            line.isNotEmpty() &&
                !line.startsWith("[") &&
                !line.startsWith("whisper_") &&
                !line.startsWith("ggml_") &&
                !line.startsWith("system_info:") &&
                !line.startsWith("main:") &&
                !line.startsWith("load_backend:") &&
                !line.startsWith("read_audio_data:") &&
                !line.startsWith("error:") &&
                !line.startsWith("warning:") &&
                !line.contains("decoding with miniaudio", ignoreCase = true) &&
                !line.contains("reading audio data from", ignoreCase = true)
        }
        return lines.joinToString(" ")
            .replace(Regex("\\[(?:BLANK_AUDIO|MUSIC|SILENCE|NOISE|INAUDIBLE|APPLAUSE)\\]", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("\\((?:music|silence|noise|inaudible)\\)", RegexOption.IGNORE_CASE), " ")
            .replace('♪', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun shutdownServer() {
        synchronized(serverLock) {
            serverPool.values.forEach { (proc, _) -> runCatching { proc.destroyForcibly() } }
            serverPool.clear()
        }
    }

    /** Warm whisper-server removed in favor of single-engine sherpa-onnx (no Tier-2 escalation). */
    fun warmDefaultServer() = Unit

    private fun ensureWarmServer(serverExe: File, model: File, threads: Int): Int? = null

    suspend fun transcribe(
        wavBytes: ByteArray,
        languageCode: String = "auto",
        wakeHint: String = "",
        biasingStrings: List<String> = emptyList(),
        preferAccurateFallback: Boolean = false,
    ): SttResult = withContext(Dispatchers.IO) {
        val model = (if (preferAccurateFallback) resolvedAccurateFallbackModel() else null)
            ?: resolvedPrimaryModel()
            ?: return@withContext SttResult.Error("Local Whisper model not configured")
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(4, 12)
        val effectiveLang = languageCode.trim().lowercase().ifBlank { "auto" }
        val prompt = buildCleanWhisperPrompt(wakeHint, biasingStrings)

        val cliBin = resolvedCliBinary() ?: return@withContext SttResult.Error("Local Whisper CLI not configured")
        val tmpWav = File.createTempFile("vio_cmd_", ".wav")
        try {
            tmpWav.writeBytes(wavBytes)
            val args = mutableListOf(
                cliBin.absolutePath,
                "-m", model.absolutePath,
                "-f", tmpWav.absolutePath,
                "-t", threads.toString(),
                "-l", effectiveLang,
                "-bo", "1",
                "-bs", "1",
                "-ac", "384",
                "-sns",
                "-nt", "-np",
                "--prompt", prompt,
            )
            val proc = ProcessBuilder(args).apply {
                directory(cliBin.parentFile)
                redirectError(ProcessBuilder.Redirect.DISCARD)
            }.start()
            val outBuf = StringBuilder()
            val readerThread = Thread {
                runCatching { proc.inputStream.bufferedReader().forEachLine { line -> outBuf.appendLine(line) } }
            }.apply { isDaemon = true; start() }
            val finished = proc.waitFor(24, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@withContext SttResult.Error("Local Whisper timed out")
            }
            runCatching { readerThread.join(500) }
            val text = cleanWhisperTranscriptOutput(outBuf.toString())
            if (text.isBlank()) SttResult.Error("Empty local transcript")
            else SttResult.Success(text, null)
        } catch (t: Throwable) {
            SttResult.Error(t.message ?: "Local Whisper failed")
        } finally {
            tmpWav.delete()
        }
    }
}

object DesktopWindowsSpeechAdapter {
    @Volatile
    private var cachedInstalled: Boolean? = null

    fun isAvailable(): Boolean {
        cachedInstalled?.let { return it }
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
            cachedInstalled = false
            return false
        }
        val ok = runCatching {
            val proc = ProcessBuilder(
                "powershell", "-NoProfile", "-Command",
                "Add-Type -AssemblyName System.Speech; [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers().Count",
            ).redirectErrorStream(true).start()
            val finished = proc.waitFor(4, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return false
            }
            val out = proc.inputStream.bufferedReader().readText().trim()
            (out.lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0) > 0
        }.getOrDefault(false)
        cachedInstalled = ok
        return ok
    }

    suspend fun transcribe(wavBytes: ByteArray, wakeHint: String = ""): SttResult = withContext(Dispatchers.IO) {
        if (!isAvailable()) return@withContext SttResult.Error("Windows Speech recognizer not installed")
        val tmpWav = File.createTempFile("vio_win_stt_", ".wav")
        try {
            tmpWav.writeBytes(wavBytes)
            val safePath = tmpWav.absolutePath.replace("'", "''")
            val safeWake = wakeHint.replace("'", "").ifBlank { "Vio" }
            val script = """
                Add-Type -AssemblyName System.Speech
                ${'$'}rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
                ${'$'}choices = New-Object System.Speech.Recognition.Choices("Hey $safeWake","Play","Pause","Resume","Next song","Previous song","Stop")
                ${'$'}wakeG = New-Object System.Speech.Recognition.Grammar((New-Object System.Speech.Recognition.GrammarBuilder(${'$'}choices)))
                ${'$'}wakeG.Priority = 127
                ${'$'}rec.LoadGrammar(${'$'}wakeG)
                ${'$'}rec.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
                ${'$'}rec.SetInputToWaveFile('$safePath')
                ${'$'}res = ${'$'}rec.Recognize()
                ${'$'}rec.Dispose()
                if (${'$'}res) { ${'$'}res.Text }
            """.trimIndent()
            val proc = ProcessBuilder("powershell", "-NoProfile", "-Command", script).redirectErrorStream(true).start()
            val outBuf = StringBuilder()
            val readerThread = Thread {
                runCatching { proc.inputStream.bufferedReader().forEachLine { line -> outBuf.appendLine(line) } }
            }.apply { isDaemon = true; start() }
            val finished = proc.waitFor(6, java.util.concurrent.TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return@withContext SttResult.Error("Windows Speech timed out")
            }
            runCatching { readerThread.join(400) }
            val out = outBuf.toString().trim()
            if (out.isBlank()) SttResult.Error("Didn't catch that") else SttResult.Success(out.lines().last().trim(), null)
        } catch (t: Throwable) {
            SttResult.Error(t.message ?: "Windows Speech recognition error")
        } finally {
            tmpWav.delete()
        }
    }
}

object DesktopIntentResolver {
    private val json = Json { ignoreUnknownKeys = true }

    private val barePlayLeadWords = setOf(
        "play", "paly", "plai", "प्ले",
        "bajao", "chalao", "sunao", "lagao", "बजाओ", "चलाओ", "सुनाओ",
        "toca", "reproduce", "pon", "joue", "mets",
    )

    private val nonMusicPlayIdioms = setOf(
        "games", "a game", "game", "around", "along", "fair", "safe", "it safe",
        "it cool", "dumb", "dead", "hard to get", "with me", "with fire", "hooky",
        "by ear", "the fool", "a role", "a part", "sports", "football", "cricket",
        "shayari", "shairi", "sher", "kavita", "poem", "story", "kahani", "joke", "chutkula", "kissa",
    )

    private fun isNonMusicPlayIdiom(rawTarget: String): Boolean {
        val normIdiom = rawTarget.trim().lowercase()
        return nonMusicPlayIdioms.any { idiom ->
            normIdiom == idiom || normIdiom.startsWith("$idiom ") || normIdiom.endsWith(" $idiom")
        }
    }

    private val realPlayWords = setOf(
        "play", "plays", "played", "playing", "player", "players", "playlist", "playlists",
        "playback", "playbill", "playboy", "playdate", "playful", "playfully", "playfulness",
        "playground", "playgrounds", "playhouse", "playmate", "playmates", "playoff", "playoffs",
        "playpen", "playroom", "playset", "playsuit", "plaything", "playthings", "playtime",
        "playwright", "playwrights", "playability", "playable",
    )

    private fun normalizeMergedWhisperWords(input: String): String {
        val exactCompounds = mapOf(
            "playsomething" to "play something", "playsong" to "play song", "playsongs" to "play songs",
            "playmusic" to "play music", "playliked" to "play liked", "skipsong" to "skip song",
            "skipthis" to "skip this", "nextsong" to "next song", "pausemusic" to "pause music",
            "pausesong" to "pause song", "stopmusic" to "stop music", "resumemusic" to "resume music",
        )
        return input.split(Regex("\\s+")).joinToString(" ") { tok ->
            val low = tok.lowercase()
            exactCompounds[low] ?: when {
                low.startsWith("play") && low.length >= 9 && low !in realPlayWords && tok.drop(4).all { it.isLetter() } ->
                    "play " + tok.drop(4)
                else -> tok
            }
        }
    }

    fun parseSpokenChoiceIndex(
        raw: String,
        wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
        maxChoices: Int = 3,
    ): Int? {
        val stripped = WakeWordMatcher.stripWakeGreeting(raw, wakeWord)
            .trim()
            .trimEnd('.', '!', '?', ',', ' ')
            .lowercase()
        if (stripped.isEmpty()) return null
        val isYes = stripped in setOf("yes", "yeah", "yep", "yup", "sure", "okay", "ok", "haan", "ha", "हाँ", "हां")
        if (isYes && maxChoices >= 1) return 0
        val isFirst = Regex("^(?:play\\s+)?(?:the\\s+)?(?:first|1st|option\\s+1|option\\s+one|number\\s+1|number\\s+one|one|1|pehla|pehli|पहला|पहली|एक)(?:\\s+(?:one|song|track))?$").matches(stripped)
        if (isFirst && maxChoices >= 1) return 0
        val isSecond = Regex("^(?:play\\s+)?(?:the\\s+)?(?:second|2nd|option\\s+2|option\\s+two|number\\s+2|number\\s+two|two|2|doosra|dusra|दूसरा|दूसरी|दो)(?:\\s+(?:one|song|track))?$").matches(stripped)
        if (isSecond && maxChoices >= 2) return 1
        val isThird = Regex("^(?:play\\s+)?(?:the\\s+)?(?:third|3rd|option\\s+3|option\\s+three|number\\s+3|number\\s+three|three|3|teesra|tisra|तीसरा|तीसरी|तीन)(?:\\s+(?:one|song|track))?$").matches(stripped)
        if (isThird && maxChoices >= 3) return 2
        return null
    }

    /** True if the raw text looks like a control/UI command (must NEVER fall through to song search). */
    fun isNonPlayControlText(rawTranscript: String, wakeWord: WakeWord): Boolean {
        val low = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord)
            .trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
            .lowercase()
        if (low.isBlank()) return true
        return Regex("^(?:open|close|hide|show|switch\\s+to|exit|leave|back\\s+to|full\\s*screen|sleep|leap\\s+time|status\\s+limo|timer|time\\s+of|volume|queue|mini\\s*player|mute|unmute|pause|stop|next|skip|previous|repeat|shuffle|turn\\s+(?:on|off)|enable|disable|set\\s+|cancel\\s+|ओपन|क्लोज|बंद|खोलो|वॉल्यूम|टाइमर|स्लीप|फुल\\s*स्क्रीन|स्विच)\\b").containsMatchIn(low) ||
            Regex("\\bfor\\s+(?:\\d+|one|two|three|four|five|ten|fifteen|twenty|thirty|forty|fifty|sixty)\\s+minutes?\\b").containsMatchIn(low) ||
            Regex("\\b(?:timer|queue|mini\\s*player|full\\s*screen|main\\s+window|volume|sleep\\s+time|leap\\s+time|status\\s+limo)\\b").containsMatchIn(low)
    }

    fun extractMisheardPlayCandidates(
        rawTranscript: String,
        wakeWord: WakeWord,
        candidateArtists: List<String> = emptyList(),
    ): List<String> {
        val cleaned = normalizeMergedWhisperWords(
            WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' '),
        ).replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) return emptyList()
        val m = Regex("^(please|plasi|plasy|see)\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)
            ?: return emptyList()
        val prefix = m.groupValues[1].lowercase()
        val rest = m.groupValues[2].trim()
        if (rest.length < 4) return emptyList()
        val rawCandidates = buildList {
            when (prefix) {
                "please" -> {
                    add(rest)
                    val afterSee = rest.replaceFirst(Regex("^see\\s+", RegexOption.IGNORE_CASE), "").trim()
                    if (afterSee.isNotBlank() && afterSee != rest) add(afterSee)
                }
                "plasi", "plasy" -> { add("si $rest"); add(rest) }
                "see" -> { add(cleaned); add(rest) }
            }
        }.distinct()
        return rawCandidates.filter { cand ->
            val parsed = DesktopFuzzySongMatcher.parseTitleAndArtist(cand, candidateArtists)
            parsed.titlePart.length >= 2 && parsed.artistPart.length >= 2
        }
    }

    fun isBarePlayLeadCommand(rawTranscript: String, wakeWord: WakeWord): Boolean {
        val cleaned = normalizeMergedWhisperWords(WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')).lowercase()
        return cleaned in barePlayLeadWords
    }

    fun startsWithPlayLead(text: String): Boolean =
        text.trim().split(Regex("\\s+")).firstOrNull()?.lowercase().orEmpty() in barePlayLeadWords

    fun conciseSongTitle(rawTitle: String): String {
        var t = rawTitle.trim()
        if (t.isEmpty()) return ""
        t = t.replace(Regex("\\s+[|｜].*$"), "")
        t = t.replace(
            Regex("\\s*[(\\[]\\s*(?:from|feat\\.?|ft\\.?|with|official|lyric|lyrics|audio|video|full|version|live|acoustic|reprise|slowed|reverb|remaster|hd|4k)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE),
            "",
        )
        t = t.replace(Regex("\\s+[—–-]\\s+(?:official|lyric|from|full|audio|video|live|remaster).*$", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("\\s+(?:feat\\.?|ft\\.)\\s+.*$", RegexOption.IGNORE_CASE), "")
        t = t.replace(Regex("\\s+by\\s+.+$", RegexOption.IGNORE_CASE), "")
        return t.trim().trimEnd('-', '–', '—', '|').trim().ifBlank { rawTitle.trim() }
    }

    fun formatSongWithArtist(rawTitle: String, rawArtist: String): String {
        val cleanTitle = conciseSongTitle(rawTitle)
        val cleanArtist = rawArtist
            .trim()
            .replace(Regex("\\s*[|｜].*$"), "")
            .trim()
        if (cleanArtist.isBlank()) return cleanTitle
        if (cleanTitle.contains(cleanArtist, ignoreCase = true)) return cleanTitle
        return "$cleanTitle by $cleanArtist"
    }

    fun localizeArtistAnnouncement(artistName: String, langFamily: String): String = when (langFamily.lowercase()) {
        "hi" -> "सुनिए, $artistName के गाने"
        "ur" -> "اب سنیں، $artistName کے گانے"
        "es" -> "Reproduciendo canciones de $artistName"
        "pt" -> "Tocando músicas de $artistName"
        "fr" -> "Lecture des chansons de $artistName"
        "de" -> "Spiele Songs von $artistName"
        "it" -> "Riproduco brani di $artistName"
        "ja" -> "$artistName の曲を再生します"
        "ko" -> "$artistName 노래 재생 중"
        "ar" -> "جارٍ تشغيل أغاني $artistName"
        "ru" -> "Включаю песни $artistName"
        else -> "Playing songs from $artistName"
    }

    fun localizePlayAnnouncement(label: String, langFamily: String): String = when (langFamily.lowercase()) {
        "hi" -> "सुनिए, $label"
        "ur" -> "اب سنیں، $label"
        "es" -> "Reproduciendo $label"
        "pt" -> "Tocando $label"
        "fr" -> "Lecture de $label"
        "ar" -> "جارٍ تشغيل $label"
        "ru" -> "Включаю $label"
        else -> "Playing $label"
    }

    fun detectLanguageFamily(
        utterance: String,
        titleOrQuery: String = "",
        settingLang: AssistantLanguage = DesktopAssistantSettings.speechLanguage.value,
    ): String {
        val combined = "$utterance $titleOrQuery"
        when {
            Regex("[\\u0900-\\u097F]").containsMatchIn(combined) -> return "hi"
            Regex("[پچژگٹڈڑںھہئے]").containsMatchIn(combined) -> return "ur"
            Regex("[\\u0600-\\u06FF]").containsMatchIn(combined) -> return if (combined.lowercase().contains("urdu") || settingLang == AssistantLanguage.URDU) "ur" else "ar"
            Regex("[\\u0400-\\u04FF]").containsMatchIn(combined) -> return "ru"
        }
        val low = combined.lowercase()
        val activeUiLang = DesktopL10n.resolveLangCode()
        return when {
            Regex("[\\u3040-\\u30FF\\u4E00-\\u9FFF]").containsMatchIn(combined) -> if (Regex("[\\u3040-\\u30FF]").containsMatchIn(combined)) "ja" else "zh"
            Regex("[\\uAC00-\\uD7AF]").containsMatchIn(combined) -> "ko"
            Regex("[¡¿ñ]|\\b(reproduce|pon|cancion|canción|escuchar|buenos|buenas|hola|estoy|estás|gracias|música|temporizador)\\b").containsMatchIn(low) -> "es"
            Regex("[ãõç]|\\b(toca|tocar|música|ouvir|olá|obrigado|você)\\b").containsMatchIn(low) -> "pt"
            Regex("\\b(joue|mets|chanson|écouter|bonjour|salut|merci|musique|minuteur)\\b").containsMatchIn(low) -> "fr"
            Regex("\\b(spiele|spiel|pausiere|lieblingssongs|danke|hallo|musik|wetter)\\b").containsMatchIn(low) -> "de"
            Regex("\\b(riproduci|metti|canzone|ciao|grazie|musica)\\b").containsMatchIn(low) -> "it"
            Regex("\\b(hindi|bollywood|punjabi|bajao|chalao|sunao|lagao|gaana|gana|kaisi|kaise|mere liye|tum|tera|mera|pyar|ishq|dil|pehli dafa|kesariya|gharahua|tu aisa|arijit|osho jain)\\b").containsMatchIn(low) -> "hi"
            Regex("\\b(urdu|ghazal|qawwali|nusrat|rahat|abida)\\b").containsMatchIn(low) -> "ur"
            settingLang != AssistantLanguage.AUTO -> settingLang.whisperCode.lowercase()
            activeUiLang != "en" -> activeUiLang
            else -> "en"
        }
    }

    private fun normalizeSpokenNumbers(input: String): String {
        val numberMap = mapOf(
            "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
            "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9",
            "ten" to "10", "eleven" to "11", "twelve" to "12", "thirteen" to "13",
            "fourteen" to "14", "fifteen" to "15", "sixteen" to "16", "seventeen" to "17",
            "eighteen" to "18", "nineteen" to "19", "twenty" to "20", "thirty" to "30",
            "forty" to "40", "fifty" to "50", "sixty" to "60", "seventy" to "70",
            "eighty" to "80", "ninety" to "90", "hundred" to "100", "half an hour" to "30 minutes",
        )
        var text = input.replace(Regex("\\bhalf an hour\\b", RegexOption.IGNORE_CASE), "30 minutes")
        val tokens = text.split(Regex("\\s+")).toMutableList()
        val tens = mapOf("twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90)
        val ones = mapOf("one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9)
        val out = ArrayList<String>(tokens.size)
        var i = 0
        while (i < tokens.size) {
            val cur = tokens[i].lowercase()
            val tVal = tens[cur]
            if (tVal != null && i + 1 < tokens.size) {
                val oVal = ones[tokens[i + 1].lowercase()]
                if (oVal != null) {
                    out += (tVal + oVal).toString()
                    i += 2
                    continue
                }
            }
            out += numberMap[cur] ?: tokens[i]
            i++
        }
        return out.joinToString(" ")
    }

    fun parseCommandOnly(rawTranscript: String, wakeWord: WakeWord): AssistantIntent {
        val strippedWake = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
        val selectedLangs = DesktopAssistantSettings.selectedLanguages.value
        val tableNormalized = DesktopVoiceCommandsTable.normalizeCommand(strippedWake, selectedLangs)
        // Preserve original query casing for English phrases; only substitute when a multilingual command matched.
        val strippedLow = strippedWake.lowercase()
        val isCanonicalCmd = tableNormalized in setOf("pause", "resume", "next", "previous", "volume up", "volume down") ||
            (tableNormalized.startsWith("play ") && !Regex("^(?:play|put\\s+on|listen\\s+to|start)\\b").containsMatchIn(strippedLow))
        val candidateText = if (isCanonicalCmd) tableNormalized else strippedWake
        val cleaned = normalizeSpokenNumbers(normalizeMergedWhisperWords(candidateText))
        if (cleaned.isEmpty()) return AssistantIntent.Unknown
        val lower = cleaned.lowercase()
        when {
            Regex("^(?:please\\s+)?(?:pause|stop)(?:\\s+(?:the|this))?(?:\\s+(?:song|track|music|playback))?$").matches(lower) ||
                lower in setOf("pausa", "pausa la música", "pon pausa", "detener", "pare", "pausa a música", "mets en pause", "mets la musique en pause", "pausiere", "пауза", "поставь на паузу", "توقف", "ruko", "roko", "gaana roko", "रुको", "रोको") -> return AssistantIntent.Pause
            Regex("^(?:please\\s+)?(?:play|resume|continue)(?:\\s+(?:the|this))?(?:\\s+(?:song|track|music))?$").matches(lower) ||
                lower in setOf("continua", "continúa", "reanuda", "continue la musique", "weiterspielen", "продолжи", "استمر") -> return AssistantIntent.Resume
            Regex("^(?:please\\s+)?(?:(?:play|go\\s+to)\\s+(?:the\\s+)?)?(?:skip|next)(?:\\s+(?:this|the|to\\s+(?:the\\s+)?next))?(?:\\s+(?:song|track|one))?$").matches(lower) ||
                lower in setOf("siguiente", "siguiente canción", "proxima", "próxima", "próxima música", "suivant", "chanson suivante", "nächster song", "следующая песня", "التالي", "agla gana", "अगला गाना") -> return AssistantIntent.NextTrack
            Regex("^(?:please\\s+)?(?:previous|prev|back|go\\s+back|last\\s+song|previous\\s+song)$").matches(lower) ||
                lower in setOf("anterior", "canción anterior", "précédent", "vorheriger song", "предыдущая песня", "السابق") -> return AssistantIntent.PreviousTrack
            Regex("^(?:please\\s+)?(?:like|love|favorite|save)(?:\\s+(?:this|the))?(?:\\s+(?:song|track))?$").matches(lower) ||
                lower in setOf("me gusta", "gostei", "j'aime", "gefällt mir", "нравится") -> return AssistantIntent.LikeCurrent
            lower in setOf("close lyrics", "hide lyrics", "क्लोज लिरिक्स", "लिरिक्स बंद करो") -> return AssistantIntent.CloseLyrics
            lower.contains("lyrics") || lower in setOf("letra", "letras", "paroles", "songtext", "текст песни") -> return AssistantIntent.OpenLyrics
            lower == "shuffle" || lower == "shuffle on" || lower == "turn on shuffle" ||
                lower == "enable shuffle" || lower == "turn shuffle on" ||
                lower == "shuffle songs" || lower == "shuffle music" || lower == "shuffle my music" -> return AssistantIntent.ToggleShuffle(true)
            lower == "shuffle off" || lower == "turn off shuffle" || lower == "disable shuffle" || lower == "stop shuffle" -> return AssistantIntent.ToggleShuffle(false)
            lower.contains("what's the time") || lower.contains("what time") || lower == "time" || lower.contains("कितने बजे") ||
                lower.contains("qué hora") || lower.contains("que hora") || lower.contains("quelle heure") || lower.contains("wie spät") || lower.contains("который час") -> return AssistantIntent.CurrentTime
            lower.contains("what's the date") || lower.contains("today's date") || lower.contains("what day is today") ||
                lower.contains("qué fecha") || lower.contains("welches datum") || lower.contains("какое сегодня число") -> return AssistantIntent.CurrentDate
            lower.contains("what song") || lower.contains("what is playing") || lower.contains("what's playing") ||
                lower.contains("qué canción está") || lower.contains("quelle chanson") || lower.contains("что играет") -> return AssistantIntent.WhatIsPlaying
            Regex("^(?:please\\s+)?(?:play|put\\s+on|listen\\s+to|bajao|chalao|toca|reproduce|pon|joue|mets|spiele|включи|поставь|बजाओ|चलाओ)?\\s*(?:my\\s+|mis\\s+|minhas\\s+|mes\\s+|meine\\s+|мои\\s+)?(?:liked\\s+songs|favorite\\s+songs|canciones\\s+favoritas|músicas\\s+curtidas|titres\\s+likés|lieblingssongs|любимые\\s+треки|पसंदीदा\\s+गाने)$").matches(lower) ->
                return AssistantIntent.PlayLikedSongs
        }
        Regex("(?:skip|forward|seek|jump)(?:\\s+ahead)?\\s+(\\d+)\\s*(?:s|sec|seconds?)?").find(lower)?.let { m ->
            return AssistantIntent.SeekRelativeSeconds(m.groupValues[1].toIntOrNull() ?: 10)
        }
        Regex("(\\d+)\\s*(?:s|sec|seconds?)\\s*(?:skip|forward|ahead)").find(lower)?.let { m ->
            return AssistantIntent.SeekRelativeSeconds(m.groupValues[1].toIntOrNull() ?: 10)
        }
        Regex("(?:rewind|back|go\\s+back)\\s+(\\d+)\\s*(?:s|sec|seconds?)?").find(lower)?.let { m ->
            return AssistantIntent.SeekRelativeSeconds(-(m.groupValues[1].toIntOrNull() ?: 10))
        }
        if (lower in setOf(
                "restart", "restart song", "restart this song", "restart the song",
                "play from start", "play from the start", "play from beginning", "play from the beginning",
                "start over", "start again", "start this song again", "replay", "replay song", "replay this song", "replay the song",
                "play this song again", "play the song again", "play song again", "play it again", "play again",
                "dobara bajao", "phir se bajao", "दोबारा बजाओ", "फिर से बजाओ",
            )
        ) {
            return AssistantIntent.SeekRelativeSeconds(-36_000)
        }
        Regex("(?:set\\s+(?:the\\s+)?|make\\s+(?:the\\s+)?|keep\\s+(?:the\\s+)?|put\\s+(?:the\\s+)?|change\\s+(?:the\\s+)?|turn\\s+(?:the\\s+)?)?(?:volume|volumen|le\\s+volume|lautstärke|громкость|awaz|आवाज़)\\s*(?:to|at|on|a|à|auf|на)?\\s*(\\d{1,3})\\s*(?:%|percent|per\\s+cent|por\\s+ciento)?").find(lower)?.let { m ->
            return AssistantIntent.SetVolumePercent((m.groupValues[1].toIntOrNull() ?: 50).coerceIn(0, 100))
        }
        Regex("^(\\d{1,3})\\s*(?:%|percent|per\\s+cent)\\s+(?:of\\s+)?volume$").find(lower)?.let { m ->
            return AssistantIntent.SetVolumePercent((m.groupValues[1].toIntOrNull() ?: 50).coerceIn(0, 100))
        }
        if (lower in setOf("mute", "mute volume", "volume zero")) return AssistantIntent.SetVolumePercent(0)
        if (lower in setOf("volume up", "turn up volume", "turn up the volume", "increase volume", "increase the volume", "raise volume", "raise the volume", "turn it up", "louder", "awaz badhao", "आवाज़ बढ़ाओ")) return AssistantIntent.AdjustVolumePercent(15)
        if (lower in setOf("volume down", "turn down volume", "turn down the volume", "decrease volume", "decrease the volume", "lower volume", "lower the volume", "turn it down", "quieter", "awaz kam karo", "आवाज़ कम करो")) return AssistantIntent.AdjustVolumePercent(-15)
        when {
            lower in setOf("repeat off", "turn off repeat", "turn repeat off", "disable repeat", "stop repeat", "loop off") ->
                return AssistantIntent.SetRepeatMode("off")
            lower in setOf("repeat one", "repeat this song", "repeat song", "loop this song", "loop song", "loop on", "repeat on", "repeat", "enable repeat") ->
                return AssistantIntent.SetRepeatMode("one")
            lower in setOf("repeat all", "repeat queue", "repeat playlist", "loop playlist", "loop all") ->
                return AssistantIntent.SetRepeatMode("all")
        }
        if (lower in setOf("cancel sleep timer", "cancel timer", "cancel the sleep timer", "turn off sleep timer", "sleep timer off", "stop sleep timer", "cancela el temporizador", "annule le minuteur", "timer stoppen")) return AssistantIntent.CancelSleepTimer
        if (lower in setOf("stop after this song", "sleep after this song", "pause after this song")) return AssistantIntent.SetSleepTimerAfterTrack
        Regex("(?:stop|sleep|pause)(?:\\s+playing|\\s+music)?\\s+after\\s+(\\d{1,2})\\s+(?:songs?|tracks?)").find(lower)?.let { m ->
            return AssistantIntent.StopAfterSongs((m.groupValues[1].toIntOrNull() ?: 1).coerceIn(1, 50))
        }
        if (lower in setOf("undo", "undo that", "revert", "revert that")) return AssistantIntent.UndoLastAction
        if (lower in setOf("play this artist", "more from this artist", "this artist")) return AssistantIntent.PlayThisArtist
        if (lower in setOf("play more like this", "more like this")) return AssistantIntent.StartRadio
        // Open/close Queue, Mini Player, Lyrics (including mishearings like "open Q", "open cue", "ओपन क्यों")
        if (lower in setOf("open queue", "show queue", "open q", "open cue", "open kyu", "open kyoo", "ओपन क्यों", "क्यू खोलो")) {
            return AssistantIntent.SetQueueOpen(true)
        }
        if (lower in setOf("close queue", "hide queue", "close q", "close cue", "क्लोज क्यों", "क्यू बंद करो")) {
            return AssistantIntent.SetQueueOpen(false)
        }
        if (lower in setOf("open mini player", "open miniplayer", "show mini player", "show miniplayer", "switch to mini player", "switch to miniplayer", "mini player kholo", "ओपन मिनी प्लेयर", "मिनी प्लेयर खोलो", "स्विच टू मिनी प्लेयर")) {
            return AssistantIntent.SetMiniPlayerOpen(true)
        }
        if (lower in setOf("close mini player", "close miniplayer", "hide mini player", "hide miniplayer", "exit mini player", "exit miniplayer", "back to main window", "main window", "mini player band karo", "क्लोज मिनी प्लेयर", "मिनी प्लेयर बंद करो")) {
            return AssistantIntent.SetMiniPlayerOpen(false)
        }
        if (lower in setOf("full screen", "fullscreen", "switch to full screen", "switch to fullscreen", "open full screen", "open fullscreen", "enter full screen", "full screen karo", "fullscreen karo", "फुल स्क्रीन", "फुल स्क्रीन करो")) {
            return AssistantIntent.SetFullScreen(true)
        }
        if (lower in setOf("exit full screen", "exit fullscreen", "close full screen", "close fullscreen", "leave full screen", "leave fullscreen", "full screen band karo", "fullscreen band karo", "फुल स्क्रीन बंद करो")) {
            return AssistantIntent.SetFullScreen(false)
        }
        if (lower in setOf("close lyrics", "hide lyrics", "क्लोज लिरिक्स", "लिरिक्स बंद करो")) {
            return AssistantIntent.CloseLyrics
        }
        Regex("^(?:no,?\\s+|nahi,?\\s+|नहीं,?\\s+)(?:i\\s+(?:mean|meant)\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val corr = m.groupValues[1].trim()
            if (corr.isNotBlank() && corr.lowercase() !in setOf("thanks", "thank you", "never mind", "cancel")) {
                return AssistantIntent.CorrectLastQuery(corr)
            }
        }
        Regex("^(?:i\\s+(?:mean|meant))\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val corr = m.groupValues[1].trim()
            if (corr.isNotBlank()) return AssistantIntent.CorrectLastQuery(corr)
        }
        // Sleep timer + common speech mishearings ("Sleep time of 15 minutes", "Leap time of 15 minutes", "Status limo for 10 minutes")
        Regex("(?:(?:set|start|turn\\s+on|put|enable|create)\\s+(?:a\\s+|the\\s+)?sleep\\s+timer|(?:set|start)\\s+(?:a\\s+)?timer|sleep\\s+time(?:r)?|leap\\s+time(?:r)?|status\\s+limo|limo|sleep|timer|pon\\s+(?:un\\s+)?temporizador|define\\s+(?:um\\s+)?timer|mets\\s+(?:un\\s+)?minuteur|stelle\\s+(?:einen\\s+)?timer|поставь\\s+таймер|stop\\s+(?:music|playing)?|pause\\s+(?:music|playing)?)\\s*(?:for\\s+|of\\s+|in\\s+|after\\s+|to\\s+|on\\s+|de\\s+|pour\\s+|auf\\s+|на\\s+)?(\\d{1,3})\\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|minutos|minuten|минут|घंटे|मिनट)?").find(lower)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 30
            val u = m.groupValues[2]
            return AssistantIntent.SetSleepTimerMinutes((if (u.startsWith("h") || u == "घंटे") n * 60 else n).coerceIn(1, 720))
        }
        Regex("(?:set\\s+(?:a\\s+|the\\s+)?)?(\\d{1,3})[-\\s]+(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|minutos|minuten|минут|मिनट)\\s+(?:sleep\\s+)?(?:timer|temporizador|minuteur|таймер)").find(lower)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 30
            return AssistantIntent.SetSleepTimerMinutes((if (m.groupValues[2].startsWith("h")) n * 60 else n).coerceIn(1, 720))
        }
        if (lower in setOf("sleep timer", "set sleep timer", "set a sleep timer", "turn on sleep timer", "enable sleep timer", "start sleep timer", "put a sleep timer")) {
            return AssistantIntent.SetSleepTimerMinutes(30)
        }
        if (lower in setOf("unmute", "unmute volume", "unmute audio")) return AssistantIntent.UnmuteVolume
        if (lower in setOf("download", "download this", "download this song", "download song", "download current song", "save offline")) {
            return AssistantIntent.DownloadCurrent
        }
        if (lower in setOf("start radio", "play radio", "similar songs", "play similar songs", "radio mode")) {
            return AssistantIntent.StartRadio
        }
        if (lower in setOf("convert to video", "switch to video", "play video", "video mode", "watch video")) {
            return AssistantIntent.ToggleVideoMode(true)
        }
        if (lower in setOf("convert to audio", "switch to audio", "audio mode", "audio only")) {
            return AssistantIntent.ToggleVideoMode(false)
        }
        if (lower in setOf("karaoke", "karaoke on", "turn on karaoke", "enable karaoke", "karaoke mode")) {
            return AssistantIntent.ToggleKaraoke(true)
        }
        if (lower in setOf("karaoke off", "turn off karaoke", "disable karaoke")) {
            return AssistantIntent.ToggleKaraoke(false)
        }
        if (lower in setOf("add to queue", "add this to queue", "add this song to queue", "queue this", "queue this song")) {
            return AssistantIntent.AddCurrentToQueue
        }
        Regex("^(?:please\\s+|can\\s+you\\s+)?(?:add|queue|put)\\s+(.+?)\\s+(?:to|in|on)\\s+(?:the\\s+|my\\s+)?(?:queue|up\\s+next)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank() && q.lowercase() !in setOf("this", "this song", "it")) return AssistantIntent.AddToQueue(q)
        }
        Regex("^(?:please\\s+|can\\s+you\\s+)?play\\s+(.+?)\\s+next$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val q = m.groupValues[1].trim()
            if (q.isNotBlank() && q.lowercase() !in setOf("song", "track", "one")) return AssistantIntent.PlayNext(q)
        }
        Regex("^(?:please\\s+|can\\s+you\\s+)?(?:add|put|save)\\s+(?:this\\s+|the\\s+current\\s+)?(?:(?:song|track)\\s+)?(?:to|in|into)\\s+(?:my\\s+)?(?:playlist\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val pl = m.groupValues[1].replace(Regex("\\s+playlist$", RegexOption.IGNORE_CASE), "").trim()
            if (pl.isNotEmpty() && !pl.equals("queue", ignoreCase = true)) return AssistantIntent.AddToPlaylist(pl)
        }
        Regex("^(?:please\\s+)?(?:play|put\\s+on|bajao|chalao)\\s+(?:all\\s+|top\\s+)?(?:songs|tracks|music|gane)\\s+(?:by|of|from)\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            if (m.groupValues[1].isNotBlank()) return AssistantIntent.PlayQuery(m.groupValues[1].trim(), "artist")
        }
        Regex("^(?:please\\s+)?(?:play|put\\s+on|listen\\s+to|open|start|bajao|chalao|प्ले|चलाओ)\\s+(?:a\\s+|an\\s+|the\\s+|some\\s+|my\\s+)?(?:(.+?)\\s+)?playlists?\\s+(?:by|of|from)\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val plName = m.groupValues[1].trim().replace(Regex("^(?:a|an|the|some|my)\\s+", RegexOption.IGNORE_CASE), "").trim()
            val artistName = m.groupValues[2].trim()
            val combined = listOf(plName, artistName).filter { it.isNotBlank() }.joinToString(" ")
            if (combined.isNotBlank()) return AssistantIntent.PlayQuery(combined, "playlist")
        }
        Regex("^(?:please\\s+|zara\\s+)?(?:play\\s+|bajao\\s+|chalao\\s+|प्ले\\s+)?(.+?)(?:'s\\s+|\\s+(?:ki|ka|ke|की|का|के)\\s+)playlist(?:\\s+(?:bajao|chalao|play|बजाओ|चलाओ))?$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val t = m.groupValues[1].replace(Regex("^(?:play|bajao|chalao|प्ले)\\s+", RegexOption.IGNORE_CASE), "").trim()
            if (t.isNotBlank() && !t.equals("my", ignoreCase = true)) return AssistantIntent.PlayQuery(t, "playlist")
        }
        Regex("^(?:please\\s+)?(?:play|put\\s+on|open|bajao|chalao)\\s+(?:a\\s+|the\\s+|my\\s+)?playlists?\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val target = m.groupValues[1].replace(Regex("^(?:by|of|from)\\s+", RegexOption.IGNORE_CASE), "").trim()
            if (target.isNotBlank()) return AssistantIntent.PlayQuery(target, "playlist")
        }
        // De-join "Playpal" -> "play pal", "Playpal by Talwinder" -> "play pal by Talwinder" (never search "Paypal"!).
        Regex("^play([a-z]{2,})(.*)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val target = "${m.groupValues[1]}${m.groupValues[2]}".trim()
            if (target.isNotBlank() && !isNonMusicPlayIdiom(target)) {
                return AssistantIntent.PlayQuery(target, "song")
            }
        }
        val playMatch = Regex(
            "^(?:please\\s+|just\\s+|now\\s+|ok\\s+|okay\\s+|yeah\\s+|zara\\s+|can\\s+you\\s+|could\\s+you\\s+)?(?:play\\s+kar\\s+do|play\\s+karo|plays|play's|play|paly|plai|pley|pla|ple|plague|pl|clay|blair|blay|place|put\\s+on|listen\\s+to|queue|bajao|chalao|sunao|lagao|toca|reproduce|pon|joue|mets|a|प्लेय|पले|प्लाय|प्ले|बजाओ|चलाओ|सुनाओ)(?:[,:\\-\\s]+|\\.\\s+)(.+)$",
            RegexOption.IGNORE_CASE,
        ).find(cleaned)
        if (playMatch != null) {
            val rawTarget = playMatch.groupValues[1]
                .replace(Regex("\\s+(?:please|now|right\\s+now)$", RegexOption.IGNORE_CASE), "")
                .trim()
            if (rawTarget.isNotEmpty() && !isNonMusicPlayIdiom(rawTarget)) {
                val lowT = rawTarget.lowercase()
                if (lowT in setOf("my liked songs", "liked songs", "favorite songs")) return AssistantIntent.PlayLikedSongs
                val kind = when {
                    rawTarget.endsWith(" album", true) -> "album"
                    rawTarget.endsWith(" playlist", true) -> "playlist"
                    rawTarget.endsWith(" songs", true) -> "artist"
                    else -> "song"
                }
                val clean = rawTarget.replace(Regex("^(?:my\\s+)?(?:song|playlist|album)\\s+", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("\\s+(?:playlist|album|song|songs)$", RegexOption.IGNORE_CASE), "").trim().ifEmpty { rawTarget }
                return AssistantIntent.PlayQuery(clean, kind)
            }
        }
        val hindiSuffixMatch = Regex(
            "^(.+?)(?:[,\\s]+)(?:(?:song|gaana|gana|गाना)\\s+)?(?:baja\\s+do|chala\\s+do|laga\\s+do|suna\\s+do|play\\s+kar\\s+do|play\\s+karo|bajao|chalao|sunao|lagao|बजा\\s+दो|चला\\s+दो|लगा\\s+दो|सुना\\s+दो|प्ले\\s+कर\\s+दो|प्ले\\s+करो|प्ले|बजाइए|चलाइए|सुनाइए|बजाओ|चलाओ|सुनाओ|लगाओ)$",
            RegexOption.IGNORE_CASE,
        ).find(cleaned)
        if (hindiSuffixMatch != null) {
            val rawTarget = hindiSuffixMatch.groupValues[1].trim()
            if (!isNonMusicPlayIdiom(rawTarget)) {
                val kind = when {
                    rawTarget.endsWith(" playlist", true) -> "playlist"
                    rawTarget.endsWith(" album", true) -> "album"
                    else -> "song"
                }
                val target = rawTarget.replace(Regex("\\s+(?:playlist|album|song|gaana|gana|गाना)$", RegexOption.IGNORE_CASE), "").trim()
                if (target.isNotEmpty()) return AssistantIntent.PlayQuery(target, kind)
            }
        }
        return AssistantIntent.Unknown
    }

    fun parseLocal(rawTranscript: String, wakeWord: WakeWord, userName: String? = null): AssistantIntent {
        val cmd = parseCommandOnly(rawTranscript, wakeWord)
        if (cmd != AssistantIntent.Unknown) return cmd
        val cleaned = normalizeMergedWhisperWords(
            WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' '),
        )
        if (cleaned.isEmpty()) return AssistantIntent.Unknown
        val lower = cleaned.lowercase()
        val safeName = userName?.trim()?.takeIf { it.isNotBlank() }
        val firstName = safeName?.substringBefore(' ')?.trim()?.takeIf { it.isNotBlank() } ?: safeName
        return when {
            lower in setOf("what is my name", "what's my name", "whats my name", "do you know my name", "who am i", "tell me my name", "say my name") ->
                AssistantIntent.SpeakReply(if (safeName != null) "Your name is $safeName." else "You haven't entered your name yet.")
            lower in setOf("mera naam kya hai", "मेरा नाम क्या है", "मेरा नाम बताओ", "मैं कौन हूँ") ->
                AssistantIntent.SpeakReply(if (safeName != null) "आपका नाम $safeName है।" else "आपने अभी तक अपना नाम दर्ज नहीं किया है।")
            lower in setOf("how are you", "how r u", "how are you doing", "how do you do", "how's it going", "hows it going") ->
                AssistantIntent.SpeakReply("I'm doing great and ready to help!")
            lower in setOf("how was your day", "hows your day", "how's your day", "how is your day", "did you have a good day") ->
                AssistantIntent.SpeakReply("It's been great, especially now that we're listening together!")
            lower in setOf("what do you like", "what are your favorite songs", "what music do you like") ->
                AssistantIntent.SpeakReply("I love discovering good music with you! Tell me any song or mood.")
            lower in setOf("tumhara din kaisa tha", "aapka din kaisa raha", "din kaisa tha") ->
                AssistantIntent.SpeakReply("Mera din badhiya raha! Aapka din kaisa raha?")
            lower in setOf("what's up", "whats up", "sup", "what is up") ->
                AssistantIntent.SpeakReply("All good here! Tell me what song you want or ask me anything.")
            lower in setOf("are you there", "you there", "are you listening", "are you awake", "hello you there") ->
                AssistantIntent.SpeakReply("I'm right here listening!")
            lower in setOf("tell me a joke", "say a joke", "joke") ->
                AssistantIntent.SpeakReply("Why did the singer climb a ladder? To reach the high notes!")
            lower in setOf("ek joke sunao", "joke sunao") ->
                AssistantIntent.SpeakReply("Gaana gaane wala seedhi kyon chadha? Kyunki high notes pakadne the!")
            lower in setOf("i love you", "love you") ->
                AssistantIntent.SpeakReply("Thank you! Ask me for your favorite music anytime.")
            lower in setOf("welcome", "you're welcome", "youre welcome", "you are welcome", "no problem", "anytime", "my pleasure") ->
                AssistantIntent.SpeakReply("Glad to help! Just call me anytime.")
            lower in setOf("ok", "okay", "alright", "cool", "nice", "great", "awesome", "good", "badhiya", "theek hai", "अच्छा", "ठीक है") ->
                AssistantIntent.SpeakReply("Got it! Let me know if you want to play anything.")
            lower in setOf("good morning", "morning") ->
                AssistantIntent.SpeakReply(if (firstName != null) "Good morning, $firstName! What would you like to listen to?" else "Good morning! What would you like to listen to?")
            lower in setOf("good afternoon", "afternoon") ->
                AssistantIntent.SpeakReply("Good afternoon! What would you like to listen to?")
            lower in setOf("good evening", "evening") ->
                AssistantIntent.SpeakReply("Good evening! Ready to play some music?")
            lower in setOf("good night") ->
                AssistantIntent.SpeakReply(if (firstName != null) "Good night, $firstName! Let me know if you want relaxing music." else "Good night! Let me know if you want relaxing music.")
            lower in setOf("kaisi ho", "kaise ho", "tum kaisi ho", "tum kaise ho", "aap kaisi ho", "aap kaise ho", "aap kaise hain", "kya haal hai", "kya haal", "sab theek") ->
                AssistantIntent.SpeakReply("Main bilkul theek hoon! Aap batao, kya sunna hai?")
            lower in setOf("कैसी हो", "कैसे हो", "तुम कैसी हो", "तुम कैसे हो", "आप कैसी हैं", "आप कैसे हैं", "क्या हाल है") ->
                AssistantIntent.SpeakReply("मैं बिल्कुल ठीक हूँ! आप बताओ, क्या सुनना है?")
            lower in setOf("kya kar rahi ho", "kya kar rahe ho", "क्या कर रही हो", "क्या कर रहे हो") ->
                AssistantIntent.SpeakReply("Bas aapka gaana play karne ka wait kar rahi hoon!")
            lower in setOf("tum kaun ho", "aap kaun ho", "tumhara naam kya hai", "तुम कौन हो", "आपका नाम क्या है", "who are you", "what is your name", "what's your name") ->
                AssistantIntent.SpeakReply("I'm ${wakeWord.displayName}, your VetroWave voice assistant.")
            lower in setOf("what can you do", "help", "help me", "what do you do") ->
                AssistantIntent.SpeakReply("I can play any song, artist, album, or playlist, check the weather, and answer questions.")
            lower in setOf("namaste", "नमस्ते") -> AssistantIntent.SpeakReply("Namaste! Kya sunna hai?")
            lower in setOf("shukriya", "dhanyawad", "धन्यवाद", "शुक्रिया") -> AssistantIntent.SpeakReply("Koi baat nahi!")
            lower in setOf("maaf karna", "maaf kijiye", "माफ़ करना", "माफ करना") -> AssistantIntent.SpeakReply("Koi baat nahi! Bolo kya sunna hai?")
            lower in setOf("آپ کیسے ہیں", "کیا حال ہے", "کیسی ہو", "کیسے ہو", "السلام علیکم") ->
                AssistantIntent.SpeakReply("وعلیکم السلام! میں بالکل ٹھیک ہوں، بتائیں کون سا گانا سننا ہے؟")
            lower in setOf("شکریہ", "بہت شکریہ") -> AssistantIntent.SpeakReply("کوئی بات نہیں! ہمیشہ حاضر ہوں۔")
            lower in setOf("hola", "buenos dias", "buenas tardes", "buenos días") -> AssistantIntent.SpeakReply("¡Hola! ¿Qué te gustaría escuchar?")
            lower in setOf("como estas", "cómo estás", "que tal", "qué tal") -> AssistantIntent.SpeakReply("¡Estoy muy bien! ¿Qué canción quieres escuchar?")
            lower in setOf("gracias", "muchas gracias") -> AssistantIntent.SpeakReply("¡De nada!")
            lower in setOf("bonjour", "salut") -> AssistantIntent.SpeakReply("Bonjour ! Que voulez-vous écouter ?")
            lower in setOf("comment vas tu", "comment allez vous", "ça va", "ca va") -> AssistantIntent.SpeakReply("Je vais très bien ! Que veux-tu écouter ?")
            lower in setOf("merci", "merci beaucoup") -> AssistantIntent.SpeakReply("Avec plaisir !")
            lower in setOf("oi", "olá", "ola", "tudo bem", "como vai") -> AssistantIntent.SpeakReply("Tudo ótimo! O que você quer ouvir?")
            lower in setOf("obrigado", "obrigada", "valeu") -> AssistantIntent.SpeakReply("De nada!")
            lower in setOf("hallo", "guten tag", "wie geht's", "wie geht es dir", "wie gehts") -> AssistantIntent.SpeakReply("Mir geht es super! Welchen Song möchtest du hören?")
            lower in setOf("danke", "vielen dank") -> AssistantIntent.SpeakReply("Gern geschehen!")
            lower in setOf("привет", "как дела", "как ты") -> AssistantIntent.SpeakReply("У меня всё отлично! Какую песню включить?")
            lower in setOf("спасибо", "большое спасибо") -> AssistantIntent.SpeakReply("Пожалуйста!")
            lower in setOf("كيف حالك", "كيفك", "مرحبا", "اهلا", "أهلا", "شكرا", "شكراً") -> AssistantIntent.SpeakReply("أهلاً بك! أنا بخير، ماذا تحب أن تسمع الآن؟")
            lower in setOf("ciao", "come stai") -> AssistantIntent.SpeakReply("Tutto bene! Quale canzone vuoi ascoltare?")
            lower in setOf("grazie", "grazie mille") -> AssistantIntent.SpeakReply("Prego!")
            lower in setOf("こんにちは", "元気ですか", "お元気ですか") -> AssistantIntent.SpeakReply("元気ですよ！どの曲を再生しますか？")
            lower in setOf("ありがとう", "ありがとうございます") -> AssistantIntent.SpeakReply("どういたしまして！")
            lower in setOf("안녕하세요", "잘 지내세요") -> AssistantIntent.SpeakReply("잘 지내고 있어요! 어떤 노래를 틀어드릴까요?")
            lower in setOf("감사합니다", "고마워") -> AssistantIntent.SpeakReply("천만에요!")
            lower in setOf("hi", "hello", "hey") -> AssistantIntent.SpeakReply(if (firstName != null) "Hi $firstName! How can I help?" else "Hi! What can I play for you?")
            lower in setOf("thank you", "thanks", "thanks a lot") -> AssistantIntent.SpeakReply("You're welcome!")
            lower in setOf("sorry", "i'm sorry", "im sorry", "i am sorry", "my bad", "apologies") -> AssistantIntent.SpeakReply("No worries at all!")
            else -> AssistantIntent.Unknown
        }
    }

    fun parseWeatherQuery(rawTranscript: String, wakeWord: WakeWord): AssistantIntent.WeatherQuery? {
        val cleaned = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
        val lower = cleaned.lowercase()
        if (lower.contains("weather") || lower.contains("temperature") || lower.contains("forecast") ||
            lower.contains("mausam") || lower.contains("मौसम") || lower.contains("तापमान") ||
            lower.contains("tiempo") || lower.contains("clima") || lower.contains("tempo") ||
            lower.contains("météo") || lower.contains("meteo") || lower.contains("wetter") ||
            lower.contains("погод") || lower.contains("الطقس") || lower.contains("天気") || lower.contains("날씨")
        ) {
            val loc = Regex("\\b(?:in|at|for|en|em|à|dans|в|في|में|का)\\s+([\\p{L}\\s]{2,30})$", RegexOption.IGNORE_CASE).find(cleaned)?.groupValues?.get(1)?.trim()
                ?.takeIf { it.lowercase() !in setOf("today", "now", "right now", "outside", "आज", "hoy", "hoje", "heute", "сегодня") }
            return AssistantIntent.WeatherQuery(loc)
        }
        return null
    }

    private fun localizeApiKeyRequiredReply(langFamily: String): String = when (langFamily.lowercase()) {
        "hi" -> "ऐसे सवाल पूछने के लिए कृपया एक API कुंजी जोड़ें।"
        "ur" -> "ایسے سوالات پوچھنے کے لیے براہِ کرم ایک API کلید شامل کریں۔"
        "es" -> "Para hacer ese tipo de preguntas, por favor agrega una clave API."
        "pt" -> "Para fazer esse tipo de pergunta, adicione uma chave API."
        "fr" -> "Pour poser ce genre de questions, veuillez ajouter une clé API."
        "de" -> "Um solche Fragen zu stellen, füge bitte einen API-Schlüssel hinzu."
        "ar" -> "لطرح مثل هذه الأسئلة، يرجى إضافة مفتاح API."
        "ru" -> "Чтобы задавать такие вопросы, пожалуйста, добавьте ключ API."
        "it" -> "Per fare domande di questo tipo, aggiungi una chiave API."
        "ja" -> "このような質問をするには、APIキーを追加してください。"
        "ko" -> "이런 질문을 하려면 API 키를 추가해 주세요."
        else -> "To ask such questions, please add an API key."
    }

    private suspend fun queryFreeWebAnswer(utterance: String): AssistantIntent? = withContext(Dispatchers.IO) {
        val q = utterance.trim().trimEnd('?', '.', '!')
        if (q.length < 4 || q.split(Regex("\\s+")).size > 14) return@withContext null
        runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val ddgConn = (URL("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 2_200; readTimeout = 2_800
                setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
            }
            try {
                if (ddgConn.responseCode in 200..299) {
                    val obj = json.parseToJsonElement(ddgConn.inputStream.bufferedReader().use { it.readText() }).jsonObject
                    val rawAns = obj["AbstractText"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                        ?: obj["Answer"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                        ?: obj["Definition"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    if (!rawAns.isNullOrBlank()) {
                        val concise = rawAns.split(Regex("(?<=[.!?])\\s+")).take(2).joinToString(" ").trim().take(220)
                        if (concise.isNotEmpty()) return@withContext AssistantIntent.SpeakReply(concise)
                    }
                }
            } finally { ddgConn.disconnect() }
        }
        val topicMatch = Regex("^(?:who|what|where|when)\\s+(?:is|are|was|were)\\s+(?:the\\s+|a\\s+|an\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(q)
        val topic = topicMatch?.groupValues?.get(1)?.trim() ?: return@withContext null
        runCatching {
            val slug = URLEncoder.encode(topic.replace(" ", "_"), "UTF-8")
            val wikiConn = (URL("https://en.wikipedia.org/api/rest_v1/page/summary/$slug").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 2_200; readTimeout = 2_800
                setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
            }
            try {
                if (wikiConn.responseCode in 200..299) {
                    val obj = json.parseToJsonElement(wikiConn.inputStream.bufferedReader().use { it.readText() }).jsonObject
                    val extract = obj["extract"]?.jsonPrimitive?.content.orEmpty()
                    if (extract.isNotBlank()) {
                        val concise = extract.split(Regex("(?<=[.!?])\\s+")).take(2).joinToString(" ").trim().take(220)
                        if (concise.isNotEmpty()) return@withContext AssistantIntent.SpeakReply(concise)
                    }
                }
            } finally { wikiConn.disconnect() }
        }
        null
    }

    suspend fun resolveWithFallback(
        transcript: String,
        wakeWord: WakeWord,
        nowPlaying: String? = null,
        userName: String? = null,
        history: List<Pair<String, String>> = emptyList(),
    ): ResolvedDesktopAssistantResult {
        val localCmd = parseCommandOnly(transcript, wakeWord)
        if (localCmd != AssistantIntent.Unknown) return ResolvedDesktopAssistantResult(localCmd)
        val cleaned = WakeWordMatcher.stripWakeGreeting(transcript, wakeWord).trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
        if (cleaned.isBlank()) return ResolvedDesktopAssistantResult(AssistantIntent.Unknown)

        val offlineOnly = DesktopAssistantSettings.sttProvider.value == DesktopSttProvider.LOCAL_WHISPER_HOOK
        parseWeatherQuery(transcript, wakeWord)?.let { w ->
            if (!offlineOnly) return ResolvedDesktopAssistantResult(w)
        }

        val offlineChat = parseLocal(transcript, wakeWord, userName)
        if (offlineChat != AssistantIntent.Unknown) return ResolvedDesktopAssistantResult(offlineChat)

        val sysPrompt = """
            You are ${wakeWord.displayName}, the warm voice assistant inside VetroWave Desktop Music${userName?.takeIf { it.isNotBlank() }?.let { ", helping $it" } ?: ""}.
            Now playing: ${nowPlaying ?: "Nothing playing"}.
            Reply concisely in the SAME language the user spoke (English, Hindi, Urdu, Spanish, Portuguese, French, Arabic, or Russian). Never say "I don't know".
            To control VetroWave, put ONE tag at the start of line 1 followed by a short 1-sentence spoken confirmation on the next line:
            @play <song name> | @play_artist <artist> | @play_playlist <name> | @play_liked | @pause | @resume | @next | @previous | @like | @lyrics | @shuffle <on|off> | @repeat <one|all|off> | @sleep_timer <mins> | @add_playlist <name> | @volume <0-100> | @time | @date | @weather <city>
            ONLY emit @play when the user EXPLICITLY asks to play, put on, or listen to a song/artist/playlist. If user only says "play" or "resume" without a title, emit @resume (NEVER @play play). NEVER emit @play during normal conversation.
        """.trimIndent()

        if (!offlineOnly && DesktopAssistantSettings.llmFallbackEnabled.value) {
            val groqK = DesktopAssistantSettings.groqKey.value.trim()
            val oaiK = DesktopAssistantSettings.openAiKey.value.trim()
            val gemK = DesktopAssistantSettings.geminiKey.value.trim()
            groqK.takeIf { it.isNotEmpty() }?.let { k ->
                queryChat("https://api.groq.com/openai/v1/chat/completions", k, "llama-3.3-70b-versatile", cleaned, sysPrompt, history)?.let { return it }
            }
            oaiK.takeIf { it.isNotEmpty() }?.let { k ->
                queryChat("https://api.openai.com/v1/chat/completions", k, "gpt-4o-mini", cleaned, sysPrompt, history)?.let { return it }
            }
            gemK.takeIf { it.isNotEmpty() }?.let { k ->
                queryGeminiChat(k, cleaned, sysPrompt, history)?.let { return it }
            }
        }

        // Offline local PC LLM (Ollama or downloaded Qwen 2.5 GGUF) — works completely offline!
        if (DesktopAssistantSettings.llmFallbackEnabled.value) {
            DesktopLocalLlmEngine.queryLocalAnswer(cleaned, sysPrompt, history)?.let { localAns ->
                return parseWacosResponse(localAns)
            }
        }

        // Zero-key online instant Q&A fallback (DuckDuckGo + Wikipedia), skipped strictly in Offline Only mode
        if (!offlineOnly) {
            queryFreeWebAnswer(cleaned)?.let { return ResolvedDesktopAssistantResult(it) }
        }

        val looksLikeQuestion = cleaned.contains("?") || Regex(
            "\\b(what|whats|what's|who|when|where|why|how|tell|explain|define|translate|meaning|weather|news|is|are|can|could|do|does|did|will|would|should|kya|kaise|kab|kaun|kyu|kyon|batao|batana|samjhao|qué|quién|cuándo|dónde|cómo|cuál|explica|dime|quel|quelle|qui|quand|où|pourquoi|comment|explique|wie|was|warum|wer|wann|wo|что|как|кто|когда|где|почему)\\b",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(cleaned)
        if (!looksLikeQuestion) return ResolvedDesktopAssistantResult(AssistantIntent.Unknown)
        return ResolvedDesktopAssistantResult(
            AssistantIntent.SpeakReply(localizeApiKeyRequiredReply(detectLanguageFamily(cleaned))),
        )
    }

    private suspend fun queryGeminiChat(
        geminiKey: String,
        utterance: String,
        sysPrompt: String,
        history: List<Pair<String, String>>,
    ): ResolvedDesktopAssistantResult? = withContext(Dispatchers.IO) {
        val hist = buildString {
            for ((u, a) in history.takeLast(4)) append("User: $u\nAssistant: $a\n")
            append("User: $utterance")
        }
        val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$geminiKey").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 4_500; readTimeout = 8_500
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            val payload = """{"systemInstruction":{"parts":[{"text":${esc(sysPrompt)}}]},"contents":[{"role":"user","parts":[{"text":${esc(hist)}}]}],"generationConfig":{"temperature":0.6,"maxOutputTokens":400}}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            if (conn.responseCode !in 200..299) return@withContext null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val text = json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("text")?.jsonPrimitive?.content.orEmpty()
            parseWacosResponse(text)
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun queryChat(
        endpoint: String,
        key: String,
        model: String,
        utterance: String,
        sysPrompt: String,
        history: List<Pair<String, String>>,
    ): ResolvedDesktopAssistantResult? = withContext(Dispatchers.IO) {
        val msgs = buildString {
            append("""{"role":"system","content":${esc(sysPrompt)}}""")
            for ((u, a) in history.takeLast(4)) {
                append(""",{"role":"user","content":${esc(u)}},{"role":"assistant","content":${esc(a)}}""")
            }
            append(""",{"role":"user","content":${esc(utterance)}}""")
        }
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 5_000; readTimeout = 9_000
            setRequestProperty("Authorization", "Bearer $key"); setRequestProperty("Content-Type", "application/json")
        }
        try {
            conn.outputStream.use { it.write("""{"model":"$model","temperature":0.6,"max_tokens":400,"messages":[$msgs]}""".toByteArray()) }
            if (conn.responseCode !in 200..299) return@withContext null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val text = json.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
            parseWacosResponse(text)
        } catch (_: Throwable) {
            null
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseWacosResponse(rawText: String): ResolvedDesktopAssistantResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ResolvedDesktopAssistantResult(AssistantIntent.Unknown)
        val tagRegex = Regex("@(play_artist|play_playlist|play_album|play_liked|play|pause|resume|next|previous|like|lyrics|shuffle|repeat|sleep_timer|add_playlist|volume|weather|time|date)\\b(?:[ \\t]+([^\\r\\n*`]+))?", RegexOption.IGNORE_CASE)
        var intent: AssistantIntent? = null
        val spoken = ArrayList<String>()
        for (line in trimmed.lines()) {
            val l = line.trim().replace("**", "")
            val m = if (intent == null) tagRegex.find(l) else null
            if (m != null) {
                val tag = m.groupValues[1].lowercase()
                val arg = m.groupValues[2].trim().trimEnd('.', ',')
                intent = when (tag) {
                    "play" -> when {
                        arg.equals("liked songs", true) || arg.equals("my liked songs", true) -> AssistantIntent.PlayLikedSongs
                        arg.lowercase() in setOf("play", "paly", "plai", "resume", "continue", "pause", "stop", "प्ले", "बजाओ", "चलाओ") -> AssistantIntent.Resume
                        arg.isNotBlank() -> AssistantIntent.PlayQuery(arg, "song")
                        else -> null
                    }
                    "play_artist" -> if (arg.isNotBlank()) AssistantIntent.PlayQuery(arg, "artist") else null
                    "play_playlist" -> if (arg.isNotBlank()) AssistantIntent.PlayQuery(arg, "playlist") else null
                    "play_album" -> if (arg.isNotBlank()) AssistantIntent.PlayQuery(arg, "album") else null
                    "play_liked" -> AssistantIntent.PlayLikedSongs
                    "pause" -> AssistantIntent.Pause
                    "resume" -> AssistantIntent.Resume
                    "next" -> AssistantIntent.NextTrack
                    "previous" -> AssistantIntent.PreviousTrack
                    "like" -> AssistantIntent.LikeCurrent
                    "lyrics" -> AssistantIntent.OpenLyrics
                    "shuffle" -> AssistantIntent.ToggleShuffle(when (arg.lowercase()) { "on" -> true; "off" -> false; else -> null })
                    "repeat" -> AssistantIntent.SetRepeatMode(arg.ifBlank { "one" })
                    "sleep_timer" -> arg.filter { it.isDigit() }.toIntOrNull()?.let { AssistantIntent.SetSleepTimerMinutes(it) } ?: AssistantIntent.SetSleepTimerAfterTrack
                    "add_playlist" -> if (arg.isNotBlank()) AssistantIntent.AddToPlaylist(arg) else null
                    "volume" -> when (arg.lowercase()) {
                        "mute", "0" -> AssistantIntent.SetVolumePercent(0)
                        "up", "louder", "increase" -> AssistantIntent.AdjustVolumePercent(15)
                        "down", "quieter", "decrease" -> AssistantIntent.AdjustVolumePercent(-15)
                        else -> AssistantIntent.SetVolumePercent((arg.filter { it.isDigit() }.toIntOrNull() ?: 60).coerceIn(0, 100))
                    }
                    "weather" -> AssistantIntent.WeatherQuery(arg.takeIf { it.isNotBlank() })
                    "time" -> AssistantIntent.CurrentTime
                    "date" -> AssistantIntent.CurrentDate
                    else -> null
                }
            } else if (l.isNotBlank() && !l.startsWith("@")) {
                spoken += l
            }
        }
        val speech = spoken.joinToString(" ").trim().take(260)
        return when {
            intent != null -> ResolvedDesktopAssistantResult(intent, speech.takeIf { it.isNotBlank() })
            speech.isNotBlank() -> ResolvedDesktopAssistantResult(AssistantIntent.SpeakReply(speech))
            else -> ResolvedDesktopAssistantResult(AssistantIntent.Unknown)
        }
    }

    private fun esc(s: String): String = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}

class DesktopVioController(
    private val bridge: AssistantPlayerBridge,
) {
    private val errHandler = CoroutineExceptionHandler { _, t ->
        DesktopAssistantSettings.log("Vio Desktop error contained: ${t.message}")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + errHandler)
    private val detector = DesktopWakeDetector()
    val ttsEngine = DesktopTtsEngine()

    private val _state = MutableStateFlow(DesktopAssistantUiState())
    val state: StateFlow<DesktopAssistantUiState> = _state.asStateFlow()

    private var stage1Job: Job? = null
    private var stage2Job: Job? = null
    private var dismissJob: Job? = null
    private var previewJob: Job? = null
    private var autoSleepJob: Job? = null
    @Volatile
    private var previewing = false
    @Volatile
    private var pausedSleepEngaged = false
    @Volatile
    private var micYieldedToOtherApp = false
    private var micYieldJob: Job? = null

    private fun ensureMicYieldWatcher(enabled: Boolean) {
        if (!enabled) {
            micYieldJob?.cancel()
            micYieldJob = null
            if (micYieldedToOtherApp) {
                micYieldedToOtherApp = false
                DesktopAssistantSettings.log("MIC_YIELD resumed hands-free (watcher disabled)")
                evaluateStage1()
            }
            return
        }
        if (micYieldJob?.isActive == true) return
        micYieldJob = scope.launch(Dispatchers.IO) {
            while (true) {
                delay(2_000L)
                if (!DesktopAssistantSettings.yieldMicToOtherApps.value || !DesktopAssistantSettings.handsFreeEnabled.value) {
                    if (micYieldedToOtherApp) {
                        micYieldedToOtherApp = false
                        evaluateStage1()
                    }
                    continue
                }
                val otherApp = detectOtherAppUsingMic()
                val shouldYield = otherApp != null
                if (shouldYield != micYieldedToOtherApp) {
                    micYieldedToOtherApp = shouldYield
                    if (shouldYield) {
                        DesktopAssistantSettings.log("MIC_YIELD paused hands-free for '$otherApp'")
                        stage1Job?.cancel()
                    } else {
                        DesktopAssistantSettings.log("MIC_YIELD resumed hands-free")
                    }
                    evaluateStage1()
                }
            }
        }
    }

    /** Checks Windows 10/11 microphone consent store for any other active app (LastUsedTimeStop == 0). */
    private fun detectOtherAppUsingMic(): String? {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return null
        val keys = listOf(
            "HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\CapabilityAccessManager\\ConsentStore\\microphone\\NonPackaged",
            "HKCU\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\CapabilityAccessManager\\ConsentStore\\microphone",
        )
        for (key in keys) {
            val out = runCatching {
                val proc = ProcessBuilder("reg", "query", key, "/s", "/v", "LastUsedTimeStop")
                    .redirectErrorStream(true)
                    .start()
                proc.inputStream.bufferedReader().readText().also { proc.waitFor() }
            }.getOrNull() ?: continue
            var currentSubKey = ""
            for (line in out.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.startsWith("HKEY_")) {
                    currentSubKey = trimmed.substringAfterLast('\\')
                } else if (trimmed.startsWith("LastUsedTimeStop") && trimmed.endsWith("0x0")) {
                    val low = currentSubKey.lowercase()
                    if (low.isNotBlank() &&
                        !low.contains("vetrowave") &&
                        !low.contains("javaw.exe") &&
                        !low.contains("java.exe") &&
                        !low.contains("nvidia broadcast") &&
                        !low.contains("nvcontainer") &&
                        !low.contains("rtx voice") &&
                        !low.contains("voicemeeter") &&
                        !low.contains("audiodg") &&
                        !low.contains("steelseries") &&
                        !low.contains("nahimic") &&
                        !low.contains("realtek") &&
                        low != "nonpackaged"
                    ) {
                        return currentSubKey.substringAfterLast('#')
                    }
                }
            }
        }
        return null
    }
    @Volatile
    private var lastActivityAtMs: Long = System.currentTimeMillis()
    private val history = ArrayDeque<Pair<String, String>>()

    private var pendingChoiceStarters: Map<AssistantSongChoice, suspend () -> Unit> = emptyMap()
    private var pendingChoiceRawQuery: String = ""
    @Volatile private var lastPlayQueryForCorrection: String = ""

    fun undoLastAction() {
        scope.launch {
            val res = bridge.undoLastAction()
            val msg = res.getOrElse { it.message ?: "Nothing to undo" }
            _state.update {
                it.copy(
                    phase = if (res.isSuccess) AssistantPhase.CONFIRMED else AssistantPhase.ERROR,
                    statusText = msg,
                    canUndo = bridge.canUndo(),
                )
            }
            delay(1_100)
            cancelActiveCapture()
        }
    }

    init {
        DesktopWhisperManager.refreshStatus()
        DesktopSherpaKwsEngine.ensureAssetsExtracted()
        DesktopSherpaAsrEngine.refreshInstalled()
        DesktopVoskEngine.ensureBundledDefaults()
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (DesktopAssistantSettings.betaEnabled.value) {
                    // Single-engine sherpa-onnx preload only; whisper-server base/small removed.
                    DesktopSherpaAsrEngine.preloadInstalledOnce()
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                if (DesktopAssistantSettings.betaEnabled.value) {
                    DesktopVoskEngine.loadModel("en")
                    val l = DesktopVoskEngine.normalizeLangCode(DesktopAssistantSettings.speechLanguage.value.whisperCode)
                    if (l != "en" && DesktopVoskEngine.isModelAvailable(l)) DesktopVoskEngine.loadModel(l)
                    ttsEngine.warmCommonPhrases(
                        preset = DesktopAssistantSettings.voicePreset.value,
                        langFamily = DesktopL10n.resolveLangCode(),
                        gender = DesktopAssistantSettings.voiceGender.value,
                    )
                }
            }
            withContext(Dispatchers.Main) { syncFromSettings() }
        }
        syncFromSettings()
    }

    fun selectDisambiguatedSong(choice: AssistantSongChoice) {
        val starter = pendingChoiceStarters[choice] ?: return
        val origQ = pendingChoiceRawQuery
        pendingChoiceStarters = emptyMap()
        pendingChoiceRawQuery = ""
        dismissJob?.cancel()
        if (origQ.isNotBlank()) {
            DesktopAssistantSettings.recordLearnedSongCorrection(origQ, "${choice.title} by ${choice.artist}")
        }
        val label = DesktopIntentResolver.formatSongWithArtist(choice.title, choice.artist)
        val msg = DesktopIntentResolver.localizePlayAnnouncement(label, DesktopL10n.resolveLangCode())
        _state.update {
            it.copy(
                phase = AssistantPhase.CONFIRMED,
                statusText = msg,
                songChoices = emptyList(),
                errorDetail = null,
            )
        }
        scope.launch {
            starter.invoke()
            delay(900)
            cancelActiveCapture()
        }
    }

    fun syncFromSettings() {
        val beta = DesktopAssistantSettings.betaEnabled.value
        val micMuted = DesktopAssistantSettings.micMuted.value
        val keepMin = DesktopAssistantSettings.keepListeningMinimized.value
        if (beta && !DesktopWhisperManager.isAnyTierInstalled()) {
            scope.launch(Dispatchers.IO) { DesktopWhisperManager.ensureRecommendedOfflineDefaultAsync() }
        }
        _state.update {
            it.copy(
                betaEnabled = beta,
                wakeWord = DesktopAssistantSettings.wakeWord.value,
                handsFreeEnabled = DesktopAssistantSettings.handsFreeEnabled.value,
                keepListeningMinimized = keepMin,
                micMuted = micMuted,
                continuousConversation = DesktopAssistantSettings.continuousConversation.value,
                buttonStyle = DesktopAssistantSettings.buttonStyle.value,
                animationPreset = DesktopAssistantSettings.animationPreset.value,
                sttProvider = DesktopAssistantSettings.sttProvider.value,
                speakResponses = DesktopAssistantSettings.speakResponses.value,
                voiceGender = DesktopAssistantSettings.voiceGender.value,
                voicePreset = DesktopAssistantSettings.voicePreset.value,
                ttsProvider = DesktopAssistantSettings.ttsProvider.value,
                llmFallbackEnabled = DesktopAssistantSettings.llmFallbackEnabled.value,
                autoSleepEnabled = DesktopAssistantSettings.autoSleepEnabled.value,
                handsFreeAsleep = DesktopAssistantSettings.handsFreeAsleep.value,
                kwsBoostScore = DesktopAssistantSettings.kwsBoostScore.value,
                kwsThreshold = DesktopAssistantSettings.kwsThreshold.value,
                phase = if (!beta) AssistantPhase.DISABLED else if (micMuted) AssistantPhase.IDLE else it.phase,
                overlayVisible = if (!beta || micMuted) false else it.overlayVisible,
            )
        }
        if (micMuted) {
            stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel()
            ttsEngine.stop(); bridge.setTemporaryDuckVolume(null)
        }
        if (beta && DesktopAssistantSettings.globalHotkeyEnabled.value) {
            DesktopGlobalHotkey.start(DesktopAssistantSettings.globalHotkey.value) {
                scope.launch(Dispatchers.Main) {
                    if (DesktopAssistantSettings.wakeAckEnabled.value) {
                        scope.launch(Dispatchers.IO) { ttsEngine.playWakeAck(DesktopAssistantSettings.wakeWord.value) }
                    }
                    onTapTrigger()
                }
            }
        } else {
            DesktopGlobalHotkey.stop()
        }
        if (beta && !micMuted && DesktopAssistantSettings.handsFreeEnabled.value) {
            DesktopAudioInputService.ensureStarted(
                DesktopAssistantSettings.selectedMicName.value,
                DesktopAssistantSettings.echoCancellationEnabled.value,
            )
        }
        evaluateStage1()
    }

    fun toggleMicMute(): Boolean {
        val next = !DesktopAssistantSettings.micMuted.value
        DesktopAssistantSettings.setMicMuted(next)
        syncFromSettings()
        return next
    }

    fun setWindowVisible(visible: Boolean) {
        if (_state.value.windowVisible == visible) return
        _state.update {
            it.copy(
                windowVisible = visible,
                windowFocused = if (visible) it.windowFocused else false,
            )
        }
        if (!visible && !DesktopAssistantSettings.keepListeningMinimized.value) {
            stopAllOnBlurOrMinimize()
        } else {
            evaluateStage1()
        }
    }

    fun setWindowFocused(focused: Boolean) {
        if (_state.value.windowFocused == focused) return
        _state.update { it.copy(windowFocused = focused) }
        if (!focused && !DesktopAssistantSettings.keepListeningMinimized.value) {
            stopAllOnBlurOrMinimize()
        } else {
            evaluateStage1()
        }
    }

    fun onTapTrigger() {
        syncFromSettings()
        if (!_state.value.betaEnabled || _state.value.micMuted) return
        pausedSleepEngaged = false
        lastActivityAtMs = System.currentTimeMillis()
        _state.update { it.copy(windowFocused = true) }
        if (_state.value.overlayVisible && stage2Job?.isActive == true) {
            cancelActiveCapture()
        } else {
            startStage2Session(fromWakeWord = false, wakeTranscript = null, allowUnfocusedTap = true)
        }
    }

    suspend fun pauseForCalibration() {
        previewing = true
        stage1Job?.cancelAndJoin()
        stage1Job = null
    }

    fun resumeAfterCalibration() {
        previewing = false
        pausedSleepEngaged = false
        lastActivityAtMs = System.currentTimeMillis()
        syncFromSettings()
    }

    fun previewWakeWordAck(word: WakeWord) {
        previewJob?.cancel()
        previewJob = scope.launch {
            previewing = true
            stage1Job?.cancel()
            try { ttsEngine.playWakeAck(word) } finally { previewing = false; evaluateStage1() }
        }
    }

    fun previewSelectedVoice(preset: VioVoicePreset = DesktopAssistantSettings.voicePreset.value) {
        previewJob?.cancel()
        previewJob = scope.launch {
            previewing = true
            stage1Job?.cancel()
            ttsEngine.stop()
            try {
                val wake = DesktopAssistantSettings.wakeWord.value
                ttsEngine.previewPreset(preset, wake.displayName, DesktopL10n.resolveLangCode())
            } finally { previewing = false; evaluateStage1() }
        }
    }

    fun cancelActiveCapture() {
        dismissJob?.cancel()
        stage2Job?.cancel()
        history.clear()
        ttsEngine.stop()
        bridge.setTemporaryDuckVolume(null)
        pendingChoiceStarters = emptyMap()
        _state.update {
            it.copy(
                overlayVisible = false,
                transcript = "",
                statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening"),
                songChoices = emptyList(),
                audioLevel = 0f,
                phase = if (!it.betaEnabled) AssistantPhase.DISABLED
                else if (it.handsFreeEnabled && it.windowFocused) AssistantPhase.ARMED_HANDS_FREE
                else AssistantPhase.IDLE,
            )
        }
        evaluateStage1()
    }

    private fun stopAllOnBlurOrMinimize() {
        stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel()
        ttsEngine.stop(); bridge.setTemporaryDuckVolume(null)
        _state.update { it.copy(overlayVisible = false, audioLevel = 0f, transcript = "", phase = if (it.betaEnabled) AssistantPhase.IDLE else AssistantPhase.DISABLED) }
    }

    private fun evaluateStage1() {
        val st = _state.value
        val keepBg = DesktopAssistantSettings.keepListeningMinimized.value
        val allowHandsFreeHere = (st.windowVisible && st.windowFocused) || keepBg
        if (bridge.isPlaying()) {
            pausedSleepEngaged = false
            lastActivityAtMs = System.currentTimeMillis()
        }
        val hasStt = DesktopSherpaKwsEngine.isAvailable() ||
            DesktopVoskEngine.isModelAvailable("en") ||
            LocalWhisperHookAdapter.isConfigured() ||
            DesktopWindowsSpeechAdapter.isAvailable() ||
            DesktopAssistantSettings.groqKey.value.isNotBlank() ||
            DesktopAssistantSettings.geminiKey.value.isNotBlank() ||
            DesktopAssistantSettings.openAiKey.value.isNotBlank()
        val shouldRun = st.betaEnabled && !st.micMuted && st.handsFreeEnabled && allowHandsFreeHere && !st.overlayVisible && !previewing && !pausedSleepEngaged && !micYieldedToOtherApp && hasStt
        ensureMicYieldWatcher(st.betaEnabled && !st.micMuted && st.handsFreeEnabled && DesktopAssistantSettings.yieldMicToOtherApps.value)
        if (!shouldRun) {
            stage1Job?.cancel()
            autoSleepJob?.cancel()
            if (st.phase == AssistantPhase.ARMED_HANDS_FREE) _state.update { it.copy(phase = AssistantPhase.IDLE, audioLevel = 0f) }
            return
        }
        if (autoSleepJob?.isActive != true) {
            autoSleepJob = scope.launch {
                while (true) {
                    delay(15_000)
                    if (bridge.isPlaying()) {
                        lastActivityAtMs = System.currentTimeMillis()
                        if (pausedSleepEngaged) {
                            pausedSleepEngaged = false
                            evaluateStage1()
                        }
                    } else if (DesktopAssistantSettings.autoSleepEnabled.value && (System.currentTimeMillis() - lastActivityAtMs) >= 180_000L && !_state.value.overlayVisible) {
                        pausedSleepEngaged = true
                        DesktopAssistantSettings.setHandsFreeAsleep(true)
                        DesktopAssistantSettings.log("Desktop auto-sleep engaged after 3m paused inactivity")
                        evaluateStage1()
                        break
                    }
                }
            }
        }
        if (stage1Job?.isActive == true) return
        _state.update { it.copy(phase = AssistantPhase.ARMED_HANDS_FREE) }
        stage1Job = scope.launch {
            while (true) {
                val c = _state.value
                val stillAllowed = (c.windowVisible && c.windowFocused) || DesktopAssistantSettings.keepListeningMinimized.value
                if (!c.betaEnabled || c.micMuted || !c.handsFreeEnabled || !stillAllowed || c.overlayVisible || previewing || pausedSleepEngaged || micYieldedToOtherApp) break
                var triggered = false
                try {
                    val activeWake = _state.value.wakeWord
                    val activeAliases = DesktopAssistantSettings.learnedAliasesFor(activeWake)
                    detector.monitorWakeWord(
                        canRun = {
                            val cur = _state.value
                            val curAllowed = (cur.windowVisible && cur.windowFocused) || DesktopAssistantSettings.keepListeningMinimized.value
                            cur.betaEnabled && !cur.micMuted && cur.handsFreeEnabled && curAllowed && !cur.overlayVisible && !previewing && !pausedSleepEngaged && !micYieldedToOtherApp
                        },
                        isMusicPlaying = { bridge.isPlaying() },
                        isTtsSpeaking = { ttsEngine.isSpeakingNow },
                        calibratedRmsFloor = { DesktopAssistantSettings.calibratedRmsFloor.value },
                        wakeWord = activeWake,
                        learnedAliases = activeAliases,
                        onLevel = { lvl -> _state.update { it.copy(audioLevel = lvl * 0.4f) } },
                        onWakeImmediateUi = { hit ->
                            DesktopAssistantSettings.log("Desktop Stage 1 wake verified: '$hit' (0ms open-line handoff)")
                            lastActivityAtMs = System.currentTimeMillis()
                            bridge.setTemporaryDuckVolume(0.06f)
                            dismissJob?.cancel()
                            _state.update {
                                it.copy(
                                    overlayVisible = true,
                                    phase = AssistantPhase.LISTENING,
                                    transcript = "",
                                    statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening"),
                                    songChoices = emptyList(),
                                    errorDetail = null,
                                )
                            }
                        },
                        canContinueCommandCapture = {
                            val cur = _state.value
                            cur.overlayVisible && cur.betaEnabled && (DesktopAssistantSettings.keepListeningMinimized.value || (cur.windowVisible && cur.windowFocused))
                        },
                        voskCommandLangCode = {
                            val l = DesktopAssistantSettings.speechLanguage.value
                            val ui = DesktopL10n.resolveLangCode()
                            if (l == AssistantLanguage.AUTO && ui != "en") ui else l.whisperCode
                        },
                        onQuietWakePrompt = {
                            if (DesktopAssistantSettings.speakResponses.value) {
                                ttsEngine.playWakeAck(_state.value.wakeWord)
                            }
                        },
                        onWakeCommandCaptured = { wakeText, cap ->
                            if (cap != null) {
                                triggered = true
                                startStage2Session(
                                    fromWakeWord = true,
                                    wakeTranscript = wakeText,
                                    allowUnfocusedTap = DesktopAssistantSettings.keepListeningMinimized.value,
                                    preCaptured = cap,
                                )
                            } else {
                                cancelActiveCapture()
                            }
                        },
                        onWakeAudioReady = { pcm ->
                            if (DesktopAssistantSettings.onlyMyVoiceEnabled.value &&
                                DesktopSherpaAsrEngine.hasEnrolledVoiceprint() &&
                                !DesktopSherpaAsrEngine.matchesEnrolledVoice(pcm)
                            ) {
                                DesktopAssistantSettings.log("STAGE1 wake rejected: speaker check mismatch")
                                return@monitorWakeWord false
                            }
                            val wav = DesktopWavEncoder.encodePcm16Mono(pcm, DesktopWakeDetector.SAMPLE_RATE)
                            val wake = _state.value.wakeWord
                            val lang = DesktopAssistantSettings.speechLanguage.value
                            val playing = bridge.isPlaying()
                            val res = transcribeAudio(wav, wake, lang, pcm = pcm)
                            val heard = (res as? SttResult.Success)?.text?.trim().orEmpty()
                            val aliases = DesktopAssistantSettings.learnedAliasesFor(wake)
                            if (heard.isBlank() || !WakeWordMatcher.matchesStrictStage1Wake(heard, wake, aliases, strictMusicMode = playing)) {
                                return@monitorWakeWord false
                            }
                            triggered = true
                            startStage2Session(fromWakeWord = true, wakeTranscript = heard, allowUnfocusedTap = DesktopAssistantSettings.keepListeningMinimized.value)
                            true
                        },
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    delay(1_200)
                }
                if (triggered) break
                delay(200)
            }
        }
    }

    private fun normalizeDesktopPcm(pcmArr: ShortArray): ShortArray {
        val maxAbs = pcmArr.maxOfOrNull { kotlin.math.abs(it.toInt()) } ?: 1
        return if (maxAbs in 45..9_500) {
            val gain = (16_000f / maxAbs.toFloat()).coerceAtMost(10.0f)
            ShortArray(pcmArr.size) { i ->
                (pcmArr[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } else pcmArr
    }

    private suspend fun transcribeAudio(
        wav: ByteArray,
        wake: WakeWord,
        lang: AssistantLanguage,
        pcm: ShortArray? = null,
        offlineOpenTranscript: String? = null,
        offlineOpenAlternatives: List<String> = emptyList(),
    ): SttResult {
        val pref = DesktopAssistantSettings.sttProvider.value
        val groq = DesktopAssistantSettings.groqKey.value.trim()
        val gemini = DesktopAssistantSettings.geminiKey.value.trim()
        val oai = DesktopAssistantSettings.openAiKey.value.trim()
        val appUiLang = DesktopL10n.resolveLangCode()
        val selectedLangs = DesktopAssistantSettings.selectedLanguages.value
        val primaryLang = DesktopAssistantSettings.primaryLanguage.value
        val effectiveWhisper = primaryLang.ifBlank { "en" }
        val effectiveLabel = DesktopVoiceCommandsTable.specFor(effectiveWhisper)?.label ?: "English"

        // Debug-only: save the exact last command audio so you can hear what Vio heard.
        DesktopAssistantSettings.saveDebugLastCommandWav(wav)
        if (pcm != null && pcm.isNotEmpty()) {
            var peak = 0
            var clipped = 0
            var sumSq = 0.0
            var firstSumSq = 0.0
            val firstN = minOf(pcm.size, 4000) // first 250 ms at 16 kHz
            for (i in pcm.indices) {
                val a = kotlin.math.abs(pcm[i].toInt())
                if (a > peak) peak = a
                if (a >= 32700) clipped++
                val v = pcm[i].toDouble()
                sumSq += v * v
                if (i < firstN) firstSumSq += v * v
            }
            val rms = kotlin.math.sqrt(sumSq / pcm.size).toInt()
            val firstRms = if (firstN > 0) kotlin.math.sqrt(firstSumSq / firstN).toInt() else 0
            val durMs = (pcm.size * 1000L) / 16_000L
            DesktopAssistantSettings.log("WAV_DIAG samples=${pcm.size} ms=$durMs rms=$rms peak=$peak clipped=$clipped first250msRms=$firstRms")
            if (clipped >= 10) {
                DesktopAssistantSettings.log("WAV_CLIP_WARN clipped=$clipped peak=$peak — mic input is too loud, lower Windows mic gain")
                _state.update { it.copy(statusText = "Mic too loud (clipping) — lower input level") }
            }
        }

        // PARALLEL SELECTED-LANGUAGE LOCAL DECODE (never sequential fallback chaining):
        // - Runs ONLY the engines needed for `selectedLangs` in parallel on the exact same audio
        //   (e.g. Parakeet + IndicConformer for English + Hindi).
        // - Picks the winner strictly by evidence:
        //   1) Recognized non-play control command (pause/next/volume/etc.)
        //   2) Explicit play command word (play/bajao/chalao/प्ले/etc.)
        //   3) Clean transcript (if both disagree on a song, caller shows choices rather than guessing)
        suspend fun runParallelLocalEngines(): SttResult? {
            if (pcm == null || pcm.size < 1600) return null
            val wallT0 = System.nanoTime()
            val rawResults = DesktopSherpaAsrEngine.transcribeParallelEngines(
                pcm16k = pcm,
                selectedLanguageCodes = selectedLangs,
            )
            val wallMs = (System.nanoTime() - wallT0) / 1_000_000L
            val valid = rawResults.mapNotNull { res ->
                val cleaned = DesktopDevanagariTransliterator.stripUnexpectedScripts(res.text)
                if (cleaned.isBlank() || DesktopDevanagariTransliterator.hasUnexpectedScript(cleaned)) {
                    DesktopAssistantSettings.log("PARALLEL_DROP (${res.engine}, ${res.latencyMs}ms): unexpected/blank script")
                    null
                } else {
                    res.copy(text = cleaned)
                }
            }
            if (valid.isEmpty()) return null

            val logged = valid.joinToString(" | ") { r ->
                val intentName = DesktopIntentResolver.parseCommandOnly(r.text, wake)::class.simpleName ?: "Unknown"
                "${r.engine}='${r.text}' (${r.latencyMs}ms, cmd=$intentName)"
            }
            DesktopAssistantSettings.log("PARALLEL_STT wall=${wallMs}ms $logged")

            val selection = DesktopParallelAsrSelector.pickByEvidence(valid, wake)
            val winner = selection.winner
            val displayText = run {
                val latin = valid.firstOrNull { DesktopParallelAsrSelector.isCleanLatinText(it.text) }?.text
                if (latin != null) latin
                else DesktopDevanagariTransliterator.toRomanized(winner.text)
            }
            val winIntent = DesktopIntentResolver.parseCommandOnly(winner.text, wake)
            DesktopAssistantSettings.recordTurnSummary(
                engine = winner.engine,
                transcript = winner.text,
                intent = winIntent::class.simpleName ?: "Unknown",
                endToActionMs = wallMs,
            )
            DesktopAssistantSettings.log("PARALLEL_PICK winner=${winner.engine} transcript='${winner.text}' display='$displayText' why='${selection.reason}'")
            return SttResult.Success(displayText, null, selection.allAlternatives)
        }

        // Offline / Local mode: parallel engines for selected languages, zero sequential fallback chaining.
        if (pref == DesktopSttProvider.LOCAL_WHISPER_HOOK) {
            runParallelLocalEngines()?.let { return it }
            val neededPackIds = DesktopVoiceCommandsTable.requiredPackIds(selectedLangs)
            val missing = DesktopSherpaModelPack.entries.firstOrNull { it.id in neededPackIds && !DesktopSherpaAsrEngine.isInstalled(it) }
            val hint = if (missing != null) {
                "Download ${missing.label} (${missing.sizeLabel()}) in Vio settings"
            } else {
                "Didn't catch that — try again"
            }
            return SttResult.Error(hint)
        }

        val hasCloud = (groq.isNotBlank() && DesktopGroqWhisperAdapter.remainingCooldownSeconds() == 0) ||
            (gemini.isNotBlank() && DesktopGeminiSttAdapter.remainingCooldownSeconds() == 0) ||
            (oai.isNotBlank() && DesktopOpenAiSttAdapter.remainingCooldownSeconds() == 0)

        // Both Automatic (when API key exists) and Use My API Key prefer Groq -> Gemini -> OpenAI
        if (hasCloud) {
            if (groq.isNotBlank() && DesktopGroqWhisperAdapter.remainingCooldownSeconds() == 0) {
                val r = DesktopGroqWhisperAdapter.transcribe(wav, wake.displayName, effectiveWhisper)
                if (r is SttResult.Success) return r
            }
            if (gemini.isNotBlank() && DesktopGeminiSttAdapter.remainingCooldownSeconds() == 0) {
                val r = DesktopGeminiSttAdapter.transcribe(wav, gemini, effectiveLabel)
                if (r is SttResult.Success) return r
            }
            if (oai.isNotBlank() && DesktopOpenAiSttAdapter.remainingCooldownSeconds() == 0) {
                val r = DesktopOpenAiSttAdapter.transcribe(wav, oai, wake.displayName, effectiveWhisper)
                if (r is SttResult.Success) return r
            }
        }
        runParallelLocalEngines()?.let { return it }
        return SttResult.Error("Didn't catch that — try again")
    }

    fun submitTextCommand(commandText: String) {
        val raw = commandText.trim()
        if (raw.isBlank() || !_state.value.betaEnabled) return
        val wake = _state.value.wakeWord
        stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel()
        stage2Job = scope.launch {
            DesktopAssistantSettings.customShortcuts.value[raw.lowercase()]?.let { spec ->
                val parts = spec.split("|")
                val pl = parts[0].trim()
                val vol = parts.getOrNull(1)?.toIntOrNull()
                (bridge as? DesktopAssistantBridge)?.captureUndoSnapshot()
                val playRes = bridge.playSearch(pl, "playlist").getOrElse { "Played $pl" }
                if (vol != null) bridge.setVolumePercent(vol)
                _state.update { it.copy(canUndo = bridge.canUndo()) }
                finish(if (vol != null) "$playRes · Vol $vol%" else playRes, speak = DesktopAssistantSettings.speakResponses.value, isError = false, languageHint = null)
                return@launch
            }
            _state.update { it.copy(overlayVisible = true, transcript = "\"$raw\"", phase = AssistantPhase.THINKING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "thinking")) }
            val resolved = DesktopIntentResolver.resolveWithFallback(raw, wake, bridge.currentTrackSummary(), bridge.listenerName(), history.toList())
            if (resolved.intent is AssistantIntent.PlayQuery) {
                lastPlayQueryForCorrection = resolved.intent.query
                (bridge as? DesktopAssistantBridge)?.captureUndoSnapshot()
            }
            val (msg, err, spokenLang) = executeIntent(resolved.intent, resolved.customReply, raw)
            _state.update { it.copy(canUndo = bridge.canUndo()) }
            DesktopAssistantSettings.log("TEXT_CMD raw='$raw' intent=${resolved.intent::class.simpleName} err=$err msg='$msg'")
            history.addLast(raw to msg); while (history.size > 4) history.removeFirst()
            finish(msg, speak = DesktopAssistantSettings.speakResponses.value, isError = err, languageHint = spokenLang)
        }
    }

    private fun startStage2Session(
        fromWakeWord: Boolean,
        wakeTranscript: String?,
        allowUnfocusedTap: Boolean = false,
        continuousFullPcm: ShortArray? = null,
        preCaptured: DesktopCapturedSpeech? = null,
    ) {
        val st = _state.value
        if (!st.betaEnabled || (!allowUnfocusedTap && !DesktopAssistantSettings.keepListeningMinimized.value && (!st.windowVisible || !st.windowFocused))) return
        val priorStage1 = stage1Job
        stage1Job = null
        stage2Job?.cancel()
        dismissJob?.cancel()

        stage2Job = scope.launch {
            withContext(NonCancellable) { priorStage1?.cancelAndJoin() }
            bridge.setTemporaryDuckVolume(0.06f)
            var pendingInline = if (preCaptured != null) null else wakeTranscript?.takeIf { fromWakeWord }
            var pendingContinuousPcm = continuousFullPcm
            var pendingPreCaptured = preCaptured
            var pendingFromWakeHandoff = preCaptured != null || fromWakeWord
            var pendingPlayPrefix: String? = null
            var isFollowUp = false
            var prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")

            while (_state.value.betaEnabled && (allowUnfocusedTap || DesktopAssistantSettings.keepListeningMinimized.value || (_state.value.windowVisible && _state.value.windowFocused))) {
                val wake = _state.value.wakeWord
                val lang = DesktopAssistantSettings.speechLanguage.value
                var inlineCmd: String? = null
                if (pendingInline != null && pendingContinuousPcm == null) {
                    val stripped = WakeWordMatcher.stripWakeGreeting(pendingInline, wake, DesktopAssistantSettings.learnedAliasesFor(wake))
                    val words = stripped.split(Regex("\\s+")).filter { it.isNotBlank() }
                    pendingInline = null
                    if (words.size == 1 && DesktopIntentResolver.isBarePlayLeadCommand(stripped, wake)) {
                        pendingPlayPrefix = stripped
                    } else if (stripped.length >= 7 && words.size >= 2) {
                        inlineCmd = stripped
                    }
                } else {
                    pendingInline = null
                }

                val continuousNow = pendingContinuousPcm
                pendingContinuousPcm = null
                val preCapNow = pendingPreCaptured
                pendingPreCaptured = null
                val wasHandoffTurn = pendingFromWakeHandoff
                pendingFromWakeHandoff = false

                _state.update {
                    it.copy(
                        overlayVisible = true,
                        phase = if (inlineCmd != null || continuousNow != null || preCapNow != null) AssistantPhase.TRANSCRIBING else AssistantPhase.LISTENING,
                        transcript = if (inlineCmd != null) "\"$inlineCmd\"" else "",
                        statusText = when {
                            continuousNow != null || preCapNow != null -> DesktopL10n.t(DesktopL10n.resolveLangCode(), "understanding")
                            else -> prompt
                        },
                        errorDetail = null,
                    )
                }

                val appUiLang = DesktopL10n.resolveLangCode()
                val effectiveVoskLang = if (lang == AssistantLanguage.AUTO && appUiLang != "en") appUiLang else lang.whisperCode
                var capturedWavForRetry: ByteArray? = null
                val sttRes = when {
                    inlineCmd != null -> SttResult.Success(inlineCmd, null)
                    continuousNow != null -> {
                        val boost = normalizeDesktopPcm(continuousNow)
                        val wavBytes = DesktopWavEncoder.encodePcm16Mono(boost, DesktopWakeDetector.SAMPLE_RATE)
                        capturedWavForRetry = wavBytes
                        withTimeoutOrNull(28_000L) {
                            transcribeAudio(wavBytes, wake, lang, pcm = boost)
                        } ?: SttResult.Error("Speech recognition timed out")
                    }
                    else -> {
                        val cap = if (wasHandoffTurn && preCapNow != null) {
                            preCapNow
                        } else if (wasHandoffTurn && preCapNow == null && !isFollowUp && fromWakeWord) {
                            null
                        } else {
                            DesktopAssistantSettings.log("Desktop Stage 2 mic_ready (duck=0.06)")
                            detector.captureCommandSpeech(
                                canRun = { _state.value.overlayVisible && _state.value.betaEnabled && (allowUnfocusedTap || DesktopAssistantSettings.keepListeningMinimized.value || (_state.value.windowVisible && _state.value.windowFocused)) },
                                silenceTailMs = if (pendingPlayPrefix != null) 1_150L else 1_050L,
                                wakeWord = wake,
                                voskLangCode = effectiveVoskLang,
                                isMusicPlaying = { bridge.isPlaying() },
                                onLevel = { lvl -> _state.update { it.copy(audioLevel = lvl) } },
                            )
                        }
                        if (!_state.value.overlayVisible || (!allowUnfocusedTap && !DesktopAssistantSettings.keepListeningMinimized.value && (!_state.value.windowVisible || !_state.value.windowFocused))) {
                            bridge.setTemporaryDuckVolume(null); return@launch
                        }
                        if (cap == null) {
                            val micErr = detector.lastMicOpenError
                            if (micErr != null) {
                                finish("Mic unavailable — check Windows Privacy -> Microphone", speak = false, isError = true)
                            } else {
                                cancelActiveCapture()
                            }
                            return@launch
                        }
                        capturedWavForRetry = cap.wav
                        DesktopAssistantSettings.log("Desktop Stage 2 speech_end (samples=${cap.pcm.size}, ms=${cap.pcm.size / 16})")
                        val instantCmd = cap.instantCommandTranscript?.takeIf { it.isNotBlank() }
                        if (instantCmd != null) {
                            DesktopAssistantSettings.log("Desktop Stage 2 instant Vosk command: '$instantCmd'")
                            SttResult.Success(instantCmd, null, (listOf(instantCmd) + cap.offlineOpenAlternatives).distinct())
                        } else {
                            _state.update { it.copy(phase = AssistantPhase.TRANSCRIBING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "understanding"), audioLevel = 0f) }
                            withTimeoutOrNull(28_000L) {
                                transcribeAudio(
                                    wav = cap.wav,
                                    wake = wake,
                                    lang = lang,
                                    pcm = cap.pcm,
                                    offlineOpenTranscript = cap.offlineOpenTranscript,
                                    offlineOpenAlternatives = cap.offlineOpenAlternatives,
                                )
                            } ?: SttResult.Error("Speech recognition timed out")
                        }
                    }
                }

                when (sttRes) {
                    is SttResult.RateLimited -> {
                        finish("Rate limited (${sttRes.retryAfterSeconds}s)", speak = true, isError = true); return@launch
                    }
                    is SttResult.Error -> {
                        DesktopAssistantSettings.log("Desktop STT failed: ${sttRes.message}")
                        finish(sttRes.message, speak = true, isError = true); return@launch
                    }
                    is SttResult.Success -> {
                        var raw = sttRes.text.trim()
                        val aliases = DesktopAssistantSettings.learnedAliasesFor(wake)
                        val strippedOnly = WakeWordMatcher.stripWakeGreeting(raw, wake, aliases)
                        if (raw.isBlank() || strippedOnly.isBlank()) {
                            // Wake-only phrase caught (e.g. "Hey Luna" / "Luna." / "he he luna"): answer & stay open!
                            if (strippedOnly.isBlank() && raw.isNotBlank()) {
                                val ackMsg = if (DesktopL10n.resolveLangCode() == "hi") "Haan?" else "Yes?"
                                _state.update { it.copy(phase = AssistantPhase.LISTENING, transcript = "", statusText = ackMsg, audioLevel = 0f) }
                                if (DesktopAssistantSettings.speakResponses.value) {
                                    ttsEngine.playWakeAck(wake)
                                }
                                prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")
                                isFollowUp = true
                                continue
                            }
                            if (continuousNow != null) {
                                prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")
                                isFollowUp = true
                                continue
                            }
                            cancelActiveCapture(); return@launch
                        }
                        val activePrefix = pendingPlayPrefix
                        pendingPlayPrefix = null
                        if (!activePrefix.isNullOrBlank() && !DesktopIntentResolver.startsWithPlayLead(raw)) {
                            raw = "$activePrefix $raw"
                        }
                        val cleanedLower = strippedOnly.lowercase().trim('.', '!', '?')
                        if (cleanedLower in setOf("bye", "okay bye", "ok bye", "goodbye", "stop", "that's all", "cancel", "ruko", "बस", "बाय")) {
                            cancelActiveCapture(); return@launch
                        }
                        if (pendingChoiceStarters.isNotEmpty()) {
                            val choiceLow = WakeWordMatcher.stripWakeGreeting(raw, wake).trim().trimEnd('.', '!', '?', ',', ' ').lowercase()
                            if (choiceLow in setOf("cancel", "never mind", "nevermind", "stop", "exit", "dismiss")) {
                                DesktopAssistantSettings.log("FOLLOW_UP reply='$raw' action='cancel_dismiss'")
                                pendingChoiceStarters = emptyMap()
                                pendingChoiceRawQuery = ""
                                cancelActiveCapture()
                                return@launch
                            }
                            if (choiceLow in setOf("no", "nah", "nope", "nahi", "नहीं")) {
                                DesktopAssistantSettings.log("FOLLOW_UP reply='$raw' action='rejected_ask_which_song'")
                                pendingChoiceStarters = emptyMap()
                                val ask = "Which song?"
                                _state.update { it.copy(phase = AssistantPhase.LISTENING, transcript = "\"$raw\"", statusText = ask, songChoices = emptyList(), audioLevel = 0f) }
                                if (DesktopAssistantSettings.speakResponses.value) {
                                    ttsEngine.speak(ask, DesktopAssistantSettings.voicePreset.value, "en")
                                }
                                prompt = ask; isFollowUp = true; continue
                            }
                            val choiceIdx = DesktopIntentResolver.parseSpokenChoiceIndex(raw, wake, pendingChoiceStarters.size)
                            if (choiceIdx != null) {
                                val chosen = pendingChoiceStarters.keys.elementAtOrNull(choiceIdx)
                                if (chosen != null) {
                                    DesktopAssistantSettings.log("FOLLOW_UP reply='$raw' action='select_choice_${choiceIdx + 1}(${chosen.title} - ${chosen.artist})'")
                                    selectDisambiguatedSong(chosen)
                                    return@launch
                                }
                            }
                        }
                        if (DesktopIntentResolver.isBarePlayLeadCommand(raw, wake)) {
                            if (bridge.currentTrackSummary() != null) {
                                DesktopAssistantSettings.log("BARE_PLAY -> Resume (track loaded)")
                                bridge.resume()
                                finish("Resumed playback", speak = false, isError = false, languageHint = "en")
                                return@launch
                            }
                            val ask = DesktopL10n.t(DesktopL10n.resolveLangCode(), "which_song")
                            _state.update { it.copy(phase = AssistantPhase.LISTENING, transcript = "\"$raw\"", statusText = ask, songChoices = emptyList(), audioLevel = 0f) }
                            pendingPlayPrefix = "play"
                            if (DesktopAssistantSettings.speakResponses.value) {
                                ttsEngine.speak(ask, DesktopAssistantSettings.voicePreset.value)
                            }
                            prompt = ask; isFollowUp = true; continue
                        }

                        _state.update { it.copy(transcript = "\"$raw\"", phase = AssistantPhase.THINKING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "thinking")) }
                        val resolved = DesktopIntentResolver.resolveWithFallback(raw, wake, bridge.currentTrackSummary(), bridge.listenerName(), history.toList())
                        if (resolved.intent == AssistantIntent.Unknown) {
                            val strippedUnknown = WakeWordMatcher.stripWakeGreeting(raw, wake)
                                .trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
                            val fillerSet = setOf("uh", "um", "uh huh", "huh", "hmm", "hm", "yeah", "yes", "no", "ok", "okay", "thank you", "thanks", "hello", "hi", "hey")
                            val looksLikeControl = DesktopIntentResolver.isNonPlayControlText(raw, wake) ||
                                sttRes.alternatives.any { DesktopIntentResolver.isNonPlayControlText(it, wake) }
                            if (looksLikeControl) {
                                finish("I didn't get that", speak = DesktopAssistantSettings.speakResponses.value, isError = true, languageHint = "en")
                                return@launch
                            }
                            if (strippedUnknown.length >= 3 && strippedUnknown.lowercase() !in fillerSet) {
                                // Search ALL parallel engine transcripts together (not just winner) through
                                // strict real-title matching so IndicConformer speed never hides a clean English transcript.
                                val allUnknownAlts = buildList {
                                    add(strippedUnknown)
                                    sttRes.alternatives.forEach { alt ->
                                        val s = WakeWordMatcher.stripWakeGreeting(alt, wake)
                                            .trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
                                        if (s.length >= 2) add(s)
                                    }
                                }.distinct()
                                val playRes = bridge.resolvePlayAlternatives(allUnknownAlts, "song")
                                when (playRes) {
                                    is DesktopPlayResolution.NeedsChoice -> {
                                        val linked = LinkedHashMap<AssistantSongChoice, suspend () -> Unit>()
                                        playRes.candidates.forEach { (c, s) -> linked[c] = s }
                                        val choiceUi = linked.keys.toList()
                                        pendingChoiceStarters = linked
                                        pendingChoiceRawQuery = strippedUnknown
                                        val firstChoice = choiceUi.firstOrNull()
                                        val ask = if (firstChoice != null) {
                                            "Did you mean ${firstChoice.title} by ${firstChoice.artist}?"
                                        } else {
                                            "Which one?"
                                        }
                                        _state.update { it.copy(phase = AssistantPhase.LISTENING, statusText = ask, songChoices = choiceUi, audioLevel = 0f) }
                                        // Wait until TTS finishes so she does NOT hear herself, then auto-listen 7s!
                                        if (DesktopAssistantSettings.speakResponses.value) {
                                            ttsEngine.speak(ask, DesktopAssistantSettings.voicePreset.value, "en")
                                        }
                                        prompt = ask; isFollowUp = true; continue
                                    }
                                    is DesktopPlayResolution.Match -> {
                                        playRes.startPlayback()
                                        val cleanLabel = playRes.label
                                        val replyLang = if (DesktopParallelAsrSelector.isCleanLatinText(cleanLabel)) "en" else "hi"
                                        _state.update { it.copy(transcript = "\"$cleanLabel\"") }
                                        finish("Playing $cleanLabel", speak = DesktopAssistantSettings.speakResponses.value, isError = false, languageHint = replyLang)
                                        return@launch
                                    }
                                    is DesktopPlayResolution.Failed -> Unit
                                }
                            }
                            val retryMsg = DesktopL10n.t(DesktopL10n.resolveLangCode(), "didnt_catch")
                            _state.update { it.copy(phase = AssistantPhase.ERROR, statusText = retryMsg, audioLevel = 0f) }
                            val uiL = DesktopL10n.resolveLangCode()
                            if (DesktopAssistantSettings.speakResponses.value) {
                                speakWithBargeIn(DesktopL10n.t(uiL, "didnt_understand_tts"), languageHint = uiL)
                            } else delay(800)
                            prompt = retryMsg; isFollowUp = true; continue
                        }

                        val outcome = executeIntent(resolved.intent, resolved.customReply, raw, sttRes.alternatives)
                        val (msg, err, spokenLang) = outcome
                        history.addLast(raw to msg); while (history.size > 4) history.removeFirst()

                        val isConversationalTurn = resolved.intent is AssistantIntent.SpeakReply ||
                            resolved.intent is AssistantIntent.CurrentTime ||
                            resolved.intent is AssistantIntent.CurrentDate ||
                            resolved.intent is AssistantIntent.WeatherQuery ||
                            resolved.intent is AssistantIntent.WhatIsPlaying
                        val shouldContinue = DesktopAssistantSettings.continuousConversation.value && !err && isConversationalTurn
                        if (pendingChoiceStarters.isNotEmpty()) {
                            // TTS already asked "Did you mean ...?" — loop back immediately for 7s follow-up listening!
                            isFollowUp = true
                            continue
                        } else if (shouldContinue) {
                            _state.update { it.copy(phase = AssistantPhase.CONFIRMED, statusText = msg, audioLevel = 0f) }
                            if (DesktopAssistantSettings.speakResponses.value) {
                                val interrupted = speakWithBargeIn(msg, languageHint = spokenLang)
                                if (interrupted) {
                                    prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")
                                    isFollowUp = true
                                    continue
                                }
                            }
                            delay(240)
                            prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")
                            isFollowUp = true
                            continue
                        } else {
                            finish(msg, speak = DesktopAssistantSettings.speakResponses.value, isError = err, languageHint = spokenLang)
                            return@launch
                        }
                    }
                }
            }
        }
    }

    private suspend fun speakWithBargeIn(text: String, languageHint: String? = null): Boolean {
        val preset = DesktopAssistantSettings.voicePreset.value
        if (!DesktopAssistantSettings.bargeInEnabled.value) {
            ttsEngine.speak(text, preset = preset, languageHint = languageHint)
            return false
        }
        var interrupted = false
        coroutineScope {
            val ttsJob = launch { ttsEngine.speak(text, preset = preset, languageHint = languageHint) }
            val bargeJob = launch {
                if (detector.waitForBargeInSpeech(
                        canRun = { ttsJob.isActive && (_state.value.windowFocused || DesktopAssistantSettings.keepListeningMinimized.value) && _state.value.overlayVisible },
                        isMusicPlaying = { bridge.isPlaying() },
                        wakeWord = _state.value.wakeWord,
                    )
                ) {
                    interrupted = true
                    ttsEngine.stop()
                    ttsJob.cancel()
                }
            }
            ttsJob.join()
            bargeJob.cancel()
        }
        return interrupted
    }

    private suspend fun executeIntent(
        intent: AssistantIntent,
        customReply: String?,
        raw: String,
        rawAlternatives: List<String> = emptyList(),
    ): Triple<String, Boolean, String?> {
        val announceLang = DesktopL10n.resolveLangCode()
        var err = false
        var langHint: String? = announceLang
        val msg = when (intent) {
            is AssistantIntent.PlayQuery -> {
                pendingChoiceRawQuery = intent.query
                val altPlayQueries = buildList {
                    add(intent.query)
                    rawAlternatives.forEach { alt ->
                        val p = DesktopIntentResolver.parseLocal(alt, _state.value.wakeWord)
                        if (p is AssistantIntent.PlayQuery && p.query.isNotBlank()) {
                            add(p.query)
                        } else {
                            val stripped = WakeWordMatcher.stripWakeGreeting(alt, _state.value.wakeWord)
                                .trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
                            if (stripped.length >= 2) add(stripped)
                        }
                    }
                }.distinct()
                when (val resolution = bridge.resolvePlayAlternatives(altPlayQueries, intent.kind)) {
                    is DesktopPlayResolution.Match -> {
                        pendingChoiceStarters = emptyMap()
                        pendingChoiceRawQuery = ""
                        resolution.startPlayback.invoke()
                        val label = resolution.label
                        // Spoken replies follow the language of the command (English command -> English reply).
                        langHint = if (DesktopParallelAsrSelector.isCleanLatinText(raw)) "en" else announceLang
                        _state.update { it.copy(transcript = "\"$label\"") }
                        when {
                            intent.kind == "artist" -> DesktopIntentResolver.localizeArtistAnnouncement(label, langHint)
                            intent.kind == "song" || customReply.isNullOrBlank() -> DesktopIntentResolver.localizePlayAnnouncement(label, langHint)
                            else -> customReply
                        }
                    }
                    is DesktopPlayResolution.NeedsChoice -> {
                        val linked = LinkedHashMap<AssistantSongChoice, suspend () -> Unit>()
                        resolution.candidates.forEach { (ch, starter) -> linked[ch] = starter }
                        pendingChoiceStarters = linked
                        val firstChoice = resolution.candidates.firstOrNull()?.first
                        val ask = if (firstChoice != null) {
                            "Did you mean ${firstChoice.title} by ${firstChoice.artist}?"
                        } else {
                            "Which one?"
                        }
                        _state.update {
                            it.copy(
                                phase = AssistantPhase.LISTENING,
                                statusText = ask,
                                songChoices = resolution.candidates.map { pair -> pair.first },
                                audioLevel = 0f,
                            )
                        }
                        // Speak synchronously so auto-listen starts AFTER TTS finishes (no self-hearing!).
                        if (DesktopAssistantSettings.speakResponses.value) {
                            ttsEngine.speak(ask, DesktopAssistantSettings.voicePreset.value, "en")
                        }
                        return Triple(ask, false, "en")
                    }
                    is DesktopPlayResolution.Failed -> {
                        err = true
                        resolution.message
                    }
                }
            }
            AssistantIntent.PlayLikedSongs -> {
                val res = bridge.playLikedSongs()
                if (res.isSuccess) DesktopIntentResolver.localizePlayAnnouncement(res.getOrThrow(), langHint ?: "en")
                else { err = true; res.exceptionOrNull()?.message ?: "Liked songs unavailable" }
            }
            AssistantIntent.Pause -> { bridge.pause(); "Paused" }
            AssistantIntent.Resume -> { bridge.resume(); "Resumed playback" }
            AssistantIntent.NextTrack -> { bridge.nextTrack(); "Skipped to next" }
            AssistantIntent.PreviousTrack -> { bridge.previousTrack(); "Playing previous" }
            is AssistantIntent.SeekRelativeSeconds -> {
                bridge.seekBySeconds(intent.deltaSeconds)
                when {
                    intent.deltaSeconds <= -30_000 -> "Restarting song"
                    intent.deltaSeconds >= 0 -> "Forwarded ${intent.deltaSeconds}s"
                    else -> "Rewound ${-intent.deltaSeconds}s"
                }
            }
            AssistantIntent.LikeCurrent -> bridge.toggleLikeCurrent().getOrElse { err = true; it.message ?: "No song" }
            is AssistantIntent.ToggleShuffle -> bridge.setShuffle(intent.enable).getOrElse { "Updated shuffle" }
            is AssistantIntent.SetVolumePercent -> bridge.setVolumePercent(intent.percent).getOrElse { "Volume set" }
            is AssistantIntent.AdjustVolumePercent -> bridge.adjustVolumeBy(intent.deltaPercent).getOrElse { "Volume updated" }
            AssistantIntent.UnmuteVolume -> bridge.unmuteVolume().getOrElse { err = true; it.message ?: "Couldn't unmute" }
            is AssistantIntent.ToggleKaraoke -> { "Karaoke isn't available on Desktop yet" }
            AssistantIntent.DownloadCurrent -> { "Offline download is available on Mobile" }
            is AssistantIntent.ToggleVideoMode -> bridge.toggleVideoMode(intent.enable).getOrElse { err = true; it.message ?: "Video unavailable" }
            AssistantIntent.StartRadio -> bridge.startRadio().getOrElse { err = true; it.message ?: "Radio unavailable" }
            AssistantIntent.PlayThisArtist -> {
                (bridge as? DesktopAssistantBridge)?.captureUndoSnapshot()
                bridge.playThisArtist().getOrElse { err = true; it.message ?: "No current artist" }
            }
            AssistantIntent.UndoLastAction -> bridge.undoLastAction().getOrElse { err = true; it.message ?: "Nothing to undo" }
            is AssistantIntent.CorrectLastQuery -> {
                val prev = pendingChoiceRawQuery.ifBlank { lastPlayQueryForCorrection }
                if (prev.isNotBlank()) DesktopAssistantSettings.recordLearnedSongCorrection(prev, intent.correction)
                (bridge as? DesktopAssistantBridge)?.captureUndoSnapshot()
                bridge.playSearch(intent.correction, "song").getOrElse { err = true; it.message ?: "Not found" }
            }
            is AssistantIntent.StopAfterSongs -> bridge.stopAfterSongs(intent.count).getOrElse { "Timer updated" }
            AssistantIntent.AddCurrentToQueue -> bridge.addCurrentToQueue().getOrElse { err = true; it.message ?: "No active song" }
            is AssistantIntent.AddToQueue -> {
                when (val res = bridge.addToQueueAlternatives(listOf(intent.query))) {
                    is DesktopPlayResolution.Match -> { res.startPlayback.invoke(); "Added ${res.label} to queue" }
                    is DesktopPlayResolution.NeedsChoice -> "Found multiple matches"
                    is DesktopPlayResolution.Failed -> { err = true; res.message }
                }
            }
            is AssistantIntent.PlayNext -> {
                when (val res = bridge.playNextAlternatives(listOf(intent.query))) {
                    is DesktopPlayResolution.Match -> { res.startPlayback.invoke(); "Playing ${res.label} next" }
                    is DesktopPlayResolution.NeedsChoice -> "Found multiple matches"
                    is DesktopPlayResolution.Failed -> { err = true; res.message }
                }
            }
            is AssistantIntent.SetSleepTimerMinutes -> bridge.setSleepTimerMinutes(intent.minutes).getOrElse { "Sleep timer updated" }
            AssistantIntent.SetSleepTimerAfterTrack -> bridge.setSleepTimerAfterTrack().getOrElse { "Stopping after song" }
            AssistantIntent.CancelSleepTimer -> bridge.cancelSleepTimer().getOrElse { "Sleep timer cancelled" }
            is AssistantIntent.AddToPlaylist -> bridge.addToPlaylist(intent.playlistName).getOrElse { err = true; it.message ?: "Couldn't add" }
            is AssistantIntent.SetRepeatMode -> bridge.setRepeatMode(intent.mode).getOrElse { "Updated repeat" }
            AssistantIntent.OpenLyrics -> { bridge.openLyrics(); "Opened lyrics" }
            AssistantIntent.CloseLyrics -> { bridge.closeLyrics(); "Closed lyrics" }
            is AssistantIntent.SetQueueOpen -> { bridge.setQueueOpen(intent.open); if (intent.open) "Opened queue" else "Closed queue" }
            is AssistantIntent.SetMiniPlayerOpen -> bridge.setMiniPlayerMode(intent.open).getOrElse { err = true; it.message ?: "Mini player unavailable" }
            is AssistantIntent.SetFullScreen -> bridge.setFullScreen(intent.fullScreen).getOrElse { err = true; it.message ?: "Full screen unavailable" }
            AssistantIntent.CurrentTime -> "It's ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())}"
            AssistantIntent.CurrentDate -> "Today is ${SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())}"
            is AssistantIntent.WeatherQuery -> fetchWeatherSummary(intent.location)
            AssistantIntent.WhatIsPlaying -> bridge.currentTrackSummary()?.let { "Playing $it" } ?: "Nothing is playing right now"
            is AssistantIntent.SpeakReply -> intent.text
            AssistantIntent.Unknown -> { err = true; "Didn't understand" }
        }
        return Triple(msg, err, langHint)
    }

    private fun tryWindowsCoordinates(): String? = runCatching {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@runCatching null
        val ps = """
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            ${'$'}geo = [Windows.Devices.Geolocation.Geolocator,Windows.Devices.Geolocation,ContentType=WindowsRuntime]::new()
            if (${'$'}geo.LocationStatus -eq 'Disabled') { exit 0 }
            ${'$'}op = ${'$'}geo.GetGeopositionAsync()
            ${'$'}t = [Windows.Foundation.IAsyncOperation[Windows.Devices.Geolocation.Geoposition]]
            ${'$'}sw = [System.Diagnostics.Stopwatch]::StartNew()
            while (${'$'}op.Status -eq 'Started' -and ${'$'}sw.ElapsedMilliseconds -lt 2500) { Start-Sleep -Milliseconds 60 }
            if (${'$'}op.Status -eq 'Completed') {
                ${'$'}c = ${'$'}op.GetResults().Coordinate.Point.Position
                "{0:F4},{1:F4}" -f ${'$'}c.Latitude, ${'$'}c.Longitude
            }
        """.trimIndent()
        val p = ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps)
            .redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().use { it.readText() }.trim()
        out.takeIf { Regex("^-?\\d+\\.\\d+,-?\\d+\\.\\d+$").matches(it) }
    }.getOrNull()

    private suspend fun fetchWeatherSummary(location: String?): String = withContext(Dispatchers.IO) {
        val loc = location?.trim().orEmpty()
        val target = if (loc.isNotEmpty()) URLEncoder.encode(loc, "UTF-8") else tryWindowsCoordinates().orEmpty()
        val uiLang = DesktopL10n.resolveLangCode()
        val langParam = if (uiLang.isNotBlank() && uiLang != "en") "&lang=$uiLang" else ""
        val path = "https://wttr.in/$target?format=%l:+%C,+%t$langParam"
        val conn = (URL(path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000; readTimeout = 6_000; setRequestProperty("User-Agent", "curl/8.4.0")
        }
        runCatching {
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() }.trim() else null
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("<") }
            ?: "Unable to fetch weather right now."
    }

    private fun finish(msg: String, speak: Boolean, isError: Boolean, languageHint: String? = null) {
        lastActivityAtMs = System.currentTimeMillis()
        _state.update { it.copy(phase = if (isError) AssistantPhase.ERROR else AssistantPhase.CONFIRMED, statusText = msg, audioLevel = 0f) }
        dismissJob?.cancel()
        dismissJob = scope.launch {
            if (speak) {
                // Parallel audio ducking: playback already started immediately; duck to 18% only while TTS speaks
                bridge.setTemporaryDuckVolume(0.18f)
                try {
                    ttsEngine.speak(msg, preset = DesktopAssistantSettings.voicePreset.value, languageHint = languageHint)
                } finally {
                    bridge.setTemporaryDuckVolume(null)
                }
            } else {
                bridge.setTemporaryDuckVolume(null)
            }
            delay(if (isError) 1_400L else 900L)
            cancelActiveCapture()
        }
    }

    fun shutdown() {
        autoSleepJob?.cancel(); stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel(); previewJob?.cancel()
        ttsEngine.stop(); bridge.setTemporaryDuckVolume(null)
        DesktopGlobalHotkey.stop()
        DesktopAudioInputService.stop()
        LocalWhisperHookAdapter.shutdownServer()
        DesktopSherpaAsrEngine.releaseAll()
        DesktopSherpaKwsEngine.shutdown()
        DesktopVoskEngine.shutdown()
    }
}
