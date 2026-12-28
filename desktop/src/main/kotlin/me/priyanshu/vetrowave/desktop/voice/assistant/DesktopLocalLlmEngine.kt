package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

enum class DesktopLocalLlmTier(
    val id: String,
    val label: String,
    val subtitle: String,
    val filename: String,
    val sizeLabel: String,
    val downloadUrl: String,
) {
    QWEN_0_5B(
        id = "qwen2.5-0.5b",
        label = "Qwen 2.5 0.5B Instruct (~398 MB · Fast)",
        subtitle = "Ultra-fast local Q&A model on any Windows PC (Apache-2.0)",
        filename = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
        sizeLabel = "398 MB",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
    ),
    QWEN_1_5B(
        id = "qwen2.5-1.5b",
        label = "Qwen 2.5 1.5B Instruct (~986 MB · Rich)",
        subtitle = "Stronger multilingual answers & conversation on laptops with 8GB+ RAM",
        filename = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        sizeLabel = "986 MB",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
    );
}

/**
 * 100% offline Laptop Q&A model integration:
 * 1) Automatically uses local Ollama (`127.0.0.1:11434`) if installed & running on user's PC.
 * 2) Otherwise runs optional downloaded `llama.cpp` (`llama-cli.exe` + `Qwen 2.5 Q4_K_M`) offline.
 */
object DesktopLocalLlmEngine {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedOllamaModel: String? = null
    @Volatile
    private var lastOllamaProbeMs: Long = 0L

    fun llmDir(): File = File(DesktopWhisperManager.vioDir(), "llm").apply { mkdirs() }
    fun llamaCli(): File = File(llmDir(), "llama-cli.exe")
    fun modelFile(tier: DesktopLocalLlmTier): File = File(llmDir(), tier.filename)

    fun installedModelFile(): File? =
        DesktopLocalLlmTier.entries.reversed().map(::modelFile).firstOrNull { it.isFile && it.length() > 150_000_000L }

    fun isLocalLlamaInstalled(): Boolean = llamaCli().isFile && installedModelFile() != null

    fun refreshStatus() {
        val ollama = detectOllamaModel()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(
                localLlmInstalled = isLocalLlamaInstalled(),
                ollamaModel = ollama,
            )
        }
    }

    fun detectOllamaModel(): String? {
        val now = System.currentTimeMillis()
        if (now - lastOllamaProbeMs < 15_000L) return cachedOllamaModel
        lastOllamaProbeMs = now
        val detected = runCatching {
            val conn = (URL("http://127.0.0.1:11434/api/tags").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 500
                readTimeout = 800
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                val models = json.parseToJsonElement(raw).jsonObject["models"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.takeIf { n -> n.isNotBlank() } }
                models.firstOrNull { m ->
                    val low = m.lowercase()
                    low.contains("qwen") || low.contains("llama3.2") || low.contains("gemma") || low.contains("phi")
                } ?: models.firstOrNull()
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
        cachedOllamaModel = detected
        return detected
    }

    suspend fun queryLocalAnswer(
        utterance: String,
        sysPrompt: String,
        history: List<Pair<String, String>>,
    ): String? = withContext(Dispatchers.IO) {
        detectOllamaModel()?.let { model ->
            queryOllama(model, utterance, sysPrompt, history)?.let { return@withContext it }
        }
        val cli = llamaCli().takeIf { it.isFile } ?: return@withContext null
        val gguf = installedModelFile() ?: return@withContext null
        runCatching {
            val prompt = buildString {
                appendLine("<|im_start|>system")
                appendLine(sysPrompt)
                appendLine("<|im_end|>")
                for ((u, a) in history.takeLast(2)) {
                    appendLine("<|im_start|>user")
                    appendLine(u)
                    appendLine("<|im_end|>")
                    appendLine("<|im_start|>assistant")
                    appendLine(a)
                    appendLine("<|im_end|>")
                }
                appendLine("<|im_start|>user")
                appendLine(utterance)
                appendLine("<|im_end|>")
                append("<|im_start|>assistant\n")
            }
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 6).toString()
            val proc = ProcessBuilder(
                cli.absolutePath,
                "-m", gguf.absolutePath,
                "-t", threads,
                "-n", "96",
                "--temp", "0.5",
                "-no-cnv",
                "-p", prompt,
            ).apply { directory(cli.parentFile) }.redirectErrorStream(true).start()
            val outBuf = StringBuilder()
            val reader = Thread {
                runCatching { proc.inputStream.bufferedReader().forEachLine { outBuf.appendLine(it) } }
            }.apply { isDaemon = true; start() }
            val ok = proc.waitFor(12, TimeUnit.SECONDS)
            if (!ok) {
                proc.destroyForcibly()
                return@withContext null
            }
            runCatching { reader.join(350) }
            val full = outBuf.toString()
            val afterAssistant = full.substringAfterLast("<|im_start|>assistant", full)
                .substringBefore("<|im_end|>")
                .trim()
            afterAssistant.takeIf { it.isNotBlank() }?.take(280)
        }.getOrNull()
    }

    private fun queryOllama(
        model: String,
        utterance: String,
        sysPrompt: String,
        history: List<Pair<String, String>>,
    ): String? = runCatching {
        val esc = { s: String -> "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"" }
        val msgs = buildString {
            append("""{"role":"system","content":${esc(sysPrompt)}}""")
            for ((u, a) in history.takeLast(3)) {
                append(""",{"role":"user","content":${esc(u)}},{"role":"assistant","content":${esc(a)}}""")
            }
            append(""",{"role":"user","content":${esc(utterance)}}""")
        }
        val conn = (URL("http://127.0.0.1:11434/api/chat").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 1_200
            readTimeout = 8_000
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            val payload = """{"model":${esc(model)},"stream":false,"messages":[$msgs]}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            if (conn.responseCode !in 200..299) return@runCatching null
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            json.parseToJsonElement(raw).jsonObject["message"]?.jsonObject?.get("content")?.jsonPrimitive?.content
                ?.trim()?.takeIf { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    suspend fun downloadLocalLlm(tier: DesktopLocalLlmTier = DesktopLocalLlmTier.QWEN_0_5B) = withContext(Dispatchers.IO) {
        if (DesktopAssistantSettings.whisperStatus.value.llmDownloading) return@withContext
        val dir = llmDir()
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(llmDownloading = true, llmProgress = 0.02f, llmDetail = "Locating llama.cpp Windows runtime...")
        }
        try {
            if (!llamaCli().isFile) {
                val relConn = (URL("https://api.github.com/repos/ggml-org/llama.cpp/releases?per_page=3").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
                }
                val relJson = relConn.inputStream.bufferedReader().use { it.readText() }.also { relConn.disconnect() }
                val assetUrl = json.parseToJsonElement(relJson).jsonArray
                    .flatMap { it.jsonObject["assets"]?.jsonArray.orEmpty() }
                    .firstOrNull { a ->
                        val name = a.jsonObject["name"]?.jsonPrimitive?.content.orEmpty().lowercase()
                        name.endsWith("-bin-win-cpu-x64.zip")
                    }
                    ?.jsonObject?.get("browser_download_url")?.jsonPrimitive?.content
                    ?: error("No Windows CPU llama.cpp release asset found")

                val zipTmp = File(dir, "llama-win-x64.zip.part")
                downloadFile(assetUrl, zipTmp) { f ->
                    DesktopAssistantSettings.updateWhisperStatus {
                        it.copy(llmProgress = 0.02f + f * 0.16f, llmDetail = "Downloading llama.cpp runtime (${(f * 100).toInt()}%)...")
                    }
                }
                java.util.zip.ZipInputStream(zipTmp.inputStream().buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val leaf = File(entry.name).name
                        if (!entry.isDirectory && (leaf.equals("llama-cli.exe", true) || leaf.endsWith(".dll", true))) {
                            File(dir, leaf).outputStream().buffered().use { out -> zis.copyTo(out) }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                zipTmp.delete()
            }

            val dest = modelFile(tier)
            if (!dest.isFile || dest.length() < 150_000_000L) {
                val part = File(dir, "${tier.filename}.part")
                downloadFile(tier.downloadUrl, part) { f ->
                    DesktopAssistantSettings.updateWhisperStatus {
                        it.copy(llmProgress = 0.18f + f * 0.80f, llmDetail = "Downloading ${tier.label} (${(f * 100).toInt()}%)...")
                    }
                }
                if (dest.exists()) dest.delete()
                part.renameTo(dest)
            }
            refreshStatus()
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(llmDownloading = false, llmProgress = 1f, llmDetail = "${tier.label} ready offline ✓")
            }
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Local LLM download failed: ${t.message}")
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(llmDownloading = false, llmProgress = 0f, llmDetail = "Download failed: ${t.message}")
            }
            refreshStatus()
        }
    }

    fun deleteLocalLlm() {
        DesktopLocalLlmTier.entries.forEach { runCatching { modelFile(it).delete() } }
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(localLlmInstalled = false, llmDetail = "Removed offline Q&A model")
        }
        refreshStatus()
    }

    private fun downloadFile(urlStr: String, dest: File, onProg: (Float) -> Unit) {
        var cur = urlStr
        repeat(6) {
            val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                check(!loc.isNullOrBlank()) { "Redirect missing Location" }
                cur = URL(URL(cur), loc).toString()
                return@repeat
            }
            check(code in 200..299) { "HTTP $code" }
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var got = 0L
            conn.inputStream.buffered().use { inp ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(65_536)
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        got += n
                        onProg((got.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            return
        }
        error("Too many redirects")
    }
}
