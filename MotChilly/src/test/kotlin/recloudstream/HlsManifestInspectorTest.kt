package recloudstream

import org.junit.Assert.assertEquals
import org.junit.Test

class HlsManifestInspectorTest {
    private fun check(expected: HlsManifestInspector.Kind, body: String) {
        assertEquals(expected, HlsManifestInspector.inspect(body))
    }

    @Test fun media() = check(HlsManifestInspector.Kind.MEDIA, "#EXTM3U\n#EXT-X-TARGETDURATION:6\n#EXTINF:6,\nsegment.ts\n#EXT-X-ENDLIST")
    @Test fun variants() = check(HlsManifestInspector.Kind.VARIANTS, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000000\nvariant.m3u8")
    @Test fun whitespaceAndBom() = check(HlsManifestInspector.Kind.MEDIA, "\uFEFF#EXTM3U\r\n  #EXTINF:6,\r\n  segment.ts")
    @Test fun legitimateLowLatency() = check(HlsManifestInspector.Kind.LOW_LATENCY, "#EXTM3U\n#EXT-X-PART:DURATION=0.5,URI=\"part.m4s\"")
    @Test fun htmlIsNotPlaylist() = check(HlsManifestInspector.Kind.HTML_OR_XML, "<html>Access denied</html>")
    @Test fun arbitraryBodyIsNotPlaylist() = check(HlsManifestInspector.Kind.MISSING_HEADER, "not a playlist")
    @Test fun missingVariantUri() = check(HlsManifestInspector.Kind.MISSING_URI, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000000")
    @Test fun missingSegmentUri() = check(HlsManifestInspector.Kind.MISSING_URI, "#EXTM3U\n#EXTINF:6,\n#EXT-X-ENDLIST")
    @Test fun missingPartUri() = check(HlsManifestInspector.Kind.MISSING_URI, "#EXTM3U\n#EXT-X-PART:DURATION=0.5")
    @Test fun mixedPlaylistRejected() = check(HlsManifestInspector.Kind.MIXED_PLAYLIST, "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000\nvariant.m3u8\n#EXTINF:6,\nsegment.ts")
    @Test fun emptyPlaylist() = check(HlsManifestInspector.Kind.NO_PLAYABLE_ENTRIES, "#EXTM3U\n#EXT-X-ENDLIST")
    @Test fun mediaWithByteRange() = check(HlsManifestInspector.Kind.MEDIA, "#EXTM3U\n#EXTINF:6,\n#EXT-X-BYTERANGE:200@0\nsegment.ts")
    @Test fun emptyBody() = check(HlsManifestInspector.Kind.EMPTY, "")
}
