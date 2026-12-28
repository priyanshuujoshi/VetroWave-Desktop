package me.priyanshu.vetrowave.desktop.voice.assistant

/**
 * Deterministic Devanagari -> Romanized transliterator and strict script sanitizer.
 * Used for BOTH speech transcripts (e.g. IndicConformer Hindi int8 output) AND library/search
 * song titles before fuzzy matching, so Hindi & Hinglish match identically in one romanized form.
 * Also drops any non-Latin / non-Devanagari scripts (Arabic, Sinhala, etc.).
 */
object DesktopDevanagariTransliterator {

    private val independentVowels = mapOf(
        'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee",
        'उ' to "u", 'ऊ' to "oo", 'ऋ' to "ri", 'ए' to "e",
        'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऑ' to "o",
        'ऍ' to "e",
    )

    private val vowelMatras = mapOf(
        'ा' to "a", 'ि' to "i", 'ी' to "i", 'ु' to "u", 'ू' to "u",
        'ृ' to "ri", 'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au",
        'ॉ' to "o", 'ॅ' to "e",
    )

    private val consonants = mapOf(
        'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
        'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
        'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
        'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
        'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
        'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v", 'ळ' to "l",
        'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h",
    )

    private val nuktaOverrides = mapOf(
        'क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z",
        'ड' to "r", 'ढ' to "rh", 'फ' to "f",
    )

    private const val VIRAMA = '\u094D'
    private const val NUKTA = '\u093C'
    private const val ANUSVARA = '\u0902'
    private const val CHANDRABINDU = '\u0901'
    private const val VISARGA = '\u0903'

    fun containsDevanagari(text: String): Boolean = text.any { it in '\u0900'..'\u097F' }

    /**
     * Strips forbidden unexpected scripts (Arabic, Urdu script, Sinhala, CJK, etc.).
     * Keeps only Latin letters, digits, Devanagari (U+0900..U+097F), whitespace, and basic punctuation.
     */
    fun stripUnexpectedScripts(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when {
                ch.code in 0x0020..0x007E -> sb.append(ch)
                ch.code in 0x00C0..0x024F -> sb.append(ch) // accented Latin
                ch in '\u0900'..'\u097F' -> sb.append(ch)   // Devanagari (Hindi)
                ch == '\n' || ch == '\t' -> sb.append(' ')
                ch == '’' || ch == '‘' -> sb.append('\'')
                ch == '“' || ch == '”' -> sb.append('"')
                ch == '–' || ch == '—' -> sb.append('-')
                ch == '।' || ch == '॥' -> sb.append(' ')
                else -> Unit // Drop Arabic, Sinhala, Tamil, etc.
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    /** True if the raw transcript is mostly forbidden scripts (Arabic/Sinhala/etc.). */
    fun hasUnexpectedScript(text: String): Boolean = text.any { ch ->
        ch.code in 0x0600..0x06FF || // Arabic / Urdu
            ch.code in 0x0750..0x077F || // Arabic Supplement
            ch.code in 0x0D80..0x0DFF || // Sinhala
            ch.code in 0x0B80..0x0BFF || // Tamil
            ch.code in 0x0C00..0x0C7F || // Telugu
            ch.code in 0x0C80..0x0CFF || // Kannada
            ch.code in 0x0D00..0x0D7F || // Malayalam
            ch.code in 0x0E00..0x0E7F || // Thai
            ch.code in 0x3040..0x9FFF    // CJK / Hangul
    }

    /** Deterministic Devanagari -> ASCII Romanized form. Latin text passes through unchanged (lowercased). */
    fun toRomanized(input: String): String {
        val cleaned = stripUnexpectedScripts(input)
        if (!containsDevanagari(cleaned)) return cleaned.lowercase().trim()
        val sb = StringBuilder(cleaned.length * 2)
        var i = 0
        val n = cleaned.length
        while (i < n) {
            val ch = cleaned[i]
            val baseCons = consonants[ch]
            if (baseCons != null) {
                var cSound = baseCons
                // Post-virama 'व' in conjuncts like 'ख्वाब' sounds like 'w' ("khwab").
                if (ch == 'व' && i > 0 && cleaned[i - 1] == VIRAMA) cSound = "w"
                var nextIdx = i + 1
                if (nextIdx < n && cleaned[nextIdx] == NUKTA) {
                    cSound = nuktaOverrides[ch] ?: cSound
                    nextIdx++
                }
                sb.append(cSound)
                if (nextIdx < n && cleaned[nextIdx] == VIRAMA) {
                    // Explicit conjunct / silent schwa
                    i = nextIdx + 1
                    continue
                }
                if (nextIdx < n && vowelMatras.containsKey(cleaned[nextIdx])) {
                    sb.append(vowelMatras[cleaned[nextIdx]])
                    i = nextIdx + 1
                    continue
                }
                // Word-final inherent schwa drop (e.g. 'राम' -> 'ram', 'दिल' -> 'dil', 'रोक' -> 'rok')
                val atWordEnd = nextIdx >= n || !isDevanagariLetterOrMark(cleaned[nextIdx])
                if (!atWordEnd) {
                    sb.append('a')
                }
                i = nextIdx
                continue
            }
            val indep = independentVowels[ch]
            if (indep != null) {
                sb.append(indep)
                i++
                continue
            }
            val matra = vowelMatras[ch]
            if (matra != null) {
                sb.append(matra)
                i++
                continue
            }
            when (ch) {
                ANUSVARA, CHANDRABINDU -> sb.append('n')
                VISARGA -> sb.append('h')
                VIRAMA, NUKTA -> Unit
                '०', '१', '२', '३', '४', '५', '६', '७', '८', '९' -> sb.append((ch - '०').toString())
                else -> sb.append(ch.lowercaseChar())
            }
            i++
        }
        return sb.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isDevanagariLetterOrMark(ch: Char): Boolean = ch in '\u0900'..'\u097F' && ch != '।' && ch != '॥'

    /**
     * Normalizes Hindi/Hinglish voice command words (Devanagari or romanized) into canonical English
     * intent tokens so the shared command parser handles them deterministically.
     */
    fun normalizeHindiCommands(raw: String): String {
        val roman = toRomanized(raw).lowercase().trim()
        if (roman.isEmpty()) return ""
        return roman
            // Multi-word Hindi phrases first
            .replace(Regex("\\b(?:awaaz|awaz|avaaz|avaz|aawaz|aawaaz|aavaaz|sound|volume)\\s+(?:badhao|badha|badhaao|badha\\s+do|tez\\s+karo|zyada\\s+karo|upar\\s+karo|badh)\\b"), "volume up")
            .replace(Regex("\\b(?:awaaz|awaz|avaaz|avaz|aawaz|aawaaz|aavaaz|sound|volume)\\s+(?:kam\\s+karo|kam\\s+kar|kam|dhime\\s+karo|dheema\\s+karo|neeche\\s+karo|niche\\s+karo|ghatao)\\b"), "volume down")
            .replace(Regex("\\b(?:gaana|gana|music|song)\\s+(?:roko|ruko|rok\\s+do|band\\s+karo|band\\s+kar|chup\\s+karo)\\b"), "pause")
            .replace(Regex("\\b(?:agla|next)\\s+(?:gaana|gana|song)\\b"), "next")
            .replace(Regex("\\b(?:pichla|pichhla|pichle|previous)\\s+(?:gaana|gana|song)\\b"), "previous")
            .replace(Regex("\\b(?:shuru\\s+se|dobara|phir\\s+se)\\s*(?:chalao|bajao|play)?\\b"), "restart")
            .replace(Regex("\\b(?:chalu\\s+karo|chaloo\\s+karo|phir\\s+se\\s+chalao|aage\\s+badhao)\\b"), "resume")
            // Single-word Hindi commands
            .replace(Regex("^(?:roko|ruko|rok|band\\s+karo|ruk)$"), "pause")
            .replace(Regex("^(?:agla|aage|aagla)$"), "next")
            .replace(Regex("^(?:pichla|pichhla|piche|peechhe)$"), "previous")
            // Trailing/leading play verbs: "<song> chalao/bajao/sunao/lagao" -> "play <song>"
            .let { s ->
                val trailing = Regex("^(.+?)\\s+(?:chalao|chalaao|chala\\s+do|bajao|bajaao|baja\\s+do|sunao|sunaao|suna\\s+do|lagao|lagaao|laga\\s+do)$").find(s)
                if (trailing != null) "play ${trailing.groupValues[1].trim()}"
                else s.replace(Regex("^(?:chalao|chalaao|bajao|bajaao|sunao|sunaao|lagao|lagaao)\\s+"), "play ")
            }
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
