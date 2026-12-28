package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.theme.rememberArtworkPalette
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import java.awt.GraphicsEnvironment
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener

/**
 * Custom VetroWave dark frosted System Tray Popup Window (shown on tray click).
 * Uses VetroWave's own animated transport controls, original Heart icon, and subtle album wash.
 */
@Composable
fun DesktopTrayPopupWindow(
    controller: DesktopAppController,
    anchorScreenX: Int,
    anchorScreenY: Int,
    mainWindowVisible: Boolean,
    onShowMainWindow: () -> Unit,
    onToggleMinimizeToTray: () -> Unit,
    onQuit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val popupW = 266
    val popupH = 342
    val bounds = remember {
        GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    }
    val xPos = (anchorScreenX - popupW / 2).coerceIn(bounds.x + 12, (bounds.x + bounds.width - popupW - 12).coerceAtLeast(12))
    val yPos = minOf(anchorScreenY - popupH - 20, bounds.y + bounds.height - popupH - 12)
        .coerceIn(bounds.y + 12, (bounds.y + bounds.height - popupH - 12).coerceAtLeast(12))

    val dialogState = rememberDialogState(
        position = WindowPosition(xPos.dp, yPos.dp),
        size = DpSize(popupW.dp, popupH.dp),
    )

    DialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        undecorated = true,
        transparent = false,
        resizable = false,
        focusable = true,
        alwaysOnTop = true,
        title = "VetroWave Tray",
    ) {
        LaunchedEffect(anchorScreenX, anchorScreenY) {
            window.background = java.awt.Color(0x1A, 0x1B, 0x1F)
            WindowsFullscreenHelper.setWindowCornerPreference(window, 1, borderColorBgr = 0xFFFFFFFE.toInt())
            window.setLocation(xPos, yPos)
            fun applyRoundedShape() {
                val w = window.width.takeIf { it > 0 } ?: popupW
                val h = window.height.takeIf { it > 0 } ?: popupH
                runCatching {
                    window.shape = java.awt.geom.RoundRectangle2D.Double(
                        0.0,
                        0.0,
                        w.toDouble(),
                        h.toDouble(),
                        28.0,
                        28.0,
                    )
                }
            }
            applyRoundedShape()
            window.toFront()
            window.requestFocus()
        }
        DisposableEffect(window) {
            val resizeListener = object : java.awt.event.ComponentAdapter() {
                override fun componentResized(e: java.awt.event.ComponentEvent?) {
                    val w = window.width.takeIf { it > 0 } ?: popupW
                    val h = window.height.takeIf { it > 0 } ?: popupH
                    runCatching {
                        window.shape = java.awt.geom.RoundRectangle2D.Double(0.0, 0.0, w.toDouble(), h.toDouble(), 28.0, 28.0)
                    }
                }
            }
            window.addComponentListener(resizeListener)
            val listener = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) = Unit
                override fun windowLostFocus(e: WindowEvent?) {
                    onDismiss()
                }
            }
            window.addWindowFocusListener(listener)
            onDispose {
                window.removeComponentListener(resizeListener)
                window.removeWindowFocusListener(listener)
            }
        }

        val currentSong by controller.currentSong.collectAsState()
        val isPlaying by controller.audioEngine.isPlaying.collectAsState()
        val isLoading by controller.audioEngine.isLoading.collectAsState()
        val shuffle by controller.shuffleEnabled.collectAsState()
        val repeatMode by controller.repeatMode.collectAsState()
        val likeMap by controller.likeStatusMap.collectAsState()
        val volume by DesktopSettings.volume.collectAsState()
        val isLiked = currentSong?.let { likeMap[it.videoId] == LikeStatus.LIKE } == true
        val isMuted = volume <= 0.01f

        val artPalette = rememberArtworkPalette(
            imageUrl = currentSong?.thumbnailUrl?.artworkAt(CARD_ART_PX),
            dark = true,
            artPx = CARD_ART_PX,
        )
        val trayShape = RoundedCornerShape(10.dp)
        val activeRed = Color(0xFFFA2D48)
        val divider = Color.White.copy(alpha = 0.08f)

        Surface(
            color = Color(0xFF1A1B1F),
            contentColor = Color.White,
            shape = androidx.compose.ui.graphics.RectangleShape,
            modifier = Modifier.fillMaxSize(),
        ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Subtle warm/cool album-art wash near top-right matching media card
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        artPalette.accent.copy(alpha = 0.24f),
                                        artPalette.wash.copy(alpha = 0.10f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(620f, 30f),
                                    radius = 520f,
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        // Header: artwork + song + artist + 3-bar equalizer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onShowMainWindow()
                                }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val thumb = currentSong?.thumbnailUrl?.artworkAt(120)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (thumb != null) {
                                    AsyncImage(
                                        model = thumb,
                                        contentDescription = currentSong?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentSong?.title ?: "Nothing playing",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = currentSong?.artist?.ifBlank { null } ?: "VetroWave Ready",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                    color = Color.White.copy(alpha = 0.66f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TrayThreeBarEq(
                                active = isPlaying && currentSong != null,
                                tint = Color.White.copy(alpha = 0.52f),
                            )
                        }

                        // Animated Transport strip: Shuffle | Prev | Play/Pause | Next | Repeat
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (shuffle) activeRed.copy(alpha = 0.22f) else Color.Transparent),
                            ) {
                                VetroShuffleButton(
                                    active = shuffle,
                                    activeTint = activeRed,
                                    inactiveTint = Color.White.copy(alpha = 0.85f),
                                    buttonSize = 34.dp,
                                    iconSize = 18.dp,
                                    onClick = { controller.toggleShuffle() },
                                )
                            }
                            VetroSkipButton(
                                isNext = false,
                                enabled = currentSong != null,
                                tint = Color.White,
                                buttonSize = 34.dp,
                                iconSize = 20.dp,
                                onClick = { controller.previousTrack() },
                            )
                            VetroPlayPauseButton(
                                isPlaying = isPlaying,
                                isLoading = isLoading,
                                enabled = currentSong != null,
                                tint = Color.White,
                                buttonSize = 38.dp,
                                iconSize = 23.dp,
                                onClick = { controller.togglePlayPause() },
                            )
                            VetroSkipButton(
                                isNext = true,
                                enabled = currentSong != null,
                                tint = Color.White,
                                buttonSize = 34.dp,
                                iconSize = 20.dp,
                                onClick = { controller.nextTrack() },
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (repeatMode != 0) activeRed.copy(alpha = 0.22f) else Color.Transparent),
                            ) {
                                VetroRepeatButton(
                                    repeatMode = repeatMode,
                                    activeTint = activeRed,
                                    inactiveTint = Color.White.copy(alpha = 0.85f),
                                    buttonSize = 34.dp,
                                    iconSize = 18.dp,
                                    onClick = { controller.cycleRepeat() },
                                )
                            }
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = divider, modifier = Modifier.padding(vertical = 2.dp))

                        TrayActionRow(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            label = if (isLiked) "Liked" else "Like",
                            iconTint = if (isLiked) activeRed else Color.White.copy(alpha = 0.82f),
                            enabled = currentSong != null,
                        ) {
                            controller.toggleLikeCurrent()
                        }
                        TrayActionRow(
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            label = "Add to Playlist",
                            enabled = currentSong != null,
                            hasChevron = true,
                        ) {
                            val song = currentSong ?: return@TrayActionRow
                            onDismiss()
                            onShowMainWindow()
                            controller.songForPlaylistPicker.value = song
                        }
                        TrayActionRow(
                            icon = Icons.Rounded.Radio,
                            label = "Start Radio",
                            enabled = currentSong != null,
                        ) {
                            val song = currentSong ?: return@TrayActionRow
                            controller.startRadioStation(song, "${song.title} Radio")
                            onDismiss()
                        }
                        TrayActionRow(
                            icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            label = if (isMuted) "Unmute" else "Mute",
                        ) {
                            controller.playerHost.volume.set(if (isMuted) 0.85f else 0f)
                        }
                        TrayActionRow(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "Open VetroWave",
                        ) {
                            onDismiss()
                            onShowMainWindow()
                        }

                        HorizontalDivider(thickness = 0.5.dp, color = divider, modifier = Modifier.padding(vertical = 2.dp))

                        TrayActionRow(
                            icon = Icons.Rounded.PowerSettingsNew,
                            label = "Quit VetroWave",
                        ) {
                            onDismiss()
                            onQuit()
                        }
                    }
                }
            }
        }
    }

@Composable
private fun TrayThreeBarEq(
    active: Boolean,
    tint: Color,
) {
    val inf = rememberInfiniteTransition(label = "trayEq")
    val b1 by inf.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1",
    )
    val b2 by inf.animateFloat(
        initialValue = 0.90f,
        targetValue = 0.32f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2",
    )
    val b3 by inf.animateFloat(
        initialValue = 0.48f,
        targetValue = 0.86f,
        animationSpec = infiniteRepeatable(tween(490, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3",
    )
    val heights = if (active) listOf(b1, b2, b3) else listOf(0.45f, 0.78f, 0.55f)
    Row(
        modifier = Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14.dp * frac).coerceAtLeast(4.dp))
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(tint),
            )
        }
    }
}

@Composable
private fun TrayActionRow(
    icon: ImageVector,
    label: String,
    iconTint: Color = Color.White.copy(alpha = 0.84f),
    enabled: Boolean = true,
    hasChevron: Boolean = false,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(31.dp)
            .background(if (enabled && hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (enabled) iconTint else Color.White.copy(alpha = 0.34f),
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = if (enabled) Color.White else Color.White.copy(alpha = 0.38f),
            modifier = Modifier.weight(1f),
        )
        if (hasChevron) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
