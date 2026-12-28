package me.priyanshu.vetrowave.desktop.voice.assistant

import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * In-process neural Offline TTS for Windows Desktop powered by bundled `sherpa-onnx` [OfflineTts]:
 * 1) Supertonic 3 int8 (~139 MB · 31 languages incl. EN/HI/ES/PT/FR, Female F1–F4 & Male M1–M4)
 * 2) Kokoro-82M Multi-Lang v1.0 int8 (~126 MB · Apache-2.0, natural Female & Male neural speakers)
 * 3) Optional Piper VITS ONNX models under `%LOCALAPPDATA%/VetroWave/vio/tts/piper/<lang>/`
 */
object DesktopSherpaTtsEngine {
    data class SynthPcm(
        val pcm16: ByteArray,
        val sampleRate: Int,
        val backendLabel: String,
    )

    private const val SUPERTONIC3_REPO = "csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11"
    private const val KOKORO_V1_TAR_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-multi-lang-v1_0.tar.bz2"

    internal val supertonic3Files = listOf(
        "duration_predictor.int8.onnx" to 3_700_147L,
        "text_encoder.int8.onnx" to 36_416_150L,
        "vector_estimator.int8.onnx" to 78_400_833L,
        "vocoder.int8.onnx" to 25_991_073L,
        "tts.json" to 8_253L,
        "unicode_indexer.bin" to 262_144L,
        "voice.bin" to 517_168L,
    )

    private val supertonicSupportedLangs = setOf(
        "en", "ko", "ja", "ar", "bg", "cs", "da", "de", "el", "es", "et", "fi", "fr",
        "hi", "hr", "hu", "id", "it", "lt", "lv", "nl", "pl", "pt", "ro", "ru", "sk",
        "sl", "sv", "tr", "uk", "vi",
    )

    private val ttsLock = Any()
    @Volatile
    private var activeTts: OfflineTts? = null
    @Volatile
    private var activeSignature: String = ""

    fun ttsRootDir(): File = File(DesktopWhisperManager.vioDir(), "tts").apply { mkdirs() }
    fun supertonicDir(): File = File(ttsRootDir(), "supertonic3")
    fun kokoroDir(): File = File(ttsRootDir(), "kokoro")
    fun piperDir(langFamily: String): File = File(ttsRootDir(), "piper/${langFamily.lowercase().substringBefore('-')}")

    fun isSupertonicInstalled(): Boolean {
        val dir = supertonicDir()
        return File(dir, "duration_predictor.int8.onnx").let { it.isFile && it.length() > 1_000_000L } &&
            File(dir, "text_encoder.int8.onnx").let { it.isFile && it.length() > 15_000_000L } &&
            File(dir, "vector_estimator.int8.onnx").let { it.isFile && it.length() > 30_000_000L } &&
            File(dir, "vocoder.int8.onnx").let { it.isFile && it.length() > 10_000_000L } &&
            File(dir, "tts.json").let { it.isFile && it.length() > 500L } &&
            File(dir, "unicode_indexer.bin").let { it.isFile && it.length() > 10_000L } &&
            File(dir, "voice.bin").let { it.isFile && it.length() > 50_000L }
    }

    fun isKokoroInstalled(): Boolean {
        val dir = kokoroDir()
        val model = File(dir, "model.int8.onnx").takeIf { it.isFile && it.length() > 30_000_000L }
            ?: File(dir, "model.onnx").takeIf { it.isFile && it.length() > 30_000_000L }
            ?: return false
        return model.isFile &&
            File(dir, "voices.bin").let { it.isFile && it.length() > 50_000L } &&
            File(dir, "tokens.txt").let { it.isFile && it.length() > 100L }
    }

    fun isPiperInstalledFor(langFamily: String): Boolean {
        val dir = piperDir(langFamily)
        if (!dir.isDirectory) return false
        val hasOnnx = dir.listFiles()?.any { it.isFile && it.name.endsWith(".onnx") && it.length() > 5_000_000L } == true
        val hasTokens = File(dir, "tokens.txt").let { it.isFile && it.length() > 50L }
        return hasOnnx && hasTokens
    }

    fun refreshStatus() {
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(
                supertonicInstalled = isSupertonicInstalled(),
                kokoroInstalled = isKokoroInstalled(),
            )
        }
    }

    internal fun resolveSupertonicSpeakerId(gender: VoiceGender, preset: VioVoicePreset): Int =
        if (gender == VoiceGender.FEMALE) {
            when (preset) {
                VioVoicePreset.LUNA -> 0
                VioVoicePreset.VIRA -> 1
                VioVoicePreset.NOVA -> 2
                VioVoicePreset.ARIA -> 3
                VioVoicePreset.CUSTOM_API -> 0
            }
        } else {
            when (preset) {
                VioVoicePreset.LUNA -> 5
                VioVoicePreset.VIRA -> 6
                VioVoicePreset.NOVA -> 7
                VioVoicePreset.ARIA -> 8
                VioVoicePreset.CUSTOM_API -> 5
            }
        }

    private fun resolveKokoroSpeakerId(langFamily: String, gender: VoiceGender, preset: VioVoicePreset): Int? {
        val base = langFamily.lowercase().substringBefore('-')
        return when (base) {
            "en" -> if (gender == VoiceGender.MALE) {
                when (preset) {
                    VioVoicePreset.VIRA -> 16 // am_michael
                    VioVoicePreset.NOVA -> 17 // am_onyx
                    else -> 11                // am_adam
                }
            } else {
                when (preset) {
                    VioVoicePreset.VIRA -> 1  // af_aoede
                    VioVoicePreset.NOVA -> 2  // af_bella
                    VioVoicePreset.ARIA -> 9  // af_sarah
                    else -> 3                 // af_heart
                }
            }
            "hi" -> if (gender == VoiceGender.MALE) 11 else 3
            "es" -> if (gender == VoiceGender.MALE) 11 else 3
            "pt" -> if (gender == VoiceGender.MALE) 11 else 3
            "fr" -> if (gender == VoiceGender.MALE) null else 3
            else -> if (gender == VoiceGender.MALE) 11 else 3
        }
    }

    fun synthesize(
        text: String,
        langFamily: String,
        gender: VoiceGender,
        preset: VioVoicePreset,
        speed: Float,
    ): SynthPcm? {
        if (text.isBlank()) return null
        val normalizedLang = langFamily.lowercase().substringBefore('-')
        if (normalizedLang in supertonicSupportedLangs && isSupertonicInstalled()) {
            val sid = resolveSupertonicSpeakerId(gender, preset)
            val supPcm = runSupertonic(text, normalizedLang, sid, speed)
            if (supPcm != null) {
                DesktopAssistantSettings.log("TTS [sherpa-onnx] backend=Supertonic-3 sid=$sid lang=$normalizedLang gender=$gender preset=$preset")
                return supPcm
            }
        }
        if (isKokoroInstalled()) {
            val sid = resolveKokoroSpeakerId(normalizedLang, gender, preset)
            if (sid != null) {
                val kokoroPcm = runKokoro(text, normalizedLang, sid, speed)
                if (kokoroPcm != null) {
                    DesktopAssistantSettings.log("TTS [sherpa-onnx] backend=Kokoro-82M sid=$sid lang=$normalizedLang gender=$gender preset=$preset")
                    return kokoroPcm
                }
            }
        }
        if (isPiperInstalledFor(normalizedLang)) {
            val piperPcm = runPiperVits(text, normalizedLang, gender, speed)
            if (piperPcm != null) return piperPcm
        }
        return null
    }

    private fun runSupertonic(text: String, lang: String, sid: Int, speed: Float): SynthPcm? = synchronized(ttsLock) {
        val dir = supertonicDir()
        val sig = "supertonic3:${dir.absolutePath}"
        val tts = ensureEngine(sig) {
            OfflineTts(
                OfflineTtsConfig.builder()
                    .setModel(
                        OfflineTtsModelConfig.builder()
                            .setSupertonic(
                                OfflineTtsSupertonicModelConfig.builder()
                                    .setDurationPredictor(File(dir, "duration_predictor.int8.onnx").absolutePath)
                                    .setTextEncoder(File(dir, "text_encoder.int8.onnx").absolutePath)
                                    .setVectorEstimator(File(dir, "vector_estimator.int8.onnx").absolutePath)
                                    .setVocoder(File(dir, "vocoder.int8.onnx").absolutePath)
                                    .setTtsJson(File(dir, "tts.json").absolutePath)
                                    .setUnicodeIndexer(File(dir, "unicode_indexer.bin").absolutePath)
                                    .setVoiceStyle(File(dir, "voice.bin").absolutePath)
                                    .build(),
                            )
                            .setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
                            .setDebug(false)
                            .setProvider("cpu")
                            .build(),
                    )
                    .setMaxNumSentences(1)
                    .build(),
            )
        } ?: return@synchronized null

        val safeSid = sid.coerceIn(0, (tts.numSpeakers - 1).coerceAtLeast(0))
        val genCfg = GenerationConfig().apply {
            silenceScale = 0.2f
            this.speed = speed.coerceIn(0.75f, 1.45f)
            this.sid = safeSid
            numSteps = 5
            extra = mapOf("lang" to lang)
        }
        val audio = runCatching { tts.generateWithConfig(text, genCfg) }.getOrNull() ?: return@synchronized null
        val samples = audio.samples
        if (samples.isEmpty() || audio.sampleRate <= 0) return@synchronized null
        SynthPcm(floatToPcm16(samples), audio.sampleRate, "Supertonic-3 int8 (sid=$safeSid, lang=$lang)")
    }

    private fun runKokoro(text: String, lang: String, sid: Int, speed: Float): SynthPcm? = synchronized(ttsLock) {
        val dir = kokoroDir()
        val modelFile = File(dir, "model.int8.onnx").takeIf { it.isFile } ?: File(dir, "model.onnx")
        val voicesFile = File(dir, "voices.bin")
        val tokensFile = File(dir, "tokens.txt")
        val espeakData = File(dir, "espeak-ng-data").takeIf { it.isDirectory }?.absolutePath.orEmpty()
        val lexiconFiles = dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("lexicon") && it.name.endsWith(".txt") }
            ?.joinToString(",") { it.absolutePath }
            .orEmpty()
        val sig = "kokoro:${dir.absolutePath}:$lang"
        val tts = ensureEngine(sig) {
            OfflineTts(
                OfflineTtsConfig.builder()
                    .setModel(
                        OfflineTtsModelConfig.builder()
                            .setKokoro(
                                OfflineTtsKokoroModelConfig.builder()
                                    .setModel(modelFile.absolutePath)
                                    .setVoices(voicesFile.absolutePath)
                                    .setTokens(tokensFile.absolutePath)
                                    .setDataDir(espeakData)
                                    .setLexicon(lexiconFiles)
                                    .setLang(lang)
                                    .setLengthScale(1.0f)
                                    .build(),
                            )
                            .setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
                            .setDebug(false)
                            .setProvider("cpu")
                            .build(),
                    )
                    .setMaxNumSentences(1)
                    .build(),
            )
        } ?: return@synchronized null

        val safeSid = sid.coerceIn(0, (tts.numSpeakers - 1).coerceAtLeast(0))
        val audio = runCatching { tts.generate(text, safeSid, speed.coerceIn(0.75f, 1.45f)) }.getOrNull() ?: return@synchronized null
        val samples = audio.samples
        if (samples.isEmpty() || audio.sampleRate <= 0) return@synchronized null
        SynthPcm(floatToPcm16(samples), audio.sampleRate, "Kokoro-82M (Apache-2.0)")
    }

    private fun runPiperVits(text: String, lang: String, gender: VoiceGender, speed: Float): SynthPcm? = synchronized(ttsLock) {
        val dir = piperDir(lang)
        val candidates = dir.listFiles()?.filter { it.isFile && it.name.endsWith(".onnx") }.orEmpty()
        val picked = when (gender) {
            VoiceGender.FEMALE -> candidates.firstOrNull { !it.name.contains("male", ignoreCase = true) || it.name.contains("female", ignoreCase = true) }
            VoiceGender.MALE -> candidates.firstOrNull { it.name.contains("male", ignoreCase = true) && !it.name.contains("female", ignoreCase = true) }
        } ?: candidates.firstOrNull() ?: return@synchronized null

        val tokensFile = File(dir, "tokens.txt")
        val espeakData = File(dir, "espeak-ng-data").takeIf { it.isDirectory }?.absolutePath.orEmpty()
        val sig = "piper:${picked.absolutePath}"
        val tts = ensureEngine(sig) {
            OfflineTts(
                OfflineTtsConfig.builder()
                    .setModel(
                        OfflineTtsModelConfig.builder()
                            .setVits(
                                OfflineTtsVitsModelConfig.builder()
                                    .setModel(picked.absolutePath)
                                    .setTokens(tokensFile.absolutePath)
                                    .setDataDir(espeakData)
                                    .setNoiseScale(0.667f)
                                    .setNoiseScaleW(0.8f)
                                    .setLengthScale(1.0f)
                                    .build(),
                            )
                            .setNumThreads(2)
                            .setDebug(false)
                            .setProvider("cpu")
                            .build(),
                    )
                    .setMaxNumSentences(1)
                    .build(),
            )
        } ?: return@synchronized null

        val audio = runCatching { tts.generate(text, 0, speed.coerceIn(0.75f, 1.45f)) }.getOrNull() ?: return@synchronized null
        val samples = audio.samples
        if (samples.isEmpty() || audio.sampleRate <= 0) return@synchronized null
        SynthPcm(floatToPcm16(samples), audio.sampleRate, "Piper VITS (${picked.nameWithoutExtension})")
    }

    suspend fun downloadSupertonic3() = withContext(Dispatchers.IO) {
        if (DesktopAssistantSettings.whisperStatus.value.ttsDownloading) return@withContext
        release()
        val dir = supertonicDir().apply { mkdirs() }
        val totalBytes = supertonic3Files.sumOf { it.second }.coerceAtLeast(1L)
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(ttsDownloading = true, ttsProgress = 0.01f, ttsDetail = "Downloading Supertonic 3 int8 (~139 MB)...")
        }
        try {
            var completedBytes = 0L
            for ((fileName, expectedBytes) in supertonic3Files) {
                val dest = File(dir, fileName)
                if (dest.isFile && dest.length() == expectedBytes) {
                    completedBytes += expectedBytes
                    DesktopAssistantSettings.updateWhisperStatus {
                        it.copy(
                            ttsProgress = (completedBytes.toFloat() / totalBytes).coerceIn(0f, 1f),
                            ttsDetail = "Supertonic 3: ${(completedBytes / 1048576L)} MB / ${(totalBytes / 1048576L)} MB",
                        )
                    }
                    continue
                }
                val url = "https://huggingface.co/$SUPERTONIC3_REPO/resolve/main/$fileName"
                downloadWithResume(url, dest) { frac ->
                    val cur = completedBytes + (expectedBytes * frac).toLong()
                    DesktopAssistantSettings.updateWhisperStatus {
                        it.copy(
                            ttsDownloading = true,
                            ttsProgress = (cur.toFloat() / totalBytes).coerceIn(0f, 1f),
                            ttsDetail = "Downloading $fileName (${(cur / 1048576L)} MB / ${(totalBytes / 1048576L)} MB)...",
                        )
                    }
                }
                completedBytes += expectedBytes
            }
            refreshStatus()
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(ttsDownloading = false, ttsProgress = 1f, ttsDetail = "Supertonic 3 int8 ready offline ✓")
            }
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Supertonic 3 download failed: ${t.message}")
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(ttsDownloading = false, ttsProgress = 0f, ttsDetail = "Supertonic download failed: ${t.message}")
            }
            refreshStatus()
        }
    }

    suspend fun downloadKokoroV1() = withContext(Dispatchers.IO) {
        if (DesktopAssistantSettings.whisperStatus.value.ttsDownloading) return@withContext
        release()
        val dir = kokoroDir().apply { mkdirs() }
        val tmpArchive = File(ttsRootDir(), "kokoro-int8-multi-lang-v1_0.tar.bz2.part")
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(ttsDownloading = true, ttsProgress = 0.02f, ttsDetail = "Downloading Kokoro-82M int8 (~126 MB)...")
        }
        try {
            downloadWithResume(KOKORO_V1_TAR_URL, tmpArchive) { frac ->
                DesktopAssistantSettings.updateWhisperStatus {
                    it.copy(
                        ttsDownloading = true,
                        ttsProgress = (frac * 0.88f).coerceIn(0.02f, 0.88f),
                        ttsDetail = "Downloading Kokoro-82M int8 (${(frac * 100).toInt()}%)...",
                    )
                }
            }
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(ttsDownloading = true, ttsProgress = 0.90f, ttsDetail = "Extracting Kokoro-82M voice tables...")
            }
            val proc = ProcessBuilder(
                "tar", "-xjf", tmpArchive.absolutePath, "-C", dir.absolutePath, "--strip-components=1",
            ).redirectErrorStream(true).start()
            proc.waitFor(90, TimeUnit.SECONDS)
            if (proc.isAlive) proc.destroyForcibly()
            tmpArchive.delete()
            check(isKokoroInstalled()) { "Kokoro-82M archive incomplete after extraction" }
            refreshStatus()
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(ttsDownloading = false, ttsProgress = 1f, ttsDetail = "Kokoro-82M (Apache-2.0) ready offline ✓")
            }
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Kokoro download failed: ${t.message}")
            DesktopAssistantSettings.updateWhisperStatus {
                it.copy(ttsDownloading = false, ttsProgress = 0f, ttsDetail = "Kokoro download failed: ${t.message}")
            }
            refreshStatus()
        }
    }

    fun deleteNeuralPacks() {
        release()
        runCatching { supertonicDir().deleteRecursively() }
        runCatching { kokoroDir().deleteRecursively() }
        DesktopAssistantSettings.updateWhisperStatus {
            it.copy(ttsDownloading = false, ttsProgress = 0f, ttsDetail = "Removed offline neural voice packs")
        }
        refreshStatus()
    }

    private fun ensureEngine(signature: String, factory: () -> OfflineTts): OfflineTts? {
        if (activeTts != null && activeSignature == signature) return activeTts
        runCatching { activeTts?.release() }
        activeTts = null
        activeSignature = ""
        val created = runCatching(factory).getOrNull() ?: return null
        activeTts = created
        activeSignature = signature
        return created
    }

    private fun floatToPcm16(samples: FloatArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val v = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt()
            out[i * 2] = (v and 0xFF).toByte()
            out[i * 2 + 1] = ((v ushr 8) and 0xFF).toByte()
        }
        return out
    }

    private fun downloadWithResume(urlStr: String, dest: File, onProgress: (Float) -> Unit) {
        val part = File(dest.parentFile, "${dest.name}.part")
        var existingBytes = if (part.isFile && !dest.name.endsWith(".part")) part.length().coerceAtLeast(0L) else 0L
        var cur = urlStr
        var conn: HttpURLConnection? = null
        try {
            var code = 0
            repeat(6) {
                val c = (URL(cur).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
                    if (existingBytes > 0L) setRequestProperty("Range", "bytes=$existingBytes-")
                }
                code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location")
                    c.disconnect()
                    check(!loc.isNullOrBlank()) { "Redirect missing Location" }
                    cur = URL(URL(cur), loc).toString()
                } else {
                    conn = c
                    return@repeat
                }
            }
            val activeConn = conn ?: error("Too many redirects")
            check(code in 200..299) { "HTTP $code" }
            val append = (code == 206 && existingBytes > 0L)
            if (!append) existingBytes = 0L
            val chunkLen = activeConn.contentLengthLong
            val totalExpected = if (chunkLen > 0L) existingBytes + chunkLen else -1L
            var downloaded = existingBytes
            activeConn.inputStream.use { inp ->
                FileOutputStream(part, append).use { out ->
                    val buf = ByteArray(65_536)
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        downloaded += n
                        if (totalExpected > 0L) onProgress((downloaded.toFloat() / totalExpected.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            if (dest.exists()) dest.delete()
            check(part.renameTo(dest)) { "Could not save ${dest.name}" }
        } finally {
            conn?.disconnect()
        }
    }

    fun release() {
        synchronized(ttsLock) {
            runCatching { activeTts?.release() }
            activeTts = null
            activeSignature = ""
        }
    }
}
