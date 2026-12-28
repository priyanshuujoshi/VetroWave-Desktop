package me.priyanshu.vetrowave.desktop.voice.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopVioAssistantTest {

    @Test
    fun `wake matcher enforces strict two-word Hey calling while strict music mode blocks lyrics`() {
        assertTrue(WakeWordMatcher.matchesWakePhrase("Hey Vio play Tu Aisa Kaise Hai", WakeWord.VIO))
        assertTrue(WakeWordMatcher.matchesWakePhrase("hey veera skip song", WakeWord.VIRA))
        assertFalse(WakeWordMatcher.matchesWakePhrase("Hi Vio play music", WakeWord.VIO))
        assertFalse(WakeWordMatcher.matchesWakePhrase("play blinding lights", WakeWord.VIO))
        assertEquals("play Tu Aisa Kaise Hai", WakeWordMatcher.stripWakeGreeting("Hey Vio, play Tu Aisa Kaise Hai", WakeWord.VIO))

        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("vo kya hai", WakeWord.VIO))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("hey view", WakeWord.VIO))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("hi leo", WakeWord.VIO))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("Hi Vio pause", WakeWord.VIO, strictMusicMode = true))
        assertTrue(WakeWordMatcher.extractLearnedAliases("hey talking play my liked songs", WakeWord.VIO).isEmpty())
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("hey view from the window", WakeWord.VIO, strictMusicMode = true))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("te veo otra vez", WakeWord.VIO, strictMusicMode = true))
        assertTrue(WakeWordMatcher.matchesStrictStage1Wake("tum ho hey vio", WakeWord.VIO, strictMusicMode = true))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("Vio pause", WakeWord.VIO, strictMusicMode = true))
        assertTrue(WakeWordMatcher.matchesStrictStage1Wake("Hey Vio pause", WakeWord.VIO, strictMusicMode = true))
    }

    @Test
    fun `local desktop intent parser and 5 female presets work accurately`() {
        val play = DesktopIntentResolver.parseLocal("Hey Vio play Tu Aisa Kaise Hai", WakeWord.VIO)
        assertTrue(play is AssistantIntent.PlayQuery)
        assertEquals("Tu Aisa Kaise Hai", (play as AssistantIntent.PlayQuery).query)
        assertEquals(AssistantIntent.PlayQuery("Kesariya", "song"), DesktopIntentResolver.parseLocal("paly Kesariya", WakeWord.VIO))
        assertEquals(AssistantIntent.PlayQuery("Starboy", "song"), DesktopIntentResolver.parseCommandOnly("Play, Starboy.", WakeWord.VIO))
        assertEquals(AssistantIntent.PlayQuery("तू ऐसा कैसा है", "song"), DesktopIntentResolver.parseCommandOnly("प्ले, तू ऐसा कैसा है", WakeWord.VIO))
        assertEquals(AssistantIntent.Resume, DesktopIntentResolver.parseCommandOnly("Play,", WakeWord.VIO))
        assertEquals(AssistantIntent.Resume, DesktopIntentResolver.parseWacosResponse("@play play").intent)
        assertEquals(AssistantIntent.SetSleepTimerMinutes(15), DesktopIntentResolver.parseCommandOnly("pon un temporizador de 15 minutos", WakeWord.VIO))
        assertEquals(AssistantIntent.NextTrack, DesktopIntentResolver.parseCommandOnly("nächster song", WakeWord.VIO))
        assertTrue(DesktopIntentResolver.parseLocal("gracias", WakeWord.VIO) is AssistantIntent.SpeakReply)
        assertTrue(DesktopAssistantSettings.wakeAckEnabled.value)
        assertTrue(DesktopAssistantSettings.bargeInEnabled.value)
        assertEquals(AssistantIntent.Unknown, DesktopIntentResolver.parseLocal("pray for peace", WakeWord.VIO))
        assertEquals(AssistantIntent.Unknown, DesktopIntentResolver.parseLocal("pay the bill", WakeWord.VIO))
        assertEquals(AssistantIntent.Unknown, DesktopIntentResolver.parseLocal("play games tonight", WakeWord.VIO))
        assertEquals(AssistantIntent.Pause, DesktopIntentResolver.parseLocal("pause music", WakeWord.VIO))
        assertEquals(AssistantIntent.NextTrack, DesktopIntentResolver.parseLocal("next song", WakeWord.VIO))
        assertEquals(AssistantIntent.SetVolumePercent(65), DesktopIntentResolver.parseLocal("set volume 65%", WakeWord.VIO))
        assertEquals(AssistantIntent.SetSleepTimerMinutes(20), DesktopIntentResolver.parseLocal("set sleep timer for 20 minutes", WakeWord.VIO))
        assertEquals(AssistantIntent.SetSleepTimerMinutes(15), DesktopIntentResolver.parseCommandOnly("set a 15 minute sleep timer", WakeWord.VIO))
        assertEquals(AssistantIntent.CancelSleepTimer, DesktopIntentResolver.parseCommandOnly("turn off sleep timer", WakeWord.VIO))
        assertEquals(AssistantIntent.SeekRelativeSeconds(-36_000), DesktopIntentResolver.parseCommandOnly("restart this song", WakeWord.VIO))
        assertEquals(AssistantIntent.AdjustVolumePercent(15), DesktopIntentResolver.parseCommandOnly("turn up the volume", WakeWord.VIO))
        assertEquals(AssistantIntent.AdjustVolumePercent(-15), DesktopIntentResolver.parseCommandOnly("decrease volume", WakeWord.VIO))
        assertEquals(AssistantIntent.PlayQuery("In the Stars", "song"), DesktopIntentResolver.parseCommandOnly("Hey Luna, play In the Stars", WakeWord.LUNA))
        assertEquals(AssistantIntent.Unknown, DesktopIntentResolver.parseCommandOnly("what is the weather today", WakeWord.VIO))
        assertEquals(AssistantIntent.WeatherQuery("Delhi"), DesktopIntentResolver.parseWeatherQuery("weather in Delhi", WakeWord.VIO))

        assertEquals("Kesariya", DesktopIntentResolver.conciseSongTitle("Kesariya (From \"Brahmastra\") [Full Video]"))
        assertEquals("Playing Yellow", DesktopIntentResolver.localizePlayAnnouncement(DesktopIntentResolver.conciseSongTitle("Yellow by Coldplay"), "en"))
        assertEquals(AssistantIntent.SpeakReply("Your name is Priyanshu."), DesktopIntentResolver.parseLocal("what is my name", WakeWord.VIO, "Priyanshu"))
        val defaults = DesktopAssistantUiState()
        assertEquals(VioVoicePreset.LUNA, defaults.voicePreset)
        assertEquals(AssistantTtsProvider.LUNA, defaults.ttsProvider)
        assertEquals(5, VioVoicePreset.entries.size)

        val tts = DesktopTtsEngine()
        assertEquals("hi", tts.detectScriptFamily("तुम ही हो"))
        assertEquals("hi-IN-SwaraNeural", tts.edgeNeuralVoiceForLang("hi"))
        assertEquals("en-US-AvaMultilingualNeural", tts.edgeNeuralVoiceForLang("en"))
    }

    @Test
    fun `desktop debug log redaction hides keys and Windows user paths`() {
        val raw = "key=gsk_secret987654 path=C:\\Users\\priya\\Desktop\\secret.txt token=Bearer abcdef123456"
        val clean = DesktopAssistantSettings.redact(raw)
        assertFalse(clean.contains("gsk_secret987654"))
        assertFalse(clean.contains("abcdef123456"))
        assertFalse(clean.contains("priya"))
    }

    @Test
    fun `desktop sherpa kws formatting fuzzy matcher door-bang gate and tray mic gate work accurately`() {
        val kwLine = DesktopSherpaKwsEngine.buildKeywordsFileContent(WakeWord.LUNA, strictMusicMode = false, calibratedRmsFloor = 100f)
        assertTrue(kwLine.contains("@HEY_LUNA"))
        assertTrue(kwLine.startsWith(WakeWord.LUNA.kwsTokens))
        assertFalse(kwLine.contains("HI_"))

        assertTrue(DesktopFuzzySongMatcher.similarity("Dekha Hi Nahi", "Dekha Hi Nahi - Osho Jain") >= 0.85f)
        assertTrue(DesktopFuzzySongMatcher.similarity("Pehli Dafa", "Pahli Dafa") >= 0.82f)

        val cmdGrm = DesktopVoskEngine.buildFastCommandGrammarJson()
        assertTrue(cmdGrm.contains("\"pause\""))
        assertTrue(cmdGrm.contains("\"increase volume\""))
        assertEquals("sleep timer 15 minutes", DesktopVoskEngine.normalizeSpokenNumbers("sleep timer fifteen minutes"))

        assertFalse(DesktopVoskEngine.isValidBargeInText(""))
        assertFalse(DesktopVoskEngine.isValidBargeInText("[unk]"))
        assertFalse(DesktopVoskEngine.isValidBargeInText("uh"))
        assertTrue(DesktopVoskEngine.isValidBargeInText("hey"))
        assertTrue(DesktopVoskEngine.isValidBargeInText("stop"))

        val doorBang = ShortArray(512) { i -> if (i < 4) 18500 else 220 }
        assertTrue(DesktopAcousticSpeechGate.isImpulsiveOrNonSpeech(DesktopAcousticSpeechGate.analyze(doorBang), prevRms = 100.0))

        val speech = ShortArray(512) { i ->
            (kotlin.math.sin(2.0 * Math.PI * 260.0 * i / 16000.0) * 5000.0 +
                kotlin.math.sin(2.0 * Math.PI * 620.0 * i / 16000.0) * 2800.0).toInt().toShort()
        }
        val spMetrics = DesktopAcousticSpeechGate.analyze(speech)
        assertFalse(DesktopAcousticSpeechGate.isImpulsiveOrNonSpeech(spMetrics, prevRms = spMetrics.rms * 0.9))

        // Background mic preference defaults to off so minimizing to tray closes mic automatically
        assertFalse(DesktopAssistantUiState().keepListeningMinimized)

        // BPE tokens verification (zero ARPAbet)
        WakeWord.entries.forEach { ww ->
            assertFalse("WakeWord ${ww.name} must use BPE tokens", ww.kwsTokens.contains("HH "))
            assertTrue("WakeWord ${ww.name} must start with SentencePiece marker", ww.kwsTokens.startsWith("▁"))
        }

        // Volume, sleep timer (including spoken words), replay & play next fixes
        assertEquals(AssistantIntent.SetVolumePercent(50), DesktopIntentResolver.parseCommandOnly("set the volume to fifty percent", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetSleepTimerMinutes(15), DesktopIntentResolver.parseCommandOnly("set sleep timer for fifteen minutes", WakeWord.LUNA))
        assertEquals(AssistantIntent.SeekRelativeSeconds(-36_000), DesktopIntentResolver.parseCommandOnly("play this song again", WakeWord.LUNA))
        assertEquals(AssistantIntent.NextTrack, DesktopIntentResolver.parseCommandOnly("play next", WakeWord.LUNA))

        assertFalse(isDesktopCalibrationPhraseMatch("hello hello hello", "Hey Luna, play my liked songs", WakeWord.LUNA))
        assertTrue(isDesktopCalibrationPhraseMatch("Hey Luna play my liked songs", "Hey Luna, play my liked songs", WakeWord.LUNA))

        val withArtist = DesktopIntentResolver.formatSongWithArtist("Sienna (Official Audio)", "The Marias")
        assertEquals("Sienna by The Marias", withArtist)
        assertEquals("Playing Sienna by The Marias", DesktopIntentResolver.localizePlayAnnouncement(withArtist, "en"))
        assertEquals("Playing songs from The Marias", DesktopIntentResolver.localizeArtistAnnouncement("The Marias", "en"))
        assertEquals(AssistantIntent.PlayQuery("The Marias", "playlist"), DesktopIntentResolver.parseCommandOnly("play a playlist by The Marias", WakeWord.LUNA))
        assertEquals(AssistantIntent.PlayQuery("workout The Weeknd", "playlist"), DesktopIntentResolver.parseCommandOnly("play workout playlist by The Weeknd", WakeWord.LUNA))
    }

    @Test
    fun `v2_0_8 desktop split title artist matching seek 10s kws variants and tts cache work`() {
        // Strict title + artist split ignores accents and "The", and rejects wrong artist like "Sienna Marias"
        val realSienna = com.music.bitchord.data.model.Song(
            videoId = "s1",
            title = "Sienna",
            artist = "The Marías",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val wrongArtistSienna = com.music.bitchord.data.model.Song(
            videoId = "s2",
            title = "Love Song",
            artist = "Sienna Marias",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val picked = DesktopFuzzySongMatcher.pickBest(listOf(wrongArtistSienna, realSienna), "Sienna by The Marias")
        assertEquals("s1", picked?.videoId)
        assertTrue(DesktopFuzzySongMatcher.scoreCandidate("Sienna by The Marias", wrongArtistSienna).score < DesktopFuzzySongMatcher.MIN_AUTO_PLAY_SCORE)

        // Omitted "by the" still splits cleanly against candidate artist
        val parsedOmitted = DesktopFuzzySongMatcher.parseTitleAndArtist("Sienna Marias", listOf("The Marías"))
        assertEquals("sienna", DesktopFuzzySongMatcher.normalize(parsedOmitted.titlePart))

        // Seek 10 seconds commands
        assertEquals(AssistantIntent.SeekRelativeSeconds(10), DesktopIntentResolver.parseCommandOnly("skip 10 seconds", WakeWord.LUNA))
        assertEquals(AssistantIntent.SeekRelativeSeconds(-10), DesktopIntentResolver.parseCommandOnly("rewind 10s", WakeWord.LUNA))

        // Simplified STT settings migration
        assertEquals(DesktopSttProvider.GROQ_WHISPER, DesktopSttProvider.fromName("OPENAI_WHISPER"))
        assertEquals(DesktopSttProvider.LOCAL_WHISPER_HOOK, DesktopSttProvider.fromName("OFFLINE_ONLY"))
        assertEquals(DesktopSttProvider.SMART_AUTO, DesktopSttProvider.fromName("unknown"))

        // Pre-cached TTS key normalization (with gender separation)
        val tts = DesktopTtsEngine()
        assertEquals(
            tts.cacheKeyFor("Resumed", VioVoicePreset.LUNA, "en", VoiceGender.FEMALE),
            tts.cacheKeyFor("  resumed  ", VioVoicePreset.LUNA, "en", VoiceGender.FEMALE),
        )
        assertFalse(
            tts.cacheKeyFor("Resumed", VioVoicePreset.LUNA, "en", VoiceGender.FEMALE) ==
                tts.cacheKeyFor("Resumed", VioVoicePreset.LUNA, "en", VoiceGender.MALE),
        )

        // Extended parity intents: queue, play next, radio, video toggle, unmute, Supertonic speaker IDs & misheard candidates
        assertEquals(AssistantIntent.UnmuteVolume, DesktopIntentResolver.parseCommandOnly("unmute", WakeWord.LUNA))
        assertEquals(AssistantIntent.StartRadio, DesktopIntentResolver.parseCommandOnly("start radio", WakeWord.LUNA))
        assertEquals(AssistantIntent.ToggleVideoMode(true), DesktopIntentResolver.parseCommandOnly("convert to video", WakeWord.LUNA))
        assertEquals(AssistantIntent.ToggleVideoMode(false), DesktopIntentResolver.parseCommandOnly("switch to audio", WakeWord.LUNA))
        assertEquals(AssistantIntent.AddToQueue("Yellow"), DesktopIntentResolver.parseCommandOnly("add Yellow to queue", WakeWord.LUNA))
        assertEquals(AssistantIntent.PlayNext("Sienna"), DesktopIntentResolver.parseCommandOnly("play Sienna next", WakeWord.LUNA))
        assertEquals(0, DesktopIntentResolver.parseSpokenChoiceIndex("the first one", WakeWord.LUNA))
        assertEquals(1, DesktopIntentResolver.parseSpokenChoiceIndex("second", WakeWord.LUNA))
        assertEquals(0, DesktopSherpaTtsEngine.resolveSupertonicSpeakerId(VoiceGender.FEMALE, VioVoicePreset.LUNA))
        assertEquals(5, DesktopSherpaTtsEngine.resolveSupertonicSpeakerId(VoiceGender.MALE, VioVoicePreset.LUNA))
        assertTrue(DesktopIntentResolver.parseLocal("ek joke sunao", WakeWord.LUNA) is AssistantIntent.SpeakReply)
        assertEquals(AssistantButtonStyle.EXPO_ORB, AssistantButtonStyle.fromName("MIC_WAVE"))
        assertEquals(DesktopWhisperModelTier.BASE_Q5, DesktopWhisperModelTier.fromName("base"))

        // All 8 wake words produce multi-variant BPE keywords validated against bundled tokens.txt
        val tokensText = javaClass.getResourceAsStream("/vio/kws/tokens.txt")?.bufferedReader()?.readText().orEmpty()
        assertTrue("Bundled /vio/kws/tokens.txt must exist", tokensText.isNotBlank())
        val tokenVocab = tokensText.lines().mapNotNull { it.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { t -> t.isNotEmpty() } }.toSet()
        WakeWord.entries.forEach { ww ->
            val lines = DesktopSherpaKwsEngine.buildKeywordsFileContent(ww, strictMusicMode = false, calibratedRmsFloor = 120f)
                .lines().filter { it.isNotBlank() }
            assertTrue("${ww.name} should have expanded BPE variants", lines.size >= 10)
            lines.forEach { line ->
                val bpeTokens = line.substringBefore(" :").trim().split(Regex("\\s+"))
                bpeTokens.forEach { tok ->
                    assertTrue("Missing KWS token '$tok' for ${ww.name}", tok in tokenVocab)
                }
            }
        }
    }

    @Test
    fun `whisper output cleaner joins multi-line text and strips logs and artifacts`() {
        val sample = """
            load_backend: loaded CPU backend
            whisper_init_from_file_with_params: loading model
            system_info: AVX2 = 1
            read_audio_data: reading audio data from 'C:\Temp\vio_cmd.wav'
            read_audio_data: trying to decode with miniaudio
            Play
            Dekha Ek Khwab [MUSIC]
            (music)
        """.trimIndent()
        assertEquals("Play Dekha Ek Khwab", LocalWhisperHookAdapter.cleanWhisperTranscriptOutput(sample))

        val prompt = LocalWhisperHookAdapter.buildCleanWhisperPrompt("Luna")
        assertTrue(prompt.contains("Hindi, Hinglish, and English"))
        assertTrue(prompt.contains("Hey Luna"))
        assertEquals("", WakeWordMatcher.stripWakeGreeting("he he luna", WakeWord.LUNA))
        assertEquals("play Yellow", WakeWordMatcher.stripWakeGreeting("he he luna play Yellow", WakeWord.LUNA))

        // Devanagari Hindi transcript matching against YouTube Music Romanized titles;
        // Arabic/Urdu script is strictly rejected per single-engine language policy.
        assertEquals("dekha ek khwab", DesktopFuzzySongMatcher.normalize("देखा एक ख्वाब"))
        assertEquals("tu aisa kaise hai", DesktopFuzzySongMatcher.normalize("तू ऐसा कैसे है"))
        assertEquals("", DesktopFuzzySongMatcher.normalize("دیکھا ہی نہیں"))
        val dekhaHiNahi = com.music.bitchord.data.model.Song(
            videoId = "dhn1",
            title = "Dekha Hi Nahi",
            artist = "Osho Jain",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertTrue(DesktopFuzzySongMatcher.scoreCandidate("देखा ही नहीं", dekhaHiNahi).score >= 0.75f)
        val dekhaSong = com.music.bitchord.data.model.Song(
            videoId = "d1",
            title = "Dekha Ek Khwab",
            artist = "Kishore Kumar, Lata Mangeshkar",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertTrue(DesktopFuzzySongMatcher.scoreCandidate("देखा एक ख्वाब", dekhaSong).score >= 0.85f)
        val tuAisaSong = com.music.bitchord.data.model.Song(
            videoId = "t1",
            title = "Tu Aisa Kaise Hai",
            artist = "Osho Jain",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertTrue(DesktopFuzzySongMatcher.scoreCandidate("तू ऐसा कैसे है", tuAisaSong).score >= 0.85f)
    }

    @Test
    fun `steps 3 to 5 and extra commands parse correctly`() {
        assertEquals(AssistantIntent.Resume, DesktopIntentResolver.parseCommandOnly("play", WakeWord.LUNA))
        assertEquals(AssistantIntent.StopAfterSongs(3), DesktopIntentResolver.parseCommandOnly("stop after 3 songs", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetSleepTimerAfterTrack, DesktopIntentResolver.parseCommandOnly("stop after this song", WakeWord.LUNA))
        assertEquals(AssistantIntent.PlayThisArtist, DesktopIntentResolver.parseCommandOnly("play this artist", WakeWord.LUNA))
        assertEquals(AssistantIntent.StartRadio, DesktopIntentResolver.parseCommandOnly("play more like this", WakeWord.LUNA))
        assertEquals(AssistantIntent.UndoLastAction, DesktopIntentResolver.parseCommandOnly("undo", WakeWord.LUNA))
        assertEquals(AssistantIntent.CorrectLastQuery("Yellow"), DesktopIntentResolver.parseCommandOnly("no, I meant Yellow", WakeWord.LUNA))
        assertEquals(AssistantIntent.SeekRelativeSeconds(30), DesktopIntentResolver.parseCommandOnly("skip 30 seconds", WakeWord.LUNA))
        assertEquals(AssistantIntent.SeekRelativeSeconds(-36_000), DesktopIntentResolver.parseCommandOnly("start this song again", WakeWord.LUNA))
        assertEquals("Ctrl+Alt+V", DesktopGlobalHotkey.parseCombo("CTRL+ALT+V")?.display)
        assertEquals("Ctrl+Shift+Space", DesktopGlobalHotkey.parseCombo("ctrl+shift+space")?.display)
        // Deprecated hold-Ctrl must always migrate safely to Ctrl+Alt+V (never fire on Ctrl+click/scroll).
        assertEquals("Ctrl+Alt+V", DesktopGlobalHotkey.parseCombo("LONG_CTRL")?.display)
        assertFalse("LONG_CTRL" in DesktopGlobalHotkey.presets)
    }

    @Test
    fun devanagari_transliteration_and_script_guard_work() {
        assertEquals("hamara ho gaya", DesktopDevanagariTransliterator.toRomanized("हमारा हो गया"))
        assertEquals("pahali dapha", DesktopDevanagariTransliterator.toRomanized("पहली दफा"))
        assertEquals("dekha ek khwab", DesktopDevanagariTransliterator.toRomanized("देखा एक ख्वाब"))
        assertTrue(DesktopDevanagariTransliterator.containsDevanagari("हमारा हो गया"))
        assertFalse(DesktopDevanagariTransliterator.containsDevanagari("Yellow"))

        // Forbidden unexpected scripts (Arabic, Sinhala) must be detected and stripped.
        assertTrue(DesktopDevanagariTransliterator.hasUnexpectedScript("پلے"))
        assertTrue(DesktopDevanagariTransliterator.hasUnexpectedScript("සිංහල"))
        assertEquals("play yellow", DesktopDevanagariTransliterator.stripUnexpectedScripts("play yellow پلے").lowercase())
        assertFalse(DesktopDevanagariTransliterator.hasUnexpectedScript(DesktopDevanagariTransliterator.stripUnexpectedScripts("play पلے")))
    }

    @Test
    fun multilingual_command_table_and_single_engine_routing_work() {
        // Single engine per utterance (never chained)
        assertEquals("parakeet_tdt_v3", DesktopVoiceCommandsTable.selectSinglePackId(setOf("en", "es", "fr", "pt"), "en"))
        assertEquals("indic_conformer_hi", DesktopVoiceCommandsTable.selectSinglePackId(setOf("hi", "en"), "hi"))
        // Download ONLY models the chosen languages need
        assertEquals(setOf("parakeet_tdt_v3"), DesktopVoiceCommandsTable.requiredPackIds(setOf("en", "es", "fr"), "en"))
        assertEquals(setOf("indic_conformer_hi"), DesktopVoiceCommandsTable.requiredPackIds(setOf("hi"), "hi"))
        assertEquals(setOf("parakeet_tdt_v3", "indic_conformer_hi"), DesktopVoiceCommandsTable.requiredPackIds(setOf("en", "hi"), "hi"))

        // Command normalization across English, Hindi/Hinglish, Spanish, Portuguese, French
        assertEquals("play kesariya", DesktopVoiceCommandsTable.normalizeCommand("kesariya chalao", setOf("hi", "en")))
        assertEquals("play yellow", DesktopVoiceCommandsTable.normalizeCommand("bajao yellow", setOf("hi", "en")))
        assertEquals("pause", DesktopVoiceCommandsTable.normalizeCommand("roko", setOf("hi")))
        assertEquals("next", DesktopVoiceCommandsTable.normalizeCommand("agla", setOf("hi")))
        assertEquals("previous", DesktopVoiceCommandsTable.normalizeCommand("pichla", setOf("hi")))
        assertEquals("volume up", DesktopVoiceCommandsTable.normalizeCommand("awaaz badhao", setOf("hi")))
        assertEquals("volume down", DesktopVoiceCommandsTable.normalizeCommand("awaaz kam karo", setOf("hi")))
        assertEquals("play cancion de amor", DesktopVoiceCommandsTable.normalizeCommand("reproduce Canción de Amor", setOf("es")))
        assertEquals("pause", DesktopVoiceCommandsTable.normalizeCommand("pausa", setOf("es")))
        assertEquals("next", DesktopVoiceCommandsTable.normalizeCommand("proxima", setOf("pt")))
        assertEquals("play deja vu", DesktopVoiceCommandsTable.normalizeCommand("joue Déjà Vu", setOf("fr")))

        // Mixed-language romanized fuzzy matching
        assertEquals(
            DesktopFuzzySongMatcher.normalize("हमारा हो गया"),
            DesktopFuzzySongMatcher.normalize("hamara ho gaya"),
        )
        assertEquals("cancion de amor", DesktopFuzzySongMatcher.normalize("Canción de Amor"))
        assertEquals("deja vu", DesktopFuzzySongMatcher.normalize("Déjà Vu"))

        // Queue, repeat, sleep timer, and volume 50 / 75 / full across all 7 languages
        for (spec in DesktopVoiceCommandsTable.languages) {
            val langSet = setOf(spec.code)
            assertEquals("Failed repeat for ${spec.code}", "repeat", DesktopVoiceCommandsTable.normalizeCommand(spec.repeatWords.first(), langSet))
            assertEquals("Failed queue for ${spec.code}", "add to queue", DesktopVoiceCommandsTable.normalizeCommand(spec.queueWords.first(), langSet))
            assertEquals("Failed full vol for ${spec.code}", "volume 100", DesktopVoiceCommandsTable.normalizeCommand(spec.volumeFullWords.first(), langSet))
            assertEquals("Failed sleep timer for ${spec.code}", "sleep timer 15 minutes", DesktopVoiceCommandsTable.normalizeCommand("${spec.sleepTimerWords.first()} 15", langSet))
        }
        assertEquals("volume 50", DesktopVoiceCommandsTable.normalizeCommand("volume 50", setOf("en")))
        assertEquals("volume 75", DesktopVoiceCommandsTable.normalizeCommand("awaaz 75%", setOf("hi")))
        assertEquals("volume 50", DesktopVoiceCommandsTable.normalizeCommand("volumen 50", setOf("es")))
        assertEquals("volume 100", DesktopVoiceCommandsTable.normalizeCommand("full volume", setOf("en")))
        assertEquals("volume 100", DesktopVoiceCommandsTable.normalizeCommand("awaaz full", setOf("hi")))
        assertEquals("volume 100", DesktopVoiceCommandsTable.normalizeCommand("volumen al maximo", setOf("es")))
    }

    @Test
    fun popularity_variants_and_strict_split_gate_pick_right_songs_even_in_wrong_order() {
        // Test 1: "पहली दफा" must pick Atif Aslam over obscure "Pahali Dapha" even when mocked in WRONG order!
        val obscureCover = com.music.bitchord.data.model.Song(
            videoId = "cov1",
            title = "Pahali Dapha",
            artist = "Ranjit Lal Yadav, Ajit Premi",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val atifAslam = com.music.bitchord.data.model.Song(
            videoId = "atif1",
            title = "Pehli Dafa",
            artist = "Atif Aslam",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertEquals(
            DesktopFuzzySongMatcher.canonicalTitleKey("Pahali Dapha"),
            DesktopFuzzySongMatcher.canonicalTitleKey("Pehli Dafa"),
        )
        assertEquals(
            DesktopFuzzySongMatcher.canonicalTitleKey("Pahli Dafa"),
            DesktopFuzzySongMatcher.canonicalTitleKey("Pehli Dafa"),
        )
        val rankedHindi = DesktopFuzzySongMatcher.rankWithPopularity(
            candidates = listOf(obscureCover, atifAslam), // WRONG order!
            query = "पहली दफा",
            popularityRank = mapOf("atif1" to 0, "cov1" to 5),
        )
        assertEquals("Atif Aslam", rankedHindi.first().song.artist)

        // Test 2: "please please please" must pick Sabrina Carpenter even when Beatles "Please Please Me" is FIRST!
        val beatles = com.music.bitchord.data.model.Song(
            videoId = "b1",
            title = "Please Please Me",
            artist = "The Beatles",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val sabrina = com.music.bitchord.data.model.Song(
            videoId = "s1",
            title = "Please Please Please",
            artist = "Sabrina Carpenter",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val rankedEn = DesktopFuzzySongMatcher.rankWithPopularity(
            candidates = listOf(beatles, sabrina), // WRONG order!
            query = "please please please",
            popularityRank = mapOf("s1" to 0, "b1" to 2),
        )
        assertEquals("Sabrina Carpenter", rankedEn.first().song.artist)

        // Test 3: "Lele was the Marias" must NOT auto-play "Little by Little - The Marías" (weak title!)
        val littleByLittle = com.music.bitchord.data.model.Song(
            videoId = "m1",
            title = "Little by Little",
            artist = "The Marías",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val mariaScore = DesktopFuzzySongMatcher.scoreCandidate("Lele was the Marias", littleByLittle)
        assertTrue(
            "Expected weak title gate (< 0.60) for 'Lele was the Marias' vs 'Little by Little', got ${mariaScore.score} (${mariaScore.reason})",
            mariaScore.score < DesktopFuzzySongMatcher.MIN_AUTO_PLAY_SCORE,
        )
    }

    @Test
    fun `misheard play prefixes and yt top picker filter unwanted versions`() {
        // 1. Misheard/clipped opening word "play" ("A", "Ple", "Plague", "Pl")
        assertEquals(
            AssistantIntent.PlayQuery("please please please by Sabrina Carpenter", "song"),
            DesktopIntentResolver.parseCommandOnly("A please please please by Sabrina Carpenter.", WakeWord.LUNA),
        )
        assertEquals(
            AssistantIntent.PlayQuery("alphaz", "song"),
            DesktopIntentResolver.parseCommandOnly("Play alphaz.", WakeWord.LUNA),
        )
        assertEquals(
            AssistantIntent.PlayQuery("nothing's new", "song"),
            DesktopIntentResolver.parseCommandOnly("Play nothing's new.", WakeWord.LUNA),
        )
        assertEquals(
            AssistantIntent.PlayQuery("noor age aha", "song"),
            DesktopIntentResolver.parseCommandOnly("Play noor age aha.", WakeWord.LUNA),
        )
        assertEquals(
            AssistantIntent.PlayQuery("geherahua", "song"),
            DesktopIntentResolver.parseCommandOnly("Ple geherahua.", WakeWord.LUNA),
        )
        assertEquals(
            AssistantIntent.PlayQuery("era rua", "song"),
            DesktopIntentResolver.parseCommandOnly("Plague era rua.", WakeWord.LUNA),
        )

        // 2. YT Top Picker skips sped up / piano / cover / remix versions unless requested
        val spedUpPiano = com.music.bitchord.data.model.Song(
            videoId = "pianaura",
            title = "Nothing's New (Sped Up Piano Version)",
            artist = "Pianaura",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val official = com.music.bitchord.data.model.Song(
            videoId = "rio",
            title = "Nothing's New",
            artist = "Rio Romeo",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val pickClean = DesktopYtTopPicker.pickTopResult(listOf(spedUpPiano, official), "nothing's new")
        assertEquals("rio", pickClean?.song?.videoId)
        assertTrue(pickClean?.reason?.contains("yt_first_clean_title_match") == true)

        // If user explicitly asks for "sped up piano", allow it.
        val pickExplicit = DesktopYtTopPicker.pickTopResult(listOf(spedUpPiano, official), "nothing's new sped up piano")
        assertEquals("pianaura", pickExplicit?.song?.videoId)

        // 3. Exact-only liked-library match: wrong artist must NOT hijack.
        val wrongArtistLiked = com.music.bitchord.data.model.Song(
            videoId = "other1",
            title = "Please Please Please",
            artist = "Some Cover Band",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertNull(DesktopYtTopPicker.findExactLibraryMatch("please please please by Sabrina Carpenter", listOf(wrongArtistLiked)))
        val exactLiked = com.music.bitchord.data.model.Song(
            videoId = "sab1",
            title = "Please Please Please",
            artist = "Sabrina Carpenter",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertEquals("sab1", DesktopYtTopPicker.findExactLibraryMatch("please please please by Sabrina Carpenter", listOf(exactLiked))?.videoId)

        // 4. Strict TITLE-only gate: never play wrong titles or artist-name matches!
        val dieForYou = com.music.bitchord.data.model.Song(
            videoId = "dfy",
            title = "Die For You",
            artist = "The Weeknd",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertNull(DesktopYtTopPicker.pickTopResult(listOf(dieForYou), "reminder"))

        val waqtStarBoyArtist = com.music.bitchord.data.model.Song(
            videoId = "waqt",
            title = "Waqt",
            artist = "Star Boy SB",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertNull(DesktopYtTopPicker.pickTopResult(listOf(waqtStarBoyArtist), "Star Boy"))

        val starboySong = com.music.bitchord.data.model.Song(
            videoId = "sb1",
            title = "Starboy",
            artist = "The Weeknd",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertEquals("sb1", DesktopYtTopPicker.pickTopResult(listOf(waqtStarBoyArtist, starboySong), "Star Boy")?.song?.videoId)

        val nothing8d = com.music.bitchord.data.model.Song(
            videoId = "n8d",
            title = "Nothing’s New (8D Audio)",
            artist = "surround.",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val aintNothin = com.music.bitchord.data.model.Song(
            videoId = "ann",
            title = "Aint Nothin New (feat. Ne-Yo & Nipsey Hussle)",
            artist = "Jadakiss",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        val nothingOfficial = com.music.bitchord.data.model.Song(
            videoId = "rio2",
            title = "Nothing's New",
            artist = "Rio Romeo",
            thumbnailUrl = null,
            fromAutoplay = false,
        )
        assertEquals(
            "rio2",
            DesktopYtTopPicker.pickTopResult(listOf(nothing8d, aintNothin, nothingOfficial), "nothing new")?.song?.videoId,
        )
    }

    @Test
    fun `real yt music search results for user log queries`() {
        val queries = listOf(
            "please please please by Sabrina Carpenter",
            "alphaz",
            "nothing's new",
            "noor age aha",
            "Star Boy",
            "reminder",
            "nothing new",
        )
        kotlinx.coroutines.runBlocking {
            for (q in queries) {
                val res = com.music.bitchord.data.YtMusicRepository.searchPage(
                    q,
                    com.music.bitchord.data.model.SearchFilter.SONGS,
                    anonymous = true,
                )
                val rows = res.getOrNull()?.rows.orEmpty()
                val songs = rows.mapNotNull { row ->
                    (row as? com.music.bitchord.data.model.SearchResult.TopTrack)?.song
                        ?: (row as? com.music.bitchord.data.model.SearchResult.Track)?.song
                }.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
                println("REAL_YT_QUERY='$q' err=${res.exceptionOrNull()?.message} count=${songs.size}")
                songs.take(5).forEachIndexed { idx, s ->
                    println("  [${idx + 1}] ${s.title} — ${s.artist} (id=${s.videoId})")
                }
                val picked = DesktopYtTopPicker.pickTopResult(songs, q)
                println("  PICKED: ${picked?.song?.title} — ${picked?.song?.artist} | WHY: ${picked?.reason}")
            }
        }
    }

    @Test
    fun `parallel engine selector picks winner by evidence and handles disagreement`() {
        // 1. Disagreement between two engines: NEVER pick by speed — flag disagreed and keep BOTH alternatives.
        val hiRes = DesktopAsrDecodeResult(text = "प्ले हमारा हो गया", latencyMs = 50, engine = "indicconformer-hi-int8")
        val enGarbled = DesktopAsrDecodeResult(text = "Ple geherahua.", latencyMs = 85, engine = "parakeet-tdt-v3-int8")
        val pickHi = DesktopParallelAsrSelector.pickByEvidence(listOf(enGarbled, hiRes), WakeWord.LUNA)
        assertTrue(pickHi.disagreed)
        assertEquals(2, pickHi.allAlternatives.size)
        assertTrue(pickHi.allAlternatives.any { it.contains("हमारा हो गया") })
        assertTrue(pickHi.allAlternatives.any { it.contains("geherahua") })

        // 2. Recognized control command word beats bare transcript
        val pauseCmd = DesktopAsrDecodeResult(text = "roko", latencyMs = 42, engine = "indicconformer-hi-int8")
        val enNoise = DesktopAsrDecodeResult(text = "Rock on.", latencyMs = 70, engine = "parakeet-tdt-v3-int8")
        val pickPause = DesktopParallelAsrSelector.pickByEvidence(listOf(enNoise, pauseCmd), WakeWord.LUNA)
        assertEquals("roko", pickPause.winner.text)

        // 3. English play command beats garbled Hindi transcript
        val enPlay = DesktopAsrDecodeResult(text = "Play nothing's new.", latencyMs = 80, engine = "parakeet-tdt-v3-int8")
        val hiGarbled = DesktopAsrDecodeResult(text = "नथिंग", latencyMs = 48, engine = "indicconformer-hi-int8")
        val pickEn = DesktopParallelAsrSelector.pickByEvidence(listOf(enPlay, hiGarbled), WakeWord.LUNA)
        assertEquals("parakeet-tdt-v3-int8", pickEn.winner.engine)

        // 4. Both engines returning different songs flagged as disagreement
        val enOther = DesktopAsrDecodeResult(text = "Play Starboy", latencyMs = 78, engine = "parakeet-tdt-v3-int8")
        val hiOther = DesktopAsrDecodeResult(text = "प्ले केसरीया", latencyMs = 52, engine = "indicconformer-hi-int8")
        val disagree = DesktopParallelAsrSelector.pickByEvidence(listOf(enOther, hiOther), WakeWord.LUNA)
        assertTrue(disagree.disagreed)
        assertEquals(2, disagree.allAlternatives.size)

        // 5. Legacy primaryLanguage config is not needed for requiredPackIds
        assertEquals(setOf("parakeet_tdt_v3", "indic_conformer_hi"), DesktopVoiceCommandsTable.requiredPackIds(setOf("en", "hi")))
        assertEquals(setOf("parakeet_tdt_v3"), DesktopVoiceCommandsTable.requiredPackIds(setOf("en")))
    }

    @Test
    fun `parallel yt music scoring picks right song for all 5 exact log pairs`() {
        val pairs = listOf(
            Triple("Play apocalypse", "प्ले आप्पॉ कलिप", "Apocalypse"),
            Triple("Play espresso.", "प्ले एसप्रेसो", "Espresso"),
            Triple("Play Died Mountain Dew.", "प्ले राइट माउंटेन दू", "Diet Mountain Dew"),
            Triple("pelejos de ti.", "पले ले होस् देती", "Lejos de ti"),
            Triple("Play Pahli the Fa.", "प्ले पहली दफा", "Pehli Dafa"),
        )
        kotlinx.coroutines.runBlocking {
            for ((enRaw, hiRaw, expectedTitle) in pairs) {
                val enRes = DesktopAsrDecodeResult(text = enRaw, latencyMs = 120, engine = "parakeet-tdt-v3-int8")
                val hiRes = DesktopAsrDecodeResult(text = hiRaw, latencyMs = 65, engine = "indicconformer-hi-int8")
                val sel = DesktopParallelAsrSelector.pickByEvidence(listOf(enRes, hiRes), WakeWord.LUNA)
                // Clean Latin query MUST be present in alternatives regardless of latency!
                val rawAlts = sel.allAlternatives.map { alt ->
                    val parsed = DesktopIntentResolver.parseLocal(alt, WakeWord.LUNA)
                    if (parsed is AssistantIntent.PlayQuery) parsed.query else alt
                }
                val expanded = DesktopYtTopPicker.expandCandidateQueries(rawAlts).take(6)
                val searches = expanded.map { q ->
                    val rows = com.music.bitchord.data.YtMusicRepository.searchPage(
                        q,
                        com.music.bitchord.data.model.SearchFilter.SONGS,
                        anonymous = true,
                    ).getOrNull()?.rows.orEmpty()
                    val songs = rows.mapNotNull { row ->
                        (row as? com.music.bitchord.data.model.SearchResult.TopTrack)?.song
                            ?: (row as? com.music.bitchord.data.model.SearchResult.Track)?.song
                    }.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
                    q to songs
                }
                val best = DesktopYtTopPicker.pickBestAcrossParallelSearches(searches)
                println("PAIR ('$enRaw', '$hiRaw') -> expanded=$expanded -> PICKED='${best?.song?.title} — ${best?.song?.artist}' via='${best?.query}' (${best?.reason})")
                assertTrue(
                    "Expected '$expectedTitle' for ('$enRaw', '$hiRaw'), got '${best?.song?.title} — ${best?.song?.artist}'",
                    best != null && DesktopYtTopPicker.titleMatchKey(best.song.title).contains(DesktopYtTopPicker.titleMatchKey(expectedTitle)),
                )
            }
        }
    }

    @Test
    fun `commands, mishearings, non-play guard, follow-up replies, and full-query-first pass`() {
        // 1. Open/close queue, mini player, lyrics + mishearings
        assertEquals(AssistantIntent.SetQueueOpen(true), DesktopIntentResolver.parseCommandOnly("Open Q.", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetQueueOpen(true), DesktopIntentResolver.parseCommandOnly("open cue", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetQueueOpen(true), DesktopIntentResolver.parseCommandOnly("ओपन क्यों", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetQueueOpen(false), DesktopIntentResolver.parseCommandOnly("close queue", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(true), DesktopIntentResolver.parseCommandOnly("Open mini player.", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(true), DesktopIntentResolver.parseCommandOnly("ओपन मिनी प्लेयर", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(false), DesktopIntentResolver.parseCommandOnly("close mini player", WakeWord.LUNA))
        assertEquals(AssistantIntent.CloseLyrics, DesktopIntentResolver.parseCommandOnly("close lyrics", WakeWord.LUNA))

        // 2. Sleep timer + mishearings
        assertEquals(AssistantIntent.SetSleepTimerMinutes(15), DesktopIntentResolver.parseCommandOnly("Sleep time of fifteen minutes.", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetSleepTimerMinutes(15), DesktopIntentResolver.parseCommandOnly("Leap time of fifteen minutes.", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetSleepTimerMinutes(10), DesktopIntentResolver.parseCommandOnly("Status limo for ten minutes.", WakeWord.LUNA))

        // 3. Non-play control guard NEVER lets control phrases become song searches
        assertTrue(DesktopIntentResolver.isNonPlayControlText("open something unknown", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("close sidebar", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("sleep timer", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("timer for 5 minutes", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("volume boost", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("queue list", WakeWord.LUNA))
        assertFalse(DesktopIntentResolver.isNonPlayControlText("Die With A Smile", WakeWord.LUNA))

        // 4. Follow-up choice parsing (yes, first/second/third, pehla/doosra/teesra, correction)
        assertEquals(0, DesktopIntentResolver.parseSpokenChoiceIndex("yes", WakeWord.LUNA, 3))
        assertEquals(0, DesktopIntentResolver.parseSpokenChoiceIndex("first", WakeWord.LUNA, 3))
        assertEquals(0, DesktopIntentResolver.parseSpokenChoiceIndex("pehla", WakeWord.LUNA, 3))
        assertEquals(1, DesktopIntentResolver.parseSpokenChoiceIndex("play the second one", WakeWord.LUNA, 3))
        assertEquals(1, DesktopIntentResolver.parseSpokenChoiceIndex("doosra", WakeWord.LUNA, 3))
        assertEquals(2, DesktopIntentResolver.parseSpokenChoiceIndex("third", WakeWord.LUNA, 3))
        assertEquals(2, DesktopIntentResolver.parseSpokenChoiceIndex("teesra", WakeWord.LUNA, 3))
        assertEquals(AssistantIntent.CorrectLastQuery("Espresso"), DesktopIntentResolver.parseCommandOnly("No, I mean Espresso", WakeWord.LUNA))
        assertEquals(AssistantIntent.CorrectLastQuery("Espresso"), DesktopIntentResolver.parseCommandOnly("nahi, Espresso", WakeWord.LUNA))

        // 5. Full query FIRST: "Dai with a smile" must NOT drop "Dai" and must pick "Die With A Smile"
        val fullQs = DesktopYtTopPicker.expandFullQueries(listOf("Dai with a smile"))
        assertEquals(listOf("Dai with a smile"), fullQs)
    }

    @Test
    fun `playpal, hassine by talvinder, follow-ups, window commands, and blocked hotkeys work`() {
        // 1. "Playpal" / "Playpal by Talwinder" de-joins as PlayQuery("pal ...") — never searches "Paypal"
        assertEquals(AssistantIntent.PlayQuery("pal", "song"), DesktopIntentResolver.parseCommandOnly("Playpal.", WakeWord.LUNA))
        assertEquals(
            AssistantIntent.PlayQuery("pal by Talwinder", "song"),
            DesktopIntentResolver.parseCommandOnly("Playpal by Talwinder.", WakeWord.LUNA),
        )

        // 2. Spelling-tolerant artist+title: "Hassine by Talvinder" matches "Haseen - Talwiinder",
        //    skipping remix/acoustic/DnB/90s mix.
        val haseenOrig = com.music.bitchord.data.model.Song("h1", "Haseen", "Talwiinder, NDS, Rippy Grewal", null, fromAutoplay = false)
        val haseenRemix = com.music.bitchord.data.model.Song("h2", "Haseen (Remix)", "Talwiinder, NDS, Rippy Grewal", null, fromAutoplay = false)
        val haseenDnb = com.music.bitchord.data.model.Song("h3", "Haseen Dnb", "Talwiinder, NDS, Rippy Grewal", null, fromAutoplay = false)
        val haseen90s = com.music.bitchord.data.model.Song("h4", "HASEEN TALWINDER (90s MIX)", "BHATI AI", null, fromAutoplay = false)
        val pickedHaseen = DesktopYtTopPicker.pickTopResult(listOf(haseenRemix, haseenDnb, haseen90s, haseenOrig), "Hassine by Talvinder")
        assertEquals("h1", pickedHaseen?.song?.videoId)

        // 3. Follow-up affirmative replies include yes/yeah/yep/haan/okay
        listOf("yes", "yeah", "yep", "haan", "okay").forEach { reply ->
            assertEquals("Expected choice 0 for '$reply'", 0, DesktopIntentResolver.parseSpokenChoiceIndex(reply, WakeWord.LUNA, 3))
        }
        assertEquals(1, DesktopIntentResolver.parseSpokenChoiceIndex("second one", WakeWord.LUNA, 3))
        assertEquals(AssistantIntent.CorrectLastQuery("Espresso"), DesktopIntentResolver.parseCommandOnly("no, I mean Espresso", WakeWord.LUNA))

        // 4. Window commands (English + Hindi) + non-play guard
        assertEquals(AssistantIntent.SetMiniPlayerOpen(true), DesktopIntentResolver.parseCommandOnly("switch to mini player", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(true), DesktopIntentResolver.parseCommandOnly("open mini player", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(true), DesktopIntentResolver.parseCommandOnly("mini player kholo", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(false), DesktopIntentResolver.parseCommandOnly("close mini player", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetMiniPlayerOpen(false), DesktopIntentResolver.parseCommandOnly("back to main window", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(true), DesktopIntentResolver.parseCommandOnly("switch to full screen", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(true), DesktopIntentResolver.parseCommandOnly("full screen", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(true), DesktopIntentResolver.parseCommandOnly("full screen karo", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(false), DesktopIntentResolver.parseCommandOnly("exit full screen", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(false), DesktopIntentResolver.parseCommandOnly("close full screen", WakeWord.LUNA))
        assertEquals(AssistantIntent.SetFullScreen(false), DesktopIntentResolver.parseCommandOnly("full screen band karo", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("switch to something", WakeWord.LUNA))
        assertTrue(DesktopIntentResolver.isNonPlayControlText("Switch to full screen.", WakeWord.LUNA))

        // 5. Blocked common shortcuts + HOLD+ single key support
        listOf("CTRL+A", "CTRL+C", "CTRL+V", "CTRL+X", "CTRL+Z", "CTRL+S").forEach { combo ->
            assertTrue("Expected blocked: $combo", DesktopGlobalHotkey.isBlockedShortcut(combo))
            assertNull("Expected null parse for blocked: $combo", DesktopGlobalHotkey.parseCombo(combo))
        }
        assertEquals("Hold+F8", DesktopGlobalHotkey.parseCombo("HOLD+F8")?.display)
        assertEquals("Ctrl+Space", DesktopGlobalHotkey.formatComboFromParts(ctrl = true, alt = false, shift = false, keyName = "Space").let { DesktopGlobalHotkey.parseCombo(it)?.display })
    }
}
