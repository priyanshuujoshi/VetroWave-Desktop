package me.priyanshu.vetrowave.desktop.voice.assistant

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.sqrt

enum class DesktopSherpaModelPack(
    val id: String,
    val label: String,
    val subtitle: String,
    val sizeBytes: Long,
    val sha256: String?,
    val downloadUrl: String,
    val extractDirName: String,
    val archiveName: String,
) {
    PARAKEET_TDT_V3(
        id = "parakeet_tdt_v3",
        label = "Parakeet TDT v3 int8 (European)",
        subtitle = "English, Spanish, Portuguese, French, German, Italian (Apache-2.0)",
        sizeBytes = 488_343_609L,
        sha256 = "daf34ca320386195087cf4a8fe1080b50cc3da2a5648a6a06291f69be5ca18e8",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
        extractDirName = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8",
        archiveName = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v3-int8.tar.bz2",
    ),
    INDIC_CONFORMER_HI(
        id = "indic_conformer_hi",
        label = "IndicConformer Hindi int8 (AI4Bharat)",
        subtitle = "Hindi & Hinglish offline CTC model (MIT weights / Apache-2.0 export)",
        sizeBytes = 197_595_593L,
        sha256 = "915c71e04dd7e5378a4057fdebb252b3a587188e4e99db6d7ce0909ad5ad05fa",
        downloadUrl = "https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main/hi/model.int8.onnx",
        extractDirName = "indicconformer-hi-int8",
        archiveName = "model.int8.onnx",
    ),
    WHISPER_SMALL(
        id = "whisper_small",
        label = "Whisper Small ONNX (Other languages only)",
        subtitle = "Only for selected languages neither Parakeet nor IndicConformer covers",
        sizeBytes = 639_387_718L,
        sha256 = null, // GitHub release asset omits precomputed digest
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-small.tar.bz2",
        extractDirName = "sherpa-onnx-whisper-small",
        archiveName = "sherpa-onnx-whisper-small.tar.bz2",
    ),
    SPEAKER_VERIFY(
        id = "speaker_verify",
        label = "Speaker Check (Only My Voice)",
        subtitle = "Optional ERes2Net voiceprint model so other voices cannot trigger Vio",
        sizeBytes = 39_593_762L,
        sha256 = "f1ee61be04000b50392a63442e5dd9feaea7e81dddd494d3647cf1c3d88a1498",
        downloadUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/3dspeaker_speech_eres2net_base_sv_zh-cn_3dspeaker_16k.onnx",
        extractDirName = "",
        archiveName = "3dspeaker_speech_eres2net_base_sv_zh-cn_3dspeaker_16k.onnx",
    );

    fun sizeLabel(): String = "${"%.0f".format(sizeBytes / (1024.0 * 1024.0))} MB"
}

data class DesktopSherpaDownloadState(
    val downloadingId: String? = null,
    val progress: Float = 0f,
    val status: String? = null,
    val installedIds: Set<String> = emptySet(),
    val lastBenchmark: String? = null,
)

data class DesktopAsrDecodeResult(
    val text: String,
    val latencyMs: Long,
    val engine: String,
    /** Calibrated utterance confidence if exposed by backend (sherpa-onnx CTC/TDT exposes null). */
    val confidence: Float? = null,
)

/**
 * Picks the winning transcript among parallel selected-language engine outputs strictly by evidence:
 * 1) Recognized non-play control command word (pause, resume, next, previous, volume, sleep timer, etc.)
 * 2) Explicit play command word with a song target
 * 3) Calibrated model confidence (if provided by engine)
 * If both engines return PlayQuery/bare transcripts for DIFFERENT songs, sets `disagreed = true` so
 * the caller shows choices rather than guessing.
 */
object DesktopParallelAsrSelector {
    data class Selection(
        val winner: DesktopAsrDecodeResult,
        val reason: String,
        val disagreed: Boolean,
        val allAlternatives: List<String>,
    )

    private data class Scored(
        val res: DesktopAsrDecodeResult,
        val intent: AssistantIntent,
        val tier: Int,
        val tag: String,
    )

    fun pickByEvidence(results: List<DesktopAsrDecodeResult>, wakeWord: WakeWord): Selection {
        require(results.isNotEmpty()) { "results must not be empty" }
        val alts = results.map { it.text.trim() }.filter { it.isNotBlank() }.distinct()
        if (results.size == 1) {
            val only = results.first()
            return Selection(only, "single_engine", false, alts)
        }

        val scored = results.map { r ->
            val intent = DesktopIntentResolver.parseCommandOnly(r.text, wakeWord)
            val (tier, tag) = when (intent) {
                is AssistantIntent.PlayQuery -> 2 to "play_query"
                AssistantIntent.Unknown -> 0 to "bare_text"
                else -> 3 to "command_word(${intent::class.simpleName})"
            }
            Scored(r, intent, tier, tag)
        }.sortedWith(
            // NEVER pick by latency/speed and NEVER bias toward either engine.
            // Prefer: 1) control command word, 2) explicit play query, 3) confidence (if both non-null),
            // 4) clean Latin text first ONLY for display/tie ordering (both are searched in parallel).
            compareByDescending<Scored> { it.tier }
                .thenByDescending { it.res.confidence ?: -1f }
                .thenByDescending { s -> isCleanLatinText(s.res.text) },
        )

        val top = scored.first()
        val second = scored[1]

        // If a real non-play control command matched (pause/next/volume/etc.) and the other didn't,
        // execute the control command directly.
        if (top.tier == 3 && second.tier < 3) {
            return Selection(top.res, "${top.tag}_beat_${second.tag}", disagreed = false, allAlternatives = alts)
        }

        // For any song/bare-text pair, check if they disagree. NEVER pick by speed!
        val q1 = (top.intent as? AssistantIntent.PlayQuery)?.query ?: top.res.text
        val q2 = (second.intent as? AssistantIntent.PlayQuery)?.query ?: second.res.text
        val k1 = DesktopYtTopPicker.phoneticTitleKey(q1)
        val k2 = DesktopYtTopPicker.phoneticTitleKey(q2)
        val differentTargets = k1.isNotBlank() && k2.isNotBlank() && k1 != k2 &&
            DesktopFuzzySongMatcher.levenshteinSimilarity(k1, k2) < 0.78f

        val orderedAlts = buildList {
            // Put clean Latin transcript first when ordering alternatives for display/tie-breaking.
            scored.sortedByDescending { isCleanLatinText(it.res.text) }.forEach { s ->
                val t = s.res.text.trim()
                if (t.isNotBlank() && t !in this) add(t)
            }
        }

        if (differentTargets) {
            return Selection(
                winner = top.res,
                reason = "disagreed_search_both('${q1}' vs '${q2}')",
                disagreed = true,
                allAlternatives = orderedAlts,
            )
        }

        val reason = if ((top.res.confidence ?: -1f) > (second.res.confidence ?: -1f)) {
            "higher_confidence"
        } else if (top.tier > second.tier) {
            "${top.tag}_beat_${second.tag}"
        } else {
            "tie_search_both_no_speed_bias"
        }
        return Selection(top.res, reason, disagreed = false, allAlternatives = orderedAlts)
    }

    /** True when the transcript is mostly clean Latin letters/spaces (e.g. Parakeet English output). */
    fun isCleanLatinText(text: String): Boolean {
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return false
        val latin = letters.count { it in 'a'..'z' || it in 'A'..'Z' || it in '\u00C0'..'\u024F' }
        return latin.toFloat() / letters.length >= 0.85f
    }
}

/**
 * Offline desktop speech recognition & speaker verification powered by bundled `sherpa-onnx` JVM.
 * - Default: Parakeet TDT v3 int8 (`nemo_transducer`, no Hindi)
 * - Hindi/Hinglish: Whisper Small ONNX
 * - Optional: ERes2Net speaker embedding extractor ("only my voice")
 * Models are downloaded on demand with size, live progress, and SHA-256 verification, and loaded ONCE.
 */
object DesktopSherpaAsrEngine {
    private const val SAMPLE_RATE = 16_000
    private val modelLock = Any()

    private val _state = MutableStateFlow(DesktopSherpaDownloadState())
    val state: StateFlow<DesktopSherpaDownloadState> = _state.asStateFlow()

    @Volatile private var parakeetRecognizer: OfflineRecognizer? = null
    @Volatile private var indicConformerRecognizer: OfflineRecognizer? = null
    @Volatile private var whisperRecognizer: OfflineRecognizer? = null
    @Volatile private var speakerExtractor: SpeakerEmbeddingExtractor? = null
    @Volatile private var enrolledEmbedding: FloatArray? = null

    private fun rootDir(): File = File(DesktopWhisperManager.vioDir(), "sherpa").apply { mkdirs() }
    private fun embeddingFile(): File = File(rootDir(), "enrolled_voice.bin")

    fun modelDir(pack: DesktopSherpaModelPack): File =
        if (pack.extractDirName.isNotEmpty()) File(rootDir(), pack.extractDirName) else rootDir()

    fun isInstalled(pack: DesktopSherpaModelPack): Boolean = when (pack) {
        DesktopSherpaModelPack.PARAKEET_TDT_V3 -> {
            val d = modelDir(pack)
            File(d, "encoder.int8.onnx").isFile &&
                File(d, "decoder.int8.onnx").isFile &&
                File(d, "joiner.int8.onnx").isFile &&
                File(d, "tokens.txt").isFile
        }
        DesktopSherpaModelPack.INDIC_CONFORMER_HI -> {
            val d = modelDir(pack)
            File(d, "model.int8.onnx").let { it.isFile && it.length() >= 100_000_000L } &&
                File(d, "tokens.txt").let { it.isFile && it.length() >= 1_000L }
        }
        DesktopSherpaModelPack.WHISPER_SMALL -> {
            val d = modelDir(pack)
            val enc = d.listFiles()?.any { it.name.endsWith("encoder.int8.onnx") || it.name.endsWith("encoder.onnx") } == true
            val dec = d.listFiles()?.any { it.name.endsWith("decoder.int8.onnx") || it.name.endsWith("decoder.onnx") } == true
            val tok = d.listFiles()?.any { it.name.endsWith("tokens.txt") } == true
            enc && dec && tok
        }
        DesktopSherpaModelPack.SPEAKER_VERIFY -> {
            File(rootDir(), pack.archiveName).let { it.isFile && it.length() >= 20_000_000L }
        }
    }

    fun hasEnrolledVoiceprint(): Boolean = enrolledEmbedding != null || embeddingFile().isFile

    fun refreshInstalled() {
        val installed = DesktopSherpaModelPack.entries.filter(::isInstalled).map { it.id }.toSet()
        _state.value = _state.value.copy(installedIds = installed)
    }

    /** Load installed sherpa-onnx models ONCE at startup on a background thread. */
    suspend fun preloadInstalledOnce() = withContext(Dispatchers.IO) {
        refreshInstalled()
        loadEnrolledEmbedding()
        synchronized(modelLock) {
            if (isInstalled(DesktopSherpaModelPack.PARAKEET_TDT_V3) && parakeetRecognizer == null) {
                loadParakeetLocked()
            }
            if (isInstalled(DesktopSherpaModelPack.INDIC_CONFORMER_HI) && indicConformerRecognizer == null) {
                loadIndicConformerLocked()
            }
            if (isInstalled(DesktopSherpaModelPack.WHISPER_SMALL) && whisperRecognizer == null) {
                loadWhisperLocked()
            }
            if (isInstalled(DesktopSherpaModelPack.SPEAKER_VERIFY) && speakerExtractor == null) {
                loadSpeakerExtractorLocked()
            }
        }
    }

    /** Leave at least 2 CPU cores free so Compose UI animations stay smooth during speech decode. */
    private fun cpuThreads(): Int = (Runtime.getRuntime().availableProcessors() - 2).coerceIn(2, 4)

    private fun loadParakeetLocked(): OfflineRecognizer? {
        val d = modelDir(DesktopSherpaModelPack.PARAKEET_TDT_V3)
        return runCatching {
            val cfg = OfflineRecognizerConfig.builder()
                .setFeatureConfig(FeatureConfig.builder().setSampleRate(SAMPLE_RATE).setFeatureDim(80).build())
                .setOfflineModelConfig(
                    OfflineModelConfig.builder()
                        .setTransducer(
                            OfflineTransducerModelConfig.builder()
                                .setEncoder(File(d, "encoder.int8.onnx").absolutePath)
                                .setDecoder(File(d, "decoder.int8.onnx").absolutePath)
                                .setJoiner(File(d, "joiner.int8.onnx").absolutePath)
                                .build(),
                        )
                        .setTokens(File(d, "tokens.txt").absolutePath)
                        .setNumThreads(cpuThreads())
                        .setProvider("cpu")
                        .setModelType("nemo_transducer")
                        .build(),
                )
                .setDecodingMethod("greedy_search")
                .build()
            OfflineRecognizer(cfg).also {
                parakeetRecognizer = it
                DesktopAssistantSettings.log("Loaded sherpa-onnx Parakeet TDT v3 int8 (${cpuThreads()} threads)")
            }
        }.onFailure {
            DesktopAssistantSettings.log("Failed to load Parakeet TDT v3: ${it.message}")
        }.getOrNull()
    }

    private fun loadIndicConformerLocked(): OfflineRecognizer? {
        val d = modelDir(DesktopSherpaModelPack.INDIC_CONFORMER_HI)
        val model = File(d, "model.int8.onnx")
        val tokens = File(d, "tokens.txt")
        if (!model.isFile || !tokens.isFile) return null
        return runCatching {
            val cfg = OfflineRecognizerConfig.builder()
                .setFeatureConfig(FeatureConfig.builder().setSampleRate(SAMPLE_RATE).setFeatureDim(80).build())
                .setOfflineModelConfig(
                    OfflineModelConfig.builder()
                        .setNemo(
                            OfflineNemoEncDecCtcModelConfig.builder()
                                .setModel(model.absolutePath)
                                .build(),
                        )
                        .setTokens(tokens.absolutePath)
                        .setNumThreads(cpuThreads())
                        .setProvider("cpu")
                        .build(),
                )
                .setDecodingMethod("greedy_search")
                .build()
            OfflineRecognizer(cfg).also {
                indicConformerRecognizer = it
                DesktopAssistantSettings.log("Loaded AI4Bharat IndicConformer Hindi int8 (${cpuThreads()} threads)")
            }
        }.onFailure {
            DesktopAssistantSettings.log("Failed to load IndicConformer Hindi int8: ${it.message}")
        }.getOrNull()
    }

    private fun loadWhisperLocked(language: String = ""): OfflineRecognizer? {
        val d = modelDir(DesktopSherpaModelPack.WHISPER_SMALL)
        val files = d.listFiles().orEmpty()
        val enc = files.firstOrNull { it.name.endsWith("encoder.int8.onnx") } ?: files.firstOrNull { it.name.endsWith("encoder.onnx") } ?: return null
        val dec = files.firstOrNull { it.name.endsWith("decoder.int8.onnx") } ?: files.firstOrNull { it.name.endsWith("decoder.onnx") } ?: return null
        val tok = files.firstOrNull { it.name.endsWith("tokens.txt") } ?: return null
        return runCatching {
            val cfg = OfflineRecognizerConfig.builder()
                .setFeatureConfig(FeatureConfig.builder().setSampleRate(SAMPLE_RATE).setFeatureDim(80).build())
                .setOfflineModelConfig(
                    OfflineModelConfig.builder()
                        .setWhisper(
                            OfflineWhisperModelConfig.builder()
                                .setEncoder(enc.absolutePath)
                                .setDecoder(dec.absolutePath)
                                .setLanguage(language)
                                .setTask("transcribe")
                                .build(),
                        )
                        .setTokens(tok.absolutePath)
                        .setNumThreads(cpuThreads())
                        .setProvider("cpu")
                        .build(),
                )
                .setDecodingMethod("greedy_search")
                .build()
            OfflineRecognizer(cfg).also {
                whisperRecognizer = it
                DesktopAssistantSettings.log("Loaded sherpa-onnx Whisper Small ONNX (${cpuThreads()} threads)")
            }
        }.onFailure {
            DesktopAssistantSettings.log("Failed to load sherpa-onnx Whisper Small: ${it.message}")
        }.getOrNull()
    }

    private fun loadSpeakerExtractorLocked(): SpeakerEmbeddingExtractor? {
        val model = File(rootDir(), DesktopSherpaModelPack.SPEAKER_VERIFY.archiveName)
        if (!model.isFile) return null
        return runCatching {
            val cfg = SpeakerEmbeddingExtractorConfig.builder()
                .setModel(model.absolutePath)
                .setNumThreads(2)
                .setProvider("cpu")
                .build()
            SpeakerEmbeddingExtractor(cfg).also {
                speakerExtractor = it
                DesktopAssistantSettings.log("Loaded sherpa-onnx SpeakerEmbeddingExtractor (ERes2Net)")
            }
        }.onFailure {
            DesktopAssistantSettings.log("Failed to load SpeakerEmbeddingExtractor: ${it.message}")
        }.getOrNull()
    }

    private fun pcmToFloats(pcm: ShortArray): FloatArray = FloatArray(pcm.size) { pcm[it].toFloat() / 32768f }

    /**
     * Strict SINGLE-engine decode per utterance — NEVER chains multiple STT engines.
     * Picks engine strictly from user's selected languages and primary language:
     * - Hindi/Hinglish -> AI4Bharat IndicConformer Hindi int8 (`nemo_ctc`)
     * - English/Spanish/Portuguese/French/German/Italian -> Parakeet TDT v3 int8 (`nemo_transducer`)
     * - Other selected languages -> Whisper Small ONNX with explicit language (never auto-detect)
     */
    fun transcribeSingleEngine(
        pcm16k: ShortArray,
        selectedLanguageCodes: Set<String>,
        primaryLanguageCode: String,
    ): DesktopAsrDecodeResult? {
        if (pcm16k.size < 1600) return null
        val packId = DesktopVoiceCommandsTable.selectSinglePackId(selectedLanguageCodes, primaryLanguageCode)
        val t0 = System.nanoTime()
        val floatSamples = pcmToFloats(pcm16k)
        val (rec, name) = synchronized(modelLock) {
            when (packId) {
                DesktopSherpaModelPack.INDIC_CONFORMER_HI.id -> {
                    val ic = indicConformerRecognizer
                        ?: if (isInstalled(DesktopSherpaModelPack.INDIC_CONFORMER_HI)) loadIndicConformerLocked() else null
                    if (ic != null) ic to "indicconformer-hi-int8" else return null
                }
                DesktopSherpaModelPack.PARAKEET_TDT_V3.id -> {
                    val p = parakeetRecognizer
                        ?: if (isInstalled(DesktopSherpaModelPack.PARAKEET_TDT_V3)) loadParakeetLocked() else null
                    if (p != null) p to "parakeet-tdt-v3-int8" else return null
                }
                else -> {
                    val explicitLang = primaryLanguageCode.lowercase().ifBlank { "en" }
                    val w = whisperRecognizer
                        ?: if (isInstalled(DesktopSherpaModelPack.WHISPER_SMALL)) loadWhisperLocked(explicitLang) else null
                    if (w != null) w to "whisper-small-$explicitLang" else return null
                }
            }
        }
        return runCatching {
            val stream = rec.createStream()
            try {
                stream.acceptWaveform(floatSamples, SAMPLE_RATE)
                rec.decode(stream)
                val rawText = rec.getResult(stream).text.orEmpty().trim()
                val stripped = DesktopDevanagariTransliterator.stripUnexpectedScripts(
                    rawText
                        .replace(Regex("\\[(?:AUDIO OUT|INAUDIBLE|MUSIC|BLANK_AUDIO|NOISE|SILENCE|APPLAUSE|LAUGHTER)\\]", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("[ॐ]+"), ""),
                )
                val ms = (System.nanoTime() - t0) / 1_000_000L
                if (stripped.length < 2) null else DesktopAsrDecodeResult(text = stripped, latencyMs = ms, engine = name)
            } finally {
                runCatching { stream.release() }
            }
        }.onFailure {
            DesktopAssistantSettings.log("$name decode failed: ${it.message}")
        }.getOrNull()
    }

    /**
     * Runs ALL engines required for the user's selected languages IN PARALLEL on the exact same
     * PCM audio (e.g. Parakeet + IndicConformer for English + Hindi). Never chains sequentially,
     * and never runs engines for unselected languages.
     */
    suspend fun transcribeParallelEngines(
        pcm16k: ShortArray,
        selectedLanguageCodes: Set<String>,
    ): List<DesktopAsrDecodeResult> = kotlinx.coroutines.coroutineScope {
        if (pcm16k.size < 1600) return@coroutineScope emptyList()
        val packIds = DesktopVoiceCommandsTable.requiredPackIds(selectedLanguageCodes)
        val floatSamples = pcmToFloats(pcm16k)
        val jobs = packIds.map { packId ->
            this@coroutineScope.async(kotlinx.coroutines.Dispatchers.Default) {
                val t0 = System.nanoTime()
                val pair = synchronized(modelLock) {
                    when (packId) {
                        DesktopSherpaModelPack.INDIC_CONFORMER_HI.id -> {
                            val ic = indicConformerRecognizer
                                ?: if (isInstalled(DesktopSherpaModelPack.INDIC_CONFORMER_HI)) loadIndicConformerLocked() else null
                            ic?.let { it to "indicconformer-hi-int8" }
                        }
                        DesktopSherpaModelPack.PARAKEET_TDT_V3.id -> {
                            val p = parakeetRecognizer
                                ?: if (isInstalled(DesktopSherpaModelPack.PARAKEET_TDT_V3)) loadParakeetLocked() else null
                            p?.let { it to "parakeet-tdt-v3-int8" }
                        }
                        else -> {
                            val langHint = selectedLanguageCodes.firstOrNull {
                                DesktopVoiceCommandsTable.specFor(it)?.engine == VoiceEngineKind.WHISPER_ONLY
                            } ?: "en"
                            val w = whisperRecognizer
                                ?: if (isInstalled(DesktopSherpaModelPack.WHISPER_SMALL)) loadWhisperLocked(langHint) else null
                            w?.let { it to "whisper-small-$langHint" }
                        }
                    }
                } ?: return@async null
                val (rec, name) = pair
                runCatching {
                    val stream = rec.createStream()
                    try {
                        stream.acceptWaveform(floatSamples, SAMPLE_RATE)
                        rec.decode(stream)
                        val rawText = rec.getResult(stream).text.orEmpty().trim()
                        val stripped = DesktopDevanagariTransliterator.stripUnexpectedScripts(
                            rawText
                                .replace(Regex("\\[(?:AUDIO OUT|INAUDIBLE|MUSIC|BLANK_AUDIO|NOISE|SILENCE|APPLAUSE|LAUGHTER)\\]", RegexOption.IGNORE_CASE), "")
                                .replace(Regex("[ॐ]+"), ""),
                        )
                        val ms = (System.nanoTime() - t0) / 1_000_000L
                        if (stripped.length < 2) null else DesktopAsrDecodeResult(text = stripped, latencyMs = ms, engine = name)
                    } finally {
                        runCatching { stream.release() }
                    }
                }.onFailure {
                    DesktopAssistantSettings.log("$name parallel decode failed: ${it.message}")
                }.getOrNull()
            }
        }
        jobs.mapNotNull { it.await() }
    }

    fun transcribe(pcm16k: ShortArray, preferWhisperForHindi: Boolean): DesktopAsrDecodeResult? {
        val primary = if (preferWhisperForHindi) "hi" else "en"
        return transcribeSingleEngine(pcm16k, setOf(primary), primary)
    }

    /** Compute speaker embedding vector for "only my voice" check. */
    private fun extractEmbedding(pcm16k: ShortArray): FloatArray? {
        if (pcm16k.size < SAMPLE_RATE / 2) return null
        val ext = synchronized(modelLock) {
            speakerExtractor ?: if (isInstalled(DesktopSherpaModelPack.SPEAKER_VERIFY)) loadSpeakerExtractorLocked() else null
        } ?: return null
        return runCatching {
            val stream = ext.createStream()
            try {
                stream.acceptWaveform(pcmToFloats(pcm16k), SAMPLE_RATE)
                stream.inputFinished()
                if (!ext.isReady(stream)) return@runCatching null
                ext.compute(stream)
            } finally {
                runCatching { stream.release() }
            }
        }.getOrNull()
    }

    fun enrollOwnerVoice(pcm16k: ShortArray): Boolean {
        val emb = extractEmbedding(pcm16k) ?: return false
        enrolledEmbedding = emb
        runCatching {
            val buf = java.nio.ByteBuffer.allocate(emb.size * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            emb.forEach { buf.putFloat(it) }
            embeddingFile().writeBytes(buf.array())
        }
        DesktopAssistantSettings.log("Enrolled owner voiceprint (${emb.size} dims)")
        return true
    }

    private fun loadEnrolledEmbedding() {
        val f = embeddingFile()
        if (!f.isFile) return
        runCatching {
            val bytes = f.readBytes()
            val buf = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            val vec = FloatArray(bytes.size / 4) { buf.float }
            if (vec.isNotEmpty()) enrolledEmbedding = vec
        }
    }

    fun matchesEnrolledVoice(pcm16k: ShortArray, minCosine: Float = 0.56f): Boolean {
        val ref = enrolledEmbedding ?: return true
        val cur = extractEmbedding(pcm16k) ?: return true
        if (ref.size != cur.size || ref.isEmpty()) return true
        var dot = 0.0
        var n1 = 0.0
        var n2 = 0.0
        for (i in ref.indices) {
            dot += ref[i] * cur[i]
            n1 += ref[i] * ref[i]
            n2 += cur[i] * cur[i]
        }
        val denom = sqrt(n1) * sqrt(n2)
        val sim = if (denom > 1e-8) (dot / denom).toFloat() else 0f
        DesktopAssistantSettings.log("Speaker verify cosine=${"%.2f".format(sim)} (threshold=${"%.2f".format(minCosine)})")
        return sim >= minCosine
    }

    fun benchmarkOnClip(pcm16k: ShortArray, preferWhisper: Boolean): String {
        val res = transcribe(pcm16k, preferWhisper) ?: return "No sherpa-onnx ASR model installed yet"
        val audioMs = (pcm16k.size * 1000L) / SAMPLE_RATE
        val rtf = if (audioMs > 0) res.latencyMs.toDouble() / audioMs.toDouble() else 0.0
        val line = "${res.engine}: ${res.latencyMs}ms for ${audioMs}ms audio (RTF=${"%.2f".format(rtf)}) -> \"${res.text}\""
        _state.value = _state.value.copy(lastBenchmark = line)
        DesktopAssistantSettings.log("BENCHMARK $line")
        return line
    }

    suspend fun downloadPack(pack: DesktopSherpaModelPack): Boolean = withContext(Dispatchers.IO) {
        if (_state.value.downloadingId != null) return@withContext false
        _state.value = _state.value.copy(downloadingId = pack.id, progress = 0f, status = "Downloading ${pack.label} (${pack.sizeLabel()})...")
        val dest = File(rootDir(), pack.archiveName)
        val tmp = File(rootDir(), "${pack.archiveName}.part")
        try {
            val conn = (URL(pack.downloadUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: pack.sizeBytes
            val md = MessageDigest.getInstance("SHA-256")
            conn.inputStream.use { inp ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        readTotal += n
                        _state.value = _state.value.copy(progress = (readTotal.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                    }
                }
            }
            val shaHex = md.digest().joinToString("") { "%02x".format(it) }
            if (pack.sha256 != null && !shaHex.equals(pack.sha256, ignoreCase = true)) {
                tmp.delete()
                _state.value = _state.value.copy(downloadingId = null, progress = 0f, status = "Checksum mismatch! Deleted corrupted download.")
                DesktopAssistantSettings.log("SHA-256 mismatch for ${pack.id}: got $shaHex expected ${pack.sha256}")
                return@withContext false
            }
            _state.value = _state.value.copy(progress = 0.99f, status = "Verifying ${pack.label}...")
            if (pack == DesktopSherpaModelPack.INDIC_CONFORMER_HI) {
                val targetDir = modelDir(pack).apply { mkdirs() }
                val modelDest = File(targetDir, "model.int8.onnx")
                if (modelDest.exists()) modelDest.delete()
                tmp.renameTo(modelDest)
                // Download shared root tokens.txt for IndicConformer
                val tokensDest = File(targetDir, "tokens.txt")
                if (!tokensDest.isFile || tokensDest.length() < 1_000L) {
                    val tokUrl = "https://huggingface.co/parismitaglobalsolutions/indicconformer-sherpa-onnx/resolve/main/tokens.txt"
                    URL(tokUrl).openStream().use { inp -> tokensDest.outputStream().use { out -> inp.copyTo(out) } }
                }
            } else if (pack.extractDirName.isNotEmpty()) {
                if (dest.exists()) dest.delete()
                tmp.renameTo(dest)
                val proc = ProcessBuilder("tar", "-xf", dest.absolutePath, "-C", rootDir().absolutePath)
                    .redirectErrorStream(true)
                    .start()
                val exit = proc.waitFor()
                dest.delete()
                if (exit != 0) {
                    _state.value = _state.value.copy(downloadingId = null, progress = 0f, status = "Extraction failed (tar exit $exit)")
                    return@withContext false
                }
            } else {
                if (dest.exists()) dest.delete()
                tmp.renameTo(dest)
            }
            refreshInstalled()
            preloadInstalledOnce()
            _state.value = _state.value.copy(
                downloadingId = null,
                progress = 1f,
                status = "${pack.label} ready${if (pack.sha256 != null) " (SHA-256 verified ✓)" else " ✓"}",
            )
            true
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            _state.value = _state.value.copy(downloadingId = null, progress = 0f, status = "Download failed: ${t.message}")
            DesktopAssistantSettings.log("sherpa pack download failed (${pack.id}): ${t.message}")
            false
        }
    }

    fun releaseAll() {
        synchronized(modelLock) {
            runCatching { parakeetRecognizer?.release() }
            parakeetRecognizer = null
            runCatching { whisperRecognizer?.release() }
            whisperRecognizer = null
            runCatching { speakerExtractor?.release() }
            speakerExtractor = null
        }
    }
}
