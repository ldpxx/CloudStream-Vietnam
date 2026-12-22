package recloudstream

/** Structural check only; does not decrypt, fetch, rewrite or log media URLs. */
internal object HlsManifestInspector {
    enum class Kind(val accepted: Boolean) {
        MEDIA(true), VARIANTS(true), LOW_LATENCY(true),
        EMPTY(false), HTML_OR_XML(false), MISSING_HEADER(false),
        MISSING_URI(false), MIXED_PLAYLIST(false), NO_PLAYABLE_ENTRIES(false)
    }

    fun inspect(raw: String): Kind {
        val body = raw.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        if (body.isEmpty()) return Kind.EMPTY
        if (body.startsWith("<")) return Kind.HTML_OR_XML
        val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.firstOrNull() != "#EXTM3U") return Kind.MISSING_HEADER
        var segments = 0
        var variants = 0
        var parts = 0
        var missing = false
        for ((i, line) in lines.withIndex()) {
            when {
                line.startsWith("#EXTINF:") || line.startsWith("#EXT-X-STREAM-INF:") -> {
                    val uri = lines.drop(i + 1).firstOrNull { !it.startsWith("#") || it.startsWith("#EXT") }
                    if (uri == null || uri.startsWith("#")) {
                        missing = true
                    } else if (line.startsWith("#EXTINF:")) {
                        segments++
                    } else {
                        variants++
                    }
                }
                line.startsWith("#EXT-X-PART:") -> {
                    if (Regex("(?:^|,)URI=\"[^\"]+\"").containsMatchIn(line.substringAfter(':'))) parts++
                    else missing = true
                }
            }
        }
        if (variants > 0 && (segments > 0 || parts > 0)) return Kind.MIXED_PLAYLIST
        if (missing) return Kind.MISSING_URI
        return when {
            segments > 0 -> Kind.MEDIA
            variants > 0 -> Kind.VARIANTS
            parts > 0 -> Kind.LOW_LATENCY
            else -> Kind.NO_PLAYABLE_ENTRIES
        }
    }
}
