package me.priyanshu.vetrowave.desktop.voice.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import me.priyanshu.vetrowave.desktop.ui.VetroDropdown
import me.priyanshu.vetrowave.desktop.ui.VetroMultiDropdown
import me.priyanshu.vetrowave.desktop.ui.VetroSlider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.music.bitchord.data.settings.GlassStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import me.priyanshu.vetrowave.desktop.theme.LocalDesktopGlassStyle
import me.priyanshu.vetrowave.desktop.ui.desktopVetroGlass
import me.priyanshu.vetrowave.desktop.ui.glassContainerColor
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private val DeskSiriPink = Color(0xFFFF4D8D)
private val DeskSiriRose = Color(0xFFF43F5E)
private val DeskSiriOrange = Color(0xFFF28529)
private val DeskSiriMagenta = Color(0xFFD946EF)
private val DeskSiriViolet = Color(0xFFA855F7)
private val DeskSiriCyan = Color(0xFF67E8F9)

/**
 * Exact SkSL port of Phone `EXPO_SIRI_AGSL` (`rit3zh/expo-siri-ai-animations`) so Desktop renders the
 * exact same volumetric plasma ribbons & bottom-rim glow lobes via Skiko GPU shaders.
 */
// Compiled once lazily outside AnimatedVisibility so clicking the Vio button never stalls the UI thread.
private val cachedExpoEffect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(EXPO_SIRI_SKSL) }.getOrNull() }
private val cachedDotsEffect: RuntimeEffect? by lazy { runCatching { RuntimeEffect.makeForShader(SIRI_27_DOTS_SKSL) }.getOrNull() }

private const val EXPO_SIRI_SKSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iAmp;

float3 waveHue(int s) {
    if (s == 0) return float3(1.0, 0.22, 0.45);
    if (s == 1) return float3(0.95, 0.52, 0.16);
    if (s == 2) return float3(0.18, 0.86, 1.0);
    return float3(0.55, 0.36, 1.0);
}

float glowLobe(float x, float c, float w) {
    float d = (x - c) / w;
    return exp(-d * d);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0));
    float2 p = float2((uv.x * 2.0 - 1.0) * (iResolution.x / max(iResolution.y, 1.0)) * 0.42, (0.64 - uv.y) * 1.45);

    float low  = clamp(0.45 + 0.45 * sin(iTime * 0.8) * sin(iTime * 0.37 + 1.0), 0.0, 1.0);
    float mid  = clamp(0.40 + 0.40 * sin(iTime * 1.7 + 2.0) * sin(iTime * 0.53), 0.0, 1.0);
    float high = clamp(0.30 + 0.30 * sin(iTime * 2.9 + 4.0) * sin(iTime * 0.71 + 2.0), 0.0, 1.0);

    float drift = mod(iTime, 62.83) * 2.4;
    float env = cos(1.5707 * min(abs(0.85 * p.x), 1.0));
    env = env * env;

    float a1 = (0.24 + 0.06 * low) * iAmp;
    float a2 = a1 + (mid * 0.05 + high * 0.06) * iAmp;
    float abSpan = (2.5 + mid * 0.8 + high * 0.5) * mix(0.15, 1.0, iAmp);

    float th = 0.032;
    float inten = 0.012 * (2.0 + low * 1.5);
    float soft = 0.026 + mid * 0.005;
    float yMain = a1 * env * sin(p.x * 1.2 + drift);
    float bandAmt = 2.6 * inten;

    float3 num = float3(0.0);
    float3 den = float3(0.0);
    for (int s = 0; s < 4; s++) {
        float3 hue = waveHue(s);
        den += hue;
        float ab = mix(-abSpan, abSpan, float(s) / 3.0);
        float yL = a2 * env * sin(p.x + drift + ab);
        float d = abs(p.y - yL);
        float line = inten / (sqrt(d * d + soft * soft) + th);
        float lo = min(yMain, yL);
        float hi = max(yMain, yL);
        float dB = max(0.0, max(p.y - hi, lo - p.y));
        float band = bandAmt / (dB + 0.075);
        num += hue * (line + band);
    }
    float3 plasma = clamp(num / max(den, float3(0.001)) * 0.55, 0.0, 1.0);

    float xN = uv.x * 2.0 - 1.0;
    float3 rimLight = float3(0.70, 0.42, 1.0) * 0.14;
    rimLight += float3(1.0, 0.36, 0.52) * glowLobe(xN, 0.55 * sin(iTime * 0.45), 0.44);
    rimLight += float3(0.22, 0.72, 1.0) * glowLobe(xN, 0.60 * sin(iTime * 0.33 + 2.1), 0.48);
    rimLight += float3(0.95, 0.85, 1.0) * 0.65 * glowLobe(xN, 0.50 * sin(iTime * 0.52 + 4.2), 0.32);

    float bottomBand = smoothstep(0.18, 1.0, uv.y);
    float bottomRim = exp(-abs(1.0 - uv.y) * 18.0);
    float3 col = plasma * smoothstep(0.0, 0.38, uv.y) + rimLight * (bottomRim * 0.85 + bottomBand * 0.28) * iAmp;
    float alpha = clamp(max(max(col.r, col.g), col.b) * 0.92, 0.0, 0.88);
    return half4(half3(col * alpha), half(alpha));
}
"""

/**
 * Bright full-capsule SDF smooth-minimum (`smin`) liquid metaball orbs with chromatic dispersion & rim sheen.
 */
private const val SIRI_27_DOTS_SKSL = """
uniform float2 iResolution;
uniform float iTime;
uniform float iAmp;

float smin(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

float3 hue2rgb(float h) {
    h = fract(h);
    return clamp(float3(abs(h * 6.0 - 3.0) - 1.0, 2.0 - abs(h * 6.0 - 2.0), 2.0 - abs(h * 6.0 - 4.0)), 0.0, 1.0);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 uv01 = fragCoord / res;
    float aspect = res.x / res.y;
    float2 uv = float2((uv01.x - 0.5) * aspect, uv01.y - 0.56);

    float3 total3 = float3(100.0);
    float3 colAcc = float3(0.0);
    float wAcc = 0.0001;
    float t = iTime * 1.45;
    float spreadX = (0.48 * aspect) * (0.76 + 0.28 * iAmp);
    float spreadY = 0.30 * (0.78 + 0.28 * iAmp);

    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float ang = fi / 6.0 * 6.28318 + t * (0.85 + 0.14 * sin(fi * 1.7));
        float px = cos(ang) * spreadX * (0.72 + 0.28 * sin(t * 1.2 + fi * 1.9));
        float py = sin(ang * 1.3 + t * 0.45) * spreadY;
        float2 pos = float2(px, py);
        float2 dir = normalize(pos + float2(0.0001));
        float r = 0.16 + 0.05 * iAmp * sin(t * 2.1 + fi);

        float dR = length(uv - 0.016 * dir - pos) - r;
        float dG = length(uv - pos) - r;
        float dB = length(uv + 0.016 * dir - pos) - r;
        total3 = float3(smin(total3.r, dR, 0.18), smin(total3.g, dG, 0.18), smin(total3.b, dB, 0.18));

        float3 hue = mix(float3(0.95, 0.32, 0.85), hue2rgb(fract(fi / 6.0 + t * 0.09)), 0.78);
        float w = exp(-max(dG, -0.05) * 6.5);
        colAcc += w * hue;
        wAcc += w;
    }

    float3 field = 0.036 / max(abs(total3) + 0.026, float3(0.012));
    float3 softHalo = exp(-max(total3, float3(0.0)) * 5.2) * 0.55;
    float core = smoothstep(0.05, -0.04, total3.g);
    float3 rgb = mix(colAcc / wAcc, float3(1.0), core * 0.32) * (field + softHalo);

    float wave = 0.5 + 0.5 * sin(uv.x * 3.4 - t * 2.2);
    float rim = exp(-abs(1.0 - uv01.y) * 14.0) * (0.45 + 0.55 * wave) * iAmp;
    rgb += float3(0.45, 0.72, 1.0) * rim * 0.65;

    rgb = clamp(rgb, 0.0, 1.0);
    float alpha = clamp(max(max(rgb.r, rgb.g), rgb.b) * 0.92, 0.0, 0.86);
    return half4(half3(rgb * alpha), half(alpha));
}
"""

/**
 * Clean, simple Mic icon button matching VetroWave Desktop toolbar & controller bar buttons
 * (no glowing orbital halo or side ring clutter).
 */
@Composable
fun DesktopVioToolbarButton(
    state: DesktopAssistantUiState,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.betaEnabled) return
    val isActive = !state.micMuted && (state.overlayVisible || (state.handsFreeEnabled && state.phase == AssistantPhase.ARMED_HANDS_FREE))
    IconButton(
        onClick = onClick,
        modifier = modifier.size(32.dp),
    ) {
        Icon(
            imageVector = if (state.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = if (state.micMuted) "${state.wakeWord.displayName} muted" else "${state.wakeWord.displayName} Voice Assistant",
            tint = if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp),
        )
    }
}

/**
 * Clean translucent Dynamic Liquid-Glass bottom capsule matching the Mobile Vio overlay
 * (`Expo Siri AI` plasma ribbons + rim bloom, `Siri 27` orbiting bokeh orbs, or `iOS 9` multi-wave)
 * without any full-screen perimeter glow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopVioBottomOverlay(
    state: DesktopAssistantUiState,
    reduceMotion: Boolean,
    anchoredTop: Boolean = false,
    onSelectChoice: (AssistantSongChoice) -> Unit = {},
    onUndo: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiLang = DesktopL10n.activeLang()
    val enter = if (reduceMotion) fadeIn(tween(140)) else {
        fadeIn(tween(220)) +
            slideInVertically(spring(stiffness = 380f, dampingRatio = 0.76f)) { if (anchoredTop) -it / 2 else it / 2 } +
            scaleIn(tween(220), initialScale = 0.94f)
    }
    val exit = if (reduceMotion) fadeOut(tween(120)) else {
        fadeOut(tween(180)) +
            slideOutVertically(tween(200)) { if (anchoredTop) -it / 2 else it / 2 } +
            scaleOut(tween(180), targetScale = 0.94f)
    }

    AnimatedVisibility(visible = state.betaEnabled && state.overlayVisible, enter = enter, exit = exit, modifier = modifier) {
        val infinite = rememberInfiniteTransition(label = "deskBottomAnim")
        val animPhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (20.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (reduceMotion) 18_000 else 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "deskWavePhase",
        )
        val livePhase = if (reduceMotion) 1.2f else animPhase
        val morph by animateFloatAsState(
            targetValue = if (state.phase == AssistantPhase.LISTENING || state.phase == AssistantPhase.THINKING) 1f else 0.55f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
            label = "deskMorphWave",
        )
        val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val glassStyle = LocalDesktopGlassStyle.current
        val sheetShape = RoundedCornerShape(30.dp)
        val borderCol = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.72f)
        val surfaceTint = when (glassStyle) {
            GlassStyle.CLEAR -> glassContainerColor(if (dark) 0.42f else 0.48f)
            GlassStyle.FROSTED -> glassContainerColor(if (dark) 0.72f else 0.78f)
            GlassStyle.SOLID -> MaterialTheme.colorScheme.surface
        }
        val expoEffect = cachedExpoEffect
        val dotsEffect = cachedDotsEffect
        LaunchedEffect(Unit) {
            val openMs = System.nanoTime()
            androidx.compose.runtime.withFrameNanos { frameNanos ->
                val dtMs = (frameNanos - openMs) / 1_000_000L
                DesktopAssistantSettings.log("VIO_ANIM first_frame=${dtMs}ms (shaders cached)")
            }
        }

        Box(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 520.dp)
                .fillMaxWidth()
                .then(
                    if (glassStyle == GlassStyle.SOLID) {
                        Modifier
                            .shadow(14.dp, sheetShape)
                            .clip(sheetShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(0.75.dp, borderCol, sheetShape)
                    } else {
                        Modifier.desktopVetroGlass(
                            shape = sheetShape,
                            tintColor = surfaceTint,
                            border = BorderStroke(0.75.dp, borderCol),
                            blurRadius = if (glassStyle == GlassStyle.CLEAR) 18.dp else 30.dp,
                        )
                    },
                ),
        ) {
            // Layer 1: Exact SkSL shader background matching Android Phone VioBottomOverlay GPU shaders
            Canvas(modifier = Modifier.matchParentSize()) {
                val energy = (0.48f + state.audioLevel * 0.85f) * morph
                when (state.animationPreset) {
                    AssistantAnimationPreset.EXPO_SIRI -> {
                        if (expoEffect != null) {
                            val b = RuntimeShaderBuilder(expoEffect)
                            b.uniform("iResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                            b.uniform("iTime", livePhase)
                            b.uniform("iAmp", energy.coerceIn(0.35f, 1.35f))
                            drawRect(brush = ShaderBrush(b.makeShader()))
                        } else {
                            drawDesktopExpoSiriFill(livePhase, energy, dark)
                        }
                    }
                    AssistantAnimationPreset.SIRI_27 -> {
                        if (dotsEffect != null) {
                            val b = RuntimeShaderBuilder(dotsEffect)
                            b.uniform("iResolution", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                            b.uniform("iTime", livePhase)
                            b.uniform("iAmp", energy.coerceIn(0.35f, 1.35f))
                            drawRect(brush = ShaderBrush(b.makeShader()))
                        } else {
                            drawDesktopFluidDotsOrb(livePhase, energy, dark, 0.95f)
                        }
                    }
                    AssistantAnimationPreset.IOS9_WAVE -> drawDesktopIos9AttenuatedWave(livePhase, energy, dark)
                }
            }

            // Layer 2: Centered crisp capsule content matching Mobile Vio layout
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.16f else 0.08f),
                        shape = CircleShape,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "${state.wakeWord.displayName} · Beta",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = DesktopL10n.t(uiLang, "close"),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = state.statusText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                    color = if (state.phase == AssistantPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (state.transcript.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.transcript,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (state.songChoices.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        state.songChoices.take(3).forEach { choice ->
                            val label = if (choice.artist.isNotBlank()) "${choice.title} · ${choice.artist}" else choice.title
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.24f else 0.14f),
                                shape = CircleShape,
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onSelectChoice(choice) },
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                if (state.canUndo && onUndo != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onUndo) {
                        Text("Undo")
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = DesktopL10n.f(uiLang, "overlay_hint", state.wakeWord.displayName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private enum class DeskVioModal {
    NONE,
    ONBOARDING,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesktopVioSettingsSection(
    controller: DesktopVioController? = null,
    onSettingsMutated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val uiLang = DesktopL10n.activeLang()
    fun s(key: String) = DesktopL10n.t(uiLang, key)

    val betaEnabled by DesktopAssistantSettings.betaEnabled.collectAsState()
    val wakeWord by DesktopAssistantSettings.wakeWord.collectAsState()
    val handsFree by DesktopAssistantSettings.handsFreeEnabled.collectAsState()
    val keepMinimized by DesktopAssistantSettings.keepListeningMinimized.collectAsState()
    val yieldMicToOtherApps by DesktopAssistantSettings.yieldMicToOtherApps.collectAsState()
    val autoSleepEnabled by DesktopAssistantSettings.autoSleepEnabled.collectAsState()
    val handsFreeAsleep by DesktopAssistantSettings.handsFreeAsleep.collectAsState()
    val continuous by DesktopAssistantSettings.continuousConversation.collectAsState()
    val speechLang by DesktopAssistantSettings.speechLanguage.collectAsState()
    val animPreset by DesktopAssistantSettings.animationPreset.collectAsState()
    val buttonStyle by DesktopAssistantSettings.buttonStyle.collectAsState()
    val sttProvider by DesktopAssistantSettings.sttProvider.collectAsState()
    val voiceGender by DesktopAssistantSettings.voiceGender.collectAsState()
    val voicePreset by DesktopAssistantSettings.voicePreset.collectAsState()
    val byokService by DesktopAssistantSettings.byokTtsService.collectAsState()
    val openAiVoice by DesktopAssistantSettings.openAiVoice.collectAsState()
    val geminiVoice by DesktopAssistantSettings.geminiVoice.collectAsState()
    val voicePace by DesktopAssistantSettings.voicePace.collectAsState()
    val speakAnswers by DesktopAssistantSettings.speakResponses.collectAsState()
    val wakeAckEnabled by DesktopAssistantSettings.wakeAckEnabled.collectAsState()
    val bargeInEnabled by DesktopAssistantSettings.bargeInEnabled.collectAsState()
    val kwsBoostScore by DesktopAssistantSettings.kwsBoostScore.collectAsState()
    val llmFallback by DesktopAssistantSettings.llmFallbackEnabled.collectAsState()
    val onboardingDone by DesktopAssistantSettings.onboardingDone.collectAsState()
    val groqKey by DesktopAssistantSettings.groqKey.collectAsState()
    val geminiKey by DesktopAssistantSettings.geminiKey.collectAsState()
    val openAiKey by DesktopAssistantSettings.openAiKey.collectAsState()
    val ttsKey by DesktopAssistantSettings.ttsKey.collectAsState()
    val whisperStatus by DesktopAssistantSettings.whisperStatus.collectAsState()
    val whisperTier by DesktopAssistantSettings.desktopWhisperTier.collectAsState()
    val selectedMicName by DesktopAssistantSettings.selectedMicName.collectAsState()
    val globalHotkey by DesktopAssistantSettings.globalHotkey.collectAsState()
    val saveDebugWav by DesktopAssistantSettings.saveDebugCommandWav.collectAsState()
    var customHotkeyInput by remember { mutableStateOf(globalHotkey) }
    var customHotkeyStatus by remember { mutableStateOf<String?>(null) }
    val globalHotkeyEnabled by DesktopAssistantSettings.globalHotkeyEnabled.collectAsState()
    val echoCancellationEnabled by DesktopAssistantSettings.echoCancellationEnabled.collectAsState()
    val onlyMyVoiceEnabled by DesktopAssistantSettings.onlyMyVoiceEnabled.collectAsState()
    val useWhisperForHindi by DesktopAssistantSettings.useWhisperForHindi.collectAsState()
    val selectedLanguages by DesktopAssistantSettings.selectedLanguages.collectAsState()
    val vadSilenceMs by DesktopAssistantSettings.vadSilenceMs.collectAsState()
    val liveMicLevel by DesktopAudioInputService.liveLevel.collectAsState()
    val sherpaState by DesktopSherpaAsrEngine.state.collectAsState()
    val micDevices = remember { DesktopAudioInputService.listCaptureDevices() }
    var micTesting by remember { mutableStateOf(false) }
    var micTestSummary by remember { mutableStateOf<String?>(null) }
    var lastTestPcm by remember { mutableStateOf<ShortArray?>(null) }
    var enrollingVoice by remember { mutableStateOf(false) }

    val customShortcuts by DesktopAssistantSettings.customShortcuts.collectAsState()
    val startWithWindows by DesktopAssistantSettings.startWithWindows.collectAsState()
    val pauseOnOtherMicApp by DesktopAssistantSettings.pauseOnOtherMicApp.collectAsState()
    var textCommandInput by remember { mutableStateOf("") }
    var shortcutPhrase by remember { mutableStateOf("") }
    var shortcutPlaylist by remember { mutableStateOf("") }
    var shortcutVolume by remember { mutableStateOf("") }
    var activeModal by remember { mutableStateOf(DeskVioModal.NONE) }
    var showWhisperModels by remember { mutableStateOf(false) }
    var showApiKeysDialog by remember { mutableStateOf(false) }
    var debugCopied by remember { mutableStateOf(false) }
    LaunchedEffect(debugCopied) {
        if (debugCopied) {
            kotlinx.coroutines.delay(2500)
            debugCopied = false
        }
    }
    var showAdvancedDev by remember { mutableStateOf(false) }
    var copyStatus by remember { mutableStateOf<String?>(null) }
    val ttsEngine = remember { controller?.ttsEngine ?: DesktopTtsEngine() }

    LaunchedEffect(Unit) {
        DesktopWhisperManager.refreshStatus()
        DesktopSherpaAsrEngine.refreshInstalled()
    }

    if (activeModal == DeskVioModal.ONBOARDING) {
        DesktopVioOnboardingDialog(
            controller = controller,
            wakeWord = wakeWord,
            onDismiss = { activeModal = DeskVioModal.NONE },
            onComplete = {
                activeModal = DeskVioModal.NONE
                onSettingsMutated()
            },
        )
    }

    val configuredKeys = listOfNotNull(
        "Groq".takeIf { groqKey.isNotBlank() },
        "Gemini".takeIf { geminiKey.isNotBlank() },
        "OpenAI".takeIf { openAiKey.isNotBlank() },
        "TTS".takeIf { ttsKey.isNotBlank() },
    )
    val installedCount = whisperStatus.installedTiers.size

    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = modifier.fillMaxWidth()) {
        // 1) Master Toggle, Setup & Microphone Check
        DeskGroupCard(s("cat_vio")) {
            DeskToggleRow(
                title = s("vio_title"),
                subtitle = s("vio_sub"),
                checked = betaEnabled,
                onCheckedChange = {
                    DesktopAssistantSettings.setBetaEnabled(it)
                    onSettingsMutated()
                    if (it && !onboardingDone) activeModal = DeskVioModal.ONBOARDING
                },
            )
            if (betaEnabled) {
                DeskDivider()
                DeskActionRow(
                    title = s("vio_setup"),
                    subtitle = s("vio_setup_sub"),
                    value = if (onboardingDone) s("vio_calibrated") else s("vio_setup_btn"),
                    onClick = { activeModal = DeskVioModal.ONBOARDING },
                )
            }
        }

        if (!betaEnabled) return@Column

        // 2) Shortcut & Microphone (clean & simple)
        DeskGroupCard("Shortcut & Microphone") {
            DeskToggleRow(
                title = "Press-to-Talk Hotkey",
                subtitle = "Works even when VetroWave is minimized",
                checked = globalHotkeyEnabled,
                onCheckedChange = { DesktopAssistantSettings.setGlobalHotkeyEnabled(it); onSettingsMutated() },
            )
            if (globalHotkeyEnabled) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Preset Hotkey", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    val presetOptions = DesktopGlobalHotkey.presets
                    VetroDropdown(
                        selected = presetOptions.firstOrNull { it.equals(globalHotkey, ignoreCase = true) } ?: presetOptions.first(),
                        options = presetOptions,
                        labelFor = { DesktopGlobalHotkey.parseCombo(it)?.display ?: it },
                        onSelect = { combo ->
                            DesktopAssistantSettings.setGlobalHotkey(combo)
                            customHotkeyInput = combo
                            customHotkeyStatus = "Saved: ${DesktopGlobalHotkey.parseCombo(combo)?.display ?: combo}"
                            onSettingsMutated()
                        },
                    )
                }
                var recordingHotkey by remember { mutableStateOf(false) }
                val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
                // Use an AWT KeyEventDispatcher while focused so OS/Compose shortcuts like Ctrl+W
                // are ALWAYS captured before Swing/Compose consumes them — zero Record button needed.
                DisposableEffect(recordingHotkey) {
                    if (!recordingHotkey) return@DisposableEffect onDispose {}
                    val dispatcher = java.awt.KeyEventDispatcher { ev ->
                        if (ev.id != java.awt.event.KeyEvent.KEY_PRESSED) return@KeyEventDispatcher false
                        val kc = ev.keyCode
                        if (kc == java.awt.event.KeyEvent.VK_ESCAPE) {
                            recordingHotkey = false
                            focusManager.clearFocus()
                            customHotkeyStatus = "Cancelled"
                            return@KeyEventDispatcher true
                        }
                        if (kc in setOf(
                                java.awt.event.KeyEvent.VK_CONTROL,
                                java.awt.event.KeyEvent.VK_ALT,
                                java.awt.event.KeyEvent.VK_SHIFT,
                                java.awt.event.KeyEvent.VK_META,
                                java.awt.event.KeyEvent.VK_WINDOWS,
                            )
                        ) {
                            return@KeyEventDispatcher true
                        }
                        val keyName = when (kc) {
                            java.awt.event.KeyEvent.VK_SPACE -> "SPACE"
                            in java.awt.event.KeyEvent.VK_F1..java.awt.event.KeyEvent.VK_F12 -> "F${kc - java.awt.event.KeyEvent.VK_F1 + 1}"
                            in java.awt.event.KeyEvent.VK_A..java.awt.event.KeyEvent.VK_Z -> kc.toChar().toString()
                            in java.awt.event.KeyEvent.VK_0..java.awt.event.KeyEvent.VK_9 -> kc.toChar().toString()
                            else -> java.awt.event.KeyEvent.getKeyText(kc).uppercase()
                        }
                        val combo = DesktopGlobalHotkey.formatComboFromParts(
                            ctrl = ev.isControlDown,
                            alt = ev.isAltDown,
                            shift = ev.isShiftDown,
                            keyName = keyName,
                        )
                        if (combo.isBlank()) return@KeyEventDispatcher true
                        if (DesktopGlobalHotkey.isBlockedShortcut(combo)) {
                            customHotkeyStatus = "Blocked: $combo clashes with a common shortcut (Ctrl+A/C/V/X/Z/S)"
                        } else {
                            val parsed = DesktopGlobalHotkey.parseCombo(combo)
                            if (parsed != null) {
                                customHotkeyInput = combo
                                DesktopAssistantSettings.setGlobalHotkey(combo)
                                customHotkeyStatus = "Saved: ${parsed.display}"
                                recordingHotkey = false
                                focusManager.clearFocus()
                                onSettingsMutated()
                            } else {
                                customHotkeyStatus = "Unsupported key: $combo"
                            }
                        }
                        true
                    }
                    val kfm = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    kfm.addKeyEventDispatcher(dispatcher)
                    onDispose { kfm.removeKeyEventDispatcher(dispatcher) }
                }
                OutlinedTextField(
                    value = if (recordingHotkey) "Press any key combo…" else (DesktopGlobalHotkey.parseCombo(customHotkeyInput)?.display ?: customHotkeyInput),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Custom hotkey (click & press any combo, e.g. Ctrl+W)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { fs ->
                            recordingHotkey = fs.isFocused
                            if (fs.isFocused) {
                                customHotkeyStatus = "Press your key combo now (Esc to cancel)…"
                            }
                        },
                )
                customHotkeyStatus?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                DeskToggleRow(
                    title = "Save last command WAV (debug)",
                    subtitle = "Off by default. Saves debug_last_command.wav locally when troubleshooting",
                    checked = saveDebugWav,
                    onCheckedChange = { DesktopAssistantSettings.setSaveDebugCommandWav(it) },
                )
            }
            DeskDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Microphone", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                val micOptions = listOf("") + micDevices.map { it.name }
                VetroDropdown(
                    selected = micOptions.firstOrNull { it.equals(selectedMicName, ignoreCase = true) } ?: "",
                    options = micOptions,
                    labelFor = { if (it.isBlank()) "Auto" else it },
                    onSelect = { chosen ->
                        DesktopAssistantSettings.setSelectedMicName(chosen)
                        DesktopAudioInputService.ensureStarted(chosen, echoCancellationEnabled)
                        onSettingsMutated()
                    },
                )
            }
        }

        // 3) Languages I Speak & Single-Engine Speech Model (downloads ONLY models your languages need)
        DeskGroupCard("Languages & Speech Recognition") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Languages I speak", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                val summary = selectedLanguages.mapNotNull { DesktopVoiceCommandsTable.specFor(it)?.label }.joinToString(", ").ifBlank { "English" }
                VetroMultiDropdown(
                    selected = selectedLanguages,
                    options = DesktopVoiceCommandsTable.languages.map { it.code },
                    summaryText = summary,
                    labelFor = { code ->
                        val spec = DesktopVoiceCommandsTable.specFor(code)
                        if (spec == null) code else {
                            val eng = when (spec.engine) {
                                VoiceEngineKind.PARAKEET_TDT_V3 -> "Parakeet"
                                VoiceEngineKind.INDIC_CONFORMER -> "IndicConformer"
                                VoiceEngineKind.WHISPER_ONLY -> "Whisper"
                            }
                            "${spec.label} ($eng)"
                        }
                    },
                    onToggle = { code ->
                        val chosen = code in selectedLanguages
                        val next = if (chosen && selectedLanguages.size > 1) selectedLanguages - code else selectedLanguages + code
                        DesktopAssistantSettings.setSelectedLanguages(next)
                        onSettingsMutated()
                    },
                )
            }
            val neededPackIds = DesktopVoiceCommandsTable.requiredPackIds(selectedLanguages)
            val neededPacks = DesktopSherpaModelPack.entries.filter { it.id in neededPackIds }
            neededPacks.forEach { pack ->
                val installed = pack.id in sherpaState.installedIds
                if (!installed) {
                    val isDownloading = sherpaState.downloadingId == pack.id
                    DeskDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("${pack.label} · ${pack.sizeLabel()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(pack.subtitle, style = MaterialTheme.typography.bodySmall)
                            if (isDownloading) {
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(progress = { sherpaState.progress }, modifier = Modifier.fillMaxWidth().height(5.dp))
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            enabled = !isDownloading && sherpaState.downloadingId == null,
                            onClick = { scope.launch { DesktopSherpaAsrEngine.downloadPack(pack) } },
                        ) {
                            Text(if (isDownloading) "${(sherpaState.progress * 100).toInt()}%" else "Download")
                        }
                    }
                }
            }
            if (neededPacks.all { it.id in sherpaState.installedIds }) {
                DeskDivider()
                Text(
                    "Ready: ${neededPacks.joinToString(" + ") { it.label }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            sherpaState.status?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 4) Collapsed Advanced / Developer Tools (opens in its own sub-menu dialog)
        DeskGroupCard("Advanced & Developer Tools") {
            DeskActionRow(
                title = "Developer & Extra Options",
                subtitle = "Mic test, live meter, echo cancellation, speaker check, text command box & shortcuts",
                value = "Open",
                onClick = { showAdvancedDev = true },
            )
        }

        if (showAdvancedDev) {
            Dialog(onDismissRequest = { showAdvancedDev = false }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1A1D),
                    border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.width(600.dp).heightIn(max = 680.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Developer & Extra Options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showAdvancedDev = false }) { Text("Close") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Live Mic Level", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(96.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LinearProgressIndicator(progress = { liveMicLevel }, modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(4.dp)))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                enabled = !micTesting && !enrollingVoice,
                                onClick = {
                                    micTesting = true
                                    micTestSummary = "Listening for 3.5s..."
                                    scope.launch {
                                        val res = DesktopAudioInputService.recordTestClip(3_500L)
                                        lastTestPcm = res.pcm16k
                                        val preferHindi = useWhisperForHindi || DesktopSherpaAsrEngine.isInstalled(DesktopSherpaModelPack.WHISPER_SMALL)
                                        val sherpa = DesktopSherpaAsrEngine.transcribe(res.pcm16k, preferHindi)
                                        val heard = sherpa?.let { "${it.engine} (${it.latencyMs}ms): \"${it.text}\"" } ?: "No offline model ready"
                                        micTestSummary = "Mic: ${res.deviceName} · peak=${res.peakAbs} rms=${"%.0f".format(res.rms)}\n$heard"
                                        micTesting = false
                                    }
                                },
                            ) { Text(if (micTesting) "Recording..." else "Test Mic") }
                            OutlinedButton(onClick = { DesktopAudioInputService.ensureStarted(selectedMicName, echoCancellationEnabled) }) { Text("Monitor") }
                            lastTestPcm?.let { pcm ->
                                OutlinedButton(onClick = { DesktopSherpaAsrEngine.benchmarkOnClip(pcm, useWhisperForHindi) }) { Text("Benchmark") }
                            }
                        }
                        micTestSummary?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        sherpaState.lastBenchmark?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                        DeskDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("End-of-Speech Patience", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("${vadSilenceMs} ms pause before stopping", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            VetroSlider(value = vadSilenceMs.toFloat(), onValueChange = { DesktopAssistantSettings.setVadSilenceMs(it.toInt()) }, valueRange = 700f..2600f, modifier = Modifier.width(160.dp))
                        }
                        DeskDivider()
                        DeskToggleRow(
                            title = "Echo Cancellation (Loopback)",
                            subtitle = "Source: ${DesktopAudioInputService.echoCanceller.activeLoopbackSource()}",
                            checked = echoCancellationEnabled,
                            onCheckedChange = { DesktopAssistantSettings.setEchoCancellationEnabled(it); onSettingsMutated() },
                        )
                        DeskDivider()
                        DeskToggleRow(
                            title = "Only My Voice (Speaker Check)",
                            subtitle = if (DesktopSherpaAsrEngine.hasEnrolledVoiceprint()) "Enrolled ✓" else "Optional voiceprint check",
                            checked = onlyMyVoiceEnabled,
                            onCheckedChange = { DesktopAssistantSettings.setOnlyMyVoiceEnabled(it); onSettingsMutated() },
                        )
                        if (!DesktopSherpaAsrEngine.isInstalled(DesktopSherpaModelPack.SPEAKER_VERIFY)) {
                            OutlinedButton(
                                enabled = sherpaState.downloadingId == null,
                                onClick = { scope.launch { DesktopSherpaAsrEngine.downloadPack(DesktopSherpaModelPack.SPEAKER_VERIFY) } },
                            ) { Text("Download Speaker Check (38 MB)") }
                        } else {
                            OutlinedButton(
                                enabled = !enrollingVoice && !micTesting,
                                onClick = {
                                    enrollingVoice = true
                                    scope.launch {
                                        val res = DesktopAudioInputService.recordTestClip(3_500L)
                                        micTestSummary = if (DesktopSherpaAsrEngine.enrollOwnerVoice(res.pcm16k)) "Voiceprint saved ✓" else "Enrollment failed"
                                        enrollingVoice = false
                                    }
                                },
                            ) { Text(if (enrollingVoice) "Recording..." else "Enroll My Voice") }
                        }
                        DeskDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = textCommandInput, onValueChange = { textCommandInput = it }, placeholder = { Text("Run text command") }, singleLine = true, modifier = Modifier.weight(1f))
                            Button(enabled = textCommandInput.isNotBlank() && controller != null, onClick = { controller?.submitTextCommand(textCommandInput); textCommandInput = "" }) { Text("Run") }
                        }
                        DeskDivider()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(value = shortcutPhrase, onValueChange = { shortcutPhrase = it }, placeholder = { Text("Phrase") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = shortcutPlaylist, onValueChange = { shortcutPlaylist = it }, placeholder = { Text("Playlist") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = shortcutVolume, onValueChange = { shortcutVolume = it.filter(Char::isDigit).take(3) }, placeholder = { Text("Vol") }, singleLine = true, modifier = Modifier.width(72.dp))
                            OutlinedButton(enabled = shortcutPhrase.isNotBlank() && shortcutPlaylist.isNotBlank(), onClick = { DesktopAssistantSettings.saveCustomShortcut(shortcutPhrase, shortcutPlaylist, shortcutVolume.toIntOrNull()); shortcutPhrase = ""; shortcutPlaylist = ""; shortcutVolume = "" }) { Text("Add") }
                        }
                        customShortcuts.forEach { (phrase, target) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("\"$phrase\" -> $target", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                TextButton(onClick = { DesktopAssistantSettings.removeCustomShortcut(phrase) }) { Text("Remove") }
                            }
                        }
                        DeskDivider()
                        DeskToggleRow(title = "Start with Windows", subtitle = "OFF by default", checked = startWithWindows, onCheckedChange = { DesktopAssistantSettings.setStartWithWindows(it); onSettingsMutated() })
                        DeskDivider()
                        DeskToggleRow(title = "Pause on Call / Other Mic App", subtitle = "Auto-pause during calls", checked = pauseOnOtherMicApp, onCheckedChange = { DesktopAssistantSettings.setPauseOnOtherMicApp(it); onSettingsMutated() })
                    }
                }
            }
        }

        // 6) Wake Word & Listening (Hands-free OFF by default)
        DeskGroupCard("Wake & Listening") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s("vio_wake_name"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        if (handsFree && handsFreeAsleep) {
                            "Asleep after 3m pause · Play music or click the Vio mic to wake."
                        } else {
                            "Call with \"Hey ${wakeWord.displayName}\" (powered by sherpa-onnx KWS & Silero VAD)."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                VetroDropdown(
                    selected = wakeWord,
                    options = WakeWord.entries,
                    labelFor = { it.displayName },
                    onSelect = { w ->
                        DesktopAssistantSettings.setWakeWord(w)
                        onSettingsMutated()
                    },
                )
            }
            DeskDivider()
            DeskToggleRow(
                title = s("vio_hands_free"),
                subtitle = s("vio_hands_free_sub"),
                checked = handsFree,
                onCheckedChange = { DesktopAssistantSettings.setHandsFreeEnabled(it); onSettingsMutated() },
            )
            if (handsFree) {
                DeskDivider()
                DeskToggleRow(
                    title = s("vio_keep_min"),
                    subtitle = s("vio_keep_min_sub"),
                    checked = keepMinimized,
                    onCheckedChange = { DesktopAssistantSettings.setKeepListeningMinimized(it); onSettingsMutated() },
                )
                DeskDivider()
                DeskToggleRow(
                    title = "Let Other Apps Use Mic",
                    subtitle = "Automatically pause hands-free wake listening whenever another app (like voice typing or Discord) uses your microphone",
                    checked = yieldMicToOtherApps,
                    onCheckedChange = { DesktopAssistantSettings.setYieldMicToOtherApps(it); onSettingsMutated() },
                )
                DeskDivider()
                DeskToggleRow(
                    title = "Auto-Sleep After 3m Pause",
                    subtitle = "Pause wake listening after 3 minutes of idle pause; resumes when you play music or tap Vio",
                    checked = autoSleepEnabled,
                    onCheckedChange = { DesktopAssistantSettings.setAutoSleepEnabled(it); onSettingsMutated() },
                )
            }
            DeskDivider()
            DeskToggleRow(
                title = s("vio_wake_ack"),
                subtitle = s("vio_wake_ack_sub"),
                checked = wakeAckEnabled,
                onCheckedChange = { DesktopAssistantSettings.setWakeAckEnabled(it); onSettingsMutated() },
            )
            DeskDivider()
            DeskToggleRow(
                title = s("vio_barge_in"),
                subtitle = s("vio_barge_in_sub"),
                checked = bargeInEnabled,
                onCheckedChange = { DesktopAssistantSettings.setBargeInEnabled(it); onSettingsMutated() },
            )
            DeskDivider()
            DeskToggleRow(
                title = s("vio_continuous"),
                subtitle = s("vio_continuous_sub"),
                checked = continuous,
                onCheckedChange = { DesktopAssistantSettings.setContinuousConversation(it); onSettingsMutated() },
            )
            DeskDivider()
            val sensitivityLabel = when {
                kwsBoostScore >= 3.18f -> "Loud Music"
                kwsBoostScore < 2.95f -> "Quiet Room"
                else -> "Balanced"
            }
            DeskActionRow(
                title = "Wake Sensitivity",
                subtitle = "Tune wake-word detection for quiet rooms or speaker playback",
                value = sensitivityLabel,
                onClick = {
                    when {
                        kwsBoostScore < 2.95f -> {
                            DesktopAssistantSettings.setKwsBoostScore(3.10f)
                            DesktopAssistantSettings.setKwsThreshold(0.058f)
                        }
                        kwsBoostScore < 3.18f -> {
                            DesktopAssistantSettings.setKwsBoostScore(3.25f)
                            DesktopAssistantSettings.setKwsThreshold(0.050f)
                        }
                        else -> {
                            DesktopAssistantSettings.setKwsBoostScore(2.70f)
                            DesktopAssistantSettings.setKwsThreshold(0.085f)
                        }
                    }
                    onSettingsMutated()
                },
            )
        }

        // 3) Voice Response (Female / Male Selection, 5 Presets & Neural Packs)
        DeskGroupCard("Voice Response") {
            DeskToggleRow(
                title = s("vio_speak_answers"),
                subtitle = "Automatically switches language & uses your chosen Male/Female neural voice.",
                checked = speakAnswers,
                onCheckedChange = { DesktopAssistantSettings.setSpeakResponses(it); onSettingsMutated() },
            )
            DeskDivider()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Voice Gender", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Used across English, Hindi, Spanish, Portuguese & French", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                VetroDropdown(
                    selected = voiceGender,
                    options = VoiceGender.entries,
                    labelFor = { it.label },
                    onSelect = { g ->
                        DesktopAssistantSettings.setVoiceGender(g)
                        onSettingsMutated()
                    },
                )
            }
            VioVoicePreset.entries.forEach { preset ->
                DeskDivider()
                val sel = voicePreset == preset
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            DesktopAssistantSettings.setVoicePreset(preset)
                            onSettingsMutated()
                        }
                        .padding(vertical = 4.dp),
                ) {
                    Icon(
                        if (sel) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (voicePreset == VioVoicePreset.CUSTOM_API) {
                DeskDivider()
                DeskVoiceByokPanel(
                    byokService = byokService,
                    openAiVoice = openAiVoice,
                    geminiVoice = geminiVoice,
                    onSelectByokService = { DesktopAssistantSettings.setByokTtsService(it); onSettingsMutated() },
                    onSelectOpenAi = { DesktopAssistantSettings.setOpenAiVoice(it); onSettingsMutated() },
                    onSelectGemini = { DesktopAssistantSettings.setGeminiVoice(it); onSettingsMutated() },
                )
            }
            DeskDivider()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Voice Speed (${String.format(Locale.US, "%.2fx", voicePace)})", style = MaterialTheme.typography.bodyMedium)
                VetroSlider(value = voicePace, onValueChange = { DesktopAssistantSettings.setVoicePace(it) }, valueRange = 0.8f..1.25f, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    controller?.previewSelectedVoice(voicePreset)
                        ?: scope.launch { ttsEngine.previewPreset(voicePreset, wakeWord.displayName, uiLang, voiceGender) }
                }) {
                    Text(s("vio_preview_voice"))
                }
            }
            DeskDivider()
            var showVoicePacks by remember { mutableStateOf(false) }
            DeskActionRow(
                title = "Optional Neural Voice Packs",
                subtitle = "Windows OS Voice (Built-in) + ARIA Edge Neural work automatically with zero downloads",
                value = if (whisperStatus.supertonicInstalled || whisperStatus.kokoroInstalled) "Ready" else "Optional",
                valueIsBadge = whisperStatus.supertonicInstalled || whisperStatus.kokoroInstalled,
                expanded = showVoicePacks,
                onClick = { showVoicePacks = !showVoicePacks },
            )
            if (showVoicePacks) {
                whisperStatus.ttsDetail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                if (whisperStatus.ttsDownloading) {
                    LinearProgressIndicator(progress = { whisperStatus.ttsProgress }, modifier = Modifier.fillMaxWidth())
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !whisperStatus.ttsDownloading && !whisperStatus.supertonicInstalled,
                        onClick = { scope.launch { DesktopSherpaTtsEngine.downloadSupertonic3(); onSettingsMutated() } },
                    ) {
                        Text(if (whisperStatus.supertonicInstalled) "Supertonic 3 Ready ✓" else "Download Supertonic 3 (139 MB)")
                    }
                    OutlinedButton(
                        enabled = !whisperStatus.ttsDownloading && !whisperStatus.kokoroInstalled,
                        onClick = { scope.launch { DesktopSherpaTtsEngine.downloadKokoroV1(); onSettingsMutated() } },
                    ) {
                        Text(if (whisperStatus.kokoroInstalled) "Kokoro-82M Ready ✓" else "Download Kokoro-82M (126 MB)")
                    }
                    if ((whisperStatus.supertonicInstalled || whisperStatus.kokoroInstalled) && !whisperStatus.ttsDownloading) {
                        TextButton(onClick = { DesktopSherpaTtsEngine.deleteNeuralPacks(); onSettingsMutated() }) {
                            Text("Remove Voice Packs")
                        }
                    }
                }
            }
        }

        // 4) Understanding & Languages
        DeskGroupCard("Understanding & Languages") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(s("vio_spoken_lang"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                VetroDropdown(
                    selected = speechLang,
                    options = AssistantLanguage.entries,
                    labelFor = { it.label },
                    onSelect = { langOpt ->
                        DesktopAssistantSettings.setSpeechLanguage(langOpt)
                        onSettingsMutated()
                    },
                )
            }
            DeskDivider()
            Text(s("vio_speech_engine"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            val hasAnyApiKey = groqKey.isNotBlank() || geminiKey.isNotBlank() || openAiKey.isNotBlank()
            val visibleSttEngines = DesktopSttProvider.entries.filter {
                it != DesktopSttProvider.GROQ_WHISPER || hasAnyApiKey
            }
            visibleSttEngines.forEachIndexed { idx, eng ->
                if (idx > 0) DeskDivider()
                val sel = sttProvider == eng
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { DesktopAssistantSettings.setSttProvider(eng); onSettingsMutated() }
                        .padding(vertical = 4.dp),
                ) {
                    Icon(
                        if (sel) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(eng.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        Text(eng.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            DeskDivider()
            DeskActionRow(
                title = "Offline Whisper Desktop Models",
                subtitle = if (installedCount > 0) "${whisperTier.label} installed" else "Optional local GGML Whisper model on this PC",
                value = if (installedCount > 0) "Ready" else "Manage",
                valueIsBadge = installedCount > 0,
                onClick = { showWhisperModels = true },
            )
        }

        if (showWhisperModels) {
            Dialog(onDismissRequest = { showWhisperModels = false }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1A1D),
                    border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.width(560.dp),
                ) {
                    Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Offline Whisper Desktop Models", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showWhisperModels = false }) { Text("Close") }
                        }
                        DeskWhisperModelsPanel(
                            selectedTier = whisperTier,
                            status = whisperStatus,
                            onSelectTier = { DesktopAssistantSettings.setDesktopWhisperTier(it); onSettingsMutated() },
                            onDownloadTier = { t -> scope.launch { DesktopWhisperManager.downloadTier(t); onSettingsMutated() } },
                            onRemoveTier = { t -> DesktopWhisperManager.removeTier(t); onSettingsMutated() },
                            onDownloadLlm = { tier -> scope.launch { DesktopLocalLlmEngine.downloadLocalLlm(tier); onSettingsMutated() } },
                            onRemoveLlm = { DesktopLocalLlmEngine.deleteLocalLlm(); onSettingsMutated() },
                        )
                    }
                }
            }
        }

        // 5) Look, Button Style & Animations
        DeskGroupCard("Appearance & Overlay Animation") {
            Text("Overlay Animation Style", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            AssistantAnimationPreset.entries.forEachIndexed { idx, preset ->
                if (idx > 0) DeskDivider()
                val sel = animPreset == preset
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { DesktopAssistantSettings.setAnimationPreset(preset); onSettingsMutated() }
                        .padding(vertical = 4.dp),
                ) {
                    Icon(
                        if (sel) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        Text(preset.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 6) API Keys, Feedback & Diagnostics
        DeskGroupCard("API Keys, Feedback & Diagnostics") {
            DeskToggleRow(
                title = s("vio_qa_toggle"),
                subtitle = s("vio_qa_sub"),
                checked = llmFallback,
                onCheckedChange = { DesktopAssistantSettings.setLlmFallbackEnabled(it); onSettingsMutated() },
            )
            DeskDivider()
            DeskActionRow(
                title = "API Keys",
                subtitle = if (configuredKeys.isEmpty()) "Groq / Gemini / OpenAI / Custom TTS keys" else "Configured: ${configuredKeys.joinToString(", ")}",
                value = if (configuredKeys.isEmpty()) "Configure" else "Ready",
                valueIsBadge = configuredKeys.isNotEmpty(),
                onClick = { showApiKeysDialog = true },
            )
            DeskDivider()
            DeskActionRow(
                title = s("vio_copy_log"),
                subtitle = if (debugCopied) "Copied redacted debug log to clipboard" else "Copies redacted troubleshooting diagnostics (API keys & paths stripped)",
                value = if (debugCopied) "Copied ✓" else "Copy",
                valueIsBadge = debugCopied,
                onClick = {
                    val logText = DesktopAssistantSettings.buildRedactedDebugLog()
                    runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(logText), null) }
                    debugCopied = true
                },
            )
        }

        if (showApiKeysDialog) {
            Dialog(onDismissRequest = { showApiKeysDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF1A1A1D),
                    border = BorderStroke(0.85.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.width(560.dp),
                ) {
                    Column(modifier = Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("API Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showApiKeysDialog = false }) { Text("Close") }
                        }
                        DeskApiKeysPanel(
                            groqKey = groqKey,
                            geminiKey = geminiKey,
                            openAiKey = openAiKey,
                            ttsKey = ttsKey,
                            onSave = { g, gem, oai, t ->
                                DesktopAssistantSettings.setGroqKey(g)
                                DesktopAssistantSettings.setGeminiKey(gem)
                                DesktopAssistantSettings.setOpenAiKey(oai)
                                DesktopAssistantSettings.setTtsKey(t)
                                onSettingsMutated()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopVioOnboardingDialog(
    controller: DesktopVioController?,
    wakeWord: WakeWord,
    onDismiss: () -> Unit,
    onComplete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val uiLang = DesktopL10n.activeLang()
    val phrases = remember(uiLang, wakeWord) { DesktopL10n.calibrationPhrases(uiLang, wakeWord.displayName) }
    var phraseIdx by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var phraseGlow by remember { mutableFloatStateOf(0f) }
    var audioLvl by remember { mutableFloatStateOf(0f) }
    var status by remember(uiLang) { mutableStateOf(DesktopL10n.t(uiLang, "ob_idle_hint")) }
    var micBlocked by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            controller?.resumeAfterCalibration()
        }
    }

    Dialog(onDismissRequest = { if (!running) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = glassContainerColor(0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
            modifier = Modifier.width(460.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(22.dp)) {
                Text(
                    DesktopL10n.f(uiLang, "ob_teach_title", wakeWord.displayName, phraseIdx + 1, phrases.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                val phrase = phrases.getOrElse(phraseIdx) { phrases.last() }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        Text(DesktopL10n.t(uiLang, "ob_say"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        val words = remember(phrase) { phrase.split(" ") }
                        val litCount = (phraseGlow * words.size).toInt().coerceIn(0, words.size)
                        val annotated = buildAnnotatedString {
                            words.forEachIndexed { idx, w ->
                                withStyle(
                                    SpanStyle(
                                        color = if (idx < litCount) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                                        fontWeight = if (idx < litCount) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                ) { append(w) }
                                if (idx < words.lastIndex) append(" ")
                            }
                        }
                        Text(annotated, fontSize = 19.sp, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { audioLvl }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape))
                Spacer(Modifier.height(8.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = if (micBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (micBlocked) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { DesktopWakeDetector.openWindowsMicPrivacySettings() }) {
                        Text("Open Windows Microphone Privacy Settings")
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    enabled = !running,
                    onClick = {
                        running = true
                        micBlocked = false
                        scope.launch {
                            controller?.pauseForCalibration()
                            val detector = DesktopWakeDetector()
                            val (micOk, micMsg) = detector.testMicAccessAndLevel()
                            if (!micOk) {
                                micBlocked = true
                                status = micMsg
                                running = false
                                return@launch
                            }
                            val rmsSamples = ArrayList<Float>()
                            var idx = phraseIdx
                            while (idx < phrases.size) {
                                phraseIdx = idx; phraseGlow = 0f
                                status = DesktopL10n.f(uiLang, "ob_auto_listening", idx + 1, phrases.size)
                                val pText = phrases[idx]
                                val sample = detector.measureOnboardingVoiceSample(
                                    onProgress = { g -> phraseGlow = g },
                                    onLevel = { l -> audioLvl = l },
                                    expectedWordCount = pText.split(" ").size,
                                )
                                if (sample == null) {
                                    status = DesktopL10n.t(uiLang, "didnt_catch")
                                    running = false
                                    return@launch
                                }
                                var heard = ""
                                val groq = DesktopAssistantSettings.groqKey.value.trim()
                                if (groq.isNotEmpty()) {
                                    val r = DesktopGroqWhisperAdapter.transcribe(sample.wav, wakeWord.displayName, "auto")
                                    if (r is SttResult.Success) {
                                        heard = r.text.trim()
                                    }
                                }
                                if (heard.isBlank()) {
                                    heard = DesktopVoskEngine.transcribeOpenPcm(sample.pcm, "en").orEmpty().trim()
                                }
                                if (heard.isNotBlank() && !isDesktopCalibrationPhraseMatch(heard, pText, wakeWord)) {
                                    status = "Heard \"$heard\" — please read: \"$pText\""
                                    delay(550)
                                    continue
                                }
                                if (heard.isNotBlank()) {
                                    val aliases = WakeWordMatcher.extractLearnedAliases(heard, wakeWord)
                                    if (aliases.isNotEmpty()) DesktopAssistantSettings.recordLearnedAlias(wakeWord, aliases)
                                }
                                phraseGlow = 1f
                                rmsSamples += sample.meanRms
                                delay(220)
                                idx++
                            }
                            DesktopAssistantSettings.setCalibrationResult(rmsSamples.average().toFloat().coerceAtLeast(180f))
                            status = DesktopL10n.t(uiLang, "ob_cal_done")
                            delay(500)
                            running = false
                            controller?.resumeAfterCalibration()
                            onComplete()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (running) DesktopL10n.f(uiLang, "ob_auto_listening", phraseIdx + 1, phrases.size) else DesktopL10n.t(uiLang, "ob_start_cal")) }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    TextButton(enabled = !running, onClick = onDismiss) { Text(DesktopL10n.t(uiLang, "close")) }
                    TextButton(enabled = !running, onClick = { DesktopAssistantSettings.setOnboardingDone(true); onComplete() }) {
                        Text(DesktopL10n.t(uiLang, "skip"))
                    }
                }
            }
        }
    }
}

@Composable
private fun DeskWhisperModelsPanel(
    selectedTier: DesktopWhisperModelTier,
    status: DesktopWhisperDownloadStatus,
    onSelectTier: (DesktopWhisperModelTier) -> Unit,
    onDownloadTier: (DesktopWhisperModelTier) -> Unit,
    onRemoveTier: (DesktopWhisperModelTier) -> Unit,
    onDownloadLlm: (DesktopLocalLlmTier) -> Unit,
    onRemoveLlm: () -> Unit,
) {
    DeskGroupCard("Offline Speech & Local Q&A Models") {
        Text("Whisper models run offline with library song/artist biasing alongside sherpa-onnx wake detection.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DesktopWhisperModelTier.entries.forEach { tier ->
            val isSel = selectedTier == tier
            val isInstalled = tier.id in status.installedTiers
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else glassContainerColor(0.28f))
                    .border(1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .clickable { onSelectTier(tier) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tier.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium)
                    Text(if (isInstalled) "Installed on this PC ✓" else "Optional download · ${tier.sizeLabel}", style = MaterialTheme.typography.labelSmall, color = if (isInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isInstalled) {
                    TextButton(enabled = !status.downloading, onClick = { onRemoveTier(tier) }) { Text("Remove") }
                } else {
                    OutlinedButton(enabled = !status.downloading, onClick = { onDownloadTier(tier) }) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (status.downloading) "${(status.progress * 100).toInt()}%" else "Download")
                    }
                }
            }
        }
        if (status.downloading) LinearProgressIndicator(progress = { status.progress }, modifier = Modifier.fillMaxWidth())
        status.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }

        DeskDivider()
        Text("Local Laptop Q&A Model (Ollama / Qwen 2.5)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        val ollamaHint = status.ollamaModel?.let { "Ollama running locally ($it) ✓" }
            ?: if (status.localLlmInstalled) "Qwen 2.5 Offline GGUF Ready ✓" else "Download Qwen 2.5 for 100% offline general answers, or run Ollama"
        Text(ollamaHint, style = MaterialTheme.typography.labelSmall, color = if (status.ollamaModel != null || status.localLlmInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        if (status.llmDownloading) LinearProgressIndicator(progress = { status.llmProgress }, modifier = Modifier.fillMaxWidth())
        status.llmDetail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!status.localLlmInstalled) {
                OutlinedButton(enabled = !status.llmDownloading, onClick = { onDownloadLlm(DesktopLocalLlmTier.QWEN_0_5B) }) {
                    Text("Qwen 2.5 0.5B (398 MB)")
                }
                OutlinedButton(enabled = !status.llmDownloading, onClick = { onDownloadLlm(DesktopLocalLlmTier.QWEN_1_5B) }) {
                    Text("Qwen 2.5 1.5B (986 MB)")
                }
            } else {
                TextButton(enabled = !status.llmDownloading, onClick = onRemoveLlm) { Text("Remove Local Q&A Model") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeskVoiceByokPanel(
    byokService: ByokTtsService,
    openAiVoice: String,
    geminiVoice: String,
    onSelectByokService: (ByokTtsService) -> Unit,
    onSelectOpenAi: (String) -> Unit,
    onSelectGemini: (String) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text("Voice Service", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        VetroDropdown(
            selected = byokService,
            options = ByokTtsService.entries,
            labelFor = { it.label },
            onSelect = onSelectByokService,
        )
    }
    if (byokService == ByokTtsService.OPENAI || byokService == ByokTtsService.GEMINI) {
        val list = if (byokService == ByokTtsService.GEMINI) VioVoiceCatalog.geminiVoices else VioVoiceCatalog.openAiVoices
        val activeV = if (byokService == ByokTtsService.GEMINI) geminiVoice.ifBlank { "Aoede" } else openAiVoice.ifBlank { "nova" }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Voice", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            VetroDropdown(
                selected = list.firstOrNull { it == activeV } ?: list.first(),
                options = list,
                labelFor = { it },
                onSelect = { vn ->
                    if (byokService == ByokTtsService.GEMINI) onSelectGemini(vn) else onSelectOpenAi(vn)
                },
            )
        }
    }
}

@Composable
private fun DeskApiKeysPanel(
    groqKey: String,
    geminiKey: String,
    openAiKey: String,
    ttsKey: String,
    onSave: (String, String, String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val uiLang = DesktopL10n.activeLang()
    fun s(k: String) = DesktopL10n.t(uiLang, k)
    var groqDraft by remember(groqKey) { mutableStateOf(groqKey) }
    var geminiDraft by remember(geminiKey) { mutableStateOf(geminiKey) }
    var openAiDraft by remember(openAiKey) { mutableStateOf(openAiKey) }
    var ttsDraft by remember(ttsKey) { mutableStateOf(ttsKey) }
    var showKeys by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var saveStatus by remember { mutableStateOf<String?>(null) }
    val vis = if (showKeys) VisualTransformation.None else PasswordVisualTransformation()

    DeskGroupCard(s("vio_keys_title")) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Encrypted locally with AES-256-GCM under ~/.vetrowave", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            TextButton(onClick = { showKeys = !showKeys }) { Text(if (showKeys) s("vio_hide") else s("vio_show")) }
        }
        OutlinedTextField(value = groqDraft, onValueChange = { groqDraft = it; onSave(it, geminiDraft, openAiDraft, ttsDraft); saveStatus = null }, label = { Text(s("vio_groq_label")) }, placeholder = { Text("gsk_...") }, singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = geminiDraft, onValueChange = { geminiDraft = it; onSave(groqDraft, it, openAiDraft, ttsDraft); saveStatus = null }, label = { Text(s("vio_opt_gemini")) }, placeholder = { Text("AIza...") }, singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = openAiDraft, onValueChange = { openAiDraft = it; onSave(groqDraft, geminiDraft, it, ttsDraft); saveStatus = null }, label = { Text(s("vio_opt_openai")) }, placeholder = { Text("sk-...") }, singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = ttsDraft, onValueChange = { ttsDraft = it; onSave(groqDraft, geminiDraft, openAiDraft, it); saveStatus = null }, label = { Text(s("vio_opt_tts")) }, singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth())
        testStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        saveStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                enabled = !testing,
                onClick = {
                    testing = true; testStatus = null
                    scope.launch {
                        val r = DesktopGroqWhisperAdapter.testApiKey(groqDraft)
                        testStatus = when (r) {
                            is KeyTestResult.Ok -> r.detail
                            is KeyTestResult.Failed -> r.reason
                        }
                        testing = false
                    }
                },
            ) { Text(if (testing) s("vio_testing") else s("vio_test_key")) }
            Spacer(Modifier.weight(1f))
            Button(onClick = { onSave(groqDraft, geminiDraft, openAiDraft, ttsDraft); saveStatus = "Saved ✓" }) { Text("Save") }
        }
    }
}

@Composable
internal fun DeskFeedbackPanel(
    uiLang: String = DesktopL10n.activeLang(),
    wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
    sttProvider: DesktopSttProvider = DesktopAssistantSettings.sttProvider.value,
) {
    fun s(k: String) = DesktopL10n.t(uiLang, k)
    var fbSongs by remember { mutableStateOf("") }
    var fbNotes by remember { mutableStateOf("") }
    var fbStatus by remember { mutableStateOf<String?>(null) }

    DeskGroupCard(s("fb_title")) {
        Text(s("fb_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(value = fbSongs, onValueChange = { fbSongs = it; fbStatus = null }, label = { Text(s("fb_songs_label")) }, placeholder = { Text(s("fb_songs_hint")) }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = fbNotes, onValueChange = { fbNotes = it; fbStatus = null }, label = { Text(s("fb_notes_label")) }, placeholder = { Text(s("fb_notes_hint")) }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
        fbStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val sSongs = fbSongs.trim()
                    val sNotes = fbNotes.trim()
                    if (sSongs.isEmpty() && sNotes.isEmpty()) {
                        fbStatus = s("fb_empty")
                        return@Button
                    }
                    val subject = if (sSongs.isNotEmpty()) "VetroWave Desktop Feedback — Song Report (${sSongs.take(45)})" else "VetroWave Desktop Feedback"
                    val body = buildString {
                        appendLine("=== VetroWave Desktop Feedback ===")
                        appendLine("OS: ${System.getProperty("os.name")} ${System.getProperty("os.version")}")
                        appendLine("Vio Wake Word: ${wakeWord.displayName}")
                        appendLine("Speech Engine: ${sttProvider.label}")
                        appendLine()
                        if (sSongs.isNotEmpty()) { appendLine("[Songs Vio Didn't Play]"); appendLine(sSongs); appendLine() }
                        if (sNotes.isNotEmpty()) { appendLine("[Other Feedback / Issues]"); appendLine(sNotes); appendLine() }
                        appendLine("[Redacted Vio Diagnostics Log]")
                        appendLine(DesktopAssistantSettings.buildRedactedDebugLog())
                        // Attach any recent app crash logs / log files from ~/.vetrowave
                        val home = me.priyanshu.vetrowave.desktop.state.DesktopSettings.homeDir
                        val crashFiles = runCatching {
                            home.walkTopDown().maxDepth(2)
                                .filter { it.isFile && (it.name.endsWith(".log", true) || it.name.contains("crash", true)) }
                                .sortedByDescending { it.lastModified() }
                                .take(3)
                                .toList()
                        }.getOrDefault(emptyList())
                        if (crashFiles.isNotEmpty()) {
                            appendLine()
                            appendLine("[App Crash / Session Logs]")
                            crashFiles.forEach { f ->
                                appendLine("--- ${f.name} ---")
                                appendLine(runCatching { f.readText().takeLast(2000) }.getOrDefault("(unreadable)"))
                            }
                        }
                    }
                    fun mailEnc(v: String) = java.net.URLEncoder.encode(v, "UTF-8").replace("+", "%20")
                    val boundedBody = if (body.length > 3500) body.take(3500) + "\n...(truncated; full log copied to clipboard)" else body
                    runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(body), null) }
                    val uri = java.net.URI("mailto:zeusliveff@gmail.com?subject=${mailEnc(subject)}&body=${mailEnc(boundedBody)}")
                    val sent = runCatching {
                        if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.MAIL)) {
                            java.awt.Desktop.getDesktop().mail(uri); true
                        } else false
                    }.getOrDefault(false)
                    if (!sent) {
                        val gmailUrl = "https://mail.google.com/mail/?view=cm&fs=1&to=zeusliveff@gmail.com&su=${mailEnc(subject)}&body=${mailEnc(boundedBody)}"
                        val webOk = runCatching {
                            if (java.awt.Desktop.isDesktopSupported()) { java.awt.Desktop.getDesktop().browse(java.net.URI(gmailUrl)); true } else false
                        }.getOrDefault(false)
                        if (!webOk) {
                            runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection("To: zeusliveff@gmail.com\nSubject: $subject\n\n$body"), null) }
                            fbStatus = "Copied formatted feedback + debug log for zeusliveff@gmail.com"
                            return@Button
                        }
                    }
                    fbStatus = "Opened pre-formatted email with debug log for zeusliveff@gmail.com ✓"
                },
            ) { Text(s("fb_send")) }
        }
    }
}

@Composable
private fun DeskGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val cardBg = if (dark) Color.Black.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.70f)
    val cardBorder = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                letterSpacing = 0.75.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            modifier = Modifier.padding(start = 6.dp, bottom = 7.dp),
        )
        Surface(
            color = cardBg,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.65.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun DeskDivider() {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    HorizontalDivider(thickness = 0.6.dp, color = if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
}

@Composable
private fun DeskToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val bg by animateColorAsState(
        targetValue = if (hovered) {
            if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
        } else Color.Transparent,
        animationSpec = tween(120),
        label = "deskToggleHover",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .hoverable(interactionSource = interaction)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DeskVetroSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun DeskActionRow(
    title: String,
    subtitle: String,
    value: String,
    valueIsBadge: Boolean = false,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val bg by animateColorAsState(
        targetValue = if (hovered) {
            if (dark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
        } else Color.Transparent,
        animationSpec = tween(120),
        label = "deskActionHover",
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded == true) 90f else 0f,
        label = "deskActionArrowRot",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .hoverable(interactionSource = interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = if (valueIsBadge) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (valueIsBadge) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { rotationZ = arrowRotation },
        )
    }
}

@Composable
private fun DeskVetroSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    val accent = MaterialTheme.colorScheme.primary
    val brightAccent = (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f) > 0.78f
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val position by animateFloatAsState(targetValue = if (checked) 1f else 0f, animationSpec = spring(dampingRatio = 0.78f, stiffness = 700f), label = "deskSwPos")
    val stretch by animateFloatAsState(targetValue = if (pressed) 1.18f else 1f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f), label = "deskSwStr")
    val track by animateColorAsState(targetValue = if (checked) accent else Color(0xFF8E8E93).copy(alpha = if (dark) 0.36f else 0.22f), label = "deskSwTrack")
    val thumbColor = if (checked && brightAccent) Color(0xFF1C1C1E) else Color.White
    val trackW = 64.dp; val trackH = 28.dp; val thumbW = 40.dp; val thumbH = 24.dp; val pad = 2.dp
    Box(
        modifier = Modifier
            .size(trackW, trackH)
            .clip(CircleShape)
            .background(track)
            .toggleable(value = checked, interactionSource = interaction, indication = null, role = Role.Switch, onValueChange = onCheckedChange),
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

@Composable
private fun DeskPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else glassContainerColor(),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.85.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
        }
    }
}

internal fun DrawScope.drawDesktopExpoSiriFill(
    timeRad: Float,
    energy: Float,
    isDark: Boolean,
) {
    val w = size.width
    val h = size.height
    val amp = energy.coerceIn(0.32f, 1.35f)
    val baseAlpha = (if (isDark) 0.42f else 0.34f) * amp

    // Bottom edge glow lobes matching EXPO_SIRI_AGSL (Pink, Cyan, Orange, Violet)
    val c1x = w * (0.5f + 0.28f * sin(timeRad * 0.45f))
    val c2x = w * (0.5f + 0.30f * sin(timeRad * 0.33f + 2.1f))
    val c3x = w * (0.5f + 0.24f * sin(timeRad * 0.52f + 4.2f))
    drawCircle(brush = Brush.radialGradient(listOf(DeskSiriPink.copy(alpha = baseAlpha), Color.Transparent), Offset(c1x, h * 0.90f), w * 0.48f), center = Offset(c1x, h * 0.90f), radius = w * 0.48f)
    drawCircle(brush = Brush.radialGradient(listOf(DeskSiriCyan.copy(alpha = baseAlpha * 0.92f), Color.Transparent), Offset(c2x, h * 0.94f), w * 0.44f), center = Offset(c2x, h * 0.94f), radius = w * 0.44f)
    drawCircle(brush = Brush.radialGradient(listOf(DeskSiriViolet.copy(alpha = baseAlpha * 0.94f), Color.Transparent), Offset(c3x, h * 0.88f), w * 0.42f), center = Offset(c3x, h * 0.88f), radius = w * 0.42f)

    // Full-capsule spectral ribbon waves across the bottom glass capsule matching Phone Expo Siri AI
    val drift = timeRad * 2.2f
    val colors = listOf(DeskSiriRose, DeskSiriOrange, DeskSiriCyan, DeskSiriViolet)
    val steps = 72
    val midY = h * 0.64f
    colors.forEachIndexed { idx, col ->
        val path = Path()
        val ab = (idx / 3f - 0.5f) * 2.2f
        val waveAmp = h * 0.24f * amp * (0.82f + 0.18f * sin(timeRad + idx))
        for (i in 0..steps) {
            val u = i / steps.toFloat()
            val xN = u * 2f - 1f
            val env = cos((PI * 0.42f * abs(xN)).toFloat().coerceAtMost(1.48f)).pow(2)
            val y = midY - sin(xN * 1.6f + drift + ab) * waveAmp * env
            if (i == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, col.copy(alpha = 0.72f * amp.coerceAtMost(1f)), DeskSiriMagenta.copy(alpha = 0.76f * amp.coerceAtMost(1f)), Color.Transparent),
            ),
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, DeskSiriCyan.copy(alpha = 0.78f), DeskSiriPink.copy(alpha = 0.86f), DeskSiriViolet.copy(alpha = 0.78f), Color.Transparent),
        ),
        start = Offset(w * 0.06f, h - 1.5.dp.toPx()),
        end = Offset(w * 0.94f, h - 1.5.dp.toPx()),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round,
    )
}

internal fun DrawScope.drawDesktopIos9AttenuatedWave(timeRad: Float, energy: Float, isDark: Boolean) {
    val w = size.width
    val h = size.height
    val midY = h * 0.70f
    val colors = listOf(DeskSiriCyan, DeskSiriPink, DeskSiriViolet, DeskSiriRose)
    val steps = 96
    colors.forEachIndexed { idx, col ->
        val path = Path()
        val amp = h * 0.22f * energy.coerceIn(0.45f, 1.35f) * (0.76f + 0.24f * sin(timeRad * 1.25f + idx * 0.9f))
        val freqShift = idx * 1.05f
        val dirSign = if (idx % 2 == 0) 1f else -1f
        for (s in 0..steps) {
            val u = s.toFloat() / steps
            val xNorm = (u * 2f - 1f) * 2.6f
            val bell = (4f / (4f + xNorm * xNorm)).pow(3.4f)
            val edgeTaper = sin(u * PI).toFloat().pow(1.4f)
            val att = bell * edgeTaper
            val wave = sin(xNorm * 2.15f + timeRad * (2.2f + idx * 0.30f) + freqShift)
            val y = midY + dirSign * wave * amp * att
            if (s == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
        }
        drawPath(
            path = path,
            color = col.copy(alpha = if (isDark) 0.78f else 0.84f),
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

internal fun DrawScope.drawDesktopFluidDotsOrb(
    timeRad: Float,
    activity: Float,
    isDarkTint: Boolean,
    alphaScale: Float = 1f,
) {
    if (alphaScale <= 0.02f) return
    val cx = size.width * 0.5f
    val cy = size.height * 0.55f
    val baseRadius = size.minDimension * 0.26f * (0.85f + 0.2f * activity)
    val palette = listOf(DeskSiriPink, DeskSiriCyan, DeskSiriViolet, DeskSiriRose, DeskSiriMagenta, Color(0xFF818CF8))
    for (i in 0 until 6) {
        val fi = i.toFloat()
        val angle = (fi / 6f) * (2.0 * PI).toFloat() + timeRad * 0.72f
        val orbitMod = 1f + 0.22f * sin(timeRad * 1.4f + fi * 1.1f) * activity
        val radial = baseRadius * orbitMod * (if (i % 2 == 0) 0.92f else 0.78f)
        val dotPos = Offset(cx + cos(angle) * radial, cy + sin(angle) * radial)
        val dotR = size.minDimension * (0.11f + 0.03f * sin(timeRad * 1.8f + fi))
        val dotCol = palette[i % palette.size]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (isDarkTint) 0.85f else 0.72f) * alphaScale),
                    dotCol.copy(alpha = 0.78f * alphaScale),
                    dotCol.copy(alpha = 0.0f),
                ),
                center = dotPos,
                radius = dotR * 1.8f,
            ),
            center = dotPos,
            radius = dotR * 1.8f,
        )
    }
}

internal fun isDesktopCalibrationPhraseMatch(
    heardRaw: String,
    expectedPhrase: String,
    wakeWord: WakeWord,
): Boolean {
    val normRegex = Regex("[^\\p{L}\\p{N}\\s]")
    val heardTokens = heardRaw.lowercase().replace(normRegex, " ").split(Regex("\\s+")).filter { it.isNotBlank() }
    val expectedTokens = expectedPhrase.lowercase().replace(normRegex, " ").split(Regex("\\s+")).filter { it.isNotBlank() }
    if (heardTokens.isEmpty() || expectedTokens.isEmpty()) return false
    if (heardTokens.distinct().size < 3 && expectedTokens.size >= 4) return false

    val fillers = setOf("my", "the", "a", "an", "to", "for", "hey", "is", "are", "me", "in", "on", "of", "and")
    val expectedContent = expectedTokens.filter { it !in fillers && it.length >= 2 }.ifEmpty { expectedTokens }
    var matchedContent = 0
    for (exp in expectedContent) {
        val hit = heardTokens.any { h ->
            h == exp || DesktopFuzzySongMatcher.similarity(h, exp) >= 0.72f
        }
        if (hit) matchedContent++
    }
    val hasWakeMatch = WakeWordMatcher.matchesWakePhrase(heardRaw, wakeWord) ||
        heardTokens.any { DesktopFuzzySongMatcher.similarity(it, wakeWord.displayName.lowercase()) >= 0.72f }
    val overlapRatio = matchedContent.toFloat() / expectedContent.size.coerceAtLeast(1).toFloat()
    return (overlapRatio >= 0.42f && matchedContent >= 2) || (hasWakeMatch && matchedContent >= 1 && heardTokens.size >= 3)
}
