package me.priyanshu.vetrowave.desktop.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time stereo Karaoke vocal-reduction DSP (`48 kHz`, 16-bit interleaved stereo PCM).
 *
 * Splits the Mid channel `(L + R) / 2` into low bass (`< 250 Hz`), vocal band (`250 Hz - 4.2 kHz`),
 * and high air (`> 4.2 kHz`). Attenuates ONLY the centered vocal band by [reduction] (`0f..1f`)
 * while preserving the full stereo Side `(L - R) / 2`, bass, and treble so drums, bassline,
 * guitars, and reverb stay rich with zero latency.
 */
class DesktopKaraokeDsp(private val sampleRate: Double = 48_000.0) {

    private class OnePoleLp(freqHz: Double, sampleRate: Double) {
        private val alpha = (1.0 - kotlin.math.exp(-2.0 * PI * freqHz / sampleRate)).coerceIn(0.0, 1.0)
        private var z = 0.0
        fun process(x: Double): Double {
            z += alpha * (x - z)
            return z
        }
        fun reset() { z = 0.0 }
    }

    // Two-stage low/high split of Mid channel into bass (<250 Hz), vocal (250-4200 Hz), air (>4200 Hz)
    private val lpLow1 = OnePoleLp(250.0, sampleRate)
    private val lpLow2 = OnePoleLp(250.0, sampleRate)
    private val lpHigh1 = OnePoleLp(4200.0, sampleRate)
    private val lpHigh2 = OnePoleLp(4200.0, sampleRate)

    @Volatile var enabled: Boolean = false
    @Volatile var reduction: Float = 0.85f // 0 = normal vocals, 1 = max vocal removal

    @Synchronized
    fun reset() {
        lpLow1.reset(); lpLow2.reset()
        lpHigh1.reset(); lpHigh2.reset()
    }

    /** Processes one normalized stereo sample pair `(L, R)` in `-1..1` and returns filtered `(L, R)`. */
    fun processSample(l: Double, r: Double): Pair<Double, Double> {
        if (!enabled || reduction <= 0.01f) return l to r
        val mid = 0.5 * (l + r)
        val side = 0.5 * (l - r)

        val low = lpLow2.process(lpLow1.process(mid))
        val upToHigh = lpHigh2.process(lpHigh1.process(mid))
        val vocalBand = upToHigh - low
        val highAir = mid - upToHigh

        val keepVocal = (1.0 - reduction.coerceIn(0f, 1f).toDouble()).coerceIn(0.06, 1.0)
        val newMid = low + (vocalBand * keepVocal) + highAir

        return (newMid + side) to (newMid - side)
    }
}

/**
 * Automix transition engine ported conceptually from BitChord-PC / AutoMix by David Finnegan (AGPL-3.0).
 *
 * Provides:
 * - Equal-power crossfade curves (`cos`/`sin`, constant energy `out² + in² == 1`)
 * - Midpoint bass swap (`-12 dB` on long blends >= 10s, `-6 dB` on shorter blends)
 * - Tempo folding to double/half time when closer (e.g. `111 -> 169` folds to `84.5 BPM`)
 * - Rising high-pass drain cutoff (`30 Hz -> 900 Hz`) on the outgoing track
 */
object DesktopAutomixEngine {

    /** Equal-power `(outgoingGain, incomingGain)` for normalized blend progress `0f..1f`. */
    fun equalPowerGains(progress: Float): Pair<Float, Float> {
        val t = progress.coerceIn(0f, 1f).toDouble()
        val angle = t * (PI / 2.0)
        return cos(angle).toFloat() to sin(angle).toFloat()
    }

    /**
     * Returns `(outgoingBassDb, incomingBassDb)` performing a smooth bass swap over the midpoint.
     * Long blends (`>= 10s`) dip `-12 dB`; shorter blends dip `-6 dB`.
     */
    fun bassSwapDb(progress: Float, blendSeconds: Float): Pair<Float, Float> {
        val t = progress.coerceIn(0f, 1f)
        val dipDb = if (blendSeconds >= 10f) -12f else -6f
        val outDb = when {
            t < 0.4f -> 0f
            t < 0.6f -> dipDb * ((t - 0.4f) / 0.2f)
            else -> dipDb
        }
        val inDb = when {
            t < 0.4f -> dipDb
            t < 0.6f -> dipDb * (1f - (t - 0.4f) / 0.2f)
            else -> 0f
        }
        return outDb to inDb
    }

    /** Linear gain factor from dB. */
    fun dbToLinear(db: Float): Double = 10.0.pow(db.toDouble() / 20.0)

    /**
     * Folds [incomingBpm] to its double or half time when that sits closer to [outgoingBpm].
     * Example: `111 -> 169` folds to `84.5` BPM.
     */
    fun foldTempo(outgoingBpm: Double, incomingBpm: Double): Double {
        if (outgoingBpm <= 0.0 || incomingBpm <= 0.0) return incomingBpm
        val candidates = listOf(incomingBpm * 0.5, incomingBpm, incomingBpm * 2.0)
        return candidates.minByOrNull { abs(it - outgoingBpm) } ?: incomingBpm
    }

    /** Rising high-pass cutoff (Hz) draining the outgoing track during the second half of a blend. */
    fun outgoingHighPassCutoffHz(progress: Float): Double {
        val t = progress.coerceIn(0f, 1f).toDouble()
        if (t <= 0.35) return 30.0
        val u = ((t - 0.35) / 0.65).coerceIn(0.0, 1.0)
        return 30.0 * (30.0.pow(u)) // 30 Hz -> 900 Hz exponential sweep
    }

    /** Adapts max blend length downward when beat-grid confidence is weaker. */
    fun chooseBlendSeconds(maxSeconds: Int, confidence: Float): Int {
        val safeMax = maxSeconds.coerceIn(0, 12)
        if (safeMax == 0) return 0
        return when {
            confidence >= 0.60f -> safeMax
            confidence >= 0.45f -> minOf(safeMax, 8)
            else -> minOf(safeMax, 4)
        }
    }
}
