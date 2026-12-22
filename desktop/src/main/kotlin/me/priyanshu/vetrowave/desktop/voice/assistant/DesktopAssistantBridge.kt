package me.priyanshu.vetrowave.desktop.voice.assistant

import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import kotlinx.coroutines.Dispatchers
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
    val continuousConversation: Boolean = true,
    val buttonStyle: String = AssistantButtonStyle.MIC_WAVE.name,
    val sttProvider: String = DesktopSttProvider.SMART_AUTO.name,
    val desktopWhisperTier: String = DesktopWhisperModelTier.COMPACT_TURBO.name,
    val speechLanguage: String = AssistantLanguage.AUTO.name,
    val localWhisperBinaryPath: String = "",
    val localWhisperModelPath: String = "",
    val speakResponses: Boolean = true,
    val ttsProvider: String = AssistantTtsProvider.FREE_NEURAL.name,
    val freeCloudVoice: String = "",
    val piperVoice: String = "en_US-hfc_female-medium",
    val piperVoicesByLang: Map<String, String> = emptyMap(),
    val byokTtsService: String = ByokTtsService.OPENAI.name,
    val openAiVoice: String = "",
    val geminiVoice: String = "",
    val piperPath: String = "",
    val voicePace: Float = 1.0f,
    val llmFallbackEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val calibratedRmsFloor: Float = 0f,
    val learnedAliasesByWake: Map<String, List<String>> = emptyMap(),
)

@Serializable
private data class DesktopVioSecrets(
    val groqKey: String = "",
    val geminiKey: String = "",
    val openAiKey: String = "",
    val ttsKey: String = "",
)

data class DesktopPiperStatus(
    val installedIds: Set<String> = emptySet(),
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val detail: String? = null,
)

data class DesktopWhisperDownloadStatus(
    val binaryInstalled: Boolean = false,
    val installedTiers: Set<String> = emptySet(),
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val detail: String? = null,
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
    val continuousConversation = MutableStateFlow(config.continuousConversation)
    val buttonStyle = MutableStateFlow(AssistantButtonStyle.fromName(config.buttonStyle))
    val sttProvider = MutableStateFlow(DesktopSttProvider.fromName(config.sttProvider))
    val desktopWhisperTier = MutableStateFlow(DesktopWhisperModelTier.fromName(config.desktopWhisperTier))
    val speechLanguage = MutableStateFlow(AssistantLanguage.fromName(config.speechLanguage))
    val localWhisperBinaryPath = MutableStateFlow(config.localWhisperBinaryPath)
    val localWhisperModelPath = MutableStateFlow(config.localWhisperModelPath)
    val speakResponses = MutableStateFlow(config.speakResponses)
    val ttsProvider = MutableStateFlow(AssistantTtsProvider.fromName(config.ttsProvider))
    val freeCloudVoice = MutableStateFlow(config.freeCloudVoice)
    val piperVoice = MutableStateFlow(config.piperVoice)
    val piperVoicesByLang = MutableStateFlow(config.piperVoicesByLang)
    val byokTtsService = MutableStateFlow(ByokTtsService.fromName(config.byokTtsService))
    val openAiVoice = MutableStateFlow(config.openAiVoice)
    val geminiVoice = MutableStateFlow(config.geminiVoice)
    val piperPath = MutableStateFlow(config.piperPath)
    val voicePace = MutableStateFlow(config.voicePace)
    val llmFallbackEnabled = MutableStateFlow(config.llmFallbackEnabled)
    val onboardingDone = MutableStateFlow(config.onboardingDone)
    val calibratedRmsFloor = MutableStateFlow(config.calibratedRmsFloor)
    val learnedAliasesByWake = MutableStateFlow(config.learnedAliasesByWake)

    val groqKey = MutableStateFlow(secrets.groqKey)
    val geminiKey = MutableStateFlow(secrets.geminiKey)
    val openAiKey = MutableStateFlow(secrets.openAiKey)
    val ttsKey = MutableStateFlow(secrets.ttsKey)

    private val _piperStatus = MutableStateFlow(DesktopPiperStatus())
    val piperStatus: StateFlow<DesktopPiperStatus> = _piperStatus.asStateFlow()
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

    fun setContinuousConversation(on: Boolean) {
        continuousConversation.value = on; saveConfig { it.copy(continuousConversation = on) }
    }

    fun setButtonStyle(style: AssistantButtonStyle) {
        buttonStyle.value = style; saveConfig { it.copy(buttonStyle = style.name) }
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

    fun setTtsProvider(provider: AssistantTtsProvider) {
        ttsProvider.value = provider; saveConfig { it.copy(ttsProvider = provider.name) }
    }

    fun setFreeCloudVoice(id: String) {
        freeCloudVoice.value = id.trim(); saveConfig { it.copy(freeCloudVoice = id.trim()) }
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

    fun setVoicePace(pace: Float) {
        val p = pace.coerceIn(0.8f, 1.25f)
        voicePace.value = p; saveConfig { it.copy(voicePace = p) }
    }

    fun setPiperPath(path: String) {
        piperPath.value = path.trim(); saveConfig { it.copy(piperPath = path.trim()) }
    }

    fun setPiperVoiceForLanguage(langFamily: String, id: String, gender: VoiceGender = wakeWord.value.gender) {
        val key = "${langFamily.lowercase()}_${gender.name.lowercase()}"
        val updated = piperVoicesByLang.value.toMutableMap().apply { put(key, id) }
        piperVoicesByLang.value = updated
        if (langFamily.equals("en", ignoreCase = true)) {
            piperVoice.value = id
            saveConfig { it.copy(piperVoice = id, piperVoicesByLang = updated) }
        } else {
            saveConfig { it.copy(piperVoicesByLang = updated) }
        }
    }

    fun clearPiperVoiceById(id: String) {
        val updated = piperVoicesByLang.value.filterValues { !it.equals(id, ignoreCase = true) }
        piperVoicesByLang.value = updated
        saveConfig { it.copy(piperVoicesByLang = updated) }
    }

    fun activePiperByLanguageForGender(gender: VoiceGender): Map<String, String> {
        val suffix = "_${gender.name.lowercase()}"
        val out = LinkedHashMap<String, String>()
        piperVoicesByLang.value.forEach { (k, v) ->
            if (k.endsWith(suffix)) out[k.removeSuffix(suffix)] = v
        }
        return out
    }

    fun piperVoiceForLanguage(langFamily: String, gender: VoiceGender = wakeWord.value.gender): String? {
        val key = "${langFamily.lowercase()}_${gender.name.lowercase()}"
        return piperVoicesByLang.value[key] ?: piperVoicesByLang.value[langFamily.lowercase()]
            ?.takeIf { DesktopPiperCatalog.isVoiceFemale(it) == (gender == VoiceGender.FEMALE) }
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

    fun refreshPiperStatus(installed: Set<String>) {
        _piperStatus.value = _piperStatus.value.copy(installedIds = installed)
    }

    fun setPiperDownloading(downloading: Boolean, progress: Float, detail: String?) {
        _piperStatus.value = _piperStatus.value.copy(downloading = downloading, progress = progress, detail = detail)
    }

    @Synchronized
    fun log(message: String) {
        logs.addLast("${timeFmt.format(Date())} | ${redact(message)}")
        while (logs.size > 120) logs.removeFirst()
    }

    @Synchronized
    fun buildRedactedDebugLog(): String = buildString {
        appendLine("=== VetroWave Desktop Vio (Beta) Debug Log ===")
        appendLine("beta=${betaEnabled.value}, wake=${wakeWord.value.displayName}, lang=${speechLanguage.value}, stt=${sttProvider.value}, tts=${ttsProvider.value}")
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

    private fun loadConfig(): PersistedDesktopVioConfig =
        runCatching {
            if (settingsFile.isFile) json.decodeFromString<PersistedDesktopVioConfig>(settingsFile.readText())
            else PersistedDesktopVioConfig()
        }.getOrDefault(PersistedDesktopVioConfig())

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

class DesktopAssistantBridge(
    private val controller: DesktopAppController,
) : AssistantPlayerBridge {
    private var preDuckVolume: Float? = null

    override suspend fun playSearch(query: String, kind: String): Result<String> {
        val cleanQuery = query.trim()
        if (kind == "playlist") {
            resolvePlaylist(cleanQuery)?.let { return Result.success(it) }
        }
        val filter = when (kind) {
            "artist" -> SearchFilter.ARTISTS
            "album" -> SearchFilter.ALBUMS
            "playlist" -> SearchFilter.PLAYLISTS
            else -> SearchFilter.SONGS
        }
        val anon = !controller.signedIn.value
        val page = withContext(Dispatchers.IO) {
            YtMusicRepository.searchPage(cleanQuery, filter, anonymous = anon).getOrNull()
                ?: YtMusicRepository.searchPage(cleanQuery, SearchFilter.SONGS, anonymous = anon).getOrNull()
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

        val firstTrack = page.rows.firstNotNullOfOrNull { row ->
            when (row) {
                is SearchResult.TopTrack -> row.song
                is SearchResult.Track -> row.song
                is SearchResult.Browse -> null
            }
        }
        if (firstTrack != null) {
            controller.playSong(firstTrack, expandNowPlaying = false)
            return Result.success(DesktopIntentResolver.conciseSongTitle(firstTrack.title))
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
