package me.priyanshu.vetrowave.desktop.voice.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.priyanshu.vetrowave.desktop.state.DesktopL10n
import me.priyanshu.vetrowave.desktop.ui.desktopVetroGlass
import me.priyanshu.vetrowave.desktop.ui.glassContainerColor
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

private val DeskSiriPink = Color(0xFFFF72B6)
private val DeskSiriRose = Color(0xFFFB5697)
private val DeskSiriMagenta = Color(0xFFD946EF)
private val DeskSiriViolet = Color(0xFFA855F7)
private val DeskSiriCyan = Color(0xFF67E8F9)

@Composable
fun DesktopVioToolbarButton(
    state: DesktopAssistantUiState,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.betaEnabled) return
    val infinite = rememberInfiniteTransition(label = "deskVioBtn")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(if (reduceMotion) 8_000 else 3_200, easing = LinearEasing)),
        label = "deskVioPhase",
    )
    val phaseVal = if (reduceMotion) 0.8f else animPhase
    val ringAlpha by animateFloatAsState(
        targetValue = if (state.overlayVisible) 0.95f else if (state.handsFreeEnabled && state.windowFocused) 0.58f else 0.28f,
        animationSpec = tween(220),
        label = "deskRing",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(glassContainerColor(0.55f))
            .border(
                width = if (state.overlayVisible || state.handsFreeEnabled) 1.3.dp else 0.8.dp,
                brush = Brush.sweepGradient(
                    listOf(
                        DeskSiriCyan.copy(alpha = ringAlpha),
                        DeskSiriPink.copy(alpha = ringAlpha),
                        DeskSiriViolet.copy(alpha = ringAlpha),
                        DeskSiriRose.copy(alpha = ringAlpha),
                        DeskSiriCyan.copy(alpha = ringAlpha),
                    ),
                ),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
    ) {
        when (state.buttonStyle) {
            AssistantButtonStyle.FLUID_DOTS -> Canvas(Modifier.size(18.dp)) { drawDesktopFluidDots(phaseVal, if (state.overlayVisible) 0.9f else 0.25f) }
            AssistantButtonStyle.WAVE -> Canvas(Modifier.size(18.dp)) { drawDesktopMiniWave(phaseVal, if (state.overlayVisible) 0.95f else 0.42f) }
            AssistantButtonStyle.MIC_WAVE -> Icon(Icons.Rounded.Mic, contentDescription = state.wakeWord.displayName, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun DesktopSiriPerimeterGlow(
    visible: Boolean,
    audioLevel: Float,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 120 else 340),
        label = "deskPerimeterAlpha",
    )
    if (alpha <= 0.01f) return
    val infinite = rememberInfiniteTransition(label = "deskEdgeSweep")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4_200, easing = LinearEasing)),
        label = "deskEdgeDrift",
    )
    val phase = if (reduceMotion) 0f else drift

    Canvas(modifier = modifier.fillMaxSize()) {
        val boost = (0.58f + audioLevel * 0.42f) * alpha
        val c1 = DeskSiriPink.copy(alpha = 0.44f * boost)
        val c2 = DeskSiriMagenta.copy(alpha = 0.42f * boost)
        val c3 = DeskSiriViolet.copy(alpha = 0.44f * boost)
        val c4 = DeskSiriCyan.copy(alpha = 0.40f * boost)
        val c5 = DeskSiriRose.copy(alpha = 0.44f * boost)
        val shiftX = size.width * (0.5f + 0.14f * cos(phase))
        val shiftY = size.height * (0.5f + 0.14f * sin(phase))
        val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())
        drawRoundRect(
            brush = Brush.sweepGradient(
                colorStops = arrayOf(0.0f to c1, 0.25f to c4, 0.50f to c3, 0.75f to c2, 0.90f to c5, 1.0f to c1),
                center = Offset(shiftX, shiftY),
            ),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = 12.dp.toPx() * (0.85f + 0.3f * audioLevel)),
        )
    }
}

@Composable
fun DesktopVioBottomOverlay(
    state: DesktopAssistantUiState,
    reduceMotion: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiLang = DesktopL10n.activeLang()
    val enter = if (reduceMotion) fadeIn(tween(140)) else {
        fadeIn(tween(220)) + slideInVertically(spring(stiffness = 450f, dampingRatio = 0.68f)) { (it * 0.35f).toInt() } +
            scaleIn(spring(stiffness = 450f, dampingRatio = 0.72f), initialScale = 0.94f)
    }
    val exit = if (reduceMotion) fadeOut(tween(120)) else {
        fadeOut(tween(180)) + slideOutVertically(tween(190)) { (it * 0.25f).toInt() } + scaleOut(tween(180), targetScale = 0.95f)
    }

    AnimatedVisibility(visible = state.betaEnabled && state.overlayVisible, enter = enter, exit = exit, modifier = modifier) {
        val infinite = rememberInfiniteTransition(label = "deskWave")
        val wavePhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (20.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(16_000, easing = LinearEasing)),
            label = "deskWavePhase",
        )
        val livePhase = if (reduceMotion) 1.0f else wavePhase
        val morph by animateFloatAsState(
            targetValue = when (state.phase) {
                AssistantPhase.LISTENING, AssistantPhase.TRANSCRIBING, AssistantPhase.THINKING -> 1f
                AssistantPhase.CONFIRMED -> 0.55f
                else -> 0.22f
            },
            animationSpec = if (reduceMotion) tween(90) else spring(stiffness = 380f, dampingRatio = 0.75f),
            label = "deskMorph",
        )
        val shape = RoundedCornerShape(percent = 50)
        val dark = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
        val border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(listOf(DeskSiriPink.copy(alpha = 0.38f), DeskSiriViolet.copy(alpha = 0.32f), DeskSiriCyan.copy(alpha = 0.36f))),
        )

        Box(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 680.dp)
                .desktopVetroGlass(shape = shape, tintColor = glassContainerColor(if (dark) 0.72f else 0.78f), border = border, blurRadius = 32.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(DeskSiriPink.copy(alpha = 0.16f), DeskSiriViolet.copy(alpha = 0.18f), DeskSiriCyan.copy(alpha = 0.14f))))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Canvas(Modifier.size(8.dp)) { drawCircle(DeskSiriPink) }
                    Spacer(Modifier.width(6.dp))
                    Text("${state.wakeWord.displayName} · Beta", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
                }

                Box(modifier = Modifier.width(120.dp).height(34.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawDesktopMultiStrandWave(timeRad = livePhase, energy = maxOf(0.25f, state.audioLevel * 1.4f) * morph, isDark = dark)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (state.phase == AssistantPhase.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = state.transcript.ifBlank { DesktopL10n.f(uiLang, "overlay_hint", state.wakeWord.displayName) }
                    Text(text = sub, style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)).clickable(onClick = onDismiss),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = DesktopL10n.t(uiLang, "close"), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                }
            }
        }
    }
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
    val continuous by DesktopAssistantSettings.continuousConversation.collectAsState()
    val speechLang by DesktopAssistantSettings.speechLanguage.collectAsState()
    val buttonStyle by DesktopAssistantSettings.buttonStyle.collectAsState()
    val sttProvider by DesktopAssistantSettings.sttProvider.collectAsState()
    val ttsProvider by DesktopAssistantSettings.ttsProvider.collectAsState()
    val freeCloudVoice by DesktopAssistantSettings.freeCloudVoice.collectAsState()
    val byokService by DesktopAssistantSettings.byokTtsService.collectAsState()
    val openAiVoice by DesktopAssistantSettings.openAiVoice.collectAsState()
    val geminiVoice by DesktopAssistantSettings.geminiVoice.collectAsState()
    val voicePace by DesktopAssistantSettings.voicePace.collectAsState()
    val speakAnswers by DesktopAssistantSettings.speakResponses.collectAsState()
    val whisperBin by DesktopAssistantSettings.localWhisperBinaryPath.collectAsState()
    val whisperModel by DesktopAssistantSettings.localWhisperModelPath.collectAsState()
    val llmFallback by DesktopAssistantSettings.llmFallbackEnabled.collectAsState()
    val onboardingDone by DesktopAssistantSettings.onboardingDone.collectAsState()
    val groqKey by DesktopAssistantSettings.groqKey.collectAsState()
    val geminiKey by DesktopAssistantSettings.geminiKey.collectAsState()
    val openAiKey by DesktopAssistantSettings.openAiKey.collectAsState()
    val ttsKey by DesktopAssistantSettings.ttsKey.collectAsState()
    val piperStatus by DesktopAssistantSettings.piperStatus.collectAsState()
    val whisperStatus by DesktopAssistantSettings.whisperStatus.collectAsState()
    val whisperTier by DesktopAssistantSettings.desktopWhisperTier.collectAsState()
    val piperByLang by DesktopAssistantSettings.piperVoicesByLang.collectAsState()
    val piperVoices by DesktopPiperCatalog.voices.collectAsState()

    var groqDraft by remember(groqKey) { mutableStateOf(groqKey) }
    var geminiDraft by remember(geminiKey) { mutableStateOf(geminiKey) }
    var openAiDraft by remember(openAiKey) { mutableStateOf(openAiKey) }
    var ttsDraft by remember(ttsKey) { mutableStateOf(ttsKey) }
    var binDraft by remember(whisperBin) { mutableStateOf(whisperBin) }
    var modelDraft by remember(whisperModel) { mutableStateOf(whisperModel) }
    var showKeys by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testStatus by remember { mutableStateOf<String?>(null) }
    var showOnboarding by remember { mutableStateOf(false) }
    var piperQuery by remember { mutableStateOf("") }
    var piperFilter by remember { mutableStateOf("all") }
    var fbSongs by remember { mutableStateOf("") }
    var fbNotes by remember { mutableStateOf("") }
    var fbStatus by remember { mutableStateOf<String?>(null) }

    val ttsEngine = remember { controller?.ttsEngine ?: DesktopTtsEngine() }

    LaunchedEffect(ttsProvider) {
        if (ttsProvider == AssistantTtsProvider.PIPER_LOCAL) {
            DesktopPiperCatalog.ensureLoaded()
        }
    }

    if (showOnboarding) {
        DesktopVioOnboardingDialog(
            wakeWord = wakeWord,
            onDismiss = { showOnboarding = false },
            onComplete = {
                showOnboarding = false
                onSettingsMutated()
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        DeskVioCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s("vio_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(s("vio_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = betaEnabled,
                    onCheckedChange = {
                        DesktopAssistantSettings.setBetaEnabled(it)
                        onSettingsMutated()
                        if (it && !onboardingDone) showOnboarding = true
                    },
                )
            }
        }

        if (!betaEnabled) return@Column

        DeskVioCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(s("vio_setup"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(s("vio_setup_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { showOnboarding = true }) {
                    Text(if (onboardingDone) s("vio_calibrated") else s("vio_setup_btn"))
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Text(s("vio_wake_name"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WakeWord.entries.forEach { word ->
                    val role = if (word.gender == VoiceGender.FEMALE) s("female") else s("male")
                    DeskPill("${word.displayName} · $role", selected = wakeWord == word) {
                        DesktopAssistantSettings.setWakeWord(word)
                        controller?.previewWakeWordAck(word)
                        onSettingsMutated()
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(s("vio_hands_free"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(s("vio_hands_free_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = handsFree, onCheckedChange = { DesktopAssistantSettings.setHandsFreeEnabled(it); onSettingsMutated() })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(s("vio_continuous"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(s("vio_continuous_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = continuous, onCheckedChange = { DesktopAssistantSettings.setContinuousConversation(it); onSettingsMutated() })
            }
        }

        DeskVioCard {
            Text(s("vio_spoken_lang"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistantLanguage.entries.forEach { lang ->
                    DeskPill(lang.label, selected = speechLang == lang) {
                        DesktopAssistantSettings.setSpeechLanguage(lang); onSettingsMutated()
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Text(s("vio_speech_engine"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistantButtonStyle.entries.forEach { st ->
                    DeskPill(st.label, selected = buttonStyle == st) {
                        DesktopAssistantSettings.setButtonStyle(st); onSettingsMutated()
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DesktopSttProvider.entries.forEach { stt ->
                    DeskPill(stt.label, selected = sttProvider == stt) {
                        DesktopAssistantSettings.setSttProvider(stt); onSettingsMutated()
                    }
                }
            }
            if (sttProvider == DesktopSttProvider.LOCAL_WHISPER_HOOK || sttProvider == DesktopSttProvider.SMART_AUTO) {
                Spacer(Modifier.height(10.dp))
                Text("Whisper Model (Laptop / Desktop)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Choose Turbo (1.6 GB), Compact Turbo (0.6 GB), or Base (0.1 GB). Runs locally via auto-downloaded whisper-cli.exe or falls back to Groq.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesktopWhisperModelTier.entries.forEach { tier ->
                        val isSelected = whisperTier == tier
                        val isInstalled = tier.id in whisperStatus.installedTiers
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else glassContainerColor(0.28f))
                                .border(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                .clickable {
                                    DesktopAssistantSettings.setDesktopWhisperTier(tier)
                                    onSettingsMutated()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tier.label, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                                Text(
                                    if (isInstalled) "Installed on this PC ✓" else "Optional download · ${tier.sizeLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isInstalled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isInstalled) {
                                TextButton(enabled = !whisperStatus.downloading, onClick = {
                                    DesktopWhisperManager.removeTier(tier)
                                    onSettingsMutated()
                                }) { Text("Remove") }
                            } else {
                                OutlinedButton(enabled = !whisperStatus.downloading, onClick = {
                                    scope.launch {
                                        DesktopWhisperManager.downloadTier(tier)
                                        onSettingsMutated()
                                    }
                                }) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                            }
                        }
                    }
                }
                if (whisperStatus.downloading) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { whisperStatus.progress }, modifier = Modifier.fillMaxWidth())
                }
                whisperStatus.detail?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = binDraft,
                    onValueChange = { binDraft = it; DesktopAssistantSettings.setLocalWhisperPaths(it, modelDraft) },
                    label = { Text("Custom whisper-cli.exe Path (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = modelDraft,
                    onValueChange = { modelDraft = it; DesktopAssistantSettings.setLocalWhisperPaths(binDraft, it) },
                    label = { Text("Custom GGML Whisper (.bin) Path (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        DeskVioCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(s("vio_speak_answers"), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Switch(checked = speakAnswers, onCheckedChange = { DesktopAssistantSettings.setSpeakResponses(it); onSettingsMutated() })
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text(s("vio_voice_engine"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistantTtsProvider.entries.forEach { prov ->
                    DeskPill(prov.label, selected = ttsProvider == prov) {
                        DesktopAssistantSettings.setTtsProvider(prov); onSettingsMutated()
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            when (ttsProvider) {
                AssistantTtsProvider.FREE_NEURAL -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeskPill("Auto (${VioVoiceCatalog.defaultFreeCloudForGender(wakeWord.gender)})", selected = freeCloudVoice.isBlank()) {
                            DesktopAssistantSettings.setFreeCloudVoice(""); onSettingsMutated()
                        }
                        VioVoiceCatalog.freeCloudVoices.forEach { v ->
                            DeskPill(v.label, selected = freeCloudVoice == v.id) {
                                DesktopAssistantSettings.setFreeCloudVoice(v.id); onSettingsMutated()
                            }
                        }
                    }
                }
                AssistantTtsProvider.BYOK_VOICE -> {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ByokTtsService.entries.forEach { svc ->
                            DeskPill(svc.label, selected = byokService == svc) {
                                DesktopAssistantSettings.setByokTtsService(svc); onSettingsMutated()
                            }
                        }
                    }
                    if (byokService == ByokTtsService.OPENAI || byokService == ByokTtsService.GEMINI) {
                        Spacer(Modifier.height(8.dp))
                        val list = if (byokService == ByokTtsService.GEMINI) VioVoiceCatalog.geminiVoices else VioVoiceCatalog.openAiVoices
                        val activeV = if (byokService == ByokTtsService.GEMINI) geminiVoice.ifBlank { VioVoiceCatalog.defaultGeminiForGender(wakeWord.gender) } else openAiVoice.ifBlank { VioVoiceCatalog.defaultOpenAiForGender(wakeWord.gender) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            list.forEach { vn ->
                                DeskPill(vn, selected = activeV == vn) {
                                    if (byokService == ByokTtsService.GEMINI) DesktopAssistantSettings.setGeminiVoice(vn) else DesktopAssistantSettings.setOpenAiVoice(vn)
                                    onSettingsMutated()
                                }
                            }
                        }
                    }
                }
                AssistantTtsProvider.PIPER_LOCAL -> {
                    val genderAssigned = remember(piperByLang, wakeWord.gender) { DesktopAssistantSettings.activePiperByLanguageForGender(wakeWord.gender) }
                    Text(DesktopL10n.f(uiLang, "vio_piper_catalog", piperVoices.size), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text(s("vio_piper_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = piperQuery,
                        onValueChange = { piperQuery = it },
                        placeholder = { Text("Search hindi, urdu, english, female, spanish...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("all" to "All", "female" to s("female"), "male" to s("male"), "hi" to "हिन्दी", "ur" to "اردو", "en" to "English", "es" to "Español", "fr" to "Français", "pt" to "Português").forEach { (k, lbl) ->
                            DeskPill(lbl, selected = piperFilter == k) { piperFilter = k }
                        }
                    }
                    if (piperStatus.downloading) {
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { piperStatus.progress }, modifier = Modifier.fillMaxWidth())
                        piperStatus.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                    }
                    val filtered = remember(piperVoices, piperQuery, piperFilter) {
                        val q = piperQuery.trim().lowercase()
                        piperVoices.filter { v ->
                            val okF = when (piperFilter) {
                                "all" -> true
                                "female" -> v.isFemaleHint
                                "male" -> !v.isFemaleHint
                                else -> v.languageFamily.equals(piperFilter, ignoreCase = true)
                            }
                            okF && (q.isEmpty() || v.displayName.lowercase().contains(q) || v.languageLabel.lowercase().contains(q) || v.genderLabel.lowercase().contains(q))
                        }
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)) {
                        items(filtered, key = { it.id }) { v ->
                            val installed = v.id in piperStatus.installedIds
                            val active = genderAssigned[v.languageFamily.lowercase()]?.equals(v.id, true) == true
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (installed) {
                                        DesktopAssistantSettings.setPiperVoiceForLanguage(v.languageFamily, v.id, wakeWord.gender)
                                        scope.launch { ttsEngine.previewCatalogVoice(v) }
                                    } else if (!piperStatus.downloading) {
                                        DesktopAssistantSettings.setPiperVoiceForLanguage(v.languageFamily, v.id, wakeWord.gender)
                                        scope.launch { ttsEngine.downloadPiperVoice(v) }
                                    }
                                    onSettingsMutated()
                                }.padding(vertical = 6.dp),
                            ) {
                                IconButton(onClick = { scope.launch { ttsEngine.previewCatalogVoice(v) } }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(v.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                                    val gLbl = if (v.isFemaleHint) s("female") else s("male")
                                    Text("${v.languageLabel} • $gLbl • ${if (installed) "Installed ✓" else v.sizeMbLabel}", style = MaterialTheme.typography.labelSmall, color = if (installed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (active) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                else if (!installed) Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                if (installed) {
                                    IconButton(onClick = { DesktopAssistantSettings.clearPiperVoiceById(v.id); ttsEngine.deletePiperVoice(v.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                AssistantTtsProvider.SYSTEM -> Unit
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pace ${String.format(java.util.Locale.US, "%.2fx", voicePace)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = voicePace, onValueChange = { DesktopAssistantSettings.setVoicePace(it) }, valueRange = 0.8f..1.25f, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { controller?.previewSelectedVoice() ?: scope.launch { ttsEngine.speak("Hi, I'm ${wakeWord.displayName}.", wakeWord.gender) } }) {
                    Text(s("vio_preview_voice"))
                }
            }
        }

        DeskVioCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(s("vio_keys_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Encrypted locally with AES-256-GCM under ~/.vetrowave", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = { showKeys = !showKeys }) { Text(if (showKeys) s("vio_hide") else s("vio_show")) }
            }
            Spacer(Modifier.height(8.dp))
            val vis = if (showKeys) VisualTransformation.None else PasswordVisualTransformation()
            OutlinedTextField(
                value = groqDraft,
                onValueChange = { groqDraft = it; DesktopAssistantSettings.setGroqKey(it); onSettingsMutated() },
                label = { Text(s("vio_groq_label")) },
                placeholder = { Text("gsk_...") },
                singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = geminiDraft,
                onValueChange = { geminiDraft = it; DesktopAssistantSettings.setGeminiKey(it); onSettingsMutated() },
                label = { Text(s("vio_opt_gemini")) },
                placeholder = { Text("AIza...") },
                singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = openAiDraft,
                onValueChange = { openAiDraft = it; DesktopAssistantSettings.setOpenAiKey(it); onSettingsMutated() },
                label = { Text(s("vio_opt_openai")) },
                placeholder = { Text("sk-...") },
                singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = ttsDraft,
                onValueChange = { ttsDraft = it; DesktopAssistantSettings.setTtsKey(it); onSettingsMutated() },
                label = { Text(s("vio_opt_tts")) },
                singleLine = true, visualTransformation = vis, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    enabled = !testing,
                    onClick = {
                        testing = true; testStatus = s("vio_testing")
                        scope.launch {
                            val r = DesktopGroqWhisperAdapter.testApiKey(groqDraft)
                            testStatus = when (r) { is KeyTestResult.Ok -> r.detail; is KeyTestResult.Failed -> r.reason }
                            testing = false
                        }
                    },
                ) { Text(if (testing) s("vio_testing") else s("vio_test_key")) }
                testStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(s("vio_qa_toggle"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(s("vio_qa_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = llmFallback, onCheckedChange = { DesktopAssistantSettings.setLlmFallbackEnabled(it); onSettingsMutated() })
            }
        }

        OutlinedButton(
            onClick = {
                val logText = DesktopAssistantSettings.buildRedactedDebugLog()
                runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(logText), null) }
                testStatus = "Copied redacted Vio (Beta) debug log"
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(s("vio_copy_log"))
        }

        DeskVioCard {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(s("fb_title"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(s("fb_sub"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = fbSongs,
                onValueChange = { fbSongs = it; fbStatus = null },
                label = { Text(s("fb_songs_label")) },
                placeholder = { Text(s("fb_songs_hint")) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = fbNotes,
                onValueChange = { fbNotes = it; fbStatus = null },
                label = { Text(s("fb_notes_label")) },
                placeholder = { Text(s("fb_notes_hint")) },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val sSongs = fbSongs.trim()
                    val sNotes = fbNotes.trim()
                    if (sSongs.isEmpty() && sNotes.isEmpty()) {
                        fbStatus = s("fb_empty")
                        return@Button
                    }
                    val subject = if (sSongs.isNotEmpty()) {
                        "VetroWave Desktop Feedback — Song Report (${sSongs.take(45)})"
                    } else {
                        "VetroWave Desktop Feedback"
                    }
                    val body = buildString {
                        appendLine("=== VetroWave Desktop Feedback ===")
                        appendLine("OS: ${System.getProperty("os.name")} ${System.getProperty("os.version")}")
                        appendLine("Vio Wake Word: ${wakeWord.displayName} (${wakeWord.gender.name.lowercase()})")
                        appendLine("Speech Engine: ${sttProvider.label}")
                        appendLine()
                        if (sSongs.isNotEmpty()) {
                            appendLine("[Songs Vio Didn't Play]")
                            appendLine(sSongs)
                            appendLine()
                        }
                        if (sNotes.isNotEmpty()) {
                            appendLine("[Other Feedback / Issues]")
                            appendLine(sNotes)
                            appendLine()
                        }
                    }
                    fun mailEnc(v: String) = java.net.URLEncoder.encode(v, "UTF-8").replace("+", "%20")
                    val uri = java.net.URI("mailto:zeusliveff@gmail.com?subject=${mailEnc(subject)}&body=${mailEnc(body)}")
                    val sent = runCatching {
                        if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.MAIL)) {
                            java.awt.Desktop.getDesktop().mail(uri)
                            true
                        } else {
                            false
                        }
                    }.getOrDefault(false)
                    if (!sent) {
                        val gmailUrl = "https://mail.google.com/mail/?view=cm&fs=1&to=zeusliveff@gmail.com&su=${mailEnc(subject)}&body=${mailEnc(body)}"
                        val webOk = runCatching {
                            if (java.awt.Desktop.isDesktopSupported()) {
                                java.awt.Desktop.getDesktop().browse(java.net.URI(gmailUrl))
                                true
                            } else false
                        }.getOrDefault(false)
                        if (!webOk) {
                            runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection("To: zeusliveff@gmail.com\nSubject: $subject\n\n$body"), null) }
                            fbStatus = "Copied formatted feedback email for zeusliveff@gmail.com"
                            return@Button
                        }
                    }
                    fbStatus = "Opened pre-formatted email for zeusliveff@gmail.com ✓"
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(s("fb_send")) }
            fbStatus?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun DesktopVioOnboardingDialog(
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

    Dialog(onDismissRequest = { if (!running) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = glassContainerColor(0.92f),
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
                Text(status, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Button(
                    enabled = !running,
                    onClick = {
                        running = true
                        scope.launch {
                            val detector = DesktopWakeDetector()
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
                                phraseGlow = 1f
                                rmsSamples += sample.meanRms
                                val groq = DesktopAssistantSettings.groqKey.value.trim()
                                if (groq.isNotEmpty()) {
                                    val r = DesktopGroqWhisperAdapter.transcribe(sample.wav, wakeWord.displayName, "auto")
                                    if (r is SttResult.Success) {
                                        val aliases = WakeWordMatcher.extractLearnedAliases(r.text, wakeWord)
                                        if (aliases.isNotEmpty()) DesktopAssistantSettings.recordLearnedAlias(wakeWord, aliases)
                                    }
                                }
                                delay(220)
                                idx++
                            }
                            DesktopAssistantSettings.setCalibrationResult(rmsSamples.average().toFloat().coerceAtLeast(180f))
                            status = DesktopL10n.t(uiLang, "ob_cal_done")
                            delay(500)
                            running = false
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
private fun DeskVioCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        color = glassContainerColor(0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun DeskPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(CircleShape).background(bg).border(1.dp, border, CircleShape).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        if (selected) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

internal fun DrawScope.drawDesktopFluidDots(timeRad: Float, activity: Float) {
    val cx = size.width * 0.5f; val cy = size.height * 0.5f
    val baseRadius = size.minDimension * 0.28f * (0.85f + 0.18f * activity)
    val palette = listOf(DeskSiriPink, DeskSiriCyan, DeskSiriViolet, DeskSiriRose, DeskSiriMagenta)
    for (i in 0 until 5) {
        val fi = i.toFloat()
        val angle = (fi / 5f) * (2.0 * PI).toFloat() + timeRad * 0.78f
        val r = baseRadius * (1f + 0.2f * sin(timeRad * 1.4f + fi))
        val pos = Offset(cx + cos(angle) * r, cy + sin(angle) * r)
        drawCircle(brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.8f), palette[i].copy(alpha = 0.72f), Color.Transparent), center = pos, radius = size.minDimension * 0.22f), center = pos, radius = size.minDimension * 0.22f)
    }
}

internal fun DrawScope.drawDesktopMiniWave(timeRad: Float, amplitude: Float) {
    val w = size.width; val h = size.height; val midY = h * 0.5f
    listOf(DeskSiriViolet, DeskSiriPink, DeskSiriCyan).forEachIndexed { idx, col ->
        val p = Path()
        for (s in 0..20) {
            val t = s / 20f
            val env = sin(t * PI).toFloat().pow(1.4f)
            val y = midY + sin(t * 2.4f * PI.toFloat() + timeRad * 2.2f + idx * 0.9f) * (h * 0.36f * amplitude * env)
            if (s == 0) p.moveTo(t * w, y) else p.lineTo(t * w, y)
        }
        drawPath(p, col.copy(alpha = 0.88f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

internal fun DrawScope.drawDesktopMultiStrandWave(timeRad: Float, energy: Float, isDark: Boolean) {
    val w = size.width; val h = size.height; val midY = h * 0.5f; val drift = timeRad * 2.4f
    val ampBase = h * (0.30f + 0.16f * energy.coerceIn(0f, 1.3f))
    val strands = 9; val steps = 60
    for (s in 0 until strands) {
        val frac = s.toFloat() / (strands - 1).coerceAtLeast(1)
        val chroma = (frac - 0.5f) * 2.3f
        val baseCol = when { frac < 0.33f -> DeskSiriCyan; frac < 0.66f -> DeskSiriViolet; else -> DeskSiriPink }
        val a = (if (isDark) 0.52f else 0.56f) * (1f - abs(frac - 0.5f) * 0.5f)
        val path = Path()
        for (i in 0..steps) {
            val u = i / steps.toFloat(); val xN = u * 2f - 1f
            val env = exp(-(xN * 1.85f).pow(2)) * cos((PI * 0.45f * abs(xN)).toFloat().coerceAtMost(1.38f)).pow(2)
            val y = midY + (sin(xN * 3.1f + drift + chroma) * 0.72f + sin(xN * 5.2f - drift * 0.7f + chroma * 0.6f) * 0.28f) * ampBase * env
            if (i == 0) path.moveTo(u * w, y) else path.lineTo(u * w, y)
        }
        drawPath(path, Brush.horizontalGradient(listOf(DeskSiriCyan.copy(0f), DeskSiriCyan.copy(a), baseCol.copy(a), DeskSiriRose.copy(a), DeskSiriCyan.copy(0f))), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
    }
}
