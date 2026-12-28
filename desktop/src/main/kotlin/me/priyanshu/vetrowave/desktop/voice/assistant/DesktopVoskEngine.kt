package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure DSP acoustic + impulse gate rejecting door bangs, desk thumps, knocks, and mic taps
 * before Vosk confirms spoken words.
 */
object DesktopAcousticSpeechGate {
    data class FrameMetrics(
        val rms: Double,
        val peakAbs: Int,
        val zcrRatio: Float,
        val crestFactor: Float,
    )

    fun analyze(samples: ShortArray, count: Int = samples.size): FrameMetrics {
        if (count <= 1) return FrameMetrics(0.0, 0, 0f, 0f)
        var sumSq = 0.0
        var peakAbs = 0
        var signChanges = 0
        var prev = samples[0].toInt()
        for (i in 0 until count) {
            val s = samples[i].toInt()
            val absS = abs(s)
            if (absS > peakAbs) peakAbs = absS
            val d = s.toDouble()
            sumSq += d * d
            if (i > 0 && ((prev >= 0 && s < 0) || (prev < 0 && s >= 0))) {
                signChanges++
            }
            prev = s
        }
        val rms = sqrt(sumSq / count)
        val zcr = signChanges.toFloat() / (count - 1).toFloat()
        val crest = if (rms > 1.0) (peakAbs.toFloat() / rms.toFloat()) else 99f
        return FrameMetrics(rms = rms, peakAbs = peakAbs, zcrRatio = zcr, crestFactor = crest)
    }

    fun isImpulsiveOrNonSpeech(metrics: FrameMetrics, prevRms: Double): Boolean {
        if (metrics.zcrRatio < 0.004f || metrics.zcrRatio > 0.78f) return true
        if (metrics.crestFactor > 10.0f) return true
        if (prevRms > 1.0 && metrics.rms > prevRms * 9.0 && metrics.crestFactor > 5.8f) return true
        return false
    }
}

data class DesktopVoskPackSpec(
    val langCode: String,
    val label: String,
    val sizeLabel: String,
    val zipUrl: String,
)

data class DesktopVoskStatus(
    val bundledReady: Boolean = false,
    val installedLangs: Set<String> = emptySet(),
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val detail: String? = null,
)

/**
 * 100% Apache-2.0 / GPLv3-compatible offline streaming Vosk engine (`com.alphacephei:vosk:0.3.45` Windows x64 + JNA):
 * - Runs completely in-process with zero external powershell.exe / exe spawning.
 * - Unpacks bundled `vosk-model-small-en-us.zip` automatically on startup so Hands-Free & basic controls work offline immediately.
 */
object DesktopVoskEngine {
    private const val SAMPLE_RATE = 16_000f
    private val json = Json { ignoreUnknownKeys = true }
    private val loadLock = Any()
    private val models = ConcurrentHashMap<String, Model>()

    @Volatile
    private var logLevelConfigured = false
    @Volatile
    private var bundledUnpacked = false

    val optionalPacks = listOf(
        DesktopVoskPackSpec("hi", "Vosk Hindi (हिन्दी · Apache-2.0)", "42 MB", "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"),
        DesktopVoskPackSpec("es", "Vosk Spanish (Español · Apache-2.0)", "39 MB", "https://alphacephei.com/vosk/models/vosk-model-small-es-0.42.zip"),
        DesktopVoskPackSpec("pt", "Vosk Portuguese (Português · Apache-2.0)", "31 MB", "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip"),
        DesktopVoskPackSpec("fr", "Vosk French (Français · Apache-2.0)", "41 MB", "https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip"),
        DesktopVoskPackSpec("ru", "Vosk Russian (Русский · Apache-2.0)", "45 MB", "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"),
    )

    private val _status = MutableStateFlow(DesktopVoskStatus())
    val status: StateFlow<DesktopVoskStatus> = _status.asStateFlow()
    private val downloaderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun startDownloadLanguagePack(langCode: String) {
        downloaderScope.launch { downloadLanguagePack(langCode) }
    }

    private val numberWords = mapOf(
        "zero" to "0", "one" to "1", "two" to "2", "three" to "3", "four" to "4",
        "five" to "5", "six" to "6", "seven" to "7", "eight" to "8", "nine" to "9",
        "ten" to "10", "eleven" to "11", "twelve" to "12", "thirteen" to "13", "fourteen" to "14",
        "fifteen" to "15", "twenty" to "20", "twenty five" to "25", "thirty" to "30",
        "forty" to "40", "forty five" to "45", "fifty" to "50", "sixty" to "60",
        "seventy" to "70", "eighty" to "80", "ninety" to "90", "hundred" to "100",
    )

    private val wakeLexiconVariants: Map<WakeWord, List<String>> = mapOf(
        WakeWord.VIO to listOf("vio", "viyo", "veo", "veeo"),
        WakeWord.VIRA to listOf("vira", "vera", "veera", "viera"),
        WakeWord.LUNA to listOf("luna", "loona"),
        WakeWord.NOVA to listOf("nova", "novah"),
        WakeWord.LUCA to listOf("luca", "luka"),
        WakeWord.RIO to listOf("rio", "riyo"),
        WakeWord.KAI to listOf("kai", "kye", "cai"),
        WakeWord.NICO to listOf("nico", "niko"),
    )

    private val conversationalRejectPairs = setOf(
        "hey you", "hi you", "hello you", "hey your", "hey ya", "hey yeah", "hi yeah",
        "hey guys", "hi guys", "hey guy", "hi guy", "hey man", "hi man",
        "hey look", "hi look", "hey there", "hi there", "hey what", "hey wait",
        "hey we", "hi we", "hey bro", "hi bro", "hey everyone", "hi everyone",
        "point of view", "the view", "a view", "in view", "via", "bio",
    )

    fun voskRootDir(): File = File(DesktopWhisperManager.vioDir(), "vosk").apply { mkdirs() }
    fun normalizeLangCode(raw: String): String = when (raw.trim().lowercase()) {
        "hi", "hin" -> "hi"
        "es", "spa" -> "es"
        "pt", "por" -> "pt"
        "fr", "fra" -> "fr"
        "ru", "rus" -> "ru"
        else -> "en"
    }

    fun modelDir(langCode: String): File = File(voskRootDir(), normalizeLangCode(langCode))
    fun isModelDirValid(dir: File): Boolean =
        File(dir, "am/final.mdl").isFile && File(dir, "conf/model.conf").isFile

    fun isModelAvailable(langCode: String = "en"): Boolean =
        isModelDirValid(modelDir(langCode))

    @Synchronized
    fun ensureBundledDefaults() {
        if (!bundledUnpacked) {
            val enDir = modelDir("en")
            if (!isModelDirValid(enDir)) {
                runCatching {
                    DesktopVoskEngine::class.java.getResourceAsStream("/vio/vosk-model-small-en-us.zip")?.use { inp ->
                        unpackZipStripTopDir(inp, enDir)
                    }
                }.onFailure {
                    DesktopAssistantSettings.log("Desktop Vosk bundled unpack warning: ${it.message}")
                }
            }
            bundledUnpacked = isModelDirValid(enDir)
        }
        refreshStatus()
    }

    fun refreshStatus() {
        val installed = (listOf("en") + optionalPacks.map { it.langCode })
            .filter { isModelAvailable(it) }
            .toSet()
        _status.value = _status.value.copy(
            bundledReady = "en" in installed,
            installedLangs = installed,
        )
    }

    private fun unpackZipStripTopDir(rawIn: InputStream, destDir: File) {
        destDir.mkdirs()
        val canonicalRoot = destDir.canonicalPath + File.separator
        ZipInputStream(rawIn).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val rel = entry.name.substringAfter('/', entry.name).trimStart('/')
                if (!entry.isDirectory && rel.isNotEmpty()) {
                    val outFile = File(destDir, rel)
                    if (outFile.canonicalPath.startsWith(canonicalRoot)) {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { zos -> zis.copyTo(zos, 32 * 1024) }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    suspend fun downloadLanguagePack(langCode: String): Boolean = withContext(Dispatchers.IO) {
        val norm = normalizeLangCode(langCode)
        if (norm == "en") {
            ensureBundledDefaults()
            return@withContext isModelAvailable("en")
        }
        if (isModelAvailable(norm)) return@withContext true
        val spec = optionalPacks.firstOrNull { it.langCode == norm } ?: return@withContext false
        if (_status.value.downloading) return@withContext false
        val tmpZip = File(DesktopWhisperManager.vioDir(), "vosk_$norm.zip.part")
        _status.value = _status.value.copy(downloading = true, progress = 0.02f, detail = "Downloading ${spec.label}...")
        return@withContext runCatching {
            var cur = spec.zipUrl
            repeat(5) {
                val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false; connectTimeout = 10_000; readTimeout = 30_000
                    setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.8")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location")
                    conn.disconnect()
                    cur = URL(URL(cur), loc).toString()
                    return@repeat
                }
                check(code in 200..299) { "HTTP $code" }
                val total = conn.contentLengthLong.coerceAtLeast(1L)
                var got = 0L
                conn.inputStream.buffered().use { inp ->
                    tmpZip.outputStream().buffered().use { out ->
                        val buf = ByteArray(65_536)
                        while (true) {
                            val n = inp.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            got += n
                            val f = (got.toFloat() / total.toFloat()).coerceIn(0f, 0.90f)
                            _status.value = _status.value.copy(downloading = true, progress = f, detail = "Downloading ${spec.label} (${(f * 100).toInt()}%)")
                        }
                    }
                }
                conn.disconnect()
                return@repeat
            }
            tmpZip.inputStream().buffered().use { unpackZipStripTopDir(it, modelDir(norm)) }
            tmpZip.delete()
            val ok = isModelAvailable(norm)
            refreshStatus()
            _status.value = _status.value.copy(downloading = false, progress = 1f, detail = if (ok) "${spec.label} Ready ✓" else "Unpack error")
            ok
        }.getOrElse { t ->
            runCatching { tmpZip.delete() }
            _status.value = _status.value.copy(downloading = false, progress = 0f, detail = "Failed: ${t.message}")
            false
        }
    }

    fun loadModel(langCode: String = "en"): Model? {
        val norm = normalizeLangCode(langCode)
        models[norm]?.let { return it }
        synchronized(loadLock) {
            models[norm]?.let { return it }
            ensureBundledDefaults()
            val targetDir = (
                modelDir(norm).takeIf { isModelDirValid(it) }
                    ?: if (norm != "en") modelDir("en").takeIf { isModelDirValid(it) } else null
                ) ?: return null
            if (!logLevelConfigured) {
                runCatching { LibVosk.setLogLevel(LogLevel.WARNINGS) }
                logLevelConfigured = true
            }
            return runCatching {
                Model(targetDir.absolutePath).also { loaded ->
                    val actualKey = if (targetDir == modelDir("en")) "en" else norm
                    models[actualKey] = loaded
                    DesktopAssistantSettings.log("Loaded Desktop Vosk model: ${targetDir.name}")
                }
            }.getOrElse {
                DesktopAssistantSettings.log("Desktop Vosk load error: ${it.message}")
                null
            }
        }
    }

    fun buildWakeGrammarJson(wakeWord: WakeWord, extraAliases: Set<String> = emptySet()): String {
        val greetings = listOf("hey", "hi", "hello")
        val names = LinkedHashSet<String>().apply {
            add(wakeWord.displayName.lowercase())
            addAll(wakeLexiconVariants[wakeWord].orEmpty())
            extraAliases.forEach { raw ->
                val clean = raw.trim().lowercase()
                if (clean.length in 3..14 && clean.all { it in 'a'..'z' }) add(clean)
            }
        }
        val phrases = LinkedHashSet<String>()
        for (g in greetings) {
            for (n in names) phrases += "$g $n"
        }
        phrases += "[unk]"
        return phrases.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
    }

    fun canonicalizeWakeTranscript(rawText: String, wakeWord: WakeWord): String {
        val clean = rawText.replace("[unk]", " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return ""
        val words = clean.split(" ").filter { it.isNotBlank() }
        val greetings = setOf("hey", "hi", "hello", "ok", "okay")
        val targetVariants = wakeLexiconVariants[wakeWord].orEmpty().toSet() + wakeWord.displayName.lowercase()
        return words.mapIndexed { idx, w ->
            val lw = w.lowercase()
            val nextLower = words.getOrNull(idx + 1)?.lowercase()
            val prevLower = words.getOrNull(idx - 1)?.lowercase()
            when {
                lw in greetings && nextLower != null && nextLower in targetVariants ->
                    lw.replaceFirstChar { it.uppercase() }
                prevLower != null && prevLower in greetings && lw in targetVariants ->
                    wakeWord.displayName
                else -> w
            }
        }.joinToString(" ")
    }

    fun buildFastCommandGrammarJson(): String {
        val phrases = listOf(
            "pause", "pause music", "pause song", "pause the song", "pause playback",
            "stop", "stop music", "stop the song", "stop listening",
            "play", "resume", "continue", "resume music", "continue playing", "play music",
            "next", "next song", "next track", "skip", "skip song", "skip this song", "play next", "play next song",
            "previous", "previous song", "previous track", "last song", "go back", "back",
            "like", "like song", "like this song", "favorite", "love this song", "save this song",
            "shuffle", "shuffle on", "shuffle off", "turn on shuffle", "turn off shuffle",
            "repeat", "repeat one", "repeat this song", "repeat all", "repeat off", "turn off repeat",
            "lyrics", "open lyrics", "show lyrics",
            "what time is it", "what's the time", "what is the time",
            "what's the date", "today's date", "what day is today",
            "what song is this", "what's playing", "what is playing",
            "volume up", "turn up volume", "turn up the volume", "increase volume", "increase the volume", "raise volume", "louder",
            "volume down", "turn down volume", "turn down the volume", "decrease volume", "decrease the volume", "lower volume", "quieter",
            "mute", "mute volume", "turn it up", "turn it down",
            "set volume to ten percent", "set volume to twenty percent", "set volume to thirty percent",
            "set volume to forty percent", "set volume to fifty percent", "set volume to sixty percent",
            "set volume to seventy percent", "set volume to eighty percent", "set volume to ninety percent",
            "set volume to hundred percent",
            "sleep timer five minutes", "sleep timer ten minutes", "sleep timer fifteen minutes",
            "sleep timer twenty minutes", "sleep timer thirty minutes", "sleep timer forty five minutes",
            "sleep timer one hour", "set sleep timer five minutes", "set sleep timer ten minutes",
            "set sleep timer fifteen minutes", "set sleep timer twenty minutes", "set sleep timer thirty minutes",
            "set sleep timer one hour", "cancel sleep timer", "turn off sleep timer", "stop after this song",
            "play liked songs", "play my liked songs", "play favorite songs",
            "okay bye", "ok bye", "goodbye", "bye", "bye bye", "cancel", "close",
            "play", "play song", "play a song", "play music",
            "[unk]",
        )
        return phrases.distinct().joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
    }

    fun normalizeSpokenNumbers(text: String): String {
        var out = text.trim()
        numberWords.entries.sortedByDescending { it.key.length }.forEach { (w, d) ->
            out = out.replace(Regex("\\b${Regex.escape(w)}\\b", RegexOption.IGNORE_CASE), d)
        }
        return out
    }

    fun buildBargeInGrammarJson(wakeWord: WakeWord): String {
        val tokens = LinkedHashSet<String>().apply {
            addAll(
                listOf(
                    "hey", "hi", "hello", "stop", "wait", "hold", "hold on", "pause", "play",
                    "skip", "next", "previous", "cancel", "no", "quiet", "listen",
                    "excuse me", "sorry", "actually", "okay", "ok", "please", "what", "who",
                    "when", "how", "tell", "tell me", "bye",
                ),
            )
            add(wakeWord.displayName.lowercase())
            addAll(wakeLexiconVariants[wakeWord].orEmpty())
            add("[unk]")
        }
        return tokens.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
    }

    fun isValidBargeInText(rawVoskText: String): Boolean {
        val cleaned = rawVoskText.replace("[unk]", " ").replace(Regex("\\s+"), " ").trim().lowercase()
        if (cleaned.isEmpty()) return false
        return cleaned.split(" ").filter { it.isNotBlank() }
            .any { it.length >= 2 && it !in setOf("uh", "um", "ah", "oh", "eh", "mm") }
    }

    fun extractAlternatives(rawJson: String): List<String> = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val alts = root["alternatives"]?.jsonArray?.mapNotNull { elem ->
            elem.jsonObject["text"]?.jsonPrimitive?.content
                ?.replace("[unk]", " ")?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() }
        }.orEmpty()
        if (alts.isNotEmpty()) {
            alts.distinct()
        } else {
            val txt = root["text"]?.jsonPrimitive?.content
                ?.replace("[unk]", " ")?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            listOfNotNull(txt.takeIf { it.isNotBlank() })
        }
    }.getOrDefault(emptyList())

    fun extractText(rawJson: String, partial: Boolean): String {
        if (partial) {
            val raw = runCatching {
                json.parseToJsonElement(rawJson).jsonObject["partial"]?.jsonPrimitive?.content.orEmpty()
            }.getOrDefault("")
            return raw.replace("[unk]", " ").replace(Regex("\\s+"), " ").trim()
        }
        return extractAlternatives(rawJson).firstOrNull().orEmpty()
    }

    class StreamingSession(
        private val grammarRec: Recognizer?,
        private val openRec: Recognizer?,
        private val wakeWord: WakeWord,
    ) : AutoCloseable {
        private val accCmd = StringBuilder()
        private val accOpen = StringBuilder()
        private val accOpenAlts = ArrayList<List<String>>()

        fun feed(samples: ShortArray, count: Int) {
            grammarRec?.let { rec ->
                if (rec.acceptWaveForm(samples, count)) {
                    val seg = extractText(rec.result, partial = false)
                    if (seg.isNotBlank()) {
                        if (accCmd.isNotEmpty()) accCmd.append(' ')
                        accCmd.append(seg)
                    }
                }
            }
            openRec?.let { rec ->
                if (rec.acceptWaveForm(samples, count)) {
                    val segAlts = extractAlternatives(rec.result)
                    val seg = segAlts.firstOrNull().orEmpty()
                    if (seg.isNotBlank()) {
                        if (accOpen.isNotEmpty()) accOpen.append(' ')
                        accOpen.append(seg)
                        accOpenAlts += segAlts
                    }
                }
            }
        }

        fun currentGrammarText(): String {
            val partial = grammarRec?.let { extractText(it.partialResult, partial = true) }.orEmpty()
            val joined = listOf(accCmd.toString(), partial).filter { it.isNotBlank() }.joinToString(" ").trim()
            return normalizeSpokenNumbers(canonicalizeWakeTranscript(joined, wakeWord))
        }

        fun currentOpenText(): String {
            val partial = openRec?.let { extractText(it.partialResult, partial = true) }.orEmpty()
            return listOf(accOpen.toString(), partial).filter { it.isNotBlank() }.joinToString(" ").trim()
        }

        fun finalizeGrammarText(): String {
            val tail = grammarRec?.let { extractText(it.finalResult, partial = false) }.orEmpty()
            if (tail.isNotBlank()) {
                if (accCmd.isNotEmpty()) accCmd.append(' ')
                accCmd.append(tail)
            }
            return normalizeSpokenNumbers(canonicalizeWakeTranscript(accCmd.toString().trim(), wakeWord))
        }

        fun finalizeOpenAlternatives(): List<String> {
            val tailAlts = openRec?.let { extractAlternatives(it.finalResult) }.orEmpty()
            val prefix = accOpen.toString().trim()
            val tail = tailAlts.firstOrNull().orEmpty()
            if (tail.isNotBlank()) {
                if (accOpen.isNotEmpty()) accOpen.append(' ')
                accOpen.append(tail)
            }
            val primary = normalizeSpokenNumbers(accOpen.toString().trim())
            val out = LinkedHashSet<String>()
            if (primary.isNotBlank()) out += primary
            tailAlts.forEach { t ->
                val full = normalizeSpokenNumbers(listOf(prefix, t).filter { it.isNotBlank() }.joinToString(" ").trim())
                if (full.isNotBlank()) out += full
            }
            return out.toList()
        }

        fun finalizeOpenText(): String = finalizeOpenAlternatives().firstOrNull().orEmpty()

        fun reset() {
            accCmd.setLength(0)
            accOpen.setLength(0)
            accOpenAlts.clear()
            runCatching { grammarRec?.reset() }
            runCatching { openRec?.reset() }
        }

        override fun close() {
            runCatching { grammarRec?.close() }
            runCatching { openRec?.close() }
        }
    }

    fun createWakeSession(wakeWord: WakeWord, extraAliases: Set<String>): StreamingSession? {
        val model = loadModel("en") ?: return null
        return runCatching {
            val grm = buildWakeGrammarJson(wakeWord, extraAliases)
            StreamingSession(Recognizer(model, SAMPLE_RATE, grm), null, wakeWord)
        }.getOrNull()
    }

    fun createStage2CommandSession(wakeWord: WakeWord, langCode: String): StreamingSession? {
        val enModel = loadModel("en") ?: return null
        val targetModel = loadModel(langCode) ?: enModel
        return runCatching {
            val cmdRec = Recognizer(enModel, SAMPLE_RATE, buildFastCommandGrammarJson())
            val openRec = Recognizer(targetModel, SAMPLE_RATE).apply {
                runCatching { setMaxAlternatives(5) }
            }
            StreamingSession(cmdRec, openRec, wakeWord)
        }.getOrNull()
    }

    fun createBargeInSession(wakeWord: WakeWord): StreamingSession? {
        val model = loadModel("en") ?: return null
        return runCatching {
            StreamingSession(Recognizer(model, SAMPLE_RATE, buildBargeInGrammarJson(wakeWord)), null, wakeWord)
        }.getOrNull()
    }

    fun verifyWakeClipOpenVocab(
        samples: ShortArray,
        wakeWord: WakeWord,
        extraAliases: Set<String> = emptySet(),
    ): Boolean {
        if (samples.isEmpty()) return true
        val model = loadModel("en") ?: return true
        val openText = runCatching {
            Recognizer(model, SAMPLE_RATE).use { rec ->
                var offset = 0
                val chunk = 4096
                while (offset < samples.size) {
                    val len = minOf(chunk, samples.size - offset)
                    val slice = if (offset == 0 && len == samples.size) samples else samples.copyOfRange(offset, offset + len)
                    rec.acceptWaveForm(slice, len)
                    offset += len
                }
                extractText(rec.finalResult, partial = false)
            }
        }.getOrNull()?.lowercase()?.trim().orEmpty()
        return evaluateOpenVocabWakeConfirmation(openText, wakeWord, extraAliases)
    }

    fun evaluateOpenVocabWakeConfirmation(
        openText: String,
        wakeWord: WakeWord,
        extraAliases: Set<String> = emptySet(),
    ): Boolean {
        val norm = openText.lowercase().replace(Regex("[^\\p{L}\\s]"), " ").replace(Regex("\\s+"), " ").trim()
        if (norm.isEmpty()) return true
        if (conversationalRejectPairs.any { p ->
                norm == p || norm.startsWith("$p ") || norm.endsWith(" $p") || norm.contains(" $p ")
            }
        ) {
            return false
        }
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val exactName = wakeWord.displayName.lowercase()
        val allowedTargets = LinkedHashSet<String>().apply {
            add(exactName)
            addAll(wakeLexiconVariants[wakeWord].orEmpty())
            extraAliases.forEach { if (it.isNotBlank()) add(it.trim().lowercase()) }
        }
        val greetings = setOf("hey", "hi", "hello", "ok", "okay")
        for (i in tokens.indices) {
            val t = tokens[i]
            if (t in allowedTargets) return true
            if (wakeWord == WakeWord.VIO && i + 1 < tokens.size &&
                tokens.getOrNull(i - 1) in greetings &&
                t in setOf("v", "vi", "vee") && tokens[i + 1] in setOf("o", "oh", "ow")
            ) {
                return true
            }
        }
        for (i in 0 until (tokens.size - 1)) {
            if (tokens[i] in greetings) {
                val next = tokens[i + 1]
                if (next.length >= 3 && next.first() == exactName.first() &&
                    kotlin.math.abs(next.length - exactName.length) <= 1 &&
                    next !in setOf("you", "your", "yeah", "yea", "look", "there", "man", "wait", "what", "who", "view", "via")
                ) {
                    return true
                }
            }
        }
        return false
    }

    fun transcribeOpenPcmWithAlternatives(samples: ShortArray, langCode: String = "en", maxAlts: Int = 5): List<String> {
        if (samples.isEmpty()) return emptyList()
        val model = loadModel(langCode) ?: return emptyList()
        return runCatching {
            Recognizer(model, SAMPLE_RATE).use { rec ->
                runCatching { rec.setMaxAlternatives(maxAlts) }
                var offset = 0
                val chunk = 4096
                while (offset < samples.size) {
                    val len = minOf(chunk, samples.size - offset)
                    val slice = if (offset == 0 && len == samples.size) samples else samples.copyOfRange(offset, offset + len)
                    rec.acceptWaveForm(slice, len)
                    offset += len
                }
                extractAlternatives(rec.finalResult).map { normalizeSpokenNumbers(it) }
            }
        }.getOrDefault(emptyList())
    }

    fun transcribeOpenPcm(samples: ShortArray, langCode: String = "en"): String? =
        transcribeOpenPcmWithAlternatives(samples, langCode, maxAlts = 5).firstOrNull()?.takeIf { it.isNotBlank() }

    fun shutdown() {
        synchronized(loadLock) {
            models.values.forEach { runCatching { it.close() } }
            models.clear()
        }
    }
}
