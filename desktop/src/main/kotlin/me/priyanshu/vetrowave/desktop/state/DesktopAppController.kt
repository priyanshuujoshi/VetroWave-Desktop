package me.priyanshu.vetrowave.desktop.state

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.AccountChannel
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.HomeChip
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.model.withoutRepeatsOf
import com.music.bitchord.data.spotify.SpotifyImporter
import com.music.bitchord.data.spotify.SpotifyLibrary
import com.music.bitchord.data.spotify.SpotifyPlaylist
import com.music.bitchord.ui.LyricsProviderState
import com.music.bitchord.ui.player.PlayerPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import com.music.bitchord.data.Http
import com.music.bitchord.data.presence.Presence
import com.music.bitchord.data.presence.PresencePlatform
import okhttp3.Request
import me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine
import me.priyanshu.vetrowave.desktop.audio.ShuffleDeck
import me.priyanshu.vetrowave.desktop.connect.DesktopLanConnect
import me.priyanshu.vetrowave.desktop.connect.DesktopWifiAndConnect
import me.priyanshu.vetrowave.desktop.ui.DesktopWindowsMedia
import java.awt.Desktop
import java.io.File
import java.util.Calendar
import java.util.UUID

data class DesktopReleaseInfo(
    val version: String,
    val releaseUrl: String,
    val assetName: String?,
    val assetUrl: String?,
    val assetSize: Long?,
    val notes: String,
)

enum class DesktopRoute(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    RADIO("Radio"),
    SEARCH("Search"),
    LIBRARY("Library"),
    TRANSFER("Wi-Fi & Connect"),
    SETTINGS("Settings"),
}

enum class MiniPlayerDrawer {
    NONE,
    QUEUE,
    LYRICS,
}

enum class MainRightDrawer {
    NONE,
    LYRICS,
    QUEUE,
}

enum class DesktopLibrarySection(val label: String) {
    ALL("Library"),
    RECENT("Recently Added"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    SONGS("Songs"),
    LIKED("Liked Songs"),
    PLAYLISTS("All Playlists"),
}

enum class DesktopSearchScope(val label: String) {
    YOUTUBE_MUSIC("YouTube Music"),
    YOUR_LIBRARY("Your Library"),
}

sealed interface DesktopSubPage {
    data class Detail(val browseId: String, val seedTitle: String, val seedSubtitle: String, val seedArt: String?, val seedType: BrowseType) : DesktopSubPage
    data class MoodCategory(val genre: MoodGenre) : DesktopSubPage
    data class ExpandedShelf(val shelf: HomeShelf) : DesktopSubPage
}

class DesktopAppController {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val audioEngine = DesktopAudioEngine(
        initialVolume = DesktopSettings.volume.value,
        initialNormalize = DesktopSettings.normalizeLoudness.value,
        initialCrossfadeSeconds = DesktopSettings.crossfadeSeconds.value,
        initialEqEnabled = DesktopSettings.eqEnabled.value,
        initialEqBandsDb = DesktopSettings.eqBandsDb.value,
        initialOutputDevice = DesktopSettings.selectedOutputDevice.value,
    )

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val showOutputPicker = MutableStateFlow(false)

    val playerHost = DesktopPlayerHost(
        engine = audioEngine,
        onToast = ::showToast,
        onOpenOutputPicker = { if (!nowPlayingOpen.value) showOutputPicker.value = true },
    )

    val route = MutableStateFlow(DesktopRoute.HOME)
    val subPage = MutableStateFlow<DesktopSubPage?>(null)
    val librarySection = MutableStateFlow(DesktopLibrarySection.ALL)
    val searchScope = MutableStateFlow(DesktopSearchScope.YOUTUBE_MUSIC)
    private val navBackStack = mutableListOf<Triple<DesktopRoute, DesktopSubPage?, DesktopLibrarySection>>()
    val canGoBack = MutableStateFlow(false)

    val startupReady = MutableStateFlow(false)
    val nowPlayingOpen = MutableStateFlow(false)
    val nowPlayingLyricsFocusRequest = MutableStateFlow(0)
    val nowPlayingMainFocusRequest = MutableStateFlow(0)
    val miniPlayerOpen = MutableStateFlow(false)
    val miniPlayerDrawer = MutableStateFlow(MiniPlayerDrawer.NONE)
    val mainRightDrawer = MutableStateFlow(MainRightDrawer.NONE)
    /** Observed by Main.kt to call the exact same `applyFullscreen(enable)` function as the on-screen button. */
    val isFullscreen = MutableStateFlow(false)
    val fullscreenRequest = MutableStateFlow<Boolean?>(null)
    val playHistory = MutableStateFlow<List<Song>>(emptyList())

    fun toggleMainRightDrawer(target: MainRightDrawer) {
        mainRightDrawer.value = if (mainRightDrawer.value == target) MainRightDrawer.NONE else target
    }
    val requestedSettingsCategory = MutableStateFlow<String?>(null)
    val lyricsOffsetOpen = MutableStateFlow(false)
    val signInDialogOpen = MutableStateFlow(false)
    val googleSignInInProgress = MutableStateFlow(false)
    val googleSignInStatus = MutableStateFlow<String?>(null)
    val createPlaylistDialogOpen = MutableStateFlow(false)
    val importPlaylistDialogOpen = MutableStateFlow(false)
    val listenTogetherOpen = MutableStateFlow(false)
    val spotifyConnectInProgress = MutableStateFlow(false)
    val spotifyConnectStatus = MutableStateFlow<String?>(null)
    val spotifyPlaylistsState = MutableStateFlow<UiState<List<SpotifyPlaylist>>>(UiState.Success(emptyList()))
    val songForPlaylistPicker = MutableStateFlow<Song?>(null)
    val songMenuTarget = MutableStateFlow<Song?>(null)
    val songMenuAnchor = MutableStateFlow<androidx.compose.ui.geometry.Rect?>(null)
    val sleepTimerDeadlineMs = MutableStateFlow<Long?>(null)
    val sleepTimerMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerAfterTrack = MutableStateFlow(false)
    val searchFocusTrigger = MutableStateFlow(0)

    val currentAppVersion = "2.0.8"
    val availableUpdate = MutableStateFlow<DesktopReleaseInfo?>(null)
    val updatePopupVisible = MutableStateFlow(false)
    val updateDownloading = MutableStateFlow(false)
    val updatePreparing = MutableStateFlow(false)
    val updateDownloadProgress = MutableStateFlow(0f)
    val updateBytesDownloaded = MutableStateFlow(0L)
    val updateTotalBytes = MutableStateFlow(0L)
    val updateErrorMessage = MutableStateFlow<String?>(null)
    val downloadedUpdateFile = MutableStateFlow<File?>(null)
    val stagedUpdate = MutableStateFlow<me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.StagedUpdate?>(null)
    val vioController by lazy {
        me.priyanshu.vetrowave.desktop.voice.assistant.DesktopVioController(
            me.priyanshu.vetrowave.desktop.voice.assistant.DesktopAssistantBridge(this),
        )
    }
    var onRequestAppRestartExit: (() -> Unit)? = null
    private var updateDownloadJob: Job? = null
    private val presence = Presence(PresencePlatform.Pc, UUID.randomUUID().toString(), enabled = true)

    fun checkUpdatesQuietlyOnStartup() {
        scope.launch {
            delay(2_200L)
            val rel = fetchLatestDesktopRelease().getOrNull() ?: return@launch
            availableUpdate.value = rel
            if (compareSemverVersion(rel.version, currentAppVersion) > 0) {
                updatePopupVisible.value = true
            }
        }
    }

    suspend fun fetchLatestDesktopRelease(): Result<DesktopReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/priyanshuujoshi/VetroWave-Desktop/releases?per_page=15")
                .header("Accept", "application/vnd.github+json")
                .build()
            val body = Http.client.newCall(req).execute().use { resp ->
                check(resp.isSuccessful) { "GitHub returned HTTP ${resp.code}" }
                resp.body?.string() ?: error("Empty response")
            }
            me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.parseReleaseFromGitHubJson(
                jsonBody = body,
                fallbackVersion = currentAppVersion,
            )
        }
    }

    fun compareSemverVersion(a: String, b: String): Int {
        val pa = a.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val diff = pa.getOrElse(i) { 0 }.compareTo(pb.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateDownloading.value = false
        updatePreparing.value = false
        updateDownloadProgress.value = 0f
        updateBytesDownloaded.value = 0L
        updateTotalBytes.value = 0L
    }

    fun downloadUpdate(rel: DesktopReleaseInfo) {
        val url = rel.assetUrl ?: return
        if (updateDownloading.value || updatePreparing.value) return
        updateErrorMessage.value = null
        updateDownloading.value = true
        updatePreparing.value = false
        updateDownloadProgress.value = 0f
        updateBytesDownloaded.value = 0L
        updateTotalBytes.value = rel.assetSize ?: 0L
        updateDownloadJob = scope.launch {
            val stageResult = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(DesktopSettings.homeDir, "updates").apply { mkdirs() }
                    val fileName = rel.assetName ?: "VetroWave-${rel.version}.zip"
                    val outFile = File(dir, fileName)
                    val partFile = File(dir, "$fileName.part")
                    try {
                        val dlReq = Request.Builder().url(url).build()
                        Http.client.newCall(dlReq).execute().use { resp ->
                            check(resp.isSuccessful) { "Download HTTP ${resp.code}" }
                            val body = resp.body ?: error("Empty download body")
                            val total = (body.contentLength().takeIf { it > 0 } ?: rel.assetSize ?: 0L)
                            updateTotalBytes.value = total
                            body.byteStream().use { input ->
                                partFile.outputStream().use { output ->
                                    val buf = ByteArray(64 * 1024)
                                    var readTotal = 0L
                                    while (coroutineContext.isActive) {
                                        val n = input.read(buf)
                                        if (n <= 0) break
                                        output.write(buf, 0, n)
                                        readTotal += n
                                        updateBytesDownloaded.value = readTotal
                                        if (total > 0L) {
                                            updateDownloadProgress.value = (readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                        }
                                    }
                                    coroutineContext.ensureActive()
                                }
                            }
                        }
                        if (outFile.exists()) outFile.delete()
                        if (!partFile.renameTo(outFile)) {
                            partFile.copyTo(outFile, overwrite = true)
                            partFile.delete()
                        }
                    } finally {
                        if (partFile.exists()) partFile.delete()
                    }
                    updateDownloading.value = false
                    updatePreparing.value = true
                    me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.prepareDownloadedUpdate(
                        file = outFile,
                        version = rel.version,
                        updatesDir = dir,
                    )
                }
            }
            updateDownloading.value = false
            updatePreparing.value = false
            stageResult.onSuccess { staged ->
                downloadedUpdateFile.value = staged.archiveFile
                stagedUpdate.value = staged
                showToast("Update ${rel.version} ready — click Install & Restart.")
            }.onFailure { err ->
                if (err is CancellationException) {
                    showToast("Update download cancelled.")
                } else {
                    updateErrorMessage.value = err.message ?: "Update failed"
                    showToast("Update failed: ${err.message}")
                }
            }
        }
    }

    fun installUpdateAndRestart(rel: DesktopReleaseInfo) {
        val staged = stagedUpdate.value ?: return
        val dir = File(DesktopSettings.homeDir, "updates").apply { mkdirs() }
        val res = me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.launchStagedUpdateAndScheduleRestart(
            staged = staged,
            newVersion = rel.version,
            updatesDir = dir,
            onBeforeExit = {
                scope.launch(Dispatchers.Main) {
                    delay(80L)
                    onRequestAppRestartExit?.invoke()
                }
            },
        )
        res.onFailure { err ->
            updateErrorMessage.value = err.message ?: "Install failed"
            showToast("Install failed: ${err.message}")
        }
    }

    private fun monotonicMs(): Long = System.nanoTime() / 1_000_000L

    fun startSleepTimer(minutes: Int) {
        val clamped = minutes.coerceIn(5, 720)
        sleepTimerAfterTrack.value = false
        sleepTimerMinutes.value = clamped
        sleepTimerDeadlineMs.value = monotonicMs() + clamped * 60_000L
        audioEngine.setVolume(DesktopSettings.volume.value)
        showToast("Sleep timer set for ${if (clamped >= 60) "${clamped / 60}h ${clamped % 60}m".replace(" 0m", "") else "$clamped minutes"}")
    }

    fun startSleepTimerAfterTrack() {
        sleepTimerMinutes.value = null
        sleepTimerDeadlineMs.value = null
        sleepTimerAfterTrack.value = true
        audioEngine.setVolume(DesktopSettings.volume.value)
        showToast("Playback will pause after this song.")
    }

    fun cancelSleepTimer() {
        sleepTimerMinutes.value = null
        sleepTimerDeadlineMs.value = null
        sleepTimerAfterTrack.value = false
        audioEngine.setVolume(DesktopSettings.volume.value)
    }

    fun remainingSleepTimerMs(): Long? =
        sleepTimerDeadlineMs.value?.let { (it - monotonicMs()).coerceAtLeast(0L) }

    fun openSongMenu(song: Song, explicitAnchor: androidx.compose.ui.geometry.Rect? = null) {
        songMenuAnchor.value = explicitAnchor ?: com.music.bitchord.ui.components.MenuAnchor.consume()
        songMenuTarget.value = song
    }

    fun dismissSongMenu() {
        songMenuTarget.value = null
        songMenuAnchor.value = null
    }

    val appMenuOpen = MutableStateFlow(false)
    val profileMenuOpen = MutableStateFlow(false)
    val devicesMenuOpen = MutableStateFlow(false)
    val searchDropdownOpen = MutableStateFlow(false)
    val searchDropdownAnchor = MutableStateFlow<androidx.compose.ui.geometry.Rect?>(null)
    val nowPlayingLyricsOpen = MutableStateFlow(false)

    fun dismissChromeMenus() {
        appMenuOpen.value = false
        profileMenuOpen.value = false
        devicesMenuOpen.value = false
        searchDropdownOpen.value = false
    }

    // Session & Account
    val account = MutableStateFlow<Account?>(null)
    val accountChannels = MutableStateFlow<List<AccountChannel>>(emptyList())
    val activeChannelSelection = MutableStateFlow<String?>(null)
    val signedIn = MutableStateFlow(!DesktopSettings.savedCookie().isNullOrBlank())

    // Home state
    val homeState = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val homeRefreshing = MutableStateFlow(false)
    val homeLoadingMore = MutableStateFlow(false)
    val homeChips = MutableStateFlow<List<HomeChip>>(emptyList())
    val selectedHomeChip = MutableStateFlow<HomeChip?>(null)
    private var homeContinuation: String? = null

    // Explore state
    val exploreState = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)
    val exploreRefreshing = MutableStateFlow(false)
    val moodShelvesState = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)

    // Library state
    val libraryState = MutableStateFlow<UiState<LibraryPage>>(UiState.Loading)
    val libraryRefreshing = MutableStateFlow(false)
    val playlistsLoading = MutableStateFlow(false)
    val userPlaylists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val libraryPlaylists = MutableStateFlow<List<ShelfItem>>(emptyList())

    // Detail state
    val detailState = MutableStateFlow<UiState<DetailPage>>(UiState.Loading)
    val detailLoadingMore = MutableStateFlow(false)

    // Search state
    val searchQuery = MutableStateFlow("")
    val searchFilter = MutableStateFlow(SearchFilter.ALL)
    val searchResultsState = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val searchLoadingMore = MutableStateFlow(false)
    val searchScrollResetTrigger = MutableStateFlow(0)
    val searchSuggestions = MutableStateFlow<List<String>>(emptyList())
    val searchTypeahead = MutableStateFlow<List<SearchResult>>(emptyList())
    val searchHistory = MutableStateFlow<List<SearchHistoryEntity>>(emptyList())
    private var searchContinuation: String? = null
    private var suggestJob: Job? = null
    private var searchJob: Job? = null

    // Playback & Queue state
    val queue = MutableStateFlow<List<Song>>(emptyList())
    val queueIndex = MutableStateFlow(-1)
    val currentSong = MutableStateFlow<Song?>(null)
    val audioVersionSwitching = MutableStateFlow(false)
    val preferMusicOnly = DesktopSettings.preferMusicOnly
    val autoplayEnabled = DesktopSettings.autoplay
    val shuffleEnabled = DesktopSettings.shuffleEnabled
    val repeatMode = DesktopSettings.repeatMode
    val likeStatusMap = MutableStateFlow<Map<String, LikeStatus>>(emptyMap())

    // Lyrics state
    val lyricsLines = MutableStateFlow<List<LyricLine>?>(null)
    val lyricsSource = MutableStateFlow<LyricsSource?>(null)
    val lyricsUnavailable = MutableStateFlow(false)
    val lyricsProviderStates = MutableStateFlow<Map<LyricsSource, LyricsProviderState>>(
        LyricsSource.offered.associateWith { LyricsProviderState.NOT_FETCHED },
    )

    private val shuffleDeck = ShuffleDeck()
    private var playbackJob: Job? = null
    private var lyricsJob: Job? = null
    private var signInJob: Job? = null
    private var autoplayLoading = false
    private var suppressPartyBroadcast = false
    private var initialized = false
    private var restoredPendingPositionMs: Long = 0L

    fun initialize() {
        if (initialized) return
        initialized = true
        Innertube.cookie = DesktopSettings.savedCookie()
        if (DesktopSettings.hasSavedChannelSelection()) {
            val pid = DesktopSettings.savedChannelPageId()
            val dsid = DesktopSettings.savedChannelDataSyncId()
            val auth = DesktopSettings.savedChannelAuthUser()
            Innertube.selectChannel(pid, dsid, auth)
            activeChannelSelection.value = "${pid}|${dsid}"
        }
        InnerTubeXResolver.init(DesktopSettings.homeDir, DesktopSettings.innerTubeXStore, poTokenProvider = null)
        PlayerPlatform.install(playerHost)

        audioEngine.setOnTrackCompleted {
            scope.launch { handleTrackEnded() }
        }

        restoreLastPlaybackSession()
        startupReady.value = true
        presence.setOpen(true)
        scope.launch(Dispatchers.IO) {
            accountStatsKey()?.let { DesktopStatsStore.syncWithCloud(it) }
        }
        scope.launch(Dispatchers.IO) {
            while (true) {
                kotlinx.coroutines.delay(15_000L)
                val playing = audioEngine.isPlaying.value
                val track = currentSong.value
                if (playing && track != null) {
                    DesktopStatsStore.recordListeningMs(track, 15_000L)
                }
                DesktopStatsStore.maybePeriodicSync(accountStatsKey())
            }
        }
        DesktopWifiAndConnect.attachController(this)
        DesktopLanConnect.init(this)

        DesktopWindowsMedia.start(
            DesktopWindowsMedia.Controller(
                onPlay = {
                    scope.launch {
                        if (!audioEngine.isPlaying.value) togglePlayPause()
                    }
                },
                onPause = {
                    scope.launch {
                        if (audioEngine.isPlaying.value) togglePlayPause()
                    }
                },
                onNext = { scope.launch { nextTrack() } },
                onPrevious = { scope.launch { previousTrack() } },
                onStop = {
                    scope.launch {
                        if (audioEngine.isPlaying.value) togglePlayPause()
                    }
                },
            ),
        )
        publishWindowsMediaNow()
        scope.launch {
            kotlinx.coroutines.flow.combine(currentSong, audioEngine.isPlaying, audioEngine.durationMs) { _, _, _ -> }
                .collect { publishWindowsMediaNow() }
        }

        // Periodically checkpoint playback position, update Windows SMTC timeline, and service Sleep Timer.
        scope.launch {
            var tick = 0
            while (true) {
                delay(500L)
                tick++
                if (tick % 2 == 0) {
                    publishWindowsMediaNow()
                }
                val deadline = sleepTimerDeadlineMs.value
                if (deadline != null) {
                    val remaining = (deadline - monotonicMs()).coerceAtLeast(0L)
                    if (remaining <= 0L) {
                        sleepTimerDeadlineMs.value = null
                        sleepTimerMinutes.value = null
                        sleepTimerAfterTrack.value = false
                        audioEngine.pause()
                        audioEngine.setVolume(DesktopSettings.volume.value)
                        showToast("Sleep timer paused playback.")
                        persistPlaybackSession()
                    } else if (DesktopSettings.sleepTimerFadeOut.value && remaining < 30_000L && audioEngine.isPlaying.value) {
                        val mult = (remaining.toFloat() / 30_000f).coerceIn(0f, 1f)
                        audioEngine.setVolume(DesktopSettings.volume.value * mult)
                    }
                }
                if (tick % 5 == 0 && audioEngine.isPlaying.value && currentSong.value != null) {
                    persistPlaybackSession()
                }
            }
        }

        scope.launch {
            Innertube.ensureVisitorData()
            refreshAccountAsync()
            loadHome(reset = true)
            loadExplore()
            if (signedIn.value) {
                loadLibrary()
            }
            if (DesktopIntegrationsStore.spotifyConnected.value) {
                loadSpotifyPlaylists()
            }
            checkUpdatesQuietlyOnStartup()
        }

        // Keep Listen Together party playback synchronized & update Discord Rich Presence.
        var lastPartySeq = -1L
        scope.launch {
            DesktopListenTogether.state.collect { party ->
                if (!party.inParty) {
                    lastPartySeq = -1L
                    return@collect
                }
                val pb = party.playback
                if (pb.seq <= lastPartySeq) return@collect
                lastPartySeq = pb.seq
                val track = pb.track ?: return@collect
                val localCurr = currentSong.value
                val targetPos = DesktopListenTogether.partyPositionMs() ?: pb.positionMs
                if (localCurr?.videoId != track.videoId) {
                    val partySong = Song(
                        videoId = track.videoId,
                        title = track.title,
                        artist = track.artist,
                        thumbnailUrl = track.thumbnailUrl,
                    )
                    suppressPartyBroadcast = true
                    playSong(partySong)
                    suppressPartyBroadcast = false
                } else {
                    suppressPartyBroadcast = true
                    if (pb.isPlaying && !audioEngine.isPlaying.value) {
                        audioEngine.resume()
                    } else if (!pb.isPlaying && audioEngine.isPlaying.value) {
                        audioEngine.pause()
                    }
                    if (kotlin.math.abs(audioEngine.playbackPosition.positionMs - targetPos) > 2_500L) {
                        audioEngine.seekTo(targetPos)
                    }
                    suppressPartyBroadcast = false
                }
            }
        }
    }

    fun accountStatsKey(): String? {
        val raw = account.value?.name?.takeIf { it.isNotBlank() }
            ?: DesktopSettings.savedChannelPageId()?.takeIf { it.isNotBlank() }
        return if (signedIn.value) raw else null
    }

    val replayDialogOpen = MutableStateFlow(false)
    val replayStoryOpen = MutableStateFlow(false)
    /** 0 = closed, 1 = Replay '26 Year-in-Review (13 slides), 2 = Period Recap (5 slides) */
    val replayStoryMode = MutableStateFlow(0)
    /** null | "DOWNLOADS" | "MOST_PLAYED" | "FORGOTTEN" | "HEAVY_ROTATION" */
    val localLibraryPage = MutableStateFlow<String?>(null)

    private val shutDownOnce = java.util.concurrent.atomic.AtomicBoolean(false)

    fun shutdown() {
        if (!shutDownOnce.compareAndSet(false, true)) return
        // Stop local media & UI hooks immediately so closing feels instant
        signInJob?.cancel()
        playbackJob?.cancel()
        lyricsJob?.cancel()
        runCatching { audioEngine.close() }
        runCatching { playerHost.videoEngine.stop() }
        runCatching { DesktopWindowsMedia.stop() }
        runCatching { DesktopLanConnect.shutdown() }
        runCatching { DesktopWifiAndConnect.stop() }
        runCatching { vioController.shutdown() }
        persistPlaybackSession()
        // Best-effort quick cloud flush (already persisted locally to desktop-stats.json)
        val statsKey = accountStatsKey()
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                kotlinx.coroutines.withTimeoutOrNull(1_200L) {
                    if (statsKey != null) DesktopStatsStore.syncWithCloud(statsKey)
                }
            }
        }
        runCatching { presence.closeBlocking() }
    }

    private fun publishWindowsMediaNow() {
        val song = currentSong.value
        val dur = audioEngine.durationMs.value.takeIf { it > 0L } ?: song?.durationMillis() ?: 0L
        val pos = if (audioEngine.hasActiveStream()) audioEngine.playbackPosition.positionMs else restoredPendingPositionMs
        DesktopWindowsMedia.publish(
            song = song,
            isPlaying = audioEngine.isPlaying.value,
            positionMs = pos,
            durationMs = dur,
        )
    }

    fun startGoogleSignIn(onCompleted: (() -> Unit)? = null) {
        if (googleSignInInProgress.value) return
        signInJob?.cancel()
        googleSignInInProgress.value = true
        googleSignInStatus.value = "Opening Google Sign-In window..."
        signInJob = scope.launch {
            try {
                when (
                    val res = GoogleDesktopAuth.signInWithGoogle(
                        profileParentDir = DesktopSettings.homeDir,
                        onStatus = { status -> googleSignInStatus.value = status },
                    )
                ) {
                    is GoogleDesktopAuth.Result.Success -> {
                        googleSignInStatus.value = null
                        googleSignInInProgress.value = false
                        applySessionCookie(
                            rawCookie = res.cookieHeader,
                            pageId = res.pageId,
                            dataSyncId = res.dataSyncId,
                            authUser = res.authUser,
                            visitorData = res.visitorData,
                            clientVersion = res.clientVersion,
                        )
                        onCompleted?.invoke()
                    }
                    GoogleDesktopAuth.Result.Cancelled -> {
                        googleSignInStatus.value = "Sign-in window closed before completing login."
                        googleSignInInProgress.value = false
                    }
                    is GoogleDesktopAuth.Result.Failed -> {
                        googleSignInStatus.value = res.reason
                        googleSignInInProgress.value = false
                        showToast(res.reason)
                    }
                }
            } catch (e: CancellationException) {
                googleSignInStatus.value = null
                googleSignInInProgress.value = false
                throw e
            } catch (t: Throwable) {
                val msg = "Google Sign-In error: ${t.message ?: t::class.simpleName}. Use Manual Cookie Fallback below."
                googleSignInStatus.value = msg
                googleSignInInProgress.value = false
                showToast(msg)
            }
        }
    }

    fun cancelGoogleSignIn() {
        signInJob?.cancel()
        googleSignInInProgress.value = false
        googleSignInStatus.value = null
    }

    private fun restoreLastPlaybackSession() {
        val saved = DesktopSettings.loadLastSession() ?: return
        val restoredQueue = saved.queue.map { ps ->
            Song(
                videoId = ps.videoId,
                title = ps.title,
                artist = ps.artist,
                thumbnailUrl = ps.thumbnailUrl,
                durationText = ps.durationText,
                artistId = ps.artistId,
                albumId = ps.albumId,
                albumName = ps.albumName,
                isVideo = ps.isVideo,
                isVideoOrigin = ps.isVideo,
                queueEntryId = UUID.randomUUID().toString(),
            )
        }
        val idx = saved.queueIndex.coerceIn(restoredQueue.indices)
        val song = restoredQueue[idx]
        queue.value = restoredQueue
        queueIndex.value = idx
        currentSong.value = song
        restoredPendingPositionMs = saved.positionMs.coerceAtLeast(0L)
        val dur = saved.durationMs.takeIf { it > 0L } ?: song.durationMillis()
        audioEngine.restorePausedState(restoredPendingPositionMs, dur)
        if (shuffleEnabled.value) shuffleDeck.reshuffle(restoredQueue.size, idx)
        loadLyricsFor(song)
    }

    fun persistPlaybackSession() {
        val list = queue.value
        val idx = queueIndex.value
        if (list.isEmpty() || idx !in list.indices) return
        val pos = if (audioEngine.hasActiveStream()) audioEngine.playbackPosition.positionMs else restoredPendingPositionMs
        val dur = audioEngine.durationMs.value.takeIf { it > 0L } ?: list[idx].durationMillis()
        DesktopSettings.saveLastSession(
            PersistedLastSession(
                queue = list.take(80).map { s ->
                    PersistedDesktopSong(
                        videoId = s.videoId,
                        title = s.title,
                        artist = s.artist,
                        thumbnailUrl = s.thumbnailUrl,
                        durationText = s.durationText,
                        artistId = s.artistId,
                        albumId = s.albumId,
                        albumName = s.albumName,
                        isVideo = s.isVideo,
                    )
                },
                queueIndex = idx.coerceAtMost(79),
                positionMs = pos.coerceAtLeast(0L),
                durationMs = dur.coerceAtLeast(0L),
            ),
        )
    }

    fun showToast(message: String) {
        _toastMessage.value = message
        scope.launch {
            delay(3_200L)
            if (_toastMessage.value == message) _toastMessage.value = null
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun greetingPeriod(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    fun resolvedUserName(): String {
        return DesktopSettings.userName.value.ifBlank { account.value?.name.orEmpty() }.trim()
    }

    fun greetingSubtitle(): String {
        val period = greetingPeriod()
        val name = resolvedUserName()
        return if (name.isNotBlank()) "$period, $name" else period
    }

    private fun pushNavSnapshot() {
        val snap = Triple(route.value, subPage.value, librarySection.value)
        if (navBackStack.lastOrNull() != snap) {
            navBackStack.add(snap)
            if (navBackStack.size > 30) navBackStack.removeAt(0)
        }
        canGoBack.value = navBackStack.isNotEmpty() || subPage.value != null
    }

    fun goBack(): Boolean {
        if (navBackStack.isNotEmpty()) {
            val prev = navBackStack.removeAt(navBackStack.lastIndex)
            route.value = prev.first
            subPage.value = prev.second
            librarySection.value = prev.third
            canGoBack.value = navBackStack.isNotEmpty() || subPage.value != null
            return true
        }
        if (subPage.value != null) {
            subPage.value = null
            canGoBack.value = false
            return true
        }
        return false
    }

    fun navigate(target: DesktopRoute) {
        if (route.value != target || subPage.value != null) {
            pushNavSnapshot()
        }
        route.value = target
        subPage.value = null
        if (target == DesktopRoute.LIBRARY) {
            librarySection.value = DesktopLibrarySection.ALL
        }
        canGoBack.value = navBackStack.isNotEmpty()
        if (target == DesktopRoute.SEARCH) {
            searchFocusTrigger.value++
        }
        if (target == DesktopRoute.EXPLORE && exploreState.value is UiState.Loading) {
            loadExplore()
        }
        if (target == DesktopRoute.LIBRARY && signedIn.value && libraryState.value is UiState.Loading) {
            loadLibrary()
        }
    }

    fun navigateLibrary(section: DesktopLibrarySection) {
        if (route.value != DesktopRoute.LIBRARY || librarySection.value != section || subPage.value != null) {
            pushNavSnapshot()
        }
        route.value = DesktopRoute.LIBRARY
        librarySection.value = section
        subPage.value = null
        canGoBack.value = navBackStack.isNotEmpty()
        if (signedIn.value && libraryState.value is UiState.Loading) {
            loadLibrary()
        }
    }

    fun triggerSearchFocus() {
        nowPlayingOpen.value = false
        if (route.value != DesktopRoute.SEARCH || subPage.value != null) {
            pushNavSnapshot()
        }
        route.value = DesktopRoute.SEARCH
        subPage.value = null
        canGoBack.value = navBackStack.isNotEmpty()
        searchFocusTrigger.value++
    }

    fun refreshAccount() {
        scope.launch { refreshAccountAsync() }
    }

    private suspend fun refreshAccountAsync() {
        val cookie = DesktopSettings.savedCookie()
        signedIn.value = !cookie.isNullOrBlank()
        Innertube.cookie = cookie
        if (cookie.isNullOrBlank()) {
            account.value = null
            accountChannels.value = emptyList()
            activeChannelSelection.value = null
            Innertube.selectChannel(null, null, null)
            libraryState.value = UiState.Success(LibraryPage(emptyList(), emptyList(), emptyList()))
            libraryPlaylists.value = emptyList()
            userPlaylists.value = emptyList()
            return
        }
        YtMusicRepository.account().onSuccess { acc ->
            account.value = acc
            if (DesktopSettings.userName.value.isBlank() && acc.name.isNotBlank()) {
                DesktopSettings.setUserName(acc.name)
            }
        }
        YtMusicRepository.accountChannels().onSuccess { list ->
            accountChannels.value = list
            if (list.isEmpty()) return@onSuccess
            val savedPid = DesktopSettings.savedChannelPageId()
            val savedDsid = DesktopSettings.savedChannelDataSyncId()
            val matchedSaved = if (DesktopSettings.hasSavedChannelSelection()) {
                list.firstOrNull { it.pageId == savedPid && it.dataSyncId == savedDsid }
            } else {
                null
            }
            val chosen = matchedSaved ?: list.firstOrNull { it.activeOnWeb } ?: list.firstOrNull()
            if (chosen != null) {
                val chosenKey = "${chosen.pageId}|${chosen.dataSyncId}"
                val prevKey = activeChannelSelection.value
                activeChannelSelection.value = chosenKey
                Innertube.selectChannel(chosen.pageId, chosen.dataSyncId)
                if (matchedSaved == null) {
                    DesktopSettings.setSelectedChannel(chosen.pageId, chosen.dataSyncId, null)
                }
                if (prevKey != null && prevKey != chosenKey) {
                    loadHome(reset = true)
                    loadLibrary()
                }
            }
        }
    }

    fun switchAccountChannel(channel: AccountChannel) {
        DesktopSettings.setSelectedChannel(channel.pageId, channel.dataSyncId, null)
        Innertube.selectChannel(channel.pageId, channel.dataSyncId)
        activeChannelSelection.value = "${channel.pageId}|${channel.dataSyncId}"
        account.value = account.value?.copy(
            name = channel.name,
            email = channel.subtitle,
            thumbnailUrl = channel.thumbnailUrl ?: account.value?.thumbnailUrl,
        ) ?: Account(channel.name, channel.subtitle, channel.thumbnailUrl)
        libraryPlaylists.value = emptyList()
        userPlaylists.value = emptyList()
        libraryState.value = UiState.Loading
        loadHome(reset = true)
        loadLibrary()
        showToast("Switched to ${channel.name}")
    }

    fun applySessionCookie(
        rawCookie: String,
        pageId: String? = null,
        dataSyncId: String? = null,
        authUser: String? = null,
        visitorData: String? = null,
        clientVersion: String? = null,
    ) {
        val cleaned = rawCookie.trim()
        if (cleaned.isBlank()) {
            showToast("Paste a valid YouTube Music cookie string first.")
            return
        }
        DesktopSettings.setCookie(cleaned)
        DesktopSettings.setSelectedChannel(pageId, dataSyncId, authUser)
        Innertube.cookie = cleaned
        if (pageId != null || dataSyncId != null || authUser != null || visitorData != null || clientVersion != null) {
            Innertube.adoptSessionScope(
                pageId = pageId,
                dataSyncId = dataSyncId,
                authUser = authUser,
                visitorData = visitorData,
                clientVersion = clientVersion,
                loggedIn = true,
            )
            Innertube.selectChannel(pageId, dataSyncId, authUser)
            activeChannelSelection.value = if (pageId != null || dataSyncId != null) "${pageId}|${dataSyncId}" else null
        } else {
            Innertube.selectChannel(null, null, null)
            activeChannelSelection.value = null
        }
        StreamResolver.onSessionChanged()
        signedIn.value = true
        libraryPlaylists.value = emptyList()
        userPlaylists.value = emptyList()
        libraryState.value = UiState.Loading
        signInDialogOpen.value = false
        scope.launch {
            refreshAccountAsync()
            loadHome(reset = true)
            loadLibrary()
        }
        showToast("Signed in to YouTube Music.")
    }

    fun signOut() {
        DesktopSettings.setCookie(null)
        DesktopSettings.setSelectedChannel(null, null, null)
        Innertube.cookie = null
        Innertube.selectChannel(null, null, null)
        StreamResolver.onSessionChanged()
        signedIn.value = false
        account.value = null
        accountChannels.value = emptyList()
        activeChannelSelection.value = null
        userPlaylists.value = emptyList()
        libraryPlaylists.value = emptyList()
        loadHome(reset = true)
        loadLibrary()
        showToast("Signed out of YouTube Music.")
    }

    fun loadHome(reset: Boolean = false) {
        scope.launch {
            if (reset) {
                homeState.value = UiState.Loading
                homeContinuation = null
            } else {
                homeRefreshing.value = true
            }
            val chipParams = selectedHomeChip.value?.params
            val result = YtMusicRepository.home(chipParams)
            val recent = if (chipParams == null) YtMusicRepository.homeRecentlyPlayed().getOrNull() else null
            result.onSuccess { feed ->
                val merged = buildList {
                    if (recent != null && recent.items.isNotEmpty()) add(recent)
                    addAll(feed.shelves.withoutRepeatsOf(this))
                }
                homeState.value = UiState.Success(merged)
                homeContinuation = feed.continuation
                if (chipParams == null && feed.chips.isNotEmpty()) {
                    homeChips.value = feed.chips
                }
            }.onFailure { err ->
                if (homeState.value !is UiState.Success || reset) {
                    homeState.value = UiState.Error(err.message ?: "Failed to load Home feed")
                } else {
                    showToast(err.message ?: "Refresh failed")
                }
            }
            homeRefreshing.value = false
        }
    }

    fun loadMoreHome() {
        val token = homeContinuation ?: return
        if (homeLoadingMore.value) return
        val existing = (homeState.value as? UiState.Success)?.data ?: return
        scope.launch {
            homeLoadingMore.value = true
            YtMusicRepository.moreHome(token).onSuccess { more ->
                val combined = existing + more.shelves.withoutRepeatsOf(existing)
                homeState.value = UiState.Success(combined)
                homeContinuation = more.continuation
            }
            homeLoadingMore.value = false
        }
    }

    fun selectHomeChip(chip: HomeChip?) {
        selectedHomeChip.value = chip
        loadHome(reset = true)
    }

    fun loadExplore() {
        scope.launch {
            if (exploreState.value !is UiState.Success) {
                exploreState.value = UiState.Loading
            } else {
                exploreRefreshing.value = true
            }
            YtMusicRepository.moodAndGenres().onSuccess { sections ->
                exploreState.value = UiState.Success(sections)
                // Enrich all genre tiles asynchronously with bounded concurrency so rows below also receive real artwork.
                val toEnrich = sections.flatMap { it.items }.filter { it.thumbnailUrl.isNullOrBlank() }
                val sem = Semaphore(6)
                toEnrich.forEach { genre ->
                    launch(Dispatchers.IO) {
                        sem.withPermit {
                            val art = YtMusicRepository.moodGenreArtwork(genre.browseId, genre.params).getOrNull()
                                ?: YtMusicRepository.search(genre.title, SearchFilter.PLAYLISTS).getOrNull()
                                    ?.filterIsInstance<SearchResult.Browse>()
                                    ?.firstOrNull { !it.item.thumbnailUrl.isNullOrBlank() }
                                    ?.item?.thumbnailUrl
                            if (!art.isNullOrBlank()) {
                                val curr = (exploreState.value as? UiState.Success)?.data ?: return@withPermit
                                exploreState.value = UiState.Success(
                                    curr.map { sec ->
                                        sec.copy(
                                            items = sec.items.map { item ->
                                                if (item.browseId == genre.browseId && item.params == genre.params) {
                                                    item.copy(thumbnailUrl = art)
                                                } else {
                                                    item
                                                }
                                            },
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }.onFailure { err ->
                if (exploreState.value !is UiState.Success) {
                    exploreState.value = UiState.Error(err.message ?: "Failed to load Explore")
                }
            }
            exploreRefreshing.value = false
        }
    }

    fun openMoodGenre(genre: MoodGenre) {
        pushNavSnapshot()
        subPage.value = DesktopSubPage.MoodCategory(genre)
        canGoBack.value = true
        moodShelvesState.value = UiState.Loading
        scope.launch {
            YtMusicRepository.moodGenreShelves(genre.browseId, genre.params).onSuccess { shelves ->
                moodShelvesState.value = UiState.Success(shelves)
            }.onFailure { err ->
                moodShelvesState.value = UiState.Error(err.message ?: "Failed to load category")
            }
        }
    }

    fun loadLibrary() {
        if (!signedIn.value) {
            libraryState.value = UiState.Success(LibraryPage(emptyList(), emptyList(), emptyList()))
            libraryPlaylists.value = emptyList()
            userPlaylists.value = emptyList()
            playlistsLoading.value = false
            return
        }
        scope.launch {
            if (libraryState.value !is UiState.Success) {
                libraryState.value = UiState.Loading
            } else {
                libraryRefreshing.value = true
            }
            playlistsLoading.value = true

            val playlistsDeferred = async { YtMusicRepository.libraryPlaylistsAll() }
            val libraryDeferred = async { YtMusicRepository.library() }

            playlistsDeferred.await().onSuccess { items ->
                libraryPlaylists.value = items
                userPlaylists.value = InnertubeParser.parseUserPlaylists(items)
                val existingLib = (libraryState.value as? UiState.Success)?.data
                if (existingLib != null && items.isNotEmpty() && existingLib.shelves.none { it.title == YtMusicRepository.PLAYLISTS_SHELF }) {
                    val updatedShelves = listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, items)) + existingLib.shelves
                    libraryState.value = UiState.Success(existingLib.copy(shelves = updatedShelves))
                }
            }
            playlistsLoading.value = false

            libraryDeferred.await().onSuccess { page ->
                val plsSnapshot = libraryPlaylists.value
                val finalPage = if (plsSnapshot.isNotEmpty() && page.shelves.none { it.title == YtMusicRepository.PLAYLISTS_SHELF }) {
                    page.copy(shelves = listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, plsSnapshot)) + page.shelves)
                } else {
                    page
                }
                if (plsSnapshot.isEmpty()) {
                    val shelfItems = finalPage.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items.orEmpty()
                    if (shelfItems.isNotEmpty()) {
                        libraryPlaylists.value = shelfItems
                        userPlaylists.value = InnertubeParser.parseUserPlaylists(shelfItems)
                    }
                }
                libraryState.value = UiState.Success(finalPage)
                finalPage.likedSongs.forEach { song ->
                    likeStatusMap.value = likeStatusMap.value + (song.videoId to LikeStatus.LIKE)
                }
            }.onFailure { err ->
                if (libraryState.value !is UiState.Success) {
                    libraryState.value = UiState.Error(err.message ?: "Failed to load Library")
                }
            }

            // If primary channel yielded zero playlists and the Google login owns a Brand / YouTube channel
            // that wasn't manually pinned yet, auto-probe sibling channels so playlists appear automatically.
            if (libraryPlaylists.value.isEmpty() && !DesktopSettings.hasSavedChannelSelection()) {
                val channels = accountChannels.value.ifEmpty {
                    YtMusicRepository.accountChannels().getOrNull().orEmpty().also { accountChannels.value = it }
                }
                if (channels.size > 1) {
                    val currKey = activeChannelSelection.value
                    for (candidate in channels) {
                        val candKey = "${candidate.pageId}|${candidate.dataSyncId}"
                        if (candKey == currKey) continue
                        Innertube.selectChannel(candidate.pageId, candidate.dataSyncId)
                        val probe = YtMusicRepository.libraryPlaylistsAll().getOrNull().orEmpty()
                        if (probe.isNotEmpty()) {
                            DesktopSettings.setSelectedChannel(candidate.pageId, candidate.dataSyncId, null)
                            activeChannelSelection.value = candKey
                            libraryPlaylists.value = probe
                            userPlaylists.value = InnertubeParser.parseUserPlaylists(probe)
                            YtMusicRepository.account().onSuccess { account.value = it }
                            YtMusicRepository.library().onSuccess { updatedPage ->
                                val withShelf = if (updatedPage.shelves.none { it.title == YtMusicRepository.PLAYLISTS_SHELF }) {
                                    updatedPage.copy(shelves = listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, probe)) + updatedPage.shelves)
                                } else updatedPage
                                libraryState.value = UiState.Success(withShelf)
                            }
                            loadHome(reset = true)
                            break
                        }
                    }
                }
            }

            libraryRefreshing.value = false
        }
    }

    fun openShelfItem(item: ShelfItem, shelfTitle: String = "") {
        val videoId = item.videoId
        val browseId = item.browseId
        if (!videoId.isNullOrBlank()) {
            val song = Song(
                videoId = videoId,
                title = item.title,
                artist = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                isVideo = item.isVideo,
                isVideoOrigin = item.isVideo,
            )
            playSong(song)
            return
        }
        if (!browseId.isNullOrBlank()) {
            val type = when {
                browseId.startsWith("UC") -> BrowseType.ARTIST
                browseId.startsWith("MPREb") -> BrowseType.ALBUM
                else -> BrowseType.PLAYLIST
            }
            openBrowseDetail(browseId, item.title, item.subtitle, item.thumbnailUrl, type)
        }
    }

    fun openBrowseDetail(
        browseId: String,
        title: String = "",
        subtitle: String = "",
        artworkUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
    ) {
        val resolvedType = when {
            type != BrowseType.OTHER -> type
            browseId.startsWith("UC") -> BrowseType.ARTIST
            browseId.startsWith("MPREb") -> BrowseType.ALBUM
            else -> BrowseType.PLAYLIST
        }
        pushNavSnapshot()
        subPage.value = DesktopSubPage.Detail(browseId, title, subtitle, artworkUrl, resolvedType)
        canGoBack.value = true
        detailState.value = UiState.Loading
        scope.launch {
            if (resolvedType == BrowseType.ARTIST) {
                YtMusicRepository.artistPage(browseId).onSuccess { artistPage ->
                    detailState.value = UiState.Success(
                        DetailPage(
                            browseId = browseId,
                            title = artistPage.name ?: title.ifBlank { "Artist" },
                            subtitle = artistPage.monthlyListenerCount ?: artistPage.subscriberCountText ?: subtitle,
                            thumbnailUrl = artistPage.thumbnailUrl ?: artworkUrl,
                            songs = UiState.Success(artistPage.songs),
                            type = BrowseType.ARTIST,
                            sections = artistPage.sections,
                            description = artistPage.description,
                            subscriberCountText = artistPage.subscriberCountText,
                            monthlyListenerCount = artistPage.monthlyListenerCount,
                            subscription = artistPage.subscription,
                        ),
                    )
                }.onFailure { err ->
                    detailState.value = UiState.Error(err.message ?: "Failed to load artist page")
                }
            } else {
                YtMusicRepository.browseSongs(browseId).onSuccess { songPage ->
                    detailState.value = UiState.Success(
                        DetailPage(
                            browseId = browseId,
                            title = songPage.header?.title ?: title.ifBlank { "Collection" },
                            subtitle = songPage.header?.subtitle ?: subtitle,
                            thumbnailUrl = songPage.header?.thumbnailUrl ?: artworkUrl,
                            songs = UiState.Success(songPage.songs),
                            type = resolvedType,
                            continuation = songPage.continuation,
                            suggestedSongs = songPage.suggested,
                            library = songPage.library,
                            description = songPage.description,
                        ),
                    )
                }.onFailure { err ->
                    detailState.value = UiState.Error(err.message ?: "Failed to load tracks")
                }
            }
        }
    }

    fun openArtist(browseId: String?, name: String) {
        if (!browseId.isNullOrBlank()) {
            nowPlayingOpen.value = false
            openBrowseDetail(browseId, title = name, type = BrowseType.ARTIST)
            return
        }
        scope.launch {
            val foundId = YtMusicRepository.findArtistPageId(name).getOrNull()
            if (!foundId.isNullOrBlank()) {
                nowPlayingOpen.value = false
                openBrowseDetail(foundId, title = name, type = BrowseType.ARTIST)
            } else {
                searchQuery.value = name
                searchFilter.value = SearchFilter.ARTISTS
                nowPlayingOpen.value = false
                route.value = DesktopRoute.SEARCH
                subPage.value = null
                submitSearch()
            }
        }
    }

    fun openAlbum(albumId: String) {
        nowPlayingOpen.value = false
        openBrowseDetail(albumId, type = BrowseType.ALBUM)
    }

    fun openAlbumByName(name: String, artist: String = "") {
        val cleanName = name.trim()
        if (cleanName.isBlank() || cleanName.equals("Unknown Album", ignoreCase = true)) return
        val query = if (artist.isNotBlank()) "$cleanName $artist" else cleanName
        scope.launch {
            val found = YtMusicRepository.search(query, SearchFilter.ALBUMS).getOrNull()
                ?.filterIsInstance<SearchResult.Browse>()
                ?.firstOrNull { it.item.browseId.isNotBlank() }
                ?.item?.browseId
            if (!found.isNullOrBlank()) {
                openAlbum(found)
            } else {
                searchQuery.value = query
                searchFilter.value = SearchFilter.ALBUMS
                nowPlayingOpen.value = false
                route.value = DesktopRoute.SEARCH
                subPage.value = null
                submitSearch()
            }
        }
    }

    fun loadMoreDetailSongs() {
        val page = (detailState.value as? UiState.Success)?.data ?: return
        val token = page.continuation ?: return
        if (detailLoadingMore.value) return
        val existingSongs = (page.songs as? UiState.Success)?.data ?: return
        scope.launch {
            detailLoadingMore.value = true
            YtMusicRepository.moreSongs(token).onSuccess { more ->
                val merged = (existingSongs + more.songs).distinctBy { it.videoId + (it.setVideoId ?: "") }
                detailState.value = UiState.Success(
                    page.copy(
                        songs = UiState.Success(merged),
                        continuation = more.continuation,
                    ),
                )
            }
            detailLoadingMore.value = false
        }
    }

    fun toggleSaveDetailRelease(detail: DetailPage) {
        val lib = detail.library ?: return
        val nextSaved = !lib.saved
        detailState.value = UiState.Success(detail.copy(library = lib.copy(saved = nextSaved)))
        scope.launch {
            YtMusicRepository.setSaved(lib.playlistId, nextSaved).onFailure {
                detailState.value = UiState.Success(detail)
                showToast("Couldn't update library state.")
            }
        }
    }

    fun toggleSubscribeArtist(detail: DetailPage) {
        val sub = detail.subscription ?: return
        val next = !sub.subscribed
        detailState.value = UiState.Success(detail.copy(subscription = sub.copy(subscribed = next)))
        scope.launch {
            YtMusicRepository.setSubscribed(sub.channelId, next).onFailure {
                detailState.value = UiState.Success(detail)
                showToast("Couldn't update subscription.")
            }
        }
    }

    // ---- Search ----

    fun onSearchQueryChange(newQuery: String) {
        searchQuery.value = newQuery
        suggestJob?.cancel()
        if (newQuery.isBlank()) {
            searchSuggestions.value = emptyList()
            searchTypeahead.value = emptyList()
            return
        }
        suggestJob = scope.launch {
            delay(220L)
            YtMusicRepository.searchSuggestions(newQuery).onSuccess { list ->
                searchSuggestions.value = list
            }
            YtMusicRepository.searchTypeahead(newQuery).onSuccess { page ->
                searchTypeahead.value = page.rows.take(5)
            }
        }
    }

    fun onSearchFilterChange(filter: SearchFilter) {
        searchFilter.value = filter
        if (searchQuery.value.isNotBlank()) submitSearch()
    }

    fun submitSearch(overrideQuery: String? = null) {
        val q = (overrideQuery ?: searchQuery.value).trim()
        if (q.isBlank()) return
        if (route.value != DesktopRoute.SEARCH || subPage.value != null) {
            pushNavSnapshot()
        }
        route.value = DesktopRoute.SEARCH
        subPage.value = null
        canGoBack.value = navBackStack.isNotEmpty()
        searchQuery.value = q
        searchSuggestions.value = emptyList()
        searchTypeahead.value = emptyList()
        searchJob?.cancel()
        searchResultsState.value = UiState.Loading
        searchScrollResetTrigger.value++
        val filter = searchFilter.value
        searchJob = scope.launch {
            YtMusicRepository.searchPage(q, filter, anonymous = !signedIn.value).onSuccess { page ->
                searchResultsState.value = UiState.Success(page.rows)
                searchContinuation = page.continuation
            }.onFailure { err ->
                searchResultsState.value = UiState.Error(err.message ?: "Search failed")
            }
        }
    }

    fun loadMoreSearch() {
        val token = searchContinuation ?: return
        if (searchLoadingMore.value) return
        val existing = (searchResultsState.value as? UiState.Success)?.data ?: return
        scope.launch {
            searchLoadingMore.value = true
            YtMusicRepository.searchContinuation(token, searchFilter.value).onSuccess { page ->
                searchResultsState.value = UiState.Success((existing + page.rows).distinctBy { row ->
                    when (row) {
                        is SearchResult.TopTrack -> "top:${row.song.videoId}"
                        is SearchResult.Track -> "t:${row.song.videoId}"
                        is SearchResult.Browse -> "b:${row.item.browseId}"
                    }
                })
                searchContinuation = page.continuation
            }
            searchLoadingMore.value = false
        }
    }

    fun recordSearchEntity(item: BrowseItem) {
        val entry = SearchHistoryEntity(
            id = item.browseId,
            title = item.title,
            subtitle = item.subtitle,
            artworkUrl = item.thumbnailUrl,
            entityType = when (item.type) {
                BrowseType.ALBUM -> EntityType.ALBUM
                BrowseType.ARTIST -> EntityType.ARTIST
                BrowseType.PLAYLIST -> EntityType.PLAYLIST
                BrowseType.OTHER -> EntityType.OTHER
            },
        )
        searchHistory.value = (listOf(entry) + searchHistory.value.filterNot { it.id == entry.id }).take(25)
    }

    fun recordSearchTrack(song: Song) {
        val entry = SearchHistoryEntity(
            id = song.videoId,
            title = song.title,
            subtitle = song.artist,
            artworkUrl = song.thumbnailUrl,
            entityType = EntityType.TRACK,
        )
        searchHistory.value = (listOf(entry) + searchHistory.value.filterNot { it.id == entry.id }).take(25)
    }

    fun handleSearchHistoryClick(entity: SearchHistoryEntity) {
        when (entity.entityType) {
            EntityType.TRACK -> {
                playSong(Song(videoId = entity.id, title = entity.title, artist = entity.subtitle, thumbnailUrl = entity.artworkUrl))
            }
            EntityType.ALBUM -> openBrowseDetail(entity.id, entity.title, entity.subtitle, entity.artworkUrl, BrowseType.ALBUM)
            EntityType.ARTIST -> openBrowseDetail(entity.id, entity.title, entity.subtitle, entity.artworkUrl, BrowseType.ARTIST)
            EntityType.PLAYLIST, EntityType.OTHER -> openBrowseDetail(entity.id, entity.title, entity.subtitle, entity.artworkUrl, BrowseType.PLAYLIST)
        }
    }

    fun removeSearchHistory(id: String) {
        searchHistory.value = searchHistory.value.filterNot { it.id == id }
    }

    fun clearSearchHistory() {
        searchHistory.value = emptyList()
    }

    // ---- Queue & Playback ----

    fun playSong(song: Song, expandNowPlaying: Boolean = false) {
        playQueue(listOf(song), 0, expandNowPlaying)
        // Automatically queue radio tracks if Autoplay is enabled so playback never hits a dead end.
        if (autoplayEnabled.value) {
            scope.launch {
                val radioSongs = YtMusicRepository.radio(song.videoId, preferVideo = !preferMusicOnly.value).getOrDefault(emptyList())
                val extras = radioSongs.filter { it.videoId != song.videoId }.map { it.copy(queueEntryId = UUID.randomUUID().toString()) }
                if (extras.isNotEmpty() && currentSong.value?.videoId == song.videoId) {
                    val combined = listOf(queue.value.firstOrNull() ?: song) + extras
                    queue.value = combined
                    queueIndex.value = 0
                    if (shuffleEnabled.value) shuffleDeck.reshuffle(combined.size, 0)
                }
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int, expandNowPlaying: Boolean = false) {
        if (songs.isEmpty()) return
        val idx = startIndex.coerceIn(0, songs.lastIndex)
        val stamped = songs.map { s ->
            if (s.queueEntryId != null) s else s.copy(queueEntryId = UUID.randomUUID().toString())
        }
        queue.value = stamped
        queueIndex.value = idx
        if (shuffleEnabled.value) {
            shuffleDeck.reshuffle(stamped.size, idx)
        }
        startPlaybackAt(idx)
        if (expandNowPlaying) nowPlayingOpen.value = true
    }

    fun playNextInQueue(song: Song) {
        val entry = song.copy(queueEntryId = UUID.randomUUID().toString())
        val current = queue.value.toMutableList()
        if (current.isEmpty()) {
            playSong(entry)
            return
        }
        val insertAt = (queueIndex.value + 1).coerceIn(0, current.size)
        current.add(insertAt, entry)
        queue.value = current
        showToast("Playing \"${song.title}\" next.")
    }

    fun addToQueue(song: Song) {
        val entry = song.copy(queueEntryId = UUID.randomUUID().toString())
        val current = queue.value.toMutableList()
        if (current.isEmpty()) {
            playSong(entry)
            return
        }
        current.add(entry)
        queue.value = current
        showToast("Added \"${song.title}\" to queue.")
    }

    fun jumpToQueueIndex(index: Int) {
        if (index !in queue.value.indices) return
        queueIndex.value = index
        startPlaybackAt(index)
    }

    fun removeFromQueue(index: Int) {
        val current = queue.value.toMutableList()
        if (index !in current.indices) return
        current.removeAt(index)
        if (current.isEmpty()) {
            queue.value = emptyList()
            queueIndex.value = -1
            currentSong.value = null
            audioEngine.stop()
            nowPlayingOpen.value = false
            return
        }
        val currentIdx = queueIndex.value
        val nextIdx = when {
            index < currentIdx -> currentIdx - 1
            index == currentIdx -> currentIdx.coerceAtMost(current.lastIndex)
            else -> currentIdx
        }
        queue.value = current
        queueIndex.value = nextIdx
        if (index == currentIdx) startPlaybackAt(nextIdx)
    }

    fun moveInQueue(from: Int, to: Int) {
        val list = queue.value.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        val item = list.removeAt(from)
        list.add(to, item)
        val curr = queueIndex.value
        val updatedCurr = when (curr) {
            from -> to
            in (to until from) -> curr + 1
            in ((from + 1)..to) -> curr - 1
            else -> curr
        }
        queue.value = list
        queueIndex.value = updatedCurr
    }

    fun clearQueue() {
        val cur = currentSong.value
        if (cur != null) {
            queue.value = listOf(cur)
            queueIndex.value = 0
        } else {
            queue.value = emptyList()
            queueIndex.value = -1
        }
    }

    fun togglePlayPause() {
        val song = currentSong.value
        if (!audioEngine.hasActiveStream() && song != null) {
            resolveAndStartStream(song, startPosMs = restoredPendingPositionMs)
            return
        }
        audioEngine.togglePlayPause()
        persistPlaybackSession()
        publishWindowsMediaNow()
        DesktopLanConnect.notifyPlaybackStateChanged()
        val nowPlaying = audioEngine.isPlaying.value
        val cur = currentSong.value
        if (!suppressPartyBroadcast && DesktopListenTogether.state.value.let { it.inParty && !it.controlsLocked }) {
            if (nowPlaying) DesktopListenTogether.play(audioEngine.playbackPosition.positionMs)
            else DesktopListenTogether.pause(audioEngine.playbackPosition.positionMs)
        }
        scope.launch(Dispatchers.IO) {
            DesktopScrobbleAndPresence.updateDiscordPresence(cur, nowPlaying)
        }
    }

    fun seekTo(ms: Long) {
        val song = currentSong.value
        if (!audioEngine.hasActiveStream() && song != null) {
            restoredPendingPositionMs = ms.coerceAtLeast(0L)
            audioEngine.restorePausedState(restoredPendingPositionMs, audioEngine.durationMs.value)
            persistPlaybackSession()
            return
        }
        audioEngine.seekTo(ms)
        persistPlaybackSession()
        publishWindowsMediaNow()
        DesktopLanConnect.notifyPlaybackStateChanged()
        if (!suppressPartyBroadcast && DesktopListenTogether.state.value.let { it.inParty && !it.controlsLocked }) {
            DesktopListenTogether.seek(ms)
        }
    }

    fun seekFraction(fraction: Float) {
        val dur = audioEngine.durationMs.value
        if (dur > 0L) {
            seekTo((fraction.coerceIn(0f, 1f) * dur).toLong())
        }
    }

    fun nextTrack() {
        val list = queue.value
        if (list.isEmpty()) return
        if (shuffleEnabled.value) {
            val nextIdx = shuffleDeck.next(list.size, queueIndex.value.coerceAtLeast(0), wrapCycle = repeatMode.value == 1)
            if (nextIdx != null && nextIdx in list.indices) {
                queueIndex.value = nextIdx
                startPlaybackAt(nextIdx)
                return
            }
        }
        val curr = queueIndex.value
        if (curr + 1 < list.size) {
            queueIndex.value = curr + 1
            startPlaybackAt(curr + 1)
        } else if (repeatMode.value == 1) {
            queueIndex.value = 0
            startPlaybackAt(0)
        } else if (autoplayEnabled.value) {
            triggerAutoplayContinuation()
        }
    }

    fun previousTrack() {
        val list = queue.value
        if (list.isEmpty()) return
        if (audioEngine.playbackPosition.positionMs > 4_000L) {
            audioEngine.seekTo(0L)
            return
        }
        val curr = queueIndex.value
        val prevIdx = if (curr > 0) curr - 1 else if (repeatMode.value == 1) list.lastIndex else 0
        queueIndex.value = prevIdx
        startPlaybackAt(prevIdx)
    }

    fun toggleShuffle() {
        val next = !shuffleEnabled.value
        DesktopSettings.setShuffleEnabled(next)
        if (next) {
            shuffleDeck.reshuffle(queue.value.size, queueIndex.value.coerceAtLeast(0))
            showToast("True Shuffle enabled (no repeats until all tracks finish).")
        }
    }

    fun reshuffleQueue() {
        shuffleDeck.reshuffle(queue.value.size, queueIndex.value.coerceAtLeast(0))
        showToast("Queue reshuffled.")
    }

    fun cycleRepeat() {
        val next = (repeatMode.value + 1) % 3
        DesktopSettings.setRepeatMode(next)
        DesktopLanConnect.notifyPlaybackStateChanged()
    }

    fun setRepeatModeFromConnect(mode: Int) {
        DesktopSettings.setRepeatMode(mode.coerceIn(0, 2))
    }

    fun playQueueFromConnect(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        playNow: Boolean,
        repeatMode: Int,
        shuffle: Boolean,
    ) {
        if (songs.isEmpty()) return
        DesktopSettings.setRepeatMode(repeatMode.coerceIn(0, 2))
        if (DesktopSettings.shuffleEnabled.value != shuffle) {
            DesktopSettings.setShuffleEnabled(shuffle)
        }
        val idx = startIndex.coerceIn(0, songs.lastIndex)
        val stamped = songs.map { s ->
            if (s.queueEntryId != null) s else s.copy(queueEntryId = UUID.randomUUID().toString())
        }
        queue.value = stamped
        queueIndex.value = idx
        if (shuffle) {
            shuffleDeck.reshuffle(stamped.size, idx)
        }
        val rawSong = stamped[idx]
        restoredPendingPositionMs = positionMs.coerceAtLeast(0L)
        currentSong.value = rawSong
        DesktopStatsStore.recordPlayStart(rawSong)
        playHistory.value = (listOf(rawSong) + playHistory.value.filterNot { it.videoId == rawSong.videoId }).take(60)
        persistPlaybackSession()
        loadLyricsFor(rawSong)
        resolveAndStartStream(rawSong, startPosMs = positionMs.coerceAtLeast(0L), playOnReady = playNow)
        DesktopLanConnect.notifyPlaybackStateChanged()
    }

    fun applyRemoteLikeState(videoId: String, status: LikeStatus) {
        likeStatusMap.value = likeStatusMap.value + (videoId to status)
    }

    fun toggleAutoplay() {
        DesktopSettings.setAutoplay(!autoplayEnabled.value)
    }

    fun togglePreferAudioVideo() {
        val song = currentSong.value ?: return
        val nextMusicOnly = !preferMusicOnly.value
        DesktopSettings.setPreferMusicOnly(nextMusicOnly)
        if (nextMusicOnly) {
            playerHost.videoEngine.stop()
        }
        audioVersionSwitching.value = true
        scope.launch {
            val swapped = runCatching {
                if (nextMusicOnly) {
                    YtMusicRepository.resolveAudio(song)
                } else {
                    YtMusicRepository.resolveVideo(song)
                        ?: run {
                            // Some tracks already carry a video stream on their own videoId.
                            val direct = com.music.bitchord.data.innertube.InnerTubeXResolver.extractVideo(
                                videoId = song.videoId,
                                maxHeight = 720,
                            )
                            if (direct != null) song.copy(isVideo = true, isVideoOrigin = true) else null
                        }
                }
            }.getOrNull()

            if (!nextMusicOnly && swapped == null) {
                DesktopSettings.setPreferMusicOnly(true)
                showToast("No music video version available for \"${song.title}\".")
                audioVersionSwitching.value = false
                return@launch
            }

            val resolved = swapped ?: song
            val updated = resolved.copy(
                queueEntryId = song.queueEntryId ?: UUID.randomUUID().toString(),
                isVideo = !nextMusicOnly,
                isVideoOrigin = resolved.isVideoOrigin || !nextMusicOnly,
            )
            val idx = queueIndex.value
            if (idx in queue.value.indices) {
                val copy = queue.value.toMutableList()
                copy[idx] = updated
                queue.value = copy
            }
            if (updated.videoId != song.videoId) {
                val resumeMs = audioEngine.playbackPosition.positionMs
                currentSong.value = updated
                resolveAndStartStream(updated, resumeMs)
            } else {
                currentSong.value = updated
            }
            if (!nextMusicOnly) {
                openBasicPreviewDirect()
            }
            audioVersionSwitching.value = false
        }
    }

    fun toggleLikeCurrent() {
        val song = currentSong.value ?: return
        toggleLike(song)
    }

    fun openSettingsCategory(categoryKey: String) {
        requestedSettingsCategory.value = categoryKey
        navigate(DesktopRoute.SETTINGS)
    }

    fun toggleMiniPlayer(defaultDrawer: MiniPlayerDrawer? = null) {
        if (currentSong.value == null) return
        val nextOpen = !miniPlayerOpen.value
        miniPlayerOpen.value = nextOpen
        if (nextOpen && defaultDrawer != null) {
            miniPlayerDrawer.value = defaultDrawer
        }
    }

    fun clearUpcomingQueue() {
        val idx = queueIndex.value
        val active = queue.value.getOrNull(idx) ?: return
        queue.value = listOf(active)
        queueIndex.value = 0
        persistPlaybackSession()
        showToast("Cleared upcoming queue.")
    }

    fun clearPlayHistory() {
        playHistory.value = emptyList()
    }

    fun openRadioStationDetail(
        title: String,
        query: String,
        subtitle: String,
        artworkUrl: String? = null,
        seed: Song? = null,
    ) {
        pushNavSnapshot()
        subPage.value = DesktopSubPage.Detail(
            browseId = "radio:${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
            seedTitle = title,
            seedSubtitle = subtitle,
            seedArt = artworkUrl,
            seedType = BrowseType.PLAYLIST,
        )
        canGoBack.value = true
        detailState.value = UiState.Loading
        scope.launch {
            val songs = runCatching {
                when {
                    seed != null -> YtMusicRepository.radio(seed.videoId, preferVideo = !preferMusicOnly.value).getOrDefault(emptyList())
                    else -> {
                        val direct = YtMusicRepository.searchPage("$query songs", SearchFilter.SONGS, anonymous = !signedIn.value)
                            .getOrNull()?.rows.orEmpty()
                            .mapNotNull {
                                when (it) {
                                    is SearchResult.TopTrack -> it.song
                                    is SearchResult.Track -> it.song
                                    is SearchResult.Browse -> null
                                }
                            }
                        if (direct.isNotEmpty() && direct.first().videoId.isNotBlank()) {
                            val radioMore = YtMusicRepository.radio(direct.first().videoId, preferVideo = !preferMusicOnly.value).getOrDefault(emptyList())
                            (direct + radioMore).distinctBy { it.videoId }
                        } else {
                            direct
                        }
                    }
                }
            }.getOrDefault(emptyList())
            val heroArt = artworkUrl ?: songs.firstOrNull()?.thumbnailUrl
            detailState.value = UiState.Success(
                DetailPage(
                    browseId = "radio:${title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                    title = title,
                    subtitle = subtitle,
                    thumbnailUrl = heroArt,
                    songs = UiState.Success(songs),
                    type = BrowseType.PLAYLIST,
                    description = "Continuous live VetroWave Radio mix curated from YouTube Music.",
                ),
            )
        }
    }

    fun startRadioStation(seed: Song?, title: String) {
        if (seed != null) {
            showToast("Starting $title...")
            playSong(seed)
            return
        }
        scope.launch {
            showToast("Tuning $title...")
            val query = if (title.contains("VetroWave", ignoreCase = true)) {
                title.replace("VetroWave", "", ignoreCase = true).trim().ifBlank { "Top Hits" } + " radio mix"
            } else {
                "$title radio mix"
            }
            YtMusicRepository.searchPage(query, SearchFilter.SONGS, anonymous = !signedIn.value)
                .onSuccess { page ->
                    val songs = page.rows.mapNotNull {
                        when (it) {
                            is SearchResult.TopTrack -> it.song
                            is SearchResult.Track -> it.song
                            is SearchResult.Browse -> null
                        }
                    }
                    if (songs.isNotEmpty()) {
                        playQueue(songs, 0)
                        return@onSuccess
                    }
                }
            val fallback = (homeState.value as? UiState.Success)?.data
                ?.flatMap { it.items }
                ?.firstOrNull { !it.videoId.isNullOrBlank() }
            if (fallback?.videoId != null) {
                playSong(
                    Song(
                        videoId = fallback.videoId!!,
                        title = fallback.title,
                        artist = fallback.subtitle,
                        thumbnailUrl = fallback.thumbnailUrl,
                        isVideo = fallback.isVideo,
                    ),
                )
            } else if (currentSong.value != null) {
                playSong(currentSong.value!!)
            } else {
                showToast("No tracks found for $title")
            }
        }
    }

    fun toggleLike(song: Song) {
        if (!signedIn.value) {
            showToast("Sign in to YouTube Music to save likes.")
            return
        }
        val currentStatus = likeStatusMap.value[song.videoId] ?: LikeStatus.INDIFFERENT
        val target = if (currentStatus == LikeStatus.LIKE) LikeStatus.INDIFFERENT else LikeStatus.LIKE
        likeStatusMap.value = likeStatusMap.value + (song.videoId to target)
        DesktopLanConnect.notifyLikeChanged(song.videoId, target == LikeStatus.LIKE)
        scope.launch {
            YtMusicRepository.rate(song.videoId, target).onFailure {
                likeStatusMap.value = likeStatusMap.value + (song.videoId to currentStatus)
                showToast("Couldn't update like rating.")
            }
        }
    }

    fun toggleDislike(song: Song) {
        if (!signedIn.value) {
            showToast("Sign in to YouTube Music to dislike tracks.")
            return
        }
        val currentStatus = likeStatusMap.value[song.videoId] ?: LikeStatus.INDIFFERENT
        val target = if (currentStatus == LikeStatus.DISLIKE) LikeStatus.INDIFFERENT else LikeStatus.DISLIKE
        likeStatusMap.value = likeStatusMap.value + (song.videoId to target)
        scope.launch {
            YtMusicRepository.rate(song.videoId, target).onSuccess {
                if (target == LikeStatus.DISLIKE && currentSong.value?.videoId == song.videoId) nextTrack()
            }.onFailure {
                likeStatusMap.value = likeStatusMap.value + (song.videoId to currentStatus)
            }
        }
    }

    fun createPlaylist(title: String, privacy: PlaylistPrivacy, initialSong: Song? = null) {
        if (title.isBlank()) return
        scope.launch {
            YtMusicRepository.createPlaylist(title.trim(), privacy, listOfNotNull(initialSong?.videoId))
                .onSuccess {
                    createPlaylistDialogOpen.value = false
                    songForPlaylistPicker.value = null
                    showToast("Created playlist \"$title\".")
                    loadLibrary()
                }
                .onFailure { err ->
                    showToast("Couldn't create playlist: ${err.message}")
                }
        }
    }

    fun addSongToPlaylist(playlist: UserPlaylist, song: Song) {
        scope.launch {
            YtMusicRepository.addToPlaylist(playlist.playlistId, listOf(song.videoId))
                .onSuccess {
                    songForPlaylistPicker.value = null
                    showToast("Added \"${song.title}\" to ${playlist.title}.")
                }
                .onFailure { err ->
                    showToast("Failed to add to playlist: ${err.message}")
                }
        }
    }

    fun connectSpotify() {
        if (spotifyConnectInProgress.value) return
        spotifyConnectInProgress.value = true
        spotifyConnectStatus.value = "Opening Spotify sign-in..."
        scope.launch {
            try {
                when (
                    val res = DesktopSpotifyAuth.connectSpotify(
                        profileParentDir = DesktopSettings.homeDir,
                        onStatus = { spotifyConnectStatus.value = it },
                    )
                ) {
                    is DesktopSpotifyAuth.AuthResult.Success -> {
                        DesktopIntegrationsStore.setSpotifyCredentials(res.spdc, res.bearer, "")
                        spotifyConnectStatus.value = null
                        showToast("Connected to Spotify!")
                        loadSpotifyPlaylists()
                    }
                    is DesktopSpotifyAuth.AuthResult.Cancelled -> {
                        spotifyConnectStatus.value = null
                        showToast("Spotify sign-in cancelled.")
                    }
                    is DesktopSpotifyAuth.AuthResult.Failed -> {
                        spotifyConnectStatus.value = res.reason
                        showToast(res.reason)
                    }
                }
            } finally {
                spotifyConnectInProgress.value = false
            }
        }
    }

    fun connectSpotifyManualCookie(spdcCookie: String) {
        val clean = spdcCookie.trim().removePrefix("sp_dc=")
        if (clean.isBlank()) {
            showToast("Paste a non-empty sp_dc token.")
            return
        }
        DesktopIntegrationsStore.setSpotifyCredentials(clean, "", "")
        showToast("Saved Spotify session token.")
        loadSpotifyPlaylists()
    }

    fun disconnectSpotify() {
        DesktopIntegrationsStore.disconnectSpotify()
        spotifyPlaylistsState.value = UiState.Success(emptyList())
        showToast("Disconnected Spotify account.")
    }

    fun loadSpotifyPlaylists() {
        if (!DesktopIntegrationsStore.spotifyConnected.value) return
        scope.launch {
            spotifyPlaylistsState.value = UiState.Loading
            runCatching { SpotifyLibrary.playlists() }
                .onSuccess { spotifyPlaylistsState.value = UiState.Success(it) }
                .onFailure { spotifyPlaylistsState.value = UiState.Error(it.message ?: "Could not fetch Spotify library") }
        }
    }

    fun openSpotifyPlaylist(playlist: SpotifyPlaylist) {
        pushNavSnapshot()
        val fakeBrowseId = "spotify:playlist:${playlist.id}"
        subPage.value = DesktopSubPage.Detail(
            browseId = fakeBrowseId,
            seedTitle = playlist.name,
            seedSubtitle = playlist.owner?.let { "Spotify · $it" } ?: "Spotify Playlist",
            seedArt = playlist.imageUrl,
            seedType = BrowseType.PLAYLIST,
        )
        canGoBack.value = true
        detailState.value = UiState.Loading
        scope.launch {
            runCatching {
                val rawTracks = SpotifyLibrary.tracks(playlist.id)
                val asImportTracks = rawTracks.map { com.music.bitchord.data.spotify.SpotifyImportTrack(it.title, it.artist) }
                val (songs, _) = SpotifyImporter.resolveToSongs(asImportTracks.take(100), null) { _, _ -> }
                val highCover = runCatching { SpotifyLibrary.cover(playlist.id) }.getOrNull() ?: playlist.imageUrl
                DetailPage(
                    browseId = fakeBrowseId,
                    title = playlist.name,
                    subtitle = playlist.owner?.let { "Spotify · $it · ${songs.size} tracks" } ?: "Spotify · ${songs.size} tracks",
                    thumbnailUrl = highCover ?: songs.firstOrNull()?.thumbnailUrl,
                    songs = UiState.Success(songs),
                    type = BrowseType.PLAYLIST,
                    description = "Synced live from your Spotify account.",
                )
            }.onSuccess { detailState.value = UiState.Success(it) }
                .onFailure { detailState.value = UiState.Error(it.message ?: "Failed to load Spotify tracks") }
        }
    }

    fun openImportedPlaylist(playlist: PersistedImportedPlaylist) {
        pushNavSnapshot()
        subPage.value = DesktopSubPage.Detail(
            browseId = playlist.id,
            seedTitle = playlist.title,
            seedSubtitle = "${playlist.sourceLabel} · ${playlist.songs.size} tracks",
            seedArt = playlist.thumbnailUrl ?: playlist.songs.firstOrNull()?.thumbnailUrl,
            seedType = BrowseType.PLAYLIST,
        )
        canGoBack.value = true
        detailState.value = UiState.Success(
            DetailPage(
                browseId = playlist.id,
                title = playlist.title,
                subtitle = "${playlist.sourceLabel} · ${playlist.songs.size} tracks",
                thumbnailUrl = playlist.thumbnailUrl ?: playlist.songs.firstOrNull()?.thumbnailUrl,
                songs = UiState.Success(playlist.songs),
                type = BrowseType.PLAYLIST,
                description = "Imported into VetroWave Desktop (${playlist.sourceLabel}).",
            ),
        )
    }

    suspend fun importAndSavePlaylist(
        rawLink: String,
        privacy: PlaylistPrivacy,
        languageHint: String?,
        onStatus: (String) -> Unit,
    ): Result<DesktopPlaylistImporter.ImportedPlaylistResult> = runCatching {
        val result = DesktopPlaylistImporter.importFromLink(rawLink, languageHint, onStatus)
        val localId = "local:import:${UUID.randomUUID()}"
        val saved = PersistedImportedPlaylist(
            id = result.directYoutubeBrowseId ?: localId,
            title = result.title,
            sourceLabel = result.sourceLabel,
            thumbnailUrl = result.songs.firstOrNull()?.thumbnailUrl,
            tracks = result.songs.map { PersistedImportedTrack.from(it) },
        )
        DesktopIntegrationsStore.saveImportedPlaylist(saved)
        if (signedIn.value && result.directYoutubeBrowseId == null) {
            onStatus("Saving \"${result.title}\" to YouTube Music...")
            val createdId = YtMusicRepository.createPlaylist(
                title = result.title,
                privacy = privacy,
                videoIds = result.songs.map { it.videoId }.distinct(),
            ).getOrNull()
            if (!createdId.isNullOrBlank()) {
                loadLibrary()
                openBrowseDetail(createdId, result.title, result.sourceLabel, saved.thumbnailUrl, BrowseType.PLAYLIST)
                return@runCatching result
            }
        }
        openImportedPlaylist(saved)
        result
    }

    private fun startPlaybackAt(index: Int) {
        val rawSong = queue.value.getOrNull(index) ?: return
        restoredPendingPositionMs = 0L
        currentSong.value = rawSong
        DesktopStatsStore.recordPlayStart(rawSong)
        playHistory.value = (listOf(rawSong) + playHistory.value.filterNot { it.videoId == rawSong.videoId }).take(60)
        persistPlaybackSession()
        loadLyricsFor(rawSong)
        resolveAndStartStream(rawSong, startPosMs = 0L)
        DesktopLanConnect.notifyPlaybackStateChanged()
        if (!suppressPartyBroadcast && DesktopListenTogether.state.value.let { it.inParty && !it.controlsLocked }) {
            DesktopListenTogether.setTrack(rawSong, positionMs = 0L, isPlaying = true)
        }
        scope.launch(Dispatchers.IO) {
            DesktopCanvasCache.prewarm(rawSong)
            queue.value.getOrNull(index + 1)?.let { DesktopCanvasCache.prewarm(it) }
            DesktopScrobbleAndPresence.submitListenBrainz(rawSong, nowPlaying = true)
            DesktopScrobbleAndPresence.updateDiscordPresence(rawSong, true)
        }
    }

    private fun resolveAndStartStream(song: Song, startPosMs: Long, playOnReady: Boolean = true) {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            audioEngine.isLoading.value = true
            try {
                val resolvedSong = if (preferMusicOnly.value && song.isVideo) {
                    val audio = runCatching { YtMusicRepository.resolveAudio(song) }.getOrDefault(song)
                    audio.copy(queueEntryId = song.queueEntryId).also { updated ->
                        currentSong.value = updated
                        val idx = queueIndex.value
                        if (idx in queue.value.indices) {
                            val mut = queue.value.toMutableList()
                            mut[idx] = updated
                            queue.value = mut
                        }
                    }
                } else {
                    song
                }

                if (song.videoId.startsWith("local:")) {
                    val localPath = song.videoId.removePrefix("local:")
                    currentSong.value = song
                    audioEngine.loadAndPlay(
                        url = localPath,
                        headers = emptyMap(),
                        knownDurationMs = song.durationMillis(),
                        loudnessDb = null,
                        startPositionMs = startPosMs,
                    )
                    if (!playOnReady) {
                        audioEngine.pause()
                    }
                    return@launch
                }

                val activeSong = resolvedSong
                // Resolve playable audio stream immediately without waiting on metadata enrichment (fast song start)
                scope.launch {
                    val enriched = runCatching { YtMusicRepository.trackLinks(resolvedSong.videoId).getOrNull() }.getOrNull()
                    if (enriched != null && currentSong.value?.videoId == resolvedSong.videoId) {
                        currentSong.value = resolvedSong.copy(
                            artistId = resolvedSong.artistId ?: enriched.artistId,
                            artists = resolvedSong.artists.ifEmpty { enriched.artists },
                            albumId = resolvedSong.albumId ?: enriched.albumId,
                            albumName = resolvedSong.albumName ?: enriched.albumName,
                            durationText = resolvedSong.durationText ?: enriched.durationText,
                        )
                    }
                }

                val streamUrl = StreamResolver.resolve(activeSong.videoId)
                val headers = StreamResolver.mediaHeadersFor(streamUrl)
                val loudness = StreamResolver.loudnessDbFor(activeSong.videoId)
                val knownDur = activeSong.durationMillis()
                audioEngine.loadAndPlay(
                    url = streamUrl,
                    headers = headers,
                    knownDurationMs = knownDur,
                    loudnessDb = loudness,
                    startPositionMs = startPosMs,
                )
                if (!playOnReady) {
                    audioEngine.pause()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                audioEngine.isLoading.value = false
                audioEngine.lastError.value = e.message ?: "Unable to resolve audio stream"
                showToast("Playback error: ${e.message ?: "Stream unavailable"}")
            }
        }
    }

    private suspend fun handleTrackEnded() {
        if (sleepTimerAfterTrack.value) {
            sleepTimerAfterTrack.value = false
            sleepTimerMinutes.value = null
            sleepTimerDeadlineMs.value = null
            audioEngine.pause()
            audioEngine.setVolume(DesktopSettings.volume.value)
            showToast("Sleep timer paused after track ended.")
            persistPlaybackSession()
            return
        }
        val list = queue.value
        if (list.isEmpty()) return
        if (repeatMode.value == 2) {
            startPlaybackAt(queueIndex.value.coerceAtLeast(0))
            return
        }
        val curr = queueIndex.value
        if (shuffleEnabled.value) {
            val nextIdx = shuffleDeck.next(list.size, curr.coerceAtLeast(0), wrapCycle = repeatMode.value == 1)
            if (nextIdx != null && nextIdx in list.indices) {
                queueIndex.value = nextIdx
                startPlaybackAt(nextIdx)
                return
            }
        }
        if (curr + 1 < list.size) {
            queueIndex.value = curr + 1
            startPlaybackAt(curr + 1)
        } else if (repeatMode.value == 1) {
            if (shuffleEnabled.value) shuffleDeck.reshuffle(list.size, 0)
            queueIndex.value = 0
            startPlaybackAt(0)
        } else if (autoplayEnabled.value) {
            triggerAutoplayContinuation()
        }
    }

    private fun triggerAutoplayContinuation() {
        if (autoplayLoading) return
        val seed = currentSong.value ?: queue.value.lastOrNull() ?: return
        autoplayLoading = true
        scope.launch {
            try {
                val existingIds = queue.value.map { it.videoId }.toSet()
                val radio = YtMusicRepository.radio(seed.videoId, preferVideo = !preferMusicOnly.value).getOrDefault(emptyList())
                val fresh = radio.filterNot { it.videoId in existingIds }
                    .map { it.copy(queueEntryId = UUID.randomUUID().toString()) }
                if (fresh.isNotEmpty()) {
                    val startNextAt = queue.value.size
                    queue.value = queue.value + fresh
                    queueIndex.value = startNextAt
                    startPlaybackAt(startNextAt)
                } else {
                    showToast("End of queue reached.")
                }
            } finally {
                autoplayLoading = false
            }
        }
    }

    fun loadLyricsFor(song: Song, forcedProvider: LyricsSource? = null) {
        lyricsJob?.cancel()
        if (forcedProvider == null) {
            lyricsLines.value = null
            lyricsSource.value = null
            lyricsUnavailable.value = false
            lyricsProviderStates.value = LyricsSource.offered.associateWith { LyricsProviderState.NOT_FETCHED }
        }
        lyricsJob = scope.launch {
            val order = if (forcedProvider != null) {
                listOf(forcedProvider) + DesktopSettings.lyricsSourceOrder.value.filter { it != forcedProvider }
            } else {
                DesktopSettings.lyricsSourceOrder.value
            }
            val result = LyricsRepository.lyrics(
                videoId = song.videoId,
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMillis().coerceAtLeast(audioEngine.durationMs.value),
                album = song.albumName,
                sources = LyricsSource.offered.toSet(),
                order = order,
                prioritizeSyllableSync = true,
                onSourceStarted = { src ->
                    lyricsProviderStates.value = lyricsProviderStates.value + (src to LyricsProviderState.FETCHING)
                },
                onSourceResult = { src, res ->
                    val nextState = if (res != null && res.lines.isNotEmpty()) LyricsProviderState.FOUND else LyricsProviderState.NOT_FOUND
                    lyricsProviderStates.value = lyricsProviderStates.value + (src to nextState)
                },
                onSourceCancelled = { src ->
                    if (lyricsProviderStates.value[src] == LyricsProviderState.FETCHING) {
                        lyricsProviderStates.value = lyricsProviderStates.value + (src to LyricsProviderState.NOT_FETCHED)
                    }
                },
            )
            if (result != null && result.lines.isNotEmpty()) {
                lyricsLines.value = result.lines
                lyricsSource.value = result.source
                lyricsUnavailable.value = false
            } else {
                lyricsLines.value = emptyList()
                lyricsSource.value = null
                lyricsUnavailable.value = true
            }
        }
    }

    fun selectLyricsProvider(provider: LyricsSource) {
        val song = currentSong.value ?: return
        val newOrder = listOf(provider) + DesktopSettings.lyricsSourceOrder.value.filter { it != provider }
        DesktopSettings.setLyricsSourceOrder(newOrder)
        loadLyricsFor(song, forcedProvider = provider)
    }

    fun openLyricsDirect() {
        nowPlayingOpen.value = true
        nowPlayingLyricsOpen.value = true
        nowPlayingLyricsFocusRequest.value++
    }

    fun openBasicPreviewDirect() {
        nowPlayingOpen.value = true
        if (mainRightDrawer.value == MainRightDrawer.LYRICS) {
            nowPlayingLyricsOpen.value = true
            nowPlayingLyricsFocusRequest.value++
        } else {
            nowPlayingLyricsOpen.value = false
            nowPlayingMainFocusRequest.value++
        }
    }

    companion object {
        private fun normalizedPlaylistKey(browseId: String?, title: String): String {
            val cleanId = browseId?.trim()?.removePrefix("VL")?.takeIf { it.isNotBlank() }
            return cleanId ?: "title:${title.trim().lowercase()}"
        }

        /**
         * Combines full YouTube Music library playlist cards (`FEmusic_liked_playlists` including
         * Liked Music, saved playlists, and mixes), editable [UserPlaylist] entries, and any playlist
         * shelf items already inside [LibraryPage] into one deduplicated ordered list.
         */
        fun mergeYouTubePlaylistCards(
            libraryPlaylists: List<ShelfItem>,
            userPlaylists: List<UserPlaylist>,
            libraryPage: LibraryPage? = null,
        ): List<ShelfItem> {
            val directShelf = libraryPage?.shelves
                ?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
                ?.items
                .orEmpty()
            val extraShelfPlaylists = libraryPage?.shelves
                ?.flatMap { it.items }
                ?.filter { item ->
                    val id = item.browseId.orEmpty()
                    id.startsWith("VL") || id.startsWith("PL") || id == "LM"
                }
                .orEmpty()
            val userCards = userPlaylists.map {
                ShelfItem(
                    title = it.title,
                    subtitle = it.subtitle.ifBlank { "YouTube Playlist" },
                    thumbnailUrl = it.thumbnailUrl,
                    videoId = null,
                    browseId = it.browseId,
                )
            }
            return (libraryPlaylists + userCards + directShelf + extraShelfPlaylists)
                .distinctBy { normalizedPlaylistKey(it.browseId, it.title) }
        }
    }
}
