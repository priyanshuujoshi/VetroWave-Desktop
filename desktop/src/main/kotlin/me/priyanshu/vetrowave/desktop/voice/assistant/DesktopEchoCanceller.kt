package me.priyanshu.vetrowave.desktop.voice.assistant

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight acoustic echo canceller (NLMS adaptive filter) driven by a Windows system-output
 * loopback reference (`Stereo Mix` when enabled, or VetroWave's own playback reference buffer).
 * Suppresses speaker music/video/call bleed before wake-word detection and VAD endpointing.
 */
class DesktopEchoCanceller(
    private val filterLen: Int = 64,
    private val mu: Float = 0.08f,
) {
    private val refRing = FloatArray(16_000)
    @Volatile private var writePos = 0
    @Volatile private var refRms = 0f
    private val weights = FloatArray(filterLen)
    private val history = FloatArray(filterLen)
    private var histPos = 0

    @Volatile private var loopbackThread: Thread? = null
    @Volatile private var loopbackRunning = false
    @Volatile private var loopbackSource: String = "none"

    fun activeLoopbackSource(): String = loopbackSource
    fun currentReferenceRms(): Float = refRms

    /** Push 16 kHz mono playback reference samples (from loopback or VetroWave audio engine). */
    fun pushReference(samples: ShortArray, count: Int = samples.size) {
        if (count <= 0) return
        var sumSq = 0.0
        var wp = writePos
        val mask = refRing.size
        for (i in 0 until count) {
            val v = samples[i].toFloat() / 32768f
            refRing[wp] = v
            wp = (wp + 1) % mask
            sumSq += (samples[i].toDouble() * samples[i].toDouble())
        }
        writePos = wp
        refRms = sqrt(sumSq / count).toFloat()
    }

    /** Optional auto-attach to Windows Stereo Mix loopback for system-wide output AEC (videos/calls/music). */
    fun startSystemLoopbackIfAvailable() {
        if (loopbackRunning) return
        val mixerInfo = AudioSystem.getMixerInfo().firstOrNull { mi ->
            val n = mi.name.lowercase()
            (n.contains("stereo mix") || n.contains("loopback") || n.contains("what u hear")) &&
                runCatching {
                    AudioSystem.getMixer(mi).isLineSupported(
                        DataLine.Info(TargetDataLine::class.java, AudioFormat(48_000f, 16, 1, true, false)),
                    ) || AudioSystem.getMixer(mi).isLineSupported(
                        DataLine.Info(TargetDataLine::class.java, AudioFormat(16_000f, 16, 1, true, false)),
                    )
                }.getOrDefault(false)
        } ?: run {
            loopbackSource = "unavailable"
            return
        }

        loopbackRunning = true
        loopbackSource = mixerInfo.name
        loopbackThread = Thread({
            val mixer = AudioSystem.getMixer(mixerInfo)
            val rate = if (mixer.isLineSupported(DataLine.Info(TargetDataLine::class.java, AudioFormat(48_000f, 16, 1, true, false)))) 48_000f else 16_000f
            val fmt = AudioFormat(rate, 16, 1, true, false)
            val line = runCatching {
                (mixer.getLine(DataLine.Info(TargetDataLine::class.java, fmt)) as TargetDataLine).apply {
                    open(fmt)
                    start()
                }
            }.getOrNull() ?: run {
                loopbackRunning = false
                loopbackSource = "unavailable"
                return@Thread
            }
            val factor = (rate / 16_000f).toInt().coerceAtLeast(1)
            val raw = ByteArray(512 * factor * 2)
            val out16 = ShortArray(512)
            DesktopAssistantSettings.log("AEC loopback attached: ${mixerInfo.name} (${rate.toInt()} Hz -> 16 kHz)")
            try {
                while (loopbackRunning) {
                    val got = line.read(raw, 0, raw.size)
                    if (got <= 0) {
                        Thread.sleep(10)
                        continue
                    }
                    val totalIn = got / 2
                    val totalOut = totalIn / factor
                    if (totalOut <= 0) continue
                    for (o in 0 until totalOut) {
                        var acc = 0
                        val base = o * factor * 2
                        for (k in 0 until factor) {
                            val idx = base + k * 2
                            acc += ((raw[idx + 1].toInt() shl 8) or (raw[idx].toInt() and 0xFF)).toShort().toInt()
                        }
                        out16[o] = (acc / factor).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    pushReference(out16, totalOut)
                }
            } catch (_: Throwable) {
                // Silent close on device removal / shutdown.
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
                loopbackRunning = false
            }
        }, "vetrowave-aec-loopback").apply {
            isDaemon = true
            start()
        }
    }

    fun stopSystemLoopback() {
        loopbackRunning = false
        loopbackThread?.let { runCatching { it.join(250) } }
        loopbackThread = null
    }

    /**
     * Applies NLMS adaptive cancellation to a 16 kHz mono mic frame in-place (writes into [out]).
     * Returns true if strong system output echo dominates the frame.
     */
    fun processFrame(mic: ShortArray, count: Int, out: ShortArray = ShortArray(count)): Boolean {
        val currentRefRms = refRms
        if (currentRefRms < 35f) {
            System.arraycopy(mic, 0, out, 0, count)
            return false
        }
        val wp = writePos
        val ringLen = refRing.size
        val startRef = (wp - count + ringLen) % ringLen
        var micSumSq = 0.0
        var outSumSq = 0.0
        for (i in 0 until count) {
            val d = mic[i].toFloat() / 32768f
            val x = refRing[(startRef + i) % ringLen]
            history[histPos] = x
            var y = 0f
            var norm = 1e-4f
            var idx = histPos
            for (k in 0 until filterLen) {
                val hk = history[idx]
                y += weights[k] * hk
                norm += hk * hk
                idx = if (idx == 0) filterLen - 1 else idx - 1
            }
            val e = (d - y).coerceIn(-1f, 1f)
            val step = (mu / norm) * e
            idx = histPos
            for (k in 0 until filterLen) {
                weights[k] = (weights[k] + step * history[idx]).coerceIn(-1.5f, 1.5f)
                idx = if (idx == 0) filterLen - 1 else idx - 1
            }
            histPos = (histPos + 1) % filterLen
            val s = (e * 32768f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i] = s
            micSumSq += mic[i].toDouble() * mic[i].toDouble()
            outSumSq += s.toDouble() * s.toDouble()
        }
        val micRms = sqrt(micSumSq / count)
        val outRms = sqrt(outSumSq / count)
        // Return true when echo dominates (reference loud and residual didn't clear far above bleed floor).
        return currentRefRms > 450f && micRms > 120.0 && outRms < currentRefRms * 0.45 && abs(micRms - outRms) < micRms * 0.7
    }

    fun reset() {
        weights.fill(0f)
        history.fill(0f)
        histPos = 0
        refRms = 0f
    }
}
