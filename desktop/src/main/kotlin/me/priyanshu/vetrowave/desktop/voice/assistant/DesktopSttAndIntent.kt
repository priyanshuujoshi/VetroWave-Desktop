package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface SttResult {
    data class Success(val text: String, val remainingRequests: String?) : SttResult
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
            setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.7")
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
    fun modelFile(tier: DesktopWhisperModelTier): File = File(vioDir(), tier.filename)
    fun isTierInstalled(tier: DesktopWhisperModelTier): Boolean = modelFile(tier).let { it.isFile && it.length() >= 30_000_000L }

    fun refreshStatus() {
        val binOk = cliExecutable().isFile || File(DesktopAssistantSettings.localWhisperBinaryPath.value).isFile
        val tiers = DesktopWhisperModelTier.entries.filter(::isTierInstalled).map { it.id }.toSet()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(binaryInstalled = binOk, installedTiers = tiers)
        }
    }

    suspend fun downloadTier(tier: DesktopWhisperModelTier) = withContext(Dispatchers.IO) {
        refreshStatus()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(downloading = true, progress = 0.02f, detail = "Preparing ${tier.label}...")
        }
        try {
            val dir = vioDir()
            if (!cliExecutable().isFile && System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
                DesktopAssistantSettings.updateWhisperStatus {
                    it.copy(downloading = true, progress = 0.04f, detail = "Downloading Whisper CPU engine...")
                }
                val zipFile = File(dir, "whisper-bin-x64.zip.part")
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
                                File(dir, leaf).outputStream().buffered().use { out -> zis.copyTo(out) }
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
                val part = File(dir, "${tier.filename}.part")
                downloadFile(tier.downloadUrl, part) { frac, gotMb, totalMb ->
                    DesktopAssistantSettings.updateWhisperStatus {
                        val totalText = if (totalMb > 0) " / $totalMb MB" else ""
                        it.copy(downloading = true, progress = 0.18f + frac * 0.80f, detail = "Downloading ${tier.id}: $gotMb MB$totalText")
                    }
                }
                if (dest.exists()) dest.delete()
                part.renameTo(dest)
            }

            DesktopAssistantSettings.setDesktopWhisperTier(tier)
            if (cliExecutable().isFile) {
                DesktopAssistantSettings.setLocalWhisperPaths(cliExecutable().absolutePath, dest.absolutePath)
            }
            refreshStatus()
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(downloading = false, progress = 1f, detail = "${tier.label} Ready ✓")
            }
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Whisper download failed: ${t.message}")
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(downloading = false, progress = 0f, detail = "Download failed: ${t.message}")
            }
        }
    }

    fun removeTier(tier: DesktopWhisperModelTier) {
        val f = modelFile(tier)
        if (f.exists()) f.delete()
        if (DesktopAssistantSettings.localWhisperModelPath.value == f.absolutePath) {
            DesktopAssistantSettings.setLocalWhisperPaths(DesktopAssistantSettings.localWhisperBinaryPath.value, "")
        }
        refreshStatus()
    }

    private fun downloadFile(url: String, dest: File, onFrac: (Float) -> Unit) =
        downloadFile(url, dest) { frac, _, _ -> onFrac(frac) }

    private fun downloadFile(url: String, dest: File, onProg: (Float, Long, Long) -> Unit) {
        var cur = url
        repeat(5) {
            val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 30_000
                setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.7")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect missing location")
                cur = URL(URL(cur), loc).toString()
                return@repeat
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code")
            }
            val total = conn.contentLengthLong
            var got = 0L
            conn.inputStream.buffered().use { inp ->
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
            conn.disconnect()
            return
        }
        throw IllegalStateException("Too many redirects")
    }
}

object LocalWhisperHookAdapter {
    private fun resolvedPair(): Pair<File, File>? {
        val vioDir = DesktopWhisperManager.vioDir()
        val chosenTier = DesktopAssistantSettings.desktopWhisperTier.value
        val preferredBin = File(DesktopAssistantSettings.localWhisperBinaryPath.value).takeIf { it.isFile }
            ?: listOf("whisper-cli.exe", "main.exe").map { File(vioDir, it) }.firstOrNull { it.isFile }
            ?: return null
        val preferredModel = DesktopWhisperManager.modelFile(chosenTier).takeIf { it.isFile && it.length() >= 30_000_000L }
            ?: File(DesktopAssistantSettings.localWhisperModelPath.value).takeIf { it.isFile && it.length() >= 30_000_000L }
            ?: DesktopWhisperModelTier.entries.map(DesktopWhisperManager::modelFile).firstOrNull { it.isFile && it.length() >= 30_000_000L }
            ?: return null
        return preferredBin to preferredModel
    }

    fun isConfigured(): Boolean = resolvedPair() != null

    suspend fun transcribe(wavBytes: ByteArray, languageCode: String = "auto"): SttResult = withContext(Dispatchers.IO) {
        val (bin, model) = resolvedPair() ?: return@withContext SttResult.Error("Local Whisper not configured")
        val tmpWav = File.createTempFile("vio_cmd_", ".wav")
        try {
            tmpWav.writeBytes(wavBytes)
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6).toString()
            val args = mutableListOf(
                bin.absolutePath,
                "-m", model.absolutePath,
                "-f", tmpWav.absolutePath,
                "-t", threads,
                "-nt", "-np",
            )
            if (languageCode != "auto" && languageCode.isNotBlank()) {
                args += listOf("-l", languageCode)
            }
            val proc = ProcessBuilder(args).apply { directory(bin.parentFile) }.redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
            val text = out.lines().map { it.trim() }.lastOrNull { it.isNotBlank() && !it.startsWith("[") && !it.startsWith("whisper_") && !it.startsWith("system_info:") }.orEmpty()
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
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
            (out.lines().lastOrNull()?.trim()?.toIntOrNull() ?: 0) > 0
        }.getOrDefault(false)
        cachedInstalled = ok
        return ok
    }

    suspend fun transcribe(wavBytes: ByteArray): SttResult = withContext(Dispatchers.IO) {
        if (!isAvailable()) return@withContext SttResult.Error("Windows Speech recognizer not installed")
        val tmpWav = File.createTempFile("vio_win_stt_", ".wav")
        try {
            tmpWav.writeBytes(wavBytes)
            val safePath = tmpWav.absolutePath.replace("'", "''")
            val script = """
                Add-Type -AssemblyName System.Speech
                ${'$'}rec = New-Object System.Speech.Recognition.SpeechRecognitionEngine
                ${'$'}rec.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
                ${'$'}rec.SetInputToWaveFile('$safePath')
                ${'$'}res = ${'$'}rec.Recognize()
                ${'$'}rec.Dispose()
                if (${'$'}res) { ${'$'}res.Text }
            """.trimIndent()
            val proc = ProcessBuilder("powershell", "-NoProfile", "-Command", script).redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            proc.waitFor()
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
    )

    fun isBarePlayLeadCommand(rawTranscript: String, wakeWord: WakeWord): Boolean {
        val cleaned = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?').lowercase()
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
        return when {
            Regex("[¡¿ñ]|\\b(reproduce|pon|cancion|canción|escuchar|buenos|buenas|hola|estoy|estás|gracias|música)\\b").containsMatchIn(low) -> "es"
            Regex("[ãõç]|\\b(toca|tocar|música|ouvir|olá|obrigado|você)\\b").containsMatchIn(low) -> "pt"
            Regex("\\b(joue|mets|chanson|écouter|bonjour|salut|merci|musique)\\b").containsMatchIn(low) -> "fr"
            Regex("\\b(hindi|bollywood|punjabi|bajao|chalao|sunao|lagao|gaana|gana|kaisi|kaise|mere liye|tum|tera|mera|pyar|ishq|dil|pehli dafa|kesariya|gharahua|tu aisa|arijit|osho jain)\\b").containsMatchIn(low) -> "hi"
            Regex("\\b(urdu|ghazal|qawwali|nusrat|rahat|abida)\\b").containsMatchIn(low) -> "ur"
            settingLang != AssistantLanguage.AUTO -> settingLang.whisperCode.lowercase()
            else -> "en"
        }
    }

    fun parseCommandOnly(rawTranscript: String, wakeWord: WakeWord): AssistantIntent {
        val cleaned = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?')
        if (cleaned.isEmpty()) return AssistantIntent.Unknown
        val lower = cleaned.lowercase()
        when {
            Regex("^(?:please\\s+)?(?:pause|stop)(?:\\s+(?:the|this))?(?:\\s+(?:song|track|music|playback))?$").matches(lower) ||
                lower in setOf("pausa", "detener", "pare", "ruko", "roko", "gaana roko", "रुको", "रोको") -> return AssistantIntent.Pause
            Regex("^(?:please\\s+)?(?:play|resume|continue)(?:\\s+(?:the|this))?(?:\\s+(?:song|track|music))?$").matches(lower) -> return AssistantIntent.Resume
            Regex("^(?:please\\s+)?(?:(?:play|go\\s+to)\\s+(?:the\\s+)?)?(?:skip|next)(?:\\s+(?:this|the|to\\s+(?:the\\s+)?next))?(?:\\s+(?:song|track|one))?$").matches(lower) ||
                lower in setOf("siguiente", "proxima", "próxima", "suivant", "agla gana", "अगला गाना") -> return AssistantIntent.NextTrack
            Regex("^(?:please\\s+)?(?:previous|prev|back|go\\s+back|last\\s+song|previous\\s+song)$").matches(lower) -> return AssistantIntent.PreviousTrack
            Regex("^(?:please\\s+)?(?:like|love|favorite|save)(?:\\s+(?:this|the))?(?:\\s+(?:song|track))?$").matches(lower) -> return AssistantIntent.LikeCurrent
            lower.contains("lyrics") -> return AssistantIntent.OpenLyrics
            lower == "shuffle" || lower == "shuffle on" || lower == "turn on shuffle" ||
                lower == "enable shuffle" || lower == "turn shuffle on" ||
                lower == "shuffle songs" || lower == "shuffle music" || lower == "shuffle my music" -> return AssistantIntent.ToggleShuffle(true)
            lower == "shuffle off" || lower == "turn off shuffle" || lower == "disable shuffle" || lower == "stop shuffle" -> return AssistantIntent.ToggleShuffle(false)
            lower.contains("what's the time") || lower.contains("what time") || lower == "time" || lower.contains("कितने बजे") -> return AssistantIntent.CurrentTime
            lower.contains("what's the date") || lower.contains("today's date") || lower.contains("what day is today") -> return AssistantIntent.CurrentDate
            lower.contains("what song") || lower.contains("what is playing") || lower.contains("what's playing") -> return AssistantIntent.WhatIsPlaying
            Regex("^(?:please\\s+)?(?:play|put\\s+on|listen\\s+to|bajao|chalao|toca|reproduce|joue|बजाओ|चलाओ)?\\s*(?:my\\s+)?(?:liked\\s+songs|favorite\\s+songs|पसंदीदा\\s+गाने)$").matches(lower) ->
                return AssistantIntent.PlayLikedSongs
        }
        Regex("(?:skip|forward|seek)\\s+(?:ahead\\s+)?(\\d+)\\s*(?:s|sec|seconds?)").find(lower)?.let { m ->
            return AssistantIntent.SeekRelativeSeconds(m.groupValues[1].toIntOrNull() ?: 15)
        }
        Regex("(?:rewind|back|go\\s+back)\\s+(\\d+)\\s*(?:s|sec|seconds?)").find(lower)?.let { m ->
            return AssistantIntent.SeekRelativeSeconds(-(m.groupValues[1].toIntOrNull() ?: 15))
        }
        if (lower in setOf("restart", "restart song", "restart this song", "play from start", "start over", "replay")) {
            return AssistantIntent.SeekRelativeSeconds(-36_000)
        }
        Regex("(?:set\\s+(?:the\\s+)?|turn\\s+)?volume\\s+(?:to\\s+)?(\\d{1,3})\\s*(?:%|percent)?").find(lower)?.let { m ->
            return AssistantIntent.SetVolumePercent((m.groupValues[1].toIntOrNull() ?: 50).coerceIn(0, 100))
        }
        if (lower in setOf("mute", "mute volume", "volume zero")) return AssistantIntent.SetVolumePercent(0)
        if (lower in setOf("volume up", "turn up volume", "turn up the volume", "increase volume", "turn it up", "louder")) return AssistantIntent.SetVolumePercent(85)
        if (lower in setOf("volume down", "turn down volume", "turn down the volume", "decrease volume", "turn it down", "quieter")) return AssistantIntent.SetVolumePercent(35)
        when {
            lower in setOf("repeat off", "turn off repeat", "turn repeat off", "disable repeat", "stop repeat", "loop off") ->
                return AssistantIntent.SetRepeatMode("off")
            lower in setOf("repeat one", "repeat this song", "repeat song", "loop this song", "loop song", "loop on", "repeat on", "repeat", "enable repeat") ->
                return AssistantIntent.SetRepeatMode("one")
            lower in setOf("repeat all", "repeat queue", "repeat playlist", "loop playlist", "loop all") ->
                return AssistantIntent.SetRepeatMode("all")
        }
        if (lower in setOf("cancel sleep timer", "cancel timer", "cancel the sleep timer", "turn off sleep timer", "sleep timer off", "stop sleep timer")) return AssistantIntent.CancelSleepTimer
        if (lower in setOf("stop after this song", "sleep after this song", "pause after this song")) return AssistantIntent.SetSleepTimerAfterTrack
        Regex("(?:set\\s+(?:a\\s+|the\\s+)?sleep\\s+timer|set\\s+(?:a\\s+)?timer|sleep\\s+timer|sleep|stop\\s+(?:music|playing)?|pause\\s+(?:music|playing)?)\\s+(?:for\\s+|in\\s+|after\\s+|to\\s+)?(\\d{1,3})\\s*(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|घंटे|मिनट)?").find(lower)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 30
            val u = m.groupValues[2]
            return AssistantIntent.SetSleepTimerMinutes((if (u.startsWith("h") || u == "घंटे") n * 60 else n).coerceIn(1, 720))
        }
        Regex("(?:set\\s+(?:a\\s+|the\\s+)?)?(\\d{1,3})[-\\s]+(h|hr|hrs|hour|hours|m|min|mins|minute|minutes|मिनट)\\s+(?:sleep\\s+)?timer").find(lower)?.let { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 30
            return AssistantIntent.SetSleepTimerMinutes((if (m.groupValues[2].startsWith("h")) n * 60 else n).coerceIn(1, 720))
        }
        Regex("^(?:please\\s+|can\\s+you\\s+)?(?:add|put|save)\\s+(?:this\\s+|the\\s+current\\s+)?(?:(?:song|track)\\s+)?(?:to|in|into)\\s+(?:my\\s+)?(?:playlist\\s+)?(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            val pl = m.groupValues[1].replace(Regex("\\s+playlist$", RegexOption.IGNORE_CASE), "").trim()
            if (pl.isNotEmpty()) return AssistantIntent.AddToPlaylist(pl)
        }
        Regex("^(?:please\\s+)?(?:play|put\\s+on|bajao|chalao)\\s+(?:all\\s+|top\\s+)?(?:songs|tracks|music|gane)\\s+(?:by|of|from)\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            if (m.groupValues[1].isNotBlank()) return AssistantIntent.PlayQuery(m.groupValues[1].trim(), "artist")
        }
        Regex("^(?:please\\s+)?(?:play|put\\s+on|open|bajao|chalao)\\s+(?:a\\s+|the\\s+|my\\s+)?playlist\\s+(.+)$", RegexOption.IGNORE_CASE).find(cleaned)?.let { m ->
            if (m.groupValues[1].isNotBlank()) return AssistantIntent.PlayQuery(m.groupValues[1].trim(), "playlist")
        }
        val playMatch = Regex(
            "^(?:please\\s+|just\\s+|now\\s+|ok\\s+|okay\\s+|yeah\\s+|zara\\s+|can\\s+you\\s+|could\\s+you\\s+)?(?:play\\s+kar\\s+do|play\\s+karo|play|paly|plai|put\\s+on|listen\\s+to|queue|bajao|chalao|sunao|lagao|toca|reproduce|pon|joue|mets|प्ले|बजाओ|चलाओ|सुनाओ)\\s+(.+)$",
            RegexOption.IGNORE_CASE,
        ).find(cleaned)
        if (playMatch != null) {
            val rawTarget = playMatch.groupValues[1]
                .replace(Regex("\\s+(?:please|now|right\\s+now)$", RegexOption.IGNORE_CASE), "")
                .trim()
            val normIdiom = rawTarget.lowercase()
            val isNonMusicIdiom = nonMusicPlayIdioms.any { idiom ->
                normIdiom == idiom || normIdiom.startsWith("$idiom ") || normIdiom.endsWith(" $idiom")
            }
            if (rawTarget.isNotEmpty() && !isNonMusicIdiom) {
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
        return AssistantIntent.Unknown
    }

    fun parseLocal(rawTranscript: String, wakeWord: WakeWord, userName: String? = null): AssistantIntent {
        val cmd = parseCommandOnly(rawTranscript, wakeWord)
        if (cmd != AssistantIntent.Unknown) return cmd
        val cleaned = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?').lowercase()
        val safeName = userName?.trim()?.takeIf { it.isNotBlank() }
        return when {
            cleaned in setOf("what is my name", "what's my name", "who am i", "tell me my name") ->
                AssistantIntent.SpeakReply(if (safeName != null) "Your name is $safeName." else "You haven't entered your name yet.")
            cleaned in setOf("how are you", "how are you doing") -> AssistantIntent.SpeakReply("I'm doing great and ready to help!")
            cleaned in setOf("kaisi ho", "kaise ho", "कैसी हो", "कैसे हो") -> AssistantIntent.SpeakReply("मैं बिल्कुल ठीक हूँ! कौन सा गाना बजाऊँ?")
            cleaned in setOf("hi", "hello", "hey") -> AssistantIntent.SpeakReply(if (safeName != null) "Hi $safeName! What can I play for you?" else "Hi! What can I play for you?")
            cleaned in setOf("thank you", "thanks") -> AssistantIntent.SpeakReply("You're welcome!")
            cleaned in setOf("sorry") -> AssistantIntent.SpeakReply("No worries at all!")
            else -> AssistantIntent.Unknown
        }
    }

    fun parseWeatherQuery(rawTranscript: String, wakeWord: WakeWord): AssistantIntent.WeatherQuery? {
        val cleaned = WakeWordMatcher.stripWakeGreeting(rawTranscript, wakeWord).trim().trimEnd('.', '!', '?')
        val lower = cleaned.lowercase()
        if (lower.contains("weather") || lower.contains("temperature") || lower.contains("forecast") ||
            lower.contains("mausam") || lower.contains("मौसम") || lower.contains("तापमान")
        ) {
            val loc = Regex("\\b(?:in|at|for|में|का)\\s+([\\p{L}\\s]{2,30})$", RegexOption.IGNORE_CASE).find(cleaned)?.groupValues?.get(1)?.trim()
                ?.takeIf { it.lowercase() !in setOf("today", "now", "right now", "outside", "आज") }
            return AssistantIntent.WeatherQuery(loc)
        }
        return null
    }

    private fun localizeApiKeyRequiredReply(langFamily: String): String = when (langFamily.lowercase()) {
        "hi" -> "मौसम और स्मार्ट सवालों के लिए Vio Settings में फ्री Groq, Gemini या OpenAI API कुंजी जोड़ें। गाना चलाना, स्लीप टाइमर और बेसिक कंट्रोल बिना कुंजी के काम करते हैं।"
        "es" -> "Agrega una clave API de Groq, Gemini u OpenAI en Ajustes de Vio para el clima y preguntas complejas. Los controles básicos funcionan sin clave."
        "pt" -> "Adicione uma chave API do Groq, Gemini ou OpenAI nas Configurações do Vio para clima e perguntas complexas. Controles básicos funcionam sem chave."
        "fr" -> "Ajoutez une clé API Groq, Gemini ou OpenAI dans les paramètres Vio pour la météo et les questions complexes. Les commandes de base fonctionnent sans clé."
        "ru" -> "Добавьте ключ Groq, Gemini или OpenAI в настройках Vio для погоды и сложных вопросов. Базовые команды работают без ключа."
        else -> "Add a free Groq, Gemini, or OpenAI API key in Vio Settings for weather and smart questions. Basic music controls and timers work on-device without a key."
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
        val cleaned = WakeWordMatcher.stripWakeGreeting(transcript, wakeWord)
        if (cleaned.isBlank()) return ResolvedDesktopAssistantResult(AssistantIntent.Unknown)

        val groqK = DesktopAssistantSettings.groqKey.value.trim()
        val oaiK = DesktopAssistantSettings.openAiKey.value.trim()
        val gemK = DesktopAssistantSettings.geminiKey.value.trim()
        val hasAnyKey = groqK.isNotEmpty() || oaiK.isNotEmpty() || gemK.isNotEmpty()
        if (!hasAnyKey) {
            return ResolvedDesktopAssistantResult(
                AssistantIntent.SpeakReply(localizeApiKeyRequiredReply(detectLanguageFamily(cleaned))),
            )
        }

        parseWeatherQuery(transcript, wakeWord)?.let { return ResolvedDesktopAssistantResult(it) }

        if (DesktopAssistantSettings.llmFallbackEnabled.value) {
            val prompt = """
                You are ${wakeWord.displayName}, the warm voice assistant inside VetroWave Desktop Music${userName?.takeIf { it.isNotBlank() }?.let { ", helping $it" } ?: ""}.
                Now playing: ${nowPlaying ?: "Nothing playing"}.
                Reply concisely in the SAME language the user spoke (English, Hindi, Urdu, Spanish, Portuguese, French, Arabic, or Russian). Never say "I don't know".
                To control VetroWave, put ONE tag at the start of line 1 followed by a short 1-sentence spoken confirmation on the next line:
                @play <song name> | @play_artist <artist> | @play_playlist <name> | @play_liked | @pause | @resume | @next | @previous | @like | @lyrics | @shuffle <on|off> | @repeat <one|all|off> | @sleep_timer <mins> | @add_playlist <name> | @volume <0-100> | @time | @date | @weather <city>
                ONLY emit @play when the user EXPLICITLY asks to play, put on, or listen to a song/artist/playlist. NEVER emit @play during normal conversation.
            """.trimIndent()

            groqK.takeIf { it.isNotEmpty() }?.let { k ->
                queryChat("https://api.groq.com/openai/v1/chat/completions", k, "llama-3.3-70b-versatile", cleaned, prompt, history)?.let { return it }
            }
            oaiK.takeIf { it.isNotEmpty() }?.let { k ->
                queryChat("https://api.openai.com/v1/chat/completions", k, "gpt-4o-mini", cleaned, prompt, history)?.let { return it }
            }
        }
        val off = parseLocal(transcript, wakeWord, userName)
        return ResolvedDesktopAssistantResult(off)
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
                    "play" -> if (arg.isNotBlank()) AssistantIntent.PlayQuery(arg, "song") else null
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
                    "volume" -> AssistantIntent.SetVolumePercent((arg.filter { it.isDigit() }.toIntOrNull() ?: 60).coerceIn(0, 100))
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
    @Volatile
    private var previewing = false
    private val history = ArrayDeque<Pair<String, String>>()

    init {
        DesktopAssistantSettings.refreshPiperStatus(ttsEngine.installedPiperIds())
        DesktopWhisperManager.refreshStatus()
        syncFromSettings()
    }

    fun syncFromSettings() {
        val beta = DesktopAssistantSettings.betaEnabled.value
        _state.update {
            it.copy(
                betaEnabled = beta,
                wakeWord = DesktopAssistantSettings.wakeWord.value,
                handsFreeEnabled = DesktopAssistantSettings.handsFreeEnabled.value,
                continuousConversation = DesktopAssistantSettings.continuousConversation.value,
                buttonStyle = DesktopAssistantSettings.buttonStyle.value,
                sttProvider = DesktopAssistantSettings.sttProvider.value,
                speakResponses = DesktopAssistantSettings.speakResponses.value,
                ttsProvider = DesktopAssistantSettings.ttsProvider.value,
                llmFallbackEnabled = DesktopAssistantSettings.llmFallbackEnabled.value,
                phase = if (!beta) AssistantPhase.DISABLED else it.phase,
                overlayVisible = if (!beta) false else it.overlayVisible,
            )
        }
        evaluateStage1()
    }

    fun setWindowFocused(focused: Boolean) {
        if (_state.value.windowFocused == focused) return
        _state.update { it.copy(windowFocused = focused) }
        if (!focused) stopAllOnBlurOrMinimize() else evaluateStage1()
    }

    fun onTapTrigger() {
        syncFromSettings()
        if (!_state.value.betaEnabled) return
        if (_state.value.overlayVisible && stage2Job?.isActive == true) {
            cancelActiveCapture()
        } else {
            startStage2Session(fromWakeWord = false, wakeTranscript = null)
        }
    }

    fun previewWakeWordAck(word: WakeWord) {
        previewJob?.cancel()
        previewJob = scope.launch {
            previewing = true
            stage1Job?.cancel()
            try { ttsEngine.playWakeAck(word.gender) } finally { previewing = false; evaluateStage1() }
        }
    }

    fun previewSelectedVoice() {
        previewJob?.cancel()
        previewJob = scope.launch {
            previewing = true
            stage1Job?.cancel()
            try {
                val wake = DesktopAssistantSettings.wakeWord.value
                ttsEngine.speak("Hi, I'm ${wake.displayName}. Ask me to play your music anytime.", wake.gender)
            } finally { previewing = false; evaluateStage1() }
        }
    }

    fun cancelActiveCapture() {
        dismissJob?.cancel()
        stage2Job?.cancel()
        history.clear()
        ttsEngine.stop()
        bridge.setTemporaryDuckVolume(null)
        _state.update {
            it.copy(
                overlayVisible = false,
                transcript = "",
                statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening"),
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
        val hasStt = LocalWhisperHookAdapter.isConfigured() ||
            DesktopWindowsSpeechAdapter.isAvailable() ||
            DesktopAssistantSettings.groqKey.value.isNotBlank() ||
            DesktopAssistantSettings.geminiKey.value.isNotBlank() ||
            DesktopAssistantSettings.openAiKey.value.isNotBlank()
        val shouldRun = st.betaEnabled && st.handsFreeEnabled && st.windowFocused && !st.overlayVisible && !previewing && hasStt
        if (!shouldRun) {
            stage1Job?.cancel()
            if (st.phase == AssistantPhase.ARMED_HANDS_FREE) _state.update { it.copy(phase = AssistantPhase.IDLE, audioLevel = 0f) }
            return
        }
        if (stage1Job?.isActive == true) return
        _state.update { it.copy(phase = AssistantPhase.ARMED_HANDS_FREE) }
        stage1Job = scope.launch {
            while (true) {
                val c = _state.value
                if (!c.betaEnabled || !c.handsFreeEnabled || !c.windowFocused || c.overlayVisible || previewing) break
                var triggered = false
                try {
                    detector.monitorWakeWord(
                        canRun = {
                            val cur = _state.value
                            cur.betaEnabled && cur.handsFreeEnabled && cur.windowFocused && !cur.overlayVisible && !previewing
                        },
                        isMusicPlaying = { bridge.isPlaying() },
                        calibratedRmsFloor = { DesktopAssistantSettings.calibratedRmsFloor.value },
                        onLevel = { lvl -> _state.update { it.copy(audioLevel = lvl * 0.4f) } },
                        onWakeAudioReady = { pcm ->
                            val wav = DesktopWavEncoder.encodePcm16Mono(pcm, DesktopWakeDetector.SAMPLE_RATE)
                            val wake = _state.value.wakeWord
                            val lang = DesktopAssistantSettings.speechLanguage.value
                            val playing = bridge.isPlaying()
                            val res = transcribeAudio(wav, wake, lang)
                            val heard = (res as? SttResult.Success)?.text?.trim().orEmpty()
                            val aliases = DesktopAssistantSettings.learnedAliasesFor(wake)
                            if (heard.isBlank() || !WakeWordMatcher.matchesStrictStage1Wake(heard, wake, aliases, strictMusicMode = playing)) {
                                return@monitorWakeWord false
                            }
                            triggered = true
                            startStage2Session(fromWakeWord = true, wakeTranscript = heard)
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

    private suspend fun transcribeAudio(wav: ByteArray, wake: WakeWord, lang: AssistantLanguage): SttResult {
        val pref = DesktopAssistantSettings.sttProvider.value
        val groq = DesktopAssistantSettings.groqKey.value.trim()
        val gemini = DesktopAssistantSettings.geminiKey.value.trim()
        val oai = DesktopAssistantSettings.openAiKey.value.trim()

        if (pref == DesktopSttProvider.LOCAL_WHISPER_HOOK && LocalWhisperHookAdapter.isConfigured()) {
            val local = LocalWhisperHookAdapter.transcribe(wav, lang.whisperCode)
            if (local is SttResult.Success && local.text.isNotBlank()) return local
        }
        if (pref == DesktopSttProvider.SMART_AUTO && LocalWhisperHookAdapter.isConfigured()) {
            val local = LocalWhisperHookAdapter.transcribe(wav, lang.whisperCode)
            if (local is SttResult.Success && local.text.isNotBlank()) return local
        }
        if (groq.isNotBlank() && DesktopGroqWhisperAdapter.remainingCooldownSeconds() == 0) {
            val r = DesktopGroqWhisperAdapter.transcribe(wav, wake.displayName, lang.whisperCode)
            if (r is SttResult.Success) return r
        }
        if (gemini.isNotBlank() && DesktopGeminiSttAdapter.remainingCooldownSeconds() == 0) {
            val r = DesktopGeminiSttAdapter.transcribe(wav, gemini, lang.label)
            if (r is SttResult.Success) return r
        }
        if (oai.isNotBlank() && DesktopOpenAiSttAdapter.remainingCooldownSeconds() == 0) {
            val r = DesktopOpenAiSttAdapter.transcribe(wav, oai, wake.displayName, lang.whisperCode)
            if (r is SttResult.Success) return r
        }
        if (LocalWhisperHookAdapter.isConfigured()) {
            val local = LocalWhisperHookAdapter.transcribe(wav, lang.whisperCode)
            if (local is SttResult.Success) return local
        }
        if (DesktopWindowsSpeechAdapter.isAvailable()) {
            val winRes = DesktopWindowsSpeechAdapter.transcribe(wav)
            if (winRes is SttResult.Success) return winRes
        }
        return SttResult.Error("Download a Whisper model or add Groq API key in Vio Settings")
    }

    fun submitTextCommand(commandText: String) {
        val raw = commandText.trim()
        if (raw.isBlank() || !_state.value.betaEnabled) return
        val wake = _state.value.wakeWord
        stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel()
        stage2Job = scope.launch {
            _state.update { it.copy(overlayVisible = true, transcript = "\"$raw\"", phase = AssistantPhase.THINKING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "thinking")) }
            val resolved = DesktopIntentResolver.resolveWithFallback(raw, wake, bridge.currentTrackSummary(), bridge.listenerName(), history.toList())
            val (msg, err, spokenLang) = executeIntent(resolved.intent, resolved.customReply, raw)
            history.addLast(raw to msg); while (history.size > 4) history.removeFirst()
            finish(msg, speak = DesktopAssistantSettings.speakResponses.value, isError = err, languageHint = spokenLang)
        }
    }

    private fun startStage2Session(fromWakeWord: Boolean, wakeTranscript: String?) {
        val st = _state.value
        if (!st.betaEnabled || !st.windowFocused) return
        stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel()

        stage2Job = scope.launch {
            bridge.setTemporaryDuckVolume(0.26f)
            var pendingInline = wakeTranscript?.takeIf { fromWakeWord }
            var pendingPlayPrefix: String? = null
            var isFollowUp = false
            var prompt = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")

            while (_state.value.betaEnabled && _state.value.windowFocused) {
                val wake = _state.value.wakeWord
                val lang = DesktopAssistantSettings.speechLanguage.value
                var inlineCmd: String? = null
                if (pendingInline != null) {
                    val stripped = WakeWordMatcher.stripWakeGreeting(pendingInline, wake, DesktopAssistantSettings.learnedAliasesFor(wake))
                    val words = stripped.split(Regex("\\s+")).filter { it.isNotBlank() }
                    pendingInline = null
                    if (words.size == 1 && DesktopIntentResolver.isBarePlayLeadCommand(stripped, wake)) {
                        pendingPlayPrefix = stripped
                    } else if (stripped.length >= 7 && words.size >= 2) {
                        inlineCmd = stripped
                    }
                }

                _state.update {
                    it.copy(
                        overlayVisible = true,
                        phase = if (inlineCmd != null) AssistantPhase.THINKING else AssistantPhase.LISTENING,
                        transcript = if (inlineCmd != null) "\"$inlineCmd\"" else "",
                        statusText = if (fromWakeWord && inlineCmd == null && pendingPlayPrefix == null && !isFollowUp) {
                            if (wake.gender == VoiceGender.FEMALE) "Mm-hmm?" else "Uh-huh?"
                        } else prompt,
                        errorDetail = null,
                    )
                }

                if (fromWakeWord && inlineCmd == null && pendingPlayPrefix == null && !isFollowUp) {
                    ttsEngine.playWakeAck(wake.gender)
                    delay(85)
                    _state.update { it.copy(statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "listening")) }
                }

                val sttRes = if (inlineCmd != null) {
                    SttResult.Success(inlineCmd, null)
                } else {
                    val cap = detector.captureCommandSpeech(
                        canRun = { _state.value.windowFocused && _state.value.overlayVisible && _state.value.betaEnabled },
                        silenceTailMs = if (pendingPlayPrefix != null) 820L else 620L,
                        onLevel = { lvl -> _state.update { it.copy(audioLevel = lvl) } },
                    )
                    if (!_state.value.windowFocused || !_state.value.overlayVisible) {
                        bridge.setTemporaryDuckVolume(null); return@launch
                    }
                    if (cap == null) {
                        // Close cleanly after 5s silence
                        cancelActiveCapture(); return@launch
                    }
                    _state.update { it.copy(phase = AssistantPhase.TRANSCRIBING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "understanding"), audioLevel = 0f) }
                    transcribeAudio(cap.wav, wake, lang)
                }

                when (sttRes) {
                    is SttResult.RateLimited -> {
                        finish("Rate limited (${sttRes.retryAfterSeconds}s)", speak = true, isError = true); return@launch
                    }
                    is SttResult.Error -> {
                        finish(sttRes.message, speak = true, isError = true); return@launch
                    }
                    is SttResult.Success -> {
                        var raw = sttRes.text.trim()
                        if (raw.isBlank()) {
                            cancelActiveCapture(); return@launch
                        }
                        val activePrefix = pendingPlayPrefix
                        pendingPlayPrefix = null
                        if (!activePrefix.isNullOrBlank() && !DesktopIntentResolver.startsWithPlayLead(raw)) {
                            raw = "$activePrefix $raw"
                        }
                        val cleanedLower = WakeWordMatcher.stripWakeGreeting(raw, wake).lowercase().trim('.', '!', '?')
                        if (cleanedLower in setOf("bye", "okay bye", "ok bye", "goodbye", "stop", "that's all", "cancel", "ruko", "बस", "बाय")) {
                            cancelActiveCapture(); return@launch
                        }
                        if (DesktopIntentResolver.isBarePlayLeadCommand(raw, wake) &&
                            (bridge.isPlaying() || bridge.currentTrackSummary().isNullOrBlank())
                        ) {
                            val ask = DesktopL10n.t(DesktopL10n.resolveLangCode(), "which_song")
                            _state.update { it.copy(phase = AssistantPhase.LISTENING, transcript = "\"$raw\"", statusText = ask, audioLevel = 0f) }
                            pendingPlayPrefix = "play"
                            if (DesktopAssistantSettings.speakResponses.value) ttsEngine.speak(ask, wake.gender)
                            prompt = ask; isFollowUp = true; continue
                        }

                        _state.update { it.copy(transcript = "\"$raw\"", phase = AssistantPhase.THINKING, statusText = DesktopL10n.t(DesktopL10n.resolveLangCode(), "thinking")) }
                        val resolved = DesktopIntentResolver.resolveWithFallback(raw, wake, bridge.currentTrackSummary(), bridge.listenerName(), history.toList())
                        if (resolved.intent == AssistantIntent.Unknown) {
                            val retryMsg = DesktopL10n.t(DesktopL10n.resolveLangCode(), "didnt_catch")
                            _state.update { it.copy(phase = AssistantPhase.ERROR, statusText = retryMsg, audioLevel = 0f) }
                            if (DesktopAssistantSettings.speakResponses.value) ttsEngine.speak("I didn't understand. Say it again.", wake.gender) else delay(800)
                            prompt = retryMsg; isFollowUp = true; continue
                        }

                        val (msg, err, spokenLang) = executeIntent(resolved.intent, resolved.customReply, raw)
                        history.addLast(raw to msg); while (history.size > 4) history.removeFirst()

                        val shouldContinue = DesktopAssistantSettings.continuousConversation.value && !err &&
                            resolved.intent !is AssistantIntent.PlayQuery && resolved.intent !is AssistantIntent.PlayLikedSongs &&
                            resolved.intent !is AssistantIntent.Resume && resolved.intent !is AssistantIntent.OpenLyrics
                        if (shouldContinue) {
                            _state.update { it.copy(phase = AssistantPhase.CONFIRMED, statusText = msg, audioLevel = 0f) }
                            if (DesktopAssistantSettings.speakResponses.value) {
                                ttsEngine.speak(msg, wake.gender, languageHint = spokenLang)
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

    private suspend fun executeIntent(intent: AssistantIntent, customReply: String?, raw: String): Triple<String, Boolean, String?> {
        var err = false
        var langHint: String? = DesktopIntentResolver.detectLanguageFamily(raw, customReply.orEmpty())
        val msg = when (intent) {
            is AssistantIntent.PlayQuery -> {
                val res = bridge.playSearch(intent.query, intent.kind)
                if (res.isSuccess) {
                    val label = res.getOrThrow()
                    val songLang = DesktopIntentResolver.detectLanguageFamily(raw, "${intent.query} $label")
                    langHint = songLang
                    val concise = if (intent.kind == "song") DesktopIntentResolver.conciseSongTitle(label) else label
                    if (intent.kind == "song" || customReply.isNullOrBlank()) DesktopIntentResolver.localizePlayAnnouncement(concise, songLang)
                    else customReply
                } else {
                    err = true; res.exceptionOrNull()?.message ?: "Couldn't find ${intent.query}"
                }
            }
            AssistantIntent.PlayLikedSongs -> {
                val res = bridge.playLikedSongs()
                if (res.isSuccess) DesktopIntentResolver.localizePlayAnnouncement(res.getOrThrow(), langHint ?: "en")
                else { err = true; res.exceptionOrNull()?.message ?: "Liked songs unavailable" }
            }
            AssistantIntent.Pause -> { bridge.pause(); "Paused" }
            AssistantIntent.Resume -> { bridge.resume(); "Resumed" }
            AssistantIntent.NextTrack -> { bridge.nextTrack(); "Skipped track" }
            AssistantIntent.PreviousTrack -> { bridge.previousTrack(); "Previous track" }
            is AssistantIntent.SeekRelativeSeconds -> { bridge.seekBySeconds(intent.deltaSeconds); "Seeked" }
            AssistantIntent.LikeCurrent -> bridge.toggleLikeCurrent().getOrElse { err = true; it.message ?: "No song" }
            is AssistantIntent.ToggleShuffle -> bridge.setShuffle(intent.enable).getOrElse { "Updated shuffle" }
            is AssistantIntent.SetVolumePercent -> bridge.setVolumePercent(intent.percent).getOrElse { "Volume set" }
            is AssistantIntent.SetSleepTimerMinutes -> bridge.setSleepTimerMinutes(intent.minutes).getOrElse { "Sleep timer updated" }
            AssistantIntent.SetSleepTimerAfterTrack -> bridge.setSleepTimerAfterTrack().getOrElse { "Stopping after song" }
            AssistantIntent.CancelSleepTimer -> bridge.cancelSleepTimer().getOrElse { "Sleep timer cancelled" }
            is AssistantIntent.AddToPlaylist -> bridge.addToPlaylist(intent.playlistName).getOrElse { err = true; it.message ?: "Couldn't add" }
            is AssistantIntent.SetRepeatMode -> bridge.setRepeatMode(intent.mode).getOrElse { "Updated repeat" }
            AssistantIntent.OpenLyrics -> { bridge.openLyrics(); "Opened lyrics" }
            AssistantIntent.CurrentTime -> "It's ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())}"
            AssistantIntent.CurrentDate -> "Today is ${SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())}"
            is AssistantIntent.WeatherQuery -> fetchWeatherSummary(intent.location)
            AssistantIntent.WhatIsPlaying -> bridge.currentTrackSummary()?.let { "Playing $it" } ?: "Nothing is playing right now"
            is AssistantIntent.SpeakReply -> intent.text
            AssistantIntent.Unknown -> { err = true; "Didn't understand" }
        }
        return Triple(msg, err, langHint)
    }

    private suspend fun fetchWeatherSummary(location: String?): String = withContext(Dispatchers.IO) {
        val loc = location?.trim().orEmpty()
        val path = if (loc.isEmpty()) "https://wttr.in/?format=%l:+%C,+%t" else "https://wttr.in/${URLEncoder.encode(loc, "UTF-8")}?format=%l:+%C,+%t"
        val conn = (URL(path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000; readTimeout = 6_000; setRequestProperty("User-Agent", "curl/8.4.0")
        }
        runCatching {
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() }.trim() else null
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("<") }
            ?: "Unable to fetch weather right now."
    }

    private fun finish(msg: String, speak: Boolean, isError: Boolean, languageHint: String? = null) {
        val wake = _state.value.wakeWord
        _state.update { it.copy(phase = if (isError) AssistantPhase.ERROR else AssistantPhase.CONFIRMED, statusText = msg, audioLevel = 0f) }
        bridge.setTemporaryDuckVolume(null)
        dismissJob?.cancel()
        dismissJob = scope.launch {
            if (speak) ttsEngine.speak(msg, wake.gender, languageHint = languageHint)
            delay(if (isError) 1_600L else 1_100L)
            cancelActiveCapture()
        }
    }

    fun shutdown() {
        stage1Job?.cancel(); stage2Job?.cancel(); dismissJob?.cancel(); previewJob?.cancel()
        ttsEngine.stop(); bridge.setTemporaryDuckVolume(null)
    }
}
