package me.priyanshu.vetrowave.desktop.state

import com.music.bitchord.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Serializable
data class StatEntry(
    val n: String = "",
    val p: Long = 0L,
    val m: Long = 0L,
    val a: String = "",
    val t: String = "",
    val lp: Long = 0L,
)

@Serializable
data class DesktopStatsSnapshot(
    val memberSinceMs: Long = System.currentTimeMillis(),
    val totalMs: Long = 0L,
    val totalPlays: Long = 0L,
    val songs: Map<String, StatEntry> = emptyMap(),
    val artists: Map<String, StatEntry> = emptyMap(),
    val albums: Map<String, StatEntry> = emptyMap(),
    val lastSyncedAt: Long = 0L,
    val hourMs: Map<String, Long> = emptyMap(),
    val dayMs: Map<String, Long> = emptyMap(),
)

@Serializable
private data class CloudMergeRequest(
    val accountHash: String,
    val memberSinceMs: Long,
    val addedMs: Long,
    val addedPlays: Long,
    val songs: Map<String, StatEntry>,
    val artists: Map<String, StatEntry>,
    val albums: Map<String, StatEntry>,
)

@Serializable
private data class CloudStatsResponse(
    val found: Boolean = true,
    val ok: Boolean = true,
    val memberSinceMs: Long = 0L,
    val totalMs: Long = 0L,
    val totalPlays: Long = 0L,
    val songs: Map<String, StatEntry> = emptyMap(),
    val artists: Map<String, StatEntry> = emptyMap(),
    val albums: Map<String, StatEntry> = emptyMap(),
    val updatedAt: Long = 0L,
)

/**
 * Local + Cloudflare D1 synced listening stats store.
 * - Uses SHA-256 hash of account ID (never stores raw email, cookies, or passwords).
 * - Preserves earliest `memberSinceMs` across reinstalls and devices.
 * - Batches sync (startup, close, ~30 min) to stay well within Cloudflare Free Tier.
 */
object DesktopStatsStore {
    const val SYNC_BASE_URL = "https://vetrowave-stats.vetrowave.workers.dev"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file: File
        get() = File(DesktopSettings.homeDir, "desktop-stats.json").also { it.parentFile?.mkdirs() }

    private val _snapshot = MutableStateFlow(loadLocal())
    val snapshot: StateFlow<DesktopStatsSnapshot> = _snapshot

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    // Pending delta since last successful cloud merge
    private var pendingMs: Long = 0L
    private var pendingPlays: Long = 0L
    private val pendingSongs = linkedMapOf<String, StatEntry>()
    private val pendingArtists = linkedMapOf<String, StatEntry>()
    private val pendingAlbums = linkedMapOf<String, StatEntry>()
    private var lastSyncEpochMs: Long = 0L

    /** Seasonal Replay window: 12:00 AM Dec 1 through 11:59:59 PM Dec 31 (local time). */
    fun isReplaySeasonActive(now: LocalDate = LocalDate.now()): Boolean =
        now.month == Month.DECEMBER

    fun currentReplayYear(now: LocalDate = LocalDate.now()): Int = now.year

    fun formatMemberSince(ms: Long): String {
        if (ms <= 0L) return "Unknown"
        return Instant.ofEpochMilli(ms)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .format(DateTimeFormatter.ofPattern("MMM yyyy"))
    }

    fun hashAccountId(rawId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("vetrowave-stats-v1:${rawId.trim().lowercase()}".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Synchronized
    fun recordPlayStart(song: Song) {
        val sKey = song.videoId.ifBlank { song.title }
        val aKey = song.artist.ifBlank { "Unknown Artist" }
        val alKey = song.albumName?.takeIf { it.isNotBlank() } ?: "Unknown Album"
        val cur = _snapshot.value

        val nowMs = System.currentTimeMillis()
        val thumb = song.thumbnailUrl.orEmpty()
        val updatedSongs = cur.songs.toMutableMap().apply {
            val prev = get(sKey) ?: StatEntry(n = song.title, a = aKey, t = thumb, lp = nowMs)
            put(sKey, prev.copy(n = song.title, p = prev.p + 1, a = aKey, t = thumb.ifBlank { prev.t }, lp = nowMs))
        }
        val updatedArtists = cur.artists.toMutableMap().apply {
            val prev = get(aKey) ?: StatEntry(n = aKey, t = thumb)
            put(aKey, prev.copy(n = aKey, p = prev.p + 1, t = thumb.ifBlank { prev.t }))
        }
        val updatedAlbums = cur.albums.toMutableMap().apply {
            val prev = get(alKey) ?: StatEntry(n = alKey, a = aKey, t = thumb)
            put(alKey, prev.copy(n = alKey, p = prev.p + 1, a = aKey, t = thumb.ifBlank { prev.t }))
        }

        pendingPlays += 1
        pendingSongs[sKey] = (pendingSongs[sKey] ?: StatEntry(n = song.title, a = aKey, t = thumb)).let { it.copy(p = it.p + 1, t = thumb.ifBlank { it.t }) }
        pendingArtists[aKey] = (pendingArtists[aKey] ?: StatEntry(n = aKey, t = thumb)).let { it.copy(p = it.p + 1, t = thumb.ifBlank { it.t }) }
        pendingAlbums[alKey] = (pendingAlbums[alKey] ?: StatEntry(n = alKey, a = aKey, t = thumb)).let { it.copy(p = it.p + 1, t = thumb.ifBlank { it.t }) }

        val next = cur.copy(
            totalPlays = cur.totalPlays + 1,
            songs = updatedSongs,
            artists = updatedArtists,
            albums = updatedAlbums,
        )
        _snapshot.value = next
        saveLocal(next)
    }

    @Synchronized
    fun recordListeningMs(song: Song, deltaMs: Long) {
        if (deltaMs <= 0L || deltaMs > 120_000L) return
        val sKey = song.videoId.ifBlank { song.title }
        val aKey = song.artist.ifBlank { "Unknown Artist" }
        val alKey = song.albumName?.takeIf { it.isNotBlank() } ?: "Unknown Album"
        val cur = _snapshot.value

        val nowMs = System.currentTimeMillis()
        val thumb = song.thumbnailUrl.orEmpty()
        val updatedSongs = cur.songs.toMutableMap().apply {
            val prev = get(sKey) ?: StatEntry(n = song.title, a = aKey, t = thumb, lp = nowMs)
            put(sKey, prev.copy(n = song.title, m = prev.m + deltaMs, a = aKey, t = thumb.ifBlank { prev.t }, lp = nowMs))
        }
        val updatedArtists = cur.artists.toMutableMap().apply {
            val prev = get(aKey) ?: StatEntry(n = aKey, t = thumb)
            put(aKey, prev.copy(n = aKey, m = prev.m + deltaMs, t = thumb.ifBlank { prev.t }))
        }
        val updatedAlbums = cur.albums.toMutableMap().apply {
            val prev = get(alKey) ?: StatEntry(n = alKey, a = aKey, t = thumb)
            put(alKey, prev.copy(n = alKey, m = prev.m + deltaMs, a = aKey, t = thumb.ifBlank { prev.t }))
        }

        pendingMs += deltaMs
        pendingSongs[sKey] = (pendingSongs[sKey] ?: StatEntry(n = song.title, a = aKey, t = thumb)).let { it.copy(m = it.m + deltaMs, t = thumb.ifBlank { it.t }) }
        pendingArtists[aKey] = (pendingArtists[aKey] ?: StatEntry(n = aKey, t = thumb)).let { it.copy(m = it.m + deltaMs, t = thumb.ifBlank { it.t }) }
        pendingAlbums[alKey] = (pendingAlbums[alKey] ?: StatEntry(n = alKey, a = aKey, t = thumb)).let { it.copy(m = it.m + deltaMs, t = thumb.ifBlank { it.t }) }

        val nowDt = java.time.LocalDateTime.now()
        val hourKey = nowDt.hour.toString()
        val dayKey = nowDt.toLocalDate().toString()
        val updatedHours = cur.hourMs.toMutableMap().apply { put(hourKey, (get(hourKey) ?: 0L) + deltaMs) }
        val updatedDays = cur.dayMs.toMutableMap().apply { put(dayKey, (get(dayKey) ?: 0L) + deltaMs) }

        val next = cur.copy(
            totalMs = cur.totalMs + deltaMs,
            songs = updatedSongs,
            artists = updatedArtists,
            albums = updatedAlbums,
            hourMs = updatedHours,
            dayMs = updatedDays,
        )
        _snapshot.value = next
        saveLocal(next)
    }

    /** Periodic check — only hits Cloudflare if >= 30 min elapsed since last sync. */
    suspend fun maybePeriodicSync(accountKey: String?) {
        if (accountKey.isNullOrBlank()) return
        if (System.currentTimeMillis() - lastSyncEpochMs < 30 * 60 * 1000L) return
        syncWithCloud(accountKey)
    }

    suspend fun syncWithCloud(accountKey: String?): Boolean = withContext(Dispatchers.IO) {
        if (accountKey.isNullOrBlank()) return@withContext false
        if (_syncing.value) return@withContext false
        _syncing.value = true
        try {
            val hash = hashAccountId(accountKey)
            val snap = _snapshot.value
            val dMs: Long
            val dPlays: Long
            val dSongs: Map<String, StatEntry>
            val dArtists: Map<String, StatEntry>
            val dAlbums: Map<String, StatEntry>
            synchronized(this@DesktopStatsStore) {
                dMs = pendingMs
                dPlays = pendingPlays
                dSongs = pendingSongs.toMap()
                dArtists = pendingArtists.toMap()
                dAlbums = pendingAlbums.toMap()
            }

            val reqBody = json.encodeToString(
                CloudMergeRequest(
                    accountHash = hash,
                    memberSinceMs = snap.memberSinceMs,
                    addedMs = dMs,
                    addedPlays = dPlays,
                    songs = dSongs,
                    artists = dArtists,
                    albums = dAlbums,
                ),
            )
            val conn = (URL("$SYNC_BASE_URL/api/stats/merge").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                conn.outputStream.use { it.write(reqBody.toByteArray(Charsets.UTF_8)) }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    val remote = json.decodeFromString<CloudStatsResponse>(body)
                    synchronized(this@DesktopStatsStore) {
                        pendingMs = (pendingMs - dMs).coerceAtLeast(0L)
                        pendingPlays = (pendingPlays - dPlays).coerceAtLeast(0L)
                        pendingSongs.clear()
                        pendingArtists.clear()
                        pendingAlbums.clear()
                    }
                    fun mergeThumbs(remoteMap: Map<String, StatEntry>, localMap: Map<String, StatEntry>): Map<String, StatEntry> =
                        if (remoteMap.isEmpty()) localMap
                        else remoteMap.mapValues { (k, v) ->
                            if (v.t.isNotBlank()) v else v.copy(t = localMap[k]?.t.orEmpty())
                        }
                    val merged = DesktopStatsSnapshot(
                        memberSinceMs = if (remote.memberSinceMs > 0L) minOf(snap.memberSinceMs, remote.memberSinceMs) else snap.memberSinceMs,
                        totalMs = maxOf(snap.totalMs, remote.totalMs),
                        totalPlays = maxOf(snap.totalPlays, remote.totalPlays),
                        songs = mergeThumbs(remote.songs, snap.songs),
                        artists = mergeThumbs(remote.artists, snap.artists),
                        albums = mergeThumbs(remote.albums, snap.albums),
                        lastSyncedAt = System.currentTimeMillis(),
                        hourMs = snap.hourMs,
                        dayMs = snap.dayMs,
                    )
                    _snapshot.value = merged
                    saveLocal(merged)
                    lastSyncEpochMs = System.currentTimeMillis()
                    return@withContext true
                }
            } finally {
                conn.disconnect()
            }
            false
        } catch (_: Throwable) {
            false
        } finally {
            _syncing.value = false
        }
    }

    fun topArtist(snap: DesktopStatsSnapshot = _snapshot.value): StatEntry? =
        snap.artists.values.maxWithOrNull(compareBy<StatEntry> { it.m }.thenBy { it.p })

    fun topSong(snap: DesktopStatsSnapshot = _snapshot.value): StatEntry? =
        snap.songs.values.maxWithOrNull(compareBy<StatEntry> { it.m }.thenBy { it.p })

    fun topAlbum(snap: DesktopStatsSnapshot = _snapshot.value): StatEntry? =
        snap.albums.values.maxWithOrNull(compareBy<StatEntry> { it.m }.thenBy { it.p })

    private fun loadLocal(): DesktopStatsSnapshot = runCatching {
        if (file.isFile) json.decodeFromString<DesktopStatsSnapshot>(file.readText(Charsets.UTF_8))
        else DesktopStatsSnapshot()
    }.getOrDefault(DesktopStatsSnapshot())

    private fun saveLocal(snap: DesktopStatsSnapshot) {
        runCatching {
            file.writeText(json.encodeToString(snap), Charsets.UTF_8)
        }
    }
}
