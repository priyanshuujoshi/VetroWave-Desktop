package me.priyanshu.vetrowave.desktop.voice.assistant

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * 100% open-source, zero-key Desktop wake word engine powered by Apache-2.0 `sherpa-onnx`
 * [KeywordSpotter] + MIT [SileroVad] (`sherpa-onnx-jvm-2.0.4.jar` + native Windows x64 runtime).
 *
 * Strictly enforces two-word `"Hey [WakeName]"` triggers (never `"Hi"`, never bare single words)
 * and extracts KWS + Silero ONNX weights once into `~/.vetrowave/vio/`.
 */
object DesktopSherpaKwsEngine {
    private const val SAMPLE_RATE = 16_000
    private val modelLock = Any()

    @Volatile
    private var spotter: KeywordSpotter? = null
    @Volatile
    private var activeSignature: String = ""
    @Volatile
    private var vad: Vad? = null

    private fun vioRootDir(): File = DesktopWhisperManager.vioDir().apply { mkdirs() }
    private fun kwsDir(): File = File(vioRootDir(), "kws").apply { mkdirs() }
    private fun sileroFile(): File = File(vioRootDir(), "silero_vad.vbin")

    private val kwsAssets = listOf(
        "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
        "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
        "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx",
        "tokens.txt",
    )

    @Synchronized
    fun ensureAssetsExtracted(): Boolean {
        val kDir = kwsDir()
        var allKwsOk = true
        for (name in kwsAssets) {
            val out = File(kDir, name)
            if (!out.isFile || out.length() == 0L) {
                val ok = runCatching {
                    DesktopSherpaKwsEngine::class.java.getResourceAsStream("/vio/kws/$name")?.use { inp ->
                        out.outputStream().use { fout -> inp.copyTo(fout) }
                        true
                    } ?: false
                }.getOrDefault(false)
                if (!ok) allKwsOk = false
            }
        }
        val vadOut = sileroFile()
        if (!vadOut.isFile || vadOut.length() == 0L) {
            runCatching {
                DesktopSherpaKwsEngine::class.java.getResourceAsStream("/vio/silero_vad.vbin")?.use { inp ->
                    vadOut.outputStream().use { fout -> inp.copyTo(fout) }
                }
            }
        }
        return allKwsOk && kwsAssets.all { File(kDir, it).isFile }
    }

    fun isAvailable(): Boolean = ensureAssetsExtracted()

    private fun bpeVariantsFor(wakeWord: WakeWord): List<String> = when (wakeWord) {
        WakeWord.VIO -> listOf(
            wakeWord.kwsTokens,
            "▁HA VI O",
            "▁HA V I O",
            "▁HA ▁VI O",
            "▁HA VE O",
            "▁HA VI Y O",
            "▁HE VI O",
            "▁HE V I O",
            "▁HE VE O",
            "▁HE VI Y O",
            "▁HE Y ▁ V I O",
            "▁HE Y ▁ V E O",
            "▁HE Y ▁VI O",
            "▁HE Y ▁VI ▁O",
            "▁HE Y ▁VI Y O",
            "▁HE Y ▁ VE O",
            "▁HE Y ▁ W I O",
            "▁HE Y ▁B I O",
            "▁HE Y ▁BI O",
            "▁HE ▁VI O",
            "▁HE ▁ V I O",
            "▁HE I ▁VI O",
            "▁HA Y ▁VI O",
            "▁HA Y VI O",
            "▁HA Y ▁ V I O",
        )
        WakeWord.VIRA -> listOf(
            wakeWord.kwsTokens,
            "▁HA VI ER",
            "▁HE VI ER",
            "▁HA VI RA",
            "▁HA V I RA",
            "▁HA VE RA",
            "▁HE VI RA",
            "▁HE VE RA",
            "▁HE Y ▁VI R A",
            "▁HE Y ▁ V I RA",
            "▁HE Y ▁ V I R A",
            "▁HE Y ▁ VE RA",
            "▁HE Y ▁ VE R A",
            "▁HE Y ▁ V E RA",
            "▁HE Y ▁ V E R A",
            "▁HE Y ▁ VI R A",
            "▁HE ▁VI RA",
            "▁HE ▁ V I RA",
            "▁HE ▁ V E RA",
            "▁HA Y ▁VI RA",
            "▁HA Y ▁ V I RA",
        )
        WakeWord.LUNA -> listOf(
            wakeWord.kwsTokens,
            "▁HE ▁ LU N A",
            "▁HA ▁ LU N A",
            "▁HE LU N A",
            "▁HE L U N A",
            "▁HE Y ▁ L UN A",
            "▁HE Y LU N A",
            "▁HE Y L U N A",
            "▁HE Y ▁LO O N A",
            "▁HE Y ▁LO N A",
            "▁HE Y ▁LO ON A",
            "▁HE Y ▁ LO O N A",
            "▁HE Y ▁ LO N A",
            "▁HE Y ▁ L U N A",
            "▁HE Y ▁LE O N A",
            "▁HE Y ▁LA N A",
            "▁HE ▁ LO O N A",
            "▁HE ▁ LO N A",
            "▁HA Y ▁LO O N A",
            "▁HA Y ▁ L UN A",
            "▁HA Y ▁ LU N A",
        )
        WakeWord.NOVA -> listOf(
            wakeWord.kwsTokens,
            "▁HE ▁NO V A",
            "▁HA ▁NO V A",
            "▁HE ▁NO R BER",
            "▁HA ▁NO R BER",
            "▁HE ▁NO R A",
            "▁HE ▁NO W A",
            "▁HE ▁NO OW A",
            "▁HE ▁NO VI A",
            "▁HE ▁NO ▁VA",
            "▁HE Y ▁NO R BER",
            "▁HE Y ▁NO R A",
            "▁HE Y ▁NO VI A",
            "▁HE Y ▁ N O V A",
            "▁HE Y ▁ N O W A",
            "▁HE Y ▁ N OW A",
            "▁HE Y ▁NO O V A",
            "▁HE Y ▁NO W A",
            "▁HE Y ▁NO OW A",
            "▁HE Y ▁NO ▁VA",
            "▁HE Y ▁NE O ▁VA",
            "▁HE Y ▁NE W A",
            "▁HE ▁ N O V A",
            "▁HE I ▁NO V A",
            "▁HA Y ▁NO V A",
            "▁HA Y ▁ N O V A",
        )
        WakeWord.LUCA -> listOf(
            wakeWord.kwsTokens,
            "▁HE ▁ LU CA",
            "▁HE ▁ LU K A",
            "▁HA ▁ LU CA",
            "▁HA ▁ LU K A",
            "▁HE ▁ L U CA",
            "▁HE Y ▁ LU K A",
            "▁HE Y ▁ L U CA",
            "▁HE Y ▁ L U K A",
            "▁HE Y ▁LO CA",
            "▁HE Y ▁LO K A",
            "▁HE Y ▁ LO CA",
            "▁HE Y ▁ LO K A",
            "▁HE Y LU CA",
            "▁HE Y LU K A",
            "▁HA Y ▁ LU CA",
            "▁HA Y ▁ L U K A",
        )
        WakeWord.RIO -> listOf(
            wakeWord.kwsTokens,
            "▁HE Y RI O",
            "▁HE Y RA O",
            "▁HE RI O",
            "▁HE RA O",
            "▁HA RI O",
            "▁HA RA O",
            "▁HA RE O",
            "▁HE Y DE O",
            "▁HE DE O",
            "▁HE D I O",
            "▁HE Y ▁ R I O",
            "▁HE Y ▁ R E O",
            "▁HE Y ▁RE O",
            "▁HE Y ▁ RE O",
            "▁HE Y ▁RI Y O",
            "▁HE Y ▁RI ▁O",
            "▁HE Y ▁ RE OW",
            "▁HE ▁RI O",
            "▁HE ▁ R I O",
            "▁HE ▁RE O",
            "▁HA Y RI O",
            "▁HA Y ▁RI O",
            "▁HA Y ▁ R I O",
        )
        WakeWord.KAI -> listOf(
            wakeWord.kwsTokens,
            "▁HE Y T IGHT",
            "▁HA Y T IGHT",
            "▁HE T IGHT",
            "▁HE Y K A I",
            "▁HE K A I",
            "▁HA K A I",
            "▁HE Y ▁ K A I",
            "▁HE Y ▁ K I",
            "▁HE Y ▁ K Y",
            "▁HE Y ▁ K Y E",
            "▁HE Y ▁C A I",
            "▁HE Y ▁CA I",
            "▁HE Y ▁CA Y",
            "▁HE Y ▁ K E Y",
            "▁HE ▁K A I",
            "▁HE ▁ K A I",
            "▁HA Y ▁K A I",
            "▁HA Y ▁ K A I",
        )
        WakeWord.NICO -> listOf(
            wakeWord.kwsTokens,
            "▁HA Y NE Y ▁GO",
            "▁HE Y NE Y ▁GO",
            "▁HE ▁ N I QU E",
            "▁HA ▁ N I QU E",
            "▁HE ▁ N I CO",
            "▁HA ▁ N I CO",
            "▁HE Y ▁ N I CO",
            "▁HE Y ▁ N I K O",
            "▁HE Y ▁ N I C O",
            "▁HE Y ▁NE CO",
            "▁HE Y ▁NE K O",
            "▁HE Y ▁NE O",
            "▁HE Y ▁ N E CO",
            "▁HE Y ▁ N E O",
            "▁HE ▁ N IC O",
            "▁HE ▁NE CO",
            "▁HA Y ▁ N IC O",
        )
    }.distinct()

    fun buildKeywordsFileContent(
        wakeWord: WakeWord,
        strictMusicMode: Boolean,
        calibratedRmsFloor: Float,
        userBoostScore: Float = DesktopAssistantSettings.kwsBoostScore.value,
        userThreshold: Float = DesktopAssistantSettings.kwsThreshold.value,
    ): String {
        val baseBoost = userBoostScore.coerceIn(1.20f, 2.45f)
        val calAdjust = when {
            calibratedRmsFloor > 650f -> 0.02f
            else -> 0f
        }
        val musicThreshDelta = if (strictMusicMode) 0.05f else 0f
        val thresh = (userThreshold + musicThreshDelta + calAdjust).coerceIn(0.22f, 0.48f)
        val label = "@HEY_${wakeWord.name}"
        // Must be ASCII/UTF-8 WITHOUT BOM and NO spaces in @label
        return bpeVariantsFor(wakeWord).joinToString(separator = "\n", postfix = "\n") { variant ->
            "$variant :${"%.2f".format(Locale.US, baseBoost)} #${"%.3f".format(Locale.US, thresh)} $label"
        }
    }

    @Synchronized
    fun speechProbability(samples: ShortArray, count: Int = samples.size): Float {
        if (count < 512) return 0f
        ensureAssetsExtracted()
        val vFile = sileroFile()
        if (!vFile.isFile) return 0f
        val engine = vad ?: runCatching {
            val sCfg = SileroVadModelConfig.builder()
                .setModel(vFile.absolutePath)
                .setThreshold(0.36f)
                .setMinSilenceDuration(0.30f)
                .setMinSpeechDuration(0.08f)
                .setWindowSize(512)
                .build()
            val vCfg = VadModelConfig.builder()
                .setSileroVadModelConfig(sCfg)
                .setSampleRate(SAMPLE_RATE)
                .setNumThreads(1)
                .setDebug(false)
                .setProvider("cpu")
                .build()
            Vad(vCfg)
        }.getOrElse {
            DesktopAssistantSettings.log("Desktop Silero VAD init error: ${it.message}")
            return 0f
        }.also { vad = it }
        val f = FloatArray(512) { i -> samples[i] / 32768.0f }
        return runCatching { engine.compute(f).coerceIn(0f, 1f) }.getOrDefault(0f)
    }

    @Synchronized
    fun resetVad() {
        runCatching { vad?.reset() }
    }

    fun openSession(
        wakeWord: WakeWord,
        strictMusicMode: Boolean,
        calibratedRmsFloor: Float,
        userBoostScore: Float = DesktopAssistantSettings.kwsBoostScore.value,
        userThreshold: Float = DesktopAssistantSettings.kwsThreshold.value,
    ): KwsSession? {
        if (!ensureAssetsExtracted()) return null
        val boost = userBoostScore.coerceIn(1.20f, 2.45f)
        // Strict anti-false-trigger threshold: higher during music playback so lyrics/speech don't self-wake.
        val thresh = (userThreshold + if (strictMusicMode) 0.05f else 0f).coerceIn(0.22f, 0.48f)
        val sig = "${wakeWord.name}|$strictMusicMode|${calibratedRmsFloor.toInt()}|${"%.2f".format(Locale.US, boost)}|${"%.3f".format(Locale.US, thresh)}"
        DesktopAssistantSettings.log("KWS_CFG wake=${wakeWord.name} boost=${"%.2f".format(Locale.US, boost)} thresh=${"%.3f".format(Locale.US, thresh)} music=$strictMusicMode")
        val activeSpotter = synchronized(modelLock) {
            if (spotter == null || activeSignature != sig) {
                runCatching { spotter?.release() }
                spotter = null
                val kDir = kwsDir()
                val kwFile = File(kDir, "active_keywords.txt")
                kwFile.writeText(
                    buildKeywordsFileContent(wakeWord, strictMusicMode, calibratedRmsFloor, userBoostScore, userThreshold),
                    StandardCharsets.UTF_8,
                )
                val transducer = OnlineTransducerModelConfig.builder()
                    .setEncoder(File(kDir, kwsAssets[0]).absolutePath)
                    .setDecoder(File(kDir, kwsAssets[1]).absolutePath)
                    .setJoiner(File(kDir, kwsAssets[2]).absolutePath)
                    .build()
                // Important: leave modelType unset (empty) for sherpa-onnx 2.0.4 KWS stability
                val onlineModel = OnlineModelConfig.builder()
                    .setTransducer(transducer)
                    .setTokens(File(kDir, kwsAssets[3]).absolutePath)
                    .setNumThreads(2)
                    .setDebug(false)
                    .setProvider("cpu")
                    .build()
                val kCfg = KeywordSpotterConfig.builder()
                    .setFeatureConfig(FeatureConfig.builder().setSampleRate(SAMPLE_RATE).setFeatureDim(80).build())
                    .setOnlineModelConfig(onlineModel)
                    .setKeywordsFile(kwFile.absolutePath)
                    .setKeywordsScore(boost)
                    .setKeywordsThreshold(thresh)
                    .setMaxActivePaths(4)
                    .setNumTrailingBlanks(3)
                    .build()
                spotter = runCatching { KeywordSpotter(kCfg) }.getOrElse {
                    DesktopAssistantSettings.log("Desktop KeywordSpotter init error: ${it.message}")
                    return@synchronized null
                }
                activeSignature = sig
                DesktopAssistantSettings.log("Loaded Desktop sherpa-onnx KWS for Hey ${wakeWord.displayName}")
            }
            spotter
        } ?: return null

        val stream = runCatching { activeSpotter.createStream() }.getOrNull() ?: return null
        return KwsSession(stream, wakeWord)
    }

    class KwsSession internal constructor(
        private val stream: OnlineStream,
        private val wakeWord: WakeWord,
    ) : AutoCloseable {
        private var floatBuf = FloatArray(1024)

        fun feed(pcm: ShortArray, count: Int = pcm.size): String? {
            val active = synchronized(modelLock) { spotter } ?: return null
            if (count <= 0) return null
            if (floatBuf.size < count) floatBuf = FloatArray(count)
            for (i in 0 until count) {
                floatBuf[i] = pcm[i] / 32768.0f
            }
            val copy = floatBuf.copyOf(count)
            return synchronized(modelLock) {
                stream.acceptWaveform(copy, SAMPLE_RATE)
                while (active.isReady(stream)) {
                    active.decode(stream)
                    val hit = runCatching { active.getResult(stream).keyword?.trim().orEmpty() }.getOrDefault("")
                    if (hit.isNotEmpty()) {
                        active.reset(stream)
                        return@synchronized "Hey ${wakeWord.displayName}"
                    }
                }
                null
            }
        }

        fun reset() {
            val active = synchronized(modelLock) { spotter } ?: return
            synchronized(modelLock) {
                runCatching { active.reset(stream) }
            }
        }

        override fun close() {
            synchronized(modelLock) {
                runCatching { stream.release() }
            }
        }
    }

    @Synchronized
    fun shutdown() {
        synchronized(modelLock) {
            runCatching { spotter?.release() }
            spotter = null
            activeSignature = ""
        }
        runCatching { vad?.release() }
        vad = null
    }
}
