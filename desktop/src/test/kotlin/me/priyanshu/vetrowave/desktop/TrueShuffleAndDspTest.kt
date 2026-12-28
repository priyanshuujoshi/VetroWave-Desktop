package me.priyanshu.vetrowave.desktop

import com.music.bitchord.data.model.durationMillis
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import me.priyanshu.vetrowave.desktop.audio.DesktopAutomixEngine
import me.priyanshu.vetrowave.desktop.audio.DesktopKaraokeDsp
import me.priyanshu.vetrowave.desktop.audio.DesktopPcmDsp
import me.priyanshu.vetrowave.desktop.audio.ShuffleDeck
import me.priyanshu.vetrowave.desktop.state.GoogleDesktopAuth
import me.priyanshu.vetrowave.desktop.state.PersistedDesktopSong
import me.priyanshu.vetrowave.desktop.state.PersistedLastSession
import me.priyanshu.vetrowave.desktop.theme.DESKTOP_VETRO_THEMES
import me.priyanshu.vetrowave.desktop.theme.generateDesktopLightThemeStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class TrueShuffleAndDspTest {

    @Test
    fun shuffleDeckVisitsEveryTrackBeforeRepeating() {
        val deck = ShuffleDeck(random = Random(42L))
        val size = 12
        deck.reshuffle(size, currentIndex = 0)

        val firstCycle = mutableListOf(0)
        repeat(11) {
            val next = deck.next(size, firstCycle.last(), wrapCycle = false)
            assertNotNull("Expected index in first shuffle cycle at step $it", next)
            firstCycle.add(next!!)
        }
        assertEquals((0 until size).toSet(), firstCycle.toSet())
        assertEquals("No track should remain until cycle wraps", null, deck.next(size, firstCycle.last(), wrapCycle = false))
    }

    @Test
    fun shuffleDeckReshuffleAnchorsCurrentAndVisitsAll() {
        val deck = ShuffleDeck(random = Random(7L))
        val size = 8
        deck.reshuffle(size, currentIndex = 2)
        val firstNext = deck.next(size, 2, wrapCycle = false)
        assertNotNull(firstNext)
        deck.reshuffle(size, currentIndex = 2)

        val visited = mutableListOf<Int>()
        var curr = 2
        while (true) {
            val n = deck.next(size, curr, wrapCycle = false) ?: break
            visited += n
            curr = n
        }
        assertTrue("Anchor index 2 should not repeat during remaining cycle", 2 !in visited)
        assertEquals(7, visited.toSet().size)
    }

    @Test
    fun pcmDspEqualizerAndSoftLimiterStayWithinBounds() {
        val dsp = DesktopPcmDsp(48_000.0)
        // Generate 480 frames (10 ms) of 100 Hz stereo sine wave at ~0.7 amplitude.
        val sampleCount = 480
        val buf = ByteArray(sampleCount * 4)
        for (i in 0 until sampleCount) {
            val s = (sin(2.0 * PI * 100.0 * i / 48_000.0) * 0.7 * 32767.0).toInt().coerceIn(-32768, 32767)
            val lo = (s and 0xFF).toByte()
            val hi = ((s ushr 8) and 0xFF).toByte()
            val off = i * 4
            buf[off] = lo
            buf[off + 1] = hi
            buf[off + 2] = lo
            buf[off + 3] = hi
        }
        val baselineRms = dsp.peakRms(buf, buf.size)

        // Heavy +12 dB bass boost on 62 Hz & 125 Hz should boost amplitude cleanly without overflow.
        dsp.updateEq(enabled = true, bandsDb = listOf(10f, 12f, 12f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
        dsp.processStereo16Le(
            pcmBytes = buf,
            byteCount = buf.size,
            masterVolume = 1.0f,
            fadeEnvelope = 1.0f,
            normalizeLoudness = false,
            trackLoudnessDb = null,
        )
        val boostedRms = dsp.peakRms(buf, buf.size)
        assertTrue("Bass boost should increase 100 Hz RMS ($boostedRms > $baselineRms)", boostedRms > baselineRms)
        assertTrue("Soft limiter should keep RMS below 1.0 ($boostedRms)", boostedRms <= 1.0)
    }

    @Test
    fun all27ThemesAndLightStopsWorkCorrectly() {
        assertTrue("Expected at least 27 VetroWave themes, got ${DESKTOP_VETRO_THEMES.size}", DESKTOP_VETRO_THEMES.size >= 27)
        val (primary, secondary, wash) = generateDesktopLightThemeStops(0xFF0044E5L)
        assertTrue("Generated light theme stops must keep opaque alpha", (primary ushr 24) == 0xFFL)
        assertTrue((secondary ushr 24) == 0xFFL)
        assertTrue((wash ushr 24) == 0xFFL)
    }

    @Test
    fun durationParsingHandlesMinutesAndHours() {
        assertEquals(225_000L, "3:45".durationMillis())
        assertEquals(3_661_000L, "1:01:01".durationMillis())
        assertEquals(0L, "".durationMillis())
    }

    @Test
    fun persistedSessionRoundTripsQueueAndPosition() {
        val sample = PersistedLastSession(
            queue = listOf(
                PersistedDesktopSong(
                    videoId = "abc123",
                    title = "Yellow",
                    artist = "Coldplay",
                    durationText = "4:27",
                ),
            ),
            queueIndex = 0,
            positionMs = 92_450L,
            durationMs = 267_000L,
        )
        val encoded = Json.encodeToString(sample)
        val decoded = Json.decodeFromString<PersistedLastSession>(encoded)
        assertEquals(sample, decoded)
    }

    @Test
    fun googleDesktopAuthLocatesInstalledChromiumBrowser() {
        val browser = GoogleDesktopAuth.locateBrowserExecutable()
        assertNotNull("Expected Chrome, Edge, or Brave on Windows for Google Sign-In", browser)
    }

    @Test
    fun karaokeDspAttenuatesCenteredVocalsAndPreservesStereoSide() {
        val karaoke = DesktopKaraokeDsp(48_000.0).apply {
            enabled = true
            reduction = 0.90f
        }
        // Centered 1 kHz vocal tone (L == R) should drop strongly.
        var inSum = 0.0
        var outSum = 0.0
        for (i in 0 until 4800) {
            val s = sin(2.0 * PI * 1000.0 * i / 48_000.0) * 0.6
            val (ol, or) = karaoke.processSample(s, s)
            if (i >= 480) { // skip initial filter transient
                inSum += s * s
                outSum += 0.5 * (ol * ol + or * or)
            }
        }
        assertTrue("Expected centered 1kHz vocal attenuated significantly (out=$outSum < 0.35*in=${inSum * 0.35})", outSum < inSum * 0.35)

        // Pure stereo Side signal (L == -R) should pass through nearly untouched!
        karaoke.reset()
        var sideIn = 0.0
        var sideOut = 0.0
        for (i in 0 until 4800) {
            val s = sin(2.0 * PI * 1000.0 * i / 48_000.0) * 0.6
            val (ol, or) = karaoke.processSample(s, -s)
            if (i >= 480) {
                sideIn += s * s
                sideOut += 0.5 * (ol * ol + or * or)
            }
        }
        assertTrue("Expected stereo side preserved (sideOut=$sideOut > 0.95*sideIn=${sideIn * 0.95})", sideOut > sideIn * 0.95)
    }

    @Test
    fun automixEngineEqualPowerBassSwapAndTempoFoldingWork() {
        // Equal-power crossfade maintains constant energy out^2 + in^2 == 1.0
        val (outMid, inMid) = DesktopAutomixEngine.equalPowerGains(0.5f)
        val energyMid = outMid * outMid + inMid * inMid
        assertTrue("Expected constant midpoint energy ~= 1.0, got $energyMid", kotlin.math.abs(energyMid - 1.0f) < 0.01f)

        // Bass swap dips -12 dB on long blends (>= 10s), -6 dB on short blends
        val (outLong, inLong) = DesktopAutomixEngine.bassSwapDb(0.8f, 12f)
        assertEquals(-12f, outLong, 0.01f)
        assertEquals(0f, inLong, 0.01f)
        val (outShort, _) = DesktopAutomixEngine.bassSwapDb(0.8f, 6f)
        assertEquals(-6f, outShort, 0.01f)

        // Tempo folding: 111 -> 169 folds to 84.5 BPM (half time)
        assertEquals(84.5, DesktopAutomixEngine.foldTempo(111.0, 169.0), 0.01)
        assertEquals(124.0, DesktopAutomixEngine.foldTempo(115.0, 124.0), 0.01)

        // Blend duration adapts downward for weaker beat-grid confidence
        assertEquals(12, DesktopAutomixEngine.chooseBlendSeconds(12, 0.75f))
        assertEquals(8, DesktopAutomixEngine.chooseBlendSeconds(12, 0.50f))
        assertEquals(4, DesktopAutomixEngine.chooseBlendSeconds(12, 0.25f))
    }

    @Test
    fun automixAnalyzerDetectsSynthetic120BpmClickTrack() {
        val sampleRate = 48_000
        val durationSec = 6
        val pcm = FloatArray(sampleRate * durationSec)
        val samplesPerBeat = sampleRate / 2 // 120 BPM = 2 beats/sec
        var idx = 0
        while (idx < pcm.size) {
            val end = minOf(pcm.size, idx + 800)
            for (i in idx until end) {
                val env = 1.0 - (i - idx).toDouble() / 800.0
                pcm[i] = (sin(2.0 * PI * 120.0 * (i - idx) / sampleRate) * env * 0.9).toFloat()
            }
            idx += samplesPerBeat
        }
        val est = me.priyanshu.vetrowave.desktop.audio.DesktopAutomixAnalyzer.estimateBpmAndEnergy(pcm, sampleRate)
        assertTrue("Expected BPM ~= 120 (got ${est.bpm})", kotlin.math.abs(est.bpm - 120.0) <= 6.0)
        assertTrue("Expected positive confidence (got ${est.confidence})", est.confidence > 0.25f)
        assertTrue("Expected non-zero RMS (got ${est.avgRms})", est.avgRms > 0.01f)
    }
}
