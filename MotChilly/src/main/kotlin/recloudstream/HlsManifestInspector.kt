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
        var pending = 0 // 1 = media segment, 2 = variant
        for (line in lines.drop(1)) {
            when {
                line.startsWith("#EXTINF:") || line.startsWith("#EXT-X-STREAM-INF:") -> {
                    if (pending != 0) missing = true
                    pending = if (line.startsWith("#EXTINF:")) 1 else 2
                }
                line.startsWith("#EXT-X-PART:") -> {
                    if (Regex("(?:^|,)URI=\"[^\"]+\"").containsMatchIn(line.substringAfter(':'))) parts++
                    else missing = true
                }
                !line.startsWith("#") -> {
                    if (pending == 1) segments++
                    if (pending == 2) variants++
                    pending = 0
                }
            }
        }
        if (pending != 0) missing = true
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
