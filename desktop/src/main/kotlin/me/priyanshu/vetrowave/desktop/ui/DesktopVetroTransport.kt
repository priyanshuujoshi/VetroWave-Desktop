package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.player.ExpandedPlayPauseGlyph
import com.music.bitchord.ui.player.expandedPlayPausePressCircle
import com.music.bitchord.ui.player.rememberExpandedPlayPauseMotion
import com.music.bitchord.ui.player.sharedPlayerNextPainter
import com.music.bitchord.ui.player.sharedPlayerPausePainter
import com.music.bitchord.ui.player.sharedPlayerPlayPainter
import com.music.bitchord.ui.player.sharedPlayerPreviousPainter
import kotlinx.coroutines.launch
import me.priyanshu.vetrowave.desktop.state.DesktopSettings

/**
 * Self-made VetroWave Desktop animated transport controls sharing VetroWave's own
 * [ExpandedPlayPauseGlyph] morph and fluid spring motion across bars and full-screen player.
 */
@Composable
fun VetroPlayPauseButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    enabled: Boolean,
    tint: Color,
    buttonSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    onClick: () -> Unit,
) {
    val reduceMotion = DesktopSettings.reduceAnimation.value
    val playPainter = sharedPlayerPlayPainter()
    val pausePainter = sharedPlayerPausePainter()
    val motion = rememberExpandedPlayPauseMotion(
        isPlaying = isPlaying,
        active = enabled && !isLoading,
        reduceMotion = reduceMotion,
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(enabled = enabled, hoverScale = 1.08f, pressScale = 0.88f)
            .expandedPlayPausePressCircle(
                motion = motion,
                interactionSource = interactionSource,
                tint = tint,
                glyphSize = iconSize,
                diameter = buttonSize,
            )
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                motion.onTap()
                onClick()
            },
    ) {
        if (isLoading && enabled) {
            CircularProgressIndicator(
                color = tint,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
            )
        } else {
            ExpandedPlayPauseGlyph(
                motion = motion,
                interactionSource = interactionSource,
                playPainter = playPainter,
                pausePainter = pausePainter,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/** Skip Previous / Next button with smooth directional spring recoil & soft disc flash. */
@Composable
fun VetroSkipButton(
    isNext: Boolean,
    enabled: Boolean,
    tint: Color,
    buttonSize: Dp = 32.dp,
    iconSize: Dp = 19.dp,
    onClick: () -> Unit,
) {
    var pulse by remember { mutableIntStateOf(0) }
    val reduceMotion = DesktopSettings.reduceAnimation.value
    val nudge = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val disc = remember { Animatable(0f) }

    LaunchedEffect(pulse) {
        if (pulse > 0 && !reduceMotion) {
            val dir = if (isNext) 1f else -1f
            nudge.snapTo(4.2f * dir)
            scale.snapTo(0.84f)
            disc.snapTo(1f)
            launch { nudge.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium)) }
            launch { disc.animateTo(0f, tween(240, easing = FastOutSlowInEasing)) }
        } else {
            nudge.snapTo(0f)
            scale.snapTo(1f)
            disc.snapTo(0f)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(enabled = enabled, hoverScale = 1.07f, pressScale = 0.87f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button) {
                pulse++
                onClick()
            },
    ) {
        if (disc.value > 0.01f) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .background(tint.copy(alpha = 0.16f * disc.value), CircleShape),
            )
        }
        Icon(
            painter = if (isNext) sharedPlayerNextPainter() else sharedPlayerPreviousPainter(),
            contentDescription = if (isNext) "Next" else "Previous",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    translationX = nudge.value.dp.toPx()
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

/** Shuffle button with crisp spring cross-tilt & scale bounce when toggled. */
@Composable
fun VetroShuffleButton(
    active: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    buttonSize: Dp = 30.dp,
    iconSize: Dp = 17.dp,
    onClick: () -> Unit,
) {
    var pulse by remember { mutableIntStateOf(0) }
    val reduceMotion = DesktopSettings.reduceAnimation.value
    val rot = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }

    LaunchedEffect(pulse) {
        if (pulse > 0 && !reduceMotion) {
            rot.snapTo(-18f)
            scale.snapTo(0.76f)
            flash.snapTo(1f)
            launch { rot.animateTo(0f, spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMediumLow)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium)) }
            launch { flash.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
        } else {
            rot.snapTo(0f)
            scale.snapTo(1f)
            flash.snapTo(0f)
        }
    }

    val tint = if (active) activeTint else inactiveTint
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(hoverScale = 1.07f, pressScale = 0.87f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button) {
                pulse++
                onClick()
            },
    ) {
        if (flash.value > 0.01f) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .background(tint.copy(alpha = 0.14f * flash.value), CircleShape),
            )
        }
        Icon(
            Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    rotationZ = rot.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

/** Repeat / Loop button with smooth rotational spring spin + scale pop on mode cycle. */
@Composable
fun VetroRepeatButton(
    repeatMode: Int,
    activeTint: Color,
    inactiveTint: Color,
    buttonSize: Dp = 30.dp,
    iconSize: Dp = 17.dp,
    onClick: () -> Unit,
) {
    var pulse by remember { mutableIntStateOf(0) }
    val reduceMotion = DesktopSettings.reduceAnimation.value
    val rot = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }

    LaunchedEffect(pulse) {
        if (pulse > 0 && !reduceMotion) {
            rot.snapTo(-180f)
            scale.snapTo(0.74f)
            flash.snapTo(1f)
            launch { rot.animateTo(0f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMedium)) }
            launch { flash.animateTo(0f, tween(340, easing = FastOutSlowInEasing)) }
        } else {
            rot.snapTo(0f)
            scale.snapTo(1f)
            flash.snapTo(0f)
        }
    }

    val tint = if (repeatMode > 0) activeTint else inactiveTint
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(hoverScale = 1.07f, pressScale = 0.87f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button) {
                pulse++
                onClick()
            },
    ) {
        if (flash.value > 0.01f) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .background(tint.copy(alpha = 0.14f * flash.value), CircleShape),
            )
        }
        Icon(
            if (repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    rotationZ = rot.value
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

/** Original VetroWave Heart button with crisp heartbeat spring pop on like toggle. */
@Composable
fun VetroHeartButton(
    liked: Boolean,
    enabled: Boolean,
    activeTint: Color,
    inactiveTint: Color,
    buttonSize: Dp = 28.dp,
    iconSize: Dp = 16.dp,
    onClick: () -> Unit,
) {
    var pulse by remember { mutableIntStateOf(0) }
    val reduceMotion = DesktopSettings.reduceAnimation.value
    val scale = remember { Animatable(1f) }

    LaunchedEffect(pulse, liked) {
        if (pulse > 0 && !reduceMotion) {
            scale.snapTo(if (liked) 1.32f else 0.82f)
            scale.animateTo(1f, spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium))
        } else {
            scale.snapTo(1f)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(enabled = enabled, hoverScale = 1.12f, pressScale = 0.84f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button) {
                pulse++
                onClick()
            },
    ) {
        Icon(
            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Like",
            tint = if (liked) activeTint else inactiveTint,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

/** Pure glowing Lyrics button (no box or border when active — clean knocked-out white glow). */
@Composable
fun VetroLyricsButton(
    active: Boolean,
    enabled: Boolean,
    inactiveTint: Color,
    buttonSize: Dp = 32.dp,
    iconSize: Dp = 18.dp,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(buttonSize)
            .springInteractive(enabled = enabled, hoverScale = 1.08f, pressScale = 0.88f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                        ),
                        CircleShape,
                    ),
            )
        }
        Icon(
            if (active) AppleLyricsActiveQuoteIcon else AppleLyricsQuoteIcon,
            contentDescription = "Side Lyrics",
            tint = if (active) Color.White else inactiveTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun VetroQueueIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Icon(
        Icons.AutoMirrored.Rounded.QueueMusic,
        contentDescription = "Playing Next & Queue",
        tint = tint,
        modifier = modifier,
    )
}

@Composable
fun VetroVolumeIcon(
    level: Float,
    tint: Color,
    modifier: Modifier = Modifier.size(18.dp),
) {
    Icon(
        when {
            level <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
            level < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
            else -> Icons.AutoMirrored.Rounded.VolumeUp
        },
        contentDescription = "Volume",
        tint = tint,
        modifier = modifier,
    )
}
