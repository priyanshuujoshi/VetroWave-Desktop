package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

enum class VoiceGender { FEMALE, MALE }

enum class WakeWord(
    val displayName: String,
    val gender: VoiceGender,
    val phoneticAliases: List<String>,
) {
    VIO("Vio", VoiceGender.FEMALE, listOf("vio", "veo", "veeo", "veeoh", "vyo", "viyo", "vo", "bio", "biyo", "fiyo", "leo", "theo", "neo", "via", "view", "mio", "gio", "viola")),
    VIRA("Vira", VoiceGender.FEMALE, listOf("vira", "vera", "veera", "mira", "wira", "viera", "viraa")),
    LUNA("Luna", VoiceGender.FEMALE, listOf("luna", "loona", "lunar", "luner", "lunas")),
    NOVA("Nova", VoiceGender.FEMALE, listOf("nova", "nora", "novah", "noah")),
    LUCA("Luca", VoiceGender.MALE, listOf("luca", "luka", "lucas", "looka", "luke")),
    RIO("Rio", VoiceGender.MALE, listOf("rio", "reo", "leo")),
    KAI("Kai", VoiceGender.MALE, listOf("kai", "kye", "ky", "sky", "cai", "guy")),
    NICO("Nico", VoiceGender.MALE, listOf("nico", "niko", "nikko", "nicko", "nick", "neeko"));

    val greetingHint: String get() = "Hey $displayName"

    companion object {
        fun fromName(raw: String?): WakeWord =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VIO
    }
}

enum class AssistantLanguage(val label: String, val whisperCode: String) {
    AUTO("Auto (All Languages)", "auto"),
    ENGLISH("English", "en"),
    HINDI("हिन्दी (Hindi)", "hi"),
    URDU("اردو (Urdu)", "ur"),
    SPANISH("Español (Spanish)", "es"),
    PORTUGUESE("Português (Portuguese)", "pt"),
    FRENCH("Français (French)", "fr"),
    ARABIC("العربية (Arabic)", "ar"),
    RUSSIAN("Русский (Russian)", "ru");

    companion object {
        fun fromName(raw: String?): AssistantLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class AssistantButtonStyle(val label: String) {
    MIC_WAVE("Mic & Wave"),
    FLUID_DOTS("Fluid Dots"),
    WAVE("Siri Wave");

    companion object {
        fun fromName(raw: String?): AssistantButtonStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MIC_WAVE
    }
}

enum class DesktopSttProvider(val label: String) {
    SMART_AUTO("Automatic (Local Whisper, then Groq)"),
    LOCAL_WHISPER_HOOK("Whisper (on this PC, free)"),
    GROQ_WHISPER("Groq (Cloud · large-v3-turbo)"),
    ;

    companion object {
        fun fromName(raw: String?): DesktopSttProvider =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SMART_AUTO
    }
}

enum class DesktopWhisperModelTier(
    val id: String,
    val label: String,
    val sizeLabel: String,
    val filename: String,
    val downloadUrl: String,
) {
    TURBO(
        id = "turbo",
        label = "Turbo (large-v3-turbo) · 1.6 GB",
        sizeLabel = "1.6 GB",
        filename = "ggml-large-v3-turbo.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo.bin",
    ),
    COMPACT_TURBO(
        id = "compact_turbo",
        label = "Compact Turbo (large-v3-turbo q5) · 0.6 GB",
        sizeLabel = "0.6 GB",
        filename = "ggml-large-v3-turbo-q5_0.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo-q5_0.bin",
    ),
    BASE(
        id = "base",
        label = "Base (slower PCs) · 0.1 GB",
        sizeLabel = "0.1 GB",
        filename = "ggml-base.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
    );

    companion object {
        fun fromName(raw: String?): DesktopWhisperModelTier =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.id.equals(raw, ignoreCase = true) } ?: COMPACT_TURBO
    }
}

enum class AssistantTtsProvider(val label: String) {
    FREE_NEURAL("Natural Cloud (Free · No Key)"),
    PIPER_LOCAL("Natural Local (Piper 187+ Offline)"),
    BYOK_VOICE("Custom API (OpenAI / Gemini / Fish / ElevenLabs)"),
    SYSTEM("Windows Voice (Offline)");

    companion object {
        fun fromName(raw: String?): AssistantTtsProvider = when (raw?.uppercase()) {
            "ELEVENLABS", "FISH_AUDIO", "OPENAI", "GEMINI" -> BYOK_VOICE
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE_NEURAL
        }
    }
}

enum class ByokTtsService(val label: String) {
    OPENAI("OpenAI TTS"),
    GEMINI("Gemini Voice"),
    ELEVENLABS("ElevenLabs"),
    FISH_AUDIO("Fish Audio");

    companion object {
        fun fromName(raw: String?): ByokTtsService =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPENAI
    }
}

data class FreeCloudVoice(val id: String, val label: String, val gender: VoiceGender)

object VioVoiceCatalog {
    val freeCloudVoices = listOf(
        FreeCloudVoice("en-US", "American Natural (en-US)", VoiceGender.FEMALE),
        FreeCloudVoice("en-IN", "Indian Natural (en-IN)", VoiceGender.FEMALE),
        FreeCloudVoice("en-GB", "British Refined (en-GB)", VoiceGender.FEMALE),
        FreeCloudVoice("hi", "हिन्दी प्राकृतिक (Hindi · hi)", VoiceGender.FEMALE),
        FreeCloudVoice("ur", "اردو قدرتی (Urdu · ur)", VoiceGender.FEMALE),
        FreeCloudVoice("es", "Español Natural (es)", VoiceGender.FEMALE),
        FreeCloudVoice("pt", "Português Natural (pt)", VoiceGender.FEMALE),
        FreeCloudVoice("fr", "Français Naturel (fr)", VoiceGender.FEMALE),
        FreeCloudVoice("ar", "العربية الطبيعية (Arabic · ar)", VoiceGender.MALE),
        FreeCloudVoice("ru", "Русский (Russian · ru)", VoiceGender.FEMALE),
        FreeCloudVoice("en-AU", "Australian Warm (en-AU)", VoiceGender.MALE),
    )

    val openAiVoices = listOf("marin", "cedar", "coral", "sage", "shimmer", "alloy", "ash", "ballad", "echo", "verse", "nova", "onyx", "fable")
    val geminiVoices = listOf("Kore", "Aoede", "Leda", "Zephyr", "Sulafat", "Puck", "Charon", "Fenrir", "Orus", "Enceladus")

    fun defaultFreeCloudForGender(gender: VoiceGender): String = if (gender == VoiceGender.FEMALE) "en-US" else "en-AU"
    fun defaultOpenAiForGender(gender: VoiceGender): String = if (gender == VoiceGender.FEMALE) "marin" else "onyx"
    fun defaultGeminiForGender(gender: VoiceGender): String = if (gender == VoiceGender.FEMALE) "Sulafat" else "Puck"
}

data class PiperCatalogVoice(
    val id: String,
    val displayName: String,
    val languageCode: String,
    val languageFamily: String,
    val languageLabel: String,
    val quality: String,
    val onnxUrl: String,
    val jsonUrl: String,
    val sizeMbLabel: String,
    val isFemaleHint: Boolean,
) {
    val genderLabel: String get() = if (isFemaleHint) "Female" else "Male"
}

object DesktopPiperCatalog {
    private const val HF_BASE = "https://huggingface.co/rhasspy/piper-voices/resolve/main"
    private const val VOICES_JSON_URL = "$HF_BASE/voices.json"

    private val femaleTokens = setOf(
        "amy", "lessac", "jenny", "kristin", "ljspeech", "kathleen", "alba", "cori", "semaine",
        "vctk", "priyamvada", "swara", "meera", "kavya", "kirti", "aditi", "raveena", "sara",
        "aegis_female", "female", "woman", "girl", "sara_d", "paola", "sharvard", "ald", "carlfm",
        "siwis", "upmc", "eva", "kerstin", "ramona", "irina", "natasha", "gosia", "faber",
    )
    private val knownMaleTokens = setOf(
        "ryan", "joe", "john", "danny", "bryce", "hfc_male", "norman", "sam", "rohan", "pratham",
        "arjun", "kabir", "fasih", "davefx", "mls", "gilles", "tom", "thorsten", "dmitri", "ruslan", "male",
    )

    fun isVoiceFemale(id: String): Boolean {
        val low = id.lowercase()
        if ("_female" in low || "-female" in low) return true
        if ("_male" in low || "-male" in low) return false
        if (knownMaleTokens.any { it in low }) return false
        return femaleTokens.any { it in low }
    }

    val starterVoices = listOf(
        PiperCatalogVoice("en_US-hfc_female-medium", "American Female · Natural", "en_US", "en", "English (US)", "medium", "$HF_BASE/en/en_US/hfc_female/medium/en_US-hfc_female-medium.onnx?download=true", "$HF_BASE/en/en_US/hfc_female/medium/en_US-hfc_female-medium.onnx.json?download=true", "61 MB", true),
        PiperCatalogVoice("en_US-amy-medium", "Amy (Warm Female)", "en_US", "en", "English (US)", "medium", "$HF_BASE/en/en_US/amy/medium/en_US-amy-medium.onnx?download=true", "$HF_BASE/en/en_US/amy/medium/en_US-amy-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("en_US-ryan-medium", "Ryan (Warm Male)", "en_US", "en", "English (US)", "medium", "$HF_BASE/en/en_US/ryan/medium/en_US-ryan-medium.onnx?download=true", "$HF_BASE/en/en_US/ryan/medium/en_US-ryan-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("en_US-hfc_male-medium", "American Male · Natural", "en_US", "en", "English (US)", "medium", "$HF_BASE/en/en_US/hfc_male/medium/en_US-hfc_male-medium.onnx?download=true", "$HF_BASE/en/en_US/hfc_male/medium/en_US-hfc_male-medium.onnx.json?download=true", "61 MB", false),
        PiperCatalogVoice("hi_IN-priyamvada-medium", "Priyamvada (Hindi Female)", "hi_IN", "hi", "हिन्दी (Hindi)", "medium", "$HF_BASE/hi/hi_IN/priyamvada/medium/hi_IN-priyamvada-medium.onnx?download=true", "$HF_BASE/hi/hi_IN/priyamvada/medium/hi_IN-priyamvada-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("hi_IN-rohan-medium", "Rohan (Hindi Male)", "hi_IN", "hi", "हिन्दी (Hindi)", "medium", "$HF_BASE/hi/hi_IN/rohan/medium/hi_IN-rohan-medium.onnx?download=true", "$HF_BASE/hi/hi_IN/rohan/medium/hi_IN-rohan-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("hi_IN-pratham-medium", "Pratham (Hindi Male)", "hi_IN", "hi", "हिन्दी (Hindi)", "medium", "$HF_BASE/hi/hi_IN/pratham/medium/hi_IN-pratham-medium.onnx?download=true", "$HF_BASE/hi/hi_IN/pratham/medium/hi_IN-pratham-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("ur_PK-aegis_female-medium", "Aegis (Urdu Female)", "ur_PK", "ur", "اردو (Urdu)", "medium", "$HF_BASE/ur/ur_PK/aegis_female/medium/ur_PK-aegis_female-medium.onnx?download=true", "$HF_BASE/ur/ur_PK/aegis_female/medium/ur_PK-aegis_female-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("ur_PK-fasih-medium", "Fasih (Urdu Male)", "ur_PK", "ur", "اردو (Urdu)", "medium", "$HF_BASE/ur/ur_PK/fasih/medium/ur_PK-fasih-medium.onnx?download=true", "$HF_BASE/ur/ur_PK/fasih/medium/ur_PK-fasih-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("es_ES-davefx-medium", "Davefx (Spanish Male)", "es_ES", "es", "Español (Spain)", "medium", "$HF_BASE/es/es_ES/davefx/medium/es_ES-davefx-medium.onnx?download=true", "$HF_BASE/es/es_ES/davefx/medium/es_ES-davefx-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("es_ES-sharvard-medium", "Sharvard (Spanish Female/Dual)", "es_ES", "es", "Español (Spain)", "medium", "$HF_BASE/es/es_ES/sharvard/medium/es_ES-sharvard-medium.onnx?download=true", "$HF_BASE/es/es_ES/sharvard/medium/es_ES-sharvard-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("pt_BR-faber-medium", "Faber (Portuguese BR)", "pt_BR", "pt", "Português (Brasil)", "medium", "$HF_BASE/pt/pt_BR/faber/medium/pt_BR-faber-medium.onnx?download=true", "$HF_BASE/pt/pt_BR/faber/medium/pt_BR-faber-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("fr_FR-siwis-medium", "Siwis (French Female)", "fr_FR", "fr", "Français (France)", "medium", "$HF_BASE/fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx?download=true", "$HF_BASE/fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx.json?download=true", "63 MB", true),
        PiperCatalogVoice("ar_JO-kareem-medium", "Kareem (Arabic Male)", "ar_JO", "ar", "العربية (Arabic)", "medium", "$HF_BASE/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx?download=true", "$HF_BASE/ar/ar_JO/kareem/medium/ar_JO-kareem-medium.onnx.json?download=true", "63 MB", false),
        PiperCatalogVoice("ru_RU-irina-medium", "Irina (Russian Female)", "ru_RU", "ru", "Русский (Russian)", "medium", "$HF_BASE/ru/ru_RU/irina/medium/ru_RU-irina-medium.onnx?download=true", "$HF_BASE/ru/ru_RU/irina/medium/ru_RU-irina-medium.onnx.json?download=true", "63 MB", true),
    )

    private val _voices = MutableStateFlow(starterVoices)
    val voices: StateFlow<List<PiperCatalogVoice>> = _voices.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var synced = false

    fun findById(id: String): PiperCatalogVoice? =
        _voices.value.firstOrNull { it.id.equals(id, ignoreCase = true) }

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        if (synced || _loading.value) return@withContext
        _loading.value = true
        runCatching {
            val conn = (URL(VOICES_JSON_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "VetroWave-Desktop-Vio/2.0.7")
            }
            val raw = try {
                if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            } finally {
                conn.disconnect()
            }
            if (raw.isNotBlank()) {
                val root = json.parseToJsonElement(raw).jsonObject
                val parsed = ArrayList<PiperCatalogVoice>(root.size)
                for ((id, el) in root) {
                    val obj = el.jsonObject
                    val filesObj = obj["files"]?.jsonObject ?: continue
                    val onnxEntry = filesObj.entries.firstOrNull { it.key.endsWith(".onnx") } ?: continue
                    val jsonEntry = filesObj.entries.firstOrNull { it.key.endsWith(".onnx.json") } ?: continue
                    val langObj = obj["language"]?.jsonObject
                    val langCode = langObj?.get("code")?.jsonPrimitive?.content ?: id.substringBefore("-")
                    val family = langObj?.get("family")?.jsonPrimitive?.content ?: langCode.substringBefore("_")
                    val langName = langObj?.get("name_native")?.jsonPrimitive?.content
                        ?: langObj?.get("name_english")?.jsonPrimitive?.content
                        ?: langCode
                    val speakerName = obj["name"]?.jsonPrimitive?.content ?: id.substringAfter("-").substringBefore("-")
                    val quality = obj["quality"]?.jsonPrimitive?.content ?: "medium"
                    val bytes = onnxEntry.value.jsonObject["size_bytes"]?.jsonPrimitive?.intOrNull ?: (60 * 1024 * 1024)
                    val mb = ((bytes / (1024.0 * 1024.0)).toInt()).coerceAtLeast(15)
                    parsed += PiperCatalogVoice(
                        id = id,
                        displayName = "${speakerName.replaceFirstChar { it.uppercase() }} ($quality)",
                        languageCode = langCode,
                        languageFamily = family,
                        languageLabel = langName,
                        quality = quality,
                        onnxUrl = "$HF_BASE/${onnxEntry.key}?download=true",
                        jsonUrl = "$HF_BASE/${jsonEntry.key}?download=true",
                        sizeMbLabel = "$mb MB",
                        isFemaleHint = isVoiceFemale(id),
                    )
                }
                if (parsed.size > starterVoices.size) {
                    val starterIds = starterVoices.mapTo(HashSet()) { it.id }
                    _voices.value = starterVoices + parsed.filterNot { it.id in starterIds }
                    synced = true
                }
            }
        }
        _loading.value = false
    }
}

enum class AssistantPhase {
    DISABLED,
    IDLE,
    ARMED_HANDS_FREE,
    LISTENING,
    TRANSCRIBING,
    THINKING,
    CONFIRMED,
    ERROR,
}

sealed interface AssistantIntent {
    data class PlayQuery(val query: String, val kind: String = "song") : AssistantIntent
    data object PlayLikedSongs : AssistantIntent
    data object Pause : AssistantIntent
    data object Resume : AssistantIntent
    data object NextTrack : AssistantIntent
    data object PreviousTrack : AssistantIntent
    data class SeekRelativeSeconds(val deltaSeconds: Int) : AssistantIntent
    data object LikeCurrent : AssistantIntent
    data class ToggleShuffle(val enable: Boolean? = null) : AssistantIntent
    data class SetVolumePercent(val percent: Int) : AssistantIntent
    data class SetSleepTimerMinutes(val minutes: Int) : AssistantIntent
    data object SetSleepTimerAfterTrack : AssistantIntent
    data object CancelSleepTimer : AssistantIntent
    data class AddToPlaylist(val playlistName: String) : AssistantIntent
    data class SetRepeatMode(val mode: String) : AssistantIntent
    data object OpenLyrics : AssistantIntent
    data object CurrentTime : AssistantIntent
    data object CurrentDate : AssistantIntent
    data class WeatherQuery(val location: String? = null) : AssistantIntent
    data object WhatIsPlaying : AssistantIntent
    data class SpeakReply(val text: String) : AssistantIntent
    data object Unknown : AssistantIntent
}

interface AssistantPlayerBridge {
    suspend fun playSearch(query: String, kind: String = "song"): Result<String>
    suspend fun playLikedSongs(): Result<String>
    suspend fun pause(): Boolean
    suspend fun resume(): Boolean
    suspend fun nextTrack(): Boolean
    suspend fun previousTrack(): Boolean
    suspend fun seekBySeconds(deltaSeconds: Int): Boolean
    suspend fun toggleLikeCurrent(): Result<String>
    suspend fun setShuffle(enable: Boolean?): Result<String>
    suspend fun setVolumePercent(percent: Int): Result<String>
    suspend fun setSleepTimerMinutes(minutes: Int): Result<String>
    suspend fun setSleepTimerAfterTrack(): Result<String>
    suspend fun cancelSleepTimer(): Result<String>
    suspend fun addToPlaylist(playlistName: String): Result<String>
    suspend fun setRepeatMode(mode: String): Result<String>
    suspend fun openLyrics(): Boolean
    fun isPlaying(): Boolean
    fun currentTrackSummary(): String?
    fun listenerName(): String?
    fun currentVolume(): Float
    fun setTemporaryDuckVolume(scale: Float?)
}

data class DesktopAssistantUiState(
    val betaEnabled: Boolean = false,
    val wakeWord: WakeWord = WakeWord.VIO,
    val handsFreeEnabled: Boolean = false,
    val continuousConversation: Boolean = true,
    val windowFocused: Boolean = false,
    val buttonStyle: AssistantButtonStyle = AssistantButtonStyle.MIC_WAVE,
    val sttProvider: DesktopSttProvider = DesktopSttProvider.SMART_AUTO,
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val overlayVisible: Boolean = false,
    val transcript: String = "",
    val statusText: String = "Listening...",
    val errorDetail: String? = null,
    val audioLevel: Float = 0f,
    val quotaRemaining: String? = null,
    val rateLimitRetrySeconds: Int = 0,
    val speakResponses: Boolean = true,
    val ttsProvider: AssistantTtsProvider = AssistantTtsProvider.FREE_NEURAL,
    val llmFallbackEnabled: Boolean = true,
) {
    val activeGlowVisible: Boolean
        get() = overlayVisible || phase == AssistantPhase.LISTENING ||
            phase == AssistantPhase.TRANSCRIBING ||
            phase == AssistantPhase.THINKING ||
            phase == AssistantPhase.CONFIRMED
}

object WakeWordMatcher {
    private val punctuationRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val greetingPrefixes = setOf("hey", "hi", "high", "hello", "ok", "okay", "yo", "हे", "हाय", "हेलो", "ओके")
    private val calibrationStopWords = setOf(
        "play", "playing", "my", "liked", "song", "songs", "music", "what", "whats", "is",
        "right", "now", "skip", "to", "the", "next", "please", "bajao", "chalao", "sunao",
        "hey", "hi", "high", "hello", "ok", "okay", "yo", "he", "and", "in", "on", "for",
    )
    private val lyricConfusableWords = setOf(
        "view", "via", "bio", "leo", "theo", "mio", "gio", "noah", "nora", "sky", "guy",
        "una", "era", "hira", "mira", "trio", "ky", "veo", "you", "your", "yeah", "yea",
        "two", "to", "too", "do", "go", "so", "no", "know", "new", "now", "we", "me", "be", "he", "she",
    )

    private fun allAliases(wakeWord: WakeWord, extraAliases: Set<String>): List<String> =
        if (extraAliases.isEmpty()) wakeWord.phoneticAliases else (wakeWord.phoneticAliases + extraAliases).distinct()

    fun extractLearnedAliases(heardTranscript: String, wakeWord: WakeWord): Set<String> {
        val clean = heardTranscript.lowercase().replace(punctuationRegex, " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return emptySet()
        val tokens = clean.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return emptySet()
        val firstAnchorIdx = tokens.indexOfFirst { it in calibrationStopWords && it !in greetingPrefixes }
        val searchEnd = if (firstAnchorIdx in 1..4) firstAnchorIdx else minOf(tokens.size, 3)
        val out = LinkedHashSet<String>()
        for (i in 0 until searchEnd) {
            val tok = tokens[i]
            if (tok in greetingPrefixes || tok in calibrationStopWords) continue
            if (tok.length in 2..14 && tok != wakeWord.displayName.lowercase()) out += tok
        }
        return out
    }

    private fun editDistanceOneOrZero(a: String, b: String): Boolean {
        if (a == b) return true
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1 || minOf(la, lb) < 3) return false
        var i = 0; var j = 0; var edits = 0
        while (i < la && j < lb) {
            if (a[i] == b[j]) { i++; j++ } else {
                edits++
                if (edits > 1) return false
                when {
                    la > lb -> i++
                    lb > la -> j++
                    else -> { i++; j++ }
                }
            }
        }
        return edits + (la - i) + (lb - j) <= 1
    }

    private fun phoneticSkeleton(word: String): String {
        val w = word.lowercase().replace("ph", "f").replace("ee", "i").replace("ea", "i").replace("ie", "i").replace("oo", "u")
        val sb = StringBuilder(w.length)
        for (ch in w) {
            val mapped = when (ch) {
                'b', 'w', 'f' -> 'v'
                'c', 'q' -> 'k'
                'y' -> 'i'
                'h' -> continue
                else -> ch
            }
            if (sb.isEmpty() || sb.last() != mapped) sb.append(mapped)
        }
        return sb.toString()
    }

    fun matchesWakePhrase(transcript: String, wakeWord: WakeWord, extraAliases: Set<String> = emptySet()): Boolean {
        val clean = transcript.lowercase().replace(punctuationRegex, " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return false
        val tokens = clean.split(" ")
        val aliases = allAliases(wakeWord, extraAliases)
        if (tokens.firstOrNull()?.let { it in aliases || editDistanceOneOrZero(it, wakeWord.displayName.lowercase()) } == true) return true
        for (i in 0 until (tokens.size - 1)) {
            if (tokens[i] in greetingPrefixes && (tokens[i + 1] in aliases || editDistanceOneOrZero(tokens[i + 1], wakeWord.displayName.lowercase()))) return true
        }
        return false
    }

    fun matchesStrictStage1Wake(
        transcript: String,
        wakeWord: WakeWord,
        extraAliases: Set<String> = emptySet(),
        strictMusicMode: Boolean = false,
    ): Boolean {
        val clean = transcript.lowercase().replace(punctuationRegex, " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isEmpty()) return false
        val tokens = clean.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        val exactName = wakeWord.displayName.lowercase()
        val aliases = allAliases(wakeWord, extraAliases)
        val exactSkel = phoneticSkeleton(exactName)
        val strictGreetedExtras: Set<String> = when (wakeWord) {
            WakeWord.VIO -> setOf("vo", "vyo", "veo", "veeo", "viyo", "veeoh", "biyo", "fiyo")
            WakeWord.VIRA -> setOf("vera", "veera", "viera", "viraa")
            WakeWord.LUNA -> setOf("loona", "lunas", "luna's")
            WakeWord.NOVA -> setOf("novah", "nova's")
            WakeWord.LUCA -> setOf("luka", "lucas", "luka's", "luca's")
            WakeWord.RIO -> setOf("reo", "rio's")
            WakeWord.KAI -> setOf("kye", "cai", "kai's")
            WakeWord.NICO -> setOf("niko", "nikko", "nicko", "neeko", "nico's")
        }
        val looseGreetedExtras: Set<String> = when (wakeWord) {
            WakeWord.VIO -> setOf("view", "via", "bio", "leo", "theo", "mio", "gio")
            WakeWord.VIRA -> setOf("era", "hira", "mira")
            WakeWord.LUNA -> setOf("una")
            WakeWord.NOVA -> setOf("noah", "nora")
            WakeWord.LUCA -> emptySet()
            WakeWord.RIO -> setOf("leo", "trio")
            WakeWord.KAI -> setOf("ky", "sky", "guy")
            WakeWord.NICO -> emptySet()
        }

        fun matchesExactOrAlias(tok: String): Boolean {
            if (tok == exactName || tok in extraAliases) return true
            if (strictMusicMode && tok in lyricConfusableWords) return false
            return tok in aliases
        }

        fun matchesGreetedToken(tok: String): Boolean {
            if (tok == exactName || tok in extraAliases || tok in strictGreetedExtras) return true
            if (strictMusicMode && tok in lyricConfusableWords) return false
            if (tok in aliases) return true
            if (!strictMusicMode && tok in looseGreetedExtras) return true
            if (!strictMusicMode && editDistanceOneOrZero(tok, exactName)) return true
            return tok.length >= 3 && phoneticSkeleton(tok) == exactSkel && (!strictMusicMode || tok !in lyricConfusableWords)
        }

        if (tokens.size <= 3 && matchesExactOrAlias(tokens[0])) return true
        if (strictMusicMode && tokens.size <= 4 && tokens.any { it == exactName || (it in extraAliases && it !in lyricConfusableWords) }) return true
        if (tokens.size in 2..3 && matchesExactOrAlias(tokens[0] + tokens[1])) return true

        val scanLimit = if (strictMusicMode) (tokens.size - 1) else minOf(tokens.size - 1, 2)
        for (i in 0 until scanLimit) {
            if (tokens[i] in greetingPrefixes && matchesGreetedToken(tokens[i + 1])) return true
            val joined = tokens[i] + tokens[i + 1]
            if (tokens[i] in greetingPrefixes && matchesExactOrAlias(joined)) return true
            if (i + 2 < tokens.size && tokens[i] in greetingPrefixes) {
                val two = tokens[i + 1] + tokens[i + 2]
                if (matchesExactOrAlias(two) || two in strictGreetedExtras) return true
            }
        }
        if (tokens.size <= 2 && matchesExactOrAlias(tokens.joinToString(""))) return true
        return false
    }

    fun stripWakeGreeting(transcript: String, wakeWord: WakeWord, extraAliases: Set<String> = emptySet()): String {
        val text = transcript.trim()
        if (text.isEmpty()) return ""
        val aliasesPattern = allAliases(wakeWord, extraAliases).joinToString("|") { Regex.escape(it) }
        val leadingFull = Regex(
            "^\\s*(?:(?:hey|hi|high|hello|ok|okay|yo|हे|हाय|हेलो|ओके)[,\\s]+)?(?:$aliasesPattern)[,:.!?।\\s]*",
            RegexOption.IGNORE_CASE,
        )
        return leadingFull.replaceFirst(text, "").trim()
    }
}
