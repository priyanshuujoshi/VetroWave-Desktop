package me.priyanshu.vetrowave.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.music.bitchord.data.Http
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.settings.ArtworkStyle
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.GlassStyle
import com.music.bitchord.data.settings.SeekbarStyle
import com.music.bitchord.data.settings.VetroThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.priyanshu.vetrowave.desktop.audio.DesktopAudioEngine
import me.priyanshu.vetrowave.desktop.audio.DesktopPcmDsp
import me.priyanshu.vetrowave.desktop.state.DesktopAppController
import me.priyanshu.vetrowave.desktop.state.DesktopAppFont
import me.priyanshu.vetrowave.desktop.state.DesktopBarStyle
import me.priyanshu.vetrowave.desktop.state.DesktopIntegrationsStore
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import me.priyanshu.vetrowave.desktop.state.DesktopListenTogether
import me.priyanshu.vetrowave.desktop.state.DesktopPlayerLayout
import me.priyanshu.vetrowave.desktop.state.DesktopRoute
import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import me.priyanshu.vetrowave.desktop.state.DesktopThemeMode
import me.priyanshu.vetrowave.desktop.theme.DESKTOP_VETRO_THEMES
import me.priyanshu.vetrowave.desktop.theme.desktopSpec
import me.priyanshu.vetrowave.desktop.theme.generateDesktopLightThemeStops
import me.priyanshu.vetrowave.desktop.voice.assistant.DeskFeedbackPanel
import me.priyanshu.vetrowave.desktop.voice.assistant.DesktopVioSettingsSection
import okhttp3.Request
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.URI
import java.util.Locale

private enum class DesktopSettingsCategory(
    val title: String,
    val subtitle: String?,
    val icon: ImageVector,
    val keywords: String,
) {
    GENERAL(
        "Account & integrations",
        null,
        Icons.Rounded.Person,
        "account integrations profile avatar name listen as login sign in sign out google youtube premium audio spotify discord rich presence listenbrainz scrobbling import playlist link",
    ),
    LISTEN_TOGETHER(
        "Listen together",
        null,
        Icons.Rounded.Groups,
        "listen together jam party sync friends code host nickname server url relay max listeners create join",
    ),
    PLAYBACK(
        "Playback & audio",
        null,
        Icons.Rounded.PlayCircleOutline,
        "playback audio crossfade fade automix smart mix loudness normalization skip silence queue autoplay similar true shuffle repeat stream quality bitrate output device dac vetroperfect equalizer eq 10-band karaoke vocal reduction window close tray stop",
    ),
    SOURCES(
        "Lyrics & sources",
        null,
        Icons.Rounded.GraphicEq,
        "lyrics sources direct stream wifi broadband catalogue audio video word by word synced blur inactive lines timing offset provider priority drag reorder lrclib apple music",
    ),
    VIO_BETA(
        "Vio (Beta)",
        null,
        Icons.Rounded.AutoAwesome,
        "vio voice assistant beta wake word luna groq whisper api key hands free hotkey mic languages offline models tts",
    ),
    APPEARANCE(
        "Appearance",
        null,
        Icons.Rounded.Palette,
        "appearance theme mode light dark system color swatch accent follow artwork font custom theme studio rgb glass style liquid glass progressive top blur controller bar now playing layout artwork style seekbar seek bar hide lyrics preview hide player handle hide volume bar total duration full screen album cover background gradient animated cover art disable artist video artist signatures",
    ),
    PERFORMANCE(
        "Performance",
        null,
        Icons.Rounded.Speed,
        "performance reduce animations reduce dynamic blur disable blend effects mini player always on top taskbar thumbnail controls stats for nerds diagnostic",
    ),
    GENERAL_APP(
        "General",
        "Language, content, network",
        Icons.Rounded.Settings,
        "general language interface translation content explicit filter best part badges queue playback history spotify canvas artwork loops network metered connection guard http proxy host port",
    ),
    DOWNLOADS(
        "Downloads & storage",
        null,
        Icons.Rounded.Download,
        "downloads storage quality offline cache folder local music path add remove app data ~/.vetrowave",
    ),
    BACKUP_RESTORE(
        "Backup & restore",
        null,
        Icons.Rounded.Backup,
        "backup restore export import json clipboard clear search history clear saved last track reset",
    ),
    FEEDBACK(
        "Send feedback",
        null,
        Icons.Rounded.Email,
        "feedback send feedback bug report email crash logs vio support diagnostics",
    ),
    UPDATES(
        "Updates",
        null,
        Icons.Rounded.SystemUpdate,
        "updates version release github download changelog whats new",
    ),
}

// ---------- Shared Design System Helpers ----------

@Composable
private fun isSettingsDark(): Boolean =
    MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }

@Composable
private fun settingsCardBg(): Color =
    if (isSettingsDark()) Color.Black.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.70f)

@Composable
private fun settingsCardBorder(): Color =
    if (isSettingsDark()) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

@Composable
private fun settingsDividerColor(): Color =
    if (isSettingsDark()) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            letterSpacing = 0.75.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.padding(start = 6.dp, bottom = 7.dp).semantics { heading() },
    )
}

@Composable
private fun SettingsCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            SettingsSectionLabel(title)
        }
        Surface(
            color = settingsCardBg(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.65.dp, settingsCardBorder()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
private fun SettingsRowDivider(startInset: Int = 16) {
    HorizontalDivider(
        thickness = 0.6.dp,
        color = settingsDividerColor(),
        modifier = Modifier.padding(start = startInset.dp, end = 16.dp),
    )
}

@Composable
private fun SettingsCardRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = isSettingsDark()
    val bg by animateColorAsState(
        targetValue = if (hovered) {
            if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(120),
        label = "settingsCardRowHover",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg)
            .hoverable(interactionSource = interaction)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.padding(end = 14.dp).size(19.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f).padding(end = if (trailing != null) 14.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsCardRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = { onCheckedChange(!checked) },
        trailing = { VetroIosSwitch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    SettingsCardRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        onClick = onClick,
        trailing = {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
            )
        },
    )
}

@Composable
private fun SettingsPillButton(
    text: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val dark = isSettingsDark()
    if (primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (dark) Color.White else MaterialTheme.colorScheme.primary,
                contentColor = if (dark) Color(0xFF121214) else Color.White,
            ),
            modifier = Modifier.height(32.dp),
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    } else {
        Surface(
            color = if (dark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(0.65.dp, if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)),
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(enabled = enabled, onClick = onClick),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.45f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SettingsInlineTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val dark = isSettingsDark()
    val bg = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val edge = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.12f)
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.65.dp, edge),
        modifier = modifier.height(34.dp),
    ) {
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
            if (value.isEmpty()) {
                Text(
                    placeholder,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ---------- Root Settings Screen ----------

private data class DesktopSearchableSetting(
    val title: String,
    val subtitle: String,
    val category: DesktopSettingsCategory?,
    val icon: ImageVector,
    val keywords: String = "",
    val route: DesktopRoute? = null,
)

private val DESKTOP_SEARCHABLE_SETTINGS = listOf(
    // Account & integrations
    DesktopSearchableSetting("Listen as / Display name", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.Person, "profile avatar name"),
    DesktopSearchableSetting("YouTube Premium audio", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.AutoAwesome, "opus 256 kbps stream"),
    DesktopSearchableSetting("Spotify", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.GraphicEq, "connect sync playlists cookie sp_dc"),
    DesktopSearchableSetting("Discord status", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.Groups, "rich presence token"),
    DesktopSearchableSetting("ListenBrainz", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.Cloud, "scrobbling token"),
    DesktopSearchableSetting("Import playlist from link", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.Link, "spotify apple music youtube url"),
    DesktopSearchableSetting("Sign in / Sign out", "Account & integrations", DesktopSettingsCategory.GENERAL, Icons.Rounded.Person, "google account login logout"),
    // Listen together
    DesktopSearchableSetting("Party nickname", "Listen together", DesktopSettingsCategory.LISTEN_TOGETHER, Icons.Rounded.Person, "display name"),
    DesktopSearchableSetting("Max listeners", "Listen together", DesktopSettingsCategory.LISTEN_TOGETHER, Icons.Rounded.Groups, "create party devices"),
    DesktopSearchableSetting("Join party code", "Listen together", DesktopSettingsCategory.LISTEN_TOGETHER, Icons.Rounded.Link, "6-letter code"),
    DesktopSearchableSetting("Server URL (Advanced)", "Listen together", DesktopSettingsCategory.LISTEN_TOGETHER, Icons.Rounded.Tune, "custom relay server address"),
    // Phone connect & transfer
    DesktopSearchableSetting("Playback handoff", "Phone connect & transfer", null, Icons.Rounded.Smartphone, "switch phone pc lan pair ip", DesktopRoute.TRANSFER),
    DesktopSearchableSetting("Offline Wi-Fi file transfer", "Phone connect & transfer", null, Icons.Rounded.Wifi, "qr drop send receive mp3 flac", DesktopRoute.TRANSFER),
    // Playback & audio
    DesktopSearchableSetting("Crossfade", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.GraphicEq, "fade seconds transitions"),
    DesktopSearchableSetting("Smart AutoMix", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.AutoAwesome, "tempo blend transitions"),
    DesktopSearchableSetting("Normalize loudness", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.VolumeUp, "loudnessdb volume balance"),
    DesktopSearchableSetting("Skip silence", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.SkipNext, "trim intro outro"),
    DesktopSearchableSetting("Autoplay similar", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.QueueMusic, "radio queue"),
    DesktopSearchableSetting("True shuffle", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Shuffle, "deck no repeats"),
    DesktopSearchableSetting("Repeat mode", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Repeat, "off all one loop"),
    DesktopSearchableSetting("Stream quality", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Speed, "audio quality bitrate low medium high"),
    DesktopSearchableSetting("Output device", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Speaker, "speakers headphones dac windows audio"),
    DesktopSearchableSetting("VetroPerfect output", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Tune, "bit-exact lossless 48 khz dac"),
    DesktopSearchableSetting("Equalizer (10-band EQ)", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Equalizer, "frequency bands reset db"),
    DesktopSearchableSetting("Karaoke mode", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Mic, "vocal reduction mid-side"),
    DesktopSearchableSetting("When I close", "Playback & audio", DesktopSettingsCategory.PLAYBACK, Icons.Rounded.Window, "minimize system tray stop on exit"),
    // Lyrics & sources
    DesktopSearchableSetting("Prefer catalogue audio over video", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.MusicNote, "studio track music video"),
    DesktopSearchableSetting("Direct source stream", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.Wifi, "wi-fi broadband direct stream"),
    DesktopSearchableSetting("Word-by-word synced lyrics", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.Lyrics, "syllable timing"),
    DesktopSearchableSetting("Blur inactive lyric lines", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.BlurOn, "depth focus lyrics blur"),
    DesktopSearchableSetting("Lyrics sync timing offset", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.Schedule, "ms delay advance"),
    DesktopSearchableSetting("Lyrics provider priority", "Lyrics & sources", DesktopSettingsCategory.SOURCES, Icons.Rounded.FormatQuote, "drag reorder apple lrclib order"),
    // Vio (Beta)
    DesktopSearchableSetting("Vio wake word & setup", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.AutoAwesome, "luna calibration onboarding"),
    DesktopSearchableSetting("Press-to-talk hotkey", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.Tune, "custom shortcut ctrl alt v"),
    DesktopSearchableSetting("Microphone selection", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.Mic, "input capture device"),
    DesktopSearchableSetting("Languages I speak", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.Language, "english hindi spanish portuguese french"),
    DesktopSearchableSetting("API Keys (Groq, Gemini, OpenAI)", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.Settings, "byok whisper"),
    DesktopSearchableSetting("Offline Whisper models", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.Download, "local stt download"),
    DesktopSearchableSetting("Voice & TTS settings", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.VolumeUp, "gender speed natural voice pack"),
    DesktopSearchableSetting("Save last command WAV (debug)", "Vio (Beta)", DesktopSettingsCategory.VIO_BETA, Icons.Rounded.GraphicEq, "debug audio recording"),
    // Appearance
    DesktopSearchableSetting("Theme mode", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Brightness6, "dark light system"),
    DesktopSearchableSetting("Color theme", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Palette, "preset swatch amoled frost"),
    DesktopSearchableSetting("Accent colour", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.ColorLens, "highlight override swatch"),
    DesktopSearchableSetting("Follow artwork colours", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.AutoAwesome, "dynamic cover palette"),
    DesktopSearchableSetting("App font", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.TextFields, "typography font"),
    DesktopSearchableSetting("Custom Theme Studio", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Tune, "rgb sliders custom theme"),
    DesktopSearchableSetting("Glass style", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Layers, "frosted clear solid"),
    DesktopSearchableSetting("Liquid Glass", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Layers, "translucent bars popups"),
    DesktopSearchableSetting("Glass performance", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Speed, "lighter blur"),
    DesktopSearchableSetting("Progressive top blur", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.BlurOn, "top edge blur"),
    DesktopSearchableSetting("Controller bar style", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.PlayCircleOutline, "floating bottom top bar"),
    DesktopSearchableSetting("Now Playing layout", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Layers, "classic centered layout"),
    DesktopSearchableSetting("Artwork style", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Image, "immersive vinyl framed"),
    DesktopSearchableSetting("Seek bar style", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Tune, "standard waveform seekbar"),
    DesktopSearchableSetting("Hide lyrics preview", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Lyrics, "inline lyrics preview"),
    DesktopSearchableSetting("Hide player handle", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.DragHandle, "grab pill now playing"),
    DesktopSearchableSetting("Hide volume bar", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.VolumeUp, "minimal full player"),
    DesktopSearchableSetting("Show total duration", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Schedule, "remaining time length"),
    DesktopSearchableSetting("Full-screen album & playlist cover", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Image, "full bleed header"),
    DesktopSearchableSetting("Background gradient", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Gradient, "cover art gradient"),
    DesktopSearchableSetting("Animated cover art", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.AutoAwesome, "motion cover loops"),
    DesktopSearchableSetting("Disable artist video", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.VideocamOff, "static portraits"),
    DesktopSearchableSetting("Artist signatures", "Appearance", DesktopSettingsCategory.APPEARANCE, Icons.Rounded.Draw, "handwritten signature velixir url link api"),
    // Performance
    DesktopSearchableSetting("Reduce animations", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.Speed, "aura motion"),
    DesktopSearchableSetting("Reduce dynamic blur", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.BlurOn, "flat lyrics text"),
    DesktopSearchableSetting("Disable blend effects", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.Layers, "backdrop blending"),
    DesktopSearchableSetting("Floating Mini Player always on top", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.Window, "pip window"),
    DesktopSearchableSetting("Windows taskbar thumbnail controls", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.PlayCircleOutline, "like prev play next hover"),
    DesktopSearchableSetting("Show Stats for Nerds", "Performance", DesktopSettingsCategory.PERFORMANCE, Icons.Rounded.Tune, "codec sample rate videoid"),
    // General
    DesktopSearchableSetting("Interface language", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.Language, "locale english hindi spanish"),
    DesktopSearchableSetting("Default lyrics translation", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.Translate, "translate lyrics"),
    DesktopSearchableSetting("Filter explicit tracks", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.VisibilityOff, "restrictions explicit"),
    DesktopSearchableSetting("Highlight track best part badges", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.AutoAwesome, "chorus replay"),
    DesktopSearchableSetting("Keep queue & playback history", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.History, "history tab"),
    DesktopSearchableSetting("Animated Canvas artwork loops", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.Image, "spotify canvas"),
    DesktopSearchableSetting("Metered connection guard", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.NetworkCheck, "hotspot data saver"),
    DesktopSearchableSetting("Custom HTTP proxy", "General", DesktopSettingsCategory.GENERAL_APP, Icons.Rounded.Wifi, "proxy host port"),
    // Downloads & storage
    DesktopSearchableSetting("Download quality", "Downloads & storage", DesktopSettingsCategory.DOWNLOADS, Icons.Rounded.Download, "offline cache bitrate"),
    DesktopSearchableSetting("Storage location", "Downloads & storage", DesktopSettingsCategory.DOWNLOADS, Icons.Rounded.Storage, "open folder"),
    DesktopSearchableSetting("Local music folders", "Downloads & storage", DesktopSettingsCategory.DOWNLOADS, Icons.Rounded.Folder, "add remove music path"),
    DesktopSearchableSetting("App data folder", "Downloads & storage", DesktopSettingsCategory.DOWNLOADS, Icons.Rounded.FolderOpen, "~/.vetrowave"),
    // Backup & restore
    DesktopSearchableSetting("Export settings JSON", "Backup & restore", DesktopSettingsCategory.BACKUP_RESTORE, Icons.Rounded.Backup, "backup clipboard"),
    DesktopSearchableSetting("Restore from clipboard JSON", "Backup & restore", DesktopSettingsCategory.BACKUP_RESTORE, Icons.Rounded.Restore, "import settings"),
    DesktopSearchableSetting("Clear search history", "Backup & restore", DesktopSettingsCategory.BACKUP_RESTORE, Icons.Rounded.History, "remove recent searches"),
    DesktopSearchableSetting("Clear saved last track", "Backup & restore", DesktopSettingsCategory.BACKUP_RESTORE, Icons.Rounded.Delete, "reset session"),
    // Feedback & updates
    DesktopSearchableSetting("Send feedback", "Help", DesktopSettingsCategory.FEEDBACK, Icons.Rounded.Email, "bug report crash logs vio email"),
    DesktopSearchableSetting("Check for updates", "Updates", DesktopSettingsCategory.UPDATES, Icons.Rounded.SystemUpdate, "version github release whats new"),
)

@Composable
fun DesktopSettingsScreen(controller: DesktopAppController) {
    var activeCategory by remember { mutableStateOf<DesktopSettingsCategory?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val requestedKey by controller.requestedSettingsCategory.collectAsState()

    LaunchedEffect(requestedKey) {
        val key = requestedKey
        if (!key.isNullOrBlank()) {
            activeCategory = when (key) {
                "CONTENT_PREFERENCES", "NETWORK", "LANGUAGE" -> DesktopSettingsCategory.GENERAL_APP
                "LOCAL_MUSIC" -> DesktopSettingsCategory.DOWNLOADS
                "MISCELLANEOUS" -> DesktopSettingsCategory.PERFORMANCE
                else -> runCatching { DesktopSettingsCategory.valueOf(key) }.getOrNull()
            }
            controller.requestedSettingsCategory.value = null
        }
    }

    AnimatedContent(
        targetState = activeCategory,
        transitionSpec = {
            if (targetState != null && initialState == null) {
                (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 6 } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 10 } + fadeOut(tween(150)))
            } else {
                (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 8 } + fadeIn(tween(220)))
                    .togetherWith(slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 6 } + fadeOut(tween(150)))
            }
        },
        label = "settingsCategoryTransition",
        modifier = Modifier.fillMaxSize(),
    ) { cat ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 124.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (cat == null) {
                    val uiLang = DesktopL10n.activeLang()
                    Text(
                        text = DesktopL10n.t(uiLang, "nav_settings"),
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    SettingsHeaderSearchBox(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                    )

                    val q = searchQuery.trim().lowercase()
                    if (q.isNotBlank()) {
                        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
                        val matchedPages = DesktopSettingsCategory.entries.filter { cat ->
                            val hay = "${cat.title} ${cat.subtitle.orEmpty()}".lowercase()
                            tokens.all { hay.contains(it) }
                        }
                        val matchedSubSettings = DESKTOP_SEARCHABLE_SETTINGS.filter { item ->
                            val hay = "${item.title} ${item.subtitle} ${item.keywords}".lowercase()
                            tokens.all { hay.contains(it) }
                        }
                        if (matchedPages.isEmpty() && matchedSubSettings.isEmpty()) {
                            Text(
                                text = "No settings match \"$searchQuery\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            if (matchedPages.isNotEmpty()) {
                                SettingsCard("PAGES") {
                                    matchedPages.forEachIndexed { idx, category ->
                                        if (idx > 0) SettingsRowDivider(startInset = 49)
                                        SettingsNavRow(
                                            title = category.title,
                                            subtitle = category.subtitle,
                                            icon = category.icon,
                                            onClick = { activeCategory = category },
                                        )
                                    }
                                }
                            }
                            if (matchedSubSettings.isNotEmpty()) {
                                SettingsCard("SETTINGS") {
                                    matchedSubSettings.forEachIndexed { idx, item ->
                                        if (idx > 0) SettingsRowDivider(startInset = 49)
                                        SettingsNavRow(
                                            title = item.title,
                                            subtitle = item.subtitle,
                                            icon = item.icon,
                                            onClick = {
                                                if (item.route != null) controller.navigate(item.route)
                                                else if (item.category != null) activeCategory = item.category
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        SettingsCard("ACCOUNT & SOCIAL") {
                            SettingsNavRow("Account & integrations", "Google, Spotify, Discord & ListenBrainz", icon = Icons.Rounded.Person) { activeCategory = DesktopSettingsCategory.GENERAL }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Listen together", "Synced music parties with friends", icon = Icons.Rounded.Groups) { activeCategory = DesktopSettingsCategory.LISTEN_TOGETHER }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Phone connect & transfer", "Handoff & offline Wi-Fi file drop", icon = Icons.Rounded.Smartphone) { controller.navigate(DesktopRoute.TRANSFER) }
                        }

                        SettingsCard("PLAYBACK") {
                            SettingsNavRow("Playback & audio", "Crossfade, queue, quality & equalizer", icon = Icons.Rounded.PlayCircleOutline) { activeCategory = DesktopSettingsCategory.PLAYBACK }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Lyrics & sources", "Sync, stream quality & provider order", icon = Icons.Rounded.GraphicEq) { activeCategory = DesktopSettingsCategory.SOURCES }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Vio (Beta)", "Voice assistant, hotkey & offline speech", icon = Icons.Rounded.AutoAwesome) { activeCategory = DesktopSettingsCategory.VIO_BETA }
                        }

                        SettingsCard("APP") {
                            SettingsNavRow("Appearance", "Themes, glass, font & player style", icon = Icons.Rounded.Palette) { activeCategory = DesktopSettingsCategory.APPEARANCE }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Performance", "Animations, blur, mini player & taskbar", icon = Icons.Rounded.Speed) { activeCategory = DesktopSettingsCategory.PERFORMANCE }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("General", "Language, content & network", icon = Icons.Rounded.Settings) { activeCategory = DesktopSettingsCategory.GENERAL_APP }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Downloads & storage", "Quality, local folders & app data", icon = Icons.Rounded.Download) { activeCategory = DesktopSettingsCategory.DOWNLOADS }
                        }

                        SettingsCard("HELP") {
                            SettingsNavRow("Backup & restore", "Export, restore & clear saved data", icon = Icons.Rounded.Backup) { activeCategory = DesktopSettingsCategory.BACKUP_RESTORE }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow(
                                DesktopL10n.t(uiLang, "cat_feedback").takeIf { it != "cat_feedback" } ?: "Send feedback",
                                "Report bugs with Vio & crash logs",
                                icon = Icons.Rounded.Email,
                            ) {
                                activeCategory = DesktopSettingsCategory.FEEDBACK
                            }
                            SettingsRowDivider(startInset = 49)
                            SettingsNavRow("Updates", "Version info & GitHub releases", icon = Icons.Rounded.SystemUpdate) { activeCategory = DesktopSettingsCategory.UPDATES }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "VetroWave Desktop · GPL-3.0",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Website",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("https://vetrowave.pages.dev") },
                            )
                            Text(
                                text = "GitHub",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("https://github.com/priyanshuujoshi/VetroWave-Desktop") },
                            )
                            Text(
                                text = "Reddit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("https://www.reddit.com/user/zeusliveff/") },
                            )
                            Text(
                                text = "X",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("https://x.com/Priyanshu210808") },
                            )
                            Text(
                                text = "Email",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("mailto:zeusliveff@gmail.com") },
                            )
                            Text(
                                text = "Releases",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { openBrowserUrl("https://github.com/priyanshuujoshi/VetroWave-Desktop/releases") },
                            )
                            Text(
                                text = "Setup",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { DesktopSettings.setOnboardingComplete(false) },
                            )
                        }
                        Text(
                            text = "Not affiliated with Google, YouTube, or Apple.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                } else {
                    val backInteraction = remember { MutableInteractionSource() }
                    val backHovered by backInteraction.collectIsHoveredAsState()
                    val backTint by animateColorAsState(
                        targetValue = if (backHovered) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(150),
                        label = "settingsBackTint",
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = { activeCategory = null },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Settings",
                                tint = backTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = cat.title,
                            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    when (cat) {
                        DesktopSettingsCategory.GENERAL -> AccountAndIntegrationsSection(controller)
                        DesktopSettingsCategory.LISTEN_TOGETHER -> ListenTogetherSettingsSection(controller)
                        DesktopSettingsCategory.PLAYBACK -> PlaybackSettingsSection(controller)
                        DesktopSettingsCategory.SOURCES -> LyricsAndSourcesSection(controller)
                        DesktopSettingsCategory.VIO_BETA -> DesktopVioSettingsSection(
                            controller = controller.vioController,
                            onSettingsMutated = { controller.vioController.syncFromSettings() },
                        )
                        DesktopSettingsCategory.APPEARANCE -> AppearanceSettingsSection(controller)
                        DesktopSettingsCategory.PERFORMANCE -> PerformanceSettingsSection()
                        DesktopSettingsCategory.GENERAL_APP -> GeneralAppSettingsSection(controller)
                        DesktopSettingsCategory.DOWNLOADS -> DownloadsAndStorageSection(controller)
                        DesktopSettingsCategory.BACKUP_RESTORE -> BackupRestoreSection(controller)
                        DesktopSettingsCategory.FEEDBACK -> DeskFeedbackPanel()
                        DesktopSettingsCategory.UPDATES -> UpdatesAboutSection(controller)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHeaderSearchBox(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val dark = isSettingsDark()
    Surface(
        color = if (dark) Color(0xFF161618) else Color(0xFFEEF1F6),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.65.dp, settingsCardBorder()),
        modifier = modifier.height(40.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text("Search settings", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp).clickable { onQueryChange("") },
                )
            }
        }
    }
}

// ---------- Account & Integrations ----------

@Composable
private fun AccountAndIntegrationsSection(controller: DesktopAppController) {
    val userName by DesktopSettings.userName.collectAsState()
    val signedIn by controller.signedIn.collectAsState()
    val account by controller.account.collectAsState()
    val ytPremiumAudio by DesktopSettings.youtubePremiumAudio.collectAsState()
    val spotifyConnected by DesktopIntegrationsStore.spotifyConnected.collectAsState()
    val spotifyConnecting by controller.spotifyConnectInProgress.collectAsState()
    val spotifyStatus by controller.spotifyConnectStatus.collectAsState()
    val spotifyPlaylistsState by controller.spotifyPlaylistsState.collectAsState()
    val importedPlaylists by DesktopIntegrationsStore.importedPlaylists.collectAsState()
    val lbEnabled by DesktopIntegrationsStore.listenBrainzEnabled.collectAsState()
    val lbToken by DesktopIntegrationsStore.listenBrainzToken.collectAsState()
    val discordEnabled by DesktopIntegrationsStore.discordRpcEnabled.collectAsState()
    val discordToken by DesktopIntegrationsStore.discordToken.collectAsState()

    var showNameDialog by remember { mutableStateOf(false) }
    var showSpotifyDialog by remember { mutableStateOf(false) }
    var showDiscordDialog by remember { mutableStateOf(false) }
    var showLbDialog by remember { mutableStateOf(false) }
    var nameField by remember(userName) { mutableStateOf(userName) }
    var spdcField by remember { mutableStateOf("") }
    var lbTokenField by remember(lbToken) { mutableStateOf(lbToken) }
    var discordField by remember(discordToken) { mutableStateOf(discordToken) }

    val displayTitle = if (signedIn) (account?.name ?: userName.ifBlank { "YouTube Music User" }) else (userName.ifBlank { "Guest" })
    val displaySub = if (signedIn) account?.email.orEmpty().ifBlank { "Google account synced" } else "Sign in with Google to sync your library"

    // Header card: avatar, name, Listen as dropdown, Sign out/in
    SettingsCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    displayTitle.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    displayTitle,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    displaySub,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            VetroDropdown(
                selected = "Listen as: $displayTitle",
                options = listOf("Listen as: $displayTitle", "Edit display name..."),
                labelFor = { it },
                onSelect = { opt ->
                    if (opt == "Edit display name...") showNameDialog = true
                },
            )
            SettingsPillButton(
                text = if (signedIn) "Sign out" else "Sign in",
                onClick = { if (signedIn) controller.signOut() else controller.signInDialogOpen.value = true },
            )
        }
    }

    SettingsCard("YOUTUBE MUSIC") {
        SettingsToggleRow(
            title = "Premium audio",
            subtitle = "I have Premium: higher-quality ~256 kbps Opus stream",
            icon = Icons.Rounded.AutoAwesome,
            checked = ytPremiumAudio,
            onCheckedChange = { DesktopSettings.setYoutubePremiumAudio(it) },
        )
    }

    SettingsCard("CONNECTED SERVICES") {
        SettingsCardRow(
            title = "Spotify",
            subtitle = spotifyStatus ?: if (spotifyConnected) {
                val count = (spotifyPlaylistsState as? UiState.Success)?.data?.size ?: 0
                if (count > 0) "Connected · $count playlists" else "Connected"
            } else {
                "Not connected"
            },
            icon = Icons.Rounded.GraphicEq,
            trailing = {
                SettingsPillButton(
                    text = if (spotifyConnected) "Manage" else "Connect",
                    onClick = { showSpotifyDialog = true },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Discord status",
            subtitle = when {
                discordToken.isBlank() -> "Show what you're playing"
                !discordEnabled -> "Connected · presence off"
                else -> "Sharing listens on Discord"
            },
            icon = Icons.Rounded.Groups,
            trailing = {
                SettingsPillButton(
                    text = if (discordToken.isBlank()) "Connect" else "Manage",
                    onClick = { showDiscordDialog = true },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "ListenBrainz",
            subtitle = if (lbEnabled && lbToken.isNotBlank()) "Scrobbling active" else "Enter a token to enable",
            icon = Icons.Rounded.Cloud,
            checked = lbEnabled,
            onCheckedChange = {
                if (it && lbToken.isBlank()) showLbDialog = true
                else DesktopIntegrationsStore.setListenBrainz(it, lbToken)
            },
        )
    }

    SettingsCard("LIBRARY") {
        SettingsCardRow(
            title = "Import playlist from link",
            subtitle = if (importedPlaylists.isNotEmpty()) "${importedPlaylists.size} imported · Spotify, Apple Music or YouTube Music"
            else "Spotify, Apple Music or YouTube Music",
            icon = Icons.Rounded.Link,
            trailing = {
                SettingsPillButton("Import") { controller.importPlaylistDialogOpen.value = true }
            },
        )
    }

    if (showNameDialog) {
        Dialog(onDismissRequest = { showNameDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = settingsCardBg(),
                border = BorderStroke(0.75.dp, settingsCardBorder()),
                modifier = Modifier.width(400.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Display name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = nameField,
                        onValueChange = { nameField = it },
                        singleLine = true,
                        label = { Text("Listen as") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showNameDialog = false }) { Text("Cancel") }
                        SettingsPillButton("Save", primary = true, onClick = {
                            DesktopSettings.setUserName(nameField)
                            controller.showToast("Updated display name.")
                            showNameDialog = false
                        })
                    }
                }
            }
        }
    }

    if (showSpotifyDialog) {
        Dialog(onDismissRequest = { showSpotifyDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = settingsCardBg(),
                border = BorderStroke(0.75.dp, settingsCardBorder()),
                modifier = Modifier.width(440.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Spotify", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (spotifyConnected) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsPillButton("Sync Playlists") { controller.loadSpotifyPlaylists() }
                            SettingsPillButton("Disconnect") {
                                controller.disconnectSpotify()
                                showSpotifyDialog = false
                            }
                        }
                    } else {
                        SettingsPillButton(
                            text = if (spotifyConnecting) "Connecting..." else "Connect Spotify",
                            primary = true,
                            enabled = !spotifyConnecting,
                            onClick = { controller.connectSpotify() },
                        )
                        OutlinedTextField(
                            value = spdcField,
                            onValueChange = { spdcField = it },
                            singleLine = true,
                            label = { Text("Or paste sp_dc cookie") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            SettingsPillButton("Save Cookie", enabled = spdcField.isNotBlank()) {
                                controller.connectSpotifyManualCookie(spdcField)
                                showSpotifyDialog = false
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showSpotifyDialog = false }) { Text("Close") }
                    }
                }
            }
        }
    }

    if (showDiscordDialog) {
        Dialog(onDismissRequest = { showDiscordDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = settingsCardBg(),
                border = BorderStroke(0.75.dp, settingsCardBorder()),
                modifier = Modifier.width(440.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Discord Rich Presence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = discordField,
                        onValueChange = { discordField = it },
                        singleLine = true,
                        label = { Text("Discord Token") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Enable Rich Presence", style = MaterialTheme.typography.bodyMedium)
                        VetroIosSwitch(checked = discordEnabled, onCheckedChange = { DesktopIntegrationsStore.setDiscord(it, discordField) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showDiscordDialog = false }) { Text("Close") }
                        SettingsPillButton("Save", primary = true) {
                            DesktopIntegrationsStore.setDiscord(discordField.isNotBlank(), discordField)
                            controller.showToast("Saved Discord Rich Presence token.")
                            showDiscordDialog = false
                        }
                    }
                }
            }
        }
    }

    if (showLbDialog) {
        Dialog(onDismissRequest = { showLbDialog = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = settingsCardBg(),
                border = BorderStroke(0.75.dp, settingsCardBorder()),
                modifier = Modifier.width(440.dp),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ListenBrainz", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = lbTokenField,
                        onValueChange = { lbTokenField = it },
                        singleLine = true,
                        label = { Text("ListenBrainz User Token") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { showLbDialog = false }) { Text("Cancel") }
                        SettingsPillButton("Save", primary = true) {
                            DesktopIntegrationsStore.setListenBrainz(lbTokenField.isNotBlank(), lbTokenField)
                            controller.showToast("Saved ListenBrainz scrobbling configuration.")
                            showLbDialog = false
                        }
                    }
                }
            }
        }
    }
}

// ---------- Listen Together ----------

@Composable
private fun ListenTogetherSettingsSection(controller: DesktopAppController) {
    val scope = rememberCoroutineScope()
    val partyState by DesktopListenTogether.state.collectAsState()
    val health by DesktopListenTogether.serverHealth.collectAsState()
    val activity by DesktopListenTogether.activity.collectAsState()
    val savedNick by DesktopIntegrationsStore.listenTogetherNickname.collectAsState()
    val savedServer by DesktopIntegrationsStore.listenTogetherServerUrl.collectAsState()
    val account by controller.account.collectAsState()
    val userName by DesktopSettings.userName.collectAsState()

    var nickname by remember(savedNick, account, userName) {
        mutableStateOf(savedNick.ifBlank { account?.name ?: userName }.ifBlank { "VetroWave User" })
    }
    var joinCode by remember { mutableStateOf("") }
    var serverUrl by remember(savedServer) { mutableStateOf(savedServer) }
    var maxMembers by remember { mutableStateOf(5) }
    var busy by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        DesktopListenTogether.probeHealth()
    }

    SettingsCard("YOUR PARTY") {
        SettingsCardRow(
            title = "Nickname",
            icon = Icons.Rounded.Person,
            trailing = {
                SettingsInlineTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    placeholder = "Display name",
                    modifier = Modifier.width(200.dp),
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Server",
            icon = Icons.Rounded.Cloud,
            subtitle = when (health) {
                DesktopListenTogether.ServerHealth.ONLINE -> "Online · ready to jam"
                DesktopListenTogether.ServerHealth.CHECKING -> "Checking server..."
                DesktopListenTogether.ServerHealth.OFFLINE -> "Offline or unreachable"
                DesktopListenTogether.ServerHealth.UNKNOWN -> "Tap Retry to check server"
            },
            trailing = {
                SettingsPillButton("Retry") {
                    DesktopIntegrationsStore.setListenTogetherConfig(serverUrl, nickname)
                    DesktopListenTogether.probeHealth()
                }
            },
        )
    }

    if (!partyState.inParty) {
        SettingsCard("START A PARTY") {
            SettingsCardRow(
                title = "Max listeners",
                icon = Icons.Rounded.Groups,
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        VetroDropdown(
                            selected = maxMembers,
                            options = (2..10).toList(),
                            labelFor = { "$it devices" },
                            onSelect = { maxMembers = it },
                        )
                        SettingsPillButton(
                            text = if (busy) "Starting..." else "Create party",
                            primary = true,
                            enabled = !busy,
                            onClick = {
                                busy = true
                                DesktopIntegrationsStore.setListenTogetherConfig(serverUrl, nickname)
                                scope.launch {
                                    DesktopListenTogether.createParty(nickname, account?.thumbnailUrl, maxMembers)
                                        .onSuccess { code ->
                                            controller.showToast("Started Listen Together party: $code")
                                            controller.currentSong.value?.let {
                                                DesktopListenTogether.setTrack(it, controller.audioEngine.playbackPosition.positionMs, controller.audioEngine.isPlaying.value)
                                            }
                                        }
                                        .onFailure { controller.showToast(it.message ?: "Failed to create party") }
                                    busy = false
                                }
                            },
                        )
                    }
                },
            )
        }

        SettingsCard("JOIN A PARTY") {
            SettingsCardRow(
                title = "Party code",
                icon = Icons.Rounded.Link,
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SettingsInlineTextField(
                            value = joinCode,
                            onValueChange = { joinCode = it.uppercase().take(6) },
                            placeholder = "6-letter code",
                            modifier = Modifier.width(150.dp),
                        )
                        SettingsPillButton(
                            text = "Join",
                            enabled = !busy && joinCode.length == 6,
                            onClick = {
                                busy = true
                                DesktopIntegrationsStore.setListenTogetherConfig(serverUrl, nickname)
                                scope.launch {
                                    DesktopListenTogether.joinParty(joinCode, nickname, account?.thumbnailUrl)
                                        .onSuccess { code -> controller.showToast("Joined party $code!") }
                                        .onFailure { controller.showToast(it.message ?: "Could not join party") }
                                    busy = false
                                }
                            },
                        )
                    }
                },
            )
            partyState.error?.let { err ->
                Text(
                    err,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    } else {
        SettingsCard("ACTIVE PARTY · ${partyState.code}") {
            SettingsCardRow(
                title = "${partyState.code} · ${partyState.connection.name} (${partyState.roundTripMs} ms)",
                subtitle = partyState.playback.track?.let { "Playing: ${it.title} · ${it.artist}" } ?: "Play any song to broadcast",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsPillButton("Copy") {
                            val c = partyState.code.orEmpty()
                            runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(c), null) }
                            controller.showToast("Copied party code $c")
                        }
                        SettingsPillButton("Leave") { scope.launch { DesktopListenTogether.leaveParty() } }
                    }
                },
            )
            if (partyState.you?.isHost == true) {
                SettingsRowDivider()
                SettingsToggleRow(
                    title = "Host-only playback control",
                    subtitle = "Only you can play, pause, seek, and skip",
                    checked = partyState.hostOnlyControl,
                    onCheckedChange = { DesktopListenTogether.setHostOnlyControl(it) },
                )
            }
            SettingsRowDivider()
            partyState.members.forEachIndexed { idx, member ->
                if (idx > 0) SettingsRowDivider()
                SettingsCardRow(
                    title = buildString {
                        append(member.displayName.ifBlank { "Listener" })
                        if (member.isHost) append(" (Host)")
                        if (member.memberId == partyState.you?.memberId) append(" · You")
                    },
                    trailing = {
                        Text(
                            if (member.connected) "Live" else "Reconnecting",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (member.connected) Color(0xFF4ADE80) else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }
            if (activity.isNotEmpty()) {
                SettingsRowDivider()
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Recent activity", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    activity.take(5).forEach { act ->
                        Text("${act.by}: ${act.action} ${act.detail}".trim(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }

    SettingsCard {
        SettingsCardRow(
            title = "Advanced",
            subtitle = "Custom server address",
            icon = Icons.Rounded.Tune,
            onClick = { showAdvanced = !showAdvanced },
            trailing = {
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).rotate(if (showAdvanced) 180f else 0f),
                )
            },
        )
        AnimatedVisibility(visible = showAdvanced) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRowDivider()
                SettingsCardRow(
                    title = "Server URL",
                    subtitle = "Blank uses default VetroWave relay",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsInlineTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                placeholder = "https://...",
                                modifier = Modifier.width(200.dp),
                            )
                            SettingsPillButton("Save") {
                                DesktopIntegrationsStore.setListenTogetherConfig(serverUrl, nickname)
                                DesktopListenTogether.probeHealth()
                                controller.showToast("Saved server address.")
                            }
                        }
                    },
                )
            }
        }
    }
}

// ---------- Playback & Audio ----------

@Composable
private fun PlaybackSettingsSection(controller: DesktopAppController) {
    val crossfadeSec by DesktopSettings.crossfadeSeconds.collectAsState()
    val smartFade by DesktopSettings.smartFadeEnabled.collectAsState()
    val normalizeLoudness by DesktopSettings.normalizeLoudness.collectAsState()
    val skipSilence by DesktopSettings.skipSilence.collectAsState()
    val autoplay by DesktopSettings.autoplay.collectAsState()
    val shuffle by DesktopSettings.shuffleEnabled.collectAsState()
    val repeatMode by DesktopSettings.repeatMode.collectAsState()
    val quality by DesktopSettings.audioQuality.collectAsState()
    val selectedDevice by DesktopSettings.selectedOutputDevice.collectAsState()
    val vetroPerfect by DesktopSettings.vetroPerfectOutput.collectAsState()
    val eqEnabled by DesktopSettings.eqEnabled.collectAsState()
    val eqBands by DesktopSettings.eqBandsDb.collectAsState()
    val karaokeOn by DesktopSettings.karaokeEnabled.collectAsState()
    val karaokeAmt by DesktopSettings.karaokeVocalReduction.collectAsState()
    val minimizeToTray by DesktopSettings.minimizeToTray.collectAsState()
    val stopOnExit by DesktopSettings.stopOnExit.collectAsState()

    SettingsCard("TRANSITIONS") {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), modifier = Modifier.padding(end = 14.dp).size(19.dp))
                Text("Crossfade", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VetroSlider(
                    value = crossfadeSec.toFloat(),
                    onValueChange = { DesktopSettings.setCrossfadeSeconds(it.toInt()) },
                    valueRange = 0f..12f,
                    modifier = Modifier.width(200.dp),
                )
                Text("${crossfadeSec}s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(26.dp))
            }
        }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Smart AutoMix", "Blend tempos & energy smoothly between songs", icon = Icons.Rounded.AutoAwesome, checked = smartFade) { DesktopSettings.setSmartFadeEnabled(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Normalize loudness", "Keep volume consistent across tracks", icon = Icons.Rounded.VolumeUp, checked = normalizeLoudness) { DesktopSettings.setNormalizeLoudness(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Skip silence", "Trim quiet intros and outros automatically", icon = Icons.Rounded.SkipNext, checked = skipSilence) { DesktopSettings.setSkipSilence(it) }
    }

    SettingsCard("QUEUE") {
        SettingsToggleRow("Autoplay similar", "Continue playing radio music when queue ends", icon = Icons.Rounded.QueueMusic, checked = autoplay) { DesktopSettings.setAutoplay(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("True shuffle", "Play every track once before reshuffling", icon = Icons.Rounded.Shuffle, checked = shuffle) { DesktopSettings.setShuffleEnabled(it) }
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Repeat",
            subtitle = "Loop off, entire queue, or current track",
            icon = Icons.Rounded.Repeat,
            trailing = {
                val options = listOf(0 to "Off", 1 to "All", 2 to "One")
                VetroCompactSegmentedPill(
                    selected = options.firstOrNull { it.first == repeatMode } ?: options.first(),
                    options = options,
                    labelFor = { it.second },
                    onSelect = { DesktopSettings.setRepeatMode(it.first) },
                )
            },
        )
    }

    SettingsCard("AUDIO OUTPUT") {
        SettingsCardRow(
            title = "Stream quality",
            subtitle = "Preferred audio bitrate for playback",
            icon = Icons.Rounded.Speed,
            trailing = {
                val qualityOptions = listOf(
                    AudioQuality.LOW to "Low",
                    AudioQuality.MEDIUM to "Medium",
                    AudioQuality.HIGH to "High",
                )
                VetroCompactSegmentedPill(
                    selected = qualityOptions.firstOrNull { it.first == quality } ?: qualityOptions.last(),
                    options = qualityOptions,
                    labelFor = { it.second },
                    onSelect = { DesktopSettings.setAudioQuality(it.first) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Output device",
            subtitle = "Choose speakers, headphones, or DAC",
            icon = Icons.Rounded.Speaker,
            trailing = {
                val devices = remember { listOf<String?>(null) + DesktopAudioEngine.availableOutputDevices() }
                VetroDropdown(
                    selected = if (selectedDevice in devices) selectedDevice else null,
                    options = devices,
                    labelFor = { it ?: "System default" },
                    onSelect = { dev ->
                        DesktopSettings.setSelectedOutputDevice(dev)
                        controller.showToast("Audio output: ${dev ?: "System default"}")
                    },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("VetroPerfect output", "Bit-exact 48 kHz PCM output to your DAC", icon = Icons.Rounded.Tune, checked = vetroPerfect) { DesktopSettings.setVetroPerfectOutput(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Equalizer", "Real-time 10-band frequency shaping", icon = Icons.Rounded.Equalizer, checked = eqEnabled) { DesktopSettings.setEqEnabled(it) }
        AnimatedVisibility(visible = eqEnabled) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRowDivider(startInset = 49)
                val labels = DesktopPcmDsp.BAND_LABELS
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("10-band equalizer", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Reset",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { DesktopSettings.setEqBands(List(10) { 0f }) },
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        labels.forEachIndexed { idx, label ->
                            val db = eqBands.getOrElse(idx) { 0f }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                Text("${db.toInt()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Karaoke mode", "Reduce vocals in real time while keeping music", icon = Icons.Rounded.Mic, checked = karaokeOn) { DesktopSettings.setKaraokeEnabled(it) }
        AnimatedVisibility(visible = karaokeOn) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRowDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Vocal reduction", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        VetroSlider(
                            value = karaokeAmt,
                            onValueChange = { DesktopSettings.setKaraokeVocalReduction(it) },
                            valueRange = 0f..1f,
                            modifier = Modifier.width(180.dp),
                        )
                        Text("${(karaokeAmt * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(38.dp))
                    }
                }
            }
        }
    }

    SettingsCard("WINDOW") {
        SettingsCardRow(
            title = "When I close",
            subtitle = "Choose whether closing keeps playing in tray",
            icon = Icons.Rounded.Window,
            trailing = {
                val options = listOf(
                    "tray" to "Keep in tray",
                    "stop" to "Stop & exit",
                    "keep" to "Exit app",
                )
                val current = when {
                    minimizeToTray -> options[0]
                    stopOnExit -> options[1]
                    else -> options[2]
                }
                VetroCompactSegmentedPill(
                    selected = current,
                    options = options,
                    labelFor = { it.second },
                    onSelect = { (key, _) ->
                        when (key) {
                            "tray" -> {
                                DesktopSettings.setMinimizeToTray(true)
                                DesktopSettings.setStopOnExit(false)
                            }
                            "stop" -> {
                                DesktopSettings.setMinimizeToTray(false)
                                DesktopSettings.setStopOnExit(true)
                            }
                            else -> {
                                DesktopSettings.setMinimizeToTray(false)
                                DesktopSettings.setStopOnExit(false)
                            }
                        }
                    },
                )
            },
        )
    }
}

// ---------- Lyrics & Sources ----------

@Composable
private fun LyricsAndSourcesSection(controller: DesktopAppController) {
    val preferMusicOnly by DesktopSettings.preferMusicOnly.collectAsState()
    val directWifi by DesktopSettings.directStreamWifiOnly.collectAsState()
    val syncedLyrics by DesktopSettings.syncedLyrics.collectAsState()
    val lyricsBlur by DesktopSettings.lyricsBlur.collectAsState()
    val lyricsOffset by DesktopSettings.lyricsOffsetMs.collectAsState()
    val sourceOrder by DesktopSettings.lyricsSourceOrder.collectAsState()
    var providersExpanded by remember { mutableStateOf(false) }

    SettingsCard("SOURCES") {
        SettingsToggleRow(
            title = "Prefer catalogue audio over video",
            subtitle = "Play clean studio tracks by default",
            icon = Icons.Rounded.MusicNote,
            checked = preferMusicOnly,
            onCheckedChange = { DesktopSettings.setPreferMusicOnly(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Direct source stream",
            subtitle = "Resolve high-bitrate streams over Wi-Fi / broadband",
            icon = Icons.Rounded.Wifi,
            checked = directWifi,
            onCheckedChange = { DesktopSettings.setDirectStreamWifiOnly(it) },
        )
    }

    SettingsCard("LYRICS") {
        SettingsToggleRow(
            title = "Word-by-word synced lyrics",
            subtitle = "Syllable highlight timing and smooth auto-scroll",
            icon = Icons.Rounded.Lyrics,
            checked = syncedLyrics,
            onCheckedChange = { DesktopSettings.setSyncedLyrics(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Blur inactive lyric lines",
            subtitle = "Soft focus blur on surrounding verses",
            icon = Icons.Rounded.BlurOn,
            checked = lyricsBlur,
            onCheckedChange = { DesktopSettings.setLyricsBlur(it) },
        )
        SettingsRowDivider(startInset = 49)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), modifier = Modifier.padding(end = 14.dp).size(19.dp))
                Text("Sync timing offset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                VetroSlider(
                    value = lyricsOffset.toFloat(),
                    onValueChange = { DesktopSettings.setLyricsOffsetMs(it.toInt()) },
                    valueRange = -3000f..3000f,
                    modifier = Modifier.width(180.dp),
                )
                Text("${lyricsOffset}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(52.dp))
            }
        }
    }

    // Collapsible compact drag-to-reorder provider priority list
    SettingsCard("LYRICS PROVIDER PRIORITY") {
        SettingsCardRow(
            title = "Provider order",
            subtitle = "${sourceOrder.size} sources · drag to reorder",
            icon = Icons.Rounded.FormatQuote,
            onClick = { providersExpanded = !providersExpanded },
            trailing = {
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).rotate(if (providersExpanded) 180f else 0f),
                )
            },
        )
        AnimatedVisibility(visible = providersExpanded) {
            var dragIdx by remember { mutableStateOf<Int?>(null) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            val rowStepPx = with(LocalDensity.current) { 38.dp.toPx() }
            Column(modifier = Modifier.fillMaxWidth()) {
                sourceOrder.forEachIndexed { idx, src ->
                    val isDragging = dragIdx == idx
                    SettingsRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .graphicsLayer { translationY = if (isDragging) dragOffsetY else 0f }
                            .background(if (isDragging) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .padding(horizontal = 16.dp)
                            .pointerInput(sourceOrder, idx) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragIdx = idx
                                        dragOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        dragIdx = null
                                        dragOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        dragIdx = null
                                        dragOffsetY = 0f
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        val curIdx = dragIdx ?: return@detectVerticalDragGestures
                                        dragOffsetY += dragAmount
                                        if (dragOffsetY > rowStepPx && curIdx < sourceOrder.lastIndex) {
                                            val mut = sourceOrder.toMutableList()
                                            val item = mut.removeAt(curIdx)
                                            mut.add(curIdx + 1, item)
                                            DesktopSettings.setLyricsSourceOrder(mut)
                                            dragIdx = curIdx + 1
                                            dragOffsetY -= rowStepPx
                                        } else if (dragOffsetY < -rowStepPx && curIdx > 0) {
                                            val mut = sourceOrder.toMutableList()
                                            val item = mut.removeAt(curIdx)
                                            mut.add(curIdx - 1, item)
                                            DesktopSettings.setLyricsSourceOrder(mut)
                                            dragIdx = curIdx - 1
                                            dragOffsetY += rowStepPx
                                        }
                                    },
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${idx + 1}.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(18.dp))
                            Text(src.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Icon(
                            Icons.Rounded.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------- Appearance ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSettingsSection(controller: DesktopAppController) {
    val themeMode by DesktopSettings.themeMode.collectAsState()
    val preset by DesktopSettings.vetroThemePreset.collectAsState()
    val glassStyle by DesktopSettings.glassStyle.collectAsState()
    val appFont by DesktopSettings.appFont.collectAsState()
    val accentArgb by DesktopSettings.accentColorArgb.collectAsState()
    val followArt by DesktopSettings.followAlbumArt.collectAsState()
    val liquidGlass by DesktopSettings.liquidGlass.collectAsState()
    val glassPerformance by DesktopSettings.glassPerformance.collectAsState()
    val progressiveBlur by DesktopSettings.progressiveBlur.collectAsState()
    val fullBleedCover by DesktopSettings.fullBleedDetailArtwork.collectAsState()
    val detailPageGradient by DesktopSettings.detailPageGradient.collectAsState()
    val animatedCanvas by DesktopSettings.animatedCanvas.collectAsState()
    val disableArtistVideo by DesktopSettings.disableArtistVideo.collectAsState()
    val signatureApiEnabled by DesktopSettings.signatureApiEnabled.collectAsState()
    val signatureApiUrl by DesktopSettings.signatureApiUrl.collectAsState()
    var signatureUrlField by remember(signatureApiUrl) { mutableStateOf(signatureApiUrl) }
    val hideLyricsPreview by DesktopSettings.hideLyricsPreview.collectAsState()
    val hidePlayerHandle by DesktopSettings.hidePlayerHandle.collectAsState()
    val hideVolumeBar by DesktopSettings.hideVolumeBar.collectAsState()
    val showTotal by DesktopSettings.showTotalDuration.collectAsState()
    val customDark by DesktopSettings.customThemeIsDark.collectAsState()
    val customPrimary by DesktopSettings.customPrimaryArgb.collectAsState()
    val customSecondary by DesktopSettings.customSecondaryArgb.collectAsState()
    val customBackdrop by DesktopSettings.customBackdropArgb.collectAsState()
    val artworkStyle by DesktopSettings.artworkStyle.collectAsState()
    val seekbarStyle by DesktopSettings.seekbarStyle.collectAsState()
    val playerLayout by DesktopSettings.playerLayout.collectAsState()
    val barStyle by DesktopSettings.barStyle.collectAsState()

    var showCustomStudio by remember { mutableStateOf(false) }
    var showThemeStudio by remember { mutableStateOf(false) }

    val allThemes = remember {
        (listOf(
            VetroThemePreset.PURE_FROST,
            VetroThemePreset.NORMAL_DARK,
            VetroThemePreset.CLASSIC_GREY,
            VetroThemePreset.AMOLED_PITCH,
            VetroThemePreset.AMOLED_WHITE,
        ).map { it.desktopSpec() } + DESKTOP_VETRO_THEMES).distinctBy { it.preset }
    }
    val accentOptions = remember {
        listOf(
            0L to "Match theme",
            0xFF0A84FFL to "Vetro Blue",
            0xFFFA2D48L to "Crimson",
            0xFF10B981L to "Emerald",
            0xFFA855F7L to "Violet",
            0xFFF97316L to "Ember",
            0xFFEC4899L to "Rose",
            0xFF06B6D4L to "Cyan",
            0xFFE5E7EBL to "Silver",
        )
    }

    SettingsCard("THEME") {
        SettingsCardRow(
            title = "Mode",
            icon = Icons.Rounded.Brightness6,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = themeMode,
                    options = listOf(DesktopThemeMode.DARK, DesktopThemeMode.SYSTEM, DesktopThemeMode.LIGHT),
                    labelFor = {
                        when (it) {
                            DesktopThemeMode.DARK -> "Dark"
                            DesktopThemeMode.SYSTEM -> "System"
                            DesktopThemeMode.LIGHT -> "Light"
                        }
                    },
                    onSelect = { DesktopSettings.setThemeMode(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        val activeThemeTitle = (allThemes.firstOrNull { it.preset == preset } ?: allThemes.first()).title
        val activeAccentTitle = (accentOptions.firstOrNull { it.first == accentArgb } ?: accentOptions.first()).second
        SettingsNavRow(
            title = "Theme & accent",
            subtitle = "$activeThemeTitle · $activeAccentTitle",
            icon = Icons.Rounded.Palette,
            onClick = { showThemeStudio = true },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Follow artwork colours",
            subtitle = "Tint the app from the current cover",
            icon = Icons.Rounded.AutoAwesome,
            checked = followArt,
            onCheckedChange = { DesktopSettings.setFollowAlbumArt(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "App font",
            subtitle = "Typography used across the app",
            icon = Icons.Rounded.TextFields,
            trailing = {
                VetroDropdown(
                    selected = appFont,
                    options = DesktopAppFont.entries,
                    labelFor = { it.label },
                    onSelect = { DesktopSettings.setAppFont(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Custom Theme Studio",
            subtitle = "Make your own colour theme",
            icon = Icons.Rounded.Tune,
            trailing = {
                SettingsPillButton("Open") { showCustomStudio = true }
            },
        )
    }

    SettingsCard("GLASS") {
        SettingsCardRow(
            title = "Glass style",
            subtitle = "Intensity of translucent surfaces",
            icon = Icons.Rounded.Layers,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = glassStyle,
                    options = GlassStyle.entries,
                    labelFor = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { DesktopSettings.setGlassStyle(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Liquid Glass",
            subtitle = "Translucent bars, popups and panels",
            icon = Icons.Rounded.Layers,
            checked = liquidGlass,
            onCheckedChange = { DesktopSettings.setLiquidGlass(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Glass performance",
            subtitle = "Lighter blur for smoother frames",
            icon = Icons.Rounded.Speed,
            checked = glassPerformance,
            onCheckedChange = { DesktopSettings.setGlassPerformance(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Progressive top blur",
            subtitle = "Softly blur content under the top edge",
            icon = Icons.Rounded.BlurOn,
            checked = progressiveBlur,
            onCheckedChange = { DesktopSettings.setProgressiveBlur(it) },
        )
    }

    SettingsCard("PLAYER") {
        SettingsCardRow(
            title = "Controller bar",
            subtitle = "Style and position of playback controls",
            icon = Icons.Rounded.PlayCircleOutline,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = barStyle,
                    options = DesktopBarStyle.entries,
                    labelFor = {
                        when (it) {
                            DesktopBarStyle.TOP_BAR -> "Top"
                            DesktopBarStyle.FLOATING_BOTTOM_PILL -> "Floating"
                            DesktopBarStyle.BOTTOM_DOCKED -> "Bottom"
                        }
                    },
                    onSelect = { DesktopSettings.setBarStyle(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Now Playing layout",
            subtitle = "Arrangement of artwork and controls",
            icon = Icons.Rounded.Layers,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = playerLayout,
                    options = DesktopPlayerLayout.entries,
                    labelFor = { it.label },
                    onSelect = { DesktopSettings.setPlayerLayout(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Artwork style",
            subtitle = "Framed or immersive edge-to-edge cover",
            icon = Icons.Rounded.Image,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = artworkStyle,
                    options = ArtworkStyle.entries,
                    labelFor = { it.name.replace('_', ' ').lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { DesktopSettings.setArtworkStyle(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Seek bar style",
            subtitle = "Classic line or audio waveform bar",
            icon = Icons.Rounded.Tune,
            trailing = {
                VetroCompactSegmentedPill(
                    selected = seekbarStyle,
                    options = SeekbarStyle.entries,
                    labelFor = { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } },
                    onSelect = { DesktopSettings.setSeekbarStyle(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Hide lyrics preview", "Hide inline lyric preview beneath controls", icon = Icons.Rounded.Lyrics, checked = hideLyricsPreview) { DesktopSettings.setHideLyricsPreview(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Hide player handle", "Hide the top grab pill in Now Playing", icon = Icons.Rounded.DragHandle, checked = hidePlayerHandle) { DesktopSettings.setHidePlayerHandle(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Hide volume bar", "Hide bottom volume slider in full player", icon = Icons.Rounded.VolumeUp, checked = hideVolumeBar) { DesktopSettings.setHideVolumeBar(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Show total duration", "Show total length instead of time remaining", icon = Icons.Rounded.Schedule, checked = showTotal) { DesktopSettings.setShowTotalDuration(it) }
    }

    SettingsCard("ARTWORK") {
        SettingsToggleRow("Full-screen album & playlist cover", "Stretch artwork across detail page headers", icon = Icons.Rounded.Image, checked = fullBleedCover) { DesktopSettings.setFullBleedDetailArtwork(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Background gradient",
            subtitle = "Colours taken from the cover art",
            icon = Icons.Rounded.Gradient,
            checked = detailPageGradient,
            onCheckedChange = { DesktopSettings.setDetailPageGradient(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Animated cover art", "Play motion cover loops when available", icon = Icons.Rounded.AutoAwesome, checked = animatedCanvas) { DesktopSettings.setAnimatedCanvas(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Disable artist video", "Keep static portraits on artist headers", icon = Icons.Rounded.VideocamOff, checked = disableArtistVideo) { DesktopSettings.setDisableArtistVideo(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Artist signatures", "Show handwritten artist signatures when available", icon = Icons.Rounded.Draw, checked = signatureApiEnabled) { DesktopSettings.setSignatureApiEnabled(it) }
        AnimatedVisibility(visible = signatureApiEnabled) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRowDivider(startInset = 49)
                SettingsCardRow(
                    title = "Signature API URL",
                    subtitle = "Default: https://artistsignature.velixir.run/",
                    icon = Icons.Rounded.Link,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsInlineTextField(
                                value = signatureUrlField,
                                onValueChange = { signatureUrlField = it },
                                placeholder = "https://artistsignature.velixir.run/",
                                modifier = Modifier.width(210.dp),
                            )
                            SettingsPillButton("Save") {
                                DesktopSettings.setSignatureApiUrl(signatureUrlField)
                                controller.showToast("Saved artist signature link.")
                            }
                        }
                    },
                )
            }
        }
    }

    if (showThemeStudio) {
        val solidDialogBg = if (isSettingsDark()) Color(0xFF141416) else Color(0xFFF6F6F8)
        val solidBorder = if (isSettingsDark()) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        val activeSpec = allThemes.firstOrNull { it.preset == preset } ?: allThemes.first()
        val previewAccent = if (accentArgb != 0L) Color(accentArgb.toInt()) else activeSpec.accentDark
        val previewBg = if (activeSpec.preferDark) activeSpec.darkBackground else activeSpec.lightBackground
        val previewFg = if (activeSpec.preferDark) Color.White else Color(0xFF141416)
        Dialog(onDismissRequest = { showThemeStudio = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = solidDialogBg,
                border = BorderStroke(0.8.dp, solidBorder),
                modifier = Modifier.width(560.dp),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Theme & accent", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingsPillButton("Done", primary = true) { showThemeStudio = false }
                    }
                    // Live Theme Preview Card
                    Surface(
                        color = previewBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(0.75.dp, solidBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            activeSpec.secondaryGlow.copy(alpha = 0.24f),
                                            Color.Transparent,
                                            previewAccent.copy(alpha = 0.20f),
                                        ),
                                    ),
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(activeSpec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = previewFg)
                                Text(
                                    if (accentArgb == 0L) "Live preview · Match theme" else "Live preview · Custom accent",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewFg.copy(alpha = 0.72f),
                                )
                            }
                            val pillLum = previewAccent.red * 0.299f + previewAccent.green * 0.587f + previewAccent.blue * 0.114f
                            val pillFg = if (pillLum > 0.58f) Color(0xFF111114) else Color.White
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(previewAccent)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Playing", style = MaterialTheme.typography.labelSmall, color = pillFg, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    SettingsSectionLabel("COLOR THEMES")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        allThemes.forEach { spec ->
                            val selected = !followArt && preset == spec.preset
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else (if (isSettingsDark()) Color(0xFF1F1F23) else Color.White),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(if (selected) 1.5.dp else 0.7.dp, if (selected) MaterialTheme.colorScheme.primary else solidBorder),
                                modifier = Modifier
                                    .width(164.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        DesktopSettings.setFollowAlbumArt(false)
                                        DesktopSettings.setVetroThemePreset(spec.preset)
                                        DesktopSettings.setThemeMode(if (spec.preferDark) DesktopThemeMode.DARK else DesktopThemeMode.LIGHT)
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(spec.accentDark, spec.secondaryGlow)))
                                            .border(0.6.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                    )
                                    Text(
                                        spec.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                    SettingsSectionLabel("ACCENT OVERRIDE")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        accentOptions.forEach { (argb, label) ->
                            val selected = accentArgb == argb
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else (if (isSettingsDark()) Color(0xFF1F1F23) else Color.White),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(if (selected) 1.5.dp else 0.7.dp, if (selected) MaterialTheme.colorScheme.primary else solidBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { DesktopSettings.setAccentColorArgb(argb) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(if (argb == 0L) activeSpec.accentDark else Color(argb.toInt())),
                                    )
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomStudio) {
        val solidDialogBg = if (isSettingsDark()) Color(0xFF141416) else Color(0xFFF6F6F8)
        val solidBorder = if (isSettingsDark()) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
        var selectedSlot by remember { mutableStateOf(0) } // 0=Primary, 1=Secondary, 2=Backdrop
        val activeSlotColor = when (selectedSlot) {
            1 -> customSecondary
            2 -> customBackdrop
            else -> customPrimary
        }
        val activeHsv = remember(activeSlotColor) { argbToHsv(activeSlotColor) }
        var brightness by remember(selectedSlot, activeSlotColor) { mutableStateOf(activeHsv[2]) }
        val updateActiveSlot: (Long) -> Unit = { updated ->
            DesktopSettings.setFollowAlbumArt(false)
            when (selectedSlot) {
                0 -> DesktopSettings.setCustomTheme(customDark, updated, customSecondary, customBackdrop)
                1 -> DesktopSettings.setCustomTheme(customDark, customPrimary, updated, customBackdrop)
                else -> DesktopSettings.setCustomTheme(customDark, customPrimary, customSecondary, updated)
            }
        }
        Dialog(onDismissRequest = { showCustomStudio = false }) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = solidDialogBg,
                border = BorderStroke(0.8.dp, solidBorder),
                modifier = Modifier.width(460.dp),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Custom Theme Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingsPillButton("Done", primary = true) { showCustomStudio = false }
                    }
                    val previewBrush = Brush.linearGradient(
                        listOf(
                            Color(customBackdrop.toInt()),
                            Color(customSecondary.toInt()).copy(alpha = 0.7f),
                            Color(customPrimary.toInt()).copy(alpha = 0.85f),
                        ),
                    )
                    val accentColor = Color(customPrimary.toInt())
                    val accentLum = accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f
                    val accentFg = if (accentLum > 0.58f) Color(0xFF111114) else Color.White
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.75.dp, settingsCardBorder()),
                        modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(previewBrush),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                if (customDark) "Dark canvas · Live preview" else "Light canvas · Live preview",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Surface(color = accentColor, shape = CircleShape) {
                                Text("Accent", style = MaterialTheme.typography.labelSmall, color = accentFg, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Dark base canvas", style = MaterialTheme.typography.bodyMedium)
                        VetroIosSwitch(checked = customDark, onCheckedChange = { isDark ->
                            DesktopSettings.setFollowAlbumArt(false)
                            DesktopSettings.setCustomTheme(isDark, customPrimary, customSecondary, customBackdrop)
                        })
                    }
                    // Target slot selector (Primary | Secondary | Backdrop)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        VetroCompactSegmentedPill(
                            options = listOf(0, 1, 2),
                            selected = selectedSlot,
                            labelFor = { slot ->
                                when (slot) {
                                    0 -> "Primary"
                                    1 -> "Secondary"
                                    else -> "Backdrop"
                                }
                            },
                            onSelect = { selectedSlot = it },
                        )
                    }
                    // Interactive HSV Color Wheel
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        DesktopColorWheel(
                            hue = activeHsv[0],
                            saturation = activeHsv[1],
                            brightness = brightness,
                            size = 196.dp,
                            onPick = { h, s ->
                                updateActiveSlot(hsvToArgb(h, s, brightness))
                            },
                        )
                    }
                    // Brightness slider under wheel
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Brightness", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(74.dp))
                        VetroSlider(
                            value = brightness,
                            onValueChange = { v ->
                                brightness = v.coerceIn(0f, 1f)
                                updateActiveSlot(hsvToArgb(activeHsv[0], activeHsv[1], brightness))
                            },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        Text("${(brightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp))
                    }
                    // Quick preset swatches
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0xFFF97316L, 0xFF38BDF8L, 0xFFA855F7L, 0xFF10B981L, 0xFFE11D48L, 0xFFFACC15L, 0xFFEC4899L).forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb.toInt()))
                                    .border(if (customPrimary == argb) 2.dp else 1.dp, Color.White, CircleShape)
                                    .clickable {
                                        DesktopSettings.setFollowAlbumArt(false)
                                        val (p, s, b) = generateDesktopLightThemeStops(argb)
                                        DesktopSettings.setCustomTheme(customDark, if (customDark) argb else p, if (customDark) argb else s, if (customDark) customBackdrop else b)
                                    },
                            )
                        }
                    }
                    // Hex color code inputs below the color wheel
                    CustomHexColorRow("Primary accent", customPrimary, selected = selectedSlot == 0, onSelect = { selectedSlot = 0 }) { updated ->
                        DesktopSettings.setFollowAlbumArt(false)
                        DesktopSettings.setCustomTheme(customDark, updated, customSecondary, customBackdrop)
                    }
                    CustomHexColorRow("Secondary aura", customSecondary, selected = selectedSlot == 1, onSelect = { selectedSlot = 1 }) { updated ->
                        DesktopSettings.setFollowAlbumArt(false)
                        DesktopSettings.setCustomTheme(customDark, customPrimary, updated, customBackdrop)
                    }
                    CustomHexColorRow("Backdrop tint", customBackdrop, selected = selectedSlot == 2, onSelect = { selectedSlot = 2 }) { updated ->
                        DesktopSettings.setFollowAlbumArt(false)
                        DesktopSettings.setCustomTheme(customDark, customPrimary, customSecondary, updated)
                    }
                }
            }
        }
    }
}

private fun argbToHsv(argb: Long): FloatArray {
    val c = Color(argb.toInt())
    val hsv = FloatArray(3)
    java.awt.Color.RGBtoHSB(
        (c.red * 255f).toInt().coerceIn(0, 255),
        (c.green * 255f).toInt().coerceIn(0, 255),
        (c.blue * 255f).toInt().coerceIn(0, 255),
        hsv,
    )
    hsv[0] = (hsv[0] * 360f).coerceIn(0f, 360f)
    return hsv
}

private fun hsvToArgb(hueDeg: Float, sat: Float, value: Float): Long {
    val rgb = java.awt.Color.HSBtoRGB(
        ((hueDeg % 360f) + 360f) % 360f / 360f,
        sat.coerceIn(0f, 1f),
        value.coerceIn(0f, 1f),
    )
    return (0xFF000000L or (rgb.toLong() and 0x00FFFFFFL))
}

@Composable
private fun DesktopColorWheel(
    hue: Float,
    saturation: Float,
    brightness: Float,
    size: androidx.compose.ui.unit.Dp,
    onPick: (hueDeg: Float, sat: Float) -> Unit,
) {
    val hueColors = remember {
        listOf(
            Color(0xFFFF0000),
            Color(0xFFFFFF00),
            Color(0xFF00FF00),
            Color(0xFF00FFFF),
            Color(0xFF0000FF),
            Color(0xFFFF00FF),
            Color(0xFFFF0000),
        )
    }
    fun handlePos(pos: Offset, canvasWidth: Float, canvasHeight: Float) {
        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val radius = minOf(cx, cy).coerceAtLeast(1f)
        val dx = pos.x - cx
        val dy = pos.y - cy
        val dist = hypot(dx, dy).coerceAtMost(radius)
        val angle = (atan2(dy, dx) * 180.0 / PI).toFloat()
        val normHue = (angle + 360f) % 360f
        onPick(normHue, (dist / radius).coerceIn(0f, 1f))
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures { pos -> handlePos(pos, this.size.width.toFloat(), this.size.height.toFloat()) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    handlePos(change.position, this.size.width.toFloat(), this.size.height.toFloat())
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = minOf(this.size.width, this.size.height) / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            drawCircle(brush = Brush.sweepGradient(hueColors, center = center), radius = r, center = center)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, Color.Transparent), center = center, radius = r),
                radius = r,
                center = center,
            )
            if (brightness < 0.99f) {
                drawCircle(color = Color.Black.copy(alpha = (1f - brightness).coerceIn(0f, 0.9f)), radius = r, center = center)
            }
            drawCircle(color = Color.White.copy(alpha = 0.25f), radius = r, center = center, style = Stroke(1.5f))
            // Selection thumb
            val rad = hue * PI.toFloat() / 180f
            val tx = center.x + cos(rad) * saturation * r
            val ty = center.y + sin(rad) * saturation * r
            val thumbCenter = Offset(tx, ty)
            drawCircle(color = Color(hsvToArgb(hue, saturation, brightness).toInt()), radius = 10f, center = thumbCenter)
            drawCircle(color = Color.White, radius = 10f, center = thumbCenter, style = Stroke(3f))
            drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 12f, center = thumbCenter, style = Stroke(1.5f))
        }
    }
}

@Composable
private fun CustomHexColorRow(
    label: String,
    argb: Long,
    selected: Boolean,
    onSelect: () -> Unit,
    onChange: (Long) -> Unit,
) {
    val hexFormatted = remember(argb) { String.format("#%06X", (argb and 0xFFFFFFL).toInt()) }
    var text by remember(hexFormatted) { mutableStateOf(hexFormatted) }
    val dark = isSettingsDark()
    val border = if (selected) MaterialTheme.colorScheme.primary else if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.12f)
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else if (dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (selected) 1.dp else 0.7.dp, border, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(Color(argb.toInt()))
                .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val cleaned = raw.uppercase(Locale.US).filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                text = cleaned
                val digits = cleaned.removePrefix("#")
                if (digits.length == 6) {
                    digits.toLongOrNull(16)?.let { onChange(0xFF000000L or it) }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium),
            modifier = Modifier
                .width(84.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (dark) Color.Black.copy(alpha = 0.35f) else Color.White)
                .border(0.7.dp, if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
        )
    }
}

// ---------- Performance ----------

@Composable
private fun PerformanceSettingsSection() {
    val reduceAnim by DesktopSettings.reduceAnimation.collectAsState()
    val reduceBlur by DesktopSettings.reduceDynamicBlur.collectAsState()
    val disableBlend by DesktopSettings.disableBlendEffects.collectAsState()
    val miniOnTop by DesktopSettings.miniPlayerAlwaysOnTop.collectAsState()
    val taskbarControls by DesktopSettings.taskbarControlsEnabled.collectAsState()
    val nerdStats by DesktopSettings.showNerdStats.collectAsState()

    SettingsCard("RENDERING") {
        SettingsToggleRow(
            title = "Reduce animations",
            subtitle = "Simplify ambient aura movement and transitions",
            icon = Icons.Rounded.Speed,
            checked = reduceAnim,
            onCheckedChange = { DesktopSettings.setReduceAnimation(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Reduce dynamic blur",
            subtitle = "Disable soft blur on inactive synced lyrics",
            icon = Icons.Rounded.BlurOn,
            checked = reduceBlur,
            onCheckedChange = { DesktopSettings.setReduceDynamicBlur(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Disable blend effects",
            subtitle = "Turn off expensive backdrop colour blending",
            icon = Icons.Rounded.Layers,
            checked = disableBlend,
            onCheckedChange = { DesktopSettings.setDisableBlendEffects(it) },
        )
    }

    SettingsCard("DESKTOP") {
        SettingsToggleRow(
            title = "Floating Mini Player always on top",
            subtitle = "Keep Mini Player above other windows",
            icon = Icons.Rounded.Window,
            checked = miniOnTop,
            onCheckedChange = { DesktopSettings.setMiniPlayerAlwaysOnTop(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Windows taskbar thumbnail controls",
            subtitle = "Show Like, Previous, Play/Pause and Next on hover",
            icon = Icons.Rounded.PlayCircleOutline,
            checked = taskbarControls,
            onCheckedChange = { DesktopSettings.setTaskbarControlsEnabled(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Show Stats for Nerds",
            subtitle = "Show codec, sample rate, videoId and diagnostics",
            icon = Icons.Rounded.Tune,
            checked = nerdStats,
            onCheckedChange = { DesktopSettings.setShowNerdStats(it) },
        )
    }
}

// ---------- General (Language + Content + Network) ----------

@Composable
private fun GeneralAppSettingsSection(controller: DesktopAppController) {
    val appLanguage by DesktopSettings.appLanguage.collectAsState()
    val translationLang by DesktopSettings.translationLanguage.collectAsState()
    val explicitFilter by DesktopSettings.explicitContentFilter.collectAsState()
    val showBestPart by DesktopSettings.showBestPart.collectAsState()
    val showHistory by DesktopSettings.showQueueHistory.collectAsState()
    val spotifyCanvas by DesktopSettings.spotifyCanvasEnabled.collectAsState()
    val metered by DesktopSettings.meteredConnection.collectAsState()
    val proxyEnabled by DesktopSettings.proxyEnabled.collectAsState()
    val proxyHost by DesktopSettings.proxyHost.collectAsState()
    val proxyPort by DesktopSettings.proxyPort.collectAsState()
    var hostField by remember(proxyHost) { mutableStateOf(proxyHost) }
    var portField by remember(proxyPort) { mutableStateOf(proxyPort.toString()) }
    val uiLang = DesktopL10n.activeLang()

    SettingsCard("LANGUAGE") {
        SettingsCardRow(
            title = DesktopL10n.t(uiLang, "lang_interface"),
            icon = Icons.Rounded.Language,
            trailing = {
                val langOptions = listOf("System Default", "English", "Hindi", "Spanish", "Portuguese", "French", "Russian", "German", "Japanese", "Korean")
                VetroDropdown(
                    selected = langOptions.firstOrNull { it == appLanguage } ?: langOptions.first(),
                    options = langOptions,
                    labelFor = { it },
                    onSelect = { DesktopSettings.setAppLanguage(it) },
                )
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = DesktopL10n.t(uiLang, "lang_lyrics_default"),
            icon = Icons.Rounded.Translate,
            trailing = {
                val trOptions = listOf(
                    "" to DesktopL10n.t(uiLang, "lang_original_only"),
                    "en" to "English",
                    "hi" to "Hindi",
                    "es" to "Spanish",
                    "pt" to "Portuguese",
                    "fr" to "French",
                    "ja" to "Japanese",
                    "ko" to "Korean",
                )
                VetroDropdown(
                    selected = trOptions.firstOrNull { it.first == translationLang } ?: trOptions.first(),
                    options = trOptions,
                    labelFor = { it.second },
                    onSelect = { DesktopSettings.setTranslationLanguage(it.first) },
                )
            },
        )
    }

    SettingsCard("CONTENT") {
        SettingsToggleRow("Filter explicit tracks", "Hide explicit tracks where marked", icon = Icons.Rounded.VisibilityOff, checked = explicitFilter) { DesktopSettings.setExplicitContentFilter(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Highlight track best part badges", "Mark chorus and replay highlights", icon = Icons.Rounded.AutoAwesome, checked = showBestPart) { DesktopSettings.setShowBestPart(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Keep queue & playback history", "Show History tab alongside Playing Next", icon = Icons.Rounded.History, checked = showHistory) { DesktopSettings.setShowQueueHistory(it) }
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow("Animated Canvas artwork loops", "Load looping Spotify Canvas when connected", icon = Icons.Rounded.Image, checked = spotifyCanvas) { DesktopSettings.setSpotifyCanvasEnabled(it) }
    }

    SettingsCard("NETWORK") {
        SettingsToggleRow(
            title = "Metered connection guard",
            subtitle = "Step down artwork and stream size on hotspots",
            icon = Icons.Rounded.NetworkCheck,
            checked = metered,
            onCheckedChange = { DesktopSettings.setMeteredConnection(it) },
        )
        SettingsRowDivider(startInset = 49)
        SettingsToggleRow(
            title = "Use custom HTTP proxy",
            subtitle = "Route desktop API requests through host & port",
            icon = Icons.Rounded.Wifi,
            checked = proxyEnabled,
            onCheckedChange = { DesktopSettings.setProxy(it, hostField, portField.toIntOrNull() ?: 8080) },
        )
        AnimatedVisibility(visible = proxyEnabled) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsRowDivider()
                SettingsCardRow(
                    title = "Proxy address",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsInlineTextField(hostField, { hostField = it }, "Host", Modifier.width(150.dp))
                            SettingsInlineTextField(portField, { portField = it.filter(Char::isDigit).take(5) }, "Port", Modifier.width(74.dp))
                            SettingsPillButton("Save") {
                                DesktopSettings.setProxy(true, hostField, portField.toIntOrNull() ?: 8080)
                                controller.showToast("Saved HTTP proxy settings.")
                            }
                        }
                    },
                )
            }
        }
    }
}

// ---------- Downloads & Storage ----------

@Composable
private fun DownloadsAndStorageSection(controller: DesktopAppController) {
    val quality by DesktopSettings.audioQuality.collectAsState()
    val folders by DesktopSettings.localMusicFolders.collectAsState()
    var newFolder by remember { mutableStateOf("") }

    SettingsCard("DOWNLOADS") {
        SettingsCardRow(
            title = "Download quality",
            subtitle = "Used for offline audio caching and saved tracks",
            icon = Icons.Rounded.Download,
            trailing = {
                val options = listOf(
                    AudioQuality.LOW to "Low (~64 kbps)",
                    AudioQuality.MEDIUM to "Medium (~171 kbps)",
                    AudioQuality.HIGH to "High (Best)",
                )
                VetroDropdown(
                    selected = options.firstOrNull { it.first == quality } ?: options.last(),
                    options = options,
                    labelFor = { it.second },
                    onSelect = { DesktopSettings.setAudioQuality(it.first) },
                )
            },
        )
        val downloadsDir = java.io.File(System.getProperty("user.home"), "Music${java.io.File.separator}VetroWave")
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Storage location",
            subtitle = downloadsDir.absolutePath,
            icon = Icons.Rounded.Storage,
            trailing = {
                SettingsPillButton("Open folder") {
                    downloadsDir.mkdirs()
                    openLocalFolder(downloadsDir.absolutePath, controller)
                }
            },
        )
    }

    SettingsCard("LOCAL MUSIC") {
        SettingsCardRow(
            title = "Add music folder",
            icon = Icons.Rounded.Folder,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SettingsInlineTextField(
                        value = newFolder,
                        onValueChange = { newFolder = it },
                        placeholder = "${System.getProperty("user.home")}\\Music",
                        modifier = Modifier.width(200.dp),
                    )
                    SettingsPillButton("Browse…") {
                        javax.swing.SwingUtilities.invokeLater {
                            runCatching {
                                javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName())
                            }
                            val startDir = java.io.File(System.getProperty("user.home"), "Music").takeIf { it.isDirectory }
                                ?: java.io.File(System.getProperty("user.home"))
                            val chooser = javax.swing.JFileChooser(startDir).apply {
                                dialogTitle = "Select Music Folder"
                                fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
                                isAcceptAllFileFilterUsed = false
                            }
                            if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                                val selected = chooser.selectedFile
                                if (selected != null && selected.isDirectory) {
                                    DesktopSettings.addLocalMusicFolder(selected.absolutePath)
                                    controller.showToast("Added folder: ${selected.name}")
                                }
                            }
                        }
                    }
                    SettingsPillButton("Add", enabled = newFolder.isNotBlank()) {
                        DesktopSettings.addLocalMusicFolder(newFolder)
                        newFolder = ""
                    }
                }
            },
        )
        folders.forEach { folder ->
            SettingsRowDivider(startInset = 49)
            SettingsCardRow(
                title = folder,
                icon = Icons.Rounded.FolderOpen,
                trailing = {
                    IconButton(onClick = { DesktopSettings.removeLocalMusicFolder(folder) }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        }
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "App data folder",
            subtitle = DesktopSettings.homeDir.absolutePath,
            icon = Icons.Rounded.FolderOpen,
            trailing = {
                SettingsPillButton("Open") { openLocalFolder(DesktopSettings.homeDir.absolutePath, controller) }
            },
        )
    }
}

// ---------- Backup & Restore ----------

@Composable
private fun BackupRestoreSection(controller: DesktopAppController) {
    SettingsCard("BACKUP & RESTORE") {
        SettingsCardRow(
            title = "Export settings",
            subtitle = "Copy full VetroWave settings JSON to clipboard",
            icon = Icons.Rounded.Backup,
            trailing = {
                SettingsPillButton("Export") {
                    val json = DesktopSettings.exportConfigJson()
                    runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(json), null)
                    }
                    controller.showToast("Exported VetroWave settings JSON to clipboard.")
                }
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Restore from clipboard",
            subtitle = "Import a previously exported settings JSON",
            icon = Icons.Rounded.Restore,
            trailing = {
                SettingsPillButton("Restore") {
                    val clip = runCatching {
                        Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
                    }.getOrNull().orEmpty()
                    val ok = DesktopSettings.importConfigJson(clip)
                    controller.showToast(if (ok) "Restored settings from clipboard JSON." else "Clipboard did not contain valid VetroWave JSON.")
                }
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Clear search history",
            subtitle = "Remove saved recent searches",
            icon = Icons.Rounded.History,
            trailing = {
                SettingsPillButton("Clear") {
                    DesktopSettings.clearSavedPlaybackSession()
                    controller.showToast("Cleared saved search & session.")
                }
            },
        )
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "Clear saved last track",
            subtitle = "Forget last played song on next launch",
            icon = Icons.Rounded.Delete,
            trailing = {
                SettingsPillButton("Clear") {
                    DesktopSettings.clearSavedPlaybackSession()
                    controller.showToast("Cleared saved last playback track.")
                }
            },
        )
    }
}

// ---------- Updates ----------

@Composable
private fun UpdatesAboutSection(controller: DesktopAppController) {
    val scope = rememberCoroutineScope()
    val currentVersion = controller.currentAppVersion
    val available by controller.availableUpdate.collectAsState()
    var checking by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var whatsNewExpanded by remember { mutableStateOf(false) }

    fun isRemoteNewer(remoteTag: String, current: String): Boolean {
        val r = remoteTag.removePrefix("v").trim().split('.').map { it.toIntOrNull() ?: 0 }
        val c = current.removePrefix("v").trim().split('.').map { it.toIntOrNull() ?: 0 }
        val n = maxOf(r.size, c.size)
        for (i in 0 until n) {
            val rv = r.getOrElse(i) { 0 }
            val cv = c.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return false
    }

    fun checkGitHubUpdates() {
        checking = true
        statusText = "Checking for updates..."
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val req = Request.Builder()
                        .url("https://api.github.com/repos/priyanshuujoshi/VetroWave-Desktop/releases?per_page=1")
                        .header("Accept", "application/vnd.github+json")
                        .build()
                    Http.client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val body = resp.body?.string().orEmpty()
                        me.priyanshu.vetrowave.desktop.update.DesktopSelfUpdater.parseReleaseFromGitHubJson(
                            jsonBody = body,
                            fallbackVersion = currentVersion,
                        )
                    }
                }
            }
            res.onSuccess { info ->
                if (info != null && isRemoteNewer(info.version, currentVersion)) {
                    controller.availableUpdate.value = info
                    statusText = "Update available: ${info.version}"
                } else {
                    controller.availableUpdate.value = null
                    statusText = "You're up to date (v$currentVersion)"
                }
            }.onFailure {
                statusText = "Could not check updates (${it.message ?: "offline"})"
            }
            checking = false
        }
    }

    SettingsCard("UPDATES") {
        val newerAvailable = available?.takeIf { isRemoteNewer(it.version, currentVersion) }
        SettingsCardRow(
            title = "Check for updates",
            subtitle = statusText ?: if (newerAvailable != null) "Update available: ${newerAvailable.version}" else "You're already on the latest version (v$currentVersion)",
            icon = Icons.Rounded.SystemUpdate,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (checking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    }
                    SettingsPillButton(
                        text = if (checking) "Checking..." else "Check",
                        primary = true,
                        enabled = !checking,
                    ) { checkGitHubUpdates() }
                }
            },
        )
        newerAvailable?.let { info ->
            SettingsRowDivider(startInset = 49)
            SettingsCardRow(
                title = "Update available (${info.version})",
                subtitle = "Download & install automatically",
                icon = Icons.Rounded.Download,
                trailing = {
                    SettingsPillButton("Install", primary = true) {
                        controller.updatePopupVisible.value = true
                    }
                },
            )
        }
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "What's new in v$currentVersion",
            subtitle = if (whatsNewExpanded) "Tap to collapse" else "View highlights for this version",
            icon = Icons.Rounded.AutoAwesome,
            trailing = {
                SettingsPillButton(if (whatsNewExpanded) "Hide" else "View") {
                    whatsNewExpanded = !whatsNewExpanded
                }
            },
        )
        AnimatedVisibility(visible = whatsNewExpanded) {
            Text(
                text = "• Redesigned Library with Replay stat cards, Downloads & Local music\n" +
                    "• 13-slide Replay '26 story with per-slide music & Share poster\n" +
                    "• Cross-device Cloudflare stats sync preserving listening patterns\n" +
                    "• Smooth streaming animated cover art with Appearance toggle\n" +
                    "• Floating pill Phone button, Forget devices & 10-device Listen Together party\n" +
                    "• Vio hands-free fix, 8s Best Part auto-hide & full-screen menu options",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 49.dp, end = 16.dp, bottom = 14.dp),
            )
        }
        SettingsRowDivider(startInset = 49)
        SettingsCardRow(
            title = "GitHub releases",
            subtitle = "Download installers manually",
            icon = Icons.Rounded.OpenInBrowser,
            trailing = {
                SettingsPillButton("Open") { openBrowserUrl("https://github.com/priyanshuujoshi/VetroWave-Desktop/releases") }
            },
        )
    }
}

// ---------- Custom RGB Sliders (keeps exact VetroSlider) ----------

@Composable
private fun CustomRgbSlidersRow(
    title: String,
    argb: Long,
    onColorChange: (Long) -> Unit,
) {
    val c = Color(argb.toInt())
    var r by remember(argb) { mutableFloatStateOf(c.red) }
    var g by remember(argb) { mutableFloatStateOf(c.green) }
    var b by remember(argb) { mutableFloatStateOf(c.blue) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "$title (#${String.format("%06X", argb.toInt() and 0xFFFFFF)})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("R", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF453A), modifier = Modifier.width(12.dp))
            VetroSlider(value = r, onValueChange = { r = it; onColorChange(Color(r, g, b, 1f).toArgb().toLong() and 0xFFFFFFFFL) }, modifier = Modifier.weight(1f))
            Text("G", style = MaterialTheme.typography.labelSmall, color = Color(0xFF32D74B), modifier = Modifier.width(12.dp))
            VetroSlider(value = g, onValueChange = { g = it; onColorChange(Color(r, g, b, 1f).toArgb().toLong() and 0xFFFFFFFFL) }, modifier = Modifier.weight(1f))
            Text("B", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0A84FF), modifier = Modifier.width(12.dp))
            VetroSlider(value = b, onValueChange = { b = it; onColorChange(Color(r, g, b, 1f).toArgb().toLong() and 0xFFFFFFFFL) }, modifier = Modifier.weight(1f))
        }
    }
}

// ---------- Exact Existing Toggle Switch (unchanged) ----------

@Composable
internal fun VetroIosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isSettingsDark()
    val accent = MaterialTheme.colorScheme.primary
    val brightAccent = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f) > 0.78f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val position by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f),
        label = "vetroIosSwitchThumb",
    )
    val stretch by animateFloatAsState(
        targetValue = if (pressed) 1.18f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "vetroIosSwitchStretch",
    )
    val track by animateColorAsState(
        targetValue = if (checked) {
            accent
        } else {
            Color(0xFF8E8E93).copy(alpha = if (dark) 0.36f else 0.22f)
        },
        label = "vetroIosSwitchTrack",
    )
    val thumbColor = if (checked && brightAccent) Color(0xFF1C1C1E) else Color.White
    val trackW = 64.dp
    val trackH = 28.dp
    val thumbW = 40.dp
    val thumbH = 24.dp
    val pad = 2.dp
    Box(
        modifier = modifier
            .size(trackW, trackH)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val travel = (trackW - thumbW - pad * 2).toPx()
                    translationX = pad.toPx() + travel * position
                    transformOrigin = TransformOrigin(if (checked) 1f else 0f, 0.5f)
                    scaleX = stretch
                }
                .size(thumbW, thumbH)
                .shadow(2.dp, CircleShape)
                .background(thumbColor, CircleShape),
        )
    }
}

private fun openBrowserUrl(url: String) {
    runCatching {
        if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url))
    }
}

private fun openLocalFolder(path: String, controller: DesktopAppController) {
    runCatching {
        val dir = File(path).apply { mkdirs() }
        if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(dir)
    }.onFailure {
        controller.showToast("Folder path: $path")
    }
}
