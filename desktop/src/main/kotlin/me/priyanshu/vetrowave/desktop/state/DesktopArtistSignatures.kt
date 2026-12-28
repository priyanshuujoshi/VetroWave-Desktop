package me.priyanshu.vetrowave.desktop.state

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.music.bitchord.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.util.Locale
import javax.imageio.ImageIO
import kotlin.math.roundToInt

data class DesktopArtistSignature(
    val imageUrl: String,
    val aspect: Float = 3f,
    val format: String = "",
    val bitmap: ImageBitmap? = null,
)

/**
 * Desktop client for the artist-signature API
 * (default: https://artistsignature.velixir.run/).
 * Downloads raster PNG/WEBP with a proper Wikimedia-compatible User-Agent
 * and applies white-to-alpha ink conversion (matching mobile SignatureInk.kt).
 */
object DesktopArtistSignatureRepository {
    const val DEFAULT_BASE_URL = "https://artistsignature.velixir.run/"
    private const val USER_AGENT = "VetroWaveDesktop/2.1.0 (https://github.com/priyanshuujoshi/VetroWave-Desktop)"
    private const val CACHE_SIZE = 64
    private const val PAPER_LUMINANCE = 0.92f
    private const val SCAN_WHITE_FRACTION = 0.55f

    private class Entry(val signature: DesktopArtistSignature?)

    private val cache = object : LinkedHashMap<String, Entry>(CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>) =
            size > CACHE_SIZE
    }

    private fun normalizeBase(raw: String): String =
        raw.trim().trimEnd('/').take(500)

    private fun isValidBase(base: String): Boolean =
        base.startsWith("http://") || base.startsWith("https://")

    fun clear() {
        synchronized(cache) { cache.clear() }
    }

    suspend fun signatureFor(artistName: String, baseUrl: String, darkInk: Boolean = false): DesktopArtistSignature? {
        val base = normalizeBase(baseUrl)
        val normArtist = artistName.trim().lowercase(Locale.ROOT)
        if (normArtist.isEmpty() || !isValidBase(base)) return null
        val key = "$base\n$normArtist\n$darkInk"
        synchronized(cache) { cache[key] }?.let { return it.signature }

        val entry = withContext(Dispatchers.IO) {
            runCatching {
                val url = "$base/v1/signatures?artist=${URLEncoder.encode(artistName.trim(), "UTF-8")}"
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()
                val candidates = Http.client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    parseCandidates(resp.body.string(), base)
                }
                for (cand in candidates) {
                    val bmp = downloadAndConvertInk(cand.imageUrl, darkInk)
                    if (bmp != null) {
                        return@runCatching Entry(cand.copy(bitmap = bmp))
                    }
                }
                Entry(null)
            }.getOrNull()
        } ?: return null
        synchronized(cache) { cache[key] = entry }
        return entry.signature
    }

    private fun parseCandidates(body: String, base: String): List<DesktopArtistSignature> {
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val arr = root["signatures"]?.jsonArray ?: return emptyList()
        val list = mutableListOf<Pair<Int, DesktopArtistSignature>>()
        for (el in arr) {
            val obj = runCatching { el.jsonObject }.getOrNull() ?: continue
            val assetObj = runCatching { obj["asset"]?.jsonObject }.getOrNull()
            val rawUrl = assetObj?.get("url")?.jsonPrimitive?.contentOrNull
                ?: obj["asset"]?.jsonPrimitive?.contentOrNull
                ?: obj["url"]?.jsonPrimitive?.contentOrNull
                ?: obj["original_url"]?.jsonPrimitive?.contentOrNull
                ?: continue
            val resolvedUrl = when {
                rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                rawUrl.startsWith("/") -> "$base$rawUrl"
                else -> "$base/$rawUrl"
            }
            val format = (assetObj?.get("format")?.jsonPrimitive?.contentOrNull
                ?: obj["format"]?.jsonPrimitive?.contentOrNull
                ?: resolvedUrl.substringBefore('?').substringAfterLast('.', ""))
                .lowercase(Locale.ROOT)
            // Only pick raster formats ImageIO can decode on desktop JVM (SVG requires external decoder).
            if (format == "svg") continue
            val w = assetObj?.get("width")?.jsonPrimitive?.doubleOrNull
                ?: obj["width"]?.jsonPrimitive?.doubleOrNull
            val h = assetObj?.get("height")?.jsonPrimitive?.doubleOrNull
                ?: obj["height"]?.jsonPrimitive?.doubleOrNull
            val aspect = if (w != null && h != null && h > 0.0) (w / h).toFloat().coerceIn(0.6f, 8f) else 2.5f
            var score = 0
            if (format == "png") score += 20
            if (aspect >= 1.4f) score += 10
            val lic = runCatching { obj["license"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull }.getOrNull()
            if (lic.equals("known", ignoreCase = true) || lic.equals("pd", ignoreCase = true) || lic.equals("cc0", ignoreCase = true)) {
                score += 15
            }
            list += score to DesktopArtistSignature(resolvedUrl, aspect, format)
        }
        return list.sortedByDescending { it.first }.map { it.second }
    }

    private fun downloadAndConvertInk(url: String, darkInk: Boolean): ImageBitmap? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val bytes = runCatching {
            Http.client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body.bytes()
            }
        }.getOrNull() ?: return null

        val src = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull() ?: return null
        val w = src.width
        val h = src.height
        if (w <= 0 || h <= 0) return null

        val argb = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = argb.createGraphics()
        g.drawImage(src, 0, 0, null)
        g.dispose()

        val pixels = IntArray(w * h)
        argb.getRGB(0, 0, w, h, pixels, 0, w)

        var paper = 0
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            if (a < 20 || luminance(px) >= PAPER_LUMINANCE) paper++
        }
        val targetRgb = if (darkInk) 0x00141416 else 0x00FFFFFF
        if (paper.toFloat() / pixels.size >= SCAN_WHITE_FRACTION) {
            for (i in pixels.indices) {
                val px = pixels[i]
                val inAlpha = ((px ushr 24) and 0xFF) / 255f
                if (inAlpha <= 0f) {
                    pixels[i] = 0
                    continue
                }
                val darkness = 1f - luminance(px)
                if (darkness <= 0.04f) {
                    pixels[i] = 0
                } else {
                    val outAlpha = (darkness * inAlpha * 255f).roundToInt().coerceIn(0, 255)
                    pixels[i] = (outAlpha shl 24) or targetRgb
                }
            }
            argb.setRGB(0, 0, w, h, pixels, 0, w)
        }
        return runCatching { argb.toComposeImageBitmap() }.getOrNull()
    }

    private fun luminance(px: Int): Float {
        val r = ((px ushr 16) and 0xFF) / 255f
        val g = ((px ushr 8) and 0xFF) / 255f
        val b = (px and 0xFF) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }
}
