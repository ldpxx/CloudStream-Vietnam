package recloudstream

import java.net.URI
import org.json.JSONObject
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Reads the StreamC player's publicly delivered configuration serialization.
 * Base64 is an encoding, not an authentication mechanism. Only plain HTTPS
 * same-origin media paths are supported; no credentials, challenges or
 * private/encrypted transport protocols are processed here.
 */
internal object StreamCResolver {
    fun supports(url: String): Boolean = runCatching {
        val uri = URI(url)
        val host = uri.host?.lowercase() ?: return false
        uri.scheme.equals("https", true) && uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            (host == "streamc.xyz" || host.endsWith(".streamc.xyz"))
    }.getOrDefault(false)

    @OptIn(ExperimentalEncodingApi::class)
    fun resolve(embedUrl: String, encoded: String): String? = runCatching {
        if (!supports(embedUrl) || encoded.length !in 1..16384) return null
        val json = JSONObject(Base64.Default.decode(encoded.trim()).decodeToString())
        val raw = json.optString("sUb").trim()
        if (raw.isBlank() || raw.length > 2048 || raw.any { it.isWhitespace() || it.isISOControl() }) return null
        val base = URI(embedUrl)
        val path = URI(raw)
        if (path.rawQuery != null || path.rawFragment != null || path.userInfo != null) return null
        val media = base.resolve(if (path.path.orEmpty().endsWith(".m3u8", true)) raw else "$raw.m3u8").normalize()
        if (!supports(media.toString()) || !media.host.equals(base.host, true) ||
            media.rawQuery != null || media.rawFragment != null ||
            !media.path.orEmpty().endsWith(".m3u8", true)) return null
        media.toString()
    }.getOrNull()
}
