package me.priyanshu.vetrowave.desktop.voice.assistant

import com.sun.jna.Native
import com.sun.jna.win32.StdCallLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
 * Windows Desktop TTS engine supporting 5 curated female voice presets (`LUNA`, `VIRA`, `NOVA`,
 * `ARIA` via Edge-TTS Neural WebSocket with automatic offline female SAPI fallback, and
 * `CUSTOM_API` via OpenAI / Gemini / ElevenLabs / Fish Audio) + automatic per-utterance language
 * switching across Hindi, Urdu, Spanish, Arabic, French, Portuguese, German, Russian, Japanese, Korean & English.
 */
class DesktopTtsEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private val femaleAckToggle = AtomicBoolean(false)
    private val wsHttpClient: HttpClient by lazy {
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build()
    }

    @Volatile
    private var activeProcess: Process? = null
    @Volatile
    private var activeMciAlias: String? = null
    @Volatile
    private var activeClip: Clip? = null
    @Volatile
    private var freeCloudBackoffUntilMs: Long = 0L

    private val ttsCacheDir: File by lazy {
        File(System.getProperty("user.home"), ".vetrowave/vio/tts_cache").apply { mkdirs() }
    }
    private val memWavCache = java.util.concurrent.ConcurrentHashMap<String, ByteArray>()

    @Volatile
    var isSpeakingNow: Boolean = false
        private set

    internal fun cacheKeyFor(
        text: String,
        preset: VioVoicePreset,
        langFamily: String,
        gender: VoiceGender = VoiceGender.FEMALE,
    ): String {
        val norm = text.trim().lowercase().replace(Regex("\\s+"), " ")
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("${preset.id}|${gender.name}|$langFamily|$norm".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(24)
        return "v2_${preset.id}_${gender.name.lowercase()}_${langFamily}_$digest"
    }

    suspend fun warmCommonPhrases(
        preset: VioVoicePreset = DesktopAssistantSettings.voicePreset.value,
        langFamily: String = "en",
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ) = withContext(Dispatchers.IO) {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@withContext
        val phrases = listOf(
            "Yes?",
            "Haan?",
            "Resumed",
            "Resumed playback",
            "Paused",
            "Skipped track",
            "Previous track",
            "Opened lyrics",
            "Seeked",
            "Playing",
            "Which song would you like to play?",
        )
        val pace = (preset.rate * DesktopAssistantSettings.voicePace.value).coerceIn(0.75f, 1.45f)
        val useSherpa = DesktopSherpaTtsEngine.isSupertonicInstalled() || DesktopSherpaTtsEngine.isKokoroInstalled()
        for (phrase in phrases) {
            val key = cacheKeyFor(phrase, preset, langFamily, gender)
            val file = File(ttsCacheDir, "$key.wav")
            if (file.isFile && file.length() > 256L) {
                if (!memWavCache.containsKey(key)) {
                    runCatching { memWavCache[key] = file.readBytes() }
                }
                continue
            }
            val wav = (if (useSherpa) {
                DesktopSherpaTtsEngine.synthesize(phrase, langFamily, gender, preset, pace)
                    ?.let { wrapPcmAsWav(it.pcm16, it.sampleRate) }
            } else {
                null
            }) ?: synthesizeWindowsSapiToWav(phrase, preset, langFamily, gender)
                ?: continue
            memWavCache[key] = wav
            runCatching { file.writeBytes(wav) }
        }
    }

    internal fun detectScriptFamily(text: String): String? = when {
        Regex("[\\u0900-\\u097F]").containsMatchIn(text) -> "hi"
        Regex("[پچژگٹڈڑںھہئے]").containsMatchIn(text) -> "ur"
        Regex("[\\u0600-\\u06FF]").containsMatchIn(text) -> "ar"
        Regex("[\\u0400-\\u04FF]").containsMatchIn(text) -> "ru"
        Regex("[\\u3040-\\u30FF]").containsMatchIn(text) -> "ja"
        Regex("[\\uAC00-\\uD7AF]").containsMatchIn(text) -> "ko"
        else -> null
    }

    internal fun detectTextLanguageFamily(text: String): String {
        detectScriptFamily(text)?.let { return it }
        val low = text.lowercase()
        return when {
            Regex("[¡¿ñ]|\\b(hola|estoy|estás|gracias|canción|reproduciendo|puedo|buenos|buenas|música|también)\\b").containsMatchIn(low) -> "es"
            Regex("[ãõç]|\\b(olá|obrigado|tocando|tudo|ótimo|você|música|como)\\b").containsMatchIn(low) -> "pt"
            Regex("\\b(bonjour|salut|merci|lecture|très|comment|vous|suis|musique|écouter|chanson)\\b").containsMatchIn(low) -> "fr"
            Regex("\\b(guten|danke|spiele|musik|lied|wetter)\\b").containsMatchIn(low) -> "de"
            Regex("\\b(suno|sunao|bajao|gaana|gana|kaisi|kaise|accha|theek|namaste)\\b").containsMatchIn(low) -> "hi"
            else -> "en"
        }
    }

    internal fun edgeNeuralVoiceForLang(langFamily: String): String = when (langFamily.lowercase()) {
        "hi" -> "hi-IN-SwaraNeural"
        "ur" -> "ur-PK-UzmaNeural"
        "ar" -> "ar-SA-ZariyahNeural"
        "es" -> "es-ES-ElviraNeural"
        "pt" -> "pt-BR-FranciscaNeural"
        "fr" -> "fr-FR-DeniseNeural"
        "de" -> "de-DE-KatjaNeural"
        "it" -> "it-IT-ElsaNeural"
        "ru" -> "ru-RU-SvetlanaNeural"
        "ja" -> "ja-JP-NanamiNeural"
        "ko" -> "ko-KR-SunHiNeural"
        else -> "en-US-AvaMultilingualNeural"
    }

    suspend fun playWakeAck(
        wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ) = withContext(Dispatchers.IO) {
        val resource = if (gender == VoiceGender.MALE) {
            "/audio/vio_ack_male.wav"
        } else if (femaleAckToggle.getAndSet(!femaleAckToggle.get())) {
            "/audio/vio_ack_female_alt.wav"
        } else {
            "/audio/vio_ack_female.wav"
        }
        isSpeakingNow = true
        try {
            runCatching {
                val stream = DesktopTtsEngine::class.java.getResourceAsStream(resource) ?: return@runCatching
                AudioSystem.getAudioInputStream(BufferedInputStream(stream)).use { ais ->
                    playAudioStreamBlocking(ais)
                }
            }
        } finally {
            isSpeakingNow = false
        }
    }

    suspend fun speak(
        text: String,
        preset: VioVoicePreset = DesktopAssistantSettings.voicePreset.value,
        languageHint: String? = null,
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ) {
        if (text.isBlank()) return
        val rawHint = languageHint?.trim()?.lowercase()?.takeIf { it.isNotBlank() && it != "auto" }
        val textLang = detectScriptFamily(text) ?: rawHint ?: detectTextLanguageFamily(text)
        val trimText = text.trim()

        val key = cacheKeyFor(trimText, preset, textLang, gender)
        memWavCache[key]?.let { wavBytes ->
            isSpeakingNow = true
            try {
                AudioSystem.getAudioInputStream(BufferedInputStream(wavBytes.inputStream())).use { ais ->
                    playAudioStreamBlocking(ais)
                }
                return
            } finally {
                isSpeakingNow = false
            }
        }
        val diskFile = File(ttsCacheDir, "$key.wav")
        if (diskFile.isFile && diskFile.length() > 256L) {
            val wavBytes = runCatching { diskFile.readBytes() }.getOrNull()
            if (wavBytes != null) {
                memWavCache[key] = wavBytes
                isSpeakingNow = true
                try {
                    AudioSystem.getAudioInputStream(BufferedInputStream(wavBytes.inputStream())).use { ais ->
                        playAudioStreamBlocking(ais)
                    }
                    return
                } finally {
                    isSpeakingNow = false
                }
            }
        }

        val pace = (preset.rate * DesktopAssistantSettings.voicePace.value).coerceIn(0.75f, 1.45f)
        val allowWebTts = true

        // Pre-cached "Playing" lead-in starts immediately while tail title synthesizes concurrently
        if (preset != VioVoicePreset.CUSTOM_API && trimText.startsWith("Playing ", ignoreCase = true) && trimText.length > 10) {
            val leadKey = cacheKeyFor("Playing", preset, textLang, gender)
            val enLeadKey = cacheKeyFor("Playing", preset, "en", gender)
            val leadWav = memWavCache[leadKey] ?: memWavCache[enLeadKey]
                ?: File(ttsCacheDir, "$leadKey.wav").takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
                ?: File(ttsCacheDir, "$enLeadKey.wav").takeIf { it.isFile }?.let { runCatching { it.readBytes() }.getOrNull() }
            val tailText = trimText.substring("Playing ".length).trim()
            if (leadWav != null && tailText.isNotBlank()) {
                isSpeakingNow = true
                try {
                    val tailWavDeferred = kotlinx.coroutines.CompletableDeferred<ByteArray?>()
                    val tailJob = kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                        val w = DesktopSherpaTtsEngine.synthesize(tailText, textLang, gender, preset, pace)
                            ?.let { wrapPcmAsWav(it.pcm16, it.sampleRate) }
                            ?: synthesizeWindowsSapiToWav(tailText, preset, textLang, gender)
                        tailWavDeferred.complete(w)
                    }
                    AudioSystem.getAudioInputStream(BufferedInputStream(leadWav.inputStream())).use { ais ->
                        playAudioStreamBlocking(ais)
                    }
                    val tailWav = kotlinx.coroutines.withTimeoutOrNull(1_500L) { tailWavDeferred.await() }
                    if (tailWav != null) {
                        AudioSystem.getAudioInputStream(BufferedInputStream(tailWav.inputStream())).use { ais ->
                            playAudioStreamBlocking(ais)
                        }
                        return
                    }
                    tailJob.cancel()
                } finally {
                    isSpeakingNow = false
                }
            }
        }

        isSpeakingNow = true
        try {
            when (preset) {
                VioVoicePreset.LUNA, VioVoicePreset.VIRA, VioVoicePreset.NOVA, VioVoicePreset.ARIA -> {
                    val sherpa = withContext(Dispatchers.IO) {
                        DesktopSherpaTtsEngine.synthesize(trimText, textLang, gender, preset, pace)
                    }
                    if (sherpa != null) {
                        val wav = wrapPcmAsWav(sherpa.pcm16, sherpa.sampleRate)
                        if (trimText.length <= 80) {
                            memWavCache[key] = wav
                            runCatching { diskFile.writeBytes(wav) }
                        }
                        AudioSystem.getAudioInputStream(BufferedInputStream(wav.inputStream())).use { ais ->
                            playAudioStreamBlocking(ais)
                        }
                        return
                    }
                    if (preset == VioVoicePreset.ARIA && allowWebTts) {
                        if (speakViaEdgeNeural(trimText, textLang, preset)) return
                        if (speakViaFreeTranslateTts(trimText, textLang)) return
                    }
                    val synthWav = synthesizeWindowsSapiToWav(trimText, preset, textLang, gender)
                    if (synthWav != null) {
                        if (trimText.length <= 80) {
                            memWavCache[key] = synthWav
                            runCatching { diskFile.writeBytes(synthWav) }
                        }
                        AudioSystem.getAudioInputStream(BufferedInputStream(synthWav.inputStream())).use { ais ->
                            playAudioStreamBlocking(ais)
                        }
                        return
                    }
                    if (speakWindowsSapiFemale(trimText, preset, textLang, gender)) return
                    if (allowWebTts && speakViaEdgeNeural(trimText, textLang, preset)) return
                    if (allowWebTts) speakViaFreeTranslateTts(trimText, textLang)
                }

                VioVoicePreset.CUSTOM_API -> {
                    val svc = DesktopAssistantSettings.byokTtsService.value
                    val ok = when (svc) {
                        ByokTtsService.OPENAI -> DesktopAssistantSettings.openAiKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                            val v = DesktopAssistantSettings.openAiVoice.value.ifBlank { VioVoiceCatalog.defaultOpenAiForGender(gender) }
                            speakViaOpenAi(trimText, v, it)
                        } == true
                        ByokTtsService.GEMINI -> DesktopAssistantSettings.geminiKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                            val v = DesktopAssistantSettings.geminiVoice.value.ifBlank { VioVoiceCatalog.defaultGeminiForGender(gender) }
                            speakViaGeminiVoice(trimText, v, it)
                        } == true
                        ByokTtsService.ELEVENLABS -> DesktopAssistantSettings.ttsKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                            speakViaElevenLabs(trimText, it)
                        } == true
                        ByokTtsService.FISH_AUDIO -> DesktopAssistantSettings.ttsKey.value.trim().takeIf { it.isNotEmpty() }?.let {
                            speakViaFishAudio(trimText, it)
                        } == true
                    }
                    if (!ok && (!allowWebTts || !speakViaEdgeNeural(trimText, textLang, VioVoicePreset.ARIA))) {
                        speakWindowsSapiFemale(trimText, VioVoicePreset.LUNA, textLang, gender)
                    }
                }
            }
        } finally {
            isSpeakingNow = false
        }
    }

    suspend fun previewPreset(
        preset: VioVoicePreset,
        wakeName: String,
        languageHint: String = "en",
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ) {
        stop()
        val sample = when (languageHint.lowercase()) {
            "hi" -> "नमस्ते, मैं $wakeName हूँ। आपका पसंदीदा गाना चलाने के लिए तैयार हूँ।"
            "es" -> "Hola, soy $wakeName. Dime qué canción quieres escuchar."
            "fr" -> "Bonjour, je suis $wakeName. Quelle musique voulez-vous écouter ?"
            else -> "Hi, I'm $wakeName. Ask me to play your music anytime."
        }
        speak(sample, preset = preset, languageHint = languageHint, gender = gender)
    }

    suspend fun listInstalledWindowsVoices(): List<String> = withContext(Dispatchers.IO) {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@withContext emptyList()
        runCatching {
            val ps = """
                Add-Type -AssemblyName System.Speech
                ${'$'}s = New-Object System.Speech.Synthesis.SpeechSynthesizer
                ${'$'}s.GetInstalledVoices() | Where-Object { ${'$'}_.Enabled } | ForEach-Object { ${'$'}_.VoiceInfo.Name }
                ${'$'}s.Dispose()
            """.trimIndent()
            val proc = ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps)
                .redirectErrorStream(true).start()
            val out = proc.inputStream.bufferedReader().readText()
            proc.waitFor(4, TimeUnit.SECONDS)
            proc.destroyForcibly()
            out.lines().map { it.trim() }.filter { it.isNotBlank() }.distinct()
        }.getOrDefault(emptyList())
    }

    fun stop() {
        isSpeakingNow = false
        runCatching { activeProcess?.destroyForcibly() }
        activeProcess = null
        activeMciAlias?.let { alias ->
            WinMmMci.INSTANCE?.let { mci ->
                runCatching { mci.mciSendStringW("close $alias\u0000".toCharArray(), null, 0, 0L) }
            }
        }
        activeMciAlias = null
        runCatching {
            activeClip?.let { c ->
                c.stop()
                c.close()
            }
        }
        activeClip = null
    }

    private suspend fun speakViaEdgeNeural(text: String, langFamily: String, preset: VioVoicePreset): Boolean = withContext(Dispatchers.IO) {
        val voiceName = edgeNeuralVoiceForLang(langFamily)
        val pacePct = (((preset.rate * DesktopAssistantSettings.voicePace.value) - 1.0f) * 100f).toInt().coerceIn(-30, 35)
        val rateStr = if (pacePct >= 0) "+$pacePct%" else "$pacePct%"
        val escapedText = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val reqId = UUID.randomUUID().toString().replace("-", "")
        val audioOut = ByteArrayOutputStream(32_768)
        val completed = CompletableFuture<Boolean>()
        val wsUrl = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=6A5AA1D4EAFF4E9FB37E23D68491D6F4"

        val ws = runCatching {
            wsHttpClient.newWebSocketBuilder()
                .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0")
                .buildAsync(
                    URI.create(wsUrl),
                    object : WebSocket.Listener {
                        private val textAcc = StringBuilder()

                        override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
                            textAcc.append(data)
                            if (last) {
                                val msg = textAcc.toString()
                                textAcc.setLength(0)
                                if (msg.contains("Path:turn.end")) {
                                    completed.complete(audioOut.size() > 256)
                                    webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "done")
                                }
                            }
                            webSocket.request(1)
                            return null
                        }

                        override fun onBinary(webSocket: WebSocket, data: ByteBuffer, last: Boolean): CompletionStage<*>? {
                            val bytes = ByteArray(data.remaining())
                            data.get(bytes)
                            if (bytes.size >= 2) {
                                val headerLen = ((bytes[0].toInt() and 0xFF) shl 8) or (bytes[1].toInt() and 0xFF)
                                val audioOffset = 2 + headerLen
                                if (audioOffset < bytes.size) {
                                    synchronized(audioOut) {
                                        audioOut.write(bytes, audioOffset, bytes.size - audioOffset)
                                    }
                                }
                            }
                            webSocket.request(1)
                            return null
                        }

                        override fun onError(webSocket: WebSocket, error: Throwable) {
                            completed.complete(false)
                        }

                        override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
                            completed.complete(audioOut.size() > 256)
                            return null
                        }
                    },
                )
                .get(3_500, TimeUnit.MILLISECONDS)
        }.getOrNull() ?: return@withContext false

        return@withContext try {
            val cfgMsg = "Content-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
                """{"context":{"synthesis":{"audio":{"metadataoptions":{"sentenceBoundaryEnabled":false,"wordBoundaryEnabled":false},"outputFormat":"audio-24khz-48kbitrate-mono-mp3"}}}}"""
            ws.sendText(cfgMsg, true).get(1_500, TimeUnit.MILLISECONDS)
            val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'>" +
                "<voice name='$voiceName'><prosody rate='$rateStr'>$escapedText</prosody></voice></speak>"
            val ssmlMsg = "X-RequestId:$reqId\r\nContent-Type:application/ssml+xml\r\nPath:ssml\r\n\r\n$ssml"
            ws.sendText(ssmlMsg, true).get(1_500, TimeUnit.MILLISECONDS)
            val ok = runCatching { completed.get(6_000, TimeUnit.MILLISECONDS) }.getOrDefault(false)
            if (!ok || audioOut.size() < 256) {
                false
            } else {
                val tmp = File.createTempFile("vw_edge_tts_", ".mp3")
                try {
                    tmp.writeBytes(audioOut.toByteArray())
                    playMp3ViaWinMm(tmp)
                } finally {
                    tmp.delete()
                }
            }
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { ws.abort() }
        }
    }

    private suspend fun speakViaFreeTranslateTts(text: String, langFamily: String): Boolean = withContext(Dispatchers.IO) {
        if (System.currentTimeMillis() < freeCloudBackoffUntilMs) return@withContext false
        val tl = if (langFamily in setOf("hi", "ur", "ar", "ru", "es", "fr", "pt", "de", "it", "ja", "ko")) langFamily else "en"
        val chunks = text.trim().split(Regex("(?<=[.!?।])\\s+")).flatMap { it.chunked(185) }.filter { it.isNotBlank() }.take(3)
        if (chunks.isEmpty()) return@withContext false

        var spokeAny = false
        for (chunk in chunks) {
            val encoded = URLEncoder.encode(chunk, "UTF-8")
            val tmp = File.createTempFile("vw_cloud_tts_", ".mp3")
            val conn = (URL("https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=$tl&q=$encoded").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1_500
                readTimeout = 2_200
                setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/130.0.0.0 Safari/537.36")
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
            if (!ok) {
                if (!spokeAny) freeCloudBackoffUntilMs = System.currentTimeMillis() + 45_000L
                return@withContext spokeAny
            }
            spokeAny = true
        }
        spokeAny
    }

    private suspend fun speakViaOpenAi(text: String, voiceName: String, key: String): Boolean = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("vw_oai_tts_", ".mp3")
        val conn = (URL("https://api.openai.com/v1/audio/speech").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 6_000; readTimeout = 12_000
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

    private suspend fun speakViaElevenLabs(text: String, key: String): Boolean = withContext(Dispatchers.IO) {
        val voiceId = "21m00Tcm4TlvDq8ikWAM" // Rachel (Female neural)
        val tmp = File.createTempFile("vw_11_tts_", ".mp3")
        val conn = (URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 6_000; readTimeout = 12_000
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
            requestMethod = "POST"; doOutput = true; connectTimeout = 6_000; readTimeout = 12_000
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
            requestMethod = "POST"; doOutput = true; connectTimeout = 6_000; readTimeout = 14_000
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

    private suspend fun synthesizeWindowsSapiToWav(
        text: String,
        preset: VioVoicePreset,
        langFamily: String,
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@withContext null
        synthesizeWinRtToWav(text, preset, langFamily, gender)?.let { return@withContext it }
        val combinedRate = (preset.rate * DesktopAssistantSettings.voicePace.value).coerceIn(0.75f, 1.35f)
        val rate = ((combinedRate - 1.0f) * 5f).toInt().coerceIn(-3, 4)
        val genderBasePitch = if (gender == VoiceGender.MALE) -4 else 0
        val sapiPitch = (when (preset) {
            VioVoicePreset.VIRA -> -4
            VioVoicePreset.NOVA -> 4
            VioVoicePreset.ARIA -> 2
            else -> 0
        }) + genderBasePitch
        val slotIndex = when (preset) {
            VioVoicePreset.LUNA -> 0
            VioVoicePreset.VIRA -> 1
            VioVoicePreset.NOVA -> 2
            VioVoicePreset.ARIA -> 3
            VioVoicePreset.CUSTOM_API -> 0
        }
        val ssmlEscaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("'", "&apos;")
            .replace("\"", "&quot;")
            .replace("\n", " ")
        val explicit = DesktopAssistantSettings.windowsSapiVoice.value.trim().replace("'", "''")
        val targetGenderEnum = if (gender == VoiceGender.MALE) "Male" else "Female"
        val cultureHint = when (langFamily.lowercase()) {
            "hi" -> "hi-IN"
            "ur" -> "ur-PK"
            "es" -> "es-"
            "pt" -> "pt-"
            "fr" -> "fr-"
            "de" -> "de-"
            "ar" -> "ar-"
            "ru" -> "ru-"
            else -> "en-"
        }
        val voiceSelect = if (explicit.isNotBlank() && gender == VoiceGender.FEMALE) {
            "try { ${'$'}s.SelectVoice('$explicit') } catch { try { ${'$'}s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::$targetGenderEnum) } catch {} }"
        } else {
            """
                ${'$'}matched = @(${'$'}s.GetInstalledVoices() | Where-Object { ${'$'}_.Enabled -and ${'$'}_.VoiceInfo.Gender -eq [System.Speech.Synthesis.VoiceGender]::$targetGenderEnum -and ${'$'}_.VoiceInfo.Culture.Name -like '$cultureHint*' })
                if (${'$'}matched.Count -eq 0) {
                    ${'$'}matched = @(${'$'}s.GetInstalledVoices() | Where-Object { ${'$'}_.Enabled -and ${'$'}_.VoiceInfo.Gender -eq [System.Speech.Synthesis.VoiceGender]::$targetGenderEnum })
                }
                if (${'$'}matched.Count -gt 0) {
                    ${'$'}picked = ${'$'}matched[$slotIndex % ${'$'}matched.Count]
                    ${'$'}s.SelectVoice(${'$'}picked.VoiceInfo.Name)
                } else {
                    try { ${'$'}s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::$targetGenderEnum) } catch {}
                }
            """.trimIndent()
        }
        val tmpWav = File.createTempFile("vw_sapi_", ".wav")
        val safeWav = tmpWav.absolutePath.replace("'", "''")
        val ssmlBody = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'><pitch absmiddle='$sapiPitch'>$ssmlEscaped</pitch></speak>"
        val ps = """
            Add-Type -AssemblyName System.Speech
            ${'$'}s = New-Object System.Speech.Synthesis.SpeechSynthesizer
            ${'$'}s.Rate = $rate
            $voiceSelect
            ${'$'}s.SetOutputToWaveFile('$safeWav')
            ${'$'}s.SpeakSsml('${ssmlBody.replace("'", "''")}')
            ${'$'}s.SetOutputToNull()
            ${'$'}s.Dispose()
        """.trimIndent()
        runCatching {
            val proc = ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps)
                .redirectErrorStream(true).start()
            proc.waitFor(10, TimeUnit.SECONDS)
            if (proc.isAlive) proc.destroyForcibly()
            if (tmpWav.isFile && tmpWav.length() > 128L) tmpWav.readBytes() else null
        }.getOrNull().also { runCatching { tmpWav.delete() } }
    }

    /**
     * Native WinRT OneCore TTS (`Windows.Media.SpeechSynthesis.SpeechSynthesizer`): works reliably
     * on Windows 10/11 even when legacy System.Speech SAPI5 throws NullReferenceException.
     */
    private fun synthesizeWinRtToWav(
        text: String,
        preset: VioVoicePreset,
        langFamily: String,
        gender: VoiceGender,
    ): ByteArray? {
        val pace = (preset.rate * DesktopAssistantSettings.voicePace.value).coerceIn(0.75f, 1.40f)
        val pitch = when (preset) {
            VioVoicePreset.VIRA -> if (gender == VoiceGender.MALE) 0.92 else 0.96
            VioVoicePreset.NOVA -> if (gender == VoiceGender.MALE) 1.00 else 1.08
            VioVoicePreset.ARIA -> if (gender == VoiceGender.MALE) 0.96 else 1.04
            else -> if (gender == VoiceGender.MALE) 0.94 else 1.02
        }
        val targetGender = if (gender == VoiceGender.MALE) "Male" else "Female"
        val slotIndex = when (preset) {
            VioVoicePreset.LUNA -> 0
            VioVoicePreset.VIRA -> 1
            VioVoicePreset.NOVA -> 2
            VioVoicePreset.ARIA -> 3
            VioVoicePreset.CUSTOM_API -> 0
        }
        val langPrefix = when (langFamily.lowercase()) {
            "hi" -> "en-IN"
            "ur" -> "en-IN"
            else -> langFamily.lowercase().ifBlank { "en" }
        }
        val ssmlEscaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("'", "&apos;")
            .replace("\"", "&quot;")
            .replace("\n", " ")
        val tmpWav = File.createTempFile("vw_winrt_", ".wav")
        val safeWav = tmpWav.absolutePath.replace("'", "''")
        val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='en-US'>" +
            "<prosody rate='$pace' pitch='$pitch'>$ssmlEscaped</prosody></speak>"
        val ps = """
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            ${'$'}null = [Windows.Media.SpeechSynthesis.SpeechSynthesizer, Windows.Media.SpeechSynthesis, ContentType = WindowsRuntime]
            ${'$'}asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { ${'$'}_.Name -eq 'AsTask' -and ${'$'}_.GetParameters().Count -eq 1 -and ${'$'}_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            ${'$'}synth = New-Object Windows.Media.SpeechSynthesis.SpeechSynthesizer
            ${'$'}voices = @([Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { ${'$'}_.Gender.ToString() -eq '$targetGender' -and ${'$'}_.Language -like '$langPrefix*' })
            if (${'$'}voices.Count -eq 0) {
                ${'$'}voices = @([Windows.Media.SpeechSynthesis.SpeechSynthesizer]::AllVoices | Where-Object { ${'$'}_.Gender.ToString() -eq '$targetGender' })
            }
            if (${'$'}voices.Count -gt 0) {
                ${'$'}synth.Voice = ${'$'}voices[$slotIndex % ${'$'}voices.Count]
            }
            ${'$'}op = ${'$'}synth.SynthesizeSsmlToStreamAsync('${ssml.replace("'", "''")}')
            ${'$'}t = ${'$'}asTask.MakeGenericMethod([Windows.Media.SpeechSynthesis.SpeechSynthesisStream]).Invoke(${'$'}null, @(${'$'}op))
            ${'$'}st = ${'$'}t.GetAwaiter().GetResult()
            ${'$'}net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead(${'$'}st)
            ${'$'}fs = [System.IO.File]::OpenWrite('$safeWav')
            ${'$'}net.CopyTo(${'$'}fs)
            ${'$'}fs.Dispose(); ${'$'}net.Dispose(); ${'$'}st.Dispose(); ${'$'}synth.Dispose()
        """.trimIndent()
        return runCatching {
            val proc = ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", ps)
                .redirectErrorStream(true).start()
            proc.waitFor(8, TimeUnit.SECONDS)
            if (proc.isAlive) proc.destroyForcibly()
            if (tmpWav.isFile && tmpWav.length() > 128L) tmpWav.readBytes() else null
        }.getOrNull().also { runCatching { tmpWav.delete() } }
    }

    private suspend fun speakWindowsSapiFemale(
        text: String,
        preset: VioVoicePreset,
        langFamily: String,
        gender: VoiceGender = DesktopAssistantSettings.voiceGender.value,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) return@withContext false
        val wav = synthesizeWindowsSapiToWav(text, preset, langFamily, gender) ?: return@withContext false
        AudioSystem.getAudioInputStream(BufferedInputStream(wav.inputStream())).use { ais ->
            playAudioStreamBlocking(ais)
        }
        true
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
        activeClip = clip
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
        if (activeClip === clip) activeClip = null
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
}
