package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.data.settings.GlassStyle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import me.priyanshu.vetrowave.desktop.theme.LocalDesktopGlassStyle
import me.priyanshu.vetrowave.desktop.theme.LocalDesktopLiquidGlass
import me.priyanshu.vetrowave.desktop.theme.LocalDesktopProgressiveBlur

/** Main workspace [HazeState] so bars, progressive edges, settings cards, and in-window menus blur underlying artwork cleanly. */
val LocalDesktopWorkspaceHaze = staticCompositionLocalOf<HazeState?> { null }
val LocalDesktopReduceBlur = staticCompositionLocalOf { false }
val LocalDesktopGlassPerf = staticCompositionLocalOf { false }

private const val TOP_PROGRESSIVE_STOPS = 8
private val TopProgressiveFootFade = Brush.verticalGradient(
    colorStops = Array(TOP_PROGRESSIVE_STOPS + 1) { i ->
        val t = i / TOP_PROGRESSIVE_STOPS.toFloat()
        val at = 0.52f + 0.48f * t
        at to Color.Black.copy(alpha = 1f - EaseInOut.transform(t))
    },
)

/**
 * Genuine multi-pass optical glass surface backed by `dev.chrisbanes.haze` when
 * `hazeState` is attached and dynamic blur is allowed, falling back smoothly to solid fill.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.desktopVetroGlass(
    shape: Shape? = null,
    tintColor: Color = glassContainerColor(),
    border: BorderStroke? = null,
    blurRadius: Dp = 30.dp,
    hazeOverride: HazeState? = LocalDesktopWorkspaceHaze.current,
): Modifier {
    val liquid = LocalDesktopLiquidGlass.current
    val style = LocalDesktopGlassStyle.current
    val reduceBlur = LocalDesktopReduceBlur.current
    val glassPerf = LocalDesktopGlassPerf.current

    val clipped = if (shape != null) this.clip(shape) else this
    val useHaze = liquid && !reduceBlur && style != GlassStyle.SOLID && hazeOverride != null
    val effectiveBlur = if (glassPerf) (blurRadius * 0.62f).coerceAtLeast(14.dp) else blurRadius
    val effectiveScale = if (glassPerf) 0.25f else 0.35f

    val frosted = if (useHaze) {
        val styleBlur = when (style) {
            GlassStyle.CLEAR -> 26.dp
            GlassStyle.FROSTED -> effectiveBlur.coerceAtLeast(40.dp)
            GlassStyle.SOLID -> 0.dp
        }
        val hazeAlpha = when (style) {
            GlassStyle.CLEAR -> tintColor.alpha.coerceIn(0.14f, 0.78f)
            GlassStyle.FROSTED -> tintColor.alpha.coerceIn(0.52f, 0.88f)
            GlassStyle.SOLID -> 0.96f
        }
        val effectiveFill = tintColor.copy(alpha = hazeAlpha)
        val fallbackBg = MaterialTheme.colorScheme.background
        clipped
            .hazeEffect(state = requireNotNull(hazeOverride)) {
                blurEnabled = true
                backgroundColor = fallbackBg
                this.blurRadius = styleBlur
                inputScale = HazeInputScale.Fixed(effectiveScale)
                tints = listOf(HazeTint(effectiveFill))
                fallbackTint = HazeTint(effectiveFill)
                noiseFactor = when (style) {
                    GlassStyle.CLEAR -> 0.014f
                    GlassStyle.FROSTED -> 0.045f
                    GlassStyle.SOLID -> 0f
                }
            }
    } else {
        val solidFill = if (style == GlassStyle.SOLID) tintColor.copy(alpha = 0.96f) else tintColor
        clipped.background(solidFill)
    }

    return if (border != null && shape != null) {
        frosted.border(border, shape)
    } else {
        frosted
    }
}

/**
 * Progressive top edge blur ported from VetroWave Mobile's `TopFadeBlur.kt`:
 * blurs scrolling content hardest along the upper edge and dissolves smoothly with zero seam.
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun DesktopTopProgressiveBlur(
    pageColor: Color,
    height: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val enabled = LocalDesktopProgressiveBlur.current && !LocalDesktopReduceBlur.current
    val hazeState = LocalDesktopWorkspaceHaze.current ?: return
    if (!enabled) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(
                Brush.verticalGradient(
                    0f to pageColor.copy(alpha = 0.22f),
                    0.55f to pageColor.copy(alpha = 0.06f),
                    1f to Color.Transparent,
                ),
            )
            .hazeEffect(state = hazeState) {
                blurEnabled = true
                backgroundColor = pageColor
                tints = listOf(HazeTint(pageColor.copy(alpha = 0.12f)))
                blurRadius = 12.dp
                noiseFactor = 0f
                inputScale = HazeInputScale.Fixed(0.35f)
                progressive = HazeProgressive.verticalGradient(
                    easing = EaseInOut,
                    startIntensity = 1f,
                    endIntensity = 0f,
                )
            },
    )
}

/**
 * Crisp BitChord-inspired fast startup reveal (no blocking splash banner, zero "Restoring..." popup).
 */
@Composable
fun VetroStartupReveal(
    reduceAnimation: Boolean,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(if (reduceAnimation) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduceAnimation && progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            )
        } else {
            progress.snapTo(1f)
        }
    }
    val p = progress.value
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = p
            val s = 0.976f + 0.024f * p
            scaleX = s
            scaleY = s
            translationY = (1f - p) * 10.dp.toPx()
            transformOrigin = TransformOrigin.Center
        },
    ) {
        content()
    }
}

/** Subtle specular border matching optical desktop glass without glowing white edge lines. */
@Composable
fun desktopGlassPanelRim(): BorderStroke {
    val bg = MaterialTheme.colorScheme.background
    val style = LocalDesktopGlassStyle.current
    val dark = (bg.red + bg.green + bg.blue) / 3f < 0.5f
    val topAlpha = when (style) {
        GlassStyle.CLEAR -> if (dark) 0.14f else 0.26f
        GlassStyle.FROSTED -> if (dark) 0.11f else 0.22f
        GlassStyle.SOLID -> if (dark) 0.09f else 0.16f
    }
    val sideAlpha = if (dark) 0.06f else 0.12f
    val botAlpha = if (dark) 0.05f else 0.14f
    val edgeTop = if (dark) Color.White else Color.White
    val edgeLow = if (dark) Color.White else Color(0xFF1D2636)
    return BorderStroke(
        0.75.dp,
        Brush.verticalGradient(
            listOf(
                edgeTop.copy(alpha = topAlpha),
                edgeLow.copy(alpha = sideAlpha),
                edgeLow.copy(alpha = botAlpha),
            ),
        ),
    )
}
