package me.priyanshu.vetrowave.desktop.voice.assistant

import java.text.Normalizer
import java.util.Locale

enum class VoiceEngineKind(val label: String) {
    PARAKEET_TDT_V3("Parakeet TDT v3 int8"),
    INDIC_CONFORMER("AI4Bharat IndicConformer int8"),
    WHISPER_ONLY("Whisper ONNX (fallback only)"),
}

/**
 * Capability descriptor for every app language with desktop voice control support.
 * Drives:
 *  - Settings "Languages I speak" (multi-select) + Primary language picker
 *  - On-demand model downloads (only download models needed by selected languages)
 *  - Strict single-engine routing per utterance (NEVER chains multiple STT engines)
 */
data class VoiceLanguageSpec(
    val code: String,
    val label: String,
    val engine: VoiceEngineKind,
    val scriptFamily: String, // "latin", "devanagari", "cyrillic", "other"
    val modelPackId: String,
    val playWords: List<String>,
    val pauseWords: List<String>,
    val resumeWords: List<String>,
    val nextWords: List<String>,
    val previousWords: List<String>,
    val volumeUpWords: List<String>,
    val volumeDownWords: List<String>,
    val volumeFullWords: List<String> = emptyList(),
    val queueWords: List<String> = emptyList(),
    val repeatWords: List<String> = emptyList(),
    val sleepTimerWords: List<String> = emptyList(),
)

/**
 * Single editable multilingual command-word & language-routing table.
 * Tested directly in `DesktopVioAssistantTest`.
 */
object DesktopVoiceCommandsTable {

    val languages: List<VoiceLanguageSpec> = listOf(
        VoiceLanguageSpec(
            code = "en",
            label = "English",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("play", "put on", "listen to", "start"),
            pauseWords = listOf("pause", "stop", "hold on", "stop music"),
            resumeWords = listOf("resume", "continue", "unpause", "keep playing"),
            nextWords = listOf("next", "skip", "next song", "skip track"),
            previousWords = listOf("previous", "back", "last song", "go back"),
            volumeUpWords = listOf("volume up", "louder", "turn it up", "raise volume"),
            volumeDownWords = listOf("volume down", "quieter", "turn it down", "lower volume"),
            volumeFullWords = listOf("full volume", "volume full", "max volume", "volume max"),
            queueWords = listOf("add to queue", "queue this", "play next"),
            repeatWords = listOf("repeat", "repeat song", "loop", "loop song"),
            sleepTimerWords = listOf("sleep timer", "stop after"),
        ),
        VoiceLanguageSpec(
            code = "hi",
            label = "Hindi / Hinglish",
            engine = VoiceEngineKind.INDIC_CONFORMER,
            scriptFamily = "devanagari",
            modelPackId = "indic_conformer_hi",
            playWords = listOf("chalao", "bajao", "sunao", "lagao", "play"),
            pauseWords = listOf("roko", "ruko", "band karo", "gaana roko", "pause"),
            resumeWords = listOf("chalu karo", "dobara chalao", "phir se chalao", "resume"),
            nextWords = listOf("agla", "agla gaana", "aage", "next"),
            previousWords = listOf("pichla", "pichhla", "pichla gaana", "piche", "previous"),
            volumeUpWords = listOf("awaaz badhao", "awaz badhao", "volume badhao", "tez karo"),
            volumeDownWords = listOf("awaaz kam karo", "awaz kam karo", "volume kam karo", "dhime karo"),
            volumeFullWords = listOf("awaaz full", "awaz full", "volume full", "poori awaaz", "puri awaaz"),
            queueWords = listOf("queue mein jodo", "queue me jodo", "queue mein daalo", "baad mein chalao"),
            repeatWords = listOf("repeat karo", "dobara", "loop karo", "bar bar chalao"),
            sleepTimerWords = listOf("sleep timer", "timer lagao", "band karne ka timer"),
        ),
        VoiceLanguageSpec(
            code = "es",
            label = "Spanish",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("reproduce", "pon", "toca", "reproducir"),
            pauseWords = listOf("pausa", "deten", "detener", "para"),
            resumeWords = listOf("reanuda", "continua", "sigue"),
            nextWords = listOf("siguiente", "salta", "proxima"),
            previousWords = listOf("anterior", "atras", "regresa"),
            volumeUpWords = listOf("sube el volumen", "mas fuerte", "volumen arriba"),
            volumeDownWords = listOf("baja el volumen", "mas bajo", "volumen abajo"),
            volumeFullWords = listOf("volumen al maximo", "volumen maximo", "todo el volumen", "volumen full"),
            queueWords = listOf("anadir a la cola", "agregar a la cola", "en cola"),
            repeatWords = listOf("repetir", "repite", "bucle"),
            sleepTimerWords = listOf("temporizador", "apagar en"),
        ),
        VoiceLanguageSpec(
            code = "pt",
            label = "Portuguese",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("toca", "toque", "reproduza", "coloca"),
            pauseWords = listOf("pausa", "pausar", "para", "parar"),
            resumeWords = listOf("retoma", "continua", "continuar"),
            nextWords = listOf("proxima", "proximo", "pula", "pular"),
            previousWords = listOf("anterior", "volta", "voltar"),
            volumeUpWords = listOf("aumenta o volume", "mais alto", "volume acima"),
            volumeDownWords = listOf("diminui o volume", "mais baixo", "abaixa o volume"),
            volumeFullWords = listOf("volume maximo", "volume no maximo", "volume full"),
            queueWords = listOf("adicionar a fila", "colocar na fila", "fila"),
            repeatWords = listOf("repetir", "repete", "loop"),
            sleepTimerWords = listOf("temporizador", "desligar em"),
        ),
        VoiceLanguageSpec(
            code = "fr",
            label = "French",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("joue", "mets", "lance", "ecoute"),
            pauseWords = listOf("pause", "arrete", "stop"),
            resumeWords = listOf("reprends", "continue", "relance"),
            nextWords = listOf("suivante", "suivant", "passe"),
            previousWords = listOf("precedente", "precedent", "retour"),
            volumeUpWords = listOf("monte le son", "plus fort", "augmente le volume"),
            volumeDownWords = listOf("baisse le son", "moins fort", "diminue le volume"),
            volumeFullWords = listOf("volume au maximum", "son au maximum", "volume max"),
            queueWords = listOf("ajouter a la file", "mets en file", "file d'attente"),
            repeatWords = listOf("repeter", "repete", "en boucle"),
            sleepTimerWords = listOf("minuterie", "arreter dans"),
        ),
        VoiceLanguageSpec(
            code = "de",
            label = "German",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("spiele", "spiel", "starte"),
            pauseWords = listOf("pause", "pausiere", "stopp"),
            resumeWords = listOf("weiter", "fortsetzen"),
            nextWords = listOf("nachster", "nachstes", "weiter"),
            previousWords = listOf("vorheriger", "zuruck"),
            volumeUpWords = listOf("lauter", "lautstarke hoch"),
            volumeDownWords = listOf("leiser", "lautstarke runter"),
            volumeFullWords = listOf("volle lautstarke", "lautstarke maximal", "maximum"),
            queueWords = listOf("zur warteschlange", "in die warteschlange", "warteschlange"),
            repeatWords = listOf("wiederholen", "schleife", "repeat"),
            sleepTimerWords = listOf("sleep timer", "schlaf timer", "timer"),
        ),
        VoiceLanguageSpec(
            code = "it",
            label = "Italian",
            engine = VoiceEngineKind.PARAKEET_TDT_V3,
            scriptFamily = "latin",
            modelPackId = "parakeet_tdt_v3",
            playWords = listOf("riproduci", "metti", "suona"),
            pauseWords = listOf("pausa", "ferma"),
            resumeWords = listOf("riprendi", "continua"),
            nextWords = listOf("prossima", "salta", "avanti"),
            previousWords = listOf("precedente", "indietro"),
            volumeUpWords = listOf("alza il volume", "piu forte"),
            volumeDownWords = listOf("abbassa il volume", "piu piano"),
            volumeFullWords = listOf("volume al massimo", "volume massimo", "volume max"),
            queueWords = listOf("aggiungi alla coda", "in coda", "metti in coda"),
            repeatWords = listOf("ripeti", "ripetizione", "loop"),
            sleepTimerWords = listOf("timer", "spegnimento"),
        ),
    )

    private val byCode = languages.associateBy { it.code }

    fun specFor(code: String): VoiceLanguageSpec? = byCode[code.lowercase(Locale.ROOT)]

    /**
     * Picks the single engine pack to use for an utterance given user's selected languages
     * and primary language. NEVER returns multiple engines to chain.
     */
    fun selectSinglePackId(selectedCodes: Set<String>, primaryCode: String): String {
        val primary = specFor(primaryCode) ?: specFor("en")!!
        val validSelected = selectedCodes.mapNotNull(::specFor).ifEmpty { listOf(primary) }
        // If primary is valid and selected (or selected has only one), use primary directly.
        if (validSelected.size == 1) return validSelected.first().modelPackId
        return if (validSelected.any { it.code == primary.code }) primary.modelPackId
        else validSelected.first().modelPackId
    }

    /** Returns only the model pack IDs needed for the user's chosen languages. */
    fun requiredPackIds(selectedCodes: Set<String>): Set<String> {
        val codes = selectedCodes.mapNotNull(::specFor)
        return codes.map { it.modelPackId }.toSet().ifEmpty { setOf("parakeet_tdt_v3") }
    }

    /** Legacy overload kept for callers/tests; ignores primaryCode. */
    fun requiredPackIds(selectedCodes: Set<String>, primaryCode: String): Set<String> =
        requiredPackIds(selectedCodes + primaryCode)

    /**
     * Romanizes ANY Devanagari or accented Latin string (Hindi, Spanish, French, Portuguese, German, Italian)
     * into one canonical ASCII lowercase form so mixed-language song titles match reliably.
     * Example: "हमारा हो गया" -> "hamara ho gaya", "Canción de Amor" -> "cancion de amor",
     * "Déjà Vu" -> "deja vu", "Lejos de Ti" -> "lejos de ti".
     */
    fun romanizeForMatching(raw: String): String {
        val devRoman = DesktopDevanagariTransliterator.toRomanized(raw)
        val decomposed = Normalizer.normalize(devRoman, Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Normalizes a command transcript using ONLY the user's selected languages (never unselected ones).
     * Maps play/pause/resume/next/previous/volume verbs to canonical English command tokens.
     */
    fun normalizeCommand(raw: String, selectedCodes: Set<String>): String {
        val cleaned = DesktopDevanagariTransliterator.stripUnexpectedScripts(raw)
        val norm = romanizeForMatching(cleaned)
        if (norm.isEmpty()) return ""
        val activeSpecs = selectedCodes.mapNotNull(::specFor).ifEmpty { languages }

        // Numeric volume (50 / 75 / 100) across any selected language (e.g. "volume 50", "awaaz 75", "volumen 50%")
        val volNum = Regex("(?:volume|volumen|awaaz|awaz|lautstarke|son)\\s+(?:to\\s+|a\\s+|al\\s+|auf\\s+|par\\s+)?(\\d{1,3})\\s*%?").find(norm)
        if (volNum != null) {
            val pct = volNum.groupValues[1].toIntOrNull()?.coerceIn(0, 100)
            if (pct != null) return "volume $pct"
        }

        // Exact phrase checks (pause, resume, next, previous, volume, repeat, queue, sleep timer)
        for (spec in activeSpecs) {
            if (spec.volumeFullWords.any { norm == it || norm.contains(it) }) return "volume 100"
            if (spec.volumeUpWords.any { norm == it || norm.contains(it) }) return "volume up"
            if (spec.volumeDownWords.any { norm == it || norm.contains(it) }) return "volume down"
            if (spec.repeatWords.any { norm == it || norm.contains(it) }) return "repeat"
            if (spec.queueWords.any { norm == it || norm.contains(it) }) return "add to queue"
            if (spec.sleepTimerWords.any { norm.contains(it) }) {
                val mins = Regex("(\\d{1,3})").find(norm)?.groupValues?.get(1)?.toIntOrNull()
                if (mins != null && mins in 1..240) return "sleep timer $mins minutes"
            }
            if (spec.pauseWords.any { norm == it }) return "pause"
            if (spec.resumeWords.any { norm == it }) return "resume"
            if (spec.nextWords.any { norm == it }) return "next"
            if (spec.previousWords.any { norm == it }) return "previous"
        }

        // Play verbs (prefix OR trailing, e.g. "chalao Kesariya" or "Kesariya chalao" or "pon Yellow")
        val allPlay = activeSpecs.flatMap { it.playWords }.distinct().sortedByDescending { it.length }
        for (pw in allPlay) {
            if (norm.startsWith("$pw ")) {
                return "play " + norm.removePrefix("$pw ").trim()
            }
            if (norm.endsWith(" $pw")) {
                return "play " + norm.removeSuffix(" $pw").trim()
            }
        }
        return norm
    }
}
