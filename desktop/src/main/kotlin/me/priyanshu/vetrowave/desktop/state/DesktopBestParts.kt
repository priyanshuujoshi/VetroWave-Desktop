package me.priyanshu.vetrowave.desktop.state

import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Resolves a song's best part (YouTube "Most replayed" curve or repeated chorus in synced lyrics)
 * for Desktop Now Playing's Best Part pill, matching VetroWave Mobile's behavior.
 */
object DesktopBestParts {

    data class Heatmap(val segmentMs: Long, val intensity: List<Float>) {
        val durationMs: Long get() = segmentMs * intensity.size
    }

    private const val SKIP_HEAD_MS = 5_000L
    private const val SKIP_TAIL_MS = 30_000L
    private const val MIN_SONG_MS = 60_000L
    private const val MIN_MARKERS = 10
    private const val MIN_RISE = 0.08f
    private const val MIN_LIFT = 0.03f
    private const val SMOOTH_HALF_MS = 4_500.0
    private const val TREND_HALF_MS = 45_000.0
    private const val TREND_FLOOR = 0.05f
    private const val HEATMAP_TIMEOUT_MS = 8_000L
    private const val LYRICS_TIMEOUT_MS = 6_000L
    private const val MONTH_MS = 30L * 24 * 3600 * 1000
    private const val WEEK_MS = 7L * 24 * 3600 * 1000
    private const val MAX_KEPT = 500
    private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lock = Mutex()
    private var loaded = false
    private val cacheFile = File(DesktopSettings.homeDir, "desktop_heatmaps.json")
    private val stored = ConcurrentHashMap<String, StoredHeat>()
    private val starts = ConcurrentHashMap<String, Long>()

    @Serializable
    private data class Stored(val version: Int = 1, val heats: Map<String, StoredHeat> = emptyMap())

    @Serializable
    private data class StoredHeat(val segmentMs: Long, val intensity: List<Float>, val fetchedAt: Long) {
        fun heatmap(): Heatmap? = if (segmentMs > 0 && intensity.isNotEmpty()) Heatmap(segmentMs, intensity) else null
    }

    suspend fun startFor(song: Song): Long? {
        starts[song.videoId]?.let { return it }
        ensureLoaded()
        val heat = heatmapFor(song)
        val durationMs = song.durationText.durationMillis().takeIf { it > 0 } ?: heat?.durationMs ?: 0L
        val lines = syncedLines(song, durationMs).orEmpty()
        val lineStarts = lines.filter { it.timeMs >= 0 && !it.isGap }.map { it.timeMs }

        val peak = heat?.let { peakMs(it, durationMs) }
        if (peak != null) {
            return snap(peak, lineStarts).also { starts[song.videoId] = it }
        }
        val chorus = chorusMs(lines, durationMs)
        if (chorus != null) {
            return snap(chorus, lineStarts).also { starts[song.videoId] = it }
        }
        return null
    }

    private suspend fun heatmapFor(song: Song): Heatmap? {
        val id = song.videoId
        if (!YOUTUBE_ID.matches(id)) return null
        val now = System.currentTimeMillis()
        stored[id]?.let { kept ->
            val heat = kept.heatmap()
            val fresh = now - kept.fetchedAt < if (heat != null) MONTH_MS else WEEK_MS
            if (fresh) return heat
        }
        val answer = withTimeoutOrNull(HEATMAP_TIMEOUT_MS) {
            try {
                Innertube.webNext(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } ?: return stored[id]?.heatmap()
        val heat = parseHeatmap(answer)
        stored[id] = StoredHeat(heat?.segmentMs ?: 0L, heat?.intensity.orEmpty(), now)
        save()
        return heat
    }

    private suspend fun syncedLines(song: Song, durationMs: Long): List<LyricLine>? {
        if (!DesktopSettings.syncedLyrics.value || durationMs <= 0L) return null
        return withTimeoutOrNull(LYRICS_TIMEOUT_MS) {
            try {
                LyricsRepository.lyrics(
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    durationMs = durationMs,
                    album = song.albumName,
                    sources = LyricsSource.offered.toSet(),
                    order = DesktopSettings.lyricsSourceOrder.value,
                )?.lines?.takeIf { lines -> lines.any { it.timeMs >= 0 && it.text.isNotBlank() } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun parseHeatmap(answer: JsonObject): Heatmap? {
        val entity = findAll(answer, "macroMarkersListEntity")
            .filterIsInstance<JsonObject>()
            .firstOrNull { (it["markersList"] as? JsonObject)?.str("markerType") == "MARKER_TYPE_HEATMAP" }
            ?: return null
        val markers = ((entity["markersList"] as? JsonObject)?.get("markers") as? JsonArray)
            ?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val start = obj.str("startMillis")?.toLongOrNull() ?: return@mapNotNull null
                val len = obj.str("durationMillis")?.toLongOrNull() ?: return@mapNotNull null
                val heat = obj.str("intensityScoreNormalized")?.toFloatOrNull() ?: return@mapNotNull null
                Triple(start, len, heat.coerceIn(0f, 1f))
            }
            ?.sortedBy { it.first }
            ?: return null
        if (markers.size < MIN_MARKERS) return null
        val seg = markers.map { it.second }.sorted()[markers.size / 2]
        if (seg <= 0) return null
        return Heatmap(seg, markers.map { it.third })
    }

    private fun peakMs(heat: Heatmap, durationMs: Long): Long? {
        val duration = durationMs.takeIf { it > 0 } ?: heat.durationMs
        val n = heat.intensity.size
        if (duration < MIN_SONG_MS || n < MIN_MARKERS) return null
        val seg = heat.segmentMs
        val half = (SMOOTH_HALF_MS / seg).roundToInt().coerceAtLeast(1)
        val smooth = FloatArray(n) { i ->
            var sum = 0f
            var count = 0
            for (j in (i - half).coerceAtLeast(0)..(i + half).coerceAtMost(n - 1)) {
                sum += heat.intensity[j]
                count++
            }
            sum / count
        }
        val wide = (TREND_HALF_MS / seg).roundToInt().coerceAtLeast(3)
        val trend = FloatArray(n) { i ->
            val from = (i - wide).coerceAtLeast(1)
            val to = (i + wide).coerceAtMost(n - 1)
            val window = (from..to).map { smooth[it] }.sorted()
            window[window.size / 2]
        }
        fun rise(i: Int) = smooth[i] / trend[i].coerceAtLeast(TREND_FLOOR) - 1f
        val head = maxOf(SKIP_HEAD_MS, 2 * seg)
        val candidates = (0 until n).filter { i -> i * seg >= head && i * seg <= duration - SKIP_TAIL_MS }
        if (candidates.isEmpty()) return null
        val peak = candidates.maxBy { rise(it) }
        if (rise(peak) < MIN_RISE || smooth[peak] - trend[peak] < MIN_LIFT) return null
        val floor = rise(peak) * 0.5f
        var start = peak
        while (start - 1 in candidates && rise(start - 1) >= floor) start--
        var jump = start
        for (i in start..peak) {
            if (heat.intensity[i] / trend[i].coerceAtLeast(TREND_FLOOR) - 1f >= floor) {
                jump = i
                break
            }
        }
        return jump * seg
    }

    private fun chorusMs(lines: List<LyricLine>, durationMs: Long): Long? {
        if (durationMs in 1 until MIN_SONG_MS) return null
        val timed = lines.filter { it.timeMs >= 0 && !it.isGap && it.text.isNotBlank() }
        if (timed.size < 4) return null
        val keys = timed.map { it.text.lowercase().filter(Char::isLetterOrDigit) }
        val counts = keys.filter { it.length >= 4 }.groupingBy { it }.eachCount()
        val most = counts.values.maxOrNull() ?: return null
        if (most < 2) return null
        val limit = if (durationMs > 0) durationMs - SKIP_TAIL_MS else Long.MAX_VALUE
        val first = keys.indices.firstOrNull { i ->
            counts[keys[i]] == most && timed[i].timeMs >= SKIP_HEAD_MS && timed[i].timeMs <= limit
        } ?: return null
        var start = first
        while (start - 1 >= 0) {
            val count = counts[keys[start - 1]] ?: 0
            if (count < 2 || count < most - 1) break
            if (timed[start - 1].timeMs < SKIP_HEAD_MS || first - start >= 4) break
            start--
        }
        return timed[start].timeMs
    }

    private fun snap(targetMs: Long, lineStarts: List<Long>): Long {
        lineStarts
            .filter { it in (targetMs - 4_000)..(targetMs + 1_500) }
            .minByOrNull { abs(it - targetMs) + if (it > targetMs) 1_500 else 0 }
            ?.let { return (it - 250).coerceAtLeast(0) }
        return (targetMs - 1_000).coerceAtLeast(0)
    }

    private fun findAll(element: JsonElement, key: String): List<JsonElement> = buildList {
        fun walk(e: JsonElement) {
            when (e) {
                is JsonObject -> e.forEach { (k, v) -> if (k == key) add(v) else walk(v) }
                is JsonArray -> e.forEach(::walk)
                else -> Unit
            }
        }
        walk(element)
    }

    private fun JsonObject.str(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull

    private suspend fun ensureLoaded() = lock.withLock {
        if (loaded) return@withLock
        loaded = true
        withContext(Dispatchers.IO) {
            if (!cacheFile.exists()) return@withContext
            runCatching { json.decodeFromString(Stored.serializer(), cacheFile.readText()) }
                .onSuccess { stored.putAll(it.heats) }
        }
    }

    private suspend fun save() = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val kept = stored.entries.sortedByDescending { it.value.fetchedAt }.take(MAX_KEPT).associate { it.key to it.value }
                cacheFile.writeText(json.encodeToString(Stored.serializer(), Stored(heats = kept)))
            }
        }
    }
}
