package me.priyanshu.vetrowave.desktop.audio

import me.priyanshu.vetrowave.desktop.state.DesktopSettings
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Manages the bundled Karaoke & Beat-This ONNX models (`vocals_umxhq_int8.onnx` and
 * `beat_this_final0_q8.onnx`, byte-for-byte identical between VetroWave Mobile and BitChord-PC)
 * and provides pure-Kotlin PCM BPM/energy analysis for AutoMix transitions.
 */
object DesktopOnnxAudioModels {
    const val VOCALS_MODEL_NAME = "vocals_umxhq_int8.onnx"
    const val VOCALS_MODEL_BYTES = 9_054_206L

    const val BEAT_MODEL_NAME = "beat_this_final0_q8.onnx"
    const val BEAT_MODEL_BYTES = 23_138_816L

    fun modelsDir(): File = File(DesktopSettings.homeDir, "audio_models").apply { mkdirs() }

    /** Extracts a bundled ONNX model from classpath resources into `~/.vetrowave/audio_models/` once. */
    fun ensureExtracted(modelName: String, expectedBytes: Long): File? {
        val out = File(modelsDir(), modelName)
        if (out.isFile && out.length() == expectedBytes) return out
        val resourcePath = "/audio/models/$modelName"
        val stream = DesktopOnnxAudioModels::class.java.getResourceAsStream(resourcePath) ?: return null
        return runCatching {
            val tmp = File(modelsDir(), "$modelName.tmp")
            stream.use { input ->
                tmp.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            if (tmp.length() != expectedBytes) {
                tmp.delete()
                return null
            }
            if (out.exists()) out.delete()
            tmp.renameTo(out)
            out
        }.getOrNull()
    }

    fun isVocalsModelAvailable(): Boolean =
        ensureExtracted(VOCALS_MODEL_NAME, VOCALS_MODEL_BYTES) != null

    fun isBeatModelAvailable(): Boolean =
        ensureExtracted(BEAT_MODEL_NAME, BEAT_MODEL_BYTES) != null
}

data class BpmEstimate(
    val bpm: Double,
    val confidence: Float,
    val avgRms: Float,
)

/**
 * Pure-Kotlin onset-envelope autocorrelation BPM & energy analyzer for AutoMix planning.
 * Works immediately on any decoded PCM buffer with zero external native dependencies.
 */
object DesktopAutomixAnalyzer {

    fun estimateBpmAndEnergy(
        pcmMono: FloatArray,
        sampleRate: Int = 48_000,
        hopSize: Int = 1024,
        minBpm: Double = 70.0,
        maxBpm: Double = 180.0,
    ): BpmEstimate {
        if (pcmMono.size < hopSize * 16) return BpmEstimate(0.0, 0f, 0f)
        val numFrames = pcmMono.size / hopSize
        val energy = FloatArray(numFrames)
        var totalSq = 0.0
        for (f in 0 until numFrames) {
            var sq = 0.0
            val base = f * hopSize
            for (i in 0 until hopSize) {
                val s = pcmMono[base + i].toDouble()
                sq += s * s
            }
            totalSq += sq
            energy[f] = sqrt(sq / hopSize).toFloat()
        }
        val avgRms = sqrt(totalSq / (numFrames * hopSize)).toFloat()

        // Half-wave rectified first-order energy novelty (onset envelope)
        val onset = FloatArray(numFrames)
        for (f in 1 until numFrames) {
            onset[f] = max(0f, energy[f] - energy[f - 1])
        }

        val fps = sampleRate.toDouble() / hopSize.toDouble()
        val minLag = (fps * 60.0 / maxBpm).toInt().coerceAtLeast(2)
        val maxLag = (fps * 60.0 / minBpm).toInt().coerceAtMost(numFrames / 2)
        if (maxLag <= minLag) return BpmEstimate(0.0, 0f, avgRms)

        var zeroLag = 0.0
        for (f in 0 until numFrames) zeroLag += onset[f].toDouble() * onset[f].toDouble()
        if (zeroLag <= 1e-9) return BpmEstimate(0.0, 0f, avgRms)

        var bestLag = minLag
        var bestCorr = 0.0
        var sumCorr = 0.0
        var count = 0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            for (f in lag until numFrames) {
                corr += onset[f].toDouble() * onset[f - lag].toDouble()
            }
            val norm = corr / zeroLag
            sumCorr += abs(norm)
            count++
            if (norm > bestCorr) {
                bestCorr = norm
                bestLag = lag
            }
        }
        val meanCorr = if (count > 0) sumCorr / count else 0.0
        val bpm = 60.0 * fps / bestLag.toDouble()
        // Confidence scales smoothly by how strongly the winning lag stands above average correlation.
        val ratio = if (meanCorr > 1e-6) (bestCorr / meanCorr) else 0.0
        val conf = ((ratio - 1.2) / 3.0).toFloat().coerceIn(0f, 1f)
        return BpmEstimate(bpm = bpm, confidence = conf, avgRms = avgRms)
    }
}
