package recloudstream
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.newExtractorLink
import java.util.concurrent.CancellationException
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.net.URLEncoder

class MotChillyProvider : MainAPI() {
    override var name = "MotChilly"
    override var mainUrl = "https://motchilly.shop"
    override var lang = "vi"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Movie, TvType.TvSeries)
    private val sections = linkedMapOf(
        "/danh-sach/phim-moi" to "Phim mới cập nhật",
        "/danh-sach/phim-bo" to "Phim bộ",
        "/danh-sach/phim-le" to "Phim lẻ",
        "/danh-sach/phim-thuyet-minh" to "Phim thuyết minh",
        "/danh-sach/phim-chieu-rap" to "Phim chiếu rạp",
        "/the-loai/hoat-hinh" to "Hoạt hình"
    )
    override val mainPage = mainPageOf(*sections.toList().toTypedArray())
    private val filmPath = Regex("^/phim/[a-zA-Z0-9-]+/?$")
    private val episodePath = Regex("^/phim/[a-zA-Z0-9-]+/tap-[a-zA-Z0-9-]+/?$")
    private val cssUrl = Regex("""url\(\s*['"]?([^'")]+)['"]?\s*\)""", RegexOption.IGNORE_CASE)
    private val seriesStatus = Regex("""\bTập\s+\d+|\(\d+\s*/\s*\d+\)""", RegexOption.IGNORE_CASE)
    private fun absolute(value: String, base: String = mainUrl): String? = runCatching {
        URI(base).resolve(value.trim()).takeIf {
            it.scheme.equals("https", true) && !it.host.isNullOrBlank() && it.userInfo == null
        }?.toString()
    }.getOrNull()
    private fun own(value: String, path: Regex): String? {
        val url = absolute(value) ?: return null
        val uri = URI(url)
        return url.takeIf { uri.host.equals(URI(mainUrl).host, true) &&
            (uri.port == -1 || uri.port == 443) && path.matches(uri.path.orEmpty()) &&
            uri.rawQuery == null && uri.rawFragment == null }
    }
    private fun poster(element: Element): String? {
        val raw = cssUrl.find(element.attr("style"))?.groupValues?.get(1)
            ?: element.selectFirst("img")?.let { it.attr("data-src").ifBlank { it.attr("src") } }
        return raw?.takeIf(String::isNotBlank)?.let { absolute(it) }
    }
    private fun cards(doc: Document, forceSeries: Boolean = false): List<SearchResponse> {
        return doc.select("a.myui-vodlist__thumb[title][href]").mapNotNull { card ->
            val url = own(card.attr("href"), filmPath) ?: return@mapNotNull null
            val title = card.attr("title").trim().takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val status = card.selectFirst(".pic-tag")?.text().orEmpty()
            if (status.contains("Sắp chiếu", true)) return@mapNotNull null
            val image = poster(card)
            if (forceSeries || seriesStatus.containsMatchIn(status)) {
                newTvSeriesSearchResponse(title, url, TvType.TvSeries) { posterUrl = image }
            } else {
                newMovieSearchResponse(title, url, TvType.Movie) { posterUrl = image }
            }
        }.distinctBy { it.url }
    }
    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val path = request.data
        if (path !in sections) return newHomePageResponse(request.name, emptyList(), false)
        val p = page.coerceAtLeast(1)
        val doc = app.get("$mainUrl$path?page=$p").document
        val items = cards(doc, path == "/danh-sach/phim-bo")
        return newHomePageResponse(request, items, doc.selectFirst("a[rel=next][href]") != null && items.isNotEmpty())
    }
    override suspend fun search(query: String, page: Int): SearchResponseList? {
        val q = query.trim()
        if (q.isEmpty()) return emptyList<SearchResponse>().toNewSearchResponseList(false)
        val encoded = URLEncoder.encode(q, "UTF-8")
        val p = page.coerceAtLeast(1)
        val doc = app.get("$mainUrl/?search=$encoded&submit=&page=$p").document
        val items = cards(doc)
        return items.toNewSearchResponseList(doc.selectFirst("a[rel=next][href]") != null && items.isNotEmpty())
    }
    private fun field(doc: Document, label: String): String? =
        doc.select("h6").firstOrNull { it.text().startsWith("$label:", true) }
            ?.text()?.substringAfter(':')?.trim()?.takeIf(String::isNotEmpty)
    override suspend fun load(url: String): LoadResponse? {
        val filmUrl = own(url, filmPath) ?: return null
        val doc = app.get(filmUrl).document
        val heading = doc.selectFirst("h1.title")?.text()?.takeIf(String::isNotBlank) ?: return null
        val watch = doc.selectFirst("a[title^='Xem phim'][href]")
        val title = watch?.attr("title")?.removePrefix("Xem phim ")?.trim()?.takeIf(String::isNotBlank) ?: heading
        val watchUrl = watch?.attr("href")?.let { own(it, episodePath) } ?: return null
        val img = doc.selectFirst("img[itemprop=image]")?.attr("src")?.let { absolute(it, filmUrl) }
        val summary = doc.selectFirst(".sketch.content")?.text()?.takeIf(String::isNotBlank)
        val release = doc.selectFirst("h2.title2")?.text()?.let { Regex("""\b(?:19|20)\d{2}\b""").find(it)?.value?.toIntOrNull() }
        val genres = field(doc, "Thể loại")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
        val length = field(doc, "Thời lượng")?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
        val count = field(doc, "Số tập")?.let { Regex("""\d+""").find(it)?.value?.toIntOrNull() }
        val isSeries = (count ?: 0) > 1 || field(doc, "Thời lượng")?.contains("/tập", true) == true
        if (!isSeries) {
            return newMovieLoadResponse(title, filmUrl, TvType.Movie, watchUrl) {
                posterUrl = img; plot = summary; year = release; tags = genres; duration = length
            }
        }
        val docWatch = app.get(watchUrl).document
        val filmPrefix = filmUrl.trimEnd('/') + "/"
        val episodes = docWatch.select("a.btn[href*='/tap-'][title]").mapNotNull { a ->
            val epUrl = own(a.attr("href"), episodePath)?.takeIf { it.startsWith(filmPrefix) } ?: return@mapNotNull null
            val epLabel = a.attr("title").trim().ifBlank { a.text().trim() }
            newEpisode(epUrl) { name = "Tập $epLabel"; episode = epLabel.toIntOrNull() }
        }.distinctBy { it.data }.sortedBy { it.episode ?: Int.MAX_VALUE }
        if (episodes.isEmpty()) return null
        return newTvSeriesLoadResponse(title, filmUrl, TvType.TvSeries, episodes) {
            posterUrl = img; plot = summary; year = release; tags = genres
        }
    }
    /**
     * Only accept manifest links whose normal HTTP response is a real manifest.
     * Do not bypass authentication, DRM, challenges or other access restrictions.
     */
    private suspend fun isPlayableManifest(link: ExtractorLink): Boolean {
        if (absolute(link.url) == null) return false
        if (link.type != ExtractorLinkType.M3U8 && link.type != ExtractorLinkType.DASH) return true
        return try {
            val response = app.get(link.url, headers = link.getAllHeaders(), timeout = 8L)
            val body = response.text.trimStart('\uFEFF', ' ', '\r', '\n', '\t')
            if (!response.isSuccessful) return false
            when (link.type) {
                ExtractorLinkType.M3U8 ->
                    body.lineSequence().firstOrNull()?.trim() == "#EXTM3U" &&
                    body.lineSequence().any { it.startsWith("#EXTINF:") || it.startsWith("#EXT-X-STREAM-INF:") || it.startsWith("#EXT-X-PART:") }
                ExtractorLinkType.DASH -> Regex("""<(?:[a-zA-Z_][\w.-]*:)?MPD(?:\s|>)""").containsMatchIn(body)
                else -> false
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { false }
    }

    override suspend fun loadLinks(data: String, isCasting: Boolean, subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit): Boolean {
        val watchUrl = own(data, episodePath) ?: return false
        val doc = app.get(watchUrl).document
        var found = false
        for ((index, server) in doc.select("a.streaming-server[data-link]").distinctBy { it.attr("data-link") }.withIndex()) {
            val link = absolute(server.attr("data-link"), watchUrl) ?: continue
            val label = server.text().trim().ifBlank { "Server " + (index + 1) }
            val path = URI(link).path.orEmpty().lowercase()
            try {
                when {
                    path.endsWith(".m3u8") || path.endsWith(".mp4") -> {
                        val candidate = newExtractorLink(name, label, link, if (path.endsWith(".m3u8")) ExtractorLinkType.M3U8 else ExtractorLinkType.VIDEO) { referer = watchUrl }
                        if (isPlayableManifest(candidate)) { callback(candidate); found = true }
                    }
                    server.attr("data-type").equals("embed", true) -> {
                        // Use only existing supported extractors. No authentication or protection bypass.
                        val candidates = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
                        loadExtractor(link, watchUrl, subtitleCallback) { result -> candidates.add(result) }
                        for (candidate in candidates.toList().distinctBy { it.url }) {
                            if (isPlayableManifest(candidate)) { callback(candidate); found = true }
                        }
                    }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Unsupported source: continue other options. */ }
        }
        return found
    }
}
