package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiTethering
import me.priyanshu.vetrowave.desktop.connect.DesktopLanConnect
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.music.bitchord.ui.components.menuAnchor
import kotlin.math.roundToInt
import coil3.compose.AsyncImage
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PlaylistPrivacy
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.settings.ArtworkStyle
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.GlassStyle
import com.music.bitchord.data.settings.SeekbarStyle
import com.music.bitchord.data.settings.VetroThemePreset
import me.priyanshu.vetrowave.desktop.state.DesktopThemeMode
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.ui.screens.CompactTrackRow
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.player.SyncedLyricsPanel
import com.music.bitchord.ui.player.sharedPlayerNextPainter
import com.music.bitchord.ui.player.sharedPlayerPausePainter
import com.music.bitchord.ui.player.sharedPlayerPlayPainter
import com.music.bitchord.ui.player.sharedPlayerPreviousPainter
import com.music.bitchord.ui.theme.rememberArtworkPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine
import me.priyanshu.vetrowave.desktop.audio.DesktopPcmDsp
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopIntegrationsStore
import me.priyanshu.vetrowave.desktop.state.DesktopLibrarySection
import me.priyanshu.vetrowave.desktop.state.DesktopLogo
import me.priyanshu.vetrowave.desktop.state.DesktopRoute
import me.priyanshu.vetrowave.desktop.state.DesktopSearchScope
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import me.priyanshu.vetrowave.desktop.voice.assistant.DesktopVioToolbarButton
import me.priyanshu.vetrowave.desktop.state.MainRightDrawer
import me.priyanshu.vetrowave.desktop.theme.DESKTOP_VETRO_THEMES
import me.priyanshu.vetrowave.desktop.theme.LocalDesktopGlassStyle
import me.priyanshu.vetrowave.desktop.theme.VetroAnimatedBackdrop
import me.priyanshu.vetrowave.desktop.theme.VetroThemeFamily
import me.priyanshu.vetrowave.desktop.theme.desktopSpec
import me.priyanshu.vetrowave.desktop.theme.generateDesktopLightThemeStops

@Composable
fun glassContainerColor(alphaOverride: Float? = null): Color {
    val style = LocalDesktopGlassStyle.current
    val bg = MaterialTheme.colorScheme.background
    val dark = (bg.red + bg.green + bg.blue) / 3f < 0.5f
    // BitChord --glassMaterialBackground (#262628 @ 0.58f) so colorful art bleeds through cleanly.
    val neutralDark = lerp(Color(0xFF262628), bg, 0.14f)
    val neutralLight = lerp(Color(0xFFF6F7FA), bg, 0.14f)
    val base = if (dark) neutralDark else neutralLight
    val alpha = when (style) {
        GlassStyle.CLEAR -> (alphaOverride?.times(0.55f) ?: if (dark) 0.34f else 0.52f).coerceIn(0.24f, 0.52f)
        GlassStyle.FROSTED -> alphaOverride ?: if (dark) 0.58f else 0.72f
        GlassStyle.SOLID -> if (dark) 0.95f else 0.97f
    }
    return base.copy(alpha = alpha)
}

/** In-window popup glass tint with translucent frosted charcoal matching Apple/dark frosted glass menus. */
@Composable
fun inWindowPopupGlassTint(): Color {
    val style = LocalDesktopGlassStyle.current
    val bg = MaterialTheme.colorScheme.background
    val dark = (bg.red + bg.green + bg.blue) / 3f < 0.5f
    val base = if (dark) lerp(Color(0xFF28282C), bg, 0.08f) else lerp(Color(0xFFF6F7FA), bg, 0.10f)
    val alpha = when (style) {
        GlassStyle.CLEAR -> if (dark) 0.36f else 0.56f
        GlassStyle.FROSTED -> if (dark) 0.44f else 0.68f
        GlassStyle.SOLID -> if (dark) 0.94f else 0.97f
    }
    return base.copy(alpha = alpha)
}

@Composable
fun glassSpecularBorder(): BorderStroke {
    val style = LocalDesktopGlassStyle.current
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val edgeColor = if (dark) Color.White else Color.Black
    val topAlpha = when (style) {
        GlassStyle.CLEAR -> if (dark) 0.24f else 0.14f
        GlassStyle.FROSTED -> if (dark) 0.16f else 0.12f
        GlassStyle.SOLID -> if (dark) 0.12f else 0.08f
    }
    return BorderStroke(
        width = 0.85.dp,
        brush = Brush.verticalGradient(
            listOf(
                edgeColor.copy(alpha = topAlpha),
                edgeColor.copy(alpha = 0.03f),
                edgeColor.copy(alpha = topAlpha * 0.40f),
            ),
        ),
    )
}

/** High-legibility glass popup tint for external OS popups where Compose haze cannot cross window layers. */
@Composable
fun liquidPopupContainerColor(): Color {
    val style = LocalDesktopGlassStyle.current
    val bg = MaterialTheme.colorScheme.background
    val dark = (bg.red + bg.green + bg.blue) / 3f < 0.5f
    val base = if (dark) lerp(Color(0xFF24252A), bg, 0.12f) else lerp(Color(0xFFF8F9FB), bg, 0.12f)
    val alpha = when (style) {
        GlassStyle.CLEAR -> if (dark) 0.72f else 0.84f
        GlassStyle.FROSTED -> if (dark) 0.78f else 0.88f
        GlassStyle.SOLID -> if (dark) 0.96f else 0.98f
    }
    return base.copy(alpha = alpha)
}

/** Crisp thin glass rim matching translucent optical glass menus. */
@Composable
fun liquidPopupBorder(): BorderStroke {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val edge = if (dark) Color.White else Color.Black
    return BorderStroke(
        width = 0.85.dp,
        brush = Brush.verticalGradient(
            listOf(
                edge.copy(alpha = if (dark) 0.25f else 0.14f),
                edge.copy(alpha = if (dark) 0.10f else 0.05f),
                edge.copy(alpha = if (dark) 0.18f else 0.09f),
            ),
        ),
    )
}

/** Apple-style Share glyph (`Icons.Rounded.IosShare`, matching iOS/macOS `square.and.arrow.up`). */
val AppleShareIcon: ImageVector
    get() = Icons.Rounded.IosShare

/** Rounded sidebar collapse/expand symbol matching Apple Music / user icon spec. */
@Composable
private fun AppleSidebarCollapseIcon(
    collapsed: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = (w * 0.088f).coerceAtLeast(1.5f)
        val pad = strokePx * 0.9f
        val rw = w - pad * 2f
        val rh = h - pad * 2f
        val cr = (w * 0.17f).coerceAtLeast(2.5f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(pad, pad),
            size = Size(rw, rh),
            cornerRadius = CornerRadius(cr, cr),
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val splitX = pad + rw * 0.34f
        drawLine(
            color = tint,
            start = Offset(splitX, pad),
            end = Offset(splitX, pad + rh),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        val midY = h * 0.5f
        val chevH = rh * 0.19f
        val chevW = rw * 0.14f
        val cx = pad + rw * 0.68f
        if (collapsed) {
            drawLine(tint, Offset(cx - chevW, midY - chevH), Offset(cx + chevW * 0.3f, midY), strokePx, StrokeCap.Round)
            drawLine(tint, Offset(cx + chevW * 0.3f, midY), Offset(cx - chevW, midY + chevH), strokePx, StrokeCap.Round)
        } else {
            drawLine(tint, Offset(cx + chevW * 0.3f, midY - chevH), Offset(cx - chevW, midY), strokePx, StrokeCap.Round)
            drawLine(tint, Offset(cx - chevW, midY), Offset(cx + chevW * 0.3f, midY + chevH), strokePx, StrokeCap.Round)
        }
    }
}

/** Tiny corner scroll guide that fades in ONLY while scrolling inside menu popups. */
@Composable
private fun MenuPopupScrollbar(
    scrollState: ScrollState,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (scrollState.maxValue <= 0) return
    val scope = rememberCoroutineScope()
    val alpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 1f else 0f,
        animationSpec = tween(durationMillis = if (scrollState.isScrollInProgress) 90 else 320),
        label = "menuScrollGuideAlpha",
    )
    if (alpha <= 0.01f && !scrollState.isScrollInProgress) return
    val thumbColor = (if (dark) Color.White else Color.Black).copy(alpha = (if (dark) 0.34f else 0.28f) * alpha)
    var heightPx by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .width(5.dp)
            .fillMaxHeight()
            .padding(top = 14.dp, bottom = 14.dp, start = 1.dp, end = 1.5.dp)
            .onSizeChanged { heightPx = it.height.toFloat() }
            .pointerInput(scrollState, scrollState.maxValue, heightPx) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (heightPx > 1f && scrollState.maxValue > 0) {
                        val delta = (dragAmount / heightPx) * (scrollState.maxValue + heightPx)
                        scope.launch {
                            scrollState.scrollTo((scrollState.value + delta).roundToInt().coerceIn(0, scrollState.maxValue))
                        }
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val h = size.height
            val w = size.width
            val total = (h + scrollState.maxValue.toFloat()).coerceAtLeast(1f)
            val thumbH = (h * (h / total)).coerceIn(14.dp.toPx(), h * 0.45f)
            val frac = scrollState.value.toFloat() / scrollState.maxValue.toFloat().coerceAtLeast(1f)
            val thumbY = frac * (h - thumbH)
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(0f, thumbY),
                size = Size(w, thumbH),
                cornerRadius = CornerRadius(w / 2f, w / 2f),
            )
        }
    }
}

/** Apple Music-style rounded speech bubble with double quotes matching top-bar controls cleanly. */
val AppleLyricsQuoteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppleLyricsQuote",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            // Outer rounded speech bubble with bottom-left tail
            moveTo(6f, 3.5f)
            lineTo(18f, 3.5f)
            curveTo(19.93f, 3.5f, 21.5f, 5.07f, 21.5f, 7f)
            lineTo(21.5f, 15.2f)
            curveTo(21.5f, 17.13f, 19.93f, 18.7f, 18f, 18.7f)
            lineTo(10.6f, 18.7f)
            lineTo(6.4f, 21.6f)
            lineTo(6.4f, 18.7f)
            lineTo(6f, 18.7f)
            curveTo(4.07f, 18.7f, 2.5f, 17.13f, 2.5f, 15.2f)
            lineTo(2.5f, 7f)
            curveTo(2.5f, 5.07f, 4.07f, 3.5f, 6f, 3.5f)
            close()
            // Inner hollow cut so icon matches outline style of speaker & queue glyphs
            moveTo(6.2f, 5.4f)
            curveTo(5.2f, 5.4f, 4.4f, 6.2f, 4.4f, 7.2f)
            lineTo(4.4f, 15.0f)
            curveTo(4.4f, 16.0f, 5.2f, 16.8f, 6.2f, 16.8f)
            lineTo(8.3f, 16.8f)
            lineTo(8.3f, 18.1f)
            lineTo(10.2f, 16.8f)
            lineTo(17.8f, 16.8f)
            curveTo(18.8f, 16.8f, 19.6f, 16.0f, 19.6f, 15.0f)
            lineTo(19.6f, 7.2f)
            curveTo(19.6f, 6.2f, 18.8f, 5.4f, 17.8f, 5.4f)
            close()
        }
        // Left & right quote marks inside bubble
        path(fill = SolidColor(Color.Black)) {
            moveTo(8.0f, 8.8f)
            horizontalLineTo(10.6f)
            verticalLineTo(11.3f)
            curveTo(10.6f, 12.7f, 9.7f, 13.5f, 8.4f, 13.8f)
            lineTo(7.9f, 12.6f)
            curveTo(8.7f, 12.4f, 9.2f, 12.0f, 9.3f, 11.4f)
            horizontalLineTo(8.0f)
            close()
            moveTo(13.2f, 8.8f)
            horizontalLineTo(15.8f)
            verticalLineTo(11.3f)
            curveTo(15.8f, 12.7f, 14.9f, 13.5f, 13.6f, 13.8f)
            lineTo(13.1f, 12.6f)
            curveTo(13.9f, 12.4f, 14.4f, 12.0f, 14.5f, 11.4f)
            horizontalLineTo(13.2f)
            close()
        }
    }.build()
}

/** Active filled speech bubble with carved quote cutouts glowing crisp white when Lyrics drawer is open. */
val AppleLyricsActiveQuoteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppleLyricsActiveQuote",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            moveTo(6f, 3.5f)
            lineTo(18f, 3.5f)
            curveTo(19.93f, 3.5f, 21.5f, 5.07f, 21.5f, 7f)
            lineTo(21.5f, 15.2f)
            curveTo(21.5f, 17.13f, 19.93f, 18.7f, 18f, 18.7f)
            lineTo(10.6f, 18.7f)
            lineTo(6.4f, 21.6f)
            lineTo(6.4f, 18.7f)
            lineTo(6f, 18.7f)
            curveTo(4.07f, 18.7f, 2.5f, 17.13f, 2.5f, 15.2f)
            lineTo(2.5f, 7f)
            curveTo(2.5f, 5.07f, 4.07f, 3.5f, 6f, 3.5f)
            close()
            moveTo(8.0f, 8.8f)
            horizontalLineTo(10.6f)
            verticalLineTo(11.3f)
            curveTo(10.6f, 12.7f, 9.7f, 13.5f, 8.4f, 13.8f)
            lineTo(7.9f, 12.6f)
            curveTo(8.7f, 12.4f, 9.2f, 12.0f, 9.3f, 11.4f)
            horizontalLineTo(8.0f)
            close()
            moveTo(13.2f, 8.8f)
            horizontalLineTo(15.8f)
            verticalLineTo(11.3f)
            curveTo(15.8f, 12.7f, 14.9f, 13.5f, 13.6f, 13.8f)
            lineTo(13.1f, 12.6f)
            curveTo(13.9f, 12.4f, 14.4f, 12.0f, 14.5f, 11.4f)
            horizontalLineTo(13.2f)
            close()
        }
    }.build()
}

@Composable
fun VetroLaunchSplashScreen(
    logo: DesktopLogo,
    hasRestoredTrack: Boolean,
) {
    val spec = DESKTOP_VETRO_THEMES.first { it.preset == VetroThemePreset.EMBER_SPECTRUM }
    val pulse = rememberInfiniteTransition()
    val scale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        VetroAnimatedBackdrop(spec = spec, darkTheme = true, reduceMotion = false)

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(scale)
                        .background(
                            brush = Brush.radialGradient(
                                listOf(spec.accentDark.copy(alpha = glowAlpha), Color.Transparent),
                            ),
                            shape = CircleShape,
                        ),
                )
                VetroDesktopLogoBadge(
                    logo = logo,
                    modifier = Modifier.size(84.dp).scale(scale),
                    cornerRadius = 22.dp,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "VetroWave",
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (hasRestoredTrack) "VetroWave" else "Preparing workspace...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }

            CircularProgressIndicator(
                color = spec.accentDark,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp,
            )
        }
    }
}

@Composable
fun VetroOnboardingFlow(
    logo: DesktopLogo,
    controller: DesktopAppController,
    onFinish: (name: String) -> Unit,
) {
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(DesktopSettings.userName.value) }
    var showManualCookie by remember { mutableStateOf(false) }
    var cookieInput by remember { mutableStateOf("") }
    var presetIdx by remember { mutableIntStateOf(0) }
    val auraPresets = remember { DESKTOP_VETRO_THEMES.filter { it.isAura } }

    val googleInProgress by controller.googleSignInInProgress.collectAsState()
    val googleStatus by controller.googleSignInStatus.collectAsState()
    val signedIn by controller.signedIn.collectAsState()

    LaunchedEffect(signedIn, page) {
        if (signedIn && page == 1) onFinish(name)
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(4_200L)
            presetIdx = (presetIdx + 1) % auraPresets.size
        }
    }

    val activeSpec = auraPresets[presetIdx]
    // Page 2 shifts smoothly into warm crimson/rose YouTube-inspired tones like mobile ConnectPage
    val targetAccent = if (page == 1) Color(0xFFFF1E3C) else activeSpec.accentDark
    val targetSecondary = if (page == 1) Color(0xFFC2185B) else activeSpec.secondaryGlow
    val targetTertiary = if (page == 1) Color(0xFF4A1C8C) else activeSpec.tertiaryGlow
    val animAccent by animateColorAsState(targetAccent, tween(1800, easing = FastOutSlowInEasing))
    val animSecondary by animateColorAsState(targetSecondary, tween(1800, easing = FastOutSlowInEasing))
    val animTertiary by animateColorAsState(targetTertiary, tween(1800, easing = FastOutSlowInEasing))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VetroAnimatedBackdrop(
            spec = activeSpec.copy(
                accentDark = animAccent,
                secondaryGlow = animSecondary,
                tertiaryGlow = animTertiary,
            ),
            darkTheme = true,
            reduceMotion = false,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.08f),
                        0.52f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.48f),
                    ),
                ),
        )

        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val boxShape = RoundedCornerShape(28.dp)
            Surface(
                color = Color(0xBA121318),
                contentColor = Color.White,
                shape = boxShape,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.06f),
                            Color.White.copy(alpha = 0.14f),
                        ),
                    ),
                ),
                modifier = Modifier
                    .width(440.dp)
                    .heightIn(max = 580.dp)
                    .clip(boxShape),
            ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val forward = targetState > initialState
                    val slideSpec = tween<IntOffset>(380, easing = FastOutSlowInEasing)
                    (slideInHorizontally(slideSpec) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(280, 60)))
                        .togetherWith(
                            slideOutHorizontally(slideSpec) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180)),
                        )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 26.dp),
            ) { shownPage ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (shownPage == 0) {
                        VetroWaveSymbolV(tint = Color.White, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Welcome to\nVetroWave",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp,
                            ),
                            color = Color.White,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Apple-inspired spatial glass meets YouTube Music on Windows.",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                            color = Color.White.copy(alpha = 0.72f),
                        )

                        Spacer(Modifier.height(24.dp))

                        Text(
                            text = "What should we call you?",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                        Spacer(Modifier.height(8.dp))

                        val nameStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (name.isEmpty()) {
                                Text(
                                    text = "Your name",
                                    style = nameStyle,
                                    color = Color.White.copy(alpha = 0.40f),
                                )
                            }
                            BasicTextField(
                                value = name,
                                onValueChange = { name = it.take(40) },
                                singleLine = true,
                                textStyle = nameStyle,
                                cursorBrush = SolidColor(Color.White),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = {
                                        DesktopSettings.setUserName(name)
                                        if (signedIn) onFinish(name) else page = 1
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "This appears in your personalized Home greeting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.56f),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                        Spacer(Modifier.height(16.dp))

                        Button(
                            onClick = {
                                DesktopSettings.setUserName(name)
                                if (signedIn) onFinish(name) else page = 1
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0E1016),
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text(
                                text = "Continue",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .clickable {
                                    controller.cancelGoogleSignIn()
                                    page = 0
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Connect Your\nMusic Library",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 30.sp,
                                lineHeight = 34.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.8).sp,
                            ),
                            color = Color.White,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Sign in with Google to sync Liked Songs, Playlists, Recently Played, and personalized mixes.",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
                            color = Color.White.copy(alpha = 0.74f),
                        )

                        Spacer(Modifier.height(24.dp))

                        if (!googleStatus.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = googleStatus!!,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.weight(1f),
                                )
                                if (googleInProgress) {
                                    TextButton(onClick = { controller.cancelGoogleSignIn() }) {
                                        Text("Cancel", color = Color.White)
                                    }
                                }
                            }
                        }

                        if (showManualCookie) {
                            OutlinedTextField(
                                value = cookieInput,
                                onValueChange = { cookieInput = it },
                                minLines = 2,
                                maxLines = 3,
                                label = { Text("YouTube Music Cookie Header") },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                            )
                            if (cookieInput.isNotBlank()) {
                                Button(
                                    onClick = {
                                        controller.applySessionCookie(cookieInput)
                                        onFinish(name)
                                    },
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = animAccent, contentColor = Color.White),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(bottom = 8.dp),
                                ) {
                                    Text("Connect Cookie", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                controller.startGoogleSignIn { onFinish(name) }
                            },
                            enabled = !googleInProgress,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E1016)),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            if (googleInProgress) {
                                CircularProgressIndicator(color = Color(0xFF0E1016), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Waiting for Google Sign-In...", fontWeight = FontWeight.Bold)
                            } else {
                                Text("Sign in with Google", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                controller.cancelGoogleSignIn()
                                onFinish(name)
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White.copy(alpha = 0.16f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                        ) {
                            Text("Skip for now", style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton(onClick = { showManualCookie = !showManualCookie }) {
                                Text(
                                    text = if (showManualCookie) "Hide manual cookie entry" else "Use cookie manually",
                                    color = Color.White.copy(alpha = 0.68f),
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
fun DesktopSidebar(
    controller: DesktopAppController,
    activeRoute: DesktopRoute,
    activeLibrarySection: DesktopLibrarySection,
    hasSubPage: Boolean,
    canGoBack: Boolean,
    logo: DesktopLogo,
    accountName: String?,
    signedIn: Boolean,
    onToggleFullscreenPlayer: () -> Unit = {},
) {
    val searchQuery by controller.searchQuery.collectAsState()
    val searchSuggestions by controller.searchSuggestions.collectAsState()
    val searchTypeahead by controller.searchTypeahead.collectAsState()
    val searchHistory by controller.searchHistory.collectAsState()
    val searchFocusTrigger by controller.searchFocusTrigger.collectAsState()
    val playlists by controller.userPlaylists.collectAsState()
    val libraryPlaylistItems by controller.libraryPlaylists.collectAsState()
    val libraryState by controller.libraryState.collectAsState()
    val sidebarPlaylists = remember(libraryPlaylistItems, playlists, libraryState) {
        DesktopAppController.mergeYouTubePlaylistCards(
            libraryPlaylists = libraryPlaylistItems,
            userPlaylists = playlists,
            libraryPage = (libraryState as? UiState.Success)?.data,
        )
    }
    val account by controller.account.collectAsState()
    val channels by controller.accountChannels.collectAsState()
    val activeChannelSel by controller.activeChannelSelection.collectAsState()
    val shuffleOn by controller.shuffleEnabled.collectAsState()
    val repeatMode by controller.repeatMode.collectAsState()
    val autoplayOn by controller.autoplayEnabled.collectAsState()

    var libraryExpanded by remember { mutableStateOf(false) }
    var playlistsExpanded by remember { mutableStateOf(false) }
    var libraryMoreMenuOpen by remember { mutableStateOf(false) }
    var editLibrarySidebarOpen by remember { mutableStateOf(false) }
    var showLibRecent by remember { mutableStateOf(true) }
    var showLibArtists by remember { mutableStateOf(true) }
    var showLibAlbums by remember { mutableStateOf(true) }
    var showLibSongs by remember { mutableStateOf(true) }
    var showLibAllPlaylists by remember { mutableStateOf(true) }
    var sidebarCollapsed by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var dismissDropdown by remember { mutableStateOf(false) }
    val showAppMenu by controller.appMenuOpen.collectAsState()
    val showProfileMenu by controller.profileMenuOpen.collectAsState()
    val searchFocusRequester = remember { FocusRequester() }
    val sidebarWidth by animateDpAsState(
        targetValue = if (sidebarCollapsed) 62.dp else 244.dp,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "sidebarWidth",
    )

    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0) {
            sidebarCollapsed = false
            dismissDropdown = false
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val searchFill = glassContainerColor()
    val searchBorderColor = if (searchFocused) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.14f else 0.12f)
    }

    Row(
        modifier = Modifier
            .width(sidebarWidth)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .desktopVetroGlass(
                    tintColor = glassContainerColor(),
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.03f else 0.12f),
                            Color.Transparent,
                            Color.White.copy(alpha = if (dark) 0.01f else 0.04f),
                        ),
                    ),
                ),
        ) {
            if (sidebarCollapsed) {
                val activeRoute by controller.route.collectAsState()
                val activeLibrarySection by controller.librarySection.collectAsState()
                val hasSubPage = controller.subPage.collectAsState().value != null

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = { controller.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            sidebarCollapsed = false
                            controller.triggerSearchFocus()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    CollapsedSidebarIconBtn(
                        icon = Icons.Rounded.Home,
                        contentDescription = "Home",
                        selected = activeRoute == DesktopRoute.HOME && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.HOME) }

                    CollapsedSidebarIconBtn(
                        icon = Icons.Rounded.GridView,
                        contentDescription = "Explore",
                        selected = activeRoute == DesktopRoute.EXPLORE && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.EXPLORE) }

                    CollapsedSidebarIconBtn(
                        icon = Icons.Rounded.Radio,
                        contentDescription = "Radio",
                        selected = activeRoute == DesktopRoute.RADIO && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.RADIO) }

                    CollapsedSidebarIconBtn(
                        icon = Icons.Rounded.LibraryMusic,
                        contentDescription = "Library",
                        selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection != DesktopLibrarySection.PLAYLISTS,
                    ) { controller.navigateLibrary(DesktopLibrarySection.ALL) }

                    CollapsedSidebarIconBtn(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Playlists",
                        selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection == DesktopLibrarySection.PLAYLISTS,
                    ) { controller.navigateLibrary(DesktopLibrarySection.PLAYLISTS) }

                    CollapsedSidebarIconBtn(
                        icon = Icons.Rounded.WifiTethering,
                        contentDescription = "Wi-Fi & Connect",
                        selected = activeRoute == DesktopRoute.TRANSFER && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.TRANSFER) }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(
                        onClick = { sidebarCollapsed = false },
                        modifier = Modifier.size(36.dp),
                    ) {
                        AppleSidebarCollapseIcon(
                            collapsed = true,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            } else {
            // Top header bar inside sidebar: Back <- + Logo + VetroWave + ⋯ Power Menu
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
            ) {
                IconButton(
                    onClick = { controller.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                VetroWaveSymbolV(
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "VetroWave",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (me.priyanshu.vetrowave.desktop.state.DesktopStatsStore.isReplaySeasonActive()) {
                    Spacer(Modifier.width(4.dp))
                    VetroReplayHeaderPill(
                        onClick = { controller.replayStoryMode.value = 1 },
                    )
                }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(
                        onClick = {
                            val next = !showAppMenu
                            controller.dismissChromeMenus()
                            controller.appMenuOpen.value = next
                        },
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Rounded.MoreHoriz,
                            contentDescription = "VetroWave Menu",
                            tint = if (showAppMenu) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Clean Search navigation row (opens dedicated Search page with centered search bar)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                SidebarNavItem(
                    icon = Icons.Rounded.Search,
                    label = "Search",
                    selected = activeRoute == DesktopRoute.SEARCH && !hasSubPage,
                ) {
                    controller.searchDropdownOpen.value = false
                    controller.navigate(DesktopRoute.SEARCH)
                    controller.triggerSearchFocus()
                }
            }

            // Scrollable navigation body with true progressive bottom blur
            val uiLang = DesktopL10n.activeLang()
            val sidebarNavHaze = rememberDesktopHazeState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .desktopBottomEdgeFade(fadeHeight = 52.dp)
                        .desktopHazeSource(sidebarNavHaze)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SidebarNavItem(
                        icon = Icons.Rounded.Home,
                        label = DesktopL10n.t(uiLang, "nav_home"),
                        selected = activeRoute == DesktopRoute.HOME && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.HOME) }

                    SidebarNavItem(
                        icon = Icons.Rounded.GridView,
                        label = DesktopL10n.t(uiLang, "nav_explore"),
                        selected = activeRoute == DesktopRoute.EXPLORE && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.EXPLORE) }

                    SidebarNavItem(
                        icon = Icons.Rounded.Radio,
                        label = DesktopL10n.t(uiLang, "nav_radio"),
                        selected = activeRoute == DesktopRoute.RADIO && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.RADIO) }

                    // Library expandable row (equal spacing with Home / New / Radio)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SidebarSectionHeader(
                            icon = Icons.Rounded.LibraryMusic,
                            title = DesktopL10n.t(uiLang, "nav_library"),
                            selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && !libraryExpanded,
                            expanded = libraryExpanded,
                            onToggle = { libraryExpanded = !libraryExpanded },
                            onHeaderClick = { controller.navigate(DesktopRoute.LIBRARY) },
                            trailingIcon = Icons.Rounded.MoreHoriz,
                            onTrailingClick = { libraryMoreMenuOpen = true },
                        )
                        DropdownMenu(
                            expanded = libraryMoreMenuOpen,
                            onDismissRequest = {
                                libraryMoreMenuOpen = false
                                editLibrarySidebarOpen = false
                            },
                            modifier = Modifier
                                .width(226.dp)
                                .background(Color.Transparent)
                                .desktopVetroGlass(
                                    shape = RoundedCornerShape(16.dp),
                                    tintColor = inWindowPopupGlassTint(),
                                    border = liquidPopupBorder(),
                                    blurRadius = 24.dp,
                                ),
                            containerColor = Color.Transparent,
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 16.dp,
                        ) {
                            if (!editLibrarySidebarOpen) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text("Open Library") },
                                    onClick = {
                                        libraryMoreMenuOpen = false
                                        controller.navigate(DesktopRoute.LIBRARY)
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    text = { Text("Edit Library Sidebar") },
                                    onClick = {
                                        editLibrarySidebarOpen = true
                                    },
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Edit Library", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Done",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            editLibrarySidebarOpen = false
                                            libraryMoreMenuOpen = false
                                        },
                                    )
                                }
                                listOf(
                                    Triple("Recently Added", showLibRecent) { v: Boolean -> showLibRecent = v },
                                    Triple("Artists", showLibArtists) { v: Boolean -> showLibArtists = v },
                                    Triple("Albums", showLibAlbums) { v: Boolean -> showLibAlbums = v },
                                    Triple("Songs", showLibSongs) { v: Boolean -> showLibSongs = v },
                                    Triple("All Playlists", showLibAllPlaylists) { v: Boolean -> showLibAllPlaylists = v },
                                ).forEach { (label, checked, onChange) ->
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                                                contentDescription = null,
                                                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
                                        onClick = { onChange(!checked) },
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = libraryExpanded,
                        enter = expandVertically(tween(180)) + fadeIn(tween(140)),
                        exit = shrinkVertically(tween(160)) + fadeOut(tween(110)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (showLibRecent) {
                                SidebarNavItem(
                                    icon = Icons.Rounded.Schedule,
                                    label = DesktopL10n.t(uiLang, "nav_recent"),
                                    selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage &&
                                        activeLibrarySection == DesktopLibrarySection.RECENT,
                                    indented = true,
                                ) { controller.navigateLibrary(DesktopLibrarySection.RECENT) }
                            }
                            if (showLibArtists) {
                                SidebarNavItem(
                                    icon = Icons.Rounded.Mic,
                                    label = DesktopL10n.t(uiLang, "nav_artists"),
                                    selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection == DesktopLibrarySection.ARTISTS,
                                    indented = true,
                                ) { controller.navigateLibrary(DesktopLibrarySection.ARTISTS) }
                            }
                            if (showLibAlbums) {
                                SidebarNavItem(
                                    icon = Icons.Rounded.Album,
                                    label = DesktopL10n.t(uiLang, "nav_albums"),
                                    selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection == DesktopLibrarySection.ALBUMS,
                                    indented = true,
                                ) { controller.navigateLibrary(DesktopLibrarySection.ALBUMS) }
                            }
                            if (showLibSongs) {
                                SidebarNavItem(
                                    icon = Icons.Rounded.MusicNote,
                                    label = DesktopL10n.t(uiLang, "nav_songs"),
                                    selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection == DesktopLibrarySection.SONGS,
                                    indented = true,
                                ) { controller.navigateLibrary(DesktopLibrarySection.SONGS) }
                            }
                            if (showLibAllPlaylists) {
                                SidebarNavItem(
                                    icon = Icons.Rounded.GridView,
                                    label = DesktopL10n.t(uiLang, "nav_all_playlists"),
                                    selected = activeRoute == DesktopRoute.LIBRARY && !hasSubPage && activeLibrarySection == DesktopLibrarySection.PLAYLISTS,
                                    indented = true,
                                ) { controller.navigateLibrary(DesktopLibrarySection.PLAYLISTS) }
                            }
                        }
                    }

                    // Restored Wi-Fi Transfer row at the bottom (equal spacing)
                    SidebarNavItem(
                        icon = Icons.Rounded.WifiTethering,
                        label = DesktopL10n.t(uiLang, "nav_transfer"),
                        selected = activeRoute == DesktopRoute.TRANSFER && !hasSubPage,
                    ) { controller.navigate(DesktopRoute.TRANSFER) }
                    Spacer(Modifier.height(48.dp))
                }
                val sidebarBlurColor = if (dark) Color(0xFF141518) else MaterialTheme.colorScheme.surface
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    DesktopBottomProgressiveBlur(
                        hazeState = sidebarNavHaze,
                        pageColor = sidebarBlurColor,
                        height = 46.dp,
                    )
                }
            }
            }

            // Bottom pinned: Username / Switch Account Popup (Settings gear sits at top-right of this popup)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (sidebarCollapsed) 6.dp else 10.dp, vertical = 8.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = if (sidebarCollapsed) Alignment.Center else Alignment.CenterStart) {
                    val accountInteraction = remember { MutableInteractionSource() }
                    val accountHovered by accountInteraction.collectIsHoveredAsState()
                    val displayLabel = if (signedIn) {
                        account?.name?.ifBlank { accountName.orEmpty() } ?: accountName?.ifBlank { "Signed In" } ?: "Signed In"
                    } else {
                        accountName?.ifBlank { "Sign In" } ?: "Sign In"
                    }
                    val initials = displayLabel.split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .take(2)
                        .joinToString("")
                        .ifBlank { "V" }

                    if (sidebarCollapsed) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (signedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                                )
                                .clickable(interactionSource = accountInteraction, indication = null) {
                                    val next = !showProfileMenu
                                    controller.dismissChromeMenus()
                                    controller.profileMenuOpen.value = next
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            val avatarUrl = account?.thumbnailUrl
                            if (signedIn && !avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = avatarUrl.artworkAt(100),
                                    contentDescription = displayLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (accountHovered || showProfileMenu) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
                                .clickable(interactionSource = accountInteraction, indication = null) {
                                    val next = !showProfileMenu
                                    controller.dismissChromeMenus()
                                    controller.profileMenuOpen.value = next
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (signedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                val avatarUrl = account?.thumbnailUrl
                                if (signedIn && !avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = avatarUrl.artworkAt(80),
                                        contentDescription = displayLabel,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Text(
                                        text = initials,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        IconButton(
                            onClick = { sidebarCollapsed = true },
                            modifier = Modifier.size(32.dp),
                        ) {
                            AppleSidebarCollapseIcon(
                                collapsed = false,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    }
                }
            }
        }

        // Flush 1dp separator between sidebar and main workspace (crisp edge matching user's request)
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.14f else 0.12f)),
        )
    }
}

@Composable
fun DesktopAppMenuCard(
    controller: DesktopAppController,
    onToggleFullscreenPlayer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shuffleOn by controller.shuffleEnabled.collectAsState()
    val repeatMode by controller.repeatMode.collectAsState()
    val autoplayOn by controller.autoplayEnabled.collectAsState()
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .width(268.dp)
            .shadow(22.dp, shape, clip = false)
            .desktopVetroGlass(
                shape = shape,
                tintColor = inWindowPopupGlassTint(),
                border = liquidPopupBorder(),
                blurRadius = 34.dp,
            ),
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
            ) {
                SidebarAppMenuItem(icon = Icons.Rounded.LibraryMusic, label = "Library", shortcut = "Ctrl+L") {
                    onDismiss()
                    controller.navigate(DesktopRoute.LIBRARY)
                }
                SidebarAppMenuItem(
                    icon = Icons.Rounded.Shuffle,
                    label = if (shuffleOn) "True Shuffle: On" else "True Shuffle: Off",
                ) { controller.toggleShuffle() }
                SidebarAppMenuItem(
                    icon = if (repeatMode == 2) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    label = when (repeatMode) {
                        1 -> "Repeat: All"
                        2 -> "Repeat: One"
                        else -> "Repeat: Off"
                    },
                ) { controller.cycleRepeat() }
                SidebarAppMenuItem(
                    icon = Icons.Rounded.AllInclusive,
                    label = if (autoplayOn) "Autoplay Radio: On" else "Autoplay Radio: Off",
                ) { controller.toggleAutoplay() }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 4.dp))
                SidebarAppMenuItem(icon = Icons.Rounded.GraphicEq, label = "Crossfade & Audio Fade Mix") {
                    onDismiss()
                    controller.openSettingsCategory("PLAYBACK")
                }
                SidebarAppMenuItem(icon = Icons.Rounded.Equalizer, label = "10-Band Equaliser", shortcut = "Ctrl+Shift+E") {
                    onDismiss()
                    controller.openSettingsCategory("PLAYBACK")
                }
                SidebarAppMenuItem(icon = Icons.Rounded.VolumeUp, label = "Audio Output Device") {
                    onDismiss()
                    controller.showOutputPicker.value = true
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 4.dp))
                SidebarAppMenuItem(icon = Icons.Rounded.PlayArrow, label = "Go to Current Song", shortcut = "Ctrl+G") {
                    onDismiss()
                    if (controller.currentSong.value != null) controller.nowPlayingOpen.value = true
                }
                SidebarAppMenuItem(icon = Icons.Rounded.PictureInPictureAlt, label = "Switch to Mini Player", shortcut = "Ctrl+Shift+M") {
                    onDismiss()
                    controller.toggleMiniPlayer()
                }
                SidebarAppMenuItem(icon = Icons.Rounded.OpenInFull, label = "Full-Screen Player", shortcut = "Ctrl+Shift+F") {
                    onDismiss()
                    onToggleFullscreenPlayer()
                }
                SidebarAppMenuItem(icon = Icons.Rounded.Lyrics, label = "Lyrics Providers & Sync") {
                    onDismiss()
                    controller.openSettingsCategory("SOURCES")
                }
                SidebarAppMenuItem(icon = Icons.Rounded.Link, label = "Import Playlist by Link") {
                    onDismiss()
                    controller.importPlaylistDialogOpen.value = true
                }
                SidebarAppMenuItem(icon = Icons.Rounded.Groups, label = "Listen Together Party") {
                    onDismiss()
                    controller.openSettingsCategory("LISTEN_TOGETHER")
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 4.dp))
                SidebarAppMenuItem(icon = Icons.Rounded.Settings, label = "Settings", shortcut = "Ctrl+,") {
                    onDismiss()
                    controller.navigate(DesktopRoute.SETTINGS)
                }
                SidebarAppMenuItem(icon = Icons.Rounded.OpenInNew, label = "Updates & About", shortcut = "F1") {
                    onDismiss()
                    controller.openSettingsCategory("UPDATES")
                }
            }
        }
    }
}

@Composable
fun DesktopProfileMenuCard(
    controller: DesktopAppController,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val account by controller.account.collectAsState()
    val signedIn by controller.signedIn.collectAsState()
    val channels by controller.accountChannels.collectAsState()
    val activeChannelSel by controller.activeChannelSelection.collectAsState()
    val userName by DesktopSettings.userName.collectAsState()
    val accountName = userName.ifBlank { account?.name.orEmpty() }.ifBlank { null }
    val displayLabel = if (signedIn) {
        account?.name?.ifBlank { accountName.orEmpty() } ?: accountName?.ifBlank { "Signed In" } ?: "Signed In"
    } else {
        accountName?.ifBlank { "Sign In" } ?: "Sign In"
    }
    val initials = displayLabel.split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
        .ifBlank { "V" }

    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .width(268.dp)
            .shadow(24.dp, shape, clip = false)
            .desktopVetroGlass(
                shape = shape,
                tintColor = inWindowPopupGlassTint(),
                border = liquidPopupBorder(),
                blurRadius = 34.dp,
            ),
    ) {
        Surface(
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = shape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = {
                            onDismiss()
                            controller.navigate(DesktopRoute.SETTINGS)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(30.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val avatarUrl = account?.thumbnailUrl
                            if (signedIn && !avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = avatarUrl.artworkAt(160),
                                    contentDescription = displayLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (signedIn && !account?.email.isNullOrBlank()) {
                            Text(
                                text = account!!.email,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                if (signedIn) {
                    Text(
                        text = "Switch account",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val effectiveChannels = if (channels.isNotEmpty()) {
                        channels
                    } else {
                        listOf(
                            com.music.bitchord.data.model.AccountChannel(
                                name = account?.name ?: displayLabel,
                                subtitle = account?.email.orEmpty(),
                                thumbnailUrl = account?.thumbnailUrl,
                                pageId = null,
                                dataSyncId = null,
                                activeOnWeb = true,
                            ),
                        )
                    }
                    effectiveChannels.forEach { ch ->
                        val key = "${ch.pageId}|${ch.dataSyncId}"
                        val isCurr = activeChannelSel == key || (activeChannelSel == null && ch.activeOnWeb)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    controller.switchAccountChannel(ch)
                                    onDismiss()
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (!ch.thumbnailUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ch.thumbnailUrl.artworkAt(100),
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ch.name, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (ch.subtitle.isNotBlank()) {
                                    Text(ch.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (isCurr) {
                                Icon(Icons.Rounded.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    SidebarProfileActionRow(Icons.Rounded.Add, "Add account") {
                        onDismiss()
                        controller.signInDialogOpen.value = true
                    }
                    SidebarProfileActionRow(Icons.Rounded.Close, "Sign out") {
                        onDismiss()
                        controller.signOut()
                    }
                } else {
                    SidebarProfileActionRow(Icons.Rounded.Login, "Sign in with Google") {
                        onDismiss()
                        controller.signInDialogOpen.value = true
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarAppMenuItem(
    icon: ImageVector,
    label: String,
    shortcut: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!shortcut.isNullOrBlank()) {
            Text(
                text = shortcut,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SidebarProfileActionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SidebarSectionHeader(
    icon: ImageVector,
    title: String,
    selected: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onHeaderClick: () -> Unit,
    trailingIcon: ImageVector,
    onTrailingClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val fillAlpha = when {
        selected -> if (dark) 0.14f else 0.10f
        hovered -> if (dark) 0.07f else 0.05f
        else -> 0f
    }
    val pillBase = if (dark) Color.White else Color.Black
    val bg by animateColorAsState(
        targetValue = if (fillAlpha > 0f) pillBase.copy(alpha = fillAlpha) else Color.Transparent,
        animationSpec = tween(150),
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
    )
    val fg = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)
    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onHeaderClick),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else fg,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onTrailingClick, modifier = Modifier.size(26.dp)) {
                Icon(
                    trailingIcon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            IconButton(onClick = onToggle, modifier = Modifier.size(26.dp)) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).rotate(chevronRotation),
                )
            }
        }
    }
}

@Composable
private fun SidebarTypeaheadRow(
    artUrl: String?,
    title: String,
    subtitle: String,
    circle: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AsyncImage(
            model = artUrl.artworkAt(100),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(if (circle) 17.dp else 7.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CollapsedSidebarIconBtn(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val bg = when {
        selected -> (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.14f else 0.10f)
        else -> Color.Transparent
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = if (selected) glassSpecularBorder() else null,
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    indented: Boolean = false,
    artUrl: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val fillAlpha = when {
        selected -> if (dark) 0.14f else 0.10f
        hovered -> if (dark) 0.07f else 0.05f
        else -> 0f
    }
    val pillBase = if (dark) Color.White else Color.Black
    val bg by animateColorAsState(
        targetValue = if (fillAlpha > 0f) pillBase.copy(alpha = fillAlpha) else Color.Transparent,
        animationSpec = tween(150),
    )
    val fg = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)
    val iconTint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(
                start = if (indented) 28.dp else 10.dp,
                end = 10.dp,
                top = if (artUrl != null) 5.dp else 7.dp,
                bottom = if (artUrl != null) 5.dp else 7.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!artUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artUrl.artworkAt(64),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            } else {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun DesktopHomeHeader(
    greetingPeriod: String,
    userName: String?,
    signedIn: Boolean,
    bannerDismissed: Boolean,
    onOpenSignIn: () -> Unit,
    onDismissBanner: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val cleanUser = userName?.trim().orEmpty()
    val darkBanner = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 26.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Home",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                val greetingLine = if (cleanUser.isNotBlank()) "$greetingPeriod, $cleanUser" else greetingPeriod
                Text(
                    text = greetingLine,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailing != null) {
                trailing()
            }
        }

        if (!signedIn && !bannerDismissed) {
            val bannerShape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .desktopVetroGlass(
                        shape = bannerShape,
                        tintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkBanner) 0.08f else 0.055f),
                        border = BorderStroke(0.65.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkBanner) 0.11f else 0.08f)),
                        blurRadius = 24.dp,
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sign in to YouTube Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Sync playlists, likes, listening history, and personalized recommendations.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onOpenSignIn,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Sign In")
                    }
                    IconButton(onClick = onDismissBanner) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss sign-in prompt",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DesktopDetailView(
    state: UiState<DetailPage>,
    loadingMore: Boolean,
    currentSong: Song?,
    isPlaying: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayAll: (List<Song>, Int) -> Unit,
    onShufflePlay: (List<Song>) -> Unit,
    onSongMenu: (Song) -> Unit,
    onToggleSave: (DetailPage) -> Unit,
    onToggleSubscribe: (DetailPage) -> Unit,
    onOpenBrowseItem: (com.music.bitchord.data.model.ShelfItem) -> Unit,
) {
    when (state) {
        UiState.Loading -> Column(Modifier.fillMaxSize()) {
            DetailTopBar(title = "Loading...", onBack = onBack)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> Column(Modifier.fillMaxSize()) {
            DetailTopBar(title = "Unavailable", onBack = onBack)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                MessageState(state.message, actionLabel = "Retry", onAction = onRetry)
            }
        }
        is UiState.Success -> {
            val page = state.data
            val tracks = (page.songs as? UiState.Success)?.data.orEmpty()
            val listState = rememberLazyListState()
            val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
            val fullBleedCover by DesktopSettings.fullBleedDetailArtwork.collectAsState()
            val detailPageGradient by DesktopSettings.detailPageGradient.collectAsState()

            val copyShareLink = {
                val url = when {
                    page.browseId.startsWith("UC") -> "https://music.youtube.com/channel/${page.browseId}"
                    page.browseId.startsWith("VL") -> "https://music.youtube.com/playlist?list=${page.browseId.removePrefix("VL")}"
                    else -> "https://music.youtube.com/browse/${page.browseId}"
                }
                runCatching {
                    java.awt.Toolkit.getDefaultToolkit().systemClipboard
                        .setContents(java.awt.datatransfer.StringSelection(url), null)
                }
            }

            LaunchedEffect(listState, tracks.size, page.continuation, loadingMore) {
                if (page.continuation == null) return@LaunchedEffect
                snapshotFlow {
                    val info = listState.layoutInfo
                    (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
                }.collect { (last, total) ->
                    if (!loadingMore && total > 0 && last >= total - 5) onLoadMore()
                }
            }

            if (page.type == BrowseType.ARTIST) {
                var showAboutDialog by remember { mutableStateOf(false) }
                val artPalette = rememberArtworkPalette(
                    imageUrl = page.thumbnailUrl.artworkAt(CARD_ART_PX),
                    dark = dark,
                    artPx = CARD_ART_PX,
                )
                val heroWash = if (dark) lerp(artPalette.wash, Color(0xFF1A1816), 0.35f) else lerp(artPalette.wash, Color(0xFFF6F7FB), 0.50f)

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 36.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "artist_hero") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .background(heroWash),
                        ) {
                            if (!page.thumbnailUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = page.thumbnailUrl.artworkAt(1080),
                                    contentDescription = page.title,
                                    contentScale = ContentScale.Crop,
                                    alignment = BiasAlignment(0f, -0.35f),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    heroWash,
                                                    artPalette.accent.copy(alpha = 0.45f),
                                                    MaterialTheme.colorScheme.background,
                                                ),
                                            ),
                                        ),
                                )
                            }
                            // Editorial gradient scrim: crystal-clear top portrait blending seamlessly at bottom into page surface
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.16f),
                                            0.42f to Color.Transparent,
                                            0.72f to MaterialTheme.colorScheme.background.copy(alpha = 0.58f),
                                            1.0f to MaterialTheme.colorScheme.background,
                                        ),
                                    ),
                            )

                            // Top floating circular controls: Back on left, Share + Subscribe on right
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DetailCirclePillButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", true, onClick = onBack)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DetailCirclePillButton(AppleShareIcon, "Copy Artist Link", true) { copyShareLink() }
                                    page.subscription?.let { sub ->
                                        DetailCirclePillButton(
                                            icon = if (sub.subscribed) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = if (sub.subscribed) "Subscribed" else "Subscribe",
                                            dark = true,
                                            accentTint = if (sub.subscribed) MaterialTheme.colorScheme.primary else null,
                                            onClick = { onToggleSubscribe(page) },
                                        )
                                    }
                                }
                            }

                            // Bottom-centered Bold Artist Name (or Artist Signature) + [i] [52dp White Play] [★]
                            val sigEnabled by DesktopSettings.signatureApiEnabled.collectAsState()
                            val sigBaseUrl by DesktopSettings.signatureApiUrl.collectAsState()
                            var artistSig by remember(page.title, sigEnabled, sigBaseUrl) {
                                mutableStateOf<me.priyanshu.vetrowave.desktop.state.DesktopArtistSignature?>(null)
                            }
                            LaunchedEffect(page.title, sigEnabled, sigBaseUrl, dark) {
                                artistSig = if (sigEnabled) {
                                    me.priyanshu.vetrowave.desktop.state.DesktopArtistSignatureRepository.signatureFor(
                                        artistName = page.title,
                                        baseUrl = sigBaseUrl,
                                        darkInk = !dark,
                                    )
                                } else {
                                    null
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 18.dp, start = 28.dp, end = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                val loadedBmp = artistSig?.bitmap
                                if (loadedBmp != null) {
                                    androidx.compose.foundation.Image(
                                        bitmap = loadedBmp,
                                        contentDescription = page.title,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .heightIn(min = 42.dp, max = 84.dp)
                                            .widthIn(min = 120.dp, max = 340.dp),
                                    )
                                } else {
                                    Text(
                                        text = page.title,
                                        style = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 40.sp,
                                            fontWeight = FontWeight.Bold,
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = if (dark) 0.55f else 0.18f),
                                                offset = Offset(0f, 2f),
                                                blurRadius = 14f,
                                            ),
                                        ),
                                        color = if (dark) Color.White else MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    DetailCirclePillButton(Icons.Rounded.Info, "About Artist", dark) {
                                        showAboutDialog = true
                                    }
                                    Surface(
                                        color = Color.White,
                                        contentColor = Color(0xFF111114),
                                        shape = CircleShape,
                                        shadowElevation = 8.dp,
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = tracks.isNotEmpty()) { onPlayAll(tracks, 0) },
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painter = sharedPlayerPlayPainter(),
                                                contentDescription = "Play Top Songs",
                                                tint = Color(0xFF111114),
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    val subscribed = page.subscription?.subscribed == true
                                    DetailCirclePillButton(
                                        icon = if (subscribed) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = if (subscribed) "Subscribed" else "Subscribe",
                                        dark = dark,
                                        accentTint = if (subscribed) MaterialTheme.colorScheme.primary else null,
                                        onClick = { onToggleSubscribe(page) },
                                    )
                                }
                            }
                        }
                    }

                    // Latest Release (left ~34%) + Top Songs 2-column grid (right ~66%)
                    val latestRelease = page.sections.firstOrNull()?.items?.firstOrNull()
                    if (latestRelease != null || tracks.isNotEmpty()) {
                        item(key = "artist_spotlight") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(26.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                if (latestRelease != null) {
                                    Column(
                                        modifier = Modifier.width(300.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "Latest Release",
                                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onOpenBrowseItem(latestRelease) }
                                                .padding(vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            AsyncImage(
                                                model = latestRelease.thumbnailUrl.artworkAt(320),
                                                contentDescription = latestRelease.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(126.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(
                                                    text = latestRelease.subtitle.ifBlank { "Latest" },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = latestRelease.title,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }

                                if (tracks.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "Top Songs >",
                                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        val topSix = tracks.take(6)
                                        val leftCol = topSix.filterIndexed { i, _ -> i % 2 == 0 }
                                        val rightCol = topSix.filterIndexed { i, _ -> i % 2 == 1 }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                leftCol.forEach { song ->
                                                    val origIdx = tracks.indexOf(song).coerceAtLeast(0)
                                                    ArtistTopSongCompactCell(
                                                        song = song,
                                                        isCurrent = currentSong?.videoId == song.videoId,
                                                        onClick = { onPlayAll(tracks, origIdx) },
                                                        onMore = { onSongMenu(song) },
                                                    )
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                rightCol.forEach { song ->
                                                    val origIdx = tracks.indexOf(song).coerceAtLeast(0)
                                                    ArtistTopSongCompactCell(
                                                        song = song,
                                                        isCurrent = currentSong?.videoId == song.videoId,
                                                        onClick = { onPlayAll(tracks, origIdx) },
                                                        onMore = { onSongMenu(song) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (page.sections.isNotEmpty()) {
                        itemsIndexed(page.sections, key = { idx, s -> "artist_sec:$idx:${s.title}" }) { _, shelf ->
                            Column(modifier = Modifier.padding(top = 20.dp)) {
                                Text(
                                    text = "${shelf.title} >",
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp),
                                )
                                val isArtistsShelf = shelf.title.contains("artist", ignoreCase = true)
                                Row(
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 28.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    shelf.items.forEach { item ->
                                        val isArtistCircle = isArtistsShelf || item.browseId?.startsWith("UC") == true
                                        Column(
                                            modifier = Modifier
                                                .width(164.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { onOpenBrowseItem(item) }
                                                .padding(4.dp),
                                            horizontalAlignment = if (isArtistCircle) Alignment.CenterHorizontally else Alignment.Start,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            AsyncImage(
                                                model = item.thumbnailUrl.artworkAt(320),
                                                contentDescription = item.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(154.dp)
                                                    .clip(if (isArtistCircle) CircleShape else RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                            )
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (item.subtitle.isNotBlank() && !isArtistCircle) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showAboutDialog) {
                    Dialog(onDismissRequest = { showAboutDialog = false }) {
                        Surface(
                            color = glassContainerColor(0.94f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = glassSpecularBorder(),
                            modifier = Modifier.width(440.dp),
                        ) {
                            Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(page.title, style = MaterialTheme.typography.titleLarge)
                                    IconButton(onClick = { showAboutDialog = false }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                                    }
                                }
                                listOfNotNull(page.monthlyListenerCount, page.subscriberCountText).takeIf { it.isNotEmpty() }?.let { stats ->
                                    Text(stats.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    text = page.description?.takeIf { it.isNotBlank() } ?: page.subtitle.ifBlank { "No artist biography provided." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                )
                            }
                        }
                    }
                }
            } else {
                // Album & Playlist Apple Music layout (numbered minimal track rows, large art, Play pill + Shuffle + Add)
                val artPalette = rememberArtworkPalette(
                    imageUrl = if (detailPageGradient) page.thumbnailUrl.artworkAt(CARD_ART_PX) else null,
                    dark = dark,
                    artPx = CARD_ART_PX,
                )
                val heroBg = if (dark) lerp(artPalette.wash, Color(0xFF141416), 0.55f) else lerp(artPalette.wash, Color(0xFFF6F7FB), 0.65f)

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 36.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "album_playlist_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (detailPageGradient) {
                                        Modifier.background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    heroBg.copy(alpha = if (fullBleedCover) 0.90f else 0.55f),
                                                    MaterialTheme.colorScheme.background,
                                                ),
                                            ),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 24.dp, end = 28.dp, top = 12.dp, bottom = 22.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    DetailCirclePillButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", dark, onClick = onBack)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        DetailCirclePillButton(AppleShareIcon, "Copy Link", dark) { copyShareLink() }
                                        tracks.firstOrNull()?.let { firstTrack ->
                                            DetailCirclePillButton(Icons.Rounded.MoreHoriz, "More Options", dark) { onSongMenu(firstTrack) }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    val artistHint = tracks.firstOrNull()?.artist?.takeIf { it.isNotBlank() }
                                        ?: page.subtitle.split("•", "·")
                                            .map { it.trim() }
                                            .firstOrNull { seg ->
                                                seg.isNotBlank() &&
                                                    !seg.equals("Album", true) &&
                                                    !seg.equals("Single", true) &&
                                                    !seg.equals("EP", true) &&
                                                    !seg.all { it.isDigit() }
                                            }.orEmpty()
                                    val animatedArtEnabled by DesktopSettings.animatedCanvas.collectAsState()
                                    var albumMotionUrl by remember(page.browseId, animatedArtEnabled) { mutableStateOf<String?>(null) }
                                    LaunchedEffect(page.browseId, page.type, animatedArtEnabled) {
                                        if (animatedArtEnabled && page.type == BrowseType.ALBUM && page.title.isNotBlank()) {
                                            albumMotionUrl = me.priyanshu.vetrowave.desktop.state.DesktopCanvasCache.fetchAlbum(
                                                album = page.title,
                                                artist = artistHint,
                                            )
                                        } else {
                                            albumMotionUrl = null
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(210.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    ) {
                                        AsyncImage(
                                            model = page.thumbnailUrl.artworkAt(480),
                                            contentDescription = page.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        val motionUrl = albumMotionUrl
                                        if (!motionUrl.isNullOrBlank()) {
                                            me.priyanshu.vetrowave.desktop.state.DesktopAnimatedCanvasView(
                                                videoUrl = motionUrl,
                                                isPlaying = true,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = page.title,
                                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 25.sp, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (page.subtitle.isNotBlank()) {
                                            Text(
                                                text = page.subtitle,
                                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        val trackCountMeta = if (tracks.isNotEmpty()) "${tracks.size} songs" else null
                                        trackCountMeta?.let {
                                            Text(
                                                text = "${page.type.name.lowercase().replaceFirstChar { c -> c.uppercase() }} · $it",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (!page.description.isNullOrBlank()) {
                                            Text(
                                                text = page.description!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(top = 4.dp),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            DetailCirclePillButton(Icons.Rounded.Shuffle, "Shuffle Play", dark) {
                                                if (tracks.isNotEmpty()) onShufflePlay(tracks)
                                            }
                                            Surface(
                                                color = if (dark || detailPageGradient) Color.White else MaterialTheme.colorScheme.onBackground,
                                                contentColor = if (dark || detailPageGradient) Color(0xFF111114) else MaterialTheme.colorScheme.background,
                                                shape = CircleShape,
                                                shadowElevation = if (!dark && !detailPageGradient) 0.dp else 2.dp,
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .clip(CircleShape)
                                                    .clickable(enabled = tracks.isNotEmpty()) { onPlayAll(tracks, 0) },
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 24.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Text("Play", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                                                }
                                            }
                                            page.library?.let { lib ->
                                                DetailCirclePillButton(
                                                    icon = if (lib.saved) Icons.Rounded.Check else Icons.Rounded.Add,
                                                    contentDescription = if (lib.saved) "Saved" else "Save",
                                                    dark = dark,
                                                    accentTint = if (lib.saved) MaterialTheme.colorScheme.primary else null,
                                                    onClick = { onToggleSave(page) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (page.type == BrowseType.PLAYLIST && tracks.isNotEmpty()) {
                        item(key = "playlist_table_header") {
                            PlaylistTableHeaderRow()
                        }
                    }

                    itemsIndexed(tracks, key = { idx, s -> "${s.videoId}:${s.setVideoId ?: idx}" }) { idx, song ->
                        val active = currentSong?.videoId == song.videoId
                        if (page.type == BrowseType.PLAYLIST) {
                            AppleSongTableRow(
                                song = song,
                                active = active,
                                isPlaying = isPlaying && active,
                                onClick = { onPlayAll(tracks, idx) },
                                onArtistClick = if (!song.artistId.isNullOrBlank()) {
                                    {
                                        onOpenBrowseItem(
                                            com.music.bitchord.data.model.ShelfItem(
                                                title = song.artist,
                                                subtitle = "",
                                                thumbnailUrl = null,
                                                videoId = null,
                                                browseId = song.artistId,
                                            ),
                                        )
                                    }
                                } else null,
                                onMore = { onSongMenu(song) },
                                showDivider = idx < tracks.lastIndex,
                            )
                        } else {
                            val rowInteraction = remember { MutableInteractionSource() }
                            val hovered by rowInteraction.collectIsHoveredAsState()
                            val darkAlbum = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                                                else -> Color.Transparent
                                            },
                                        )
                                        .clickable(interactionSource = rowInteraction, indication = null) { onPlayAll(tracks, idx) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Box(modifier = Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                                        if (active) {
                                            Icon(
                                                Icons.Rounded.GraphicEq,
                                                contentDescription = "Playing",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (song.artist.isNotBlank()) {
                                            Text(
                                                text = song.artist,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (!song.durationText.isNullOrBlank()) {
                                        Text(
                                            text = song.durationText.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSongMenu(song) },
                                        modifier = Modifier.size(28.dp).menuAnchor(),
                                    ) {
                                        Icon(
                                            Icons.Rounded.MoreHoriz,
                                            contentDescription = "Track Menu",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkAlbum) 0.10f else 0.12f),
                                    modifier = Modifier.padding(start = 52.dp, end = 12.dp),
                                )
                            }
                        }
                    }

                    if (loadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailCirclePillButton(
    icon: ImageVector,
    contentDescription: String,
    dark: Boolean,
    accentTint: Color? = null,
    onClick: () -> Unit,
) {
    Surface(
        color = if (dark) Color.Black.copy(alpha = 0.36f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        contentColor = accentTint ?: if (dark) Color.White else MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        border = BorderStroke(0.75.dp, if (dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f)),
        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PlaylistTableHeaderRow() {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Song",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.weight(1.75f),
            )
            Text(
                text = "Artist",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.weight(1.0f),
            )
            Text(
                text = "Album",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.weight(1.0f),
            )
            Text(
                text = "Time",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                textAlign = TextAlign.End,
                modifier = Modifier.width(56.dp),
            )
            Spacer(Modifier.width(30.dp))
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.12f),
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
private fun AppleSongTableRow(
    song: Song,
    active: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onArtistClick: (() -> Unit)?,
    onMore: () -> Unit,
    showDivider: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.055f)
                        else -> Color.Transparent
                    },
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.weight(1.75f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!song.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = song.thumbnailUrl.artworkAt(120),
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (hovered || isPlaying) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.48f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = if (isPlaying) sharedPlayerPausePainter() else sharedPlayerPlayPainter(),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = song.artist.ifBlank { "Unknown Artist" },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1.0f)
                    .then(if (onArtistClick != null) Modifier.clickable(onClick = onArtistClick) else Modifier),
            )
            Text(
                text = song.albumName?.takeIf { it.isNotBlank() } ?: "Single",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.0f),
            )
            Text(
                text = song.durationText.orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                textAlign = TextAlign.End,
                modifier = Modifier.width(56.dp),
            )
            IconButton(
                onClick = onMore,
                modifier = Modifier.size(30.dp).menuAnchor(),
            ) {
                Icon(
                    Icons.Rounded.MoreHoriz,
                    contentDescription = "More",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.12f),
                modifier = Modifier.padding(start = 60.dp, end = 12.dp),
            )
        }
    }
}

@Composable
private fun ArtistTopSongCompactCell(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                        else -> Color.Transparent
                    },
                )
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = song.thumbnailUrl.artworkAt(140),
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (hovered || isCurrent) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = sharedPlayerPlayPainter(),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.albumName?.takeIf { it.isNotBlank() } ?: song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onMore, modifier = Modifier.size(26.dp).menuAnchor()) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = "More", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.12f),
            modifier = Modifier.padding(start = 60.dp, end = 6.dp),
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun DesktopTopPlayerBar(
    controller: DesktopAppController,
    overlayCovering: Boolean = false,
    onOpenBasicWindowedPreview: () -> Unit = { controller.openBasicPreviewDirect() },
    onOpenFullScreenPlayer: () -> Unit = { controller.openBasicPreviewDirect() },
) {
    DesktopPlayerControllerBar(
        controller = controller,
        overlayCovering = overlayCovering,
        floatingPill = false,
        onOpenBasicWindowedPreview = onOpenBasicWindowedPreview,
        onOpenFullScreenPlayer = onOpenFullScreenPlayer,
    )
}

@Composable
fun DesktopFloatingBottomPill(
    controller: DesktopAppController,
    overlayCovering: Boolean = false,
    onOpenBasicWindowedPreview: () -> Unit = { controller.openBasicPreviewDirect() },
    onOpenFullScreenPlayer: () -> Unit = { controller.openBasicPreviewDirect() },
    modifier: Modifier = Modifier,
) {
    DesktopPlayerControllerBar(
        controller = controller,
        overlayCovering = overlayCovering,
        floatingPill = true,
        onOpenBasicWindowedPreview = onOpenBasicWindowedPreview,
        onOpenFullScreenPlayer = onOpenFullScreenPlayer,
        modifier = modifier,
    )
}

/**
 * Third music controller bar option: full-width bottom docked bar featuring left cover + title/artists,
 * center Shuffle/Prev/Solid Circle Play-Pause/Next/Repeat + scrubber with timestamps, and right Lyrics/Queue/Volume/Fullscreen/Devices.
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun DesktopBottomDockedBar(
    controller: DesktopAppController,
    overlayCovering: Boolean = false,
    onOpenBasicWindowedPreview: () -> Unit = { controller.openBasicPreviewDirect() },
    onOpenFullScreenPlayer: () -> Unit = { controller.openBasicPreviewDirect() },
    modifier: Modifier = Modifier,
) {
    val activeSong by controller.currentSong.collectAsState()
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val isLoading by controller.audioEngine.isLoading.collectAsState()
    val durationMs by controller.audioEngine.durationMs.collectAsState()
    val shuffle by controller.shuffleEnabled.collectAsState()
    val repeat by controller.repeatMode.collectAsState()
    val volume by controller.playerHost.volume.level.collectAsState()
    val rightDrawer by controller.mainRightDrawer.collectAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val posState = controller.audioEngine.playbackPosition

    var posMs by remember(activeSong?.videoId) { mutableLongStateOf(posState.positionMs) }
    var scrubbingFraction by remember(activeSong?.videoId) { mutableStateOf<Float?>(null) }
    LaunchedEffect(activeSong?.videoId, isPlaying, overlayCovering) {
        if (overlayCovering) return@LaunchedEffect
        while (true) {
            if (scrubbingFraction == null) posMs = posState.positionMs
            delay(250L)
        }
    }

    val displayedPosMs = scrubbingFraction?.let { (it * durationMs).toLong() } ?: posMs
    val currentFraction = scrubbingFraction
        ?: if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .desktopVetroGlass(tintColor = glassContainerColor()),
    ) {
        HorizontalDivider(
            thickness = 0.75.dp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.12f),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val song = activeSong
                if (song == null) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        VetroWaveSymbolV(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = "VetroWave",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    AsyncImage(
                        model = song.thumbnailUrl.artworkAt(160),
                        contentDescription = song.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .combinedClickable(
                                onClick = onOpenBasicWindowedPreview,
                                onDoubleClick = onOpenFullScreenPlayer,
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenBasicWindowedPreview,
                                onDoubleClick = onOpenFullScreenPlayer,
                            ),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                val aid = song.albumId
                                if (!aid.isNullOrBlank()) controller.openAlbum(aid)
                                else onOpenBasicWindowedPreview()
                            },
                        )
                        if (song.artist.isNotBlank()) {
                            Text(
                                text = song.artist,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable {
                                    controller.openArtist(song.artistId, song.artist)
                                },
                            )
                        }
                    }
                }
            }

            val controlsAlpha = if (activeSong != null) 1f else 0.45f
            val fgMuted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            Column(
                modifier = Modifier
                    .weight(1.35f)
                    .widthIn(min = 320.dp, max = 560.dp)
                    .alpha(controlsAlpha),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VetroShuffleButton(
                        active = shuffle,
                        activeTint = MaterialTheme.colorScheme.primary,
                        inactiveTint = fgMuted,
                        onClick = { controller.toggleShuffle() },
                    )
                    VetroSkipButton(
                        isNext = false,
                        enabled = activeSong != null,
                        tint = fgMuted,
                        onClick = { controller.previousTrack() },
                    )
                    VetroPlayPauseButton(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        enabled = activeSong != null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        onClick = { controller.togglePlayPause() },
                    )
                    VetroSkipButton(
                        isNext = true,
                        enabled = activeSong != null,
                        tint = fgMuted,
                        onClick = { controller.nextTrack() },
                    )
                    VetroRepeatButton(
                        repeatMode = repeat,
                        activeTint = MaterialTheme.colorScheme.primary,
                        inactiveTint = fgMuted,
                        onClick = { controller.cycleRepeat() },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = formatTimeMs(displayedPosMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var seekWidthPx by remember { mutableIntStateOf(1) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                            .onSizeChanged { seekWidthPx = it.width.coerceAtLeast(1) }
                            .onPointerEvent(PointerEventType.Press) { event ->
                                val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                scrubbingFraction = (x / seekWidthPx.toFloat()).coerceIn(0f, 1f)
                            }
                            .onPointerEvent(PointerEventType.Move) { event ->
                                if (scrubbingFraction != null) {
                                    val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                    scrubbingFraction = (x / seekWidthPx.toFloat()).coerceIn(0f, 1f)
                                }
                            }
                            .onPointerEvent(PointerEventType.Release) {
                                val target = scrubbingFraction
                                scrubbingFraction = null
                                if (target != null && durationMs > 0L) controller.seekTo((target * durationMs).toLong())
                            },
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.22f else 0.16f)),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(currentFraction)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.90f else 0.85f)),
                        )
                    }
                    Text(
                        text = formatTimeMs(durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                val lyricsActive = rightDrawer == MainRightDrawer.LYRICS && activeSong != null
                VetroLyricsButton(
                    active = lyricsActive,
                    enabled = activeSong != null,
                    inactiveTint = fgMuted,
                    onClick = { controller.toggleMainRightDrawer(MainRightDrawer.LYRICS) },
                )

                val queueActive = rightDrawer == MainRightDrawer.QUEUE && activeSong != null
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .springInteractive()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (activeSong != null) controller.toggleMainRightDrawer(MainRightDrawer.QUEUE)
                            else controller.toggleAutoplay()
                        },
                ) {
                    VetroQueueIcon(
                        tint = if (queueActive) Color.White else fgMuted,
                    )
                }

                var mutedSaved by remember { mutableStateOf(0.5f) }
                IconButton(
                    onClick = {
                        if (volume > 0.01f) {
                            mutedSaved = volume
                            controller.playerHost.volume.set(0f)
                        } else {
                            controller.playerHost.volume.set(mutedSaved.coerceAtLeast(0.4f))
                        }
                    },
                    modifier = Modifier.size(30.dp),
                ) {
                    Icon(
                        when {
                            volume <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                            volume < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Volume",
                        tint = fgMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                var volBarWidthPx by remember { mutableIntStateOf(1) }
                var volDrag by remember { mutableStateOf(false) }
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .width(76.dp)
                        .height(22.dp)
                        .padding(end = 6.dp)
                        .onSizeChanged { volBarWidthPx = it.width.coerceAtLeast(1) }
                        .onPointerEvent(PointerEventType.Press) { event ->
                            volDrag = true
                            val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                            controller.playerHost.volume.set((x / volBarWidthPx.toFloat()).coerceIn(0f, 1f))
                        }
                        .onPointerEvent(PointerEventType.Move) { event ->
                            if (volDrag) {
                                val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                controller.playerHost.volume.set((x / volBarWidthPx.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                        .onPointerEvent(PointerEventType.Release) { volDrag = false }
                        .onPointerEvent(PointerEventType.Exit) { volDrag = false },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.22f else 0.16f)),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(volume.coerceIn(0f, 1f))
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.88f else 0.82f)),
                    )
                }

                IconButton(
                    onClick = onOpenFullScreenPlayer,
                    enabled = activeSong != null,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Rounded.OpenInFull,
                        contentDescription = "Full-Screen Player",
                        tint = fgMuted,
                        modifier = Modifier.size(17.dp),
                    )
                }

                val connectPhones by DesktopLanConnect.phones.collectAsState()
                val playingOnPhoneId by DesktopLanConnect.playingOnPhoneId.collectAsState()
                val showDevicesPopover by controller.devicesMenuOpen.collectAsState()
                val phoneConnectedAny = connectPhones.any { it.connected } || playingOnPhoneId != null
                IconButton(
                    onClick = {
                        val next = !showDevicesPopover
                        controller.dismissChromeMenus()
                        controller.devicesMenuOpen.value = next
                    },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        Icons.Rounded.Smartphone,
                        contentDescription = "Phone & PC Connect",
                        tint = if (showDevicesPopover || playingOnPhoneId != null || phoneConnectedAny) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            fgMuted
                        },
                        modifier = Modifier.size(18.dp),
                    )
                }

                val vioState by controller.vioController.state.collectAsState()
                val vioReduceMotion by DesktopSettings.reduceAnimation.collectAsState()
                if (vioState.betaEnabled) {
                    Spacer(Modifier.width(4.dp))
                    DesktopVioToolbarButton(
                        state = vioState,
                        reduceMotion = vioReduceMotion,
                        onClick = { controller.vioController.onTapTrigger() },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DesktopPlayerControllerBar(
    controller: DesktopAppController,
    overlayCovering: Boolean = false,
    floatingPill: Boolean = false,
    onOpenBasicWindowedPreview: () -> Unit = { controller.openBasicPreviewDirect() },
    onOpenFullScreenPlayer: () -> Unit = { controller.openBasicPreviewDirect() },
    modifier: Modifier = Modifier,
) {
    val activeSong by controller.currentSong.collectAsState()
    val logo by DesktopSettings.desktopLogo.collectAsState()
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val isLoading by controller.audioEngine.isLoading.collectAsState()
    val durationMs by controller.audioEngine.durationMs.collectAsState()
    val shuffle by controller.shuffleEnabled.collectAsState()
    val repeat by controller.repeatMode.collectAsState()
    val autoplay by controller.autoplayEnabled.collectAsState()
    val preferMusicOnly by controller.preferMusicOnly.collectAsState()
    val volume by controller.playerHost.volume.level.collectAsState()
    val likeMap by controller.likeStatusMap.collectAsState()
    val isLiked = activeSong?.let { likeMap[it.videoId] == LikeStatus.LIKE } == true
    val rightDrawer by controller.mainRightDrawer.collectAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }

    val posState = controller.audioEngine.playbackPosition
    var posMs by remember(activeSong?.videoId) { mutableLongStateOf(posState.positionMs) }
    var scrubbingFraction by remember(activeSong?.videoId) { mutableStateOf<Float?>(null) }
    LaunchedEffect(activeSong?.videoId, isPlaying, overlayCovering) {
        if (overlayCovering) return@LaunchedEffect
        while (true) {
            if (scrubbingFraction == null) {
                posMs = posState.positionMs
            }
            delay(250L)
        }
    }

    val displayedPosMs = scrubbingFraction?.let { (it * durationMs).toLong() } ?: posMs
    val currentFraction = scrubbingFraction
        ?: if (durationMs > 0L) (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val containerModifier = if (floatingPill) {
        val pillShape = RoundedCornerShape(32.dp)
        modifier
            .widthIn(min = 560.dp, max = 760.dp)
            .fillMaxWidth(0.88f)
            .shadow(16.dp, pillShape, clip = false)
            .desktopVetroGlass(
                shape = pillShape,
                tintColor = glassContainerColor(),
                border = desktopGlassPanelRim(),
                blurRadius = 16.dp,
            )
    } else {
        modifier
            .fillMaxWidth()
            .desktopVetroGlass(
                tintColor = glassContainerColor(),
                blurRadius = 16.dp,
            )
    }

    Column(modifier = containerModifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (floatingPill) 58.dp else 54.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Left: VetroWave animated Transport controls (Shuffle, Prev, Play/Pause, Next, Repeat)
            val controlsAlpha = if (activeSong != null) 1f else 0.45f
            val fgMuted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
            Row(
                modifier = Modifier.alpha(controlsAlpha),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                VetroShuffleButton(
                    active = shuffle,
                    activeTint = MaterialTheme.colorScheme.primary,
                    inactiveTint = fgMuted,
                    onClick = { controller.toggleShuffle() },
                )
                VetroSkipButton(
                    isNext = false,
                    enabled = activeSong != null,
                    tint = fgMuted,
                    onClick = { controller.previousTrack() },
                )
                VetroPlayPauseButton(
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    enabled = activeSong != null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { controller.togglePlayPause() },
                )
                VetroSkipButton(
                    isNext = true,
                    enabled = activeSong != null,
                    tint = fgMuted,
                    onClick = { controller.nextTrack() },
                )
                VetroRepeatButton(
                    repeatMode = repeat,
                    activeTint = MaterialTheme.colorScheme.primary,
                    inactiveTint = fgMuted,
                    onClick = { controller.cycleRepeat() },
                )
            }

            // Center: Full-width seamless track strip extending to use all available pill/bar width
            var lcdWidthPx by remember { mutableIntStateOf(1) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 240.dp)
                    .height(if (floatingPill) 44.dp else 42.dp)
                    .clip(RoundedCornerShape(10.dp)),
            ) {
                val song = activeSong
                if (song == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        VetroWaveSymbolV(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Single-tap artwork opens Now Playing Window; double-tap opens True Full-Screen
                        AsyncImage(
                            model = song.thumbnailUrl.artworkAt(160),
                            contentDescription = "Now Playing (tap) / Full-Screen (double-tap)",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(34.dp)
                                .springInteractive()
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .combinedClickable(
                                    onClick = onOpenBasicWindowedPreview,
                                    onDoubleClick = onOpenFullScreenPlayer,
                                ),
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 10.dp, end = 4.dp, bottom = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                // Song title opens Album (fallback Now Playing); Artist opens Artist page; empty area opens Now Playing
                                val infoInteraction = remember { MutableInteractionSource() }
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .combinedClickable(
                                            interactionSource = infoInteraction,
                                            indication = null,
                                            onClick = onOpenBasicWindowedPreview,
                                            onDoubleClick = onOpenFullScreenPlayer,
                                        ),
                                ) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable {
                                            val aid = song.albumId
                                            if (!aid.isNullOrBlank()) controller.openAlbum(aid)
                                            else onOpenBasicWindowedPreview()
                                        },
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (song.artist.isNotBlank()) {
                                            Text(
                                                text = song.artist,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f, fill = false)
                                                    .clickable { controller.openArtist(song.artistId, song.artist) },
                                            )
                                        }
                                        val timeSuffix = "${if (song.artist.isNotBlank()) " · " else ""}${formatTimeMs(displayedPosMs)} / ${formatTimeMs(durationMs)}"
                                        Text(
                                            text = timeSuffix,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }

                                // Preserved original VetroWave Heart + 3-dot more menu
                                VetroHeartButton(
                                    liked = isLiked,
                                    enabled = true,
                                    activeTint = MaterialTheme.colorScheme.primary,
                                    inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = { controller.toggleLike(song) },
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .springInteractive()
                                        .clip(CircleShape)
                                        .menuAnchor()
                                        .clickable { controller.openSongMenu(song) },
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreHoriz,
                                        contentDescription = "Track options",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                            }

                            // Slim interactive progress track along bottom edge right of artwork
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(start = 10.dp)
                                    .height(6.dp)
                                    .onSizeChanged { lcdWidthPx = it.width.coerceAtLeast(1) }
                                    .onPointerEvent(PointerEventType.Press) { event ->
                                        val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                        scrubbingFraction = (x / lcdWidthPx.toFloat()).coerceIn(0f, 1f)
                                    }
                                    .onPointerEvent(PointerEventType.Move) { event ->
                                        if (scrubbingFraction != null) {
                                            val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                            scrubbingFraction = (x / lcdWidthPx.toFloat()).coerceIn(0f, 1f)
                                        }
                                    }
                                    .onPointerEvent(PointerEventType.Release) {
                                        val target = scrubbingFraction
                                        scrubbingFraction = null
                                        if (target != null && durationMs > 0L) {
                                            controller.seekTo((target * durationMs).toLong())
                                        }
                                    },
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(currentFraction)
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)),
                                )
                            }
                        }
                    }
                }
            }

            // Right: Decluttered VetroWave utility controls (Lyrics, Queue, PiP, Volume, Vio)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val fgMutedRight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                var volumeExpanded by remember { mutableStateOf(false) }
                var volumeDragging by remember { mutableStateOf(false) }
                val volumeInteraction = remember { MutableInteractionSource() }
                val volumeHovered by volumeInteraction.collectIsHoveredAsState()

                LaunchedEffect(volumeExpanded, volumeHovered, volumeDragging, volume) {
                    if (volumeExpanded && !volumeHovered && !volumeDragging) {
                        delay(2000L)
                        volumeExpanded = false
                    }
                }

                val lyricsDrawerActive = rightDrawer == MainRightDrawer.LYRICS && activeSong != null
                VetroLyricsButton(
                    active = lyricsDrawerActive,
                    enabled = activeSong != null,
                    inactiveTint = fgMutedRight,
                    onClick = { controller.toggleMainRightDrawer(MainRightDrawer.LYRICS) },
                )
                val queueDrawerActive = rightDrawer == MainRightDrawer.QUEUE && activeSong != null
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .springInteractive()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (activeSong != null) {
                                controller.toggleMainRightDrawer(MainRightDrawer.QUEUE)
                            } else {
                                controller.toggleAutoplay()
                            }
                        },
                ) {
                    VetroQueueIcon(
                        tint = if (queueDrawerActive) Color.White else fgMutedRight,
                    )
                }
                val miniOpen by controller.miniPlayerOpen.collectAsState()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .springInteractive(enabled = activeSong != null)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (miniOpen) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(enabled = activeSong != null) { controller.toggleMiniPlayer() },
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Picture in Picture",
                        tint = if (miniOpen) MaterialTheme.colorScheme.primary else fgMutedRight,
                        modifier = Modifier.size(17.dp),
                    )
                }

                // Exact slim capsule volume bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .springInteractive()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(interactionSource = volumeInteraction, indication = null) {
                                volumeExpanded = !volumeExpanded
                            },
                    ) {
                        VetroVolumeIcon(
                            level = volume,
                            tint = if (volumeExpanded) MaterialTheme.colorScheme.primary else fgMutedRight,
                        )
                    }
                    AnimatedVisibility(
                        visible = volumeExpanded,
                        enter = expandHorizontally(tween(220, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                        exit = shrinkHorizontally(tween(180, easing = FastOutSlowInEasing)) + fadeOut(tween(140)),
                    ) {
                        var volWidthPx by remember { mutableIntStateOf(1) }
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .width(84.dp)
                                .height(24.dp)
                                .onSizeChanged { volWidthPx = it.width.coerceAtLeast(1) }
                                .onPointerEvent(PointerEventType.Press) { event ->
                                    volumeDragging = true
                                    val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                    controller.playerHost.volume.set((x / volWidthPx.toFloat()).coerceIn(0f, 1f))
                                }
                                .onPointerEvent(PointerEventType.Move) { event ->
                                    if (volumeDragging) {
                                        val x = event.changes.firstOrNull()?.position?.x ?: return@onPointerEvent
                                        controller.playerHost.volume.set((x / volWidthPx.toFloat()).coerceIn(0f, 1f))
                                    }
                                }
                                .onPointerEvent(PointerEventType.Release) {
                                    volumeDragging = false
                                }
                                .onPointerEvent(PointerEventType.Exit) {
                                    volumeDragging = false
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.22f else 0.18f)),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(volume.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.88f else 0.80f)),
                            )
                        }
                    }
                }

                val connectPhones by DesktopLanConnect.phones.collectAsState()
                val playingOnPhoneId by DesktopLanConnect.playingOnPhoneId.collectAsState()
                val showDevicesPopover by controller.devicesMenuOpen.collectAsState()
                val partyState by me.priyanshu.vetrowave.desktop.state.DesktopListenTogether.state.collectAsState()
                val phoneConnectedAny = connectPhones.any { it.connected } || playingOnPhoneId != null || partyState.inParty
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .springInteractive()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            val next = !showDevicesPopover
                            controller.dismissChromeMenus()
                            controller.devicesMenuOpen.value = next
                        },
                ) {
                    Icon(
                        Icons.Rounded.Smartphone,
                        contentDescription = "Connected Devices & Party",
                        tint = if (showDevicesPopover || phoneConnectedAny) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            fgMutedRight
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    if (phoneConnectedAny && !showDevicesPopover) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }

                val vioState by controller.vioController.state.collectAsState()
                val vioReduceMotion by DesktopSettings.reduceAnimation.collectAsState()
                if (vioState.betaEnabled) {
                    DesktopVioToolbarButton(
                        state = vioState,
                        reduceMotion = vioReduceMotion,
                        onClick = { controller.vioController.onTapTrigger() },
                    )
                }
            }
        }
        if (!floatingPill) {
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        }
    }
}

/**
 * Apple Music-style right side panel inside the main desktop window for Live Synced Lyrics & Playing Next / History queue.
 */
@Composable
fun DesktopMainSideDrawer(
    controller: DesktopAppController,
    drawer: MainRightDrawer,
    onOpenFullScreenLyrics: () -> Unit,
) {
    val song by controller.currentSong.collectAsState()
    val activeSong = song ?: return
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val lyricsLines by controller.lyricsLines.collectAsState()
    val lyricsSource by controller.lyricsSource.collectAsState()
    val lyricsUnavailable by controller.lyricsUnavailable.collectAsState()
    val queue by controller.queue.collectAsState()
    val queueIdx by controller.queueIndex.collectAsState()
    val playHistory by controller.playHistory.collectAsState()
    val autoplay by controller.autoplayEnabled.collectAsState()

    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val isLyricsMode = drawer == MainRightDrawer.LYRICS

    Row(modifier = Modifier.width(360.dp).fillMaxHeight()) {
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.09f)),
        )

        val panelTint = Color(0xFF262628).copy(alpha = if (dark) 0.58f else 0.72f)
        val panelContentColor = if (isLyricsMode) Color.White else MaterialTheme.colorScheme.onSurface

        CompositionLocalProvider(LocalContentColor provides panelContentColor) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .desktopVetroGlass(
                        tintColor = panelTint,
                        blurRadius = 18.dp,
                    ),
            ) {
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                if (isLyricsMode) {
                    var providerMenuOpen by remember { mutableStateOf(false) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, top = 34.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Lyrics",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                            Box {
                                Surface(
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .springInteractive()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { providerMenuOpen = !providerMenuOpen },
                                ) {
                                    Text(
                                        text = lyricsSource?.label ?: "Source",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenFullScreenLyrics,
                                modifier = Modifier.size(30.dp).springInteractive(),
                            ) {
                                Icon(
                                    Icons.Rounded.OpenInFull,
                                    contentDescription = "Open Full-Screen Lyrics",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            IconButton(
                                onClick = { controller.mainRightDrawer.value = MainRightDrawer.NONE },
                                modifier = Modifier.size(30.dp).springInteractive(),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close Side Lyrics",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                    ) {
                        val lines = lyricsLines
                        when {
                            lines == null && !lyricsUnavailable -> {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.align(Alignment.Center).size(24.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                            lines.isNullOrEmpty() -> {
                                Text(
                                    text = "Lyrics unavailable for this track.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            else -> {
                                val firstTimedMs = remember(lines) { lines.firstOrNull { it.timeMs > 0L }?.timeMs ?: 0L }
                                val introWaiting = firstTimedMs > 1_200L && controller.audioEngine.playbackPosition.positionMs < firstTimedMs
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (introWaiting) {
                                        Row(
                                            modifier = Modifier.padding(start = 18.dp, top = 8.dp, bottom = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            repeat(3) { dotIdx ->
                                                val pulse = rememberInfiniteTransition(label = "introDots")
                                                val a by pulse.animateFloat(
                                                    initialValue = 0.35f,
                                                    targetValue = 0.95f,
                                                    animationSpec = infiniteRepeatable(
                                                        animation = tween(720, delayMillis = dotIdx * 160),
                                                        repeatMode = RepeatMode.Reverse,
                                                    ),
                                                    label = "dot$dotIdx",
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = a)),
                                                )
                                            }
                                        }
                                    }
                                    SyncedLyricsPanel(
                                        lines = lines,
                                        trackKey = activeSong.videoId,
                                        position = controller.audioEngine.playbackPosition,
                                        looking = false,
                                        isPlaying = isPlaying,
                                        onSeekToLine = controller::seekTo,
                                        centerFocus = true,
                                        alignedTopOffset = 14.dp,
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        if (providerMenuOpen) {
                            val menuShape = RoundedCornerShape(16.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { providerMenuOpen = false },
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 46.dp, top = 2.dp)
                                    .width(172.dp)
                                    .shadow(18.dp, menuShape, clip = false)
                                    .desktopVetroGlass(
                                        shape = menuShape,
                                        tintColor = inWindowPopupGlassTint(),
                                        border = liquidPopupBorder(),
                                        blurRadius = 24.dp,
                                    ),
                            ) {
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    LyricsSource.offered.forEach { src ->
                                        val selectedSrc = src == lyricsSource
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    providerMenuOpen = false
                                                    controller.selectLyricsProvider(src)
                                                }
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                src.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                            )
                                            if (selectedSrc) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val sourceLabel = lyricsSource?.label
                    if (!sourceLabel.isNullOrBlank()) {
                        Text(
                            text = "Source: $sourceLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.54f),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                } else {
                    var queueTab by remember { mutableIntStateOf(0) } // 0 = Playing Next, 1 = History

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp, top = 34.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                listOf("Playing Next", "History").forEachIndexed { idx, label ->
                                    val active = queueTab == idx
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            )
                                            .clickable { queueTab = idx }
                                            .padding(vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = { controller.mainRightDrawer.value = MainRightDrawer.NONE },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close Queue Drawer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (queueTab == 0) "Playing Next" else "History",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    if (queueTab == 0) controller.clearUpcomingQueue() else controller.clearPlayHistory()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (queueTab == 0) {
                                IconButton(onClick = { controller.toggleAutoplay() }, modifier = Modifier.size(28.dp)) {
                                    Icon(
                                        Icons.Rounded.AllInclusive,
                                        contentDescription = "Autoplay",
                                        tint = if (autoplay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    val itemsToShow: List<Pair<Int, Song>> = if (queueTab == 0) {
                        queue.mapIndexedNotNull { idx, s -> if (idx > queueIdx) idx to s else null }
                    } else {
                        playHistory.mapIndexed { idx, s -> idx to s }
                    }

                    if (itemsToShow.isEmpty()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (queueTab == 0) "End of upcoming queue." else "No playback history yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            itemsIndexed(itemsToShow, key = { i, pair -> "${queueTab}_${pair.second.videoId}_$i" }) { _, (origIdx, itemSong) ->
                                val interaction = remember { MutableInteractionSource() }
                                val hovered by interaction.collectIsHoveredAsState()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent)
                                        .clickable(interactionSource = interaction, indication = null) {
                                            if (queueTab == 0) controller.jumpToQueueIndex(origIdx)
                                            else controller.playSong(itemSong)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AsyncImage(
                                        model = itemSong.thumbnailUrl.artworkAt(100),
                                        contentDescription = itemSong.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = itemSong.title,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = itemSong.artist,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (!itemSong.durationText.isNullOrBlank()) {
                                        Text(
                                            text = itemSong.durationText.orEmpty(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopAppleSearchContent(
    controller: DesktopAppController,
) {
    val query by controller.searchQuery.collectAsState()
    val scope by controller.searchScope.collectAsState()
    val filter by controller.searchFilter.collectAsState()
    val resultsState by controller.searchResultsState.collectAsState()
    val loadingMore by controller.searchLoadingMore.collectAsState()
    val history by controller.searchHistory.collectAsState()
    val libraryState by controller.libraryState.collectAsState()
    val playlists by controller.userPlaylists.collectAsState()
    val currentSong by controller.currentSong.collectAsState()
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val likeMap by controller.likeStatusMap.collectAsState()
    val listState = rememberLazyListState()
    val scrollReset by controller.searchScrollResetTrigger.collectAsState()

    LaunchedEffect(scrollReset) {
        if (scrollReset > 0) listState.scrollToItem(0)
    }

    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val pageSearchFocus = remember { FocusRequester() }
    val focusTrigger by controller.searchFocusTrigger.collectAsState()
    val searchSuggestions by controller.searchSuggestions.collectAsState()
    val searchTypeahead by controller.searchTypeahead.collectAsState()
    var searchFocused by remember { mutableStateOf(false) }
    var dismissDropdown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit, focusTrigger) {
        runCatching { pageSearchFocus.requestFocus() }
    }
    LaunchedEffect(searchFocused, dismissDropdown, query, searchSuggestions, searchTypeahead, history) {
        val hasContent = (query.isNotBlank() && (searchSuggestions.isNotEmpty() || searchTypeahead.isNotEmpty())) ||
            (query.isBlank() && history.isNotEmpty())
        if (!hasContent || dismissDropdown) {
            controller.searchDropdownOpen.value = false
        } else if (searchFocused) {
            controller.searchDropdownOpen.value = true
        } else {
            delay(220L)
            if (!searchFocused) {
                controller.searchDropdownOpen.value = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Centered search bar right inside the Search page
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.8.dp, if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)),
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .height(44.dp)
                    .onGloballyPositioned { coords ->
                        controller.searchDropdownAnchor.value = coords.boundsInWindow()
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp),
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search songs, artists, albums, playlists...",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = {
                                dismissDropdown = false
                                controller.onSearchQueryChange(it)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    dismissDropdown = true
                                    controller.searchDropdownOpen.value = false
                                    controller.submitSearch()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(pageSearchFocus)
                                .onFocusChanged { state ->
                                    searchFocused = state.isFocused
                                    if (state.isFocused) dismissDropdown = false
                                },
                        )
                    }
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .clickable {
                                    dismissDropdown = false
                                    controller.onSearchQueryChange("")
                                },
                        )
                    }
                }
            }
        }

        // Apple Music Search Header: Showing results for "..." on left | YouTube Music / Your Library segmented switch on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (query.isNotBlank() && resultsState != null) {
                Text(
                    text = "Showing results for \"$query\"",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            Surface(
                color = glassContainerColor(0.35f),
                shape = RoundedCornerShape(10.dp),
                border = glassSpecularBorder(),
            ) {
                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    DesktopSearchScope.entries.forEach { tab ->
                        val active = scope == tab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.16f else 0.12f)
                                    else Color.Transparent,
                                )
                                .clickable { controller.searchScope.value = tab }
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (scope == DesktopSearchScope.YOUTUBE_MUSIC && resultsState != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    SearchFilter.ALL,
                    SearchFilter.SONGS,
                    SearchFilter.VIDEOS,
                    SearchFilter.ALBUMS,
                    SearchFilter.ARTISTS,
                    SearchFilter.PLAYLISTS,
                ).forEach { f ->
                    SelectablePill(
                        label = f.label,
                        selected = filter == f,
                    ) { controller.onSearchFilterChange(f) }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        if (scope == DesktopSearchScope.YOUR_LIBRARY) {
            val libPage = (libraryState as? UiState.Success)?.data
            val qLower = query.trim().lowercase()
            val allLibSongs = buildList {
                if (libPage != null) {
                    addAll(libPage.likedSongs)
                    addAll(libPage.librarySongs)
                }
            }.distinctBy { it.videoId }.filter {
                qLower.isBlank() || it.title.lowercase().contains(qLower) || it.artist.lowercase().contains(qLower)
            }
            val allLibCollections = buildList {
                if (libPage != null) {
                    addAll(libPage.shelves.flatMap { it.items })
                }
            }.filter {
                qLower.isBlank() || it.title.lowercase().contains(qLower) || it.subtitle.lowercase().contains(qLower)
            }
            val matchingPlaylists = playlists.filter {
                qLower.isBlank() || it.title.lowercase().contains(qLower)
            }

            if (allLibSongs.isEmpty() && allLibCollections.isEmpty() && matchingPlaylists.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (query.isBlank()) "Your Library matches will appear here." else "No matches in Your Library for \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (allLibCollections.isNotEmpty() || matchingPlaylists.isNotEmpty()) {
                        item(key = "lib_top") {
                            SearchSectionHeading("Library Collections")
                            Spacer(Modifier.height(10.dp))
                            val cards = (allLibCollections.take(6).map { it to null } +
                                matchingPlaylists.take(6).map {
                                    ShelfItem(
                                        title = it.title,
                                        subtitle = it.subtitle.ifBlank { "Playlist" },
                                        thumbnailUrl = it.thumbnailUrl,
                                        videoId = null,
                                        browseId = it.browseId,
                                    ) to null
                                }).take(9)
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                cards.chunked(3).forEach { rowItems ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        rowItems.forEach { (item, _) ->
                                            SearchTopResultCard(
                                                title = item.title,
                                                subtitle = item.subtitle.ifBlank { "Collection" },
                                                artworkUrl = item.thumbnailUrl,
                                                circle = item.browseId?.startsWith("UC") == true,
                                                modifier = Modifier.weight(1f),
                                                onClick = { controller.openShelfItem(item) },
                                            )
                                        }
                                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                    if (allLibSongs.isNotEmpty()) {
                        item(key = "lib_songs_hdr") {
                            SearchSectionHeading("Library Songs (${allLibSongs.size})")
                        }
                        itemsIndexed(allLibSongs.take(40), key = { idx, s -> "ls_${s.videoId}_$idx" }) { idx, song ->
                            SearchTrackCompactRow(
                                song = song,
                                active = currentSong?.videoId == song.videoId,
                                isPlaying = isPlaying && currentSong?.videoId == song.videoId,
                                isLiked = likeMap[song.videoId] == LikeStatus.LIKE,
                                onClick = { controller.playQueue(allLibSongs, idx) },
                                onArtistClick = { controller.openArtist(song.artistId, song.artist) },
                                onToggleLike = { controller.toggleLike(song) },
                                onMenu = { controller.openSongMenu(song) },
                            )
                        }
                    }
                }
            }
            return@Column
        }

        // YouTube Music scope
        when (val state = resultsState) {
            null -> {
                if (history.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = "Use the sidebar search bar (Ctrl+K) to find songs, artists, albums, or playlists.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "recent_hdr") {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                SearchSectionHeading("Recent Searches")
                                TextButton(onClick = { controller.clearSearchHistory() }) { Text("Clear") }
                            }
                        }
                        item(key = "recent_grid") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                history.take(12).chunked(3).forEach { chunk ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        chunk.forEach { entry ->
                                            SearchTopResultCard(
                                                title = entry.title,
                                                subtitle = entry.subtitle.ifBlank { entry.entityType.name.lowercase().replaceFirstChar { it.uppercase() } },
                                                artworkUrl = entry.artworkUrl,
                                                circle = entry.entityType == com.music.bitchord.data.model.EntityType.ARTIST,
                                                modifier = Modifier.weight(1f),
                                                onClick = { controller.handleSearchHistoryClick(entry) },
                                            )
                                        }
                                        repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is UiState.Error -> MessageState(state.message, actionLabel = "Retry", onAction = { controller.submitSearch() })

            is UiState.Success -> {
                val rows = state.data
                LaunchedEffect(listState, rows.size, loadingMore) {
                    snapshotFlow {
                        val info = listState.layoutInfo
                        (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
                    }.collect { (last, total) ->
                        if (!loadingMore && total > 0 && last >= total - 3) controller.loadMoreSearch()
                    }
                }

                if (rows.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No results found for \"$query\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    val topCards = rows.take(9)
                    val artistItems = rows.filterIsInstance<SearchResult.Browse>().filter { it.item.type == BrowseType.ARTIST }
                    val albumAndPlaylistItems = rows.filterIsInstance<SearchResult.Browse>().filter { it.item.type != BrowseType.ARTIST }
                    val trackList = rows.mapNotNull {
                        when (it) {
                            is SearchResult.TopTrack -> it.song
                            is SearchResult.Track -> it.song
                            is SearchResult.Browse -> null
                        }
                    }

                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // 1. Top Results (3-column horizontal glass cards matching Apple Music Desktop)
                        item(key = "top_results") {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SearchSectionHeading("Top Results")
                                topCards.chunked(3).forEach { rowSlice ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        rowSlice.forEach { res ->
                                            when (res) {
                                                is SearchResult.TopTrack -> {
                                                    SearchTopResultCard(
                                                        title = res.song.title,
                                                        subtitle = "Song · ${res.song.artist}",
                                                        artworkUrl = res.song.thumbnailUrl,
                                                        circle = false,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            controller.recordSearchTrack(res.song)
                                                            controller.playSong(res.song)
                                                        },
                                                        onMore = { controller.openSongMenu(res.song) },
                                                    )
                                                }
                                                is SearchResult.Track -> {
                                                    SearchTopResultCard(
                                                        title = res.song.title,
                                                        subtitle = "${if (res.song.isVideo) "Video" else "Song"} · ${res.song.artist}",
                                                        artworkUrl = res.song.thumbnailUrl,
                                                        circle = false,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            controller.recordSearchTrack(res.song)
                                                            controller.playSong(res.song)
                                                        },
                                                        onMore = { controller.openSongMenu(res.song) },
                                                    )
                                                }
                                                is SearchResult.Browse -> {
                                                    val typeName = when (res.item.type) {
                                                        BrowseType.ALBUM -> "Album"
                                                        BrowseType.ARTIST -> "Artist"
                                                        BrowseType.PLAYLIST -> "Playlist"
                                                        BrowseType.OTHER -> "Collection"
                                                    }
                                                    SearchTopResultCard(
                                                        title = res.item.title,
                                                        subtitle = listOfNotNull(typeName, res.item.subtitle.takeIf { it.isNotBlank() }).joinToString(" · "),
                                                        artworkUrl = res.item.thumbnailUrl,
                                                        circle = res.item.type == BrowseType.ARTIST,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = {
                                                            controller.recordSearchEntity(res.item)
                                                            controller.openBrowseDetail(res.item.browseId, res.item.title, res.item.subtitle, res.item.thumbnailUrl, res.item.type)
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                        repeat(3 - rowSlice.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        // 2. Artists row (circular portraits matching Apple Music Desktop)
                        if (artistItems.isNotEmpty()) {
                            item(key = "artists_row") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SearchSectionHeading("Artists")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                        items(artistItems, key = { "art_${it.item.browseId}" }) { art ->
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .width(106.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        controller.recordSearchEntity(art.item)
                                                        controller.openBrowseDetail(art.item.browseId, art.item.title, art.item.subtitle, art.item.thumbnailUrl, art.item.type)
                                                    }
                                                    .padding(4.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(94.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (!art.item.thumbnailUrl.isNullOrBlank()) {
                                                        AsyncImage(
                                                            model = art.item.thumbnailUrl.artworkAt(240),
                                                            contentDescription = art.item.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize(),
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Rounded.Person,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(38.dp),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = art.item.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Albums & Playlists
                        if (albumAndPlaylistItems.isNotEmpty()) {
                            item(key = "collections_row") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SearchSectionHeading("Albums & Playlists")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        items(albumAndPlaylistItems, key = { "col_${it.item.browseId}" }) { col ->
                                            Column(
                                                modifier = Modifier
                                                    .width(146.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        controller.recordSearchEntity(col.item)
                                                        controller.openBrowseDetail(col.item.browseId, col.item.title, col.item.subtitle, col.item.thumbnailUrl, col.item.type)
                                                    }
                                                    .padding(4.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                AsyncImage(
                                                    model = col.item.thumbnailUrl.artworkAt(320),
                                                    contentDescription = col.item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(138.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                )
                                                Text(
                                                    text = col.item.title,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (col.item.subtitle.isNotBlank()) {
                                                    Text(
                                                        text = col.item.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Songs
                        if (trackList.isNotEmpty()) {
                            item(key = "songs_hdr") {
                                SearchSectionHeading("Songs & Videos")
                            }
                            itemsIndexed(trackList, key = { idx, s -> "st_${s.videoId}_$idx" }) { idx, song ->
                                SearchTrackCompactRow(
                                    song = song,
                                    active = currentSong?.videoId == song.videoId,
                                    isPlaying = isPlaying && currentSong?.videoId == song.videoId,
                                    isLiked = likeMap[song.videoId] == LikeStatus.LIKE,
                                    onClick = {
                                        controller.recordSearchTrack(song)
                                        controller.playQueue(trackList, idx)
                                    },
                                    onArtistClick = { controller.openArtist(song.artistId, song.artist) },
                                    onToggleLike = { controller.toggleLike(song) },
                                    onMenu = { controller.openSongMenu(song) },
                                )
                            }
                        }

                        if (loadingMore) {
                            item(key = "search_loading_more") {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeading(title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SearchTopResultCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    circle: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onMore: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val cardShape = RoundedCornerShape(12.dp)
    val rowBg by animateColorAsState(
        targetValue = if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.085f else 0.055f) else Color.Transparent,
        animationSpec = tween(130),
        label = "searchCardHover",
    )
    Box(
        modifier = modifier
            .height(72.dp)
            .clip(cardShape)
            .background(rowBg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = artworkUrl.artworkAt(180),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(if (circle) 29.dp else 8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onMore != null && hovered) {
                IconButton(onClick = onMore, modifier = Modifier.size(28.dp).menuAnchor()) {
                    Icon(
                        Icons.Rounded.MoreHoriz,
                        contentDescription = "More",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTrackCompactRow(
    song: Song,
    active: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onArtistClick: () -> Unit,
    onToggleLike: () -> Unit,
    onMenu: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Surface(
        color = when {
            active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            else -> Color.Transparent
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = song.thumbnailUrl.artworkAt(120),
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onArtistClick),
                )
            }
            if (!song.durationText.isNullOrBlank()) {
                Text(
                    text = song.durationText.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.size(30.dp)) {
                Icon(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
            IconButton(onClick = onMenu, modifier = Modifier.size(30.dp).menuAnchor()) {
                Icon(
                    Icons.Rounded.MoreHoriz,
                    contentDescription = "More",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun DesktopLibrarySectionView(
    controller: DesktopAppController,
    section: DesktopLibrarySection,
) {
    val signedIn by controller.signedIn.collectAsState()
    val libraryState by controller.libraryState.collectAsState()
    val playlists by controller.userPlaylists.collectAsState()
    val libraryPlaylistItems by controller.libraryPlaylists.collectAsState()
    val playlistsLoading by controller.playlistsLoading.collectAsState()
    val currentSong by controller.currentSong.collectAsState()
    val isPlaying by controller.audioEngine.isPlaying.collectAsState()
    val likeMap by controller.likeStatusMap.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = section.label,
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (section == DesktopLibrarySection.PLAYLISTS) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (signedIn) {
                        IconButton(
                            onClick = { controller.loadLibrary() },
                            enabled = !playlistsLoading,
                            modifier = Modifier.size(36.dp),
                        ) {
                            if (playlistsLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Playlists", modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { controller.importPlaylistDialogOpen.value = true },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import by Link")
                    }
                    if (signedIn) {
                        Button(
                            onClick = { controller.createPlaylistDialogOpen.value = true },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Playlist")
                        }
                    }
                }
            }
        }

        val importedPlaylists by DesktopIntegrationsStore.importedPlaylists.collectAsState()
        val spotifyPlaylistsState by controller.spotifyPlaylistsState.collectAsState()
        val spotifyPlaylists = (spotifyPlaylistsState as? UiState.Success)?.data.orEmpty()
        val darkLib = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }

        // Main Library view matching phone app order:
        // 1. Replay stat cards -> 2. Downloads & Local music -> 3. On Device -> 4. Playlists (Show all) -> 5. Artists -> 6. Subscriptions
        if (section == DesktopLibrarySection.ALL) {
            val ytCards = remember(libraryPlaylistItems, playlists, libraryState) {
                DesktopAppController.mergeYouTubePlaylistCards(
                    libraryPlaylists = libraryPlaylistItems,
                    userPlaylists = playlists,
                    libraryPage = (libraryState as? UiState.Success)?.data,
                )
            }
            val statsSnap by me.priyanshu.vetrowave.desktop.state.DesktopStatsStore.snapshot.collectAsState()
            val topSongArt = remember(statsSnap) {
                statsSnap.songs.values.sortedWith(compareByDescending<me.priyanshu.vetrowave.desktop.state.StatEntry> { it.m }.thenByDescending { it.p }).map { it.t }.filter { it.isNotBlank() }
            }
            val libPage = (libraryState as? UiState.Success)?.data
            val artistShelfItems = remember(libPage) {
                libPage?.shelves.orEmpty().flatMap { it.items }
                    .filter { it.browseId?.startsWith("UC") == true }
                    .distinctBy { it.browseId }
            }
            val subShelfItems = remember(libPage) {
                libPage?.shelves.orEmpty()
                    .filter { it.title.contains("sub", ignoreCase = true) || it.title.contains("channel", ignoreCase = true) }
                    .flatMap { it.items }
                    .distinctBy { it.browseId ?: it.title }
                    .ifEmpty { artistShelfItems }
            }
            val statsArtists = remember(statsSnap) {
                statsSnap.artists.values.sortedWith(compareByDescending<me.priyanshu.vetrowave.desktop.state.StatEntry> { it.m }.thenByDescending { it.p }).take(6)
            }
            val rowDivider = if (darkLib) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)

            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. Replay Stat Cards
                item(key = "lib_stats_cards") {
                    DesktopLibraryStatsAndActions(controller = controller, signedIn = signedIn, showQuickTiles = false)
                }

                // 2. Downloads & Local music
                item(key = "lib_local_rows") {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                        listOf(
                            Triple(Icons.Rounded.Download, "Downloads", "DOWNLOADS"),
                            Triple(Icons.Rounded.Folder, "Local music", "LOCAL_MUSIC"),
                        ).forEachIndexed { idx, (icon, label, key) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        controller.localLibraryPage.value = key
                                    }
                                    .padding(horizontal = 6.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (idx == 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 40.dp),
                                    thickness = 0.6.dp,
                                    color = rowDivider,
                                )
                            }
                        }
                    }
                }

                // 3. On Device (smart playlists)
                item(key = "lib_on_device_hdr") {
                    Text(
                        text = "On Device",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
                item(key = "lib_on_device_grid") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        listOf(
                            Triple("Most Played This Month", "MOST_PLAYED", topSongArt.getOrNull(0)),
                            Triple("Forgotten Favorites", "FORGOTTEN", topSongArt.getOrNull(1) ?: topSongArt.getOrNull(0)),
                            Triple("Heavy Rotation", "HEAVY_ROTATION", topSongArt.getOrNull(2) ?: topSongArt.getOrNull(0)),
                        ).forEach { (title, pageKey, art) ->
                            DesktopSquarePlaylistTile(
                                title = title,
                                subtitle = "Smart playlists",
                                artworkUrl = art,
                                onClick = { controller.localLibraryPage.value = pageKey },
                            )
                        }
                    }
                }

                // 4. Playlists (Show all -> All Playlists)
                item(key = "lib_playlists_hdr") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Playlists",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Show all",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { controller.navigateLibrary(DesktopLibrarySection.PLAYLISTS) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                item(key = "lib_playlists_grid") {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        LibraryQuickTile(
                            icon = Icons.Rounded.Add,
                            title = "New playlist",
                            subtitle = if (signedIn) "Saved to YouTube Music" else "Saved on this computer",
                            dark = darkLib,
                            onClick = { controller.createPlaylistDialogOpen.value = true },
                        )
                        LibraryQuickTile(
                            icon = Icons.Rounded.LibraryMusic,
                            title = "Import Spotify",
                            subtitle = "From a playlist link",
                            dark = darkLib,
                            useSpotifyLogo = true,
                            onClick = { controller.importPlaylistDialogOpen.value = true },
                        )
                        importedPlaylists.take(4).forEach { pl ->
                            DesktopSquarePlaylistTile(
                                title = pl.title,
                                subtitle = "${pl.sourceLabel} · ${pl.songs.size} tracks",
                                artworkUrl = pl.thumbnailUrl,
                                onClick = { controller.openImportedPlaylist(pl) },
                            )
                        }
                        spotifyPlaylists.take(4).forEach { pl ->
                            DesktopSquarePlaylistTile(
                                title = pl.name,
                                subtitle = pl.owner?.let { "Spotify · $it" } ?: "Spotify Playlist",
                                artworkUrl = pl.imageUrl,
                                onClick = { controller.openSpotifyPlaylist(pl) },
                            )
                        }
                        ytCards.take(8).forEach { item ->
                            DesktopSquarePlaylistTile(
                                title = item.title,
                                subtitle = item.subtitle.ifBlank { "Playlist" },
                                artworkUrl = item.thumbnailUrl,
                                onClick = { controller.openShelfItem(item, shelfTitle = "Playlists") },
                            )
                        }
                    }
                }

                // 5. Artists
                if (artistShelfItems.isNotEmpty() || statsArtists.isNotEmpty()) {
                    item(key = "lib_artists_hdr") {
                        Text(
                            text = "Artists",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    item(key = "lib_artists_grid") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            if (artistShelfItems.isNotEmpty()) {
                                artistShelfItems.take(8).forEach { item ->
                                    DesktopSquarePlaylistTile(
                                        title = item.title,
                                        subtitle = item.subtitle.ifBlank { "Artist" },
                                        artworkUrl = item.thumbnailUrl,
                                        onClick = { controller.openShelfItem(item) },
                                    )
                                }
                            } else {
                                statsArtists.forEach { a ->
                                    DesktopSquarePlaylistTile(
                                        title = a.n,
                                        subtitle = "${a.p} plays",
                                        artworkUrl = a.t.ifBlank { null },
                                        onClick = { controller.openArtist(browseId = null, name = a.n) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. Subscriptions
                if (subShelfItems.isNotEmpty()) {
                    item(key = "lib_subs_hdr") {
                        Text(
                            text = "Subscriptions",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                    item(key = "lib_subs_grid") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            subShelfItems.take(8).forEach { item ->
                                DesktopSquarePlaylistTile(
                                    title = item.title,
                                    subtitle = item.subtitle.ifBlank { "Channel" },
                                    artworkUrl = item.thumbnailUrl,
                                    onClick = { controller.openShelfItem(item) },
                                )
                            }
                        }
                    }
                }

                if (!signedIn) {
                    item(key = "lib_signin_prompt") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "Sign in to your Google account to see your liked songs, playlists, and YouTube Music history.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { controller.signInDialogOpen.value = true },
                                    shape = CircleShape,
                                ) {
                                    Text("Sign in")
                                }
                            }
                        }
                    }
                }
            }
            return@Column
        }

        if (!signedIn && !(section == DesktopLibrarySection.PLAYLISTS && (importedPlaylists.isNotEmpty() || spotifyPlaylists.isNotEmpty()))) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Surface(
                    color = glassContainerColor(0.45f),
                    shape = RoundedCornerShape(18.dp),
                    border = glassSpecularBorder(),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Sign in to access ${section.label}", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = { controller.signInDialogOpen.value = true }, shape = RoundedCornerShape(10.dp)) {
                            Text("Sign In with Google")
                        }
                    }
                }
            }
            return@Column
        }

        if (section == DesktopLibrarySection.PLAYLISTS) {
            val ytCards = remember(libraryPlaylistItems, playlists, libraryState) {
                DesktopAppController.mergeYouTubePlaylistCards(
                    libraryPlaylists = libraryPlaylistItems,
                    userPlaylists = playlists,
                    libraryPage = (libraryState as? UiState.Success)?.data,
                )
            }
            val hasAnything = ytCards.isNotEmpty() || spotifyPlaylists.isNotEmpty() || importedPlaylists.isNotEmpty()
            if (playlistsLoading && !hasAnything) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (!hasAnything) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (signedIn) "No playlists found on this YouTube Music account yet." else "No playlists yet. Use Import by Link or connect Spotify/Google.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (signedIn) {
                            OutlinedButton(onClick = { controller.loadLibrary() }, shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh Playlists")
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    item(key = "pl_quick_actions") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LibraryQuickTile(
                                icon = Icons.Rounded.Add,
                                title = "New playlist",
                                subtitle = if (signedIn) "Saved to YouTube Music" else "Saved on this computer",
                                dark = darkLib,
                                onClick = { controller.createPlaylistDialogOpen.value = true },
                            )
                            LibraryQuickTile(
                                icon = Icons.Rounded.LibraryMusic,
                                title = "Import Spotify",
                                subtitle = "From a playlist link",
                                dark = darkLib,
                                useSpotifyLogo = true,
                                onClick = { controller.importPlaylistDialogOpen.value = true },
                            )
                        }
                    }
                    if (importedPlaylists.isNotEmpty()) {
                        item(key = "imp_hdr") { SearchSectionHeading("Imported Playlists") }
                        item(key = "imp_grid") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                importedPlaylists.forEach { pl ->
                                    DesktopSquarePlaylistTile(
                                        title = pl.title,
                                        subtitle = "${pl.sourceLabel} · ${pl.songs.size} tracks",
                                        artworkUrl = pl.thumbnailUrl,
                                        onClick = { controller.openImportedPlaylist(pl) },
                                    )
                                }
                            }
                        }
                    }
                    if (spotifyPlaylists.isNotEmpty()) {
                        item(key = "sp_hdr") { SearchSectionHeading("Spotify Playlists") }
                        item(key = "sp_grid") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                spotifyPlaylists.forEach { pl ->
                                    DesktopSquarePlaylistTile(
                                        title = pl.name,
                                        subtitle = pl.owner?.let { "Spotify · $it" } ?: "Spotify Playlist",
                                        artworkUrl = pl.imageUrl,
                                        onClick = { controller.openSpotifyPlaylist(pl) },
                                    )
                                }
                            }
                        }
                    }
                    if (ytCards.isNotEmpty()) {
                        if (importedPlaylists.isNotEmpty() || spotifyPlaylists.isNotEmpty()) {
                            item(key = "yt_hdr") { SearchSectionHeading("YouTube Music Playlists") }
                        }
                        item(key = "yt_grid") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                ytCards.forEach { item ->
                                    DesktopSquarePlaylistTile(
                                        title = item.title,
                                        subtitle = item.subtitle.ifBlank { "Playlist" },
                                        artworkUrl = item.thumbnailUrl,
                                        onClick = { controller.openShelfItem(item, shelfTitle = "Playlists") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return@Column
        }

        when (val state = libraryState) {
            UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> MessageState(state.message, actionLabel = "Retry", onAction = controller::loadLibrary)
            is UiState.Success -> {
                val page = state.data
                when (section) {
                    DesktopLibrarySection.LIKED, DesktopLibrarySection.SONGS -> {
                        val tracks = if (section == DesktopLibrarySection.LIKED) {
                            page.likedSongs
                        } else {
                            (page.librarySongs + page.likedSongs).distinctBy { it.videoId }
                        }
                        if (tracks.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No tracks saved in ${section.label} yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                item(key = "lib_actions") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 36.dp, vertical = 8.dp)) {
                                        Button(onClick = { controller.playQueue(tracks, 0) }, shape = RoundedCornerShape(10.dp)) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Play All")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                DesktopSettings.setShuffleEnabled(true)
                                                controller.playQueue(tracks.shuffled(), 0)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Shuffle")
                                        }
                                    }
                                }
                                item(key = "lib_table_hdr") {
                                    PlaylistTableHeaderRow()
                                }
                                itemsIndexed(tracks, key = { idx, s -> "lib_${s.videoId}_$idx" }) { idx, song ->
                                    val active = currentSong?.videoId == song.videoId
                                    AppleSongTableRow(
                                        song = song,
                                        active = active,
                                        isPlaying = isPlaying && active,
                                        onClick = { controller.playQueue(tracks, idx) },
                                        onArtistClick = { controller.openArtist(song.artistId, song.artist) },
                                        onMore = { controller.openSongMenu(song) },
                                        showDivider = idx < tracks.lastIndex,
                                    )
                                }
                            }
                        }
                    }

                    DesktopLibrarySection.ARTISTS -> {
                        val artists = page.shelves.flatMap { it.items }.filter { it.browseId?.startsWith("UC") == true }
                            .distinctBy { it.browseId }
                        if (artists.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Subscribed artists will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(artists.chunked(4)) { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                        rowItems.forEach { item ->
                                            SearchTopResultCard(
                                                title = item.title,
                                                subtitle = item.subtitle.ifBlank { "Artist" },
                                                artworkUrl = item.thumbnailUrl,
                                                circle = true,
                                                modifier = Modifier.weight(1f),
                                                onClick = { controller.openShelfItem(item) },
                                            )
                                        }
                                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }

                    DesktopLibrarySection.ALBUMS, DesktopLibrarySection.RECENT -> {
                        val items = if (section == DesktopLibrarySection.ALBUMS) {
                            page.shelves.flatMap { it.items }.filter { it.browseId?.startsWith("MPREb") == true }
                        } else {
                            page.shelves.flatMap { it.items }
                        }.distinctBy { it.browseId ?: it.videoId ?: it.title }
                        if (items.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No items in ${section.label} yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(items.chunked(3)) { rowItems ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        rowItems.forEach { item ->
                                            SearchTopResultCard(
                                                title = item.title,
                                                subtitle = item.subtitle.ifBlank { section.label },
                                                artworkUrl = item.thumbnailUrl,
                                                circle = item.browseId?.startsWith("UC") == true,
                                                modifier = Modifier.weight(1f),
                                                onClick = { controller.openShelfItem(item) },
                                            )
                                        }
                                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }

                    DesktopLibrarySection.PLAYLISTS -> Unit

                    DesktopLibrarySection.ALL -> Unit
                }
            }
        }
    }
}

@Composable
private fun SelectablePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glassContainerColor(0.28f),
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

@Composable
fun DesktopModals(controller: DesktopAppController) {
    val showSignIn by controller.signInDialogOpen.collectAsState()
    val showCreatePlaylist by controller.createPlaylistDialogOpen.collectAsState()
    val showImportPlaylist by controller.importPlaylistDialogOpen.collectAsState()
    val signedIn by controller.signedIn.collectAsState()
    val songForPlaylist by controller.songForPlaylistPicker.collectAsState()
    val songMenu by controller.songMenuTarget.collectAsState()
    val showOutput by controller.showOutputPicker.collectAsState()
    val playlists by controller.userPlaylists.collectAsState()
    val likeMap by controller.likeStatusMap.collectAsState()
    val availableUpdate by controller.availableUpdate.collectAsState()
    val updatePopupVisible by controller.updatePopupVisible.collectAsState()
    val updateDownloading by controller.updateDownloading.collectAsState()
    val updatePreparing by controller.updatePreparing.collectAsState()
    val updateProgress by controller.updateDownloadProgress.collectAsState()
    val updateBytesDownloaded by controller.updateBytesDownloaded.collectAsState()
    val updateTotalBytes by controller.updateTotalBytes.collectAsState()
    val updateError by controller.updateErrorMessage.collectAsState()
    val stagedUpdate by controller.stagedUpdate.collectAsState()

    if (updatePopupVisible && availableUpdate != null) {
        val rel = availableUpdate!!
        val darkDialog = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val modalSurface = if (darkDialog) Color(0xF515171F) else Color(0xF7F7F9FC)
        val notesSurface = if (darkDialog) Color(0xFF1E2029) else Color(0xFFECEFF5)
        val formattedNotes = remember(rel.notes) {
            me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.formatReleaseNotes(rel.notes)
        }
        val isNewer = controller.compareSemverVersion(rel.version, controller.currentAppVersion) > 0
        Dialog(onDismissRequest = { if (!updateDownloading && !updatePreparing) controller.updatePopupVisible.value = false }) {
            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                Surface(
                    color = modalSurface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = glassSpecularBorder(),
                    shadowElevation = 24.dp,
                    modifier = Modifier.width(480.dp),
                ) {
                    Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (isNewer) "New update available" else "VetroWave Desktop ${rel.version}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val sizeLabel = rel.assetSize?.let {
                                    " · ${me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.formatBytes(it)}"
                                }.orEmpty()
                                Text(
                                    text = "Version ${rel.version.removePrefix("v")} · Installed: ${controller.currentAppVersion}$sizeLabel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = { if (!updateDownloading && !updatePreparing) controller.updatePopupVisible.value = false },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                            }
                        }

                        Surface(
                            color = notesSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp, max = 230.dp),
                        ) {
                            Box(modifier = Modifier.padding(14.dp).verticalScroll(rememberScrollState())) {
                                Text(
                                    text = formattedNotes,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                                )
                            }
                        }

                        if (updateDownloading || updatePreparing) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (updatePreparing) {
                                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    Text(
                                        text = "Preparing update package for install...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = { updateProgress },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    val doneText = me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.formatBytes(updateBytesDownloaded)
                                    val totalText = (updateTotalBytes.takeIf { it > 0L } ?: rel.assetSize)?.let {
                                        " / ${me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.formatBytes(it)}"
                                    }.orEmpty()
                                    Text(
                                        text = "Downloading update... ${(updateProgress * 100).toInt()}% ($doneText$totalText)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else if (stagedUpdate != null) {
                            Text(
                                text = "Update downloaded and verified. Click Install & Restart to finish updating automatically.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (!updateError.isNullOrBlank()) {
                            Text(
                                text = updateError!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            val readyStage = stagedUpdate
                            if (readyStage != null) {
                                Button(
                                    onClick = { controller.installUpdateAndRestart(rel) },
                                    modifier = Modifier.weight(1f).height(42.dp),
                                ) {
                                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Install & Restart", fontWeight = FontWeight.SemiBold)
                                }
                            } else if (rel.assetUrl != null) {
                                Button(
                                    onClick = { controller.downloadUpdate(rel) },
                                    enabled = !updateDownloading && !updatePreparing,
                                    modifier = Modifier.weight(1f).height(42.dp),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        when {
                                            updatePreparing -> "Preparing..."
                                            updateDownloading -> "Downloading ${(updateProgress * 100).toInt()}%"
                                            else -> "Download Now"
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (updateDownloading) {
                                OutlinedButton(
                                    onClick = { controller.cancelUpdateDownload() },
                                    modifier = Modifier.height(42.dp),
                                ) {
                                    Text("Cancel")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { if (!updatePreparing) controller.updatePopupVisible.value = false },
                                    modifier = Modifier.height(42.dp),
                                ) {
                                    Text("Later")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignIn) {
        var cookie by remember { mutableStateOf("") }
        var showManual by remember { mutableStateOf(false) }
        val googleInProgress by controller.googleSignInInProgress.collectAsState()
        val googleStatus by controller.googleSignInStatus.collectAsState()
        Dialog(onDismissRequest = {
            controller.cancelGoogleSignIn()
            controller.signInDialogOpen.value = false
        }) {
            Surface(
                color = glassContainerColor(0.84f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(24.dp),
                border = glassSpecularBorder(),
            ) {
                Column(modifier = Modifier.padding(24.dp).width(440.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sign in to YouTube Music", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                        IconButton(onClick = {
                            controller.cancelGoogleSignIn()
                            controller.signInDialogOpen.value = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Text(
                        "Sign in directly through Google in a secure browser popup, or expand Manual Cookie if you prefer.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { controller.startGoogleSignIn() },
                        enabled = !googleInProgress,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) {
                        if (googleInProgress) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Waiting for Google Sign-In...")
                        } else {
                            Icon(Icons.Rounded.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!googleStatus.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(googleStatus!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            if (googleInProgress) {
                                TextButton(onClick = { controller.cancelGoogleSignIn() }) { Text("Cancel") }
                            }
                        }
                    }
                    if (showManual) {
                        OutlinedTextField(
                            value = cookie,
                            onValueChange = { cookie = it },
                            minLines = 3,
                            maxLines = 5,
                            label = { Text("Cookie Header") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { showManual = !showManual }) {
                            Text(if (showManual) "Hide Manual Cookie" else "Manual Cookie Fallback")
                        }
                        Row {
                            TextButton(onClick = {
                                controller.cancelGoogleSignIn()
                                controller.signInDialogOpen.value = false
                            }) { Text("Close") }
                            if (showManual && cookie.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = { controller.applySessionCookie(cookie) }) { Text("Connect") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportPlaylist) {
        val scope = rememberCoroutineScope()
        var link by remember { mutableStateOf("") }
        var saveToYt by remember { mutableStateOf(signedIn) }
        var working by remember { mutableStateOf(false) }
        var statusMsg by remember { mutableStateOf<String?>(null) }
        var isErr by remember { mutableStateOf(false) }
        val darkDlg = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val dlgBg = if (darkDlg) Color(0xFF1C1C1F) else Color(0xFFF3F3F5)
        val dlgBorder = if (darkDlg) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
        val fieldBg = if (darkDlg) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f)
        val fieldBorder = if (darkDlg) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
        val cancelBg = if (darkDlg) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        val canImport = !working && link.isNotBlank()
        val importBg = if (canImport) MaterialTheme.colorScheme.primary else if (darkDlg) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
        val importFg = if (canImport) {
            val lum = MaterialTheme.colorScheme.primary.let { it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f }
            if (lum > 0.58f) Color(0xFF111114) else Color.White
        } else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

        Dialog(onDismissRequest = { if (!working) controller.importPlaylistDialogOpen.value = false }) {
            Surface(
                color = dlgBg,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.75.dp, dlgBorder),
                modifier = Modifier.width(370.dp),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Import Spotify playlist",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            "Paste a Spotify playlist link or Spotify URI. Songs will be matched on YouTube Music.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(fieldBg)
                            .border(0.8.dp, fieldBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (link.isEmpty()) {
                            Text(
                                "Spotify playlist URL",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            )
                        }
                        BasicTextField(
                            value = link,
                            onValueChange = { link = it },
                            enabled = !working,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Save to YouTube Music account", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp))
                        VetroIosSwitch(checked = saveToYt, onCheckedChange = { if (!working) saveToYt = it })
                    }
                    if (!statusMsg.isNullOrBlank()) {
                        Text(
                            text = statusMsg!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(cancelBg)
                                .clickable(enabled = !working) { controller.importPlaylistDialogOpen.value = false },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Cancel", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(CircleShape)
                                .background(importBg)
                                .clickable(enabled = canImport) {
                                    working = true
                                    isErr = false
                                    statusMsg = "Starting import..."
                                    scope.launch {
                                        controller.importAndSavePlaylist(
                                            rawLink = link,
                                            privacy = PlaylistPrivacy.PRIVATE,
                                            languageHint = null,
                                            onStatus = { statusMsg = it },
                                        ).onSuccess { res ->
                                            controller.importPlaylistDialogOpen.value = false
                                            val note = if (res.unmatchedCount > 0) " (${res.unmatchedCount} unmatched)" else ""
                                            controller.showToast("Imported \"${res.title}\" with ${res.songs.size} tracks$note")
                                        }.onFailure { err ->
                                            isErr = true
                                            statusMsg = err.message ?: "Playlist import failed."
                                        }
                                        working = false
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                if (working) "Importing..." else "Import",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = importFg,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        var title by remember { mutableStateOf("") }
        var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
        val darkDlg = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val dlgBg = if (darkDlg) Color(0xFF1C1C1F) else Color(0xFFF3F3F5)
        val dlgBorder = if (darkDlg) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
        val fieldBg = if (darkDlg) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)
        val fieldBorder = if (darkDlg) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.14f)
        val canCreate = title.isNotBlank()
        val cancelBg = if (darkDlg) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.14f)
        val createBg = if (canCreate) MaterialTheme.colorScheme.primary else if (darkDlg) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
        val createFg = if (canCreate) {
            val lum = MaterialTheme.colorScheme.primary.let { it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f }
            if (lum > 0.58f) Color(0xFF111114) else Color.White
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        }
        val menuShape = RoundedCornerShape(22.dp)
        Dialog(onDismissRequest = { controller.createPlaylistDialogOpen.value = false }) {
            Box(
                modifier = Modifier
                    .width(326.dp)
                    .desktopVetroGlass(
                        shape = menuShape,
                        tintColor = inWindowPopupGlassTint(),
                        border = liquidPopupBorder(),
                        blurRadius = 26.dp,
                    ),
            ) {
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = menuShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "New playlist",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                if (signedIn) "Saved to YouTube Music" else "Saved on this computer",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fieldBg)
                                .border(0.8.dp, fieldBorder, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    "Playlist name",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = { title = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (signedIn) {
                            VetroCompactSegmentedPill(
                                options = PlaylistPrivacy.entries,
                                selected = privacy,
                                labelFor = { it.label },
                                onSelect = { privacy = it },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(cancelBg)
                                    .clickable { controller.createPlaylistDialogOpen.value = false },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Cancel",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(CircleShape)
                                    .background(createBg)
                                    .clickable(enabled = canCreate) {
                                        controller.createPlaylist(title.trim(), privacy)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Create",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = createFg,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (songForPlaylist != null) {
        val target = songForPlaylist!!
        Dialog(onDismissRequest = { controller.songForPlaylistPicker.value = null }) {
            Surface(
                color = glassContainerColor(0.84f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(24.dp),
                border = glassSpecularBorder(),
            ) {
                Column(modifier = Modifier.padding(22.dp).width(380.dp).heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Add \"${target.title}\" to Playlist", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        playlists.forEach { pl ->
                            Surface(
                                color = glassContainerColor(0.32f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = glassSpecularBorder(),
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                    controller.addSongToPlaylist(pl, target)
                                },
                            ) {
                                Text(pl.title, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = {
                            controller.songForPlaylistPicker.value = null
                            controller.createPlaylistDialogOpen.value = true
                        }) { Text("New Playlist") }
                        TextButton(onClick = { controller.songForPlaylistPicker.value = null }) { Text("Close") }
                    }
                }
            }
        }
    }

    // Global full-screen Replay page (works from sidebar pill on ANY screen!)
    DesktopReplayDialog(controller = controller)

    // Downloads & On-Device Smart Playlists full-screen page
    DesktopLocalLibraryPage(controller = controller)

    if (songMenu != null) {
        val song = songMenu!!
        val anchorRect by controller.songMenuAnchor.collectAsState()
        val status = likeMap[song.videoId] ?: LikeStatus.INDIFFERENT
        val preferMusicOnly by controller.preferMusicOnly.collectAsState()
        val currentPlayingSong by controller.currentSong.collectAsState()
        val isCurrentSong = currentPlayingSong?.videoId == song.videoId
        val deskVioState by controller.vioController.state.collectAsState()
        val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val dividerColor = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
        var pickingSleepTimer by remember(song.videoId) { mutableStateOf(false) }

        val sleepAfterTrack by controller.sleepTimerAfterTrack.collectAsState()
        val sleepDeadlineMs by controller.sleepTimerDeadlineMs.collectAsState()
        var sleepTick by remember { mutableIntStateOf(0) }
        LaunchedEffect(sleepDeadlineMs) {
            if (sleepDeadlineMs != null) {
                while (true) {
                    delay(1_000L)
                    sleepTick++
                }
            }
        }
        val sleepCountdown = remember(sleepDeadlineMs, sleepTick) {
            val rem = controller.remainingSleepTimerMs() ?: return@remember null
            val totalSec = ((rem + 999L) / 1000L).toInt()
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }
        val sleepValueText = sleepCountdown ?: if (sleepAfterTrack) "After song" else null

        val density = LocalDensity.current
        val scrimInteraction = remember { MutableInteractionSource() }
        val openScale = remember(song.videoId) { Animatable(0.86f) }
        val openAlpha = remember(song.videoId) { Animatable(0f) }
        LaunchedEffect(song.videoId) {
            launch { openScale.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)) }
            launch { openAlpha.animateTo(1f, tween(140)) }
        }
        var overlayOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(44f)
                .onGloballyPositioned { coords ->
                    overlayOrigin = coords.boundsInWindow().topLeft
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = scrimInteraction, indication = null) {
                        controller.dismissSongMenu()
                    },
            )
            val winW = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(320)
            val winH = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(320)
            val menuW = with(density) { 248.dp.toPx() }.roundToInt()
            val estMenuH = with(density) { (if (isCurrentSong) 430.dp else 330.dp).toPx() }.roundToInt().coerceAtMost(winH - 28)
            val margin = 14
            val localAnchor = anchorRect?.translate(-overlayOrigin.x, -overlayOrigin.y)
            val x = if (localAnchor == null) {
                ((winW - menuW) / 2).coerceIn(margin, (winW - menuW - margin).coerceAtLeast(margin))
            } else {
                val gap = 10
                val xRight = localAnchor.right.roundToInt() + gap
                val xLeft = localAnchor.left.roundToInt() - menuW - gap
                when {
                    xRight + menuW <= winW - margin -> xRight
                    xLeft >= margin -> xLeft
                    else -> (localAnchor.right.roundToInt() - menuW).coerceIn(margin, (winW - menuW - margin).coerceAtLeast(margin))
                }
            }
            val openUpwards = localAnchor != null && localAnchor.top.roundToInt() + estMenuH + margin > winH
            val y = if (localAnchor == null) {
                ((winH - estMenuH) / 2).coerceIn(margin, (winH - estMenuH - margin).coerceAtLeast(margin))
            } else if (openUpwards) {
                // Anchor near the bottom of the clicked row so menu stays right beside the song
                (localAnchor.bottom.roundToInt() - estMenuH + 20).coerceIn(margin, (winH - estMenuH - margin).coerceAtLeast(margin))
            } else {
                (localAnchor.top.roundToInt() - 12).coerceIn(margin, (winH - estMenuH - margin).coerceAtLeast(margin))
            }

            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                val menuShape = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .offset { IntOffset(x, y) }
                        .width(248.dp)
                        .heightIn(max = 520.dp)
                        .graphicsLayer {
                            scaleX = openScale.value
                            scaleY = openScale.value
                            alpha = openAlpha.value
                            transformOrigin = TransformOrigin(0.5f, if (openUpwards) 0.92f else 0.12f)
                        }
                        .shadow(24.dp, menuShape, clip = false)
                        .desktopVetroGlass(
                            shape = menuShape,
                            tintColor = inWindowPopupGlassTint(),
                            border = liquidPopupBorder(),
                            blurRadius = 28.dp,
                        ),
                ) {
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = menuShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                val menuScrollState = rememberScrollState()
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (pickingSleepTimer) {
                        DesktopSleepTimerPopupContent(
                            controller = controller,
                            sleepCountdown = sleepCountdown,
                            dividerColor = dividerColor,
                            onBack = { pickingSleepTimer = false },
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(menuScrollState)
                                .padding(vertical = 8.dp),
                        ) {
                            // Clean quick-action row (Like when signed in + Share; no Luna button)
                            val songMenuSignedIn by controller.signedIn.collectAsState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .padding(horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                val liked = status == LikeStatus.LIKE
                                if (songMenuSignedIn) {
                                    PhoneStyleQuickAction(
                                        icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        label = "Like",
                                        tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        controller.toggleLike(song)
                                    }
                                }
                                PhoneStyleQuickAction(
                                    icon = AppleShareIcon,
                                    label = "Share",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    val link = "https://music.youtube.com/watch?v=${song.videoId}"
                                    runCatching {
                                        java.awt.Toolkit.getDefaultToolkit().systemClipboard
                                            .setContents(java.awt.datatransfer.StringSelection(link), null)
                                    }
                                    controller.showToast("Copied share link to clipboard.")
                                    controller.dismissSongMenu()
                                }
                            }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 4.dp)
                                    .height(0.5.dp)
                                    .background(dividerColor),
                            )

                            if (isCurrentSong && controller.nowPlayingOpen.collectAsState().value) {
                                val hideVolBar by DesktopSettings.hideVolumeBar.collectAsState()
                                val artOnly by DesktopSettings.albumArtOnlyMode.collectAsState()
                                PhoneStyleMenuRow(
                                    icon = if (hideVolBar) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    label = if (hideVolBar) "Show volume bar" else "Hide volume bar",
                                ) {
                                    controller.dismissSongMenu()
                                    DesktopSettings.setHideVolumeBar(!hideVolBar)
                                }
                                PhoneStyleMenuRow(
                                    icon = Icons.Rounded.Album,
                                    label = if (artOnly) "Show full controls" else "Album art & title only",
                                ) {
                                    controller.dismissSongMenu()
                                    DesktopSettings.setAlbumArtOnlyMode(!artOnly)
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 4.dp)
                                        .height(0.5.dp)
                                        .background(dividerColor),
                                )
                            }
                            if (isCurrentSong) {
                                PhoneStyleMenuRow(
                                    icon = if (preferMusicOnly) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                                    label = if (preferMusicOnly) "Convert to Video" else "Convert to Audio",
                                ) {
                                    controller.dismissSongMenu()
                                    controller.togglePreferAudioVideo()
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 4.dp)
                                        .height(0.5.dp)
                                        .background(dividerColor),
                                )
                            }

                            PhoneStyleMenuRow(Icons.Rounded.Radio, "Start radio") {
                                controller.dismissSongMenu()
                                controller.startRadioStation(song, "${song.title} Radio")
                            }
                            PhoneStyleMenuRow(Icons.Rounded.PlayArrow, "Play next") {
                                controller.playNextInQueue(song)
                                controller.dismissSongMenu()
                            }
                            PhoneStyleMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                                controller.addToQueue(song)
                                controller.dismissSongMenu()
                            }
                            PhoneStyleMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") {
                                controller.dismissSongMenu()
                                controller.songForPlaylistPicker.value = song
                            }
                            PhoneStyleMenuRow(Icons.Rounded.Download, "Download") {
                                controller.dismissSongMenu()
                                DesktopDownloadsStore.addDownload(song)
                                controller.showToast("Added \"${song.title}\" to Downloads")
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 4.dp)
                                    .height(0.5.dp)
                                    .background(dividerColor),
                            )
                            if (!song.albumId.isNullOrBlank()) {
                                PhoneStyleMenuRow(Icons.Rounded.Album, "Open album") {
                                    controller.dismissSongMenu()
                                    controller.openAlbum(song.albumId!!)
                                }
                            }
                            PhoneStyleMenuRow(Icons.Rounded.Person, "Open artist") {
                                controller.dismissSongMenu()
                                controller.openArtist(song.artistId, song.artist)
                            }
                            PhoneStyleMenuRow(Icons.Rounded.Info, "Song Info") {
                                controller.dismissSongMenu()
                                controller.showToast("${song.title} — ${song.artist}")
                            }
                            if (isCurrentSong) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 4.dp)
                                        .height(0.5.dp)
                                        .background(dividerColor),
                                )
                                PhoneStyleMenuRow(
                                    icon = Icons.Rounded.Timer,
                                    label = "Lyrics offset",
                                ) {
                                    controller.dismissSongMenu()
                                    controller.lyricsOffsetOpen.value = true
                                }
                                PhoneStyleMenuRow(
                                    icon = Icons.Rounded.Bedtime,
                                    label = "Sleep timer",
                                    trailingValue = sleepValueText,
                                ) {
                                    pickingSleepTimer = true
                                }
                                PhoneStyleMenuRow(
                                    icon = Icons.Rounded.GraphicEq,
                                    label = "Automix overview",
                                ) {
                                    controller.dismissSongMenu()
                                    controller.showToast("Smart AutoMix ${if (DesktopSettings.smartFadeEnabled.value) "enabled" else "disabled"}")
                                }
                                PhoneStyleMenuRow(
                                    icon = Icons.Rounded.ContentCopy,
                                    label = "Copy log",
                                ) {
                                    val logText = runCatching {
                                        "VetroWave Desktop | track=${song.title} - ${song.artist} | videoId=${song.videoId}"
                                    }.getOrDefault("VetroWave Desktop")
                                    runCatching {
                                        java.awt.Toolkit.getDefaultToolkit().systemClipboard
                                            .setContents(java.awt.datatransfer.StringSelection(logText), null)
                                    }
                                    controller.showToast("Copied log to clipboard.")
                                    controller.dismissSongMenu()
                                }
                            }
                        }
                    }

                    if (!pickingSleepTimer) {
                        Box(modifier = Modifier.matchParentSize()) {
                            MenuPopupScrollbar(
                                scrollState = menuScrollState,
                                dark = dark,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }
                }
                }
            }
            }
        }
    }

    if (showOutput) {
        val devices = remember { DesktopAudioEngine.availableOutputDevices() }
        val active by DesktopSettings.selectedOutputDevice.collectAsState()
        Dialog(onDismissRequest = { controller.showOutputPicker.value = false }) {
            val pickerDark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
            Surface(
                color = if (pickerDark) Color(0xFF161619) else Color(0xFFF6F6F8),
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.75.dp, if (pickerDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)),
            ) {
                Column(modifier = Modifier.padding(22.dp).width(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Windows Audio Output", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    ActionMenuRow(if (active == null) Icons.Rounded.Check else Icons.Rounded.VolumeUp, "System Default") {
                        controller.playerHost.selectAudioOutput(-1)
                        controller.showOutputPicker.value = false
                    }
                    Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        devices.forEachIndexed { idx, name ->
                            ActionMenuRow(if (active == name) Icons.Rounded.Check else Icons.Rounded.VolumeUp, name) {
                                controller.playerHost.selectAudioOutput(idx)
                                controller.showOutputPicker.value = false
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.PhoneStyleQuickAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun DesktopSleepTimerPopupContent(
    controller: DesktopAppController,
    sleepCountdown: String?,
    dividerColor: Color,
    onBack: () -> Unit,
) {
    val chosen by controller.sleepTimerMinutes.collectAsState()
    val afterTrack by controller.sleepTimerAfterTrack.collectAsState()
    val fadeOut by DesktopSettings.sleepTimerFadeOut.collectAsState()
    val presets = listOf(15, 30, 45, 60)
    val custom = chosen?.takeIf { it !in presets }
    var pickingCustom by remember { mutableStateOf(false) }

    fun formatSleepDuration(minutes: Int): String = if (minutes >= 60) {
        val h = minutes / 60
        val m = minutes % 60
        if (m == 0) "${h}h" else "${h}h ${m}m"
    } else {
        "$minutes min"
    }

    if (pickingCustom) {
        var customMinutes by remember { mutableIntStateOf(custom ?: 90) }
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 18.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { pickingCustom = false }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Pause playback after a while",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(0.5.dp).background(dividerColor))
            Text(
                text = formatSleepDuration(customMinutes),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = { customMinutes = (customMinutes - 5).coerceAtLeast(5) },
                    enabled = customMinutes > 5,
                    modifier = Modifier.size(32.dp),
                ) {
                    Text("−", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                }
                Slider(
                    value = ((customMinutes - 5) / 715f).coerceIn(0f, 1f),
                    onValueChange = { f ->
                        val raw = 5 + f * 715f
                        customMinutes = ((raw / 5f).roundToInt() * 5).coerceIn(5, 720)
                    },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { customMinutes = (customMinutes + 5).coerceAtMost(720) },
                    enabled = customMinutes < 720,
                    modifier = Modifier.size(32.dp),
                ) {
                    Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(0.5.dp).background(dividerColor))
            PhoneStyleMenuRow(
                icon = Icons.Rounded.Bedtime,
                label = "Start timer",
            ) {
                controller.startSleepTimer(customMinutes)
                onBack()
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sleep timer",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = when {
                        sleepCountdown != null -> "Pausing in $sleepCountdown"
                        afterTrack -> "Pausing after this song"
                        else -> "Pause playback after a while"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(0.5.dp).background(dividerColor))

        PhoneStyleMenuRow(
            icon = if (afterTrack) Icons.Rounded.Check else null,
            label = "After this song",
            iconTint = MaterialTheme.colorScheme.primary,
        ) {
            controller.startSleepTimerAfterTrack()
            onBack()
        }
        presets.forEach { minutes ->
            PhoneStyleMenuRow(
                icon = if (chosen == minutes) Icons.Rounded.Check else null,
                label = if (minutes == 60) "1 hour" else "$minutes minutes",
                iconTint = MaterialTheme.colorScheme.primary,
            ) {
                controller.startSleepTimer(minutes)
                onBack()
            }
        }
        PhoneStyleMenuRow(
            icon = if (custom != null) Icons.Rounded.Check else null,
            label = custom?.let { "Custom · ${formatSleepDuration(it)}" } ?: "Custom",
            iconTint = MaterialTheme.colorScheme.primary,
        ) {
            pickingCustom = true
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(0.5.dp).background(dividerColor))

        PhoneStyleMenuRow(
            icon = if (fadeOut) Icons.Rounded.Check else null,
            label = "Fade out before pausing",
            iconTint = MaterialTheme.colorScheme.primary,
        ) {
            DesktopSettings.setSleepTimerFadeOut(!fadeOut)
        }

        if (chosen != null || afterTrack) {
            PhoneStyleMenuRow(
                icon = Icons.Rounded.Close,
                label = "Turn off timer",
                iconTint = MaterialTheme.colorScheme.primary,
            ) {
                controller.cancelSleepTimer()
                onBack()
            }
        }
    }
}

@Composable
private fun PhoneStyleMenuRow(
    icon: ImageVector?,
    label: String,
    trailingValue: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .heightIn(min = 29.dp)
            .padding(horizontal = 11.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = iconTint)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailingValue.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActionMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Surface(
        color = if (hovered) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

@Composable
fun DesktopSearchDropdownOverlay(controller: DesktopAppController) {
    val open by controller.searchDropdownOpen.collectAsState()
    val anchor by controller.searchDropdownAnchor.collectAsState()
    val searchQuery by controller.searchQuery.collectAsState()
    val searchSuggestions by controller.searchSuggestions.collectAsState()
    val searchTypeahead by controller.searchTypeahead.collectAsState()
    val searchHistory by controller.searchHistory.collectAsState()

    val hasContent = (searchQuery.isNotBlank() && (searchSuggestions.isNotEmpty() || searchTypeahead.isNotEmpty())) ||
        (searchQuery.isBlank() && searchHistory.isNotEmpty())
    if (!open || !hasContent) return

    val density = LocalDensity.current
    val openScale = remember { Animatable(0.94f) }
    val openAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { openScale.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium)) }
        launch { openAlpha.animateTo(1f, tween(130)) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().zIndex(38f)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    controller.searchDropdownOpen.value = false
                },
        )
        val winW = with(density) { maxWidth.toPx() }.roundToInt().coerceAtLeast(320)
        val winH = with(density) { maxHeight.toPx() }.roundToInt().coerceAtLeast(320)
        val menuW = with(density) { 276.dp.toPx() }.roundToInt()
        val gapPx = with(density) { 6.dp.toPx() }.roundToInt()
        val a = anchor
        val x = if (a != null) a.left.roundToInt().coerceIn(8, (winW - menuW - 8).coerceAtLeast(8)) else 12
        val y = if (a != null) (a.bottom.roundToInt() + gapPx).coerceIn(8, (winH - 220).coerceAtLeast(8)) else 86
        val shape = RoundedCornerShape(22.dp)

        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(x, y) }
                    .width(276.dp)
                    .heightIn(max = 420.dp)
                    .graphicsLayer {
                        scaleX = openScale.value
                        scaleY = openScale.value
                        alpha = openAlpha.value
                        transformOrigin = TransformOrigin(0.15f, 0f)
                    }
                    .shadow(22.dp, shape, clip = false)
                    .desktopVetroGlass(
                        shape = shape,
                        tintColor = inWindowPopupGlassTint(),
                        border = liquidPopupBorder(),
                        blurRadius = 26.dp,
                    ),
            ) {
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = shape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            )
                            searchHistory.take(6).forEach { entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            controller.searchDropdownOpen.value = false
                                            controller.handleSearchHistoryClick(entry)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AsyncImage(
                                        model = entry.artworkUrl.artworkAt(100),
                                        contentDescription = entry.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(if (entry.entityType == com.music.bitchord.data.model.EntityType.ARTIST) 16.dp else 7.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (entry.subtitle.isNotBlank()) {
                                            Text(entry.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        } else {
                            searchSuggestions.take(4).forEach { suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            controller.searchDropdownOpen.value = false
                                            controller.submitSearch(suggestion)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (searchSuggestions.isNotEmpty() && searchTypeahead.isNotEmpty()) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            searchTypeahead.take(5).forEach { hit ->
                                when (hit) {
                                    is SearchResult.TopTrack -> {
                                        SidebarTypeaheadRow(
                                            artUrl = hit.song.thumbnailUrl,
                                            title = hit.song.title,
                                            subtitle = "Song · ${hit.song.artist}",
                                            circle = false,
                                        ) {
                                            controller.searchDropdownOpen.value = false
                                            controller.recordSearchTrack(hit.song)
                                            controller.playSong(hit.song)
                                        }
                                    }
                                    is SearchResult.Track -> {
                                        SidebarTypeaheadRow(
                                            artUrl = hit.song.thumbnailUrl,
                                            title = hit.song.title,
                                            subtitle = "Song · ${hit.song.artist}",
                                            circle = false,
                                        ) {
                                            controller.searchDropdownOpen.value = false
                                            controller.recordSearchTrack(hit.song)
                                            controller.playSong(hit.song)
                                        }
                                    }
                                    is SearchResult.Browse -> {
                                        val kind = when (hit.item.type) {
                                            BrowseType.ARTIST -> "Artist"
                                            BrowseType.ALBUM -> "Album"
                                            BrowseType.PLAYLIST -> "Playlist"
                                            BrowseType.OTHER -> "Collection"
                                        }
                                        val sub = listOfNotNull(kind, hit.item.subtitle.takeIf { it.isNotBlank() }).joinToString(" · ")
                                        SidebarTypeaheadRow(
                                            artUrl = hit.item.thumbnailUrl,
                                            title = hit.item.title,
                                            subtitle = sub,
                                            circle = hit.item.type == BrowseType.ARTIST,
                                        ) {
                                            controller.searchDropdownOpen.value = false
                                            controller.recordSearchEntity(hit.item)
                                            controller.openBrowseDetail(hit.item.browseId, hit.item.title, hit.item.subtitle, hit.item.thumbnailUrl, hit.item.type)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
