package recloudstream

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalEncodingApi::class)
class StreamCResolverTest {
    private val embed = "https://embed15.streamc.xyz/watch/example"
    private fun config(json: String) = Base64.Default.encode(json.encodeToByteArray())

    @Test fun ordinaryConfig() {
        assertEquals("https://embed15.streamc.xyz/media/example.m3u8",
            StreamCResolver.resolve(embed, config("""{"sUb":"/media/example"}""")))
    }
    @Test fun alreadyHasExtension() {
        assertEquals("https://embed15.streamc.xyz/media/example.m3u8",
            StreamCResolver.resolve(embed, config("""{"sUb":"/media/example.m3u8"}""")))
    }
    @Test fun missingField() = assertNull(StreamCResolver.resolve(embed, config("""{"other":"test"}""")))
    @Test fun invalidBase64() = assertNull(StreamCResolver.resolve(embed, "!invalid!"))
    @Test fun foreignOrigin() = assertNull(StreamCResolver.resolve(embed, config("""{"sUb":"https://other.invalid/media/a"}""")))
    @Test fun siblingOriginRejected() = assertNull(StreamCResolver.resolve(embed, config("""{"sUb":"https://embed2.streamc.xyz/media/a"}""")))
    @Test fun insecureSource() = assertNull(StreamCResolver.resolve(embed, config("""{"sUb":"http://embed15.streamc.xyz/media/a"}""")))
    @Test fun queryNotCopied() = assertNull(StreamCResolver.resolve(embed, config("""{"sUb":"/media/a?token=example"}""")))
    @Test fun unrelatedHost() = assertFalse(StreamCResolver.supports("https://streamc.xyz.invalid/watch"))
    @Test fun emptyValue() = assertNull(StreamCResolver.resolve(embed, config("""{"sUb":""}""")))
}
