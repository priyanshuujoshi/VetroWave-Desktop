package me.priyanshu.vetrowave.desktop.voice.assistant

import com.sun.jna.Native
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipInputStream
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent

private interface WinMmMci : StdCallLibrary {
    fun mciSendStringW(command: CharArray, returnString: CharArray?, returnLength: Int, callback: Long): Int
    companion object {
        val INSTANCE: WinMmMci? by lazy {
            runCatching { Native.load("winmm", WinMmMci::class.java) }.getOrNull()
        }
    }
}

/**
 * Windows Desktop TTS engine supporting:
 * - Instant warm bundled Siri wake acks (`vio_ack_female.wav`, `vio_ack_female_alt.wav`, `vio_ack_male.wav`)
 * - Free Natural Cloud Neural TTS across hi, ur, es, pt, fr, ar, ru, en (zero API key!)
 * - Auto-downloaded Windows Piper ONNX engine & 187+ voice catalog
 * - Custom API Voices (OpenAI TTS, Gemini Voice, ElevenLabs, Fish Audio)
 * - Windows native SAPI5 SpeechSynthesizer offline fallback
 */
class DesktopTtsEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private val femaleAckToggle = AtomicBoolean(false)
    private val piperDir = File(DesktopSettings.homeDir, "piper")
    private val piperBinDir = File(piperDir, "bin")
    private val piperVoicesDir = File(piperDir, "voices")

    @Volatile
    private var activeProcess: Process? = null
    @Volatile
    private var activeMciAlias: String? = null

    fun installedPiperIds(): Set<String> {
        val files = piperVoicesDir.listFiles().orEmpty()
        return files.filter { it.isFile && it.name.endsWith(".onnx") && it.length() > 5_000_000L }
            .mapTo(LinkedHashSet()) { it.name.removeSuffix(".onnx") }
    }

    fun findInstalledPiperForLanguage(langFamily: String, preferredGender: VoiceGender? = null): String? {
        val lowFam = langFamily.lowercase()
        val ids = installedPiperIds().toList()
        if (preferredGender != null) {
            val wantFemale = preferredGender == VoiceGender.FEMALE
            ids.firstOrNull { id ->
                id.startsWith("${lowFam}_", ignoreCase = true) && DesktopPiperCatalog.isVoiceFemale(id) == wantFemale
            }?.let { return it }
            if (lowFam == "en") return null
        }
        return ids.firstOrNull { it.startsWith("${lowFam}_", ignoreCase = true) }
    }

    fun deletePiperVoice(id: String) {
        runCatching { File(piperVoicesDir, "$id.onnx").delete() }
        runCatching { File(piperVoicesDir, "$id.onnx.json").delete() }
        DesktopAssistantSettings.refreshPiperStatus(installedPiperIds())
    }

    suspend fun downloadPiperVoice(voice: PiperCatalogVoice) = withContext(Dispatchers.IO) {
        piperVoicesDir.mkdirs()
        DesktopAssistantSettings.setPiperDownloading(true, 0.05f, "Downloading ${voice.displayName}...")
        try {
            downloadFile(voice.jsonUrl, File(piperVoicesDir, "${voice.id}.onnx.json")) {}
            downloadFile(voice.onnxUrl, File(piperVoicesDir, "${voice.id}.onnx")) { frac ->
                DesktopAssistantSettings.setPiperDownloading(true, (0.10f + frac * 0.85f).coerceIn(0.1f, 0.96f), "Downloading ${voice.displayName}...")
            }
            ensureWindowsPiperExe()
            DesktopAssistantSettings.refreshPiperStatus(installedPiperIds())
            DesktopAssistantSettings.setPiperDownloading(false, 1f, null)
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Desktop Piper download failed: ${t.message}")
            DesktopAssistantSettings.setPiperDownloading(false, 0f, t.message)
        }
    }

    private fun resolvePiperExe(): File? {
        val custom = DesktopAssistantSettings.localWhisperBinaryPath.value // unused for piper; check piperPath
        val explicit = File(DesktopAssistantSettings.piperPath.value)
        if (explicit.isFile) return explicit
        val localExe = File(piperBinDir, "piper/piper.exe")
        if (localExe.isFile) return localExe
        val directExe = File(piperBinDir, "piper.exe")
        if (directExe.isFile) return directExe
        return null
    }

    private fun ensureWindowsPiperExe(): File? {
        resolvePiperExe()?.let { return it }
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return null
        piperBinDir.mkdirs()
        val zipTmp = File(piperBinDir, "piper_win.zip")
        return runCatching {
            val url = "https://github.com/rhasspy/piper/releases/download/2023.11.14-2/piper_windows_amd64.zip"
            DesktopAssistantSettings.setPiperDownloading(true, 0.96f, "Installing Windows Piper engine...")
            downloadFile(url, zipTmp) {}
            ZipInputStream(BufferedInputStream(zipTmp.inputStream())).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val out = File(piperBinDir, entry.name)
                    if (entry.isDirectory) out.mkdirs() else {
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { fos -> zis.copyTo(fos) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            zipTmp.delete()
            resolvePiperExe()
        }.getOrNull()
    }

    private fun detectScriptFamily(text: String): String? = when {
        Regex("[\\u0900-\\u097F]").containsMatchIn(text) -> "hi"
        Regex("[پچژگٹڈڑںھہئے]").containsMatchIn(text) -> "ur"
        Regex("[\\u0600-\\u06FF]").containsMatchIn(text) -> "ar"
        Regex("[\\u0400-\\u04FF]").containsMatchIn(text) -> "ru"
        else -> null
    }

    private fun detectTextLanguageFamily(text: String): String {
        detectScriptFamily(text)?.let { return it }
        val low = text.lowercase()
        return when {
            Regex("[¡¿ñ]|\\b(hola|estoy|estás|gracias|canción|reproduciendo|puedo|buenos|buenas|música|también)\\b").containsMatchIn(low) -> "es"
            Regex("[ãõç]|\\b(olá|obrigado|tocando|tudo|ótimo|você|música|como)\\b").containsMatchIn(low) -> "pt"
            Regex("\\b(bonjour|salut|merci|lecture|très|comment|vous|suis|musique|écouter|chanson)\\b").containsMatchIn(low) -> "fr"
            else -> "en"
        }
    }

    suspend fun playWakeAck(gender: VoiceGender) = withContext(Dispatchers.IO) {
        val resource = if (gender == VoiceGender.FEMALE) {
            if (femaleAckToggle.getAndSet(!femaleAckToggle.get())) "/audio/vio_ack_female_alt.wav" else "/audio/vio_ack_female.wav"
        } else "/audio/vio_ack_male.wav"
        runCatching {
            val stream = DesktopTtsEngine::class.java.getResourceAsStream(resource) ?: return@runCatching
            AudioSystem.getAudioInputStream(BufferedInputStream(stream)).use { ais ->
                playAudioStreamBlocking(ais)
            }
        }
    }

    suspend fun speak(
        text: String,
        gender: VoiceGender,
        provider: AssistantTtsProvider = DesktopAssistantSettings.ttsProvider.value,
        languageHint: String? = null,
    ) {
        if (text.isBlank()) return
        val rawHint = languageHint?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "auto" }
        val textLang = detectScriptFamily(text) ?: rawHint ?: detectTextLanguageFamily(text)
        val scriptFamily = if (textLang != "en") textLang else null

        val genderEn = DesktopAssistantSettings.piperVoiceForLanguage("en", gender)
            ?.takeIf { it in installedPiperIds() }
            ?: findInstalledPiperForLanguage("en", gender)
        val genderTarget = DesktopAssistantSettings.piperVoiceForLanguage(textLang, gender)
            ?.takeIf { it in installedPiperIds() }
            ?: findInstalledPiperForLanguage(textLang, gender)

        when (provider) {
            AssistantTtsProvider.FREE_NEURAL -> {
                val chosen = DesktopAssistantSettings.freeCloudVoice.value.ifBlank { VioVoiceCatalog.defaultFreeCloudForGender(gender) }
                if (speakViaFreeNeuralCloud(text, gender, scriptFamily ?: chosen)) return
                if (genderTarget != null && speakViaPiper(text, genderTarget)) return
                if (textLang == "en" && genderEn != null && speakViaPiper(text, genderEn)) return
                speakWindowsSapi(text, gender)
            }
            AssistantTtsProvider.PIPER_LOCAL -> {
                if (textLang != "en") {
                    if (genderTarget != null && speakViaPiper(text, genderTarget)) return
                    if (speakViaFreeNeuralCloud(text, gender, textLang)) return
                    speakWindowsSapi(text, gender)
                    return
                }
                if (genderEn != null && speakViaPiper(text, genderEn)) return
                val chosen = VioVoiceCatalog.defaultFreeCloudForGender(gender)
                if (speakViaFreeNeuralCloud(text, gender, chosen)) return
                speakWindowsSapi(text, gender)
            }
            AssistantTtsProvider.BYOK_VOICE -> {
                val svc = DesktopAssistantSettings.byokTtsService.value
                val ok = when (svc) {
                    ByokTtsService.OPENAI -> DesktopAssistantSettings.openAiKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                        speakViaOpenAi(text, DesktopAssistantSettings.openAiVoice.value.ifBlank { VioVoiceCatalog.defaultOpenAiForGender(gender) }, it)
                    } == true
                    ByokTtsService.GEMINI -> DesktopAssistantSettings.geminiKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                        speakViaGeminiVoice(text, DesktopAssistantSettings.geminiVoice.value.ifBlank { VioVoiceCatalog.defaultGeminiForGender(gender) }, it)
                    } == true
                    ByokTtsService.ELEVENLABS -> DesktopAssistantSettings.ttsKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                        speakViaElevenLabs(text, gender, it)
                    } == true
                    ByokTtsService.FISH_AUDIO -> DesktopAssistantSettings.ttsKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                        speakViaFishAudio(text, it)
                    } == true
                }
                if (!ok && !speakViaFreeNeuralCloud(text, gender, scriptFamily ?: VioVoiceCatalog.defaultFreeCloudForGender(gender))) {
                    speakWindowsSapi(text, gender)
                }
            }
            AssistantTtsProvider.SYSTEM -> speakWindowsSapi(text, gender)
        }
    }

    suspend fun previewCatalogVoice(voice: PiperCatalogVoice) {
        if (voice.id in installedPiperIds()) {
            speakViaPiper("Hello from VetroWave. This is ${voice.displayName.substringBefore(" (")}.", voice.id)
        } else {
            speakViaFreeNeuralCloud("Hello from VetroWave. Previewing ${voice.languageLabel}.", if (voice.isFemaleHint) VoiceGender.FEMALE else VoiceGender.MALE, voice.languageFamily)
        }
    }

    fun stop() {
        runCatching { activeProcess?.destroyForcibly() }
        activeProcess = null
        activeMciAlias?.let { alias ->
            WinMmMci.INSTANCE?.let { mci ->
                runCatching { mci.mciSendStringW("close $alias\u0000".toCharArray(), null, 0, 0L) }
            }
        }
        activeMciAlias = null
    }

    private suspend fun speakViaPiper(text: String, voiceId: String): Boolean = withContext(Dispatchers.IO) {
        val exe = resolvePiperExe() ?: return@withContext false
        val onnx = File(piperVoicesDir, "$voiceId.onnx")
        if (!onnx.isFile) return@withContext false
        val outWav = File.createTempFile("vw_piper_", ".wav")
        try {
            val paceScale = (1.0f / DesktopAssistantSettings.voicePace.value.coerceIn(0.75f, 1.35f))
            val proc = ProcessBuilder(
                exe.absolutePath,
                "--model", onnx.absolutePath,
                "--length_scale", String.format(java.util.Locale.US, "%.2f", paceScale),
                "--output_file", outWav.absolutePath,
            ).redirectErrorStream(true).start()
            activeProcess = proc
            proc.outputStream.bufferedWriter().use { w -> w.write(text) }
            proc.waitFor()
            activeProcess = null
            if (!outWav.isFile || outWav.length() < 100L) return@withContext false
            AudioSystem.getAudioInputStream(BufferedInputStream(outWav.inputStream())).use { ais ->
                playAudioStreamBlocking(ais)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            outWav.delete()
        }
    }

    private suspend fun speakViaFreeNeuralCloud(text: String, gender: VoiceGender, voiceId: String): Boolean = withContext(Dispatchers.IO) {
        val detected = detectScriptFamily(text)
        val tl = when {
            detected != null -> detected
            VioVoiceCatalog.freeCloudVoices.any { it.id.equals(voiceId, ignoreCase = true) } -> voiceId
            voiceId.lowercase() in setOf("hi", "ur", "ar", "ru", "es", "fr", "pt") -> voiceId.lowercase()
            else -> VioVoiceCatalog.defaultFreeCloudForGender(gender)
        }
        val chunks = text.trim().split(Regex("(?<=[.!?।])\\s+")).flatMap { it.chunked(185) }.filter { it.isNotBlank() }.take(3)
        if (chunks.isEmpty()) return@withContext false

        var spokeAny = false
        for (chunk in chunks) {
            val encoded = URLEncoder.encode(chunk, "UTF-8")
            val tmp = File.createTempFile("vw_cloud_tts_", ".mp3")
            val conn = (URL("https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=$tl&q=$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 2_500
                readTimeout = 4_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
            }
            val ok = runCatching {
                if (conn.responseCode !in 200..299) return@runCatching false
                conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
                if (!tmp.isFile || tmp.length() < 400L) return@runCatching false
                playMp3ViaWinMm(tmp)
            }.getOrDefault(false).also {
                conn.disconnect()
                tmp.delete()
            }
            if (!ok) return@withContext spokeAny
            spokeAny = true
        }
        spokeAny
    }

    private suspend fun speakViaOpenAi(text: String, voiceName: String, key: String): Boolean = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("vw_oai_tts_", ".mp3")
        val conn = (URL("https://api.openai.com/v1/audio/speech").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $key"); setRequestProperty("Content-Type", "application/json")
        }
        runCatching {
            val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
            val payload = """{"model":"gpt-4o-mini-tts","input":"$escaped","voice":"$voiceName","response_format":"mp3"}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            if (conn.responseCode !in 200..299) return@runCatching false
            conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
            playMp3ViaWinMm(tmp)
        }.getOrDefault(false).also { conn.disconnect(); tmp.delete() }
    }

    private suspend fun speakViaElevenLabs(text: String, gender: VoiceGender, key: String): Boolean = withContext(Dispatchers.IO) {
        val voiceId = if (gender == VoiceGender.FEMALE) "21m00Tcm4TlvDq8ikWAM" else "TxGEqnHWrfWFTfGW9XjX"
        val tmp = File.createTempFile("vw_11_tts_", ".mp3")
        val conn = (URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 15_000
            setRequestProperty("xi-api-key", key); setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "audio/mpeg")
        }
        runCatching {
            val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
            conn.outputStream.use { it.write("""{"text":"$escaped","model_id":"eleven_turbo_v2_5"}""".toByteArray()) }
            if (conn.responseCode !in 200..299) return@runCatching false
            conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
            playMp3ViaWinMm(tmp)
        }.getOrDefault(false).also { conn.disconnect(); tmp.delete() }
    }

    private suspend fun speakViaFishAudio(text: String, key: String): Boolean = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("vw_fish_tts_", ".mp3")
        val conn = (URL("https://api.fish.audio/v1/tts").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 15_000
            setRequestProperty("Authorization", "Bearer $key"); setRequestProperty("Content-Type", "application/json")
        }
        runCatching {
            val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
            conn.outputStream.use { it.write("""{"text":"$escaped","format":"mp3"}""".toByteArray()) }
            if (conn.responseCode !in 200..299) return@runCatching false
            conn.inputStream.use { inp -> tmp.outputStream().use { out -> inp.copyTo(out) } }
            playMp3ViaWinMm(tmp)
        }.getOrDefault(false).also { conn.disconnect(); tmp.delete() }
    }

    private suspend fun speakViaGeminiVoice(text: String, voiceName: String, key: String): Boolean = withContext(Dispatchers.IO) {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-preview-tts:generateContent?key=$key"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 8_000; readTimeout = 18_000
            setRequestProperty("Content-Type", "application/json")
        }
        return@withContext runCatching {
            val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"")
            val payload = """{"contents":[{"parts":[{"text":"$escaped"}]}],"generationConfig":{"responseModalities":["AUDIO"],"speechConfig":{"voiceConfig":{"prebuiltVoiceConfig":{"voiceName":"$voiceName"}}}}}"""
            conn.outputStream.use { it.write(payload.toByteArray()) }
            if (conn.responseCode !in 200..299) return@runCatching false
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val b64 = json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("inlineData")?.jsonObject?.get("data")?.jsonPrimitive?.content.orEmpty()
            if (b64.isBlank()) return@runCatching false
            val pcm = Base64.getDecoder().decode(b64)
            val wav = wrapPcmAsWav(pcm, 24_000)
            AudioSystem.getAudioInputStream(BufferedInputStream(wav.inputStream())).use { ais ->
                playAudioStreamBlocking(ais)
            }
            true
        }.getOrDefault(false).also { conn.disconnect() }
    }

    private suspend fun speakWindowsSapi(text: String, gender: VoiceGender) = withContext(Dispatchers.IO) {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@withContext
        val escaped = text.replace("'", "''").replace("\n", " ")
        val genderStr = if (gender == VoiceGender.FEMALE) "Female" else "Male"
        val rate = ((DesktopAssistantSettings.voicePace.value - 1.0f) * 4f).toInt().coerceIn(-3, 4)
        val ps = """
            Add-Type -AssemblyName System.Speech
            ${'$'}s = New-Object System.Speech.Synthesis.SpeechSynthesizer
            ${'$'}s.Rate = $rate
            try { ${'$'}s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::$genderStr) } catch {}
            ${'$'}s.Speak('$escaped')
            ${'$'}s.Dispose()
        """.trimIndent()
        runCatching {
            val proc = ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps)
                .redirectErrorStream(true).start()
            activeProcess = proc
            proc.waitFor()
            activeProcess = null
        }
    }

    private suspend fun playMp3ViaWinMm(mp3: File): Boolean = withContext(Dispatchers.IO) {
        val mci = WinMmMci.INSTANCE ?: return@withContext false
        val alias = "vw_${System.nanoTime()}"
        activeMciAlias = alias
        fun send(cmd: String): Pair<Int, String> {
            val buf = CharArray(256)
            val rc = mci.mciSendStringW((cmd + "\u0000").toCharArray(), buf, buf.size, 0L)
            return rc to String(buf).trim('\u0000', ' ')
        }
        try {
            val (openRc, _) = send("open \"${mp3.absolutePath}\" type mpegvideo alias $alias")
            if (openRc != 0) return@withContext false
            val (playRc, _) = send("play $alias wait")
            playRc == 0
        } catch (_: Throwable) {
            false
        } finally {
            send("close $alias")
            if (activeMciAlias == alias) activeMciAlias = null
        }
    }

    private suspend fun playAudioStreamBlocking(ais: AudioInputStream) {
        val baseFormat = ais.format
        val decoded = if (baseFormat.encoding != AudioFormat.Encoding.PCM_SIGNED) {
            val pcm = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, baseFormat.sampleRate, 16, baseFormat.channels, baseFormat.channels * 2, baseFormat.sampleRate, false)
            AudioSystem.getAudioInputStream(pcm, ais)
        } else ais
        val clip: Clip = AudioSystem.getClip()
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        clip.addLineListener { ev ->
            if (ev.type == LineEvent.Type.STOP || ev.type == LineEvent.Type.CLOSE) {
                if (!done.isCompleted) done.complete(Unit)
            }
        }
        clip.open(decoded)
        clip.start()
        while (!done.isCompleted && clip.isOpen) {
            delay(35)
        }
        runCatching { clip.close() }
    }

    private fun wrapPcmAsWav(pcm: ByteArray, sampleRate: Int): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII)); putInt(36 + pcm.size)
            put("WAVE".toByteArray(Charsets.US_ASCII)); put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16); putShort(1); putShort(1); putInt(sampleRate); putInt(sampleRate * 2); putShort(2); putShort(16)
            put("data".toByteArray(Charsets.US_ASCII)); putInt(pcm.size)
        }.array()
        return header + pcm
    }

    private fun downloadFile(urlStr: String, target: File, onProgress: (Float) -> Unit) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 30_000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.7")
        }
        try {
            if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
            val total = conn.contentLengthLong.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { inp ->
                target.outputStream().use { out ->
                    val buf = ByteArray(16_384)
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        downloaded += n
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
