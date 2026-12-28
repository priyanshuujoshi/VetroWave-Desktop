package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.sqrt

object DesktopWavEncoder {
    fun encodePcm16Mono(pcmSamples: ShortArray, sampleRate: Int = 16_000): ByteArray {
        val dataSize = pcmSamples.size * 2
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        out.write(header.array())
        val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcmSamples) pcmBuf.putShort(s)
        out.write(pcmBuf.array())
        return out.toByteArray()
    }
}

private class DesktopPcmRingBuffer(capacitySamples: Int) {
    private val buf = ShortArray(capacitySamples)
    private var writePos = 0
    private var filled = 0

    fun write(src: ShortArray, count: Int) {
        for (i in 0 until count) {
            buf[writePos] = src[i]
            writePos = (writePos + 1) % buf.size
            if (filled < buf.size) filled++
        }
    }

    fun snapshot(): ShortArray {
        val out = ShortArray(filled)
        val start = (writePos - filled + buf.size) % buf.size
        for (i in 0 until filled) {
            out[i] = buf[(start + i) % buf.size]
        }
        return out
    }

    fun clear() {
        writePos = 0
        filled = 0
    }
}

data class DesktopCapturedSpeech(
    val pcm: ShortArray,
    val wav: ByteArray,
    val instantCommandTranscript: String? = null,
    val offlineOpenTranscript: String? = null,
    val offlineOpenAlternatives: List<String> = emptyList(),
)
data class DesktopOnboardingSample(val meanRms: Float, val ambientRms: Float, val pcm: ShortArray, val wav: ByteArray)

class DesktopWakeDetector {
    companion object {
        const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = 512
        private val micMutex = Mutex()

        fun openWindowsMicPrivacySettings() {
            runCatching {
                if (System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
                    ProcessBuilder("cmd", "/c", "start", "", "ms-settings:privacy-microphone").start()
                }
            }
        }
    }

    @Volatile
    var lastMicOpenError: String? = null
        private set

    private suspend fun openMicLineWithRetry(): TargetDataLine? {
        val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
        val info = DataLine.Info(TargetDataLine::class.java, format)
        repeat(4) { attempt ->
            if (AudioSystem.isLineSupported(info)) {
                val direct = runCatching {
                    (AudioSystem.getLine(info) as TargetDataLine).apply {
                        runCatching { open(format, FRAME_SAMPLES * 8) }.onFailure { open(format) }
                        start()
                    }
                }.onFailure { lastMicOpenError = it.message }.getOrNull()
                if (direct != null) {
                    lastMicOpenError = null
                    return direct
                }
            }
            for (mixerInfo in AudioSystem.getMixerInfo()) {
                val mixer = runCatching { AudioSystem.getMixer(mixerInfo) }.getOrNull() ?: continue
                if (!mixer.isLineSupported(info)) continue
                val line = runCatching {
                    (mixer.getLine(info) as TargetDataLine).apply {
                        runCatching { open(format, FRAME_SAMPLES * 8) }.onFailure { open(format) }
                        start()
                    }
                }.onFailure { lastMicOpenError = it.message }.getOrNull()
                if (line != null) {
                    lastMicOpenError = null
                    DesktopAssistantSettings.log("Opened mic mixer: ${mixerInfo.name}")
                    return line
                }
            }
            if (attempt < 3) delay(85)
        }
        DesktopAssistantSettings.log("Desktop mic unavailable: ${lastMicOpenError ?: "No supported 16kHz input line"}")
        return null
    }

    suspend fun testMicAccessAndLevel(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        micMutex.withLock {
            val line = openMicLineWithRetry()
                ?: return@withLock false to "No active microphone detected. Enable Microphone access in Windows Privacy Settings."
            val raw = ByteArray(FRAME_SAMPLES * 2)
            var maxSample = 0
            try {
                val endMs = System.currentTimeMillis() + 350L
                while (System.currentTimeMillis() < endMs) {
                    val r = line.read(raw, 0, raw.size)
                    for (i in 0 until r / 2) {
                        val s = abs(((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort().toInt())
                        if (s > maxSample) maxSample = s
                    }
                }
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
            }
            if (maxSample == 0) {
                false to "Microphone opened, but Windows is sending silent audio. Check Windows Privacy -> Microphone & unmute your mic."
            } else {
                true to "Microphone active and receiving audio ✓"
            }
        }
    }

    /**
     * Ring-buffer Stage 1 listener matching Mobile behavior:
     * - Maintains 450ms pre-roll before voiced onset.
     * - During playing music, keeps dispatching overlapping 1.45s windows (0.50s tail preserved)
     *   so the user's "Hey Vio" / "Vio" call over song vocals is never skipped or split.
     */
    suspend fun monitorWakeWord(
        canRun: () -> Boolean,
        isMusicPlaying: () -> Boolean,
        isTtsSpeaking: () -> Boolean = { false },
        calibratedRmsFloor: () -> Float,
        wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
        learnedAliases: Set<String> = DesktopAssistantSettings.learnedAliasesFor(wakeWord),
        onLevel: (Float) -> Unit,
        onVoskWakeMatched: (suspend (wakeTranscript: String, preRollPcm: ShortArray, continuousFullPcm: ShortArray?) -> Boolean)? = null,
        onWakeImmediateUi: (suspend (wakeTranscript: String) -> Unit)? = null,
        canContinueCommandCapture: (() -> Boolean)? = null,
        voskCommandLangCode: (() -> String)? = null,
        onQuietWakePrompt: (suspend () -> Unit)? = null,
        onWakeCommandCaptured: (suspend (wakeTranscript: String, capture: DesktopCapturedSpeech?) -> Unit)? = null,
        onWakeAudioReady: suspend (preRollPcm: ShortArray) -> Boolean,
    ) = withContext(Dispatchers.IO) {
        micMutex.withLock {
            val playingAtStart = isMusicPlaying()
            val calAtStart = calibratedRmsFloor()
            val sherpaSession = DesktopSherpaKwsEngine.openSession(
                wakeWord = wakeWord,
                strictMusicMode = playingAtStart,
                calibratedRmsFloor = calAtStart,
            )
            DesktopSherpaKwsEngine.resetVad()
            val voskWakeSession = if (sherpaSession == null) {
                DesktopVoskEngine.ensureBundledDefaults()
                DesktopVoskEngine.createWakeSession(wakeWord, learnedAliases)
            } else {
                null
            }
            DesktopAssistantSettings.log(
                "WAKE_ENGINE active=${if (sherpaSession != null) "sherpa" else if (voskWakeSession != null) "vosk" else "none"} wake=${wakeWord.name} music=$playingAtStart",
            )
            var voskWakeConfirmCount = 0
            var voskConfirmPeakRms = 0.0
            var voskConfirmPeakVad = 0f
            var voskConfirmStartMs = 0L
            val line = openMicLineWithRetry() ?: run {
                sherpaSession?.close()
                voskWakeSession?.close()
                return@withLock
            }
            val raw = ByteArray(FRAME_SAMPLES * 2)
            val frame = ShortArray(FRAME_SAMPLES)
            val candidates = Channel<ShortArray>(capacity = 2, onBufferOverflow = BufferOverflow.DROP_OLDEST)
            val triggered = java.util.concurrent.atomic.AtomicBoolean(false)
            var wakeHandedToOpenCapture = false
            var matchedWakeForCapture: String? = null
            var wakeSeedSnap: ShortArray? = null

            try {
                coroutineScope {
                    val verifierJob = launch(Dispatchers.IO) {
                        try {
                            for (chunk in candidates) {
                                if (!canRun() || triggered.get()) break
                                val maxAbs = chunk.maxOfOrNull { abs(it.toInt()) } ?: 1
                                val normalized = if (maxAbs in 25..9_500) {
                                    val gain = (14_000f / maxAbs.toFloat()).coerceAtMost(12.0f)
                                    ShortArray(chunk.size) { i ->
                                        (chunk[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                    }
                                } else chunk
                                if (onWakeAudioReady(normalized)) {
                                    triggered.set(true)
                                    break
                                }
                            }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            DesktopAssistantSettings.log("Desktop wake verifier recovered: ${t.message}")
                        }
                    }

                    val ring = DesktopPcmRingBuffer((SAMPLE_RATE * 0.55).toInt()) // ~550ms pre-roll so opening word "Play" is not clipped
                    val phrase = ArrayList<Short>(SAMPLE_RATE * 2)
                    var inPhrase = false
                    var ambientRms = 22.0
                    var prevRms = 22.0
                    var speechFrames = 0
                    var quietFrames = 0
                    var lastUiEmitMs = 0L
                    var voskQuietResetFrames = 0
                    var lastVoskCheckMs = 0L
                    var agcGain = 1.0f
                    val lineOpenMs = System.currentTimeMillis()
                    var wasTtsSpeaking = false
                    var ttsCooldownUntilMs = 0L

                    while (coroutineContext.isActive && canRun() && !triggered.get()) {
                        val readBytes = line.read(raw, 0, raw.size)
                        if (readBytes <= 0) {
                            delay(12)
                            continue
                        }
                        val n = readBytes / 2
                        for (i in 0 until n) {
                            frame[i] = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                        }
                        val now = System.currentTimeMillis()
                        // Strict self-trigger lockout while Vio TTS is speaking or decaying on speakers + settle guard after open
                        if (isTtsSpeaking()) {
                            wasTtsSpeaking = true
                            ring.clear()
                            speechFrames = 0
                            inPhrase = false
                            phrase.clear()
                            continue
                        }
                        if (wasTtsSpeaking) {
                            wasTtsSpeaking = false
                            ttsCooldownUntilMs = now + 750L
                            ring.clear()
                            sherpaSession?.reset()
                            voskWakeSession?.reset()
                            speechFrames = 0
                            inPhrase = false
                            phrase.clear()
                            continue
                        }
                        if (now < ttsCooldownUntilMs || (now - lineOpenMs) < 420L) {
                            ring.write(frame, n)
                            continue
                        }

                        val metrics = DesktopAcousticSpeechGate.analyze(frame, n)
                        val rms = metrics.rms
                        val playingMusic = isMusicPlaying()
                        val cal = calibratedRmsFloor()
                        val baseFloor = if (cal > 80f) (cal * 0.16).coerceIn(28.0, 68.0) else 34.0
                        val minFloor = if (playingMusic) maxOf(baseFloor * 1.30, 44.0) else baseFloor
                        val energyGate = maxOf(ambientRms * (if (playingMusic) 1.48 else 1.38), minFloor)

                        if (!inPhrase && rms < energyGate) {
                            ambientRms = (ambientRms * 0.94 + rms * 0.06).coerceIn(18.0, if (playingMusic) 125.0 else 100.0)
                        }
                        val impulsive = DesktopAcousticSpeechGate.isImpulsiveOrNonSpeech(metrics, prevRms)
                        prevRms = rms

                        // Gentle Stage 1 AGC (cap 1.45x so background talking/music isn't amplified into false wakes)
                        val desiredGain = if (metrics.peakAbs in 220..11_000) {
                            (9_500f / metrics.peakAbs.toFloat()).coerceIn(1f, 1.45f)
                        } else 1f
                        agcGain = agcGain * 0.94f + desiredGain * 0.06f
                        val boostedFrame = if (agcGain > 1.08f) {
                            ShortArray(n) { i ->
                                (frame[i] * agcGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            }
                        } else frame

                        val vadProb = if (!impulsive && (rms > energyGate * 0.78 || inPhrase)) {
                            DesktopSherpaKwsEngine.speechProbability(boostedFrame, n)
                        } else 0f
                        val vadMinProb = if (playingMusic) 0.46f else 0.34f
                        val isVoice = !impulsive && rms >= minFloor && (vadProb >= vadMinProb || rms > energyGate * 1.40)

                        if (now - lastUiEmitMs > 180L) {
                            onLevel(if (isVoice) (rms / 1500.0).toFloat().coerceIn(0.05f, 1f) else 0f)
                            lastUiEmitMs = now
                        }

                        if (sherpaSession != null && (onWakeCommandCaptured != null || onVoskWakeMatched != null)) {
                            if (isVoice || inPhrase || speechFrames > 0) {
                                if (!inPhrase && speechFrames == 0) {
                                    val pre = ring.snapshot()
                                    if (pre.isNotEmpty()) sherpaSession.feed(pre, pre.size)
                                }
                                val hit = sherpaSession.feed(boostedFrame, n)
                                if (!hit.isNullOrBlank()) {
                                    val minWakeRms = if (playingMusic) 420.0 else 240.0
                                    val minWakeVad = if (playingMusic) 0.52f else 0.40f
                                    if (rms < minWakeRms || vadProb < minWakeVad) {
                                        DesktopAssistantSettings.log(
                                            "WAKE_REJECT raw='$hit' rms=${rms.toInt()}<${minWakeRms.toInt()} vad=${"%.2f".format(vadProb)}<${"%.2f".format(minWakeVad)} music=$playingMusic agc=${"%.2f".format(agcGain)}",
                                        )
                                        sherpaSession.reset()
                                        continue
                                    }
                                    DesktopAssistantSettings.log(
                                        "WAKE_ACCEPT raw='$hit' rms=${rms.toInt()} vad=${"%.2f".format(vadProb)} music=$playingMusic agc=${"%.2f".format(agcGain)}",
                                    )
                                    if (onWakeCommandCaptured != null) {
                                        onWakeImmediateUi?.invoke(hit)
                                        wakeHandedToOpenCapture = true
                                        matchedWakeForCapture = hit
                                        wakeSeedSnap = ring.snapshot().let { s ->
                                            val keep = (FRAME_SAMPLES * 10).coerceAtMost(s.size)
                                            if (keep > 0) s.copyOfRange(s.size - keep, s.size) else null
                                        }
                                        triggered.set(true)
                                        break
                                    } else {
                                        val snap = (ring.snapshot().toList() + phrase).toShortArray()
                                        if (onVoskWakeMatched?.invoke(hit, snap, null) == true) {
                                            triggered.set(true)
                                            break
                                        }
                                    }
                                }
                            }
                        } else if (voskWakeSession != null && (onWakeCommandCaptured != null || onVoskWakeMatched != null)) {
                            if (isVoice || inPhrase || speechFrames > 0) {
                                if (!inPhrase && speechFrames == 0) {
                                    val pre = ring.snapshot()
                                    if (pre.isNotEmpty()) voskWakeSession.feed(pre, pre.size)
                                }
                                voskWakeSession.feed(boostedFrame, n)
                                voskQuietResetFrames = 0
                                if (now - lastVoskCheckMs >= 85L) {
                                    lastVoskCheckMs = now
                                    val live = voskWakeSession.currentGrammarText()
                                    if (live.isNotBlank() &&
                                        WakeWordMatcher.matchesStrictStage1Wake(live, wakeWord, learnedAliases, strictMusicMode = playingMusic)
                                    ) {
                                        val minWakeRms = if (playingMusic) 520.0 else 360.0
                                        val minWakeVad = if (playingMusic) 0.58f else 0.50f
                                        if (voskWakeConfirmCount > 0 && now - voskConfirmStartMs > 600L) {
                                            voskWakeConfirmCount = 0
                                            voskConfirmPeakRms = 0.0
                                            voskConfirmPeakVad = 0f
                                        }
                                        val effRms = maxOf(rms, voskConfirmPeakRms)
                                        val effVad = maxOf(vadProb, voskConfirmPeakVad)
                                        if (effRms < minWakeRms || effVad < minWakeVad) {
                                            voskWakeConfirmCount = 0
                                            voskConfirmPeakRms = 0.0
                                            voskConfirmPeakVad = 0f
                                            voskConfirmStartMs = 0L
                                            DesktopAssistantSettings.log(
                                                "WAKE_REJECT(vosk) raw='$live' rms=${effRms.toInt()}<${minWakeRms.toInt()} vad=${"%.2f".format(effVad)}<${"%.2f".format(minWakeVad)} music=$playingMusic",
                                            )
                                            voskWakeSession.reset()
                                            continue
                                        }
                                        if (voskWakeConfirmCount == 0) {
                                            voskConfirmStartMs = now
                                        }
                                        voskConfirmPeakRms = effRms
                                        voskConfirmPeakVad = effVad
                                        voskWakeConfirmCount++
                                        if (voskWakeConfirmCount < 2) {
                                            DesktopAssistantSettings.log(
                                                "WAKE_CONFIRM(vosk) raw='$live' hits=$voskWakeConfirmCount rms=${effRms.toInt()} vad=${"%.2f".format(effVad)}",
                                            )
                                            continue
                                        }
                                        voskWakeConfirmCount = 0
                                        voskConfirmPeakRms = 0.0
                                        voskConfirmPeakVad = 0f
                                        voskConfirmStartMs = 0L
                                        DesktopAssistantSettings.log(
                                            "WAKE_ACCEPT(vosk) raw='$live' rms=${effRms.toInt()} vad=${"%.2f".format(effVad)} music=$playingMusic",
                                        )
                                        if (onWakeCommandCaptured != null) {
                                            onWakeImmediateUi?.invoke(live)
                                            wakeHandedToOpenCapture = true
                                            matchedWakeForCapture = live
                                            wakeSeedSnap = ring.snapshot().let { s ->
                                                val keep = (FRAME_SAMPLES * 10).coerceAtMost(s.size)
                                                if (keep > 0) s.copyOfRange(s.size - keep, s.size) else null
                                            }
                                            triggered.set(true)
                                            break
                                        } else {
                                            val snap = (ring.snapshot().toList() + phrase).toShortArray()
                                            if (onVoskWakeMatched?.invoke(live, snap, null) == true) {
                                                triggered.set(true)
                                                break
                                            }
                                            voskWakeSession.reset()
                                        }
                                    }
                                }
                            } else if (voskQuietResetFrames < 6) {
                                voskWakeSession.feed(boostedFrame, n)
                                voskQuietResetFrames++
                                if (voskQuietResetFrames == 6) {
                                    val fin = voskWakeSession.finalizeGrammarText()
                                    if (fin.isNotBlank() &&
                                        WakeWordMatcher.matchesStrictStage1Wake(fin, wakeWord, learnedAliases, strictMusicMode = playingMusic)
                                    ) {
                                        if (onWakeCommandCaptured != null) {
                                            onWakeImmediateUi?.invoke(fin)
                                            wakeHandedToOpenCapture = true
                                            matchedWakeForCapture = fin
                                            wakeSeedSnap = ring.snapshot().let { s ->
                                                val keep = (FRAME_SAMPLES * 10).coerceAtMost(s.size)
                                                if (keep > 0) s.copyOfRange(s.size - keep, s.size) else null
                                            }
                                            triggered.set(true)
                                            break
                                        } else {
                                            val snap = ring.snapshot()
                                            if (onVoskWakeMatched?.invoke(fin, snap, null) == true) {
                                                triggered.set(true)
                                                break
                                            }
                                        }
                                    }
                                    voskWakeConfirmCount = 0
                                    voskConfirmPeakRms = 0.0
                                    voskConfirmPeakVad = 0f
                                    voskWakeSession.reset()
                                }
                            }
                        }

                        if (!inPhrase) {
                            ring.write(frame, n)
                            if (isVoice) {
                                speechFrames++
                                if (speechFrames >= 2) {
                                    inPhrase = true
                                    quietFrames = 0
                                    phrase.clear()
                                    ring.snapshot().forEach { phrase.add(it) }
                                }
                            } else {
                                speechFrames = 0
                            }
                        } else {
                            for (i in 0 until n) phrase.add(frame[i])
                            if (isVoice) {
                                speechFrames++
                                quietFrames = 0
                            } else {
                                quietFrames++
                            }
                            val enoughTail = quietFrames >= 4 && speechFrames >= 3
                            val maxWin = if (playingMusic) (SAMPLE_RATE * 1.15).toInt() else (SAMPLE_RATE * 1.00).toInt()
                            val reachedMax = phrase.size >= maxWin
                            if (enoughTail || reachedMax) {
                                if (sherpaSession == null && voskWakeSession == null && phrase.size >= (SAMPLE_RATE * 0.28).toInt() && speechFrames >= 3) {
                                    candidates.trySend(phrase.toShortArray())
                                }
                                if (playingMusic && reachedMax && !enoughTail) {
                                    val keep = (SAMPLE_RATE * 0.38).toInt().coerceAtMost(phrase.size)
                                    val tail = ArrayList<Short>(keep)
                                    for (k in (phrase.size - keep) until phrase.size) tail.add(phrase[k])
                                    phrase.clear()
                                    phrase.addAll(tail)
                                    quietFrames = 0
                                    speechFrames = 2
                                } else {
                                    inPhrase = false
                                    speechFrames = 0
                                    quietFrames = 0
                                    phrase.clear()
                                }
                            }
                        }
                    }
                    candidates.close()
                    verifierJob.join()
                }

                // Zero-gap single-line handoff into Stage 2 on the ALREADY-OPEN microphone (0ms driver latency)
                if (wakeHandedToOpenCapture && onWakeCommandCaptured != null) {
                    sherpaSession?.close()
                    voskWakeSession?.close()
                    DesktopVoskEngine.ensureBundledDefaults()
                    val lang = voskCommandLangCode?.invoke() ?: "en"
                    val cmdVoskSession = DesktopVoskEngine.createStage2CommandSession(wakeWord, lang)
                    val cap = captureFromOpenLine(
                        line = line,
                        voskSession = cmdVoskSession,
                        canRun = canContinueCommandCapture ?: { true },
                        maxDurationMs = 9_500L,
                        noSpeechTimeoutMs = 7_800L,
                        silenceTailMs = 1_050L,
                        wakeWord = wakeWord,
                        isMusicPlaying = isMusicPlaying,
                        seedPreRoll = wakeSeedSnap,
                        onQuietWakePrompt = onQuietWakePrompt,
                        onLevel = onLevel,
                    )
                    onWakeCommandCaptured.invoke(matchedWakeForCapture ?: "Hey ${wakeWord.displayName}", cap)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                DesktopAssistantSettings.log("Desktop wake listener recovered: ${t.message}")
            } finally {
                candidates.close()
                sherpaSession?.close()
                voskWakeSession?.close()
                runCatching { line.stop() }
                runCatching { line.close() }
                onLevel(0f)
            }
        }
    }

    private fun trimPcmSilence(pcm: ShortArray, padSamples: Int = SAMPLE_RATE / 4): ShortArray {
        if (pcm.size <= SAMPLE_RATE) return pcm
        val hop = 256
        var firstSpeech = -1
        var lastSpeech = -1
        var pos = 0
        while (pos + hop <= pcm.size) {
            var sumSq = 0.0
            for (i in pos until (pos + hop)) {
                val v = pcm[i].toDouble()
                sumSq += v * v
            }
            val rms = sqrt(sumSq / hop)
            if (rms > 18.0) {
                if (firstSpeech < 0) firstSpeech = pos
                lastSpeech = pos + hop
            }
            pos += hop
        }
        if (firstSpeech < 0 || lastSpeech <= firstSpeech) return pcm
        val start = (firstSpeech - padSamples).coerceAtLeast(0)
        val end = (lastSpeech + padSamples).coerceAtMost(pcm.size)
        return if ((end - start) < SAMPLE_RATE / 3) pcm else pcm.copyOfRange(start, end)
    }

    suspend fun captureCommandSpeech(
        canRun: () -> Boolean,
        maxDurationMs: Long = 9_500L,
        noSpeechTimeoutMs: Long = 7_800L,
        silenceTailMs: Long = 1_050L,
        wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
        voskLangCode: String = "en",
        isMusicPlaying: () -> Boolean = { false },
        onLevel: (Float) -> Unit,
    ): DesktopCapturedSpeech? = withContext(Dispatchers.IO) {
        micMutex.withLock {
            DesktopVoskEngine.ensureBundledDefaults()
            val voskSession = DesktopVoskEngine.createStage2CommandSession(wakeWord, voskLangCode)
            val line = openMicLineWithRetry() ?: run {
                voskSession?.close()
                return@withLock null
            }
            try {
                captureFromOpenLine(
                    line = line,
                    voskSession = voskSession,
                    canRun = canRun,
                    maxDurationMs = maxDurationMs,
                    noSpeechTimeoutMs = noSpeechTimeoutMs,
                    silenceTailMs = silenceTailMs,
                    wakeWord = wakeWord,
                    isMusicPlaying = isMusicPlaying,
                    onLevel = onLevel,
                )
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
                onLevel(0f)
            }
        }
    }

    private suspend fun captureFromOpenLine(
        line: TargetDataLine,
        voskSession: DesktopVoskEngine.StreamingSession?,
        canRun: () -> Boolean,
        maxDurationMs: Long,
        noSpeechTimeoutMs: Long,
        silenceTailMs: Long,
        wakeWord: WakeWord,
        isMusicPlaying: () -> Boolean = { false },
        seedPreRoll: ShortArray? = null,
        onQuietWakePrompt: (suspend () -> Unit)? = null,
        onLevel: (Float) -> Unit,
    ): DesktopCapturedSpeech? {
        val raw = ByteArray(FRAME_SAMPLES * 2)
        val frame = ShortArray(FRAME_SAMPLES)
        val preRoll = DesktopPcmRingBuffer(FRAME_SAMPLES * 24) // ~768 ms pre-roll so opening word "Play" is never clipped
        seedPreRoll?.let { if (it.isNotEmpty()) preRoll.write(it, it.size) }
        val collected = ArrayList<Short>(SAMPLE_RATE * 5)
        DesktopSherpaKwsEngine.resetVad()
        val startMs = System.currentTimeMillis()
        var firstSpeechMs = 0L
        var lastSpeechMs = startMs
        var heardSpeech = false
        var voicedFrames = 0
        var ambientRms = 65.0
        var peakRms = 0.0
        var instantCmdMatch: String? = null
        var instantMatchedAtMs = 0L
        var lastGrammarPollMs = 0L
        var wakeAckFired = false
        var ignoreUntilMs = 0L

        fun isSafeInstantControlIntent(intent: AssistantIntent): Boolean = when (intent) {
            AssistantIntent.Pause,
            AssistantIntent.Resume,
            AssistantIntent.NextTrack,
            AssistantIntent.PreviousTrack,
            AssistantIntent.OpenLyrics,
            AssistantIntent.LikeCurrent,
            AssistantIntent.UnmuteVolume,
            AssistantIntent.CancelSleepTimer,
            is AssistantIntent.AdjustVolumePercent,
            is AssistantIntent.SetRepeatMode -> true
            is AssistantIntent.SeekRelativeSeconds -> intent.deltaSeconds <= -30_000
            else -> false
        }

        try {
            while (coroutineContext.isActive && canRun()) {
                val now = System.currentTimeMillis()
                if (now - startMs >= maxDurationMs) break
                if (!heardSpeech && (now - startMs) >= noSpeechTimeoutMs) break
                if (heardSpeech && (now - firstSpeechMs) >= 6_500L) break
                val readBytes = line.read(raw, 0, raw.size)
                if (readBytes <= 0) {
                    delay(10)
                    continue
                }
                if (now < ignoreUntilMs) continue
                val n = readBytes / 2
                var sumSq = 0.0
                for (i in 0 until n) {
                    val s = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                    frame[i] = s
                    val v = s.toDouble()
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / n.coerceAtLeast(1))
                if (rms > peakRms) peakRms = rms
                onLevel((rms / 1500.0).toFloat().coerceIn(0f, 1f))

                val vadProb = DesktopSherpaKwsEngine.speechProbability(frame, n)
                val energyGate = maxOf(ambientRms * 1.55, 34.0)
                val speaking = vadProb >= 0.32f || rms > energyGate

                // If user only said "Hey Luna" and waited, answer verbally so they know she heard.
                // NEVER clear preRoll here — clearing it deletes the opening "Play" syllable!
                if (!wakeAckFired && onQuietWakePrompt != null && !heardSpeech && voicedFrames <= 1 && (now - startMs) >= 420L) {
                    wakeAckFired = true
                    onQuietWakePrompt.invoke()
                    DesktopSherpaKwsEngine.resetVad()
                    voicedFrames = 0
                    continue
                }

                if (!heardSpeech) {
                    preRoll.write(frame, n)
                    if (vadProb < 0.25f && rms < energyGate && (now - startMs) < 350L) {
                        ambientRms = (ambientRms * 0.85 + rms * 0.15).coerceIn(14.0, 140.0)
                    }
                } else {
                    for (i in 0 until n) collected.add(frame[i])
                }

                // Pass unclipped clean PCM to Vosk without per-30ms AGC gain jumping
                voskSession?.feed(frame, n)
                if (voskSession != null && heardSpeech && (now - lastGrammarPollMs) >= 40L) {
                    lastGrammarPollMs = now
                    val liveCmd = voskSession.currentGrammarText()
                    val liveOpen = voskSession.currentOpenText()
                    val openWords = liveOpen.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                    val openStartsWithPlay = DesktopIntentResolver.startsWithPlayLead(liveOpen) ||
                        DesktopIntentResolver.isBarePlayLeadCommand(liveOpen, wakeWord)
                    if (openStartsWithPlay && openWords.size >= 2) {
                        val partialIntent = DesktopIntentResolver.parseCommandOnly(liveOpen, wakeWord)
                        if (partialIntent is AssistantIntent.PlayQuery && partialIntent.query.length >= 3) {
                            DesktopSpeculativePrefetcher.schedulePartialQuery(partialIntent.query)
                        }
                    }
                    val parsedOpen = if (liveOpen.isNotBlank()) DesktopIntentResolver.parseCommandOnly(liveOpen, wakeWord) else AssistantIntent.Unknown
                    val parsedCmd = if (liveCmd.isNotBlank()) DesktopIntentResolver.parseCommandOnly(liveCmd, wakeWord) else AssistantIntent.Unknown
                    val isBareResumeNow = !isMusicPlaying() &&
                        openWords.size <= 1 &&
                        (parsedCmd == AssistantIntent.Resume || parsedOpen == AssistantIntent.Resume ||
                            DesktopIntentResolver.isBarePlayLeadCommand(liveCmd, wakeWord))
                    val isOpenInstantAction = parsedOpen == AssistantIntent.NextTrack ||
                        parsedOpen == AssistantIntent.PreviousTrack ||
                        (parsedOpen is AssistantIntent.SeekRelativeSeconds && parsedOpen.deltaSeconds <= -30_000)
                    val isCmdInstantAction = isBareResumeNow || (
                        !openStartsWithPlay &&
                            openWords.size <= 3 &&
                            isSafeInstantControlIntent(parsedCmd) &&
                            !DesktopIntentResolver.isBarePlayLeadCommand(liveCmd, wakeWord)
                        )
                    val nextInstant = when {
                        isOpenInstantAction -> liveOpen
                        isBareResumeNow -> liveCmd.ifBlank { liveOpen }
                        isCmdInstantAction -> liveCmd
                        else -> null
                    }
                    if (nextInstant != instantCmdMatch) {
                        instantCmdMatch = nextInstant
                        instantMatchedAtMs = if (nextInstant != null) now else 0L
                    }
                }
                val instantSettleMs = if (instantCmdMatch != null && DesktopIntentResolver.isBarePlayLeadCommand(instantCmdMatch!!, wakeWord)) 180L else 125L
                if (instantCmdMatch != null && instantMatchedAtMs > 0L && (now - instantMatchedAtMs) >= instantSettleMs && !speaking) {
                    break
                }
                if (speaking) {
                    voicedFrames++
                    if (voicedFrames >= 3 && !heardSpeech) {
                        heardSpeech = true
                        firstSpeechMs = now
                        preRoll.snapshot().forEach { collected.add(it) }
                    }
                    lastSpeechMs = now
                } else if (heardSpeech) {
                    val liveCmd = voskSession?.currentGrammarText().orEmpty()
                    val liveOpen = voskSession?.currentOpenText().orEmpty()
                    val playLeadPending = DesktopIntentResolver.isBarePlayLeadCommand(liveCmd, wakeWord) ||
                        DesktopIntentResolver.isBarePlayLeadCommand(liveOpen, wakeWord) ||
                        (DesktopIntentResolver.startsWithPlayLead(liveOpen) && liveOpen.split(" ").size <= 2)
                    val spokenDurationMs = if (firstSpeechMs > 0L) (now - firstSpeechMs) else 0L
                    val effectiveTailMs = when {
                        instantCmdMatch != null -> instantSettleMs
                        playLeadPending -> 1_150L
                        voicedFrames <= 8 && spokenDurationMs < 1_000L -> maxOf(silenceTailMs, 1_350L)
                        else -> maxOf(silenceTailMs, DesktopAssistantSettings.vadSilenceMs.value.toLong()).coerceIn(1_100L, 1_850L)
                    }
                    val minElapsedMs = if (instantCmdMatch != null) 175L else 520L
                    if ((now - lastSpeechMs) >= effectiveTailMs && (now - startMs) >= minElapsedMs) {
                        break
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Desktop Stage 2 capture recovered: ${t.message}")
            voskSession?.close()
            return null
        }

        val finalCmd = voskSession?.finalizeGrammarText().orEmpty()
        val finalOpenAlts = voskSession?.finalizeOpenAlternatives().orEmpty()
        val finalOpen = finalOpenAlts.firstOrNull().orEmpty()
        voskSession?.close()

        if (!canRun() || !heardSpeech || voicedFrames < 3 || peakRms < 24.0 || collected.size < SAMPLE_RATE / 4) {
            return null
        }
        val finalOpenWords = finalOpen.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val openStartsWithPlay = DesktopIntentResolver.startsWithPlayLead(finalOpen) ||
            DesktopIntentResolver.isBarePlayLeadCommand(finalOpen, wakeWord)
        val resolvedCmdIntent = if (finalCmd.isNotBlank()) DesktopIntentResolver.parseCommandOnly(finalCmd, wakeWord) else AssistantIntent.Unknown
        val finalBareResume = !isMusicPlaying() &&
            finalOpenWords.size <= 1 &&
            (resolvedCmdIntent == AssistantIntent.Resume || DesktopIntentResolver.isBarePlayLeadCommand(finalCmd, wakeWord))
        val verifiedInstantCmd = if (finalBareResume) {
            finalCmd.ifBlank { finalOpen }
        } else if (!openStartsWithPlay &&
            finalOpenWords.size <= 3 &&
            isSafeInstantControlIntent(resolvedCmdIntent) &&
            !DesktopIntentResolver.isBarePlayLeadCommand(finalCmd, wakeWord)
        ) {
            finalCmd
        } else {
            instantCmdMatch?.takeIf {
                val pi = DesktopIntentResolver.parseCommandOnly(it, wakeWord)
                (finalBareResume || (!openStartsWithPlay && finalOpenWords.size <= 3 && isSafeInstantControlIntent(pi)))
            }
        }
        val trimmedPcm = trimPcmSilence(collected.toShortArray())
        val maxAbs = trimmedPcm.maxOfOrNull { abs(it.toInt()) } ?: 1
        val normalized = if (maxAbs in 45..9_500) {
            val gain = (16_000f / maxAbs.toFloat()).coerceAtMost(10.0f)
            ShortArray(trimmedPcm.size) { i ->
                (trimmedPcm[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } else trimmedPcm
        return DesktopCapturedSpeech(
            pcm = normalized,
            wav = DesktopWavEncoder.encodePcm16Mono(normalized, SAMPLE_RATE),
            instantCommandTranscript = verifiedInstantCmd,
            offlineOpenTranscript = finalOpen.takeIf { it.isNotBlank() },
            offlineOpenAlternatives = finalOpenAlts,
        )
    }

    suspend fun measureOnboardingVoiceSample(
        onProgress: (Float) -> Unit = {},
        onLevel: (Float) -> Unit,
        expectedWordCount: Int = 6,
        silenceTailMs: Long = 1_150L,
    ): DesktopOnboardingSample? = withContext(Dispatchers.IO) {
        micMutex.withLock {
            val line = openMicLineWithRetry() ?: return@withLock null
            val raw = ByteArray(FRAME_SAMPLES * 2)
            val frame = ShortArray(FRAME_SAMPLES)
            val preRoll = DesktopPcmRingBuffer(SAMPLE_RATE / 2)
            val collected = ArrayList<Short>(SAMPLE_RATE * 6)
            val voicedRms = ArrayList<Double>()
            var ambientRms = 75.0
            var peakRms = 0.0
            var heardStart = 0L
            var lastVoicedMs = 0L
            var spokenUnits = 0f
            val targetUnits = (expectedWordCount * 8.5f).coerceIn(30f, 70f)
            val minRequiredVoicedFrames = (expectedWordCount * 5).coerceIn(22, 34)
            val minSpeakDurationMs = (expectedWordCount * 220L).coerceIn(1_150L, 1_900L)
            val startMs = System.currentTimeMillis()
            val deadline = startMs + 12_500L

            try {
                while (coroutineContext.isActive && System.currentTimeMillis() < deadline) {
                    val readBytes = line.read(raw, 0, raw.size)
                    if (readBytes <= 0) {
                        delay(10)
                        continue
                    }
                    val n = readBytes / 2
                    var sumSq = 0.0
                    for (i in 0 until n) {
                        val s = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                        frame[i] = s
                        val v = s.toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / n.coerceAtLeast(1))
                    val now = System.currentTimeMillis()
                    if (rms > peakRms) peakRms = rms
                    onLevel((rms / 2000.0).toFloat().coerceIn(0f, 1f))
                    if (heardStart == 0L) {
                        preRoll.write(frame, n)
                        if (rms < ambientRms * 1.45 && (now - startMs) < 450L) {
                            ambientRms = (ambientRms * 0.85 + rms * 0.15).coerceIn(20.0, 220.0)
                        }
                    } else {
                        for (i in 0 until n) collected.add(frame[i])
                    }
                    val voiceThreshold = maxOf(ambientRms * 1.65, 92.0)
                    if (rms > voiceThreshold) {
                        voicedRms += rms
                        if (heardStart == 0L && voicedRms.size >= 3) {
                            heardStart = now
                            preRoll.snapshot().forEach { collected.add(it) }
                        }
                        lastVoicedMs = now
                        spokenUnits += 1f
                        onProgress((spokenUnits / targetUnits).coerceIn(0.05f, 0.96f))
                    }
                    if (heardStart > 0L &&
                        voicedRms.size >= minRequiredVoicedFrames &&
                        (now - heardStart) >= minSpeakDurationMs &&
                        (now - lastVoicedMs) >= silenceTailMs
                    ) {
                        onProgress(1f)
                        break
                    }
                }
                if (voicedRms.size >= minRequiredVoicedFrames && peakRms >= 95.0) onProgress(1f)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                DesktopAssistantSettings.log("Desktop onboarding capture recovered: ${t.message}")
                return@withLock null
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
                onLevel(0f)
            }
            if (heardStart == 0L || peakRms < 28.0 || voicedRms.size < minRequiredVoicedFrames || collected.size < SAMPLE_RATE / 2) {
                return@withLock null
            }
            val pcmArr = collected.toShortArray()
            val maxAbs = pcmArr.maxOfOrNull { abs(it.toInt()) } ?: 1
            val normalized = if (maxAbs in 45..9_500) {
                val gain = (16_000f / maxAbs.toFloat()).coerceAtMost(10.0f)
                ShortArray(pcmArr.size) { i ->
                    (pcmArr[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            } else pcmArr
            DesktopOnboardingSample(voicedRms.average().toFloat(), ambientRms.toFloat(), normalized, DesktopWavEncoder.encodePcm16Mono(normalized, SAMPLE_RATE))
        }
    }

    /**
     * KWS-gated barge-in detector when "Interrupt While Speaking" is ON.
     * Requires the active wake phrase ("Hey <WakeWord>") rather than raw VAD energy so Vio's own
     * TTS output (e.g., long stories/shayari) or background songs never self-trigger an interruption.
     */
    suspend fun waitForBargeInSpeech(
        canRun: () -> Boolean,
        isMusicPlaying: () -> Boolean = { false },
        wakeWord: WakeWord = DesktopAssistantSettings.wakeWord.value,
    ): Boolean = withContext(Dispatchers.IO) {
        micMutex.withLock {
            val strictMusic = isMusicPlaying()
            val kwsSession = DesktopSherpaKwsEngine.openSession(
                wakeWord = wakeWord,
                strictMusicMode = strictMusic,
                calibratedRmsFloor = DesktopAssistantSettings.calibratedRmsFloor.value,
            )
            DesktopVoskEngine.ensureBundledDefaults()
            val bargeSession = if (kwsSession == null) DesktopVoskEngine.createBargeInSession(wakeWord) else null
            if (kwsSession == null && bargeSession == null) return@withLock false
            val line = openMicLineWithRetry() ?: run {
                kwsSession?.close()
                bargeSession?.close()
                return@withLock false
            }
            val raw = ByteArray(FRAME_SAMPLES * 2)
            val frame = ShortArray(FRAME_SAMPLES)
            val preRoll = DesktopPcmRingBuffer((SAMPLE_RATE * 0.30).toInt())
            val startMs = System.currentTimeMillis()
            var consecutiveVoiced = 0
            var prevRms = 120.0
            var quietResetFrames = 0
            try {
                while (coroutineContext.isActive && canRun()) {
                    val readBytes = line.read(raw, 0, raw.size)
                    if (readBytes <= 0) {
                        delay(12)
                        continue
                    }
                    val now = System.currentTimeMillis()
                    val n = readBytes / 2
                    for (i in 0 until n) {
                        frame[i] = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                    }
                    val metrics = DesktopAcousticSpeechGate.analyze(frame, n)
                    val impulsive = DesktopAcousticSpeechGate.isImpulsiveOrNonSpeech(metrics, prevRms)
                    prevRms = metrics.rms
                    preRoll.write(frame, n)
                    // Skip initial 280ms speaker startup transient and never feed impulsive clicks/knocks
                    if (now - startMs < 280L || impulsive) continue
                    val playingMusic = isMusicPlaying()
                    val minVocalRms = if (playingMusic) 220.0 else 160.0
                    if (metrics.rms < minVocalRms) {
                        consecutiveVoiced = 0
                        if (bargeSession != null && quietResetFrames < 6) {
                            bargeSession.feed(frame, n)
                            quietResetFrames++
                            if (quietResetFrames == 6) {
                                val fin = bargeSession.finalizeGrammarText()
                                if (DesktopVoskEngine.isValidBargeInText(fin) &&
                                    WakeWordMatcher.matchesStrictStage1Wake(fin, wakeWord, strictMusicMode = playingMusic)
                                ) {
                                    return@withLock true
                                }
                                bargeSession.reset()
                            }
                        }
                        continue
                    }
                    if (kwsSession != null) {
                        if (kwsSession.feed(frame, n) != null) {
                            DesktopAssistantSettings.log("BARGE_IN confirmed by KWS wake phrase='Hey ${wakeWord.displayName}' music=$playingMusic")
                            return@withLock true
                        }
                    } else if (bargeSession != null) {
                        if (consecutiveVoiced == 0) {
                            val pre = preRoll.snapshot()
                            if (pre.isNotEmpty()) bargeSession.feed(pre, pre.size)
                        }
                        bargeSession.feed(frame, n)
                        quietResetFrames = 0
                        consecutiveVoiced++
                        if (consecutiveVoiced >= 6 &&
                            WakeWordMatcher.matchesStrictStage1Wake(bargeSession.currentGrammarText(), wakeWord, strictMusicMode = playingMusic)
                        ) {
                            return@withLock true
                        }
                    }
                }
            } catch (_: Throwable) {
                return@withLock false
            } finally {
                kwsSession?.close()
                bargeSession?.close()
                runCatching { line.stop() }
                runCatching { line.close() }
            }
            false
        }
    }
}
