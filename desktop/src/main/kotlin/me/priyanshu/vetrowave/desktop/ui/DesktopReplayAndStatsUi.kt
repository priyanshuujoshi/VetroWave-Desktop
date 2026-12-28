package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.player.rememberArtworkColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopStatsStore
import me.priyanshu.vetrowave.desktop.state.StatEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Animated seasonal Replay pill shown right beside the VetroWave logo
 * (Dec 1 00:00 AM -> Dec 31 11:59:59 PM local time).
 */
@Composable
fun VetroReplayHeaderPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!DesktopStatsStore.isReplaySeasonActive()) return
    val year = DesktopStatsStore.currentReplayYear().toString().takeLast(2)
    val transition = rememberInfiniteTransition(label = "replayPillShimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "replayShift",
    )
    val brush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFF4D6D),
            Color(0xFF9B5DE5),
            Color(0xFF00BBF9),
            Color(0xFFFF4D6D),
        ),
        start = Offset(-60f + shift * 180f, 0f),
        end = Offset(120f + shift * 180f, 36f),
    )
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Replay ’$year",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = Color.White,
            maxLines = 1,
        )
    }
}

private fun formatMemberSinceMmYy(ms: Long): String {
    if (ms <= 0L) return "12/26"
    return Instant.ofEpochMilli(ms)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DateTimeFormatter.ofPattern("MM/yy"))
}

/** Boosts chroma/brightness of extracted album-art colors so dark covers (e.g. underwater blue) stay visibly tinted. */
private fun vividArtworkColors(rawPrimary: Color, rawSecondary: Color): Pair<Color, Color> {
    fun boost(c: Color, minSat: Float, maxSat: Float, bri: Float): Color {
        val r = (c.red * 255f).toInt().coerceIn(0, 255)
        val g = (c.green * 255f).toInt().coerceIn(0, 255)
        val b = (c.blue * 255f).toInt().coerceIn(0, 255)
        val hsb = java.awt.Color.RGBtoHSB(r, g, b, null)
        val sat = if (hsb[1] < 0.08f) 0.55f else hsb[1].coerceIn(minSat, maxSat)
        val hue = if (hsb[1] < 0.08f) 0.60f else hsb[0]
        return Color(java.awt.Color.HSBtoRGB(hue, sat, bri))
    }
    return boost(rawPrimary, 0.58f, 0.85f, 0.62f) to boost(rawSecondary, 0.52f, 0.80f, 0.34f)
}

@Composable
fun DesktopLibraryStatsAndActions(
    controller: DesktopAppController,
    signedIn: Boolean,
    showQuickTiles: Boolean = true,
) {
    val snap by DesktopStatsStore.snapshot.collectAsState()
    val account by controller.account.collectAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val totalMins = (snap.totalMs / 60_000L).toInt()
    val topArtist = DesktopStatsStore.topArtist(snap)
    val topSongEntry = snap.songs.entries.maxWithOrNull(compareBy<Map.Entry<String, StatEntry>> { it.value.m }.thenBy { it.value.p })
    val topSong = topSongEntry?.value
    val topAlbum = DesktopStatsStore.topAlbum(snap)
    val heroPalette = rememberArtworkColors(topSong?.t?.ifBlank { null } ?: topArtist?.t?.ifBlank { null })
    val (p0, p1) = vividArtworkColors(
        heroPalette.colors.getOrElse(0) { Color(0xFF1F4E8C) },
        heroPalette.colors.getOrElse(1) { Color(0xFF0E2447) },
    )
    val dynamicDarkGrad = listOf(p0.copy(alpha = 0.72f), p1.copy(alpha = 0.90f), Color(0xFF0B0E16).copy(alpha = 0.94f))
    val dynamicLightGrad = listOf(Color(0xFFFAFBFE), p0.copy(alpha = 0.28f), p1.copy(alpha = 0.18f))
    val memberSinceMmYy = formatMemberSinceMmYy(snap.memberSinceMs)
    val holderName = (account?.name?.takeIf { it.isNotBlank() } ?: "LISTENER").uppercase(Locale.ROOT)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 4 phone-style Credit Card Replay headline cards (always visible in Library, colored from top artwork)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VetroReplayStatCard(
                metricLabel = "MINUTES LISTENED",
                value = totalMins.toString(),
                detail = "${snap.totalPlays} plays · All time",
                holder = holderName,
                memberSince = memberSinceMmYy,
                gradientColors = if (dark) dynamicDarkGrad else dynamicLightGrad,
                lightMode = !dark,
                modifier = Modifier.weight(1f),
                onClick = { controller.replayDialogOpen.value = true },
            )
            VetroReplayStatCard(
                metricLabel = "TOP SONG",
                value = topSong?.n?.ifBlank { "—" } ?: "—",
                detail = if (topSong != null) "${topSong.a} · ${topSong.p} plays" else "Play music to track",
                holder = holderName,
                memberSince = memberSinceMmYy,
                gradientColors = if (dark) dynamicDarkGrad else dynamicLightGrad,
                lightMode = !dark,
                modifier = Modifier.weight(1f),
                onClick = {
                    val entry = topSongEntry
                    if (entry != null && entry.key.isNotBlank()) {
                        controller.playSong(
                            Song(
                                videoId = entry.key,
                                title = entry.value.n,
                                artist = entry.value.a,
                                thumbnailUrl = entry.value.t.ifBlank { null },
                            ),
                            expandNowPlaying = true,
                        )
                    } else {
                        controller.replayDialogOpen.value = true
                    }
                },
            )
            VetroReplayStatCard(
                metricLabel = "TOP ARTIST",
                value = topArtist?.n?.ifBlank { "—" } ?: "—",
                detail = if (topArtist != null) "${topArtist.m / 60_000L} min · ${topArtist.p} plays" else "Play music to track",
                holder = holderName,
                memberSince = memberSinceMmYy,
                gradientColors = if (dark) dynamicDarkGrad else dynamicLightGrad,
                lightMode = !dark,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (topArtist != null && topArtist.n.isNotBlank()) {
                        controller.openArtist(browseId = null, name = topArtist.n)
                    } else {
                        controller.replayDialogOpen.value = true
                    }
                },
            )
            VetroReplayStatCard(
                metricLabel = "TOP ALBUM",
                value = topAlbum?.n?.ifBlank { "—" } ?: "—",
                detail = if (topAlbum != null) "${topAlbum.a} · ${topAlbum.m / 60_000L} min" else "Play music to track",
                holder = holderName,
                memberSince = memberSinceMmYy,
                gradientColors = if (dark) dynamicDarkGrad else dynamicLightGrad,
                lightMode = !dark,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (topAlbum != null && topAlbum.n.isNotBlank()) {
                        controller.openAlbumByName(topAlbum.n, topAlbum.a)
                    } else {
                        controller.replayDialogOpen.value = true
                    }
                },
            )
        }

        if (showQuickTiles) {
            // Quick action tiles: + New playlist | Import Spotify
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LibraryQuickTile(
                    icon = Icons.Rounded.Add,
                    title = "New playlist",
                    subtitle = if (signedIn) "Saved to YouTube Music" else "Saved on this computer",
                    dark = dark,
                    onClick = { controller.createPlaylistDialogOpen.value = true },
                )
                LibraryQuickTile(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "Import Spotify",
                    subtitle = "From a playlist link",
                    dark = dark,
                    useSpotifyLogo = true,
                    onClick = { controller.importPlaylistDialogOpen.value = true },
                )
            }
        }
    }
}

@Composable
private fun VetroReplayStatCard(
    metricLabel: String,
    value: String,
    detail: String?,
    holder: String,
    memberSince: String,
    gradientColors: List<Color>,
    lightMode: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val fg = if (lightMode) Color(0xFF1A1F2B) else Color.White
    val sub = if (lightMode) Color(0xFF586273) else Color.White.copy(alpha = 0.72f)
    val embossed = MaterialTheme.typography.labelSmall.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        letterSpacing = 1.1.sp,
        fontWeight = FontWeight.SemiBold,
        color = fg.copy(alpha = 0.88f),
        shadow = if (lightMode) null else Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1f), 2f),
    )
    Box(
        modifier = modifier
            .height(142.dp)
            .clip(shape)
            .background(Brush.linearGradient(gradientColors))
            .border(
                0.75.dp,
                if (lightMode) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.14f),
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "YOUR LISTENING EXPERIENCE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.9.sp),
                    color = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                VetroWaveSymbolV(
                    tint = fg.copy(alpha = 0.90f),
                    modifier = Modifier.size(17.dp),
                )
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = metricLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.7.sp),
                    color = sub,
                    maxLines = 1,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(holder, style = embossed, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!detail.isNullOrBlank()) {
                        Text(
                            detail,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "MEMBER SINCE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.8.sp),
                        color = sub,
                    )
                    Text(memberSince, style = embossed.copy(fontSize = 10.5.sp))
                }
            }
        }
    }
}

@Composable
internal fun LibraryQuickTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    dark: Boolean,
    useSpotifyLogo: Boolean = false,
    onClick: () -> Unit,
) {
    val tileBg = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFEDEDEF)
    val logoFg = if (dark) Color.White else Color(0xFF19191B)
    val arcCutout = if (dark) Color(0xFF1A1A1E) else Color(0xFFEDEDEF)
    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tileBg),
            contentAlignment = Alignment.Center,
        ) {
            if (useSpotifyLogo) {
                androidx.compose.foundation.Canvas(modifier = Modifier.size(48.dp)) {
                    val w = size.width
                    val h = size.height
                    drawCircle(color = logoFg, radius = w / 2f)
                    val strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                    val p1 = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.24f, h * 0.36f)
                        quadraticTo(w * 0.52f, h * 0.28f, w * 0.78f, h * 0.42f)
                    }
                    val p2 = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.27f, h * 0.51f)
                        quadraticTo(w * 0.52f, h * 0.44f, w * 0.73f, h * 0.56f)
                    }
                    val p3 = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.30f, h * 0.65f)
                        quadraticTo(w * 0.51f, h * 0.59f, w * 0.68f, h * 0.69f)
                    }
                    drawPath(p1, color = arcCutout, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.088f, cap = strokeCap))
                    drawPath(p2, color = arcCutout, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.072f, cap = strokeCap))
                    drawPath(p3, color = arcCutout, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.058f, cap = strokeCap))
                }
            } else {
                Icon(
                    icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Full-screen Replay page matching the phone app screen recording:
 * - Weekly | Monthly | Yearly | Lifetime pills
 * - 4 credit-card-style `YOUR LISTENING EXPERIENCE` cards colored from top artwork
 * - `Play your Replay` Story launcher (available Dec 1 – Dec 31)
 * - Clean borderless Top songs / Top artists / Top albums + Your listening pattern
 */
@Composable
fun DesktopReplayDialog(controller: DesktopAppController) {
    val open by controller.replayDialogOpen.collectAsState()
    val storyMode by controller.replayStoryMode.collectAsState()
    val storyOpen = storyMode != 0
    if (!open && !storyOpen) return
    val snap by DesktopStatsStore.snapshot.collectAsState()
    val syncing by DesktopStatsStore.syncing.collectAsState()
    val account by controller.account.collectAsState()
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val bgColor = if (dark) Color(0xFF0E0F13) else Color(0xFFF6F6F9)
    val fgColor = MaterialTheme.colorScheme.onSurface
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant
    val totalMins = (snap.totalMs / 60_000L).toInt()
    val memberSinceMmYy = formatMemberSinceMmYy(snap.memberSinceMs)
    val holder = (account?.name?.takeIf { it.isNotBlank() } ?: "LISTENER").uppercase(Locale.ROOT)
    val topArtist = DesktopStatsStore.topArtist(snap)
    val topSongEntry = snap.songs.entries.maxWithOrNull(compareBy<Map.Entry<String, StatEntry>> { it.value.m }.thenBy { it.value.p })
    val topSong = topSongEntry?.value
    val topAlbum = DesktopStatsStore.topAlbum(snap)
    val replayPalette = rememberArtworkColors(topSong?.t?.ifBlank { null } ?: topArtist?.t?.ifBlank { null })
    val (rp0, rp1) = vividArtworkColors(
        replayPalette.colors.getOrElse(0) { Color(0xFF1F4E8C) },
        replayPalette.colors.getOrElse(1) { Color(0xFF0E2447) },
    )
    val rpDarkGrad = listOf(rp0.copy(alpha = 0.78f), rp1.copy(alpha = 0.90f), Color(0xFF0B0E16).copy(alpha = 0.94f))
    val rpLightGrad = listOf(Color(0xFFFAFBFE), rp0.copy(alpha = 0.28f), rp1.copy(alpha = 0.18f))
    val topSongEntries = snap.songs.entries.sortedWith(compareByDescending<Map.Entry<String, StatEntry>> { it.value.m }.thenByDescending { it.value.p }).take(10)
    val topArtistEntries = snap.artists.entries.sortedWith(compareByDescending<Map.Entry<String, StatEntry>> { it.value.m }.thenByDescending { it.value.p }).take(10)
    val topAlbumEntries = snap.albums.entries.sortedWith(compareByDescending<Map.Entry<String, StatEntry>> { it.value.m }.thenByDescending { it.value.p }).take(10)
    val topSongs = topSongEntries.map { it.value }
    val topAlbums = topAlbumEntries.map { it.value }
    var topGenres by remember(snap.songs) { mutableStateOf<List<Triple<String, Long, Int>>>(emptyList()) }
    LaunchedEffect(snap.songs) {
        if (snap.songs.isNotEmpty()) {
            topGenres = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                resolveTopGenres(snap.songs.values.toList())
            }
        }
    }
    val periods = listOf("Weekly", "Monthly", "Yearly", "Lifetime")
    var selectedPeriod by remember { mutableStateOf("Lifetime") }
    var shareOpen by remember { mutableStateOf(false) }

    val pageBrush = if (dark) {
        Brush.verticalGradient(listOf(rp0.copy(alpha = 0.50f), rp1.copy(alpha = 0.34f), bgColor))
    } else {
        Brush.verticalGradient(listOf(rp0.copy(alpha = 0.28f), rp1.copy(alpha = 0.12f), bgColor))
    }

    if (open) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(48f)
            .background(bgColor)
            .background(pageBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Top bar: Circular < Back | VetroWave Replay + Sync
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                        .clickable { controller.replayDialogOpen.value = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = fgColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    VetroWaveSymbolV(tint = fgColor, modifier = Modifier.size(18.dp))
                    Text("VetroWave", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = subColor)
                    IconButton(
                        enabled = !syncing,
                        onClick = {
                            scope.launch {
                                val key = controller.accountStatsKey()
                                if (key == null) {
                                    controller.showToast("Sign in to sync Replay across devices")
                                } else {
                                    val ok = DesktopStatsStore.syncWithCloud(key)
                                    controller.showToast(if (ok) "Replay synced across devices" else "Sync failed — using local stats")
                                }
                            }
                        },
                    ) {
                        if (syncing) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.Sync, contentDescription = "Sync now", tint = fgColor)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Replay",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold),
                    color = fgColor,
                )
                Text(
                    if (selectedPeriod == "Lifetime") "All time" else selectedPeriod,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subColor,
                )
            }

            Surface(
                color = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f),
                shape = CircleShape,
            ) {
                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    periods.forEach { p ->
                        val active = selectedPeriod == p
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) (if (dark) Color.White else Color(0xFF111114)) else Color.Transparent)
                                .clickable { selectedPeriod = p }
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        ) {
                            Text(
                                p,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) (if (dark) Color(0xFF111114) else Color.White) else fgColor.copy(alpha = 0.78f),
                            )
                        }
                    }
                }
            }

            // 4 Credit-Card-Style Replay cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VetroReplayStatCard(
                    metricLabel = "MINUTES LISTENED",
                    value = totalMins.toString(),
                    detail = "${snap.totalPlays} plays · All time",
                    holder = holder,
                    memberSince = memberSinceMmYy,
                    gradientColors = if (dark) rpDarkGrad else rpLightGrad,
                    lightMode = !dark,
                    modifier = Modifier.weight(1f),
                    onClick = {},
                )
                VetroReplayStatCard(
                    metricLabel = "TOP SONG",
                    value = topSong?.n?.ifBlank { "—" } ?: "—",
                    detail = if (topSong != null) "${topSong.a} · ${topSong.p} plays" else "Play music to track",
                    holder = holder,
                    memberSince = memberSinceMmYy,
                    gradientColors = if (dark) rpDarkGrad else rpLightGrad,
                    lightMode = !dark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val entry = topSongEntry
                        if (entry != null && entry.key.isNotBlank()) {
                            controller.replayDialogOpen.value = false
                            controller.playSong(
                                Song(
                                    videoId = entry.key,
                                    title = entry.value.n,
                                    artist = entry.value.a,
                                    thumbnailUrl = entry.value.t.ifBlank { null },
                                ),
                                expandNowPlaying = true,
                            )
                        }
                    },
                )
                VetroReplayStatCard(
                    metricLabel = "TOP ARTIST",
                    value = topArtist?.n?.ifBlank { "—" } ?: "—",
                    detail = if (topArtist != null) "${topArtist.m / 60_000L} min · ${topArtist.p} plays" else "Play music to track",
                    holder = holder,
                    memberSince = memberSinceMmYy,
                    gradientColors = if (dark) rpDarkGrad else rpLightGrad,
                    lightMode = !dark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (topArtist != null && topArtist.n.isNotBlank()) {
                            controller.replayDialogOpen.value = false
                            controller.openArtist(browseId = null, name = topArtist.n)
                        }
                    },
                )
                VetroReplayStatCard(
                    metricLabel = "TOP ALBUM",
                    value = topAlbum?.n?.ifBlank { "—" } ?: "—",
                    detail = if (topAlbum != null) "${topAlbum.a} · ${topAlbum.m / 60_000L} min" else "Play music to track",
                    holder = holder,
                    memberSince = memberSinceMmYy,
                    gradientColors = if (dark) rpDarkGrad else rpLightGrad,
                    lightMode = !dark,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (topAlbum != null && topAlbum.n.isNotBlank()) {
                            controller.replayDialogOpen.value = false
                            controller.openAlbumByName(topAlbum.n, topAlbum.a)
                        }
                    },
                )
            }

            // "Play your Replay" Story button (active during Dec 1 – Dec 31 seasonal window)
            if (DesktopStatsStore.isReplaySeasonActive()) {
                Surface(
                    color = if (dark) rp0.copy(alpha = 0.22f) else rp0.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.7.dp, rp0.copy(alpha = if (dark) 0.42f else 0.30f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { controller.replayStoryMode.value = 2 },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = fgColor, modifier = Modifier.size(20.dp))
                        Text("Play your Replay", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = fgColor)
                    }
                }
            }

            if (topSongEntries.isNotEmpty()) {
                ReplayChartSection(
                    title = "Top songs",
                    rows = topSongEntries,
                    dark = dark,
                    circular = false,
                    onRowClick = { key, row ->
                        controller.replayDialogOpen.value = false
                        controller.playSong(
                            Song(
                                videoId = key,
                                title = row.n,
                                artist = row.a,
                                thumbnailUrl = row.t.ifBlank { null },
                            ),
                            expandNowPlaying = true,
                        )
                    },
                )
            }
            if (topArtistEntries.isNotEmpty()) {
                ReplayChartSection(
                    title = "Top artists",
                    rows = topArtistEntries,
                    dark = dark,
                    circular = true,
                    onRowClick = { _, row ->
                        controller.replayDialogOpen.value = false
                        controller.openArtist(browseId = null, name = row.n)
                    },
                )
            }
            if (topAlbumEntries.isNotEmpty()) {
                ReplayChartSection(
                    title = "Top albums",
                    rows = topAlbumEntries,
                    dark = dark,
                    circular = false,
                    onRowClick = { _, row ->
                        controller.replayDialogOpen.value = false
                        controller.openAlbumByName(row.n, row.a)
                    },
                )
            }

            if (topGenres.isNotEmpty()) {
                ReplayTopGenresSection(genres = topGenres, dark = dark)
            }

            // Your listening pattern (3 tiles matching phone app)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Your listening pattern",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = fgColor,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    listOf(
                        "${snap.songs.size}" to "Songs",
                        "${snap.artists.size}" to "Artists",
                        "${snap.albums.size}" to "Albums",
                    ).forEach { (num, lbl) ->
                        Surface(
                            color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(76.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(num, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = fgColor)
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = subColor)
                            }
                        }
                    }
                }
                val peakHour = snap.hourMs.maxByOrNull { it.value }?.key?.toIntOrNull()
                val peakDay = snap.dayMs.maxByOrNull { it.value }
                if (peakHour != null || peakDay != null || snap.totalMs > 0L || snap.songs.isNotEmpty()) {
                    val effectiveHour = peakHour ?: java.time.LocalTime.now().hour
                    val windowLabel = hourWindowLabel(effectiveHour).first
                    val prettyDate = if (peakDay != null) {
                        runCatching {
                            java.time.LocalDate.parse(peakDay.key)
                                .format(DateTimeFormatter.ofPattern("d MMMM"))
                        }.getOrElse { peakDay.key }
                    } else {
                        java.time.LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM"))
                    }
                    val dayMins = if (peakDay != null) (peakDay.value / 60_000L).coerceAtLeast(1L) else totalMins.toLong().coerceAtLeast(1L)
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            "You listen most around $windowLabel.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = subColor,
                        )
                        Text(
                            "Your biggest day was $prettyDate with $dayMins min of listening.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = subColor,
                        )
                    }
                }
            }
            // Share my Replay button (matching phone app)
            Surface(
                color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.7.dp, if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { shareOpen = true },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.IosShare, contentDescription = null, tint = fgColor, modifier = Modifier.size(19.dp))
                    Text(
                        "Share my Replay",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = fgColor,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = subColor, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(92.dp))
        }

        if (shareOpen) {
            DesktopShareReplayModal(
                periodLabel = if (selectedPeriod == "Lifetime") "All time" else selectedPeriod,
                holder = holder,
                memberSince = memberSinceMmYy,
                totalMins = totalMins,
                totalPlays = snap.totalPlays,
                songsCount = snap.songs.size,
                artistsCount = snap.artists.size,
                topSongs = topSongEntries.map { it.value }.take(5),
                topArtists = topArtistEntries.map { it.value }.take(5),
                topAlbums = topAlbumEntries.map { it.value }.take(3),
                topGenres = topGenres.map { it.first }.take(4),
                primaryColor = rp0,
                secondaryColor = rp1,
                onSaved = { path -> controller.showToast("Saved Replay card to $path") },
                onClose = { shareOpen = false },
            )
        }
    }
    }

    if (storyOpen) {
        val peakHour = snap.hourMs.maxByOrNull { it.value }?.key?.toIntOrNull()
        val peakDay = snap.dayMs.maxByOrNull { it.value }
        Box(modifier = Modifier.fillMaxSize().zIndex(60f)) {
            val topSongModels = topSongEntries.take(8).map { (id, e) ->
                Song(videoId = id, title = e.n, artist = e.a, thumbnailUrl = e.t.ifBlank { null })
            }
            if (storyMode == 1) {
                DesktopReplay26StoryPlayer(
                    controller = controller,
                    year = DesktopStatsStore.currentReplayYear(),
                    totalMins = totalMins,
                    songsCount = snap.songs.size,
                    artistsCount = snap.artists.size,
                    albumsCount = snap.albums.size,
                    peakHour = peakHour,
                    peakDayKey = peakDay?.key,
                    peakDayMins = ((peakDay?.value ?: 0L) / 60_000L).toInt(),
                    topSongs = topSongs.take(5),
                    topSongModels = topSongModels,
                    topArtists = topArtistEntries.map { it.value }.take(5),
                    topAlbums = topAlbums.take(5),
                    topGenres = topGenres,
                    onClose = { controller.replayStoryMode.value = 0 },
                )
            } else {
                DesktopReplayStoryPlayer(
                    controller = controller,
                    periodLabel = if (selectedPeriod == "Lifetime") "All time" else selectedPeriod,
                    totalMins = totalMins,
                    totalPlays = snap.totalPlays,
                    songsCount = snap.songs.size,
                    artistsCount = snap.artists.size,
                    albumsCount = snap.albums.size,
                    peakHour = peakHour,
                    peakDayKey = peakDay?.key,
                    peakDayMins = ((peakDay?.value ?: 0L) / 60_000L).toInt(),
                    topSong = topSong,
                    topArtist = topArtist,
                    topAlbum = topAlbum,
                    topSongs = topSongs.take(5),
                    topSongModels = topSongModels,
                    topArtists = topArtistEntries.map { it.value }.take(5),
                    topAlbums = topAlbums.take(5),
                    topGenres = topGenres,
                    accentColor = rp0,
                    onClose = { controller.replayStoryMode.value = 0 },
                )
            }
        }
    }
}

@Composable
private fun DesktopShareReplayModal(
    periodLabel: String,
    holder: String,
    memberSince: String,
    totalMins: Int,
    totalPlays: Long,
    songsCount: Int,
    artistsCount: Int,
    topSongs: List<StatEntry>,
    topArtists: List<StatEntry>,
    topAlbums: List<StatEntry>,
    topGenres: List<String>,
    primaryColor: Color,
    secondaryColor: Color,
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var savedOnce by remember { mutableStateOf(false) }
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val posterBrush = Brush.verticalGradient(
        listOf(primaryColor.copy(alpha = 0.88f), secondaryColor.copy(alpha = 0.94f), Color(0xFF070A12)),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(58f)
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = if (dark) Color(0xFF14161D) else Color(0xFFF6F7FA),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(0.8.dp, if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)),
            modifier = Modifier
                .width(420.dp)
                .clickable(enabled = false) {}
                .padding(4.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Share my Replay", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "A full picture with songs, artists, albums, and habits.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }

                // Poster preview card matching phone app
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(posterBrush)
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Replay · $periodLabel", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text(
                                    "$holder · MEMBER SINCE $memberSince",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, letterSpacing = 0.6.sp),
                                    color = Color.White.copy(alpha = 0.72f),
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                VetroWaveSymbolV(tint = Color.White, modifier = Modifier.size(15.dp))
                                Text("VetroWave", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            }
                        }

                        Column {
                            Text(
                                totalMins.toString(),
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(
                                "MINUTES LISTENED",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                                color = Color.White.copy(alpha = 0.75f),
                            )
                            Text(
                                "$totalPlays plays · $songsCount songs · $artistsCount artists",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = Color.White.copy(alpha = 0.68f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TOP SONGS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp), color = Color.White.copy(alpha = 0.65f))
                                topSongs.forEachIndexed { idx, s ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${idx + 1}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (idx == 0) Color(0xFFFF5263) else Color.White.copy(alpha = 0.7f))
                                        if (s.t.isNotBlank()) {
                                            AsyncImage(model = s.t, contentDescription = s.n, contentScale = ContentScale.Crop, modifier = Modifier.size(22.dp).clip(RoundedCornerShape(4.dp)))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(s.n, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${s.a} · ${s.m / 60_000L} min", style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp), color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TOP ARTISTS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp), color = Color.White.copy(alpha = 0.65f))
                                topArtists.forEachIndexed { idx, a ->
                                    val photo = replayArtistPhotoCache[a.n] ?: a.t
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${idx + 1}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (idx == 0) Color(0xFFFF5263) else Color.White.copy(alpha = 0.7f))
                                        if (photo.isNotBlank()) {
                                            AsyncImage(model = photo, contentDescription = a.n, contentScale = ContentScale.Crop, modifier = Modifier.size(22.dp).clip(CircleShape))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(a.n, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${a.m / 60_000L} min", style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp), color = Color.White.copy(alpha = 0.62f), maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        if (topAlbums.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("TOP ALBUMS", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp), color = Color.White.copy(alpha = 0.65f))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    topAlbums.forEach { al ->
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if (al.t.isNotBlank()) {
                                                AsyncImage(model = al.t, contentDescription = al.n, contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
                                            }
                                            Text(al.n, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(al.a, style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp), color = Color.White.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }

                        if (topGenres.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("TOP GENRES", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp), color = Color.White.copy(alpha = 0.65f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    topGenres.forEach { genre ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                        ) {
                                            Text(genre, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            "Counted on this device with VetroWave",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                            color = Color.White.copy(alpha = 0.50f),
                        )
                    }
                }

                // Bottom actions: Save | Copy summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable(enabled = !saving) {
                                saving = true
                                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                    val savedPath = exportReplayPng(
                                        periodLabel = periodLabel,
                                        holder = holder,
                                        memberSince = memberSince,
                                        totalMins = totalMins,
                                        totalPlays = totalPlays,
                                        songsCount = songsCount,
                                        artistsCount = artistsCount,
                                        topSongs = topSongs,
                                        topArtists = topArtists,
                                        primaryColor = primaryColor,
                                        secondaryColor = secondaryColor,
                                    )
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        saving = false
                                        if (savedPath != null) {
                                            savedOnce = true
                                            onSaved(savedPath)
                                        }
                                    }
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (savedOnce) "Saved" else if (saving) "Saving…" else "Save PNG", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                    Surface(
                        color = Color.White,
                        contentColor = Color(0xFF111114),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable {
                                val text = buildString {
                                    appendLine("VetroWave Replay · $periodLabel")
                                    appendLine("$totalMins min listened · $totalPlays plays · $songsCount songs · $artistsCount artists")
                                    topSongs.firstOrNull()?.let { appendLine("Top Song: ${it.n} — ${it.a}") }
                                    topArtists.firstOrNull()?.let { appendLine("Top Artist: ${it.n}") }
                                    topAlbums.firstOrNull()?.let { appendLine("Top Album: ${it.n} — ${it.a}") }
                                }
                                runCatching {
                                    val sel = java.awt.datatransfer.StringSelection(text.trim())
                                    java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(sel, sel)
                                }
                                onSaved("clipboard")
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.IosShare, contentDescription = null, tint = Color(0xFF111114), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Share", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF111114))
                        }
                    }
                }
            }
        }
    }
}

private fun exportReplayPng(
    periodLabel: String,
    holder: String,
    memberSince: String,
    totalMins: Int,
    totalPlays: Long,
    songsCount: Int,
    artistsCount: Int,
    topSongs: List<StatEntry>,
    topArtists: List<StatEntry>,
    primaryColor: Color,
    secondaryColor: Color,
): String? = runCatching {
    val w = 1080
    val h = 1520
    val img = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON)
    g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    val c1 = java.awt.Color((primaryColor.red * 255).toInt(), (primaryColor.green * 255).toInt(), (primaryColor.blue * 255).toInt())
    val c2 = java.awt.Color((secondaryColor.red * 255).toInt(), (secondaryColor.green * 255).toInt(), (secondaryColor.blue * 255).toInt())
    g.paint = java.awt.GradientPaint(0f, 0f, c1, 0f, h.toFloat(), java.awt.Color(7, 10, 18))
    g.fillRect(0, 0, w, h)
    g.paint = java.awt.GradientPaint(w.toFloat(), 0f, c2, 0f, h * 0.6f, java.awt.Color(0, 0, 0, 0))
    g.fillRect(0, 0, w, h)

    g.color = java.awt.Color.WHITE
    g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 34)
    g.drawString("Replay · $periodLabel", 72, 98)
    g.drawString("VetroWave", w - 255, 98)
    g.color = java.awt.Color(255, 255, 255, 185)
    g.font = java.awt.Font("Monospaced", java.awt.Font.PLAIN, 20)
    g.drawString("$holder · MEMBER SINCE $memberSince", 72, 136)

    g.color = java.awt.Color.WHITE
    g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 148)
    g.drawString("$totalMins", 72, 310)
    g.color = java.awt.Color(255, 255, 255, 195)
    g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 24)
    g.drawString("MINUTES LISTENED", 76, 355)
    g.color = java.awt.Color(255, 255, 255, 170)
    g.font = java.awt.Font("SansSerif", java.awt.Font.PLAIN, 24)
    g.drawString("$totalPlays plays · $songsCount songs · $artistsCount artists", 76, 398)

    g.color = java.awt.Color(255, 255, 255, 165)
    g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 22)
    g.drawString("TOP SONGS", 76, 490)
    g.drawString("TOP ARTISTS", 560, 490)

    topSongs.take(5).forEachIndexed { i, s ->
        val y = 550 + i * 110
        g.color = if (i == 0) java.awt.Color(255, 82, 99) else java.awt.Color(255, 255, 255, 190)
        g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 28)
        g.drawString("${i + 1}", 76, y)
        g.color = java.awt.Color.WHITE
        g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 26)
        g.drawString(s.n.take(26), 118, y)
        g.color = java.awt.Color(255, 255, 255, 165)
        g.font = java.awt.Font("SansSerif", java.awt.Font.PLAIN, 20)
        g.drawString("${s.a.take(22)} · ${s.m / 60_000L} min", 118, y + 32)
    }

    topArtists.take(5).forEachIndexed { i, a ->
        val y = 550 + i * 110
        g.color = if (i == 0) java.awt.Color(255, 82, 99) else java.awt.Color(255, 255, 255, 190)
        g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 28)
        g.drawString("${i + 1}", 560, y)
        g.color = java.awt.Color.WHITE
        g.font = java.awt.Font("SansSerif", java.awt.Font.BOLD, 26)
        g.drawString(a.n.take(22), 602, y)
        g.color = java.awt.Color(255, 255, 255, 165)
        g.font = java.awt.Font("SansSerif", java.awt.Font.PLAIN, 20)
        g.drawString("${a.m / 60_000L} min", 602, y + 32)
    }

    g.color = java.awt.Color(255, 255, 255, 130)
    g.font = java.awt.Font("SansSerif", java.awt.Font.PLAIN, 22)
    g.drawString("Counted on this device with VetroWave", 76, h - 72)
    g.dispose()

    val dir = java.io.File(System.getProperty("user.home"), "Pictures").apply { mkdirs() }
    val out = java.io.File(dir, "VetroWave-Replay-${periodLabel.replace(" ", "-")}.png")
    javax.imageio.ImageIO.write(img, "png", out)
    out.absolutePath
}.getOrNull()

private fun hourWindowLabel(hour: Int): Pair<String, String> = when (hour) {
    in 0..3, in 22..23 -> "midnight" to "Night Owl"
    in 4..6 -> "dawn" to "Early Riser"
    in 7..11 -> "the morning" to "Morning Listener"
    in 12..16 -> "the afternoon" to "Afternoon Cruiser"
    else -> "the evening" to "Evening Vesper"
}

/**
 * Isolated Replay-only audio preview engine: plays a different song from [topSongs] per slide
 * without mutating the main queue or lingering in the background when Replay closes.
 */
@Composable
private fun ReplaySoundtrackEffect(
    controller: DesktopAppController,
    topSongs: List<Song>,
    slide: Int,
    startAudioSlide: Int,
    muted: Boolean,
    onSelectSong: (Int) -> Song? = { s -> topSongs.getOrNull(s % topSongs.size.coerceAtLeast(1)) },
    onNowPlayingLabel: (String) -> Unit = {},
) {
    val previewEngine = remember {
        me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine(
            initialVolume = 0.85f,
            initialOutputDevice = me.priyanshu.vetrowave.desktop.state.DesktopSettings.selectedOutputDevice.value,
        )
    }
    var lastVideoId by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        if (controller.audioEngine.isPlaying.value) {
            controller.audioEngine.pause()
        }
        onDispose {
            runCatching { previewEngine.stop() }
            runCatching { previewEngine.close() }
        }
    }

    LaunchedEffect(muted) {
        previewEngine.setVolume(if (muted) 0f else me.priyanshu.vetrowave.desktop.state.DesktopSettings.volume.value.coerceAtLeast(0.45f))
    }

    LaunchedEffect(slide, topSongs) {
        if (slide < startAudioSlide || topSongs.isEmpty()) return@LaunchedEffect
        val target = onSelectSong(slide) ?: topSongs[slide % topSongs.size]
        if (target.videoId.isBlank() || target.videoId == lastVideoId) return@LaunchedEffect
        lastVideoId = target.videoId
        onNowPlayingLabel("${target.title} · ${target.artist}")
        val streamInfo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (target.videoId.startsWith("local:")) {
                Triple(target.videoId.removePrefix("local:"), emptyMap<String, String>(), null)
            } else {
                val url = runCatching { com.music.bitchord.data.innertube.StreamResolver.resolve(target.videoId) }.getOrNull()
                if (url.isNullOrBlank()) null
                else Triple(
                    url,
                    com.music.bitchord.data.innertube.StreamResolver.mediaHeadersFor(url),
                    com.music.bitchord.data.innertube.StreamResolver.loudnessDbFor(target.videoId),
                )
            }
        } ?: return@LaunchedEffect
        previewEngine.loadAndPlay(
            url = streamInfo.first,
            headers = streamInfo.second,
            knownDurationMs = 120_000L,
            loudnessDb = streamInfo.third,
            startPositionMs = if (target.videoId.startsWith("local:")) 15_000L else 35_000L,
        )
    }
}

@Composable
private fun ReplaySegmentedProgressBar(
    totalSlides: Int,
    currentSlide: Int,
    activeProgress: Float,
    onSelectSlide: (Int) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(totalSlides) { idx ->
            val fill = when {
                idx < currentSlide -> 1f
                idx == currentSlide -> activeProgress.coerceIn(0f, 1f)
                else -> 0f
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.28f))
                    .clickable { onSelectSlide(idx) },
            ) {
                if (fill > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fill)
                            .background(Color.White),
                    )
                }
            }
        }
    }
}

private data class ConfettiFlake(
    val xFrac: Float,
    val startY: Float,
    val speed: Float,
    val sizeDp: Float,
    val drift: Float,
    val rotationDeg: Float,
    val color: Color,
)

@Composable
private fun ReplayConfettiOverlay(
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    val flakes = remember(colors) {
        val rnd = java.util.Random(2026L)
        List(44) {
            ConfettiFlake(
                xFrac = rnd.nextFloat(),
                startY = -rnd.nextFloat() * 0.45f,
                speed = 0.28f + rnd.nextFloat() * 0.42f,
                sizeDp = 5f + rnd.nextFloat() * 6f,
                drift = (rnd.nextFloat() - 0.5f) * 48f,
                rotationDeg = rnd.nextFloat() * 360f,
                color = colors[it % colors.size].copy(alpha = 0.88f),
            )
        }
    }
    var progress by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val anim = androidx.compose.animation.core.Animatable(0f)
        anim.animateTo(1f, animationSpec = tween(durationMillis = 7500, easing = LinearEasing)) {
            progress = value
        }
    }
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val fade = if (progress > 0.78f) ((1f - progress) / 0.22f).coerceIn(0f, 1f) else 1f
        flakes.forEach { f ->
            val yFrac = f.startY + progress * f.speed * 1.9f
            if (yFrac in -0.05f..1.05f) {
                val x = f.xFrac * size.width + kotlin.math.sin(progress * 6f + f.xFrac * 10f) * f.drift
                val y = yFrac * size.height
                drawCircle(
                    color = f.color.copy(alpha = f.color.alpha * fade),
                    radius = f.sizeDp * 0.65f,
                    center = Offset(x, y),
                )
            }
        }
    }
}

private fun personaDescription(hour: Int): Triple<String, String, String> = when (hour) {
    in 0..3, in 22..23 -> Triple("midnight", "Night Owl", "So much of your listening happened after 10 pm.")
    in 4..6 -> Triple("dawn", "Early Bird", "Your mornings started with music right at sunrise.")
    in 7..11 -> Triple("the morning", "Morning Listener", "Most of your soundtrack rolled through the morning hours.")
    in 12..16 -> Triple("the afternoon", "Afternoon Cruiser", "So much of your listening happened in the afternoon.")
    else -> Triple("the evening", "Evening Vesper", "Your evenings came alive with your favorite tracks.")
}

@Composable
private fun DesktopReplay26StoryPlayer(
    controller: DesktopAppController,
    year: Int,
    totalMins: Int,
    songsCount: Int,
    artistsCount: Int,
    albumsCount: Int,
    peakHour: Int?,
    peakDayKey: String?,
    peakDayMins: Int,
    topSongs: List<StatEntry>,
    topSongModels: List<Song>,
    topArtists: List<StatEntry>,
    topAlbums: List<StatEntry>,
    topGenres: List<Triple<String, Long, Int>>,
    onClose: () -> Unit,
) {
    val totalSlides = 13
    var slide by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var playingTrackLabel by remember { mutableStateOf("") }
    val slideProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    ReplaySoundtrackEffect(
        controller = controller,
        topSongs = topSongModels,
        slide = slide,
        startAudioSlide = 1,
        muted = muted,
        onSelectSong = { s ->
            when (s) {
                6, 7 -> {
                    val artistName = topArtists.firstOrNull()?.n.orEmpty()
                    topSongModels.firstOrNull { it.artist.contains(artistName, ignoreCase = true) }
                        ?: topSongModels.firstOrNull()
                }
                8, 12 -> topSongModels.firstOrNull()
                9 -> topSongModels.getOrNull(1) ?: topSongModels.firstOrNull()
                10 -> {
                    val albumName = topAlbums.firstOrNull()?.n.orEmpty()
                    topSongModels.firstOrNull { it.albumName?.contains(albumName, ignoreCase = true) == true }
                        ?: topSongModels.getOrNull(2)
                        ?: topSongModels.firstOrNull()
                }
                else -> topSongModels.getOrNull((s - 1) % topSongModels.size.coerceAtLeast(1))
            }
        },
        onNowPlayingLabel = { playingTrackLabel = it },
    )

    LaunchedEffect(slide) {
        val waitMs = if (slide == 0) 2_000 else 15_000 // ~3 min total across all 13 slides
        slideProgress.snapTo(0f)
        slideProgress.animateTo(1f, animationSpec = tween(durationMillis = waitMs, easing = LinearEasing))
        if (slide < totalSlides - 1) slide++
    }
    val yearShort = year.toString().takeLast(2)
    val slideGradients = listOf(
        listOf(Color(0xFF4B152B), Color(0xFF1A1024), Color(0xFF0A0D18)),
        listOf(Color(0xFF531434), Color(0xFF191229), Color(0xFF0B0E1A)),
        listOf(Color(0xFF4E5E24), Color(0xFF283118), Color(0xFF10130B)),
        listOf(Color(0xFF0D7A22), Color(0xFF0B4616), Color(0xFF071A0A)),
        listOf(Color(0xFF195F58), Color(0xFF103737), Color(0xFF08181A)),
        listOf(Color(0xFF7B4712), Color(0xFF4B2B0E), Color(0xFF1D1207)),
        listOf(Color(0xFF1C4366), Color(0xFF12273D), Color(0xFF080F18)),
        listOf(Color(0xFF3A3519), Color(0xFF1E1C10), Color(0xFF0E0D09)),
        listOf(Color(0xFF0D6E2A), Color(0xFF0B421B), Color(0xFF071A0C)),
        listOf(Color(0xFF1A4E33), Color(0xFF103020), Color(0xFF081610)),
        listOf(Color(0xFF0F6B5C), Color(0xFF0B3F3B), Color(0xFF071919)),
        listOf(Color(0xFF6B5313), Color(0xFF3A1D4D), Color(0xFF160B24)),
        listOf(Color(0xFF5F4A13), Color(0xFF33280B), Color(0xFF141006)),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(62f)
            .background(Brush.verticalGradient(slideGradients[slide.coerceIn(0, slideGradients.lastIndex)]))
            .clickable { if (slide < totalSlides - 1) slide++ else onClose() }
            .padding(28.dp),
    ) {
        // Ambient concentric rings + soft center glow so widescreen Replay never feels empty
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.62f,
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(cx, cy),
            )
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = -20f + slide * 28f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - size.minDimension * 0.36f, cy - size.minDimension * 0.36f),
                size = androidx.compose.ui.geometry.Size(size.minDimension * 0.72f, size.minDimension * 0.72f),
                style = stroke,
            )
            drawArc(
                color = Color.White.copy(alpha = 0.10f),
                startAngle = 120f - slide * 22f,
                sweepAngle = 190f,
                useCenter = false,
                topLeft = Offset(cx - size.minDimension * 0.48f, cy - size.minDimension * 0.48f),
                size = androidx.compose.ui.geometry.Size(size.minDimension * 0.96f, size.minDimension * 0.96f),
                style = stroke,
            )
        }
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            // Top segmented progress bar + Replay 26 | VetroWave + Mute + Close
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReplaySegmentedProgressBar(
                    totalSlides = totalSlides,
                    currentSlide = slide,
                    activeProgress = slideProgress.value,
                    onSelectSlide = { slide = it },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Replay $yearShort", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VetroWaveSymbolV(tint = Color.White, modifier = Modifier.size(17.dp))
                        Text("VetroWave", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        IconButton(onClick = { muted = !muted }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (muted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = slide,
                transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(220)) },
                modifier = Modifier.fillMaxWidth().weight(1f),
                label = "replay26Slide",
            ) { s ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when (s) {
                        0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            CircularProgressIndicator(color = Color.White.copy(alpha = 0.78f), strokeWidth = 2.dp, modifier = Modifier.size(56.dp))
                            Text("Building your year...", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        1 -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val arts = (topSongs + topAlbums).map { it.t }.filter { it.isNotBlank() }.distinct()
                            if (arts.isNotEmpty()) {
                                val mosaic = List(15) { i -> arts[i % arts.size] }
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.graphicsLayer {
                                        rotationZ = -5f
                                        alpha = 0.36f
                                    },
                                ) {
                                    mosaic.chunked(5).forEach { rowArts ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            rowArts.forEach { url ->
                                                AsyncImage(
                                                    model = url,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(132.dp).clip(RoundedCornerShape(16.dp)),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text("Your $year in VetroWave", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text(
                                    year.toString(),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 124.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 4f), 24f),
                                    ),
                                    color = Color.White,
                                )
                                Text("Let's look back at what you played.", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.88f))
                            }
                        }
                        2 -> {
                            var displayMins by remember { mutableIntStateOf(0) }
                            LaunchedEffect(totalMins) {
                                val steps = 20
                                for (i in 1..steps) {
                                    displayMins = (totalMins * i) / steps
                                    delay(35L)
                                }
                            }
                            val hrs = totalMins / 60
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("This year you listened for", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text("$displayMins", style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp, fontWeight = FontWeight.ExtraBold), color = Color.White)
                                Text("minutes", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFFB7D774))
                                Text("That's $hrs hours of music.", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.82f))
                            }
                        }
                        3 -> {
                            val prettyDate = peakDayKey?.let {
                                runCatching { java.time.LocalDate.parse(it).format(DateTimeFormatter.ofPattern("d MMMM")) }.getOrNull()
                            } ?: "Today"
                            val leadSong = topSongs.firstOrNull()
                            Column(modifier = Modifier.width(620.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text("Your biggest day was", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text(prettyDate, style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFF7BFF89))
                                // J–D dot matrix
                                val months = listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
                                val peakMonth = peakDayKey?.let { runCatching { java.time.LocalDate.parse(it).monthValue - 1 }.getOrNull() } ?: 11
                                val peakDayNum = peakDayKey?.let { runCatching { java.time.LocalDate.parse(it).dayOfMonth - 1 }.getOrNull() } ?: 26
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    months.forEachIndexed { mIdx, lbl ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(lbl, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = Color.White.copy(alpha = 0.55f), modifier = Modifier.width(12.dp))
                                            repeat(31) { dIdx ->
                                                val isPeak = mIdx == peakMonth && dIdx == peakDayNum
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(if (isPeak) Color.White else Color.White.copy(alpha = if (mIdx == peakMonth && dIdx <= peakDayNum) 0.30f else 0.12f)),
                                                )
                                            }
                                        }
                                    }
                                }
                                Text("$peakDayMins minutes of music in one day", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.88f))
                                if (leadSong != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (leadSong.t.isNotBlank()) {
                                            AsyncImage(model = leadSong.t, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(6.dp)))
                                        }
                                        Text("Mostly ${leadSong.n}", style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f))
                                    }
                                }
                            }
                        }
                        4 -> {
                            val h = peakHour ?: 0
                            val (windowLbl, persona, desc) = personaDescription(h)
                            Column(
                                modifier = Modifier.width(560.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(22.dp),
                            ) {
                                Text("You came alive around", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val inner = size.minDimension * 0.34f
                                        val outer = size.minDimension * 0.47f
                                        repeat(24) { tick ->
                                            val angle = Math.toRadians((tick * 15.0) - 90.0)
                                            val isPeak = tick == h
                                            val len = if (isPeak) outer * 1.12f else outer
                                            drawLine(
                                                color = if (isPeak) Color(0xFF8EF4DB) else Color.White.copy(alpha = 0.36f),
                                                start = Offset(cx + (kotlin.math.cos(angle) * inner).toFloat(), cy + (kotlin.math.sin(angle) * inner).toFloat()),
                                                end = Offset(cx + (kotlin.math.cos(angle) * len).toFloat(), cy + (kotlin.math.sin(angle) * len).toFloat()),
                                                strokeWidth = if (isPeak) 6.5f else 3f,
                                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                            )
                                        }
                                    }
                                    Text(windowLbl, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(persona, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFF8EF4DB))
                                    Text(desc, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                        5 -> {
                            val shown = if (topGenres.isNotEmpty()) topGenres.map { it.first } else listOf("Dream Pop", "Indie Pop", "Pop", "Shoegaze", "Indie Rock")
                            var visibleCount by remember { mutableIntStateOf(0) }
                            LaunchedEffect(Unit) {
                                for (k in 1..shown.take(5).size) {
                                    delay(360L)
                                    visibleCount = k
                                }
                            }
                            Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Text("Your sound this year", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                shown.take(5).forEachIndexed { i, g ->
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = i < visibleCount,
                                        enter = fadeIn(tween(320)) + androidx.compose.animation.slideInHorizontally(tween(320)) { -40 },
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            Text("${i + 1}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.72f), modifier = Modifier.width(26.dp))
                                            Text(
                                                g,
                                                style = (if (i == 0) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium).copy(fontWeight = FontWeight.ExtraBold),
                                                color = if (i == 0) Color(0xFFE9C298) else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        6 -> {
                            // Countdown #5 -> #4 -> #3 -> #2, then reveal #1 Top Artist with falling flakes!
                            val artist = topArtists.firstOrNull()
                            val photo = artist?.let { replayArtistPhotoCache[it.n] ?: it.t }.orEmpty()
                            val countdownNames = topArtists.take(5).mapIndexed { idx, a -> "#${idx + 1} ${a.n}" }
                            var step by remember { mutableIntStateOf(if (countdownNames.size > 1) countdownNames.lastIndex else 0) }
                            var revealed by remember { mutableStateOf(countdownNames.size <= 1) }
                            LaunchedEffect(topArtists) {
                                if (countdownNames.size > 1) {
                                    for (i in countdownNames.lastIndex downTo 1) {
                                        step = i
                                        delay(720L)
                                    }
                                    revealed = true
                                }
                            }
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (revealed) {
                                    ReplayConfettiOverlay(
                                        colors = listOf(Color(0xFFA0D8FF), Color(0xFF7BFFB2), Color(0xFFFFD166), Color.White),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                    Text("Your top artist this year was...", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                    if (!revealed) {
                                        Spacer(Modifier.height(24.dp))
                                        AnimatedContent(
                                            targetState = step,
                                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                                            label = "artistCountdown",
                                        ) { idx ->
                                            Text(
                                                countdownNames.getOrElse(idx) { "" },
                                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White.copy(alpha = 0.72f),
                                            )
                                        }
                                    } else {
                                        if (photo.isNotBlank()) {
                                            AsyncImage(model = photo, contentDescription = artist?.n, contentScale = ContentScale.Crop, modifier = Modifier.size(210.dp).clip(CircleShape))
                                        }
                                        Text(artist?.n ?: "—", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                        if (artist != null) {
                                            Text("${artist.m / 60_000L} minutes together · ${artist.p} plays", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.84f))
                                        }
                                    }
                                }
                            }
                        }
                        7 -> {
                            var visibleCount by remember { mutableIntStateOf(0) }
                            LaunchedEffect(Unit) {
                                for (k in 1..topArtists.take(5).size) {
                                    delay(300L)
                                    visibleCount = k
                                }
                            }
                            Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text("Your top artists", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                topArtists.take(5).forEachIndexed { i, a ->
                                    val photo = replayArtistPhotoCache[a.n] ?: a.t
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = i < visibleCount,
                                        enter = fadeIn(tween(300)) + androidx.compose.animation.slideInHorizontally(tween(300)) { -32 },
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                            Text("${i + 1}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (i == 0) Color(0xFFFF4D61) else Color.White.copy(alpha = 0.72f), modifier = Modifier.width(26.dp))
                                            if (photo.isNotBlank()) {
                                                AsyncImage(model = photo, contentDescription = a.n, contentScale = ContentScale.Crop, modifier = Modifier.size(if (i == 0) 64.dp else 48.dp).clip(CircleShape))
                                            }
                                            Text(a.n, style = (if (i == 0) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                        8 -> {
                            val song = topSongs.firstOrNull()
                            var revealed by remember { mutableStateOf(false) }
                            LaunchedEffect(Unit) { delay(1800L); revealed = true }
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                if (revealed) {
                                    ReplayConfettiOverlay(
                                        colors = listOf(Color(0xFF7BFF9B), Color(0xFFB5FFCC), Color.White, Color(0xFF3FD96C)),
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                    Text("And your song of the year...", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                    if (!revealed) {
                                        Box(modifier = Modifier.size(220.dp).clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                                            Text("?", style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp, fontWeight = FontWeight.Bold), color = Color.White)
                                        }
                                    } else {
                                        if (!song?.t.isNullOrBlank()) {
                                            AsyncImage(model = song?.t, contentDescription = song?.n, contentScale = ContentScale.Crop, modifier = Modifier.size(220.dp).clip(RoundedCornerShape(22.dp)))
                                        }
                                        Text(song?.n ?: "—", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                        if (song != null) {
                                            Text("${song.a} · Played ${song.p} times", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.84f))
                                        }
                                    }
                                }
                            }
                        }
                        9 -> Column(modifier = Modifier.width(540.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("The rest of your top songs", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            topSongs.drop(1).take(4).forEachIndexed { idx, sEntry ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text("${idx + 2}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.72f), modifier = Modifier.width(26.dp))
                                    if (sEntry.t.isNotBlank()) {
                                        AsyncImage(model = sEntry.t, contentDescription = sEntry.n, contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)))
                                    }
                                    Column {
                                        Text(sEntry.n, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sEntry.a, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                                    }
                                }
                            }
                        }
                        10 -> Column(modifier = Modifier.width(540.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Albums you lived in", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            topAlbums.take(5).forEachIndexed { i, al ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text("${i + 1}", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = if (i == 0) Color(0xFFFF4D61) else Color.White.copy(alpha = 0.72f), modifier = Modifier.width(26.dp))
                                    if (al.t.isNotBlank()) {
                                        AsyncImage(model = al.t, contentDescription = al.n, contentScale = ContentScale.Crop, modifier = Modifier.size(if (i == 0) 64.dp else 48.dp).clip(RoundedCornerShape(8.dp)))
                                    }
                                    Column {
                                        Text(al.n, style = (if (i == 0) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(al.a, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                                    }
                                }
                            }
                        }
                        11 -> Column(modifier = Modifier.width(440.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("This year you explored", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            listOf("$songsCount" to "songs", "$artistsCount" to "artists", "$albumsCount" to "albums").forEach { (num, lbl) ->
                                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Text(num, style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color(0xFFF3CF7A))
                                    Text(lbl, style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
                                }
                            }
                        }
                        else -> Column(modifier = Modifier.width(640.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                val photo = topArtists.firstOrNull()?.let { replayArtistPhotoCache[it.n] ?: it.t }.orEmpty()
                                if (photo.isNotBlank()) {
                                    AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(CircleShape))
                                }
                                Text("Your $year", style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Top artists", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF3CF7A))
                                    topArtists.take(5).forEachIndexed { i, a ->
                                        Text("${i + 1}  ${a.n}", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Top songs", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF3CF7A))
                                    topSongs.take(5).forEachIndexed { i, sg ->
                                        Text("${i + 1}  ${sg.n}", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Minutes listened", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF3CF7A))
                                    Text("$totalMins", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Top genre", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF3CF7A))
                                    Text(topGenres.firstOrNull()?.first ?: "—", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (slide < totalSlides - 1) "Click anywhere for next (${slide + 1}/$totalSlides)" else "Click anywhere to finish",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.55f),
                )
                if (playingTrackLabel.isNotBlank() && !muted) {
                    Text(
                        "♪  $playingTrackLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopReplayStoryPlayer(
    controller: DesktopAppController,
    periodLabel: String,
    totalMins: Int,
    totalPlays: Long,
    songsCount: Int,
    artistsCount: Int,
    albumsCount: Int,
    peakHour: Int?,
    peakDayKey: String?,
    peakDayMins: Int,
    topSong: StatEntry?,
    topArtist: StatEntry?,
    topAlbum: StatEntry?,
    topSongs: List<StatEntry>,
    topSongModels: List<Song>,
    topArtists: List<StatEntry>,
    topAlbums: List<StatEntry>,
    topGenres: List<Triple<String, Long, Int>>,
    accentColor: Color,
    onClose: () -> Unit,
) {
    val totalSlides = 5
    var slide by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    val slideProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    ReplaySoundtrackEffect(
        controller = controller,
        topSongs = topSongModels,
        slide = slide,
        startAudioSlide = 0,
        muted = muted,
    )

    LaunchedEffect(slide) {
        slideProgress.snapTo(0f)
        slideProgress.animateTo(1f, animationSpec = tween(durationMillis = 12_000, easing = LinearEasing))
        if (slide < totalSlides - 1) slide++ else onClose()
    }
    val slideColors = listOf(
        listOf(accentColor.copy(alpha = 0.85f), Color(0xFF0A1120)),
        listOf(Color(0xFF6B3A26), Color(0xFF1F1009)),
        listOf(Color(0xFF7B1B53), Color(0xFF210717)),
        listOf(Color(0xFF225A4E), Color(0xFF261E4A)),
        listOf(Color(0xFF3E1866), Color(0xFF13221A)),
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(52f)
            .background(Brush.verticalGradient(slideColors[slide]))
            .clickable { if (slide < totalSlides - 1) slide++ else onClose() }
            .padding(28.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReplaySegmentedProgressBar(
                    totalSlides = totalSlides,
                    currentSlide = slide,
                    activeProgress = slideProgress.value,
                    onSelectSlide = { slide = it },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Replay · $periodLabel", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.88f))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VetroWaveSymbolV(tint = Color.White, modifier = Modifier.size(17.dp))
                        Text("VetroWave", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        IconButton(onClick = { muted = !muted }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (muted) "Unmute" else "Mute",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = slide,
                transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(220)) },
                modifier = Modifier.fillMaxWidth().weight(1f),
                label = "replayStorySlide",
            ) { s ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when (s) {
                        0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
                            Text("Your Replay is ready.", style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            val art = topSong?.t ?: topAlbum?.t
                            if (!art.isNullOrBlank()) {
                                AsyncImage(
                                    model = art.artworkAt(400),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(210.dp).clip(RoundedCornerShape(18.dp)),
                                )
                            }
                            Text("Built privately from your listening history on this device.", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.65f))
                        }
                        1 -> Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("All month, One artist kept coming back.", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            val lead = topArtists.firstOrNull()
                            val leadPhoto = lead?.let { replayArtistPhotoCache[it.n] ?: it.t }.orEmpty()
                            if (lead != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    if (leadPhoto.isNotBlank()) AsyncImage(model = leadPhoto, contentDescription = lead.n, contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp).clip(CircleShape))
                                    Column {
                                        Text(lead.n, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                        Text("${lead.m / 60_000L} min · ${lead.p} plays", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
                                    }
                                }
                            }
                            topArtists.drop(1).take(4).forEachIndexed { i, entry ->
                                val ph = replayArtistPhotoCache[entry.n] ?: entry.t
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("${i + 2}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(22.dp))
                                    if (ph.isNotBlank()) AsyncImage(model = ph, contentDescription = entry.n, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(CircleShape))
                                    Text(entry.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${entry.m / 60_000L} min", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                        2 -> Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("In total, $totalPlays songs filled your month.", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            val lead = topSongs.firstOrNull()
                            if (lead != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    if (lead.t.isNotBlank()) AsyncImage(model = lead.t, contentDescription = lead.n, contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp).clip(RoundedCornerShape(12.dp)))
                                    Column {
                                        Text(lead.n, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                        Text("${lead.a} · ${lead.m / 60_000L} min · ${lead.p} plays", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f))
                                    }
                                }
                            }
                            topSongs.drop(1).take(4).forEachIndexed { i, entry ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("${i + 2}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(22.dp))
                                    if (entry.t.isNotBlank()) AsyncImage(model = entry.t, contentDescription = entry.n, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)))
                                    Text(entry.n, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${entry.m / 60_000L} min", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                        3 -> Column(modifier = Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("Together, Your genres shaped your sound.", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            val lead = topGenres.firstOrNull()
                            if (lead != null) {
                                Column {
                                    Text(lead.first, style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
                                    Text("${lead.second / 60_000L} min", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.78f))
                                }
                            }
                            topGenres.drop(1).take(4).forEachIndexed { i, g ->
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("${i + 2}", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.width(22.dp))
                                    Text(g.first, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1f))
                                    Text("${g.second / 60_000L} min", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                        else -> Column(modifier = Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Text("You explored $songsCount songs from $artistsCount artists.", style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Column {
                                Text("$albumsCount", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                Text("Different albums", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                            }
                            if (peakDayKey != null) {
                                val prettyDate = runCatching { java.time.LocalDate.parse(peakDayKey).format(DateTimeFormatter.ofPattern("d MMMM")) }.getOrElse { peakDayKey }
                                Column {
                                    Text(prettyDate, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                    Text("Your biggest day: $peakDayMins min", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                            if (peakHour != null) {
                                Column {
                                    Text(hourWindowLabel(peakHour).first, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                                    Text("When you listen the most", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                    }
                }
            }

            Text(
                "Click anywhere for next (${slide + 1}/$totalSlides)",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
            )
        }
    }
}

private val replayArtistPhotoCache = mutableMapOf<String, String?>()
private val replayGenreCache = java.util.concurrent.ConcurrentHashMap<String, String>()
private val genreBadgePalette = listOf(
    Color(0xFF2E5EA8),
    Color(0xFF1F9D85),
    Color(0xFF278B56),
    Color(0xFF3E5BA9),
    Color(0xFF1E7E8C),
)

private fun resolveTopGenres(songs: List<StatEntry>): List<Triple<String, Long, Int>> {
    val cacheFile = java.io.File(me.priyanshu.vetrowave.desktop.state.DesktopSettings.homeDir, "genre-cache.json")
    if (replayGenreCache.isEmpty() && cacheFile.isFile) {
        runCatching {
            val raw = cacheFile.readText()
            Regex("\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"").findAll(raw).forEach { m ->
                replayGenreCache[m.groupValues[1]] = m.groupValues[2]
            }
        }
    }
    var dirty = false
    val totals = linkedMapOf<String, Pair<Long, Int>>()
    songs.sortedWith(compareByDescending<StatEntry> { it.m }.thenByDescending { it.p }).take(18).forEach { s ->
        val key = "${s.a.trim().lowercase(Locale.ROOT)}|${s.n.trim().lowercase(Locale.ROOT)}"
        val genre = replayGenreCache[key] ?: run {
            val fetched = fetchItunesGenre(s.n, s.a)
            if (!fetched.isNullOrBlank()) {
                replayGenreCache[key] = fetched
                dirty = true
            }
            fetched.orEmpty()
        }
        if (genre.isNotBlank()) {
            val prev = totals[genre] ?: (0L to 0)
            totals[genre] = (prev.first + s.m) to (prev.second + 1)
        }
    }
    if (dirty) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val json = replayGenreCache.entries.joinToString(",", "{", "}") { (k, v) ->
                "\"${k.replace("\"", "")}\":\"${v.replace("\"", "")}\""
            }
            cacheFile.writeText(json)
        }
    }
    return totals.entries
        .sortedWith(compareByDescending<Map.Entry<String, Pair<Long, Int>>> { it.value.first }.thenByDescending { it.value.second })
        .take(5)
        .map { Triple(it.key, it.value.first, it.value.second) }
}

private fun fetchItunesGenre(title: String, artist: String): String? = runCatching {
    val cleanTitle = title.replace(Regex("\\([^)]*\\)|\\[[^]]*]"), "").trim()
    val query = java.net.URLEncoder.encode("$cleanTitle $artist".trim(), "UTF-8")
    val conn = (java.net.URL("https://itunes.apple.com/search?term=$query&media=music&entity=song&limit=1").openConnection() as java.net.HttpURLConnection).apply {
        connectTimeout = 4_000
        readTimeout = 4_000
        setRequestProperty("User-Agent", "VetroWave-Desktop/2.0.9")
    }
    val body = conn.inputStream.bufferedReader().use { it.readText() }
    conn.disconnect()
    Regex("\"primaryGenreName\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
}.getOrNull()

@Composable
private fun ReplayTopGenresSection(genres: List<Triple<String, Long, Int>>, dark: Boolean) {
    val fg = if (dark) Color.White else Color(0xFF141416)
    val sub = if (dark) Color.White.copy(alpha = 0.62f) else Color(0xFF596273)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Top genres",
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = fg,
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            genres.forEachIndexed { idx, (name, ms, count) ->
                val mins = (ms / 60_000L).toInt()
                val badgeColor = genreBadgePalette[idx % genreBadgePalette.size]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "${idx + 1}",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = if (idx == 0) Color(0xFFFF4D61) else sub,
                        modifier = Modifier.width(22.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(badgeColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            name.trim().take(1).uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "$mins min",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = sub,
                        )
                    }
                    Text(
                        "$count",
                        style = MaterialTheme.typography.labelMedium,
                        color = sub,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayChartSection(
    title: String,
    rows: List<Map.Entry<String, StatEntry>>,
    dark: Boolean,
    circular: Boolean = false,
    onRowClick: (String, StatEntry) -> Unit = { _, _ -> },
) {
    val fg = if (dark) Color.White else Color(0xFF141416)
    val sub = if (dark) Color.White.copy(alpha = 0.62f) else Color(0xFF596273)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = fg,
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { idx, entry ->
                val rowKey = entry.key
                val row = entry.value
                val interaction = remember { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val mins = (row.m / 60_000L).toInt()
                val subtitle = if (row.a.isNotBlank()) "${row.a} · $mins mins" else "$mins mins"
                val artShape = if (circular) CircleShape else RoundedCornerShape(8.dp)
                var resolvedArt by remember(row.n, row.t, circular) {
                    mutableStateOf(
                        if (circular) replayArtistPhotoCache[row.n] ?: row.t else row.t,
                    )
                }
                LaunchedEffect(row.n, circular) {
                    if (circular && row.n.isNotBlank() && !replayArtistPhotoCache.containsKey(row.n)) {
                        val photo = runCatching {
                            val id = YtMusicRepository.findArtistPageId(row.n).getOrNull()
                            if (!id.isNullOrBlank()) YtMusicRepository.artistPage(id).getOrNull()?.thumbnailUrl else null
                        }.getOrNull()
                        replayArtistPhotoCache[row.n] = photo
                        if (!photo.isNullOrBlank()) resolvedArt = photo
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (hovered) (if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                            else Color.Transparent,
                        )
                        .hoverable(interaction)
                        .clickable { onRowClick(rowKey, row) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "${idx + 1}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (idx == 0) Color(0xFFFF4D61) else sub,
                        modifier = Modifier.width(22.dp),
                    )
                    if (resolvedArt.isNotBlank()) {
                        AsyncImage(
                            model = resolvedArt,
                            contentDescription = row.n,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(artShape)
                                .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(artShape)
                                .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                row.n.trim().take(1).uppercase(Locale.ROOT).ifBlank { "♪" },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = fg.copy(alpha = 0.72f),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            row.n,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                            color = fg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                            color = sub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (row.p > 0L) {
                        Text(
                            "${row.p}",
                            style = MaterialTheme.typography.labelMedium,
                            color = sub,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopSquarePlaylistTile(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val placeholderBg = if (dark) Color.White.copy(alpha = 0.08f) else Color(0xFFEDEDEF)
    Column(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl.artworkAt(360),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(156.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(placeholderBg),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(156.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(placeholderBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.LibraryMusic,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Lightweight persisted registry of downloaded tracks for Desktop Library -> Downloads.
 * Stores entries in ~/.vetrowave/downloads.json and creates %USERPROFILE%\Music\VetroWave.
 */
object DesktopDownloadsStore {
    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val file: java.io.File
        get() = java.io.File(me.priyanshu.vetrowave.desktop.state.DesktopSettings.homeDir, "downloads.json").also { it.parentFile?.mkdirs() }

    private val _downloads = kotlinx.coroutines.flow.MutableStateFlow(load())
    val downloads: kotlinx.coroutines.flow.StateFlow<List<Song>> = _downloads

    @Synchronized
    fun addDownload(song: Song) {
        val dir = java.io.File(System.getProperty("user.home"), "Music${java.io.File.separator}VetroWave")
        runCatching { dir.mkdirs() }
        val current = _downloads.value
        if (current.any { it.videoId == song.videoId }) return
        val next = listOf(song) + current
        _downloads.value = next
        save(next)
    }

    @Synchronized
    fun removeDownload(videoId: String) {
        val next = _downloads.value.filterNot { it.videoId == videoId }
        _downloads.value = next
        save(next)
    }

    private fun load(): List<Song> = runCatching {
        if (!file.isFile) return emptyList()
        val raw = file.readText()
        json.decodeFromString<List<SavedDownloadEntry>>(raw).map {
            Song(videoId = it.videoId, title = it.title, artist = it.artist, albumName = it.albumName, thumbnailUrl = it.thumbnailUrl)
        }
    }.getOrDefault(emptyList())

    private fun save(items: List<Song>) {
        runCatching {
            val encoded = items.map {
                SavedDownloadEntry(it.videoId, it.title, it.artist, it.albumName, it.thumbnailUrl)
            }
            file.writeText(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SavedDownloadEntry.serializer()), encoded))
        }
    }
}

@kotlinx.serialization.Serializable
private data class SavedDownloadEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val albumName: String? = null,
    val thumbnailUrl: String? = null,
)

private val localBitmapCache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.ImageBitmap>()

@Composable
private fun DesktopArtworkImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    if (url.startsWith("file:", ignoreCase = true)) {
        var bmp by remember(url) { mutableStateOf(localBitmapCache[url]) }
        LaunchedEffect(url) {
            if (bmp == null) {
                val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching {
                        val f = java.io.File(java.net.URI(url))
                        if (f.isFile) {
                            org.jetbrains.skia.Image.makeFromEncoded(f.readBytes()).toComposeImageBitmap()
                        } else null
                    }.getOrNull()
                }
                if (loaded != null) {
                    localBitmapCache[url] = loaded
                    bmp = loaded
                }
            }
        }
        val ready = bmp
        if (ready != null) {
            androidx.compose.foundation.Image(
                bitmap = ready,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = modifier,
            )
        } else {
            Box(modifier = modifier.background(Color.White.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(20.dp))
            }
        }
    } else {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

private val localAudioExtensions = setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "wma")

private data class ScannedLocalTrack(
    val file: java.io.File,
    val title: String,
    val artist: String,
    val album: String,
    val folder: String,
    val artworkUri: String? = null,
)

/** Extracts embedded ID3v2 APIC cover art (MP3) or falls back to cover.jpg / folder.jpg in the same directory. */
private fun resolveLocalArtworkUri(audioFile: java.io.File): String? = runCatching {
    val artDir = java.io.File(me.priyanshu.vetrowave.desktop.state.DesktopSettings.homeDir, "local-art").apply { mkdirs() }
    val hash = audioFile.absolutePath.hashCode().toUInt().toString(16)
    val cachedJpg = java.io.File(artDir, "$hash.jpg")
    if (cachedJpg.isFile && cachedJpg.length() > 128L) return cachedJpg.toURI().toString()
    val cachedPng = java.io.File(artDir, "$hash.png")
    if (cachedPng.isFile && cachedPng.length() > 128L) return cachedPng.toURI().toString()

    // Try ID3v2 APIC extraction for MP3 files
    if (audioFile.extension.equals("mp3", ignoreCase = true) && audioFile.length() > 256L) {
        java.io.RandomAccessFile(audioFile, "r").use { raf ->
            val hdr = ByteArray(10)
            if (raf.read(hdr) == 10 && hdr[0] == 'I'.code.toByte() && hdr[1] == 'D'.code.toByte() && hdr[2] == '3'.code.toByte()) {
                val version = hdr[3].toInt() and 0xFF
                val tagSize = ((hdr[6].toInt() and 0x7F) shl 21) or
                    ((hdr[7].toInt() and 0x7F) shl 14) or
                    ((hdr[8].toInt() and 0x7F) shl 7) or
                    (hdr[9].toInt() and 0x7F)
                val maxRead = tagSize.coerceAtMost(4 * 1024 * 1024)
                val tagBytes = ByteArray(maxRead)
                val read = raf.read(tagBytes)
                var pos = 0
                while (pos + 10 < read) {
                    val frameId = String(tagBytes, pos, 4, Charsets.ISO_8859_1)
                    if (frameId.all { it == '\u0000' }) break
                    val frameSize = if (version >= 4) {
                        ((tagBytes[pos + 4].toInt() and 0x7F) shl 21) or
                            ((tagBytes[pos + 5].toInt() and 0x7F) shl 14) or
                            ((tagBytes[pos + 6].toInt() and 0x7F) shl 7) or
                            (tagBytes[pos + 7].toInt() and 0x7F)
                    } else {
                        ((tagBytes[pos + 4].toInt() and 0xFF) shl 24) or
                            ((tagBytes[pos + 5].toInt() and 0xFF) shl 16) or
                            ((tagBytes[pos + 6].toInt() and 0xFF) shl 8) or
                            (tagBytes[pos + 7].toInt() and 0xFF)
                    }
                    if (frameSize <= 0 || pos + 10 + frameSize > read) break
                    if (frameId == "APIC") {
                        var p = pos + 10
                        val end = p + frameSize
                        val enc = tagBytes[p].toInt() and 0xFF
                        p++
                        val mimeStart = p
                        while (p < end && tagBytes[p] != 0.toByte()) p++
                        val mime = String(tagBytes, mimeStart, p - mimeStart, Charsets.ISO_8859_1).lowercase(Locale.ROOT)
                        p += 2 // null terminator + picture type byte
                        if (enc == 1 || enc == 2) {
                            while (p + 1 < end && !(tagBytes[p] == 0.toByte() && tagBytes[p + 1] == 0.toByte())) p += 2
                            p += 2
                        } else {
                            while (p < end && tagBytes[p] != 0.toByte()) p++
                            p++
                        }
                        if (p < end) {
                            val ext = if (mime.contains("png")) "png" else "jpg"
                            val out = java.io.File(artDir, "$hash.$ext")
                            out.writeBytes(tagBytes.copyOfRange(p, end))
                            return out.toURI().toString()
                        }
                    }
                    pos += 10 + frameSize
                }
            }
        }
    }

    // Fallback: folder art image in same directory
    val dir = audioFile.parentFile
    if (dir != null && dir.isDirectory) {
        val candidate = dir.listFiles()?.firstOrNull { f ->
            f.isFile && f.extension.lowercase(Locale.ROOT) in setOf("jpg", "jpeg", "png") &&
                f.nameWithoutExtension.lowercase(Locale.ROOT) in setOf("cover", "folder", "album", "front", "artwork")
        }
        if (candidate != null) return candidate.toURI().toString()
    }
    null
}.getOrNull()

private fun scanLocalMusicFolders(folders: List<String>): List<ScannedLocalTrack> {
    val roots = (folders + java.io.File(System.getProperty("user.home"), "Music${java.io.File.separator}VetroWave").absolutePath)
        .map { java.io.File(it) }
        .filter { it.isDirectory }
        .distinctBy { it.absolutePath.lowercase(Locale.ROOT) }
    val seen = mutableSetOf<String>()
    val result = mutableListOf<ScannedLocalTrack>()
    roots.forEach { root ->
        runCatching {
            root.walkTopDown().maxDepth(5).forEach { f ->
                if (f.isFile && f.extension.lowercase(Locale.ROOT) in localAudioExtensions && seen.add(f.absolutePath.lowercase(Locale.ROOT))) {
                    val baseName = f.nameWithoutExtension
                    val parts = baseName.split(" - ", limit = 2)
                    val artist = if (parts.size == 2) parts[0].trim() else (f.parentFile?.name ?: "Local Audio")
                    val title = if (parts.size == 2) parts[1].trim() else baseName
                    result += ScannedLocalTrack(
                        file = f,
                        title = title,
                        artist = artist,
                        album = f.parentFile?.name ?: "Local Folder",
                        folder = f.parentFile?.absolutePath ?: root.absolutePath,
                        artworkUri = resolveLocalArtworkUri(f),
                    )
                }
            }
        }
    }
    return result.sortedBy { it.title.lowercase(Locale.ROOT) }
}

/**
 * Full-screen Downloads, Local music & On-Device Smart Playlists page matching the phone app:
 * - "DOWNLOADS" -> Downloads (real downloaded tracks via DesktopDownloadsStore, Songs | Artists | Albums tabs)
 * - "LOCAL_MUSIC" -> Local music (scans added folders + Music\VetroWave, Songs | Artists | Albums | Folders tabs)
 * - "MOST_PLAYED" -> Most Played This Month (sorted by play count desc)
 * - "FORGOTTEN" -> Forgotten Favorites (played songs not heard recently, oldest last-played first)
 * - "HEAVY_ROTATION" -> Heavy Rotation (sorted by total listening time desc)
 */
@Composable
fun DesktopLocalLibraryPage(controller: DesktopAppController) {
    val pageKey by controller.localLibraryPage.collectAsState()
    if (pageKey.isNullOrBlank()) return
    val snap by DesktopStatsStore.snapshot.collectAsState()
    val savedDownloads by DesktopDownloadsStore.downloads.collectAsState()
    val configuredFolders by me.priyanshu.vetrowave.desktop.state.DesktopSettings.localMusicFolders.collectAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val bgColor = if (dark) Color(0xFF0A0A0D) else Color(0xFFF6F6F9)
    val fgColor = MaterialTheme.colorScheme.onSurface
    val subColor = MaterialTheme.colorScheme.onSurfaceVariant

    val isDownloads = pageKey == "DOWNLOADS"
    val isLocalMusic = pageKey == "LOCAL_MUSIC"
    var localTracks by remember(configuredFolders, isLocalMusic) { mutableStateOf<List<ScannedLocalTrack>>(emptyList()) }
    LaunchedEffect(configuredFolders, isLocalMusic) {
        if (isLocalMusic) {
            localTracks = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                scanLocalMusicFolders(configuredFolders)
            }
        }
    }

    val title: String
    val subtitle: String
    val emptyMessage: String
    val songs: List<Song>

    when (pageKey) {
        "DOWNLOADS" -> {
            title = "Downloads"
            subtitle = if (savedDownloads.isEmpty()) "Downloaded songs" else "Downloaded songs · ${savedDownloads.size} ${if (savedDownloads.size == 1) "Track" else "Tracks"}"
            emptyMessage = "No downloaded tracks"
            songs = savedDownloads
        }
        "LOCAL_MUSIC" -> {
            title = "Local music"
            subtitle = if (localTracks.isEmpty()) "Audio files on device" else "Audio files on device · ${localTracks.size} ${if (localTracks.size == 1) "Track" else "Tracks"}"
            emptyMessage = "No audio files found in your added folders"
            songs = localTracks.map { t ->
                Song(videoId = "local:${t.file.absolutePath}", title = t.title, artist = t.artist, albumName = t.album, thumbnailUrl = t.artworkUri)
            }
        }
        "MOST_PLAYED" -> {
            title = "Most Played This Month"
            subtitle = "Smart playlist"
            emptyMessage = "Play music to build this playlist"
            songs = snap.songs.entries
                .sortedWith(compareByDescending<Map.Entry<String, StatEntry>> { it.value.p }.thenByDescending { it.value.m })
                .take(30)
                .map { (id, e) -> Song(videoId = id, title = e.n, artist = e.a, thumbnailUrl = e.t.ifBlank { null }) }
        }
        "FORGOTTEN" -> {
            title = "Forgotten Favorites"
            subtitle = "Smart playlist · Songs you haven't heard in a while"
            emptyMessage = "No forgotten favorites yet"
            songs = snap.songs.entries
                .filter { it.value.p > 0L }
                .sortedWith(compareBy<Map.Entry<String, StatEntry>> { if (it.value.lp > 0L) it.value.lp else Long.MAX_VALUE }.thenBy { it.value.p })
                .take(30)
                .map { (id, e) -> Song(videoId = id, title = e.n, artist = e.a, thumbnailUrl = e.t.ifBlank { null }) }
        }
        else -> {
            title = "Heavy Rotation"
            subtitle = "Smart playlist · Your most listened songs"
            emptyMessage = "Play music to build this playlist"
            songs = snap.songs.entries
                .sortedWith(compareByDescending<Map.Entry<String, StatEntry>> { it.value.m }.thenByDescending { it.value.p })
                .take(30)
                .map { (id, e) -> Song(videoId = id, title = e.n, artist = e.a, thumbnailUrl = e.t.ifBlank { null }) }
        }
    }

    val headerArt = songs.firstOrNull()?.thumbnailUrl
    val artPalette = rememberArtworkColors(headerArt)
    val (tint0, tint1) = vividArtworkColors(
        artPalette.colors.getOrElse(0) { Color(0xFF1F4E8C) },
        artPalette.colors.getOrElse(1) { Color(0xFF0E2447) },
    )
    val pageBrush = if (!headerArt.isNullOrBlank()) {
        if (dark) Brush.verticalGradient(listOf(tint0.copy(alpha = 0.45f), tint1.copy(alpha = 0.25f), bgColor))
        else Brush.verticalGradient(listOf(tint0.copy(alpha = 0.22f), bgColor, bgColor))
    } else {
        Brush.verticalGradient(listOf(bgColor, bgColor))
    }
    val tileBg = if (dark) Color(0xFF2B2B30) else Color(0xFFE6E6EC)
    val tabs = if (isLocalMusic) listOf("Songs", "Artists", "Albums", "Folders") else listOf("Songs", "Artists", "Albums")
    var selectedTab by remember(pageKey) { mutableStateOf("Songs") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(50f)
            .background(bgColor)
            .background(pageBrush),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Circular < Back | Optional Settings link on Local music
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f))
                        .clickable { controller.localLibraryPage.value = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = fgColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (isLocalMusic) {
                    Surface(
                        color = if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                controller.localLibraryPage.value = null
                                controller.requestedSettingsCategory.value = "LOCAL_MUSIC"
                                controller.navigate(me.priyanshu.vetrowave.desktop.state.DesktopRoute.SETTINGS)
                            },
                    ) {
                        Text(
                            "Manage folders",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = fgColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Big square header tile matching phone screenshots
            if (!headerArt.isNullOrBlank()) {
                val safeHeader = headerArt
                DesktopArtworkImage(
                    url = if (safeHeader.startsWith("file:", ignoreCase = true)) safeHeader else (safeHeader.artworkAt(480) ?: safeHeader),
                    contentDescription = title,
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(tileBg),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(tileBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isDownloads) Icons.Rounded.Download else Icons.Rounded.LibraryMusic,
                        contentDescription = title,
                        tint = if (dark) Color.White.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.35f),
                        modifier = Modifier.size(72.dp),
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                color = fgColor,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = subColor,
            )

            Spacer(Modifier.height(22.dp))

            if (songs.isEmpty()) {
                Spacer(Modifier.height(28.dp))
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = subColor,
                )
            } else {
                // Play & Shuffle buttons matching phone screenshots
                Row(
                    modifier = Modifier.width(420.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = if (dark) Color.White else Color(0xFF141416),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable {
                                controller.localLibraryPage.value = null
                                controller.playQueue(songs, 0, expandNowPlaying = false)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (dark) Color(0xFF111114) else Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (dark) Color(0xFF111114) else Color.White)
                        }
                    }
                    Surface(
                        color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                        shape = CircleShape,
                        border = BorderStroke(0.7.dp, if (dark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .clickable {
                                controller.localLibraryPage.value = null
                                controller.playQueue(songs.shuffled(), 0, expandNowPlaying = false)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Shuffle", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = fgColor)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Segmented tabs: Songs | Artists | Albums (| Folders on Local music)
                Surface(
                    color = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f),
                    shape = CircleShape,
                ) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        tabs.forEach { t ->
                            val active = selectedTab == t
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) (if (dark) Color.White.copy(alpha = 0.18f) else Color.White) else Color.Transparent)
                                    .clickable { selectedTab = t }
                                    .padding(horizontal = 20.dp, vertical = 7.dp),
                            ) {
                                Text(t, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = if (active) fgColor else subColor)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Column(modifier = Modifier.fillMaxWidth()) {
                    when (selectedTab) {
                        "Artists" -> {
                            songs.groupBy { it.artist }.entries.sortedBy { it.key.lowercase(Locale.ROOT) }.forEach { (artist, items) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (!isLocalMusic) {
                                                controller.localLibraryPage.value = null
                                                controller.openArtist(browseId = null, name = artist)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(modifier = Modifier.size(42.dp).clip(CircleShape).background(tileBg), contentAlignment = Alignment.Center) {
                                        Text(artist.take(1).uppercase(Locale.ROOT), fontWeight = FontWeight.Bold, color = fgColor)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(artist, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${items.size} ${if (items.size == 1) "track" else "tracks"}", style = MaterialTheme.typography.labelSmall, color = subColor)
                                    }
                                }
                            }
                        }
                        "Albums" -> {
                            songs.groupBy { it.albumName?.ifBlank { null } ?: "Unknown Album" }.entries.sortedBy { it.key.lowercase(Locale.ROOT) }.forEach { (album, items) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (!isLocalMusic) {
                                                controller.localLibraryPage.value = null
                                                controller.openAlbumByName(album, items.firstOrNull()?.artist.orEmpty())
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(modifier = Modifier.size(42.dp).clip(RoundedCornerShape(8.dp)).background(tileBg), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = subColor, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(album, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${items.size} ${if (items.size == 1) "track" else "tracks"}", style = MaterialTheme.typography.labelSmall, color = subColor)
                                    }
                                }
                            }
                        }
                        "Folders" -> {
                            localTracks.groupBy { it.folder }.entries.sortedBy { it.key.lowercase(Locale.ROOT) }.forEach { (folder, items) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = fgColor, modifier = Modifier.size(22.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(java.io.File(folder).name.ifBlank { folder }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = fgColor)
                                        Text("${items.size} tracks · $folder", style = MaterialTheme.typography.labelSmall, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        else -> {
                            songs.forEachIndexed { idx, song ->
                                val interaction = remember { MutableInteractionSource() }
                                val hovered by interaction.collectIsHoveredAsState()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (hovered) (if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                                            else Color.Transparent,
                                        )
                                        .hoverable(interaction)
                                        .clickable {
                                            controller.localLibraryPage.value = null
                                            controller.playQueue(songs, idx, expandNowPlaying = true)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (!song.thumbnailUrl.isNullOrBlank()) {
                                        DesktopArtworkImage(
                                            url = song.thumbnailUrl!!,
                                            contentDescription = song.title,
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(tileBg),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = subColor, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(song.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(song.artist, style = MaterialTheme.typography.labelSmall, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(92.dp))
        }
    }
}
