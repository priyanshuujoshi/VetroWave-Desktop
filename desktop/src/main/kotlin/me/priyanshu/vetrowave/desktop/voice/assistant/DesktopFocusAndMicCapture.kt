package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
}

data class DesktopCapturedSpeech(val pcm: ShortArray, val wav: ByteArray)
data class DesktopOnboardingSample(val meanRms: Float, val ambientRms: Float, val pcm: ShortArray, val wav: ByteArray)

class DesktopWakeDetector {
    companion object {
        const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = 512
    }

    private fun openMicLine(): TargetDataLine? {
        val format = AudioFormat(SAMPLE_RATE.toFloat(), 16, 1, true, false)
        val info = DataLine.Info(TargetDataLine::class.java, format)
        if (!AudioSystem.isLineSupported(info)) return null
        return runCatching {
            (AudioSystem.getLine(info) as TargetDataLine).apply {
                open(format, FRAME_SAMPLES * 8)
                start()
            }
        }.getOrNull()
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
        calibratedRmsFloor: () -> Float,
        onLevel: (Float) -> Unit,
        onWakeAudioReady: suspend (preRollPcm: ShortArray) -> Boolean,
    ) = withContext(Dispatchers.IO) {
        val line = openMicLine() ?: return@withContext
        val raw = ByteArray(FRAME_SAMPLES * 2)
        val frame = ShortArray(FRAME_SAMPLES)
        val candidates = Channel<ShortArray>(capacity = 2, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        val triggered = java.util.concurrent.atomic.AtomicBoolean(false)

        try {
            coroutineScope {
                val verifierJob = launch(Dispatchers.IO) {
                    try {
                        for (chunk in candidates) {
                            if (!canRun() || triggered.get()) break
                            val maxAbs = chunk.maxOfOrNull { abs(it.toInt()) } ?: 1
                            val normalized = if (maxAbs in 70..8_500) {
                                val gain = (14_000f / maxAbs.toFloat()).coerceAtMost(8.0f)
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

                val ring = DesktopPcmRingBuffer((SAMPLE_RATE * 0.45).toInt())
                val phrase = ArrayList<Short>(SAMPLE_RATE * 2)
                var inPhrase = false
                var ambientRms = 120.0
                var speechFrames = 0
                var quietFrames = 0
                var lastUiEmitMs = 0L
                var lastDispatchMs = 0L

                while (coroutineContext.isActive && canRun() && !triggered.get()) {
                    val readBytes = line.read(raw, 0, raw.size)
                    if (readBytes <= 0) {
                        delay(12)
                        continue
                    }
                    val n = readBytes / 2
                    var sumSq = 0.0
                    var zcr = 0
                    for (i in 0 until n) {
                        val s = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                        frame[i] = s
                        val v = s.toDouble()
                        sumSq += v * v
                        if (i > 0 && ((frame[i] >= 0) != (frame[i - 1] >= 0))) zcr++
                    }
                    val rms = sqrt(sumSq / n.coerceAtLeast(1))
                    val zcrRatio = zcr.toFloat() / n.coerceAtLeast(1)
                    val now = System.currentTimeMillis()
                    val playingMusic = isMusicPlaying()
                    val cal = calibratedRmsFloor()
                    val baseFloor = if (cal > 140f) (cal * 0.16).coerceIn(70.0, 180.0) else 85.0
                    val minFloor = if (playingMusic) maxOf(baseFloor * 1.25, 110.0) else baseFloor
                    val energyGate = maxOf(ambientRms * (if (playingMusic) 1.38 else 1.32), minFloor)

                    if (!inPhrase && rms < energyGate) {
                        ambientRms = (ambientRms * 0.94 + rms * 0.06).coerceIn(45.0, if (playingMusic) 220.0 else 200.0)
                    }
                    val isVoice = rms > energyGate && zcrRatio in 0.02f..0.38f
                    if (now - lastUiEmitMs > 180L) {
                        onLevel(if (isVoice) (rms / 2400.0).toFloat().coerceIn(0.05f, 1f) else 0f)
                        lastUiEmitMs = now
                    }

                    if (!inPhrase) {
                        ring.write(frame, n)
                        if (isVoice) {
                            speechFrames++
                            if (speechFrames >= 3) {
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
                        val enoughTail = quietFrames >= 9 && speechFrames >= 3
                        val maxWin = if (playingMusic) (SAMPLE_RATE * 1.45).toInt() else (SAMPLE_RATE * 2.1).toInt()
                        val reachedMax = phrase.size >= maxWin
                        if (enoughTail || reachedMax) {
                            if (phrase.size >= (SAMPLE_RATE * 0.36).toInt() && speechFrames >= 3 && (!playingMusic || now - lastDispatchMs >= 200L)) {
                                lastDispatchMs = now
                                candidates.trySend(phrase.toShortArray())
                            }
                            if (playingMusic && reachedMax && !enoughTail) {
                                val keep = (SAMPLE_RATE * 0.50).toInt().coerceAtMost(phrase.size)
                                val tail = ArrayList<Short>(keep)
                                for (k in (phrase.size - keep) until phrase.size) tail.add(phrase[k])
                                phrase.clear()
                                phrase.addAll(tail)
                                quietFrames = 0
                                speechFrames = 3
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
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Desktop wake listener recovered: ${t.message}")
        } finally {
            candidates.close()
            runCatching { line.stop() }
            runCatching { line.close() }
            onLevel(0f)
        }
    }

    suspend fun captureCommandSpeech(
        canRun: () -> Boolean,
        maxDurationMs: Long = 8_500L,
        noSpeechTimeoutMs: Long = 5_000L,
        silenceTailMs: Long = 1_050L,
        onLevel: (Float) -> Unit,
    ): DesktopCapturedSpeech? = withContext(Dispatchers.IO) {
        val line = openMicLine() ?: return@withContext null
        val raw = ByteArray(FRAME_SAMPLES * 2)
        val collected = ArrayList<Short>(SAMPLE_RATE * 5)
        val startMs = System.currentTimeMillis()
        var lastSpeechMs = startMs
        var heardSpeech = false
        var voicedFrames = 0
        var ambientRms = 110.0
        var peakRms = 0.0

        try {
            while (coroutineContext.isActive && canRun()) {
                val now = System.currentTimeMillis()
                if (now - startMs >= maxDurationMs) break
                if (!heardSpeech && (now - startMs) >= noSpeechTimeoutMs) break
                val readBytes = line.read(raw, 0, raw.size)
                if (readBytes <= 0) {
                    delay(10)
                    continue
                }
                val n = readBytes / 2
                var sumSq = 0.0
                for (i in 0 until n) {
                    val s = ((raw[i * 2 + 1].toInt() shl 8) or (raw[i * 2].toInt() and 0xFF)).toShort()
                    collected.add(s)
                    val v = s.toDouble()
                    sumSq += v * v
                }
                val rms = sqrt(sumSq / n.coerceAtLeast(1))
                if (rms > peakRms) peakRms = rms
                onLevel((rms / 2400.0).toFloat().coerceIn(0f, 1f))
                if (!heardSpeech && rms < ambientRms * 1.5 && (now - startMs) < 350L) {
                    ambientRms = ambientRms * 0.85 + rms * 0.15
                }
                if (rms > maxOf(ambientRms * 1.80, 140.0)) {
                    voicedFrames++
                    if (voicedFrames >= 3) heardSpeech = true
                    lastSpeechMs = now
                } else if (heardSpeech && (now - lastSpeechMs) >= silenceTailMs && (now - startMs) >= 1_200L) {
                    break
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Desktop Stage 2 capture recovered: ${t.message}")
            return@withContext null
        } finally {
            runCatching { line.stop() }
            runCatching { line.close() }
            onLevel(0f)
        }

        if (!canRun() || !heardSpeech || voicedFrames < 5 || peakRms < 140.0 || collected.size < SAMPLE_RATE / 3) {
            return@withContext null
        }
        val pcmArr = collected.toShortArray()
        val maxAbs = pcmArr.maxOfOrNull { abs(it.toInt()) } ?: 1
        val normalized = if (maxAbs in 80..9_500) {
            val gain = (16_000f / maxAbs.toFloat()).coerceAtMost(10.0f)
            ShortArray(pcmArr.size) { i ->
                (pcmArr[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } else pcmArr
        DesktopCapturedSpeech(normalized, DesktopWavEncoder.encodePcm16Mono(normalized, SAMPLE_RATE))
    }

    suspend fun measureOnboardingVoiceSample(
        onProgress: (Float) -> Unit = {},
        onLevel: (Float) -> Unit,
        expectedWordCount: Int = 6,
        silenceTailMs: Long = 1_150L,
    ): DesktopOnboardingSample? = withContext(Dispatchers.IO) {
        val line = openMicLine() ?: return@withContext null
        val raw = ByteArray(FRAME_SAMPLES * 2)
        val frame = ShortArray(FRAME_SAMPLES)
        val preRoll = DesktopPcmRingBuffer(SAMPLE_RATE / 2)
        val collected = ArrayList<Short>(SAMPLE_RATE * 6)
        val voicedRms = ArrayList<Double>()
        var ambientRms = 120.0
        var peakRms = 0.0
        var heardStart = 0L
        var lastVoicedMs = 0L
        var spokenUnits = 0f
        val targetUnits = (expectedWordCount * 6.5f).coerceIn(22f, 58f)
        val minRequiredVoicedFrames = (expectedWordCount * 3).coerceIn(12, 24)
        val startMs = System.currentTimeMillis()
        val deadline = startMs + 11_000L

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
                onLevel((rms / 2400.0).toFloat().coerceIn(0f, 1f))
                if (heardStart == 0L) {
                    preRoll.write(frame, n)
                    if (rms < ambientRms * 1.45 && (now - startMs) < 450L) {
                        ambientRms = ambientRms * 0.85 + rms * 0.15
                    }
                } else {
                    for (i in 0 until n) collected.add(frame[i])
                }
                val voiceThreshold = maxOf(ambientRms * 1.95, 170.0)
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
                if (heardStart > 0L && voicedRms.size >= minRequiredVoicedFrames && (now - lastVoicedMs) >= silenceTailMs) {
                    onProgress(1f)
                    break
                }
            }
            if (voicedRms.size >= minRequiredVoicedFrames && peakRms >= 185.0) onProgress(1f)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            DesktopAssistantSettings.log("Desktop onboarding capture recovered: ${t.message}")
            return@withContext null
        } finally {
            runCatching { line.stop() }
            runCatching { line.close() }
            onLevel(0f)
        }
        if (heardStart == 0L || peakRms < 185.0 || voicedRms.size < minRequiredVoicedFrames || collected.size < SAMPLE_RATE / 2) {
            return@withContext null
        }
        val pcmArr = collected.toShortArray()
        val maxAbs = pcmArr.maxOfOrNull { abs(it.toInt()) } ?: 1
        val normalized = if (maxAbs in 80..9_500) {
            val gain = (16_000f / maxAbs.toFloat()).coerceAtMost(10.0f)
            ShortArray(pcmArr.size) { i ->
                (pcmArr[i] * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        } else pcmArr
        DesktopOnboardingSample(voicedRms.average().toFloat(), ambientRms.toFloat(), normalized, DesktopWavEncoder.encodePcm16Mono(normalized, SAMPLE_RATE))
    }
}
