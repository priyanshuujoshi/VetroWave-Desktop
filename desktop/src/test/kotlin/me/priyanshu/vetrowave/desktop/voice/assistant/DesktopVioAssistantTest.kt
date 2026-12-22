package me.priyanshu.vetrowave.desktop.voice.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopVioAssistantTest {

    @Test
    fun `2-voice pairing maps female and male wake words accurately`() {
        listOf(WakeWord.VIO, WakeWord.VIRA, WakeWord.LUNA, WakeWord.NOVA).forEach {
            assertEquals(VoiceGender.FEMALE, it.gender)
        }
        listOf(WakeWord.LUCA, WakeWord.RIO, WakeWord.KAI, WakeWord.NICO).forEach {
            assertEquals(VoiceGender.MALE, it.gender)
        }
    }

    @Test
    fun `wake matcher accepts natural greetings while strict music mode blocks lyrics`() {
        assertTrue(WakeWordMatcher.matchesWakePhrase("Hey Vio play Tu Aisa Kaise Hai", WakeWord.VIO))
        assertTrue(WakeWordMatcher.matchesWakePhrase("Hello Veera skip song", WakeWord.VIRA))
        assertFalse(WakeWordMatcher.matchesWakePhrase("play blinding lights", WakeWord.VIO))
        assertEquals("play Tu Aisa Kaise Hai", WakeWordMatcher.stripWakeGreeting("Hey Vio, play Tu Aisa Kaise Hai", WakeWord.VIO))

        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("hey view from the window", WakeWord.VIO, strictMusicMode = true))
        assertFalse(WakeWordMatcher.matchesStrictStage1Wake("te veo otra vez", WakeWord.VIO, strictMusicMode = true))
        assertTrue(WakeWordMatcher.matchesStrictStage1Wake("tum ho hey vio", WakeWord.VIO, strictMusicMode = true))
        assertTrue(WakeWordMatcher.matchesStrictStage1Wake("Vio pause", WakeWord.VIO, strictMusicMode = true))
    }

    @Test
    fun `local desktop intent parser and concise song title work accurately`() {
        val play = DesktopIntentResolver.parseLocal("Hey Vio play Tu Aisa Kaise Hai", WakeWord.VIO)
        assertTrue(play is AssistantIntent.PlayQuery)
        assertEquals("Tu Aisa Kaise Hai", (play as AssistantIntent.PlayQuery).query)
        assertEquals(AssistantIntent.PlayQuery("Kesariya", "song"), DesktopIntentResolver.parseLocal("paly Kesariya", WakeWord.VIO))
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
        assertEquals(AssistantIntent.SetVolumePercent(85), DesktopIntentResolver.parseCommandOnly("turn up the volume", WakeWord.VIO))
        assertEquals(AssistantIntent.Unknown, DesktopIntentResolver.parseCommandOnly("what is the weather today", WakeWord.VIO))
        assertEquals(AssistantIntent.WeatherQuery("Delhi"), DesktopIntentResolver.parseWeatherQuery("weather in Delhi", WakeWord.VIO))

        assertEquals("Kesariya", DesktopIntentResolver.conciseSongTitle("Kesariya (From \"Brahmastra\") [Full Video]"))
        assertEquals("Playing Yellow", DesktopIntentResolver.localizePlayAnnouncement(DesktopIntentResolver.conciseSongTitle("Yellow by Coldplay"), "en"))
        assertEquals(AssistantIntent.SpeakReply("Your name is Priyanshu."), DesktopIntentResolver.parseLocal("what is my name", WakeWord.VIO, "Priyanshu"))
        assertTrue(DesktopAssistantUiState().ttsProvider == AssistantTtsProvider.FREE_NEURAL)
    }

    @Test
    fun `desktop debug log redaction hides keys and Windows user paths`() {
        val raw = "key=gsk_secret987654 path=C:\\Users\\priya\\Desktop\\secret.txt token=Bearer abcdef123456"
        val clean = DesktopAssistantSettings.redact(raw)
        assertFalse(clean.contains("gsk_secret987654"))
        assertFalse(clean.contains("abcdef123456"))
        assertFalse(clean.contains("priya"))
    }
}
