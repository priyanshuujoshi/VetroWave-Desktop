package me.priyanshu.vetrowave.desktop.voice.assistant

enum class VoiceGender(val label: String) {
    FEMALE("Female"),
    MALE("Male"),
}

enum class WakeWord(
    val displayName: String,
    val gender: VoiceGender,
    val phoneticAliases: List<String>,
    val kwsTokens: String,
) {
    VIO("Vio", VoiceGender.FEMALE, listOf("vio", "veo", "veeo", "veeoh", "vyo", "viyo", "वियो", "विओ", "वीओ"), "▁HE Y ▁VI O"),
    VIRA("Vira", VoiceGender.FEMALE, listOf("vira", "vera", "veera", "viera", "viraa", "वीरा", "विरा"), "▁HE Y ▁VI RA"),
    LUNA("Luna", VoiceGender.FEMALE, listOf("luna", "loona", "lunar", "lunas", "लूना", "ल्यूना"), "▁HE Y ▁ LU N A"),
    NOVA("Nova", VoiceGender.FEMALE, listOf("nova", "novah", "नोवा"), "▁HE Y ▁NO V A"),
    LUCA("Luca", VoiceGender.MALE, listOf("luca", "luka", "lucas", "लूका", "लुका"), "▁HE Y ▁ LU CA"),
    RIO("Rio", VoiceGender.MALE, listOf("rio", "reo", "रियो"), "▁HE Y ▁RI O"),
    KAI("Kai", VoiceGender.MALE, listOf("kai", "cai", "काई", "काय"), "▁HE Y ▁K A I"),
    NICO("Nico", VoiceGender.MALE, listOf("nico", "niko", "nikko", "nicko", "neeko", "निको", "नीको"), "▁HE Y ▁ N IC O");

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
    GERMAN("Deutsch (German)", "de"),
    ITALIAN("Italiano (Italian)", "it"),
    JAPANESE("日本語 (Japanese)", "ja"),
    KOREAN("한국어 (Korean)", "ko"),
    ARABIC("العربية (Arabic)", "ar"),
    RUSSIAN("Русский (Russian)", "ru");

    companion object {
        fun fromName(raw: String?): AssistantLanguage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

enum class AssistantButtonStyle(val label: String, val subtitle: String) {
    EXPO_ORB("Expo Glass Orb", "Luminous prismatic liquid-glass button with curved wave emblem (Default)"),
    FLUID_DOTS("Fluid Dots", "Soft orbiting liquid-glass dots"),
    WAVE("Siri Wave", "Multi-strand animated chromatic waveform");

    companion object {
        fun fromName(raw: String?): AssistantButtonStyle = when (raw?.uppercase()) {
            "MIC_WAVE", "EXPO_ORB" -> EXPO_ORB
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPO_ORB
        }
    }
}

enum class AssistantAnimationPreset(val label: String, val subtitle: String) {
    EXPO_SIRI("Expo Siri AI (Default)", "Bottom-weighted luminous liquid glass fill + traveling aurora perimeter glow"),
    SIRI_27("Siri 27 Fluid & Wave", "Orbiting fluid metaball dots morphing into spectral wave ribbons"),
    IOS9_WAVE("iOS 9 Multi-Wave", "Classic symmetric attenuated multi-curve SiriWave envelopes");

    companion object {
        fun fromName(raw: String?): AssistantAnimationPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPO_SIRI
    }
}

enum class DesktopSttProvider(val label: String, val subtitle: String) {
    SMART_AUTO("Automatic", "Uses your API key if set, otherwise runs offline on your PC"),
    LOCAL_WHISPER_HOOK("Offline only", "Never sends audio or text outside your PC (Whisper / Vosk)"),
    GROQ_WHISPER("Use my API key", "Prefers your saved Groq, Gemini, or OpenAI key for fast speech understanding"),
    ;

    companion object {
        fun fromName(raw: String?): DesktopSttProvider = when (raw?.uppercase()) {
            "GROQ_WHISPER", "OPENAI_WHISPER", "GEMINI" -> GROQ_WHISPER
            "LOCAL_WHISPER_HOOK", "OFFLINE_ONLY" -> LOCAL_WHISPER_HOOK
            else -> SMART_AUTO
        }
    }
}

enum class DesktopWhisperModelTier(
    val id: String,
    val label: String,
    val sizeLabel: String,
    val filename: String,
    val downloadUrl: String,
) {
    SMALL_Q5(
        id = "small_q5",
        label = "Whisper Small Q5 · 181 MB (Recommended)",
        sizeLabel = "181 MB",
        filename = "ggml-small-q5_1.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small-q5_1.bin",
    ),
    BASE_Q5(
        id = "base_q5",
        label = "Whisper Base Q5 · 57 MB (Fast Default)",
        sizeLabel = "57 MB",
        filename = "ggml-base-q5_1.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base-q5_1.bin",
    ),
    COMPACT_TURBO(
        id = "compact_turbo",
        label = "Whisper Large-v3-Turbo Q5 · 547 MB (Heavy CPU)",
        sizeLabel = "547 MB",
        filename = "ggml-large-v3-turbo-q5_0.bin",
        downloadUrl = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-large-v3-turbo-q5_0.bin",
    );

    companion object {
        fun fromName(raw: String?): DesktopWhisperModelTier = when (raw?.lowercase()) {
            "base", "base_q5" -> BASE_Q5
            "turbo", "compact_turbo" -> COMPACT_TURBO
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.id.equals(raw, ignoreCase = true) } ?: SMALL_Q5
        }
    }
}

enum class VioVoicePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val pitch: Float,
    val rate: Float,
) {
    LUNA(
        "luna",
        "Luna (Default — Warm & Natural)",
        "Warm female voice with automatic per-language switching",
        1.00f,
        1.00f,
    ),
    VIRA(
        "vira",
        "Vira (Soft & Calm)",
        "Deep, softer female voice tuned for a warm, soothing delivery",
        0.85f,
        0.89f,
    ),
    NOVA(
        "nova",
        "Nova (Bright & Energetic)",
        "Higher, crisp & upbeat female assistant voice",
        1.18f,
        1.11f,
    ),
    ARIA(
        "aria",
        "Aria (Expressive Multilingual)",
        "Expressive online neural female voice with clear offline fallback",
        1.07f,
        1.04f,
    ),
    CUSTOM_API(
        "custom_api",
        "Custom API Voice",
        "Uses your optional ElevenLabs, OpenAI, Gemini, or Fish Audio key",
        1.00f,
        1.00f,
    );

    companion object {
        fun fromId(raw: String?): VioVoicePreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) } ?: LUNA
    }
}

enum class AssistantTtsProvider(val label: String) {
    LUNA("Luna · Warm & Natural (Default)"),
    VIRA("Vira · Soft & Calm"),
    NOVA("Nova · Bright & Energetic"),
    ARIA("Aria · Expressive Multilingual"),
    BYOK_VOICE("Custom API Voice");

    companion object {
        fun fromPreset(preset: VioVoicePreset): AssistantTtsProvider = when (preset) {
            VioVoicePreset.LUNA -> LUNA
            VioVoicePreset.VIRA -> VIRA
            VioVoicePreset.NOVA -> NOVA
            VioVoicePreset.ARIA -> ARIA
            VioVoicePreset.CUSTOM_API -> BYOK_VOICE
        }

        fun toPreset(provider: AssistantTtsProvider): VioVoicePreset = when (provider) {
            LUNA -> VioVoicePreset.LUNA
            VIRA -> VioVoicePreset.VIRA
            NOVA -> VioVoicePreset.NOVA
            ARIA -> VioVoicePreset.ARIA
            BYOK_VOICE -> VioVoicePreset.CUSTOM_API
        }

        fun fromName(raw: String?): AssistantTtsProvider = when (raw?.uppercase()) {
            "ELEVENLABS", "FISH_AUDIO", "OPENAI", "GEMINI", "BYOK_VOICE" -> BYOK_VOICE
            "FREE_NEURAL", "ARIA" -> ARIA
            "VIRA" -> VIRA
            "NOVA" -> NOVA
            else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LUNA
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

object VioVoiceCatalog {
    val openAiVoices = listOf("nova", "shimmer", "marin", "cedar", "coral", "sage", "alloy", "ash", "ballad", "echo", "verse", "onyx", "fable")
    val geminiVoices = listOf("Kore", "Aoede", "Leda", "Zephyr", "Sulafat", "Puck", "Charon", "Fenrir", "Orus", "Enceladus")

    fun defaultOpenAiForGender(gender: VoiceGender): String =
        if (gender == VoiceGender.MALE) "onyx" else "nova"
    fun defaultGeminiForGender(gender: VoiceGender): String =
        if (gender == VoiceGender.MALE) "Charon" else "Aoede"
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
    data class AdjustVolumePercent(val deltaPercent: Int) : AssistantIntent
    data object UnmuteVolume : AssistantIntent
    data class ToggleKaraoke(val enable: Boolean? = null) : AssistantIntent
    data class SetSleepTimerMinutes(val minutes: Int) : AssistantIntent
    data object SetSleepTimerAfterTrack : AssistantIntent
    data class StopAfterSongs(val count: Int) : AssistantIntent
    data object CancelSleepTimer : AssistantIntent
    data class AddToQueue(val query: String) : AssistantIntent
    data class PlayNext(val query: String) : AssistantIntent
    data object AddCurrentToQueue : AssistantIntent
    data class ToggleVideoMode(val enable: Boolean? = null) : AssistantIntent
    data object StartRadio : AssistantIntent
    data object PlayThisArtist : AssistantIntent
    data object UndoLastAction : AssistantIntent
    data class CorrectLastQuery(val correction: String) : AssistantIntent
    data object DownloadCurrent : AssistantIntent
    data class AddToPlaylist(val playlistName: String) : AssistantIntent
    data class SetRepeatMode(val mode: String) : AssistantIntent
    data object OpenLyrics : AssistantIntent
    data object CloseLyrics : AssistantIntent
    data class SetQueueOpen(val open: Boolean) : AssistantIntent
    data class SetMiniPlayerOpen(val open: Boolean) : AssistantIntent
    data class SetFullScreen(val fullScreen: Boolean) : AssistantIntent
    data object CurrentTime : AssistantIntent
    data object CurrentDate : AssistantIntent
    data class WeatherQuery(val location: String? = null) : AssistantIntent
    data object WhatIsPlaying : AssistantIntent
    data class SpeakReply(val text: String) : AssistantIntent
    data object Unknown : AssistantIntent
}

interface AssistantPlayerBridge {
    fun knownLibraryArtists(): List<String> = emptyList()
    fun getBiasingStrings(maxCount: Int = 75): List<String> = emptyList()
    suspend fun playSearch(query: String, kind: String = "song"): Result<String>
    suspend fun resolvePlayAlternatives(altQueries: List<String>, kind: String = "song"): DesktopPlayResolution =
        playSearch(altQueries.firstOrNull().orEmpty(), kind).fold(
            onSuccess = { DesktopPlayResolution.Match(it) {} },
            onFailure = { DesktopPlayResolution.Failed(it.message ?: "Not found") },
        )
    suspend fun addToQueueAlternatives(queries: List<String>): DesktopPlayResolution =
        DesktopPlayResolution.Failed("Queue unavailable")
    suspend fun playNextAlternatives(queries: List<String>): DesktopPlayResolution =
        DesktopPlayResolution.Failed("Play next unavailable")
    suspend fun addCurrentToQueue(): Result<String> =
        Result.failure(IllegalStateException("Queue unavailable"))
    suspend fun toggleVideoMode(enable: Boolean? = null): Result<String> =
        Result.failure(IllegalStateException("Video mode unavailable"))
    suspend fun startRadio(): Result<String> =
        Result.failure(IllegalStateException("Radio unavailable"))
    suspend fun unmuteVolume(): Result<String> = adjustVolumeBy(0)
    suspend fun playLikedSongs(): Result<String>
    suspend fun pause(): Boolean
    suspend fun resume(): Boolean
    suspend fun nextTrack(): Boolean
    suspend fun previousTrack(): Boolean
    suspend fun seekBySeconds(deltaSeconds: Int): Boolean
    suspend fun toggleLikeCurrent(): Result<String>
    suspend fun setShuffle(enable: Boolean?): Result<String>
    suspend fun setVolumePercent(percent: Int): Result<String>
    suspend fun adjustVolumeBy(deltaPercent: Int): Result<String>
    suspend fun setSleepTimerMinutes(minutes: Int): Result<String>
    suspend fun setSleepTimerAfterTrack(): Result<String>
    suspend fun stopAfterSongs(count: Int): Result<String> =
        if (count <= 1) setSleepTimerAfterTrack() else setSleepTimerMinutes(count * 4)
    suspend fun cancelSleepTimer(): Result<String>
    suspend fun playThisArtist(): Result<String> = Result.failure(IllegalStateException("No current artist"))
    suspend fun undoLastAction(): Result<String> = Result.failure(IllegalStateException("Nothing to undo"))
    fun canUndo(): Boolean = false
    suspend fun addToPlaylist(playlistName: String): Result<String>
    suspend fun setRepeatMode(mode: String): Result<String>
    suspend fun openLyrics(): Boolean
    suspend fun closeLyrics(): Boolean = false
    suspend fun setQueueOpen(open: Boolean): Boolean = false
    suspend fun setMiniPlayerOpen(open: Boolean): Boolean = false
    suspend fun setFullScreen(enable: Boolean): Result<String> = Result.failure(IllegalStateException("Full screen unavailable"))
    suspend fun setMiniPlayerMode(open: Boolean): Result<String> =
        if (setMiniPlayerOpen(open)) Result.success(if (open) "Opened mini player" else "Back to main window")
        else Result.failure(IllegalStateException("Mini player unavailable"))
    fun isPlaying(): Boolean
    fun currentTrackSummary(): String?
    fun listenerName(): String?
    fun currentVolume(): Float
    fun setTemporaryDuckVolume(scale: Float?)
}

data class AssistantSongChoice(
    val title: String,
    val artist: String,
    val videoId: String = "",
)

data class DesktopAssistantUiState(
    val betaEnabled: Boolean = false,
    val wakeWord: WakeWord = WakeWord.VIO,
    val handsFreeEnabled: Boolean = false,
    val keepListeningMinimized: Boolean = false,
    val micMuted: Boolean = false,
    val yieldMicToOtherApps: Boolean = true,
    val continuousConversation: Boolean = true,
    val windowFocused: Boolean = false,
    val windowVisible: Boolean = true,
    val buttonStyle: AssistantButtonStyle = AssistantButtonStyle.EXPO_ORB,
    val animationPreset: AssistantAnimationPreset = AssistantAnimationPreset.EXPO_SIRI,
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
    val voiceGender: VoiceGender = VoiceGender.FEMALE,
    val voicePreset: VioVoicePreset = VioVoicePreset.LUNA,
    val ttsProvider: AssistantTtsProvider = AssistantTtsProvider.LUNA,
    val llmFallbackEnabled: Boolean = true,
    val autoSleepEnabled: Boolean = false,
    val handsFreeAsleep: Boolean = false,
    val kwsBoostScore: Float = 3.10f,
    val kwsThreshold: Float = 0.058f,
    val songChoices: List<AssistantSongChoice> = emptyList(),
    val canUndo: Boolean = false,
) {
    val activeGlowVisible: Boolean
        get() = overlayVisible || phase == AssistantPhase.LISTENING ||
            phase == AssistantPhase.TRANSCRIBING ||
            phase == AssistantPhase.THINKING ||
            phase == AssistantPhase.CONFIRMED
}

object WakeWordMatcher {
    private val punctuationRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val greetingPrefixes = setOf("hey", "हे")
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

    private val commonChatterRejects = setOf(
        "the", "a", "an", "that", "this", "there", "here", "what", "when", "where", "who", "why", "how",
        "are", "you", "your", "i", "am", "is", "was", "were", "will", "would", "can", "could", "have", "has",
        "yes", "yeah", "yea", "nah", "nope", "not", "just", "only", "very", "well", "good", "bad", "fine",
        "vo", "woh", "wo", "kya", "hai", "hain", "tha", "thi", "the", "ho", "haan", "nahi", "na", "ka", "ke", "ki",
        "se", "ko", "me", "mein", "par", "pe", "aur", "bhi", "toh", "to", "ab", "abhi", "kar", "karo", "raha",
        "talking", "saying", "speaking", "hello", "sorry", "thanks", "thank", "please", "bro", "dude", "man",
    )

    fun isPlausibleLearnedAlias(token: String, wakeWord: WakeWord): Boolean {
        val tok = token.trim().lowercase().replace(punctuationRegex, "")
        if (tok.length !in 3..14) return false
        if (tok in commonChatterRejects || tok in lyricConfusableWords || tok in calibrationStopWords || tok in greetingPrefixes) {
            return false
        }
        val exact = wakeWord.displayName.lowercase()
        if (tok == exact) return false
        if (tok in wakeWord.phoneticAliases) return true
        val tokSkel = phoneticSkeleton(tok)
        val exactSkel = phoneticSkeleton(exact)
        if (tokSkel == exactSkel) return true
        val firstMatch = tok.first() == exact.first() ||
            (exact.startsWith("v") && (tok.startsWith("b") || tok.startsWith("f") || tok.startsWith("w"))) ||
            (exact.startsWith("k") && tok.startsWith("c"))
        return firstMatch && editDistanceOneOrZero(tok, exact, minLen = 3)
    }

    private fun allAliases(wakeWord: WakeWord, extraAliases: Set<String>): List<String> =
        if (extraAliases.isEmpty()) wakeWord.phoneticAliases else (wakeWord.phoneticAliases + extraAliases.filter { isPlausibleLearnedAlias(it, wakeWord) }).distinct()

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
            if (isPlausibleLearnedAlias(tok, wakeWord)) out += tok
        }
        return out
    }

    private fun editDistanceOneOrZero(a: String, b: String, minLen: Int = 4): Boolean {
        if (a == b) return true
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1 || minOf(la, lb) < minLen) return false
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
        val tokens = clean.split(" ").filter { it.isNotBlank() }
        if (tokens.size < 2) return false
        val aliases = allAliases(wakeWord, extraAliases)
        for (i in 0 until (tokens.size - 1)) {
            if (tokens[i] in greetingPrefixes && (tokens[i + 1] in aliases || editDistanceOneOrZero(tokens[i + 1], wakeWord.displayName.lowercase()))) return true
        }
        val fused = (greetingPrefixes + "he").flatMap { p -> aliases.map { a -> "$p$a" } }.toSet()
        return tokens.first() in fused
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
        if (tokens.size > 6) return false
        if (!strictMusicMode && tokens.size > 5) return false
        val exactName = wakeWord.displayName.lowercase()
        val aliases = allAliases(wakeWord, extraAliases)
        val exactSkel = phoneticSkeleton(exactName)
        val strictGreetedExtras: Set<String> = when (wakeWord) {
            WakeWord.VIO -> setOf("vyo", "veo", "veeo", "viyo", "veeoh")
            WakeWord.VIRA -> setOf("vera", "veera", "viera", "viraa")
            WakeWord.LUNA -> setOf("loona", "lunas", "luna's")
            WakeWord.NOVA -> setOf("novah", "nova's")
            WakeWord.LUCA -> setOf("luka", "lucas", "luka's", "luca's")
            WakeWord.RIO -> setOf("reo", "riyo", "rio's")
            WakeWord.KAI -> setOf("kye", "cai", "kai's")
            WakeWord.NICO -> setOf("niko", "nikko", "nicko", "neeko", "nico's")
        }

        fun matchesExactOrAlias(tok: String): Boolean {
            if (tok in commonChatterRejects) return false
            if (tok == exactName || (tok in extraAliases && isPlausibleLearnedAlias(tok, wakeWord))) return true
            if (strictMusicMode && tok in lyricConfusableWords) return false
            return tok in aliases
        }

        fun matchesGreetedToken(tok: String): Boolean {
            if (tok in commonChatterRejects) return false
            if (tok == exactName || (tok in extraAliases && isPlausibleLearnedAlias(tok, wakeWord)) || tok in strictGreetedExtras) return true
            if (strictMusicMode || tokens.size >= 4) return false
            if (tok in aliases) return true
            if (tok !in lyricConfusableWords && editDistanceOneOrZero(tok, exactName)) return true
            return tok.length >= 3 && tok !in lyricConfusableWords && phoneticSkeleton(tok) == exactSkel
        }

        // Strictly require "Hey [WakeName]" or fused "Hevio"/"Heyvio" (never "Hi", never bare single words).
        val fusedGreetedSet: Set<String> = (greetingPrefixes + "he").flatMap { p ->
            (aliases + exactName).map { a -> "$p$a" }
        }.toSet() + setOfNotNull(if (wakeWord == WakeWord.VIO) "hevio" else null)
        val scanLimit = if (strictMusicMode) (tokens.size - 1) else minOf(tokens.size - 1, 3)
        for (i in 0 until scanLimit) {
            if (tokens[i] in greetingPrefixes && matchesGreetedToken(tokens[i + 1])) return true
            val joined = tokens[i] + tokens[i + 1]
            if (tokens[i] in greetingPrefixes && (joined in strictGreetedExtras || matchesExactOrAlias(joined))) return true
            if (i + 2 < tokens.size && tokens[i] in greetingPrefixes) {
                val two = tokens[i + 1] + tokens[i + 2]
                if (matchesExactOrAlias(two) || two in strictGreetedExtras) return true
            }
        }
        val checkLimit = if (strictMusicMode) tokens.size else minOf(tokens.size, 3)
        for (i in 0 until checkLimit) {
            if (tokens[i] in fusedGreetedSet) return true
        }
        if (tokens.size == 2 && (tokens[0] + tokens[1]) in fusedGreetedSet) return true
        return false
    }

    fun stripWakeGreeting(transcript: String, wakeWord: WakeWord, extraAliases: Set<String> = emptySet()): String {
        val text = transcript.trim()
        if (text.isEmpty()) return ""
        val aliasesPattern = allAliases(wakeWord, extraAliases).joinToString("|") { Regex.escape(it) }
        val leadingFull = Regex(
            "^\\s*(?:(?:hey|hi|he|hay|a|the|हे)[,\\s]+){0,2}(?:$aliasesPattern)[,:.!?।\\s]*",
            RegexOption.IGNORE_CASE,
        )
        return leadingFull.replaceFirst(text, "").trim()
    }
}
