package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Minimize
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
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
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.ui.player.sharedPlayerNextPainter
import com.music.bitchord.ui.player.sharedPlayerPausePainter
import com.music.bitchord.ui.player.sharedPlayerPlayPainter
import com.music.bitchord.ui.player.sharedPlayerPreviousPainter
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import java.awt.GraphicsEnvironment
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener

/**
 * Custom TeamBitChord-style dark rounded System Tray Popup Window (shown on tray right-click).
 * Replaces the legacy plain white OS `PopupMenu`.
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
    val popupW = 276
    val popupH = 342
    val bounds = remember {
        GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
    }
    val xPos = (anchorScreenX - popupW / 2).coerceIn(bounds.x + 8, (bounds.x + bounds.width - popupW - 8).coerceAtLeast(8))
    val yPos = (anchorScreenY - popupH - 12).coerceIn(bounds.y + 8, (bounds.y + bounds.height - popupH - 8).coerceAtLeast(8))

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
            window.background = java.awt.Color(0x19, 0x1A, 0x1E)
            WindowsFullscreenHelper.setWindowCornerPreference(window, 2)
            window.setLocation(xPos, yPos)
            window.toFront()
            window.requestFocus()
        }
        DisposableEffect(window) {
            val listener = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) = Unit
                override fun windowLostFocus(e: WindowEvent?) {
                    onDismiss()
                }
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }

        val currentSong by controller.currentSong.collectAsState()
        val isPlaying by controller.audioEngine.isPlaying.collectAsState()
        val shuffle by controller.shuffleEnabled.collectAsState()
        val repeatMode by controller.repeatMode.collectAsState()
        val likeMap by controller.likeStatusMap.collectAsState()
        val volume by DesktopSettings.volume.collectAsState()
        val isLiked = currentSong?.let { likeMap[it.videoId] == LikeStatus.LIKE } == true
        val isMuted = volume <= 0.01f

        val cardBg = Color(0xFF191A1E)
        val divider = Color.White.copy(alpha = 0.09f)
        val accent = MaterialTheme.colorScheme.primary

        Surface(
            color = cardBg,
            contentColor = Color.White,
            shape = RoundedCornerShape(0.dp),
            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Header: artwork + song + artist + visualizer bars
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
                            .size(42.dp)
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
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong?.title ?: "Nothing playing",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = currentSong?.artist?.ifBlank { null } ?: "VetroWave Ready",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isPlaying) accent else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Transport strip: Shuffle | Prev | Play/Pause | Next | Repeat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrayTransportBtn(
                        active = shuffle,
                        activeBg = accent.copy(alpha = 0.2f),
                        onClick = { controller.toggleShuffle() },
                    ) {
                        Icon(
                            Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffle) accent else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    TrayTransportBtn(onClick = { controller.previousTrack() }) {
                        Icon(sharedPlayerPreviousPainter(), contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    TrayTransportBtn(onClick = { controller.togglePlayPause() }) {
                        Icon(
                            if (isPlaying) sharedPlayerPausePainter() else sharedPlayerPlayPainter(),
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    TrayTransportBtn(onClick = { controller.nextTrack() }) {
                        Icon(sharedPlayerNextPainter(), contentDescription = "Next", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    TrayTransportBtn(
                        active = repeatMode != 0,
                        activeBg = Color(0x38FA2D48),
                        onClick = { controller.cycleRepeat() },
                    ) {
                        Icon(
                            if (repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != 0) Color(0xFFFF4D67) else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = divider, modifier = Modifier.padding(vertical = 2.dp))

                TrayActionRow(
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (isLiked) "Liked" else "Like",
                    iconTint = if (isLiked) Color(0xFFFF4D67) else Color.White.copy(alpha = 0.82f),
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
                    icon = if (mainWindowVisible) Icons.Rounded.Minimize else Icons.Rounded.OpenInFull,
                    label = if (mainWindowVisible) "Minimize to Tray" else "Open VetroWave",
                ) {
                    onDismiss()
                    onToggleMinimizeToTray()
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

@Composable
private fun TrayTransportBtn(
    active: Boolean = false,
    activeBg: Color = Color.Transparent,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (active) activeBg else if (hovered) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        content()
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
            .height(32.dp)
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
