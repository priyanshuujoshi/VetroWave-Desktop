package me.priyanshu.vetrowave.desktop.state

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.music.bitchord.data.canvas.CanvasArtwork
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsTranslation
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.ui.AppUiHost
import com.music.bitchord.ui.player.AudioOutputDevice
import com.music.bitchord.ui.player.AudioOutputKind
import com.music.bitchord.ui.player.CanvasVideoSpec
import com.music.bitchord.ui.player.LyricsRomanizationResult
import com.music.bitchord.ui.player.LyricsTranslationResult
import com.music.bitchord.ui.player.MusicVideoQualityUi
import com.music.bitchord.ui.player.OutputFormatUi
import com.music.bitchord.ui.player.PartyUi
import com.music.bitchord.ui.player.PlayerHost
import com.music.bitchord.ui.player.SystemVolume
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine
import me.priyanshu.vetrowave.desktop.video.DesktopVideoEngine

class DesktopAppUiHost : AppUiHost {
    override val swipeToPlayNext = MutableStateFlow(false)
    override val pinnedPlaylists = MutableStateFlow<List<String>>(emptyList())
    override val librarySort = MutableStateFlow(LibrarySort.DEFAULT)

    @Composable
    override fun downloadedIds(): Set<String> = emptySet()
}

class DesktopPlayerHost(
    private val engine: DesktopAudioEngine,
    private val onToast: (String) -> Unit,
    private val onOpenOutputPicker: () -> Unit,
) : PlayerHost {

    val videoEngine = DesktopVideoEngine(engine)

    override val settings = DesktopSettings.playerSettingsSource

    override val musicVideoSupported: Boolean get() = true

    override fun showsMusicVideoPicture(videoId: String): Boolean =
        !DesktopSettings.preferMusicOnly.value

    override val musicVideoAspect: StateFlow<Float> get() = videoEngine.aspect

    override val musicVideoQuality: StateFlow<MusicVideoQualityUi> get() = videoEngine.quality

    override fun setMusicVideoQuality(height: Int?) = videoEngine.setPreferredHeight(height)

    @Composable
    override fun MusicVideo(videoId: String, fit: Boolean, onRenderedChanged: (Boolean) -> Unit, modifier: Modifier) {
        val frame by videoEngine.currentFrame
        val renderedId by videoEngine.renderedVideoId.collectAsState()

        DisposableEffect(videoId) {
            videoEngine.attachSurface(videoId)
            onDispose {
                videoEngine.detachSurface(videoId)
                onRenderedChanged(false)
            }
        }

        val rendered = renderedId == videoId && frame != null
        LaunchedEffect(rendered, videoId) {
            onRenderedChanged(rendered)
        }

        val bitmap = frame
        if (rendered && bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                modifier = modifier,
            )
        } else {
            Box(
                modifier = modifier.background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }

    override fun cachedCanvas(song: Song): CanvasArtwork? =
        DesktopCanvasCache.get(song)

    override suspend fun canvasFor(song: Song): CanvasArtwork? =
        DesktopCanvasCache.fetch(song)

    @Composable
    override fun CanvasVideo(spec: CanvasVideoSpec, modifier: Modifier) {
        DesktopAnimatedCanvasView(
            videoUrl = spec.canvas.url,
            isPlaying = spec.isPlaying,
            modifier = modifier,
            onRenderedChanged = spec.onRenderedChanged,
        )
    }

    @Composable
    override fun rememberRemoteArtworkUrl(song: Song?): String? = song?.thumbnailUrl

    private val _volumeLevel = MutableStateFlow(DesktopSettings.volume.value)
    override val volume: SystemVolume = object : SystemVolume {
        override val level: StateFlow<Float> = _volumeLevel.asStateFlow()
        override fun set(level: Float) {
            val clamped = level.coerceIn(0f, 1f)
            _volumeLevel.value = clamped
            DesktopSettings.setVolume(clamped)
            engine.setVolume(clamped)
        }
        override fun refresh() {
            _volumeLevel.value = DesktopSettings.volume.value
        }
    }

    @Composable
    override fun rememberAudioOutputs(): List<AudioOutputDevice> {
        val active by DesktopSettings.selectedOutputDevice.collectAsState()
        val devices = androidx.compose.runtime.remember { DesktopAudioEngine.availableOutputDevices() }
        val list = buildList {
            add(
                AudioOutputDevice(
                    id = -1,
                    name = "System Default",
                    kind = AudioOutputKind.WIRED,
                    isActive = active.isNullOrBlank(),
                ),
            )
            devices.forEachIndexed { idx, name ->
                val kind = when {
                    name.contains("Bluetooth", ignoreCase = true) -> AudioOutputKind.BLUETOOTH
                    name.contains("USB", ignoreCase = true) -> AudioOutputKind.USB
                    name.contains("HDMI", ignoreCase = true) || name.contains("NVIDIA", ignoreCase = true) -> AudioOutputKind.HDMI
                    else -> AudioOutputKind.WIRED
                }
                add(AudioOutputDevice(id = idx, name = name, kind = kind, isActive = active == name))
            }
        }
        return list
    }

    @Composable
    override fun rememberOutputPicker(onOpen: () -> Unit): () -> Unit = {
        onOpen()
        onOpenOutputPicker()
    }

    override fun selectAudioOutput(id: Int?) {
        val devices = DesktopAudioEngine.availableOutputDevices()
        val picked = if (id == null || id < 0) null else devices.getOrNull(id)
        DesktopSettings.setSelectedOutputDevice(picked)
        engine.selectOutputDevice(picked)
        showMessage("Audio output: ${picked ?: "System Default"}")
    }

    override val outputFormat = MutableStateFlow(
        OutputFormatUi(summary = "48 kHz · 16-bit PCM Stereo", bitPerfect = false),
    )

    override val party = MutableStateFlow(PartyUi())

    override suspend fun translateLyrics(
        trackId: String,
        lines: List<LyricLine>,
        targetLanguageTag: String,
    ): LyricsTranslationResult =
        when (val result = LyricsTranslation.translate(trackId, lines, targetLanguageTag)) {
            is LyricsTranslation.Result.Translated -> LyricsTranslationResult.Translated(result.lines)
            is LyricsTranslation.Result.SameLanguage -> LyricsTranslationResult.SameLanguage(result.language)
            LyricsTranslation.Result.Unavailable -> LyricsTranslationResult.Unavailable
        }

    override suspend fun romanizeLyrics(
        trackId: String,
        lines: List<LyricLine>,
        targetLanguageTag: String,
    ): LyricsRomanizationResult =
        when (val result = LyricsTranslation.romanize(trackId, lines, targetLanguageTag)) {
            is LyricsTranslation.RomanizationResult.Romanized -> LyricsRomanizationResult.Romanized(result.lines)
            LyricsTranslation.RomanizationResult.AlreadyRomanized -> LyricsRomanizationResult.AlreadyRomanized
            LyricsTranslation.RomanizationResult.Unavailable -> LyricsRomanizationResult.Unavailable
        }

    override fun showMessage(message: String) = onToast(message)

    override suspend fun bestPartMs(song: Song): Long? = DesktopBestParts.startFor(song)

    @Composable
    override fun AudioPipelineDialog(hazeState: HazeState, isPlaying: Boolean, onDismiss: () -> Unit) {
        val quality by DesktopSettings.audioQuality.collectAsState()
        val device by DesktopSettings.selectedOutputDevice.collectAsState()
        val vetroPerfect by DesktopSettings.vetroPerfectOutput.collectAsState()
        val normalize by DesktopSettings.normalizeLoudness.collectAsState()
        val eqOn by DesktopSettings.eqEnabled.collectAsState()
        val karaokeOn by DesktopSettings.karaokeEnabled.collectAsState()
        val karaokeAmt by DesktopSettings.karaokeVocalReduction.collectAsState()
        val smartFade by DesktopSettings.smartFadeEnabled.collectAsState()
        val crossfadeSec by DesktopSettings.crossfadeSeconds.collectAsState()

        @Composable
        fun PipelineRow(label: String, value: String, highlight: Boolean = false) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                Text(
                    value,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (highlight) Color(0xFF4ADE80) else Color.White,
                )
            }
        }

        Dialog(onDismissRequest = onDismiss) {
            Surface(
                color = Color(0xFF161619),
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.12f)),
                modifier = Modifier.width(420.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Audio Pipeline", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Text(
                                if (isPlaying) "Active · 48 kHz 16-bit PCM Stereo" else "Paused · 48 kHz 16-bit PCM Stereo",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.62f),
                            )
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                    PipelineRow("Source quality", quality.label)
                    PipelineRow("VetroPerfect output", if (vetroPerfect) "On" else "Off", highlight = vetroPerfect)
                    PipelineRow("Loudness normalization", if (normalize) "On" else "Off", highlight = normalize)
                    PipelineRow("10-band equalizer", if (eqOn) "Active" else "Bypassed", highlight = eqOn)
                    PipelineRow("Karaoke (vocal reduction)", if (karaokeOn) "${(karaokeAmt * 100).toInt()}%" else "Off", highlight = karaokeOn)
                    PipelineRow("Smart AutoMix", if (smartFade) "On" else "Off", highlight = smartFade)
                    PipelineRow("Crossfade", if (crossfadeSec > 0) "${crossfadeSec}s" else "Off")
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 6.dp))
                    PipelineRow("Output device", device ?: "System Default")
                }
            }
        }
    }
}

/**
 * Desktop Apple Music motion artwork fetcher (ported from TeamBitChord/BitChord-PC webToken.ts + motionArt.ts)
 * and ffmpeg-backed looping Skia frame renderer.
 */
object DesktopCanvasCache {
    private val mem = java.util.concurrent.ConcurrentHashMap<String, CanvasArtwork>()
    private val misses = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var cachedToken: String? = null

    fun get(song: Song): CanvasArtwork? = mem[key(song.title, song.artist)]

    suspend fun fetch(song: Song): CanvasArtwork? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (!DesktopSettings.animatedCanvas.value) return@withContext null
        val k = key(song.title, song.artist)
        mem[k]?.let { return@withContext it }
        if (k in misses) return@withContext null
        val found = runCatching { fetchTrackOrAlbumMotion(song.title, song.artist, song.albumName, isAlbum = false) }.getOrNull()
        if (!found.isNullOrBlank()) {
            val art = CanvasArtwork(
                url = found,
                title = song.title,
                artist = song.artist,
                source = com.music.bitchord.data.canvas.CanvasSource.APPLE,
            )
            mem[k] = art
            art
        } else {
            misses.add(k)
            null
        }
    }

    suspend fun fetchAlbum(album: String, artist: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (!DesktopSettings.animatedCanvas.value) return@withContext null
        val k = key("album:$album", artist)
        mem[k]?.url?.let { return@withContext it }
        if (k in misses) return@withContext null
        val found = runCatching { fetchTrackOrAlbumMotion(album, artist, album, isAlbum = true) }.getOrNull()
        if (!found.isNullOrBlank()) {
            mem[k] = CanvasArtwork(url = found, title = album, artist = artist, source = com.music.bitchord.data.canvas.CanvasSource.APPLE)
            found
        } else {
            misses.add(k)
            null
        }
    }

    private fun key(title: String, artist: String): String = "${title.trim().lowercase()}|${artist.trim().lowercase()}"

    private val okClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    /** Uses OkHttp so the JVM does not silently strip `Origin` / `Referer` (which caused Apple 401). */
    private fun httpGet(url: String, token: String? = null): String? = runCatching {
        val req = okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36")
            .apply {
                if (!token.isNullOrBlank()) {
                    header("Authorization", "Bearer $token")
                    header("Origin", "https://music.apple.com")
                    header("Referer", "https://music.apple.com/")
                }
            }
            .build()
        okClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body.string() else null
        }
    }.getOrNull()

    private fun appleWebToken(): String? {
        cachedToken?.let { return it }
        val page = httpGet("https://music.apple.com/us/new") ?: return null
        val scriptPath = Regex("""/assets/index~[^"]+\.js""").find(page)?.value ?: return null
        val source = httpGet("https://music.apple.com$scriptPath") ?: return null
        val jwt = Regex("""eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""").find(source)?.value ?: return null
        cachedToken = jwt
        return jwt
    }

    private fun cleanTerm(raw: String): String = raw
        .replace('’', '\'')
        .replace('‘', '\'')
        .replace('“', '"')
        .replace('”', '"')
        .replace(Regex("""\([^)]*\)|\[[^]]*]"""), "")
        .trim()

    private fun pickBestHlsVariant(masterUrl: String): String {
        val text = httpGet(masterUrl) ?: return masterUrl
        val candidates = mutableListOf<Pair<Long, String>>()
        val lines = text.lineSequence().map { it.trim() }.toList()
        var lastPixels = 0L
        var isHdr = false
        for (line in lines) {
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                val res = Regex("""RESOLUTION=(\d+)x(\d+)""").find(line)
                lastPixels = if (res != null) res.groupValues[1].toLong() * res.groupValues[2].toLong() else 0L
                isHdr = line.contains("VIDEO-RANGE=HLG", true) || line.contains("VIDEO-RANGE=PQ", true)
            } else if (line.startsWith("https://") && line.endsWith(".m3u8") && !line.contains("iframes", ignoreCase = true)) {
                val score = lastPixels + (if (isHdr) 0L else 10_000_000_000L) // prefer crisp SDR before HDR on standard displays
                candidates += score to line
                lastPixels = 0L
                isHdr = false
            }
        }
        return candidates.maxByOrNull { it.first }?.second ?: masterUrl
    }

    private val motionJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    private fun norm(raw: String): String = cleanTerm(raw)
        .lowercase()
        .replace(Regex("""[^a-z0-9\s]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()

    private fun isCompilation(name: String): Boolean {
        val low = name.lowercase()
        return listOf("playlist", "set list", "essentials", "dj mix", "mixed", "apple music", "today's hits", "session", "greatest hits", "compilation")
            .any { low.contains(it) }
    }

    private fun artistMatches(expectedArtist: String, foundArtist: String): Boolean {
        val exp = norm(expectedArtist)
        val fnd = norm(foundArtist)
        if (exp.isBlank() || fnd.isBlank()) return false
        if (fnd == exp || fnd.contains(exp) || exp.contains(fnd)) return true
        val expTokens = exp.split(" ").filter { it.length >= 2 }.toSet()
        val fndTokens = fnd.split(" ").filter { it.length >= 2 }.toSet()
        return expTokens.isNotEmpty() && expTokens.intersect(fndTokens).size >= 1 &&
            expTokens.intersect(fndTokens).size.toFloat() / expTokens.size.toFloat() >= 0.5f
    }

    private fun titleMatches(expected: String, found: String): Boolean {
        val exp = norm(expected)
        val fnd = norm(found)
        if (exp.isBlank() || fnd.isBlank()) return false
        return fnd == exp || fnd.startsWith("$exp ") || exp.startsWith("$fnd ")
    }

    private fun extractM3u8FromVideoObj(videoObj: kotlinx.serialization.json.JsonObject?): String? {
        if (videoObj == null) return null
        val priority = listOf("motionDetailSquare", "motionSquareVideo1x1", "motionDetailRaw", "motionDetailTall", "motionTallVideo3x4")
        for (key in priority) {
            val asset = videoObj[key] as? kotlinx.serialization.json.JsonObject ?: continue
            val url = listOf("video", "videoUrl", "hlsUrl", "url")
                .firstNotNullOfOrNull { (asset[it] as? kotlinx.serialization.json.JsonPrimitive)?.content?.takeIf { s -> s.startsWith("https://") } }
            if (url != null) return url.replace("\\/", "/")
        }
        return null
    }

    private fun fetchAlbumEditorialVideo(albumId: String, expectedArtist: String, expectedAlbum: String?, token: String): String? {
        val albumJson = httpGet("https://amp-api.music.apple.com/v1/catalog/us/albums/$albumId?extend=editorialVideo", token) ?: return null
        val root = runCatching { motionJson.parseToJsonElement(albumJson) as? kotlinx.serialization.json.JsonObject }.getOrNull() ?: return null
        val data = root["data"] as? kotlinx.serialization.json.JsonArray ?: return null
        val first = data.firstOrNull() as? kotlinx.serialization.json.JsonObject ?: return null
        val attrs = first["attributes"] as? kotlinx.serialization.json.JsonObject ?: return null
        val foundName = (attrs["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
        val foundArtist = (attrs["artistName"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
        if (isCompilation(foundName)) return null
        if (!artistMatches(expectedArtist, foundArtist)) return null
        if (!expectedAlbum.isNullOrBlank() && !titleMatches(expectedAlbum, foundName)) return null
        val ed = attrs["editorialVideo"] as? kotlinx.serialization.json.JsonObject ?: return null
        return extractM3u8FromVideoObj(ed)
    }

    private fun fetchTrackOrAlbumMotion(title: String, artist: String, album: String?, isAlbum: Boolean): String? {
        val token = appleWebToken() ?: return null
        val cleanTitle = cleanTerm(title)
        val cleanArtist = cleanTerm(artist)
        val cleanAlbum = album?.let(::cleanTerm)
        if (cleanTitle.isBlank() || cleanArtist.isBlank()) return null

        val rawTerm = buildString {
            if (!cleanTitle.contains(cleanArtist, ignoreCase = true)) append("$cleanArtist ")
            append(cleanTitle)
            if (!isAlbum && !cleanAlbum.isNullOrBlank() && !cleanTitle.contains(cleanAlbum, ignoreCase = true)) append(" $cleanAlbum")
        }.trim()
        val encoded = java.net.URLEncoder.encode(rawTerm, "UTF-8")
        val type = if (isAlbum) "albums" else "songs"
        val searchUrl = "https://amp-api.music.apple.com/v1/catalog/us/search?term=$encoded&types=$type&limit=8&extend=editorialVideo${if (!isAlbum) "&include=albums" else ""}"
        val body = httpGet(searchUrl, token) ?: return null
        val root = runCatching { motionJson.parseToJsonElement(body) as? kotlinx.serialization.json.JsonObject }.getOrNull() ?: return null
        val results = root["results"] as? kotlinx.serialization.json.JsonObject ?: return null
        val bucket = results[type] as? kotlinx.serialization.json.JsonObject ?: return null
        val hits = bucket["data"] as? kotlinx.serialization.json.JsonArray ?: return null

        for (el in hits) {
            val hit = el as? kotlinx.serialization.json.JsonObject ?: continue
            val attrs = hit["attributes"] as? kotlinx.serialization.json.JsonObject ?: continue
            val foundName = (attrs["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            val foundArtist = (attrs["artistName"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            val foundAlbum = (attrs["albumName"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
            if (isCompilation(foundName) || isCompilation(foundAlbum)) continue
            if (!artistMatches(cleanArtist, foundArtist)) continue
            if (!titleMatches(cleanTitle, foundName)) continue
            if (isAlbum) {
                val ed = attrs["editorialVideo"] as? kotlinx.serialization.json.JsonObject
                extractM3u8FromVideoObj(ed)?.let { return pickBestHlsVariant(it) }
            } else {
                // Only use this hit's own inline editorialVideo or its own album ID
                val inline = extractM3u8FromVideoObj(attrs["editorialVideo"] as? kotlinx.serialization.json.JsonObject)
                if (inline != null) return pickBestHlsVariant(inline)
                val hitUrl = (attrs["url"] as? kotlinx.serialization.json.JsonPrimitive)?.content.orEmpty()
                val relAlbumId = Regex("""/album/[^/"]+/(\d+)""").find(hitUrl)?.groupValues?.get(1)
                if (!relAlbumId.isNullOrBlank()) {
                    val m3u8 = fetchAlbumEditorialVideo(relAlbumId, cleanArtist, cleanAlbum ?: foundAlbum.takeIf { it.isNotBlank() }, token)
                    if (m3u8 != null) return pickBestHlsVariant(m3u8)
                }
            }
        }
        return null
    }

    private val mp4Dir: java.io.File
        get() = java.io.File(DesktopSettings.homeDir, "canvas-mp4").apply { mkdirs() }

    private val mp4Locks = java.util.concurrent.ConcurrentHashMap<String, Any>()

    fun ensureLocalMp4(videoUrl: String): java.io.File? {
        val hash = videoUrl.hashCode().toUInt().toString(16)
        val out = java.io.File(mp4Dir, "$hash.mp4")
        if (out.isFile && out.length() > 32_768L) return out
        val lock = mp4Locks.computeIfAbsent(hash) { Any() }
        return synchronized(lock) {
            if (out.isFile && out.length() > 32_768L) return@synchronized out
            val ffmpeg = me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine.locateFfmpeg() ?: return@synchronized null
            val tmp = java.io.File(mp4Dir, "$hash.tmp.mp4")
            val ok = runCatching {
                val proc = ProcessBuilder(
                    ffmpeg, "-y", "-loglevel", "error",
                    "-i", videoUrl,
                    "-c", "copy",
                    "-movflags", "+faststart",
                    tmp.absolutePath,
                ).redirectErrorStream(true).start()
                proc.waitFor() == 0 && tmp.isFile && tmp.length() > 32_768L
            }.getOrDefault(false)
            if (ok) {
                tmp.renameTo(out)
                out
            } else {
                tmp.delete()
                null
            }
        }
    }

    suspend fun prewarm(song: Song) {
        val art = fetch(song) ?: return
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            ensureLocalMp4(art.url)
        }
    }
}

/**
 * Real-time seamless looping animated artwork player:
 * - Remuxes Apple Music's HLS `.m3u8` once into a compact local `.mp4` (~2–4 MB).
 * - Streams fixed `720×720` BGRA frames through `ffmpeg -stream_loop -1 -re` into a single
 *   reused Skia `ImageBitmap` buffer (~2 MB RAM total, native frame rate, true seamless loop).
 * - Pauses cleanly on the current frame when `isPlaying == false` and terminates cleanly on dispose.
 */
@Composable
fun DesktopAnimatedCanvasView(
    videoUrl: String,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    onRenderedChanged: (Boolean) -> Unit = {},
) {
    val playingState = androidx.compose.runtime.rememberUpdatedState(isPlaying)
    var currentFrame by remember(videoUrl) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }

    DisposableEffect(videoUrl) {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        val activeProcRef = java.util.concurrent.atomic.AtomicReference<Process?>(null)

        val worker = Thread(
            {
                try {
                    val ffmpeg = me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine.locateFfmpeg() ?: return@Thread
                    val localFile = DesktopCanvasCache.ensureLocalMp4(videoUrl) ?: return@Thread
                    if (cancelled.get()) return@Thread

                    val size = 720
                    val rowBytes = size * 4
                    val frameSize = rowBytes * size
                    val frameBuf = ByteArray(frameSize)
                    val info = org.jetbrains.skia.ImageInfo(
                        width = size,
                        height = size,
                        colorType = org.jetbrains.skia.ColorType.BGRA_8888,
                        alphaType = org.jetbrains.skia.ColorAlphaType.OPAQUE,
                    )

                    val proc = ProcessBuilder(
                        ffmpeg, "-loglevel", "error",
                        "-stream_loop", "-1",
                        "-re",
                        "-i", localFile.absolutePath,
                        "-an",
                        "-vf", "scale=$size:$size:force_original_aspect_ratio=increase,crop=$size:$size",
                        "-f", "rawvideo",
                        "-pix_fmt", "bgra",
                        "pipe:1",
                    ).start()
                    activeProcRef.set(proc)

                    val stream = java.io.BufferedInputStream(proc.inputStream, 256 * 1024)
                    var firstReported = false

                    while (!cancelled.get() && proc.isAlive) {
                        while (!cancelled.get() && !playingState.value && firstReported) {
                            Thread.sleep(40L)
                        }
                        if (cancelled.get()) break

                        var offset = 0
                        while (offset < frameSize && !cancelled.get()) {
                            val n = stream.read(frameBuf, offset, frameSize - offset)
                            if (n <= 0) {
                                offset = -1
                                break
                            }
                            offset += n
                        }
                        if (offset < frameSize || cancelled.get()) break

                        val skBmp = org.jetbrains.skia.Bitmap()
                        skBmp.allocPixels(info)
                        skBmp.installPixels(info, frameBuf.copyOf(), rowBytes)
                        val composeBmp = skBmp.asComposeImageBitmap()
                        currentFrame = composeBmp

                        if (!firstReported) {
                            firstReported = true
                            onRenderedChanged(true)
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { activeProcRef.getAndSet(null)?.destroyForcibly() }
                }
            },
            "VetroWave-Canvas-$videoUrl".take(48),
        ).apply {
            isDaemon = true
            start()
        }

        onDispose {
            cancelled.set(true)
            runCatching { activeProcRef.getAndSet(null)?.destroyForcibly() }
            worker.interrupt()
            onRenderedChanged(false)
        }
    }

    val bmp = currentFrame
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
            modifier = modifier,
        )
    }
}
