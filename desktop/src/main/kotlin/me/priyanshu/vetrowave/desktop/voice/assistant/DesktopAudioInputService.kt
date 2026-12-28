package me.priyanshu.vetrowave.desktop.voice.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.Mixer
import javax.sound.sampled.TargetDataLine
import kotlin.math.abs
import kotlin.math.sqrt

data class DesktopMicDevice(
    val name: String,
    val description: String,
    val preferredSampleRate: Int,
)

data class DesktopMicTestResult(
    val deviceName: String,
    val sampleRateUsed: Int,
    val durationMs: Long,
    val peakAbs: Int,
    val rms: Float,
    val nonZeroRatio: Float,
    val pcm16k: ShortArray,
    val wavBytes: ByteArray,
    val savedWavPath: String,
)

/**
 * Single always-open desktop microphone capture service.
 *
 * Fixes Step 0 findings:
 * 1) Cold-opening a Windows DirectSound TargetDataLine drops ~500-600 ms of audio (all <= 1 LSB).
 *    Keeping ONE stream open with a 650 ms ring-buffer pre-roll prevents cutting off the first word.
 * 2) Capturing at native 48 kHz mono and box-filter decimating to 16 kHz mono avoids DirectSound's
 *    16 kHz attenuation while delivering clean 16 kHz audio to Silero VAD, KWS, and sherpa-onnx ASR.
 */
object DesktopAudioInputService {
    const val TARGET_SAMPLE_RATE = 16_000
    const val FRAME_SAMPLES_16K = 512 // 32 ms frames

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _activeDeviceName = MutableStateFlow("")
    val activeDeviceName: StateFlow<String> = _activeDeviceName.asStateFlow()

    private val _activeCaptureRate = MutableStateFlow(0)
    val activeCaptureRate: StateFlow<Int> = _activeCaptureRate.asStateFlow()

    val echoCanceller = DesktopEchoCanceller()

    private val preRollLock = Any()
    private val preRoll = ShortArray((TARGET_SAMPLE_RATE * 0.65).toInt()) // 650 ms pre-roll
    private var preRollWrite = 0
    private var preRollFilled = 0

    @Volatile private var streamThread: Thread? = null
    @Volatile private var streamRunning = false
    @Volatile private var streamReadyMs = 0L
    @Volatile private var currentSelectedMic = ""

    private val frameListeners = java.util.concurrent.CopyOnWriteArrayList<(ShortArray, Int, Boolean) -> Unit>()

    fun addFrameListener(listener: (ShortArray, Int, Boolean) -> Unit) {
        frameListeners += listener
    }

    fun removeFrameListener(listener: (ShortArray, Int, Boolean) -> Unit) {
        frameListeners -= listener
    }

    fun listCaptureDevices(): List<DesktopMicDevice> {
        val out = mutableListOf<DesktopMicDevice>()
        val seen = LinkedHashSet<String>()
        val fmt48 = AudioFormat(48_000f, 16, 1, true, false)
        val fmt16 = AudioFormat(16_000f, 16, 1, true, false)
        for (mi in AudioSystem.getMixerInfo()) {
            val name = mi.name.orEmpty().trim()
            if (name.isEmpty() || !seen.add(name)) continue
            val lower = name.lowercase()
            // Skip Port / Stereo Mix / output loopback mixers in the user-facing mic dropdown.
            if (lower.startsWith("port ") || lower.contains("stereo mix") || lower.contains("what u hear")) continue
            val mixer = runCatching { AudioSystem.getMixer(mi) }.getOrNull() ?: continue
            val sup48 = runCatching { mixer.isLineSupported(DataLine.Info(TargetDataLine::class.java, fmt48)) }.getOrDefault(false)
            val sup16 = runCatching { mixer.isLineSupported(DataLine.Info(TargetDataLine::class.java, fmt16)) }.getOrDefault(false)
            if (!sup48 && !sup16) continue
            out += DesktopMicDevice(
                name = name,
                description = mi.description.orEmpty(),
                preferredSampleRate = if (sup48) 48_000 else 16_000,
            )
        }
        return out
    }

    private fun resolveBestMixer(preferredName: String): Pair<Mixer.Info?, Int> {
        val devices = AudioSystem.getMixerInfo()
        val fmt48 = AudioFormat(48_000f, 16, 1, true, false)
        val fmt16 = AudioFormat(16_000f, 16, 1, true, false)

        fun pickRate(mi: Mixer.Info): Int? {
            val m = runCatching { AudioSystem.getMixer(mi) }.getOrNull() ?: return null
            if (runCatching { m.isLineSupported(DataLine.Info(TargetDataLine::class.java, fmt48)) }.getOrDefault(false)) return 48_000
            if (runCatching { m.isLineSupported(DataLine.Info(TargetDataLine::class.java, fmt16)) }.getOrDefault(false)) return 16_000
            return null
        }

        if (preferredName.isNotBlank()) {
            val match = devices.firstOrNull { it.name.equals(preferredName, ignoreCase = true) }
            if (match != null) {
                pickRate(match)?.let { return match to it }
            }
        }
        // Prefer an explicit hardware mic (e.g. "Microphone Array (Realtek(R) Audio)") over DirectSound "Primary Sound Capture Driver".
        val explicit = devices.firstOrNull { mi ->
            val n = mi.name.lowercase()
            !n.startsWith("port ") && !n.contains("stereo mix") && !n.contains("primary sound capture") &&
                (n.contains("microphone") || n.contains("headset") || n.contains("mic ")) &&
                pickRate(mi) != null
        }
        if (explicit != null) return explicit to (pickRate(explicit) ?: 48_000)

        return null to 48_000
    }

    @Synchronized
    fun ensureStarted(selectedMicName: String, enableLoopbackAec: Boolean) {
        if (enableLoopbackAec) echoCanceller.startSystemLoopbackIfAvailable() else echoCanceller.stopSystemLoopback()
        if (streamRunning && currentSelectedMic.equals(selectedMicName, ignoreCase = true)) return
        stop()
        currentSelectedMic = selectedMicName
        streamRunning = true
        streamReadyMs = 0L
        synchronized(preRollLock) {
            preRoll.fill(0)
            preRollWrite = 0
            preRollFilled = 0
        }
        streamThread = Thread({
            val (mixerInfo, rate) = resolveBestMixer(selectedMicName)
            val chosenName = mixerInfo?.name ?: "Primary Sound Capture Driver"
            val fmt = AudioFormat(rate.toFloat(), 16, 1, true, false)
            val info = DataLine.Info(TargetDataLine::class.java, fmt)
            val line = runCatching {
                val base = if (mixerInfo != null) AudioSystem.getMixer(mixerInfo).getLine(info) else AudioSystem.getLine(info)
                (base as TargetDataLine).apply {
                    runCatching { open(fmt, (rate / 1000) * 64 * 2) }.onFailure { open(fmt) }
                    start()
                }
            }.getOrNull() ?: run {
                // Fallback to 16 kHz default line if preferred rate failed.
                val f16 = AudioFormat(16_000f, 16, 1, true, false)
                runCatching {
                    (AudioSystem.getLine(DataLine.Info(TargetDataLine::class.java, f16)) as TargetDataLine).apply {
                        open(f16)
                        start()
                    }
                }.getOrNull()
            }
            if (line == null) {
                DesktopAssistantSettings.log("DesktopAudioInputService: failed to open mic '$chosenName'")
                streamRunning = false
                return@Thread
            }
            val actualRate = line.format.sampleRate.toInt().coerceAtLeast(16_000)
            val factor = (actualRate / TARGET_SAMPLE_RATE).coerceAtLeast(1)
            _activeDeviceName.value = chosenName
            _activeCaptureRate.value = actualRate
            DesktopAssistantSettings.log("DesktopAudioInputService started: device='$chosenName' rate=${actualRate}Hz->16kHz factor=$factor")

            val raw = ByteArray(FRAME_SAMPLES_16K * factor * 2)
            val down16 = ShortArray(FRAME_SAMPLES_16K)
            val aecOut = ShortArray(FRAME_SAMPLES_16K)
            val startAt = System.currentTimeMillis()
            try {
                while (streamRunning) {
                    val got = line.read(raw, 0, raw.size)
                    if (got <= 0) {
                        Thread.sleep(8)
                        continue
                    }
                    val totalIn = got / 2
                    val count16 = (totalIn / factor).coerceAtMost(FRAME_SAMPLES_16K)
                    if (count16 <= 0) continue

                    var sumSq = 0.0
                    for (o in 0 until count16) {
                        var acc = 0
                        val base = o * factor * 2
                        for (k in 0 until factor) {
                            val idx = base + k * 2
                            acc += ((raw[idx + 1].toInt() shl 8) or (raw[idx].toInt() and 0xFF)).toShort().toInt()
                        }
                        val v = (acc / factor).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        down16[o] = v
                    }
                    val now = System.currentTimeMillis()
                    // Skip initial 550 ms DirectSound/driver cold-start transient so KWS/VAD never see dead zeroes.
                    if (streamReadyMs == 0L && now - startAt >= 550L) {
                        streamReadyMs = now
                    }
                    val echoDominated = if (DesktopAssistantSettings.echoCancellationEnabled.value) {
                        echoCanceller.processFrame(down16, count16, aecOut)
                    } else {
                        System.arraycopy(down16, 0, aecOut, 0, count16)
                        false
                    }
                    for (i in 0 until count16) {
                        sumSq += aecOut[i].toDouble() * aecOut[i].toDouble()
                    }
                    val rms = sqrt(sumSq / count16).toFloat()
                    _liveLevel.value = (rms / 3200f).coerceIn(0f, 1f)

                    if (streamReadyMs > 0L) {
                        synchronized(preRollLock) {
                            for (i in 0 until count16) {
                                preRoll[preRollWrite] = aecOut[i]
                                preRollWrite = (preRollWrite + 1) % preRoll.size
                                if (preRollFilled < preRoll.size) preRollFilled++
                            }
                        }
                        for (listener in frameListeners) {
                            runCatching { listener(aecOut.copyOf(count16), count16, echoDominated) }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Recovered cleanly on stop/device swap.
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
                _liveLevel.value = 0f
                streamRunning = false
            }
        }, "vetrowave-mic-stream").apply {
            isDaemon = true
            priority = Thread.MAX_PRIORITY - 1
            start()
        }
    }

    fun snapshotPreRoll(): ShortArray = synchronized(preRollLock) {
        if (preRollFilled <= 0) return ShortArray(0)
        val out = ShortArray(preRollFilled)
        val start = if (preRollFilled == preRoll.size) preRollWrite else 0
        for (i in 0 until preRollFilled) {
            out[i] = preRoll[(start + i) % preRoll.size]
        }
        out
    }

    fun isStreamWarm(): Boolean = streamRunning && streamReadyMs > 0L

    @Synchronized
    fun stop() {
        streamRunning = false
        echoCanceller.stopSystemLoopback()
        streamThread?.let { runCatching { it.join(400) } }
        streamThread = null
        _liveLevel.value = 0f
    }

    /**
     * Captures a short diagnostic clip directly from the active continuous stream (no cold-start cut),
     * saves the exact 16 kHz mono WAV fed to the recognizer, and returns stats for the Settings test button.
     */
    suspend fun recordTestClip(durationMs: Long = 3_500L): DesktopMicTestResult = withContext(Dispatchers.IO) {
        val micName = DesktopAssistantSettings.selectedMicName.value
        val aecOn = DesktopAssistantSettings.echoCancellationEnabled.value
        ensureStarted(micName, aecOn)
        val waitStart = System.currentTimeMillis()
        while (!isStreamWarm() && System.currentTimeMillis() - waitStart < 1_800L) {
            Thread.sleep(25)
        }
        val buf = ArrayList<Short>((TARGET_SAMPLE_RATE * (durationMs / 1000.0)).toInt() + 1024)
        val pre = snapshotPreRoll().takeLast(TARGET_SAMPLE_RATE / 4) // 250 ms pre-roll
        pre.forEach { buf.add(it) }
        val lock = Object()
        val listener: (ShortArray, Int, Boolean) -> Unit = { samples, count, _ ->
            synchronized(lock) {
                for (i in 0 until count) buf.add(samples[i])
            }
        }
        addFrameListener(listener)
        try {
            Thread.sleep(durationMs)
        } finally {
            removeFrameListener(listener)
        }
        val pcm = synchronized(lock) { buf.toShortArray() }
        var peak = 0
        var nz = 0
        var sumSq = 0.0
        for (s in pcm) {
            val a = abs(s.toInt())
            if (a > peak) peak = a
            if (s.toInt() != 0) nz++
            sumSq += s.toDouble() * s.toDouble()
        }
        val rms = if (pcm.isNotEmpty()) sqrt(sumSq / pcm.size).toFloat() else 0f
        val nzRatio = if (pcm.isNotEmpty()) nz.toFloat() / pcm.size.toFloat() else 0f
        val wav = encodeWav16kMono(pcm)
        val outFile = File(DesktopWhisperManager.vioDir(), "last_mic_test.wav")
        runCatching { outFile.writeBytes(wav) }
        DesktopMicTestResult(
            deviceName = _activeDeviceName.value.ifBlank { "Default" },
            sampleRateUsed = _activeCaptureRate.value.takeIf { it > 0 } ?: 16_000,
            durationMs = (pcm.size * 1000L) / TARGET_SAMPLE_RATE,
            peakAbs = peak,
            rms = rms,
            nonZeroRatio = nzRatio,
            pcm16k = pcm,
            wavBytes = wav,
            savedWavPath = outFile.absolutePath,
        )
    }

    fun encodeWav16kMono(pcm: ShortArray, sampleRate: Int = TARGET_SAMPLE_RATE): ByteArray {
        val dataBytes = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()
        val out = ByteArrayOutputStream(44 + dataBytes)
        out.write(header)
        val pcmBytes = ByteArray(dataBytes)
        var idx = 0
        for (s in pcm) {
            pcmBytes[idx++] = (s.toInt() and 0xFF).toByte()
            pcmBytes[idx++] = ((s.toInt() shr 8) and 0xFF).toByte()
        }
        out.write(pcmBytes)
        return out.toByteArray()
    }
}
