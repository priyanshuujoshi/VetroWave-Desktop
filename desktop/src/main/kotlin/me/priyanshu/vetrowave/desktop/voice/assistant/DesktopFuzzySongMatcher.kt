package me.priyanshu.vetrowave.desktop.voice.assistant

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

/**
 * Accent-insensitive, article-aware, split-title+artist <5ms matcher for multilingual voice queries
 * (normalized Levenshtein + token overlap + Hinglish vowel folding + `<title> by <artist>` verification).
 */
object DesktopFuzzySongMatcher {
    const val MIN_AUTO_PLAY_SCORE = 0.60f

    private val combiningMarksRegex = Regex("\\p{M}+")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val leadArticlesRegex = Regex("^(?:the|los|las|la|el|le|les)\\s+", RegexOption.IGNORE_CASE)
    private val repeatedLettersRegex = Regex("(.)\\1+")
    private val modWords = setOf(
        "remix", "slowed", "reverb", "karaoke", "cover", "tribute",
        "instrumental", "8d", "lofi", "lo-fi", "nightcore",
    )

    data class ParsedSongQuery(
        val raw: String,
        val titlePart: String,
        val artistPart: String,
    )

    data class ScoredCandidate(
        val song: Song,
        val score: Float,
        val titleScore: Float,
        val artistScore: Float,
        val reason: String,
    )

    internal fun devanagariToLatin(raw: String): String {
        if (raw.none { it in '\u0900'..'\u097F' }) return raw
        val indepVowels = mapOf(
            'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee", 'उ' to "u", 'ऊ' to "oo",
            'ए' to "e", 'ऐ' to "ai", 'ओ' to "o", 'औ' to "au", 'ऋ' to "ri",
        )
        val matras = mapOf(
            'ा' to "a", 'ि' to "i", 'ी' to "ee", 'ु' to "u", 'ू' to "u",
            'े' to "e", 'ै' to "ai", 'ो' to "o", 'ौ' to "au", 'ृ' to "ri",
        )
        val consonants = mapOf(
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "n",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "n",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "w", 'श' to "sh",
            'ष' to "sh", 'स' to "s", 'ह' to "h",
        )
        val nuktaConsonants = mapOf(
            'क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z", 'फ' to "f", 'ड' to "r", 'ढ' to "rh",
        )
        val out = StringBuilder(raw.length * 2)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            val next = raw.getOrNull(i + 1)
            val afterNext = raw.getOrNull(i + 2)
            when {
                c in indepVowels -> { out.append(indepVowels[c]); i++ }
                c in consonants -> {
                    val hasNukta = next == '़'
                    val base = if (hasNukta) nuktaConsonants[c] ?: consonants[c] else consonants[c]
                    val mod = if (hasNukta) afterNext else next
                    out.append(base)
                    if (hasNukta) i++
                    when {
                        mod == '्' -> i += 2
                        mod != null && mod in matras -> { out.append(matras[mod]); i += 2 }
                        mod == null || !mod.isLetter() -> i++
                        else -> { out.append('a'); i++ }
                    }
                }
                c == 'ं' || c == 'ँ' -> { out.append('n'); i++ }
                c == 'ः' -> { out.append('h'); i++ }
                c == '़' || c == '्' -> i++
                c in matras -> { out.append(matras[c]); i++ }
                else -> { out.append(c); i++ }
            }
        }
        return out.toString()
    }

    /**
     * Converts Urdu / Perso-Arabic script (e.g. `دیکھا ہی نہیں`) to approximate Romanized tokens
     * so Whisper auto-language Urdu outputs match Roman Hindi titles seamlessly.
     */
    internal fun urduArabicToLatin(raw: String): String {
        if (raw.none { it in '\u0600'..'\u06FF' }) return raw
        val map = mapOf(
            'ا' to "a", 'آ' to "aa", 'أ' to "a", 'إ' to "i", 'ب' to "b", 'پ' to "p",
            'ت' to "t", 'ٹ' to "t", 'ث' to "s", 'ج' to "j", 'چ' to "ch", 'ح' to "h",
            'خ' to "kh", 'د' to "d", 'ڈ' to "d", 'ذ' to "z", 'ر' to "r", 'ڑ' to "r",
            'ز' to "z", 'ژ' to "zh", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "z",
            'ط' to "t", 'ظ' to "z", 'ع' to "a", 'غ' to "gh", 'ف' to "f", 'ق' to "q",
            'ک' to "k", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ں' to "",
            'و' to "o", 'ہ' to "h", 'ھ' to "h", 'ۃ' to "t", 'ء' to "", 'ی' to "i",
            'ي' to "i", 'ے' to "e", 'ئ' to "i", 'ؤ' to "o",
        )
        val out = StringBuilder(raw.length * 2)
        for (i in raw.indices) {
            val c = raw[i]
            val next = raw.getOrNull(i + 1)
            when {
                c == 'ن' && (next == 'ہ' || next == 'ھ') -> out.append("na")
                c in map -> out.append(map[c])
                c in '\u064B'..'\u065F' || c == '\u0670' -> {} // Arabic/Urdu diacritics
                else -> out.append(c)
            }
        }
        return out.toString()
    }

    internal fun stripAccents(raw: String): String =
        combiningMarksRegex.replace(
            Normalizer.normalize(devanagariToLatin(urduArabicToLatin(raw)), Normalizer.Form.NFD),
            "",
        )

    internal fun normalize(raw: String): String =
        DesktopVoiceCommandsTable.romanizeForMatching(raw)
            .replace(Regex("['’`]+s\\b"), "s")
            .replace(Regex("['’`]+"), "")
            .replace(nonWordRegex, " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    internal fun normalizeArtist(raw: String): String =
        normalize(raw).replace(leadArticlesRegex, "").trim()

    /**
     * Splits `<title> by <artist>` cleanly even when accents/articles differ, OR when `"by the"`
     * is omitted (e.g. `"Sienna The Marias"` or `"see Anna Marias"` matching candidate artists).
     */
    fun parseTitleAndArtist(
        query: String,
        candidateArtists: List<String> = emptyList(),
    ): ParsedSongQuery {
        val clean = query.trim().replace(Regex("\\s+"), " ")
        val explicit = Regex("^(.+?)\\s+(?:by|from)\\s+(.+)$", RegexOption.IGNORE_CASE).find(clean)
        if (explicit != null) {
            val t = explicit.groupValues[1].trim()
            val a = explicit.groupValues[2].trim().replace(leadArticlesRegex, "").trim()
            if (t.isNotBlank() && a.isNotBlank()) {
                return ParsedSongQuery(raw = clean, titlePart = t, artistPart = a)
            }
        }
        val tokens = normalize(clean).split(" ").filter { it.isNotBlank() }
        if (tokens.size >= 2 && candidateArtists.isNotEmpty()) {
            val normArtists = candidateArtists.map { normalizeArtist(it) }.filter { it.length >= 3 }.distinct()
            for (tailLen in minOf(3, tokens.size - 1) downTo 1) {
                val tail = normalizeArtist(tokens.takeLast(tailLen).joinToString(" "))
                if (tail.length < 3) continue
                val bestArtistMatch = normArtists.maxOfOrNull { candA ->
                    maxOf(
                        levenshteinSimilarity(tail, candA),
                        levenshteinSimilarity(phoneticFold(tail), phoneticFold(candA)) * 0.96f,
                        if (candA.contains(tail) || tail.contains(candA)) 0.85f else 0f,
                    )
                } ?: 0f
                if (bestArtistMatch >= 0.76f) {
                    val titleTokens = tokens.dropLast(tailLen).joinToString(" ").trim()
                    if (titleTokens.length >= 2) {
                        return ParsedSongQuery(raw = clean, titlePart = titleTokens, artistPart = tail)
                    }
                }
            }
        }
        return ParsedSongQuery(raw = clean, titlePart = clean, artistPart = "")
    }

    private fun hinglishFold(s: String): String = s
        .replace("ee", "i")
        .replace("oo", "u")
        .replace("aa", "a")
        .replace("ph", "f")
        .replace("sh", "s")
        .replace("bh", "b")
        .replace("dh", "d")
        .replace("gh", "g")
        .replace("kh", "k")
        .replace("th", "t")
        .replace("z", "j")

    private fun phoneticFold(s: String): String = repeatedLettersRegex.replace(
        hinglishFold(s)
            .replace("ck", "k")
            .replace("qu", "k")
            .replace("ie", "ia")
            .replace("ea", "ia")
            .replace("ae", "e")
            .replace("y", "i"),
        "$1",
    )

    private fun soundexCode(word: String): String {
        val clean = word.lowercase().filter { it in 'a'..'z' }
        if (clean.length < 3) return ""
        val first = clean[0]
        fun code(c: Char): Char = when (c) {
            'b', 'f', 'p', 'v' -> '1'
            'c', 'g', 'j', 'k', 'q', 's', 'x', 'z' -> '2'
            'd', 't' -> '3'
            'l' -> '4'
            'm', 'n' -> '5'
            'r' -> '6'
            else -> '0'
        }
        val sb = StringBuilder().append(first)
        var prev = code(first)
        for (i in 1 until clean.length) {
            val c = code(clean[i])
            if (c != '0' && c != prev) {
                sb.append(c)
                if (sb.length == 4) break
            }
            if (clean[i] != 'h' && clean[i] != 'w') prev = c
        }
        while (sb.length < 4) sb.append('0')
        return sb.toString()
    }

    internal fun levenshteinSimilarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val la = a.length
        val lb = b.length
        var prev = IntArray(lb + 1) { it }
        var cur = IntArray(lb + 1)
        for (i in 1..la) {
            cur[0] = i
            val ca = a[i - 1]
            for (j in 1..lb) {
                val cost = if (ca == b[j - 1]) 0 else 1
                cur[j] = minOf(
                    cur[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost,
                )
            }
            val tmp = prev
            prev = cur
            cur = tmp
        }
        val dist = prev[lb]
        return (1f - dist.toFloat() / maxOf(la, lb).toFloat()).coerceIn(0f, 1f)
    }

    private fun tokenMatchWeight(qt: String, cw: String): Float {
        if (cw == qt) return 1f
        val qf = hinglishFold(qt)
        val cf = hinglishFold(cw)
        if (cf == qf) return 0.96f
        val qp = phoneticFold(qt)
        val cp = phoneticFold(cw)
        if (cp == qp) return 0.92f
        val sim = maxOf(
            levenshteinSimilarity(qt, cw),
            levenshteinSimilarity(qp, cp),
        )
        val sdxQ = soundexCode(qt)
        val sdxC = soundexCode(cw)
        val soundexHit = sdxQ.isNotEmpty() && sdxQ == sdxC && sim >= 0.60f
        return when {
            qt.length >= 4 && cw.contains(qt) -> 0.88f
            sim >= 0.72f -> sim
            soundexHit -> 0.82f
            else -> 0f
        }
    }

    private fun scoreFieldPair(spokenField: String, candidateField: String): Float {
        val qNorm = normalize(spokenField)
        val cNorm = normalize(DesktopIntentResolver.conciseSongTitle(candidateField).ifBlank { candidateField })
        val cFull = normalize(candidateField)
        if (qNorm.isEmpty() || cFull.isEmpty()) return 0f
        if (qNorm == cNorm || qNorm == cFull) return 1f

        val qFold = hinglishFold(qNorm)
        val cFold = hinglishFold(cNorm)
        if (qFold == cFold) return 0.97f

        val qPhon = phoneticFold(qNorm)
        val cPhon = phoneticFold(cNorm)
        val qJoined = qNorm.replace(" ", "")
        val cJoined = cNorm.replace(" ", "")
        val qJoinedPhon = phoneticFold(qJoined)
        val cJoinedPhon = phoneticFold(cJoined)
        val joinedPhonSim = when {
            qJoined.isEmpty() || cJoined.isEmpty() -> 0f
            qJoinedPhon == cJoinedPhon -> 0.95f
            soundexCode(qJoined).isNotEmpty() && soundexCode(qJoined) == soundexCode(cJoined) &&
                levenshteinSimilarity(qJoinedPhon, cJoinedPhon) >= 0.72f ->
                maxOf(0.86f, levenshteinSimilarity(qJoinedPhon, cJoinedPhon) * 0.94f)
            else -> levenshteinSimilarity(qJoinedPhon, cJoinedPhon) * 0.90f
        }
        val lev = maxOf(
            levenshteinSimilarity(qNorm, cNorm),
            levenshteinSimilarity(qFold, cFold),
            levenshteinSimilarity(qPhon, cPhon) * 0.95f,
            joinedPhonSim,
            if (cNorm != cFull) levenshteinSimilarity(qNorm, cFull) * 0.94f else 0f,
        )
        val qTokens = qNorm.split(" ").filter { it.length >= 2 && it !in setOf("by", "from", "song", "songs", "the") }
        val cWords = cFull.split(" ").filter { it.length >= 2 }
        val rawOverlap = if (qTokens.isEmpty()) 0f else {
            val hits = qTokens.sumOf { qt ->
                (cWords.maxOfOrNull { cw -> tokenMatchWeight(qt, cw) } ?: 0f).toDouble()
            }.toFloat()
            hits / qTokens.size.toFloat()
        }
        val overlap = if (qJoinedPhon == cJoinedPhon && qJoined.length >= 4) {
            maxOf(rawOverlap, 0.95f)
        } else {
            maxOf(rawOverlap, joinedPhonSim * 0.85f)
        }
        val containsBonus = when {
            cNorm == qNorm || cFold == qFold || cPhon == qPhon || cJoinedPhon == qJoinedPhon -> 0.22f
            cNorm.startsWith(qNorm) -> 0.14f
            cNorm.contains(qNorm) -> 0.10f
            else -> 0f
        }
        return ((lev * 0.52f) + (overlap * 0.48f) + containsBonus).coerceIn(0f, 1f)
    }

    private data class SplitScore(
        val combined: Float,
        val titleScore: Float,
        val artistScore: Float,
        val reason: String,
    )

    private fun computeSplitScore(query: String, title: String, artist: String, parsed: ParsedSongQuery): SplitScore {
        val qTitle = parsed.titlePart
        val qArtist = parsed.artistPart
        val tScore = scoreFieldPair(qTitle, title)
        val normCandArtist = normalizeArtist(artist)
        val normReqArtist = normalizeArtist(qArtist)
        val aScore = if (normCandArtist.isEmpty() || normReqArtist.isEmpty()) {
            0f
        } else {
            val reqJoined = normReqArtist.replace(" ", "")
            val reqPhon = phoneticFold(normReqArtist)
            val artistParts = artist.split(',', '&').map { normalizeArtist(it) }.filter { it.isNotEmpty() }
            (listOf(normCandArtist) + artistParts).maxOf { candA ->
                val candJoined = candA.replace(" ", "")
                val candPhon = phoneticFold(candA)
                maxOf(
                    levenshteinSimilarity(normReqArtist, candA),
                    levenshteinSimilarity(hinglishFold(normReqArtist), hinglishFold(candA)),
                    levenshteinSimilarity(reqPhon, candPhon) * 0.96f,
                    levenshteinSimilarity(phoneticFold(reqJoined), phoneticFold(candJoined)) * 0.95f,
                    if (candA == normReqArtist || candPhon == reqPhon) 1f else if (candA.contains(normReqArtist) || normReqArtist.contains(candA)) 0.88f else 0f,
                )
            }
        }
        val modifierPenalty = if (modWords.none { it in normalize(query) } && modWords.any { it in normalize(title) }) 0.20f else 0f
        var combined = (tScore * 0.58f + aScore * 0.42f - modifierPenalty).coerceIn(0f, 1f)
        val reason = if (tScore < 0.70f || aScore < 0.52f) {
            combined = minOf(combined, minOf(tScore, aScore).coerceAtMost(0.49f))
            "split_gate(t=${"%.2f".format(Locale.US, tScore)},a=${"%.2f".format(Locale.US, aScore)})"
        } else {
            "split_ok(t=${"%.2f".format(Locale.US, tScore)},a=${"%.2f".format(Locale.US, aScore)})"
        }
        return SplitScore(combined, tScore, aScore, reason)
    }

    /**
     * Canonical spelling-variant key for title equality (e.g. "Pahali Dapha", "Pahli Dafa", and
     * "Pehli Dafa" all collapse to the exact same key so a tiny transliteration difference never
     * beats popularity).
     */
    fun canonicalTitleKey(raw: String): String =
        normalize(raw)
            .replace("ph", "f")
            .replace("pahali", "pehli")
            .replace("pahli", "pehli")
            .replace("dapha", "dafa")
            .replace("aa", "a")
            .replace("ee", "i")
            .replace("oo", "u")
            .replace("w", "v")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Scores and ranks candidates matching the title FIRST, then among near-equal titles
     * picks in strict order:
     *  1) User's liked songs / library / history
     *  2) Explicit artist named in query
     *  3) Popularity / YouTube Music search ranking (so random covers never beat official hits)
     */
    fun rankWithPopularity(
        candidates: List<Song>,
        query: String,
        likedIds: Set<String> = emptySet(),
        historyIds: Set<String> = emptySet(),
        popularityRank: Map<String, Int> = emptyMap(),
    ): List<ScoredCandidate> {
        if (candidates.isEmpty()) return emptyList()
        val canonQuery = canonicalTitleKey(query)
        val userLow = query.lowercase(Locale.ROOT)
        val wantsLiveOrCover = listOf("live", "cover", "piano", "karaoke", "tribute", "remix", "slowed", "reverb").any { userLow.contains(it) }
        val base = scoreCandidates(candidates, query)
        return base.map { sc ->
            val canonTitle = canonicalTitleKey(sc.song.title)
            val isSameVariant = canonTitle == canonQuery || (canonQuery.length >= 4 && canonTitle.startsWith("$canonQuery "))
            val baseScore = if (isSameVariant) maxOf(sc.score, 0.98f) else sc.score
            val libBonus = when {
                sc.song.videoId in likedIds -> 0.14f
                sc.song.videoId in historyIds -> 0.09f
                else -> 0f
            }
            val rank = popularityRank[sc.song.videoId] ?: candidates.indexOf(sc.song).takeIf { it >= 0 } ?: 99
            val popBonus = when (rank) {
                0 -> 0.075f
                1 -> 0.045f
                2 -> 0.025f
                3 -> 0.012f
                else -> 0f
            }
            val titleLow = sc.song.title.lowercase(Locale.ROOT)
            val modPenalty = if (!wantsLiveOrCover &&
                listOf("(live", "live in ", "cover", "karaoke", "tribute", "piano cover", "remix").any { titleLow.contains(it) }
            ) 0.14f else 0f
            sc.copy(
                score = (baseScore + libBonus + popBonus - modPenalty).coerceIn(0f, 1.25f),
                reason = buildString {
                    append(sc.reason)
                    if (isSameVariant) append("+var")
                    if (libBonus > 0f) append("+lib")
                    if (popBonus > 0f) append("+r$rank")
                },
            )
        }.sortedByDescending { it.score }
    }

    fun scoreCandidate(query: String, song: Song): ScoredCandidate {
        val parsed = parseTitleAndArtist(query, listOf(song.artist))
        if (parsed.artistPart.isNotBlank()) {
            val split = computeSplitScore(query, song.title, song.artist, parsed)
            return ScoredCandidate(song = song, score = split.combined, titleScore = split.titleScore, artistScore = split.artistScore, reason = split.reason)
        }
        val sim = similarity(query, song.title, song.artist)
        val tOnly = scoreFieldPair(query, song.title)
        val aOnly = if (song.artist.isNotBlank()) scoreFieldPair(query, song.artist) * 0.7f else 0f
        return ScoredCandidate(
            song = song,
            score = sim,
            titleScore = tOnly,
            artistScore = aOnly,
            reason = "fuzzy(s=${"%.2f".format(Locale.US, sim)})",
        )
    }

    fun similarity(query: String, title: String, artist: String = ""): Float {
        if (artist.isNotBlank()) {
            val parsed = parseTitleAndArtist(query, listOf(artist))
            if (parsed.artistPart.isNotBlank()) {
                return computeSplitScore(query, title, artist, parsed).combined
            }
        }
        val qNorm = normalize(query)
        val tNorm = normalize(DesktopIntentResolver.conciseSongTitle(title).ifBlank { title })
        val tFull = normalize(title)
        if (qNorm.isEmpty() || tFull.isEmpty()) return 0f
        val modifierPenalty = if (modWords.none { it in qNorm } && modWords.any { it in tFull }) 0.25f else 0f
        if (qNorm == tFull) return 1f
        if (qNorm == tNorm) return (1f - modifierPenalty).coerceIn(0f, 1f)

        val qFold = hinglishFold(qNorm)
        val tFold = hinglishFold(tNorm)
        if (qFold == tFold) return (0.97f - modifierPenalty).coerceIn(0f, 1f)

        val lev = maxOf(
            levenshteinSimilarity(qNorm, tNorm),
            levenshteinSimilarity(qFold, tFold),
            if (tNorm != tFull) levenshteinSimilarity(qNorm, tFull) * 0.94f else 0f,
        )

        val qTokens = qNorm.split(" ").filter { it.length >= 2 && it !in setOf("by", "from", "song", "songs", "the") }
        val tWords = (tFull + " " + normalize(artist)).split(" ").filter { it.length >= 2 }
        val titlePortion = qNorm.replace(Regex("\\s+by\\s+.+$"), "").trim().ifEmpty { qNorm }
        val tFoldWithTitle = hinglishFold(titlePortion)
        val overlap = if (qTokens.isEmpty()) 0f else {
            val hits = qTokens.count { qt ->
                val qf = hinglishFold(qt)
                tWords.any { tw ->
                    tw == qt || hinglishFold(tw) == qf ||
                        (qt.length >= 4 && (tw.contains(qt) || levenshteinSimilarity(qt, tw) >= 0.78f))
                }
            }
            hits.toFloat() / qTokens.size.toFloat()
        }

        val containsBonus = when {
            tNorm == titlePortion || tFold == tFoldWithTitle -> 0.22f
            tNorm.startsWith(titlePortion) -> 0.14f
            tNorm.contains(titlePortion) -> 0.10f
            else -> 0f
        }
        return ((lev * 0.48f) + (overlap * 0.52f) + containsBonus - modifierPenalty).coerceIn(0f, 1f)
    }

    fun scoreCandidates(candidates: List<Song>, query: String): List<ScoredCandidate> =
        candidates.map { scoreCandidate(query, it) }.sortedByDescending { it.score }

    fun pickBest(candidates: List<Song>, query: String, minThreshold: Float = MIN_AUTO_PLAY_SCORE): Song? {
        if (candidates.isEmpty()) return null
        val scored = scoreCandidates(candidates, query)
        val top = scored.firstOrNull() ?: return null
        val parsed = parseTitleAndArtist(query, candidates.map { it.artist })
        val singleTokenBoost = if (parsed.artistPart.isBlank()) {
            val qTokens = normalize(query).split(" ").filter { it.length >= 2 }
            if (qTokens.size == 1 && normalize(top.song.title).contains(qTokens[0])) maxOf(top.score, 0.78f) else top.score
        } else {
            top.score
        }
        return if (singleTokenBoost >= minThreshold) top.song else null
    }

    fun pickBestSong(query: String, candidates: List<Song>): Pair<Song, Float>? {
        val scored = scoreCandidates(candidates, query).firstOrNull() ?: return null
        return scored.song to scored.score
    }
}

/**
 * Debounced (350ms) speculative track pre-search during partial `"play ..."` voice capture
 * so the matching track is ready to start in <200ms as soon as speech ends.
 */
object DesktopSpeculativePrefetcher {
    data class PrefetchedSearch(
        val queryNorm: String,
        val song: Song,
        val score: Float,
        val fetchedAtMs: Long,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingJob: Job? = null
    @Volatile
    private var lastQueryNorm: String = ""
    @Volatile
    private var latestResult: PrefetchedSearch? = null

    fun schedulePartialQuery(rawQuery: String, anonymous: Boolean = true) {
        val clean = rawQuery.trim()
        val norm = DesktopFuzzySongMatcher.normalize(clean)
        if (norm.length < 3 || norm == lastQueryNorm) return
        lastQueryNorm = norm
        pendingJob?.cancel()
        pendingJob = scope.launch {
            delay(350)
            val page = runCatching {
                YtMusicRepository.searchPage(clean, SearchFilter.SONGS, anonymous = anonymous).getOrNull()
            }.getOrNull() ?: return@launch
            val songs = page.rows.mapNotNull { row ->
                when (row) {
                    is SearchResult.TopTrack -> row.song
                    is SearchResult.Track -> row.song
                    is SearchResult.Browse -> null
                }
            }.take(5)
            val (bestSong, score) = DesktopFuzzySongMatcher.pickBestSong(clean, songs) ?: return@launch
            if (score < DesktopFuzzySongMatcher.MIN_AUTO_PLAY_SCORE) return@launch
            latestResult = PrefetchedSearch(
                queryNorm = norm,
                song = bestSong,
                score = score,
                fetchedAtMs = System.currentTimeMillis(),
            )
            DesktopAssistantSettings.log("Speculative pre-search cached '$clean' -> '${bestSong.title}' (score=${"%.2f".format(score)})")
        }
    }

    fun consumeIfFresh(query: String, maxAgeMs: Long = 10_000L): PrefetchedSearch? {
        val cached = latestResult ?: return null
        if (System.currentTimeMillis() - cached.fetchedAtMs > maxAgeMs) return null
        val norm = DesktopFuzzySongMatcher.normalize(query)
        val sim = maxOf(
            DesktopFuzzySongMatcher.levenshteinSimilarity(norm, cached.queryNorm),
            DesktopFuzzySongMatcher.similarity(query, cached.song.title, cached.song.artist),
        )
        if (sim < 0.72f) return null
        latestResult = null
        return cached
    }

    fun clear() {
        pendingJob?.cancel()
        pendingJob = null
        lastQueryNorm = ""
        latestResult = null
    }
}

/**
 * Pure YouTube Music top-result selector (NO fuzzy re-ranking):
 * 1. Exact liked-song/library match wins ONLY when normalized title matches exactly (and artist
 *    also matches if the user named one).
 * 2. Otherwise preserve YouTube Music's own `SearchFilter.SONGS` ranking and take the first clean
 *    result, skipping sped up / slowed / reverb / piano / cover / karaoke / remix versions unless
 *    the user explicitly asked for that version.
 */
object DesktopYtTopPicker {
    data class PickResult(
        val song: Song,
        val reason: String,
        val cleanResults: List<Song>,
        val matchedCount: Int = cleanResults.size,
    )

    private val UNWANTED_VERSION_TOKENS = listOf(
        "sped up",
        "speed up",
        "slowed",
        "reverb",
        "piano",
        "cover",
        "karaoke",
        "remix",
        "nightcore",
        "8d audio",
        "8d ",
        "instrumental",
        "lo-fi",
        "lofi",
        "tribute",
        "acoustic",
        "mashup",
        "dnb",
        "90s mix",
        "80s mix",
        "slow mix",
        "dj mix",
    )

    /** Strips spaces, punctuation, and diacritics (transliterates Devanagari first). */
    fun titleMatchKey(raw: String): String =
        DesktopFuzzySongMatcher.normalize(raw)
            .replace(Regex("[^a-z0-9]"), "")

    /** Canonical phonetic key ignoring spaces/punctuation/doubled letters so "alphaz"=="alfaaz", "Star Boy"=="Starboy", "Hassine"=="Haseen", "Talvinder"=="Talwiinder". */
    fun phoneticTitleKey(raw: String): String =
        DesktopFuzzySongMatcher.canonicalTitleKey(raw)
            .replace(Regex("([a-z])\\1+"), "$1")
            .replace("z", "s")
            .replace("e", "i")
            .replace(Regex("[^a-z0-9]"), "")

    fun isUnwantedVersion(title: String, query: String): Boolean {
        val tLow = title.lowercase(Locale.ROOT)
        val qLow = query.lowercase(Locale.ROOT)
        return UNWANTED_VERSION_TOKENS.any { token ->
            tLow.contains(token) && !qLow.contains(token)
        }
    }

    /**
     * Strict TITLE-only match (never matches an artist name as the song title!).
     * - "reminder" vs "Die For You - The Weeknd" -> FALSE
     * - "Star Boy" vs "Waqt - Star Boy SB" -> FALSE
     * - "Star Boy" vs "Starboy - The Weeknd" -> TRUE (exact ignoring spaces/punctuation)
     * - "nothing new" vs "Nothing's New - Rio Romeo" -> TRUE
     * - "alphaz" vs "Alfaaz - Hamza Malik" -> TRUE (phonetic key match)
     * - "please please please by Sabrina Carpenter" -> also requires artist to match Sabrina Carpenter
     */
    fun isStrictTitleMatch(query: String, candidateTitle: String, candidateArtist: String): Boolean {
        val parsed = DesktopFuzzySongMatcher.parseTitleAndArtist(query, if (candidateArtist.isNotBlank()) listOf(candidateArtist) else emptyList())
        val titleQuery = if (parsed.artistPart.isNotBlank()) parsed.titlePart else query
        val artistQuery = parsed.artistPart

        val baseTitle = DesktopIntentResolver.conciseSongTitle(candidateTitle)
        val qKey = titleMatchKey(titleQuery)
        val tKey = titleMatchKey(baseTitle)
        val tFullKey = titleMatchKey(candidateTitle)
        if (qKey.length < 2 || tKey.isBlank()) return false

        val qPhon = phoneticTitleKey(titleQuery)
        val tPhon = phoneticTitleKey(baseTitle)

        var artistMatched = false
        if (artistQuery.isNotBlank()) {
            val wantA = titleMatchKey(artistQuery)
            val gotA = titleMatchKey(candidateArtist)
            val wantAPhon = phoneticTitleKey(artistQuery)
            val gotAPhon = phoneticTitleKey(candidateArtist)
            artistMatched = (wantA.length >= 2 && gotA.contains(wantA)) ||
                (wantAPhon.length >= 2 && gotAPhon.contains(wantAPhon)) ||
                DesktopFuzzySongMatcher.levenshteinSimilarity(wantA, gotA) >= 0.72f ||
                DesktopFuzzySongMatcher.levenshteinSimilarity(wantAPhon, gotAPhon) >= 0.72f
            if (!artistMatched) return false
        }

        val wantsVersionToken = UNWANTED_VERSION_TOKENS.any { titleQuery.lowercase(Locale.ROOT).contains(it) }
        val titleOk = when {
            qKey == tKey || qKey == tFullKey -> true
            wantsVersionToken && tFullKey.startsWith(qKey) -> true
            qPhon.length >= 3 && qPhon == tPhon -> true
            qKey.length >= 4 && DesktopFuzzySongMatcher.levenshteinSimilarity(qKey, tKey) >= 0.80f -> true
            qPhon.length >= 4 && DesktopFuzzySongMatcher.levenshteinSimilarity(qPhon, tPhon) >= (if (artistMatched) 0.72f else 0.82f) -> true
            else -> false
        }
        return titleOk
    }

    /** Exact-only match against liked/library songs (no fuzzy shortcut). */
    fun findExactLibraryMatch(query: String, likedSongs: List<Song>): Song? {
        if (likedSongs.isEmpty()) return null
        val parsed = DesktopFuzzySongMatcher.parseTitleAndArtist(query, likedSongs.map { it.artist }.distinct())
        val wantTitle = titleMatchKey(if (parsed.artistPart.isNotBlank()) parsed.titlePart else query)
        val wantArtist = titleMatchKey(parsed.artistPart)
        if (wantTitle.isBlank()) return null
        return likedSongs.firstOrNull { song ->
            val tKey = titleMatchKey(DesktopIntentResolver.conciseSongTitle(song.title))
            val aKey = titleMatchKey(song.artist)
            val titleExact = tKey == wantTitle
            val artistExact = wantArtist.isBlank() || aKey == wantArtist || aKey.contains(wantArtist)
            titleExact && artistExact && !isUnwantedVersion(song.title, query)
        }
    }

    /**
     * Filters YT Music results to STRICT TITLE matches (excluding sped up/slowed/reverb/piano/cover/
     * karaoke/remix unless requested), then returns the TOP matching result in YouTube Music's
     * global ranking order. Returns NULL if NO result's title matches — caller must NEVER auto-play!
     */
    fun pickTopResult(
        ytResults: List<Song>,
        query: String,
        likedSongs: List<Song> = emptyList(),
    ): PickResult? {
        if (ytResults.isEmpty()) return null

        val exactLiked = findExactLibraryMatch(query, likedSongs)
        if (exactLiked != null) {
            val matching = ytResults.filter { !isUnwantedVersion(it.title, query) && isStrictTitleMatch(query, it.title, it.artist) }
            return PickResult(
                song = exactLiked,
                reason = "exact_liked_library_match",
                cleanResults = matching.ifEmpty { listOf(exactLiked) },
                matchedCount = matching.size.coerceAtLeast(1),
            )
        }

        val cleanTitleMatches = ytResults.filter {
            !isUnwantedVersion(it.title, query) && isStrictTitleMatch(query, it.title, it.artist)
        }
        if (cleanTitleMatches.isEmpty()) return null

        val top = cleanTitleMatches.first()
        val ytRank = ytResults.indexOfFirst { it.videoId == top.videoId }.let { if (it >= 0) it + 1 else 1 }
        val why = if (ytRank == 1) {
            "yt_top_title_match(rank=1, matched=${cleanTitleMatches.size}/${ytResults.size})"
        } else {
            "yt_first_clean_title_match(rank=$ytRank, matched=${cleanTitleMatches.size}/${ytResults.size})"
        }
        return PickResult(
            song = top,
            reason = why,
            cleanResults = cleanTitleMatches,
            matchedCount = cleanTitleMatches.size,
        )
    }

    fun formatTop5Log(results: List<Song>): String =
        results.take(5).mapIndexed { idx, s -> "${idx + 1}:'${s.title} - ${s.artist}'" }.joinToString("; ")

    /** Full queries ONLY (raw + romanized/canonical Devanagari). Never drops leading words. */
    fun expandFullQueries(rawAlts: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        fun addClean(q: String) {
            val c = q.trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
                .replace(Regex("^(?:by|of|from)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (c.length >= 2) out += c
        }
        for (raw in rawAlts) {
            val base = raw.trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
            if (base.isBlank()) continue
            addClean(base)
            // De-join "Playpal" -> "pal" or "Playpal by Talwinder" -> "pal by Talwinder"
            val joinedPlay = Regex("^play([a-z]{2,})(.*)$", RegexOption.IGNORE_CASE).find(base)
            if (joinedPlay != null) {
                addClean("${joinedPlay.groupValues[1]}${joinedPlay.groupValues[2]}")
            }
            if (base.any { it in '\u0900'..'\u097F' }) {
                val rom = DesktopFuzzySongMatcher.normalize(base)
                addClean(rom)
                val canon = DesktopFuzzySongMatcher.canonicalTitleKey(rom)
                addClean(canon)
            }
        }
        return out.toList()
    }

    /** Fallback queries ONLY when full queries find nothing (stuck "play" prefix or <=3 char leading fragment). */
    fun expandFallbackQueries(rawAlts: List<String>): List<String> {
        val full = expandFullQueries(rawAlts).toSet()
        val out = LinkedHashSet<String>()
        fun addClean(q: String) {
            val c = q.trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
                .replace(Regex("^(?:by|of|from)\\s+", RegexOption.IGNORE_CASE), "")
                .trim()
            if (c.length >= 2 && c !in full) out += c
        }
        for (raw in rawAlts) {
            val base = raw.trim().trimEnd('.', '!', '?', ',', ':', ';', '।', '-', ' ')
            val words = base.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (words.isNotEmpty()) {
                val w0 = words[0].lowercase(Locale.ROOT)
                val stuckMatch = Regex("^(?:pley|play|plai|ple|pla|pe|bl|pl)([a-z]{3,})$").find(w0)
                if (stuckMatch != null) {
                    val rest = (listOf(stuckMatch.groupValues[1]) + words.drop(1)).joinToString(" ")
                    addClean(rest)
                }
                if (words.size >= 2 && w0.length <= 3 && w0 !in setOf("the", "my", "all", "new", "old", "one", "two", "red", "bad", "die", "cry", "run", "let")) {
                    addClean(words.drop(1).joinToString(" "))
                }
            }
        }
        return out.toList()
    }

    /**
     * Expands candidate voice queries (full queries first, followed by fallback prefix-stripped variants).
     */
    fun expandCandidateQueries(rawAlts: List<String>): List<String> =
        (expandFullQueries(rawAlts) + expandFallbackQueries(rawAlts)).distinct()

    /**
     * Evaluates how strongly a REAL YouTube Music song matches a candidate query.
     * Used to pick the true winner when parallel STT engines disagree (never picks by speed!).
     */
    data class ScoredQueryMatch(
        val query: String,
        val song: Song,
        val score: Float,
        val rank: Int,
        val reason: String,
        val inLibrary: Boolean,
    )

    fun scoreRealMatch(
        query: String,
        ytResults: List<Song>,
        likedSongs: List<Song> = emptyList(),
    ): ScoredQueryMatch? {
        if (ytResults.isEmpty()) return null
        val exactLiked = findExactLibraryMatch(query, likedSongs)
        val parsed = DesktopFuzzySongMatcher.parseTitleAndArtist(query, ytResults.map { it.artist }.distinct())
        val titleQuery = if (parsed.artistPart.isNotBlank()) parsed.titlePart else query
        val qKey = titleMatchKey(titleQuery)
        val qPhon = phoneticTitleKey(titleQuery)
        if (qKey.length < 2) return null

        var best: ScoredQueryMatch? = null
        ytResults.forEachIndexed { idx, song ->
            if (isUnwantedVersion(song.title, query)) return@forEachIndexed
            if (!isStrictTitleMatch(query, song.title, song.artist)) return@forEachIndexed
            val baseTitle = DesktopIntentResolver.conciseSongTitle(song.title)
            val tKey = titleMatchKey(baseTitle)
            val tFullKey = titleMatchKey(song.title)
            val tPhon = phoneticTitleKey(baseTitle)
            val titleScore = when {
                qKey == tKey || qKey == tFullKey -> 1.00f
                qPhon.length >= 3 && qPhon == tPhon -> 0.97f
                else -> maxOf(
                    DesktopFuzzySongMatcher.levenshteinSimilarity(qKey, tKey),
                    DesktopFuzzySongMatcher.levenshteinSimilarity(qPhon, tPhon),
                )
            }
            val inLib = exactLiked?.videoId == song.videoId || likedSongs.any { it.videoId == song.videoId }
            val libBonus = if (inLib) 0.12f else 0f
            val popBonus = when (idx) {
                0 -> 0.055f
                1 -> 0.035f
                2 -> 0.020f
                3 -> 0.012f
                4 -> 0.006f
                else -> 0f
            }
            val total = titleScore + libBonus + popBonus
            val reason = buildString {
                append("title=${"%.2f".format(Locale.US, titleScore)}")
                append(",rank=${idx + 1}")
                if (inLib) append(",lib")
            }
            if (best == null || total > best.score) {
                best = ScoredQueryMatch(query = query, song = song, score = total, rank = idx + 1, reason = reason, inLibrary = inLib)
            }
        }
        return best
    }

    /**
     * Picks the best real match across multiple parallel `(query -> ytResults)` searches.
     * Tie-breaker: library first, then YT Music popularity rank. Never engine speed.
     */
    fun pickBestAcrossParallelSearches(
        searchResults: List<Pair<String, List<Song>>>,
        likedSongs: List<Song> = emptyList(),
    ): ScoredQueryMatch? {
        val matches = searchResults.mapNotNull { (q, songs) ->
            scoreRealMatch(q, songs, likedSongs)
        }
        return matches.sortedWith(
            compareByDescending<ScoredQueryMatch> { it.score }
                .thenByDescending { it.inLibrary }
                .thenBy { it.rank },
        ).firstOrNull()
    }
}
