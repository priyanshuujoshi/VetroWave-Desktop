package me.priyanshu.vetrowave.desktop.voice.assistant

import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import me.priyanshu.vetrowave.desktop.state.MainRightDrawer
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class PersistedDesktopVioConfig(
    val betaEnabled: Boolean = false,
    val wakeWord: String = WakeWord.VIO.name,
    val handsFreeEnabled: Boolean = false,
    val handsFreeResetV1Done: Boolean = false,
    val saveDebugCommandWav: Boolean = false,
    val selectedLanguages: Set<String> = setOf("en"),
    /** Legacy migration-only field; parallel selected-language engines replaced primaryLanguage selection. */
    val primaryLanguage: String = "",
    val keepListeningMinimized: Boolean = false,
    val micMuted: Boolean = false,
    val yieldMicToOtherApps: Boolean = true,
    val continuousConversation: Boolean = true,
    val buttonStyle: String = AssistantButtonStyle.EXPO_ORB.name,
    val animationPreset: String = AssistantAnimationPreset.EXPO_SIRI.name,
    val sttProvider: String = DesktopSttProvider.SMART_AUTO.name,
    val desktopWhisperTier: String = DesktopWhisperModelTier.SMALL_Q5.name,
    val speechLanguage: String = AssistantLanguage.AUTO.name,
    val localWhisperBinaryPath: String = "",
    val localWhisperModelPath: String = "",
    val speakResponses: Boolean = true,
    val wakeAckEnabled: Boolean = true,
    val bargeInEnabled: Boolean = true,
    val voiceGender: String = VoiceGender.FEMALE.name,
    val voicePreset: String = VioVoicePreset.LUNA.id,
    val ttsProvider: String = AssistantTtsProvider.LUNA.name,
    val byokTtsService: String = ByokTtsService.OPENAI.name,
    val openAiVoice: String = "",
    val geminiVoice: String = "",
    val windowsSapiVoice: String = "",
    val voicePace: Float = 1.0f,
    val llmFallbackEnabled: Boolean = true,
    val autoSleepEnabled: Boolean = false,
    val kwsBoostScore: Float = 3.10f,
    val kwsThreshold: Float = 0.058f,
    val onboardingDone: Boolean = false,
    val calibratedRmsFloor: Float = 0f,
    val selectedMicName: String = "",
    val globalHotkey: String = "CTRL+ALT+V",
    val globalHotkeyEnabled: Boolean = true,
    val echoCancellationEnabled: Boolean = true,
    val onlyMyVoiceEnabled: Boolean = false,
    val useWhisperForHindi: Boolean = false,
    val vadSilenceMs: Int = 1250,
    val startWithWindows: Boolean = false,
    val pauseOnOtherMicApp: Boolean = false,
    val customShortcuts: Map<String, String> = emptyMap(),
    val learnedAliasesByWake: Map<String, List<String>> = emptyMap(),
    val learnedSongCorrections: Map<String, String> = emptyMap(),
)

@Serializable
private data class DesktopVioSecrets(
    val groqKey: String = "",
    val geminiKey: String = "",
    val openAiKey: String = "",
    val ttsKey: String = "",
)

data class DesktopWhisperDownloadStatus(
    val binaryInstalled: Boolean = false,
    val installedTiers: Set<String> = emptySet(),
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val detail: String? = null,
    val supertonicInstalled: Boolean = false,
    val kokoroInstalled: Boolean = false,
    val ttsDownloading: Boolean = false,
    val ttsProgress: Float = 0f,
    val ttsDetail: String? = null,
    val localLlmInstalled: Boolean = false,
    val ollamaModel: String? = null,
    val llmDownloading: Boolean = false,
    val llmProgress: Float = 0f,
    val llmDetail: String? = null,
)

/**
 * Encrypted local AES-256-GCM BYOK store (`~/.vetrowave/desktop-vio-secrets.dat`) paired with
 * plain feature settings (`desktop-vio-settings.json`) and redacted debug log output.
 */
object DesktopAssistantSettings {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val settingsFile = File(DesktopSettings.homeDir, "desktop-vio-settings.json")
    private val secretsFile = File(DesktopSettings.homeDir, "desktop-vio-secrets.dat")

    private var config: PersistedDesktopVioConfig = loadConfig()
    private var secrets: DesktopVioSecrets = loadSecrets()

    val betaEnabled = MutableStateFlow(config.betaEnabled)
    val wakeWord = MutableStateFlow(WakeWord.fromName(config.wakeWord))
    val handsFreeEnabled = MutableStateFlow(config.handsFreeEnabled)
    val saveDebugCommandWav = MutableStateFlow(config.saveDebugCommandWav)
    @Volatile var lastTurnEngine: String = "none"
    @Volatile var lastTurnTranscript: String = ""
    @Volatile var lastTurnIntent: String = ""
    @Volatile var lastTurnEndToActionMs: Long = -1L
    val keepListeningMinimized = MutableStateFlow(config.keepListeningMinimized)
    val micMuted = MutableStateFlow(config.micMuted)
    val yieldMicToOtherApps = MutableStateFlow(config.yieldMicToOtherApps)
    val continuousConversation = MutableStateFlow(config.continuousConversation)
    val buttonStyle = MutableStateFlow(AssistantButtonStyle.fromName(config.buttonStyle))
    val animationPreset = MutableStateFlow(AssistantAnimationPreset.fromName(config.animationPreset))
    val sttProvider = MutableStateFlow(DesktopSttProvider.fromName(config.sttProvider))
    val desktopWhisperTier = MutableStateFlow(
        DesktopWhisperModelTier.fromName(config.desktopWhisperTier).let { tier ->
            // Prevent old saved COMPACT_TURBO (35s+ CPU stall) from blocking fast PC dual-pass STT
            if (tier == DesktopWhisperModelTier.COMPACT_TURBO && !File(config.localWhisperModelPath).name.contains("turbo", true)) {
                DesktopWhisperModelTier.SMALL_Q5
            } else tier
        },
    )
    val speechLanguage = MutableStateFlow(AssistantLanguage.fromName(config.speechLanguage))
    val localWhisperBinaryPath = MutableStateFlow(config.localWhisperBinaryPath)
    val localWhisperModelPath = MutableStateFlow(config.localWhisperModelPath)
    val speakResponses = MutableStateFlow(config.speakResponses)
    val wakeAckEnabled = MutableStateFlow(config.wakeAckEnabled)
    val bargeInEnabled = MutableStateFlow(config.bargeInEnabled)
    val voiceGender = MutableStateFlow(
        VoiceGender.entries.firstOrNull { it.name.equals(config.voiceGender, ignoreCase = true) } ?: VoiceGender.FEMALE,
    )
    private val initialPreset = run {
        if (config.voicePreset.isNotBlank() && config.voicePreset != "custom_api") {
            VioVoicePreset.fromId(config.voicePreset)
        } else {
            when (config.ttsProvider.uppercase()) {
                "BYOK_VOICE", "OPENAI", "GEMINI", "ELEVENLABS", "FISH_AUDIO" -> VioVoicePreset.CUSTOM_API
                "FREE_NEURAL", "ARIA" -> VioVoicePreset.ARIA
                "VIRA" -> VioVoicePreset.VIRA
                "NOVA" -> VioVoicePreset.NOVA
                else -> VioVoicePreset.fromId(config.voicePreset)
            }
        }
    }
    val voicePreset = MutableStateFlow(initialPreset)
    val ttsProvider = MutableStateFlow(AssistantTtsProvider.fromPreset(initialPreset))
    val byokTtsService = MutableStateFlow(ByokTtsService.fromName(config.byokTtsService))
    val openAiVoice = MutableStateFlow(config.openAiVoice)
    val geminiVoice = MutableStateFlow(config.geminiVoice)
    val windowsSapiVoice = MutableStateFlow(config.windowsSapiVoice)
    val voicePace = MutableStateFlow(config.voicePace)
    val llmFallbackEnabled = MutableStateFlow(config.llmFallbackEnabled)
    val autoSleepEnabled = MutableStateFlow(config.autoSleepEnabled)
    val handsFreeAsleep = MutableStateFlow(false)
    val kwsBoostScore = MutableStateFlow(config.kwsBoostScore.coerceIn(1.8f, 3.8f))
    val kwsThreshold = MutableStateFlow(config.kwsThreshold.coerceIn(0.035f, 0.25f))
    val onboardingDone = MutableStateFlow(config.onboardingDone)
    val calibratedRmsFloor = MutableStateFlow(config.calibratedRmsFloor.coerceIn(0f, 420f))
    val selectedMicName = MutableStateFlow(config.selectedMicName)
    val selectedLanguages = MutableStateFlow(config.selectedLanguages.ifEmpty { setOf("en") })
    val primaryLanguage = MutableStateFlow(config.primaryLanguage.ifBlank { "en" })
    val globalHotkey = MutableStateFlow(
        config.globalHotkey.let { if (it.isBlank() || it.equals("LONG_CTRL", true)) "CTRL+ALT+V" else it },
    )
    val globalHotkeyEnabled = MutableStateFlow(config.globalHotkeyEnabled)
    val echoCancellationEnabled = MutableStateFlow(config.echoCancellationEnabled)
    val onlyMyVoiceEnabled = MutableStateFlow(config.onlyMyVoiceEnabled)
    val useWhisperForHindi = MutableStateFlow(config.useWhisperForHindi)
    val vadSilenceMs = MutableStateFlow(config.vadSilenceMs.coerceIn(700, 2600))
    val startWithWindows = MutableStateFlow(config.startWithWindows)
    val pauseOnOtherMicApp = MutableStateFlow(config.pauseOnOtherMicApp)
    val customShortcuts = MutableStateFlow(config.customShortcuts)
    val learnedAliasesByWake = MutableStateFlow(config.learnedAliasesByWake)
    val learnedSongCorrections = MutableStateFlow(config.learnedSongCorrections)

    val groqKey = MutableStateFlow(secrets.groqKey)
    val geminiKey = MutableStateFlow(secrets.geminiKey)
    val openAiKey = MutableStateFlow(secrets.openAiKey)
    val ttsKey = MutableStateFlow(secrets.ttsKey)

    private val _whisperStatus = MutableStateFlow(DesktopWhisperDownloadStatus())
    val whisperStatus: StateFlow<DesktopWhisperDownloadStatus> = _whisperStatus.asStateFlow()

    fun updateWhisperStatus(mut: (DesktopWhisperDownloadStatus) -> DesktopWhisperDownloadStatus) {
        _whisperStatus.value = mut(_whisperStatus.value)
    }

    private val logs = ArrayDeque<String>()
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    fun setBetaEnabled(on: Boolean) {
        betaEnabled.value = on; saveConfig { it.copy(betaEnabled = on) }
    }

    fun setWakeWord(word: WakeWord) {
        wakeWord.value = word; saveConfig { it.copy(wakeWord = word.name) }
    }

    fun setHandsFreeEnabled(on: Boolean) {
        handsFreeEnabled.value = on; saveConfig { it.copy(handsFreeEnabled = on) }
    }

    fun setKeepListeningMinimized(on: Boolean) {
        keepListeningMinimized.value = on; saveConfig { it.copy(keepListeningMinimized = on) }
    }

    fun setMicMuted(muted: Boolean) {
        micMuted.value = muted; saveConfig { it.copy(micMuted = muted) }
    }

    fun setYieldMicToOtherApps(on: Boolean) {
        yieldMicToOtherApps.value = on; saveConfig { it.copy(yieldMicToOtherApps = on) }
    }

    fun setContinuousConversation(on: Boolean) {
        continuousConversation.value = on; saveConfig { it.copy(continuousConversation = on) }
    }

    fun setButtonStyle(style: AssistantButtonStyle) {
        buttonStyle.value = style; saveConfig { it.copy(buttonStyle = style.name) }
    }

    fun setAnimationPreset(preset: AssistantAnimationPreset) {
        animationPreset.value = preset; saveConfig { it.copy(animationPreset = preset.name) }
    }

    fun setSttProvider(provider: DesktopSttProvider) {
        sttProvider.value = provider; saveConfig { it.copy(sttProvider = provider.name) }
    }

    fun setDesktopWhisperTier(tier: DesktopWhisperModelTier) {
        desktopWhisperTier.value = tier; saveConfig { it.copy(desktopWhisperTier = tier.name) }
    }

    fun setSpeechLanguage(lang: AssistantLanguage) {
        speechLanguage.value = lang; saveConfig { it.copy(speechLanguage = lang.name) }
    }

    fun setLocalWhisperPaths(binaryPath: String, modelPath: String) {
        localWhisperBinaryPath.value = binaryPath.trim()
        localWhisperModelPath.value = modelPath.trim()
        saveConfig { it.copy(localWhisperBinaryPath = binaryPath.trim(), localWhisperModelPath = modelPath.trim()) }
    }

    fun setSpeakResponses(on: Boolean) {
        speakResponses.value = on; saveConfig { it.copy(speakResponses = on) }
    }

    fun setWakeAckEnabled(on: Boolean) {
        wakeAckEnabled.value = on; saveConfig { it.copy(wakeAckEnabled = on) }
    }

    fun setBargeInEnabled(on: Boolean) {
        bargeInEnabled.value = on; saveConfig { it.copy(bargeInEnabled = on) }
    }

    fun setVoiceGender(gender: VoiceGender) {
        voiceGender.value = gender; saveConfig { it.copy(voiceGender = gender.name) }
    }

    fun setAutoSleepEnabled(on: Boolean) {
        autoSleepEnabled.value = on; if (!on) handsFreeAsleep.value = false
        saveConfig { it.copy(autoSleepEnabled = on) }
    }

    fun setHandsFreeAsleep(asleep: Boolean) {
        handsFreeAsleep.value = asleep
    }

    fun setKwsBoostScore(score: Float) {
        val c = score.coerceIn(1.8f, 3.8f)
        kwsBoostScore.value = c; saveConfig { it.copy(kwsBoostScore = c) }
    }

    fun setKwsThreshold(thresh: Float) {
        val c = thresh.coerceIn(0.035f, 0.25f)
        kwsThreshold.value = c; saveConfig { it.copy(kwsThreshold = c) }
    }

    fun setSelectedMicName(name: String) {
        val clean = name.trim()
        selectedMicName.value = clean
        saveConfig { it.copy(selectedMicName = clean) }
    }

    fun setGlobalHotkey(combo: String) {
        val clean = combo.trim().uppercase(Locale.ROOT).ifBlank { "CTRL+ALT+V" }
        globalHotkey.value = clean
        saveConfig { it.copy(globalHotkey = clean) }
    }

    fun setGlobalHotkeyEnabled(on: Boolean) {
        globalHotkeyEnabled.value = on
        saveConfig { it.copy(globalHotkeyEnabled = on) }
    }

    fun setEchoCancellationEnabled(on: Boolean) {
        echoCancellationEnabled.value = on
        saveConfig { it.copy(echoCancellationEnabled = on) }
    }

    fun setOnlyMyVoiceEnabled(on: Boolean) {
        onlyMyVoiceEnabled.value = on
        saveConfig { it.copy(onlyMyVoiceEnabled = on) }
    }

    fun setUseWhisperForHindi(on: Boolean) {
        useWhisperForHindi.value = on
        saveConfig { it.copy(useWhisperForHindi = on) }
    }

    fun setVadSilenceMs(ms: Int) {
        val c = ms.coerceIn(700, 2600)
        vadSilenceMs.value = c
        saveConfig { it.copy(vadSilenceMs = c) }
    }

    fun setStartWithWindows(on: Boolean) {
        startWithWindows.value = on
        saveConfig { it.copy(startWithWindows = on) }
        applyWindowsStartupRegistry(on)
    }

    fun setPauseOnOtherMicApp(on: Boolean) {
        pauseOnOtherMicApp.value = on
        saveConfig { it.copy(pauseOnOtherMicApp = on) }
    }

    fun saveCustomShortcut(phrase: String, playlistName: String, volumePercent: Int?) {
        val key = phrase.trim().lowercase()
        if (key.isBlank() || playlistName.isBlank()) return
        val valStr = if (volumePercent != null) "${playlistName.trim()}|${volumePercent.coerceIn(0, 100)}" else playlistName.trim()
        val next = customShortcuts.value.toMutableMap().apply { put(key, valStr) }
        customShortcuts.value = next
        saveConfig { it.copy(customShortcuts = next) }
    }

    fun removeCustomShortcut(phrase: String) {
        val key = phrase.trim().lowercase()
        val next = customShortcuts.value.toMutableMap().apply { remove(key) }
        customShortcuts.value = next
        saveConfig { it.copy(customShortcuts = next) }
    }

    private fun applyWindowsStartupRegistry(enabled: Boolean) {
        if (!System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)) return
        runCatching {
            val exe = java.lang.ProcessHandle.current().info().command().orElse("")
            if (enabled && exe.isNotBlank() && File(exe).isFile) {
                ProcessBuilder("reg", "add", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", "VetroWave", "/t", "REG_SZ", "/d", "\"$exe\"", "/f")
                    .redirectErrorStream(true).start().waitFor()
            } else {
                ProcessBuilder("reg", "delete", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run", "/v", "VetroWave", "/f")
                    .redirectErrorStream(true).start().waitFor()
            }
        }
    }

    fun recordLearnedSongCorrection(heardQuery: String, chosenLabel: String) {
        val k = DesktopFuzzySongMatcher.normalize(heardQuery)
        val v = chosenLabel.trim()
        if (k.length < 2 || v.length < 2) return
        val cur = learnedSongCorrections.value.toMutableMap()
        cur[k] = v
        val bounded = cur.entries.toList().takeLast(64).associate { it.key to it.value }
        learnedSongCorrections.value = bounded
        saveConfig { it.copy(learnedSongCorrections = bounded) }
    }

    fun findLearnedSongCorrection(heardQuery: String): String? {
        val k = DesktopFuzzySongMatcher.normalize(heardQuery)
        if (k.isBlank()) return null
        val map = learnedSongCorrections.value
        map[k]?.let { return it }
        return map.entries.firstOrNull { (stored, _) ->
            DesktopFuzzySongMatcher.levenshteinSimilarity(k, stored) >= 0.84f
        }?.value
    }

    fun setVoicePreset(preset: VioVoicePreset) {
        val mapped = AssistantTtsProvider.fromPreset(preset)
        voicePreset.value = preset
        ttsProvider.value = mapped
        saveConfig { it.copy(voicePreset = preset.id, ttsProvider = mapped.name) }
    }

    fun setTtsProvider(provider: AssistantTtsProvider) {
        setVoicePreset(AssistantTtsProvider.toPreset(provider))
    }

    fun setByokTtsService(svc: ByokTtsService) {
        byokTtsService.value = svc; saveConfig { it.copy(byokTtsService = svc.name) }
    }

    fun setOpenAiVoice(v: String) {
        openAiVoice.value = v.trim(); saveConfig { it.copy(openAiVoice = v.trim()) }
    }

    fun setGeminiVoice(v: String) {
        geminiVoice.value = v.trim(); saveConfig { it.copy(geminiVoice = v.trim()) }
    }

    fun setWindowsSapiVoice(v: String) {
        windowsSapiVoice.value = v.trim(); saveConfig { it.copy(windowsSapiVoice = v.trim()) }
    }

    fun setVoicePace(pace: Float) {
        val p = pace.coerceIn(0.8f, 1.25f)
        voicePace.value = p; saveConfig { it.copy(voicePace = p) }
    }

    fun setLlmFallbackEnabled(on: Boolean) {
        llmFallbackEnabled.value = on; saveConfig { it.copy(llmFallbackEnabled = on) }
    }

    fun setCalibrationResult(floorRms: Float) {
        onboardingDone.value = true
        calibratedRmsFloor.value = floorRms
        saveConfig { it.copy(onboardingDone = true, calibratedRmsFloor = floorRms) }
    }

    fun setOnboardingDone(done: Boolean) {
        onboardingDone.value = done; saveConfig { it.copy(onboardingDone = done) }
    }

    fun recordLearnedAlias(wakeWord: WakeWord, aliases: Collection<String>) {
        if (aliases.isEmpty()) return
        val cur = learnedAliasesByWake.value.toMutableMap()
        val merged = (cur[wakeWord.name].orEmpty() + aliases.map { it.lowercase() }).distinct().take(12)
        cur[wakeWord.name] = merged
        learnedAliasesByWake.value = cur
        saveConfig { it.copy(learnedAliasesByWake = cur) }
    }

    fun learnedAliasesFor(wakeWord: WakeWord): Set<String> =
        learnedAliasesByWake.value[wakeWord.name].orEmpty().toSet()

    fun setGroqKey(value: String) {
        groqKey.value = value.trim(); saveSecrets { it.copy(groqKey = value.trim()) }
    }

    fun setGeminiKey(value: String) {
        geminiKey.value = value.trim(); saveSecrets { it.copy(geminiKey = value.trim()) }
    }

    fun setOpenAiKey(value: String) {
        openAiKey.value = value.trim(); saveSecrets { it.copy(openAiKey = value.trim()) }
    }

    fun setTtsKey(value: String) {
        ttsKey.value = value.trim(); saveSecrets { it.copy(ttsKey = value.trim()) }
    }

    @Synchronized
    fun log(message: String) {
        logs.addLast("${timeFmt.format(Date())} | ${redact(message)}")
        while (logs.size > 120) logs.removeFirst()
    }

    fun setSelectedLanguages(codes: Set<String>) {
        val clean = codes.map { it.lowercase() }.filter { DesktopVoiceCommandsTable.specFor(it) != null }.toSet().ifEmpty { setOf("en") }
        selectedLanguages.value = clean
        saveConfig { it.copy(selectedLanguages = clean, primaryLanguage = "") }
        useWhisperForHindi.value = "hi" in clean
    }

    fun setPrimaryLanguage(code: String) {
        val c = code.lowercase()
        if (DesktopVoiceCommandsTable.specFor(c) == null) return
        val nextSet = (selectedLanguages.value + c).toSet()
        primaryLanguage.value = c
        selectedLanguages.value = nextSet
        useWhisperForHindi.value = (c == "hi")
        saveConfig { it.copy(primaryLanguage = c, selectedLanguages = nextSet, useWhisperForHindi = (c == "hi")) }
    }

    /** Logs every voice trigger (hotkey or wake), wake score, mic RMS level, and active engine. */
    fun logTrigger(source: String, wakeScore: Float?, micRms: Double, lang: String, engine: String) {
        val ws = wakeScore?.let { "%.3f".format(it) } ?: "n/a"
        log("TRIGGER source=$source wakeScore=$ws micRms=${"%.1f".format(micRms)} lang=$lang engine=$engine")
    }

    fun setSaveDebugCommandWav(on: Boolean) {
        saveDebugCommandWav.value = on
        saveConfig { it.copy(saveDebugCommandWav = on) }
    }

    fun recordTurnSummary(engine: String, transcript: String, intent: String, endToActionMs: Long) {
        lastTurnEngine = engine
        lastTurnTranscript = transcript
        lastTurnIntent = intent
        lastTurnEndToActionMs = endToActionMs
    }

    /** Debug-only: saves the last command audio as WAV locally ONLY when `saveDebugCommandWav` is ON (off by default). */
    fun saveDebugLastCommandWav(wavBytes: ByteArray) {
        if (!saveDebugCommandWav.value || wavBytes.size < 44) return
        runCatching {
            val out = File(DesktopWhisperManager.vioDir(), "debug_last_command.wav")
            out.parentFile?.mkdirs()
            out.writeBytes(wavBytes)
        }
    }

    @Synchronized
    fun buildRedactedDebugLog(): String = buildString {
        appendLine("=== VetroWave Desktop Vio (Beta) Debug Log ===")
        appendLine("beta=${betaEnabled.value}, wake=${wakeWord.value.displayName}, selectedLangs=${selectedLanguages.value.joinToString(",")}, stt=${sttProvider.value}, tts=${ttsProvider.value}")
        appendLine("lastTurn=engine=$lastTurnEngine transcript='${redact(lastTurnTranscript)}' intent=$lastTurnIntent endToActionMs=${lastTurnEndToActionMs}ms")
        appendLine("mic='${DesktopAudioInputService.activeDeviceName.value.ifBlank { selectedMicName.value.ifBlank { "auto" } }}' rate=${DesktopAudioInputService.activeCaptureRate.value}Hz aec=${echoCancellationEnabled.value}(${DesktopAudioInputService.echoCanceller.activeLoopbackSource()}) hotkey=${if (globalHotkeyEnabled.value) globalHotkey.value else "off"} onlyMyVoice=${onlyMyVoiceEnabled.value} hindiWhisper=${useWhisperForHindi.value}")
        appendLine("handsFree=${handsFreeEnabled.value}, groq=${if (groqKey.value.isBlank()) "unset" else "set"}, gemini=${if (geminiKey.value.isBlank()) "unset" else "set"}, openai=${if (openAiKey.value.isBlank()) "unset" else "set"}")
        appendLine("--- Events ---")
        logs.forEach { appendLine(it) }
    }

    internal fun redact(input: String): String {
        var s = input
        listOf(groqKey.value, geminiKey.value, openAiKey.value, ttsKey.value).filter { it.length >= 6 }.forEach {
            s = s.replace(it, "[REDACTED_KEY]")
        }
        s = s.replace(Regex("\\b(gsk_|sk-|AIza|xi-)[A-Za-z0-9_\\-]{8,}\\b"), "[REDACTED_TOKEN]")
        s = s.replace(Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-]{8,}"), "Bearer [REDACTED_TOKEN]")
        s = s.replace(Regex("(?i)[A-Z]:\\\\Users\\\\[^\\\\\\s]+"), "C:\\Users\\[USER]")
        s = s.replace(Regex("/Users/[^/\\s]+"), "/Users/[USER]")
        s = s.replace(Regex("/home/[^/\\s]+"), "/home/[USER]")
        return s
    }

    @Synchronized
    private fun saveConfig(mut: (PersistedDesktopVioConfig) -> PersistedDesktopVioConfig) {
        config = mut(config)
        runCatching { settingsFile.writeText(json.encodeToString(config)) }
    }

    private fun loadConfig(): PersistedDesktopVioConfig {
        val loaded = runCatching {
            if (settingsFile.isFile) json.decodeFromString<PersistedDesktopVioConfig>(settingsFile.readText())
            else PersistedDesktopVioConfig()
        }.getOrDefault(PersistedDesktopVioConfig())
        var migrated = loaded
        var dirty = false
        // One-time migration: reset hands-free OFF once so accidental wake triggers stop immediately.
        if (!migrated.handsFreeResetV1Done) {
            migrated = migrated.copy(handsFreeEnabled = false, handsFreeResetV1Done = true)
            dirty = true
        }
        // Safe migration: remove legacy primaryLanguage setting while preserving the language in selectedLanguages.
        if (migrated.primaryLanguage.isNotBlank()) {
            val merged = (migrated.selectedLanguages + migrated.primaryLanguage.lowercase())
                .filter { DesktopVoiceCommandsTable.specFor(it) != null }
                .toSet()
                .ifEmpty { setOf("en") }
            migrated = migrated.copy(selectedLanguages = merged, primaryLanguage = "")
            dirty = true
        }
        // Replace deprecated "hold Ctrl" hotkey with safe Ctrl+Alt+V combo.
        if (migrated.globalHotkey.isBlank() || migrated.globalHotkey.equals("LONG_CTRL", true)) {
            migrated = migrated.copy(globalHotkey = "CTRL+ALT+V")
            dirty = true
        }
        if (dirty) {
            runCatching { settingsFile.writeText(json.encodeToString(migrated)) }
        }
        return migrated
    }

    private fun deriveMachineKey(): SecretKeySpec {
        val seed = "${System.getProperty("user.name")}|${System.getProperty("user.home")}|VetroWaveVioBeta".toByteArray(StandardCharsets.UTF_8)
        val hash = MessageDigest.getInstance("SHA-256").digest(seed)
        return SecretKeySpec(hash, "AES")
    }

    @Synchronized
    private fun saveSecrets(mut: (DesktopVioSecrets) -> DesktopVioSecrets) {
        secrets = mut(secrets)
        runCatching {
            val plain = json.encodeToString(secrets).toByteArray(StandardCharsets.UTF_8)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, deriveMachineKey())
            val iv = cipher.iv
            val enc = cipher.doFinal(plain)
            val payload = ByteArray(iv.size + enc.size)
            System.arraycopy(iv, 0, payload, 0, iv.size)
            System.arraycopy(enc, 0, payload, iv.size, enc.size)
            secretsFile.writeText(Base64.getEncoder().encodeToString(payload))
        }
    }

    private fun loadSecrets(): DesktopVioSecrets =
        runCatching {
            if (!secretsFile.isFile) return DesktopVioSecrets()
            val payload = Base64.getDecoder().decode(secretsFile.readText().trim())
            if (payload.size <= 12) return DesktopVioSecrets()
            val iv = payload.copyOfRange(0, 12)
            val enc = payload.copyOfRange(12, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveMachineKey(), GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(enc), StandardCharsets.UTF_8)
            json.decodeFromString<DesktopVioSecrets>(plain)
        }.getOrDefault(DesktopVioSecrets())
}

sealed interface DesktopPlayResolution {
    data class Match(val label: String, val startPlayback: suspend () -> Unit) : DesktopPlayResolution
    data class NeedsChoice(val candidates: List<Pair<AssistantSongChoice, suspend () -> Unit>>) : DesktopPlayResolution
    data class Failed(val message: String) : DesktopPlayResolution
}

class DesktopAssistantBridge(
    private val controller: DesktopAppController,
) : AssistantPlayerBridge {
    private var preDuckVolume: Float? = null

    override fun knownLibraryArtists(): List<String> = buildList {
        controller.currentSong.value?.artist?.takeIf { it.isNotBlank() }?.let(::add)
        controller.queue.value.forEach { if (it.artist.isNotBlank()) add(it.artist) }
        (controller.libraryState.value as? UiState.Success)?.data?.likedSongs?.forEach {
            if (it.artist.isNotBlank()) add(it.artist)
        }
    }.distinct().take(60)

    override fun getBiasingStrings(maxCount: Int): List<String> = buildList {
        controller.currentSong.value?.let { s ->
            if (s.title.isNotBlank()) add(DesktopIntentResolver.conciseSongTitle(s.title))
            if (s.artist.isNotBlank()) add(s.artist)
        }
        controller.queue.value.forEach { s ->
            if (s.title.isNotBlank()) add(DesktopIntentResolver.conciseSongTitle(s.title))
            if (s.artist.isNotBlank()) add(s.artist)
        }
        (controller.libraryState.value as? UiState.Success)?.data?.likedSongs?.forEach { s ->
            if (s.title.isNotBlank()) add(DesktopIntentResolver.conciseSongTitle(s.title))
            if (s.artist.isNotBlank()) add(s.artist)
        }
    }.map { it.trim() }.filter { it.length in 2..48 }.distinct().take(maxCount)

    override suspend fun resolvePlayAlternatives(altQueries: List<String>, kind: String): DesktopPlayResolution {
        val cleanAlts = altQueries.map {
            it.trim().replace(Regex("^(?:by|of|from)\\s+", RegexOption.IGNORE_CASE), "").trim()
        }.filter { it.isNotBlank() }.distinct()
        val primary = cleanAlts.firstOrNull() ?: return DesktopPlayResolution.Failed("Say a song name")
        val learnedTarget = cleanAlts.firstNotNullOfOrNull { DesktopAssistantSettings.findLearnedSongCorrection(it) }
        if (kind != "song") {
            val res = playSearch(primary, kind)
            return res.fold(
                onSuccess = { label -> DesktopPlayResolution.Match(label) {} },
                onFailure = { err -> DesktopPlayResolution.Failed(err.message ?: "Couldn't find $primary") },
            )
        }
        val likedSongs = (controller.libraryState.value as? UiState.Success)?.data?.likedSongs.orEmpty()
        val fullQueries = buildList {
            addAll(DesktopYtTopPicker.expandFullQueries(cleanAlts))
            if (!learnedTarget.isNullOrBlank()) add(learnedTarget)
        }.distinct().take(6)

        suspend fun searchBatch(queries: List<String>): List<Pair<String, List<com.music.bitchord.data.model.Song>>> =
            withContext(Dispatchers.IO) {
                coroutineScope {
                    queries.map { q ->
                        async {
                            val rows = YtMusicRepository.searchPage(q, SearchFilter.SONGS, anonymous = true).getOrNull()?.rows.orEmpty()
                            val songs = rows.mapNotNull { row ->
                                (row as? SearchResult.TopTrack)?.song ?: (row as? SearchResult.Track)?.song
                            }.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
                            q to songs
                        }
                    }.awaitAll()
                }
            }

        // Pass 1: Search FULL queries first (never drop leading words unless full queries find NO match!).
        val fullResults = searchBatch(fullQueries)
        fullResults.forEach { (q, songs) ->
            DesktopAssistantSettings.log("YT_SEARCH query='$q' fetched=${songs.size} top5=[${DesktopYtTopPicker.formatTop5Log(songs)}]")
        }
        val fullMatch = DesktopYtTopPicker.pickBestAcrossParallelSearches(fullResults, likedSongs = likedSongs)
        if (fullMatch != null) {
            DesktopAssistantSettings.log(
                "PICK winner_query='${fullMatch.query}' picked='${fullMatch.song.title} - ${fullMatch.song.artist}' why='${fullMatch.reason}'",
            )
            return DesktopPlayResolution.Match(DesktopIntentResolver.formatSongWithArtist(fullMatch.song.title, fullMatch.song.artist)) {
                controller.playSong(fullMatch.song, expandNowPlaying = false)
            }
        }

        // Pass 2: ONLY if full queries had NO real title match, try stuck-prefix / leading-fragment fallbacks.
        val fallbackQueries = DesktopYtTopPicker.expandFallbackQueries(cleanAlts).take(4)
        val fallbackResults = if (fallbackQueries.isNotEmpty()) searchBatch(fallbackQueries) else emptyList()
        fallbackResults.forEach { (q, songs) ->
            DesktopAssistantSettings.log("YT_SEARCH(fallback) query='$q' fetched=${songs.size} top5=[${DesktopYtTopPicker.formatTop5Log(songs)}]")
        }
        val fallbackMatch = DesktopYtTopPicker.pickBestAcrossParallelSearches(fallbackResults, likedSongs = likedSongs)
        if (fallbackMatch != null) {
            DesktopAssistantSettings.log(
                "PICK winner_query='${fallbackMatch.query}' picked='${fallbackMatch.song.title} - ${fallbackMatch.song.artist}' why='${fallbackMatch.reason}(fallback)'",
            )
            return DesktopPlayResolution.Match(DesktopIntentResolver.formatSongWithArtist(fallbackMatch.song.title, fallbackMatch.song.artist)) {
                controller.playSong(fallbackMatch.song, expandNowPlaying = false)
            }
        }

        val allResults = fullResults + fallbackResults
        if (allResults.all { it.second.isEmpty() }) {
            return DesktopPlayResolution.Failed("Couldn't find $primary")
        }

        // Neither matched a real title strictly: combine choices from all searches,
        // putting clean Latin (English) query results first!
        val combinedChoices = LinkedHashMap<String, com.music.bitchord.data.model.Song>()
        val orderedResults = allResults.sortedByDescending { DesktopParallelAsrSelector.isCleanLatinText(it.first) }
        for ((q, songs) in orderedResults) {
            val clean = songs.filter { !DesktopYtTopPicker.isUnwantedVersion(it.title, q) }.ifEmpty { songs }
            clean.take(2).forEach { s -> combinedChoices.putIfAbsent(s.videoId, s) }
        }
        val topChoices = combinedChoices.values.take(3).map { s ->
            AssistantSongChoice(
                title = DesktopIntentResolver.conciseSongTitle(s.title),
                artist = s.artist,
                videoId = s.videoId,
            ) to suspend { controller.playSong(s, expandNowPlaying = false) }
        }
        DesktopAssistantSettings.log("NO_TITLE_MATCH queries=${fullQueries + fallbackQueries} -> showing ${topChoices.size} combined choices (Latin-first)")
        return DesktopPlayResolution.NeedsChoice(topChoices)
    }

    /**
     * Used when heard text is unclear (no recognized command): sends raw text directly to YouTube
     * Music search (which corrects spelling), logs top 5, and returns top 3 choices with artists.
     */
    suspend fun searchTopChoicesForUnclear(rawQuery: String): DesktopPlayResolution {
        val clean = rawQuery.trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
        if (clean.length < 2) return DesktopPlayResolution.Failed("Say a song name")
        val anon = !controller.signedIn.value
        val rows = withContext(Dispatchers.IO) {
            YtMusicRepository.searchPage(clean, SearchFilter.SONGS, anonymous = anon).getOrNull()?.rows.orEmpty()
        }
        val ytSongs = rows.mapNotNull { row ->
            (row as? SearchResult.TopTrack)?.song ?: (row as? SearchResult.Track)?.song
        }.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
        DesktopAssistantSettings.log("YT_SEARCH(unclear) query='$clean' top5=[${DesktopYtTopPicker.formatTop5Log(ytSongs)}]")
        if (ytSongs.isEmpty()) return DesktopPlayResolution.Failed("Couldn't find $clean")
        val cleanPool = ytSongs.filter { !DesktopYtTopPicker.isUnwantedVersion(it.title, clean) }.ifEmpty { ytSongs }
        val top3 = cleanPool.take(3).map { s ->
            AssistantSongChoice(
                title = DesktopIntentResolver.conciseSongTitle(s.title),
                artist = s.artist,
                videoId = s.videoId,
            ) to suspend { controller.playSong(s, expandNowPlaying = false) }
        }
        DesktopAssistantSettings.log("CHOICES(unclear) query='$clean' showing=${top3.size} why='unclear_transcript_yt_spelling'")
        return DesktopPlayResolution.NeedsChoice(top3)
    }

    override suspend fun playSearch(query: String, kind: String): Result<String> {
        val cleanQuery = query.trim()
            .replace(Regex("^(?:by|of|from)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        if (kind == "playlist") {
            resolvePlaylist(cleanQuery)?.let { return Result.success(it) }
        }
        if (kind == "song") {
            val likedSongs = (controller.libraryState.value as? UiState.Success)?.data?.likedSongs.orEmpty()
            val exactLiked = DesktopYtTopPicker.findExactLibraryMatch(cleanQuery, likedSongs)
            if (exactLiked != null) {
                DesktopAssistantSettings.log("PICK(playSearch) query='$cleanQuery' picked='${exactLiked.title} - ${exactLiked.artist}' why='exact_liked_library_match'")
                controller.playSong(exactLiked, expandNowPlaying = false)
                return Result.success(DesktopIntentResolver.formatSongWithArtist(exactLiked.title, exactLiked.artist))
            }
        }
        val filter = when (kind) {
            "artist" -> SearchFilter.ARTISTS
            "album" -> SearchFilter.ALBUMS
            "playlist" -> SearchFilter.PLAYLISTS
            else -> SearchFilter.SONGS
        }
        val anon = !controller.signedIn.value
        val page = withContext(Dispatchers.IO) {
            val primary = YtMusicRepository.searchPage(cleanQuery, filter, anonymous = anon).getOrNull()
            if (primary != null && primary.rows.any { it is SearchResult.TopTrack || it is SearchResult.Track || (kind != "song" && it is SearchResult.Browse) }) {
                primary
            } else {
                YtMusicRepository.searchPage(cleanQuery, SearchFilter.ALL, anonymous = anon).getOrNull()
                    ?: primary
                    ?: YtMusicRepository.searchPage(cleanQuery, SearchFilter.SONGS, anonymous = anon).getOrNull()
            }
        } ?: return Result.failure(IllegalStateException("Couldn't find $cleanQuery"))

        if (kind == "artist") {
            val artistBrowse = page.rows.filterIsInstance<SearchResult.Browse>().firstOrNull()?.item
            if (artistBrowse != null) {
                val songs = withContext(Dispatchers.IO) {
                    YtMusicRepository.artistLanding(artistBrowse.browseId).getOrNull()?.songs.orEmpty()
                }
                if (songs.isNotEmpty()) {
                    controller.playQueue(songs, 0, expandNowPlaying = false)
                    return Result.success(artistBrowse.title)
                }
            }
        }

        if (kind == "playlist" || kind == "album") {
            val browses = page.rows.filterIsInstance<SearchResult.Browse>()
                .map { it.item }
                .ifEmpty {
                    withContext(Dispatchers.IO) {
                        YtMusicRepository.searchPage(cleanQuery, SearchFilter.ALL, anonymous = anon).getOrNull()?.rows.orEmpty()
                    }.filterIsInstance<SearchResult.Browse>().map { it.item }
                }
                .sortedByDescending { DesktopFuzzySongMatcher.similarity(cleanQuery, it.title, it.subtitle.orEmpty()) }
                .take(3)
            for (browseItem in browses) {
                val songs = withContext(Dispatchers.IO) {
                    YtMusicRepository.browseSongs(browseItem.browseId).getOrNull()?.songs.orEmpty()
                }
                if (songs.isNotEmpty()) {
                    controller.playQueue(songs, 0, expandNowPlaying = false)
                    return Result.success(browseItem.title)
                }
            }
        }

        val bestTrack = pickBestDesktopTrack(page.rows, cleanQuery)
        if (bestTrack != null) {
            controller.playSong(bestTrack, expandNowPlaying = false)
            return Result.success(DesktopIntentResolver.formatSongWithArtist(bestTrack.title, bestTrack.artist))
        }

        val firstBrowse = page.rows.filterIsInstance<SearchResult.Browse>().firstOrNull()?.item
            ?: return Result.failure(IllegalStateException("No matching song for $cleanQuery"))
        val songs = withContext(Dispatchers.IO) {
            YtMusicRepository.browseSongs(firstBrowse.browseId).getOrNull()?.songs.orEmpty()
        }
        if (songs.isEmpty()) return Result.failure(IllegalStateException("No tracks inside ${firstBrowse.title}"))
        controller.playQueue(songs, 0, expandNowPlaying = false)
        return Result.success(DesktopIntentResolver.conciseSongTitle(firstBrowse.title))
    }

    private suspend fun resolvePlaylist(query: String): String? {
        val norm = query.lowercase().replace("-", " ")
        val userMatch = controller.userPlaylists.value.firstOrNull {
            val t = it.title.lowercase().replace("-", " ")
            t == norm || t.contains(norm) || norm.contains(t)
        }
        if (userMatch != null) {
            val songs = withContext(Dispatchers.IO) {
                YtMusicRepository.browseSongs(userMatch.browseId).getOrNull()?.songs?.takeIf { it.isNotEmpty() }
                    ?: YtMusicRepository.browseSongs(userMatch.playlistId).getOrNull()?.songs.orEmpty()
            }
            if (songs.isNotEmpty()) {
                controller.playQueue(songs, 0, expandNowPlaying = false)
                return userMatch.title
            }
        }
        val shelfMatch = controller.libraryPlaylists.value.firstOrNull {
            val t = it.title.lowercase().replace("-", " ")
            t == norm || t.contains(norm) || norm.contains(t)
        }
        if (shelfMatch != null) {
            val bid = shelfMatch.browseId
            if (!bid.isNullOrBlank()) {
                val songs = withContext(Dispatchers.IO) {
                    YtMusicRepository.browseSongs(bid).getOrNull()?.songs.orEmpty()
                }
                if (songs.isNotEmpty()) {
                    controller.playQueue(songs, 0, expandNowPlaying = false)
                    return shelfMatch.title
                }
            }
        }
        return null
    }

    override suspend fun playLikedSongs(): Result<String> {
        val cached = (controller.libraryState.value as? UiState.Success)?.data?.likedSongs.orEmpty()
        if (cached.isNotEmpty()) {
            controller.playQueue(cached, 0, expandNowPlaying = false)
            return Result.success("Liked Songs")
        }
        val fetched = withContext(Dispatchers.IO) {
            YtMusicRepository.library().getOrNull()?.likedSongs.orEmpty()
        }
        if (fetched.isNotEmpty()) {
            controller.playQueue(fetched, 0, expandNowPlaying = false)
            return Result.success("Liked Songs")
        }
        return Result.failure(IllegalStateException("Your Liked Songs list is empty"))
    }

    override suspend fun pause(): Boolean {
        if (controller.audioEngine.isPlaying.value) controller.togglePlayPause()
        return true
    }

    override suspend fun resume(): Boolean {
        if (!controller.audioEngine.isPlaying.value) controller.togglePlayPause()
        return true
    }

    override suspend fun nextTrack(): Boolean {
        controller.nextTrack(); return true
    }

    override suspend fun previousTrack(): Boolean {
        controller.previousTrack(); return true
    }

    override suspend fun seekBySeconds(deltaSeconds: Int): Boolean {
        val target = (controller.audioEngine.playbackPosition.positionMs + deltaSeconds * 1000L).coerceAtLeast(0L)
        controller.seekTo(target)
        return true
    }

    override suspend fun unmuteVolume(): Result<String> {
        val cur = (controller.playerHost.volume.level.value * 100f).toInt()
        val target = if (cur <= 5) 65 else cur
        preDuckVolume = null
        controller.playerHost.volume.set(target / 100f)
        return Result.success("Volume $target%")
    }

    override suspend fun addCurrentToQueue(): Result<String> {
        val song = controller.currentSong.value ?: return Result.failure(IllegalStateException("Nothing playing"))
        controller.addToQueue(song)
        return Result.success("Added ${DesktopIntentResolver.conciseSongTitle(song.title)} to queue")
    }

    override suspend fun addToQueueAlternatives(queries: List<String>): DesktopPlayResolution {
        val q = queries.firstOrNull()?.trim().orEmpty()
        if (q.isBlank()) return DesktopPlayResolution.Failed("Say a song name")
        val anon = !controller.signedIn.value
        val rows = withContext(Dispatchers.IO) {
            YtMusicRepository.searchPage(q, SearchFilter.SONGS, anonymous = anon).getOrNull()?.rows.orEmpty()
        }
        val song = pickBestDesktopTrack(rows, q)
            ?: return DesktopPlayResolution.Failed("Couldn't find $q")
        val label = DesktopIntentResolver.formatSongWithArtist(song.title, song.artist)
        return DesktopPlayResolution.Match(label) { controller.addToQueue(song) }
    }

    override suspend fun playNextAlternatives(queries: List<String>): DesktopPlayResolution {
        val q = queries.firstOrNull()?.trim().orEmpty()
        if (q.isBlank()) return DesktopPlayResolution.Failed("Say a song name")
        val anon = !controller.signedIn.value
        val rows = withContext(Dispatchers.IO) {
            YtMusicRepository.searchPage(q, SearchFilter.SONGS, anonymous = anon).getOrNull()?.rows.orEmpty()
        }
        val song = pickBestDesktopTrack(rows, q)
            ?: return DesktopPlayResolution.Failed("Couldn't find $q")
        val label = DesktopIntentResolver.formatSongWithArtist(song.title, song.artist)
        return DesktopPlayResolution.Match(label) { controller.playNextInQueue(song) }
    }

    override suspend fun toggleVideoMode(enable: Boolean?): Result<String> {
        val song = controller.currentSong.value ?: return Result.failure(IllegalStateException("Nothing playing"))
        val curMusicOnly = controller.preferMusicOnly.value
        val wantVideo = enable ?: curMusicOnly
        if ((wantVideo && curMusicOnly) || (!wantVideo && !curMusicOnly)) {
            controller.togglePreferAudioVideo()
        }
        return Result.success(if (wantVideo) "Switching ${DesktopIntentResolver.conciseSongTitle(song.title)} to video" else "Switching to audio")
    }

    override suspend fun startRadio(): Result<String> {
        val song = controller.currentSong.value ?: return Result.failure(IllegalStateException("Nothing playing"))
        controller.startRadioStation(song, "${DesktopIntentResolver.conciseSongTitle(song.title)} Radio")
        return Result.success("Starting radio")
    }

    override suspend fun toggleLikeCurrent(): Result<String> {
        val song = controller.currentSong.value ?: return Result.failure(IllegalStateException("Nothing playing"))
        controller.toggleLike(song)
        return Result.success("Liked ${DesktopIntentResolver.conciseSongTitle(song.title)}")
    }

    override suspend fun setShuffle(enable: Boolean?): Result<String> {
        val cur = controller.shuffleEnabled.value
        val target = enable ?: !cur
        if (target != cur) controller.toggleShuffle()
        return Result.success(if (target) "Shuffle on" else "Shuffle off")
    }

    private fun pickBestDesktopTrack(rows: List<SearchResult>, query: String): com.music.bitchord.data.model.Song? {
        val candidates = rows.mapNotNull { row ->
            when (row) {
                is SearchResult.TopTrack -> row.song
                is SearchResult.Track -> row.song
                is SearchResult.Browse -> null
            }
        }
        return DesktopFuzzySongMatcher.pickBest(candidates, query) ?: candidates.firstOrNull()
    }

    override suspend fun adjustVolumeBy(deltaPercent: Int): Result<String> {
        val curPct = (controller.playerHost.volume.level.value * 100f).toInt()
        val targetPct = (curPct + deltaPercent).coerceIn(0, 100)
        preDuckVolume = null
        controller.playerHost.volume.set(targetPct / 100f)
        return Result.success("Volume $targetPct%")
    }

    override suspend fun setVolumePercent(percent: Int): Result<String> {
        val v = (percent.coerceIn(0, 100) / 100f)
        preDuckVolume = null
        controller.playerHost.volume.set(v)
        return Result.success("Volume ${percent.coerceIn(0, 100)}%")
    }

    override suspend fun setSleepTimerMinutes(minutes: Int): Result<String> {
        val mins = minutes.coerceIn(1, 720)
        controller.startSleepTimer(mins)
        return Result.success("Sleep timer set for $mins minutes")
    }

    override suspend fun setSleepTimerAfterTrack(): Result<String> {
        controller.startSleepTimerAfterTrack()
        return Result.success("Stopping after this song")
    }

    override suspend fun stopAfterSongs(count: Int): Result<String> {
        val n = count.coerceIn(1, 50)
        if (n == 1) {
            controller.startSleepTimerAfterTrack()
            return Result.success("Stopping after this song")
        }
        val approxMins = (n * 4).coerceIn(4, 240)
        controller.startSleepTimer(approxMins)
        return Result.success("Sleep timer set for ~$approxMins min ($n songs)")
    }

    override suspend fun playThisArtist(): Result<String> {
        val artist = controller.currentSong.value?.artist?.trim().orEmpty()
        if (artist.isBlank()) return Result.failure(IllegalStateException("Nothing playing"))
        return playSearch(artist, kind = "artist")
    }

    @Volatile private var undoSong: com.music.bitchord.data.model.Song? = null
    @Volatile private var undoPosMs: Long = 0L

    fun captureUndoSnapshot() {
        val cur = controller.currentSong.value ?: return
        undoSong = cur
        undoPosMs = controller.audioEngine.playbackPosition.positionMs
    }

    override fun canUndo(): Boolean = undoSong != null

    override suspend fun undoLastAction(): Result<String> {
        val prev = undoSong ?: return Result.failure(IllegalStateException("Nothing to undo"))
        val pos = undoPosMs
        undoSong = null
        controller.playSong(prev, expandNowPlaying = false)
        if (pos > 0L) controller.audioEngine.seekTo(pos)
        return Result.success("Went back to ${DesktopIntentResolver.conciseSongTitle(prev.title)}")
    }

    override suspend fun cancelSleepTimer(): Result<String> {
        controller.cancelSleepTimer()
        return Result.success("Sleep timer cancelled")
    }

    override suspend fun addToPlaylist(playlistName: String): Result<String> {
        val song = controller.currentSong.value ?: return Result.failure(IllegalStateException("Nothing playing"))
        val norm = playlistName.lowercase().trim()
        val target = controller.userPlaylists.value.firstOrNull {
            val t = it.title.lowercase()
            t == norm || t.contains(norm) || norm.contains(t)
        } ?: return Result.failure(IllegalStateException("Couldn't find playlist $playlistName"))
        controller.addSongToPlaylist(target, song)
        return Result.success("Added to ${target.title}")
    }

    override suspend fun setRepeatMode(mode: String): Result<String> {
        val value = when (mode.lowercase()) {
            "off", "0" -> 0
            "all", "2" -> 2
            else -> 1
        }
        DesktopSettings.setRepeatMode(value)
        return Result.success(when (value) { 0 -> "Repeat off"; 2 -> "Repeating all"; else -> "Repeating this song" })
    }

    override suspend fun openLyrics(): Boolean {
        if (controller.currentSong.value == null) return false
        controller.mainRightDrawer.value = MainRightDrawer.LYRICS
        return true
    }

    override suspend fun closeLyrics(): Boolean {
        if (controller.mainRightDrawer.value == MainRightDrawer.LYRICS) {
            controller.mainRightDrawer.value = MainRightDrawer.NONE
        }
        return true
    }

    override suspend fun setQueueOpen(open: Boolean): Boolean {
        controller.mainRightDrawer.value = if (open) MainRightDrawer.QUEUE else MainRightDrawer.NONE
        return true
    }

    override suspend fun setMiniPlayerOpen(open: Boolean): Boolean {
        if (controller.miniPlayerOpen.value != open) {
            controller.toggleMiniPlayer()
        }
        return true
    }

    override suspend fun setMiniPlayerMode(open: Boolean): Result<String> {
        if (controller.miniPlayerOpen.value == open) {
            return Result.success(if (open) "Already in mini player" else "Already in main window")
        }
        controller.toggleMiniPlayer()
        return Result.success(if (open) "Switched to mini player" else "Back to main window")
    }

    override suspend fun setFullScreen(enable: Boolean): Result<String> {
        if (controller.isFullscreen.value == enable) {
            return Result.success(if (enable) "Already in full screen" else "Already exited full screen")
        }
        if (enable && controller.miniPlayerOpen.value) {
            controller.toggleMiniPlayer()
        }
        if (enable) controller.nowPlayingOpen.value = true
        controller.fullscreenRequest.value = enable
        return Result.success(if (enable) "Switched to full screen" else "Exited full screen")
    }

    override fun isPlaying(): Boolean = controller.audioEngine.isPlaying.value

    override fun currentTrackSummary(): String? = controller.currentSong.value?.let {
        val c = DesktopIntentResolver.conciseSongTitle(it.title)
        if (it.artist.isNotBlank()) "$c by ${it.artist}" else c
    }

    override fun listenerName(): String? =
        DesktopSettings.userName.value.trim().takeIf { it.isNotBlank() }
            ?: controller.resolvedUserName().takeIf { it.isNotBlank() && it != "You" }

    override fun currentVolume(): Float = controller.playerHost.volume.level.value

    override fun setTemporaryDuckVolume(scale: Float?) {
        if (scale != null) {
            if (preDuckVolume == null) preDuckVolume = controller.playerHost.volume.level.value
            controller.playerHost.volume.set((preDuckVolume!! * scale).coerceIn(0f, 1f))
        } else {
            val saved = preDuckVolume ?: return
            preDuckVolume = null
            controller.playerHost.volume.set(saved)
        }
    }
}
