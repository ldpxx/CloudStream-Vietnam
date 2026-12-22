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

class MotChillyProvider(private val selectedServer: Int? = null) : MainAPI() {
    override var name = selectedServer?.let { "MotChilly - Máy chủ $it" } ?: "MotChilly"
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
    // Local Android log only. Never log URL paths, query strings, cookies, tokens,
    // response bodies or exception messages (which can contain private URLs).
    private fun diagnostic(message: String) {
        android.util.Log.i("MotChillyDiag", message)
    }

    private fun hostOnly(url: String): String =
        runCatching { URI(url).host ?: "unknown" }.getOrDefault("unknown")

    private fun mimeOnly(value: String?): String =
        value.orEmpty().substringBefore(';').replace(Regex("[^a-zA-Z0-9/+.\\-]"), "").take(80).ifBlank { "unknown" }

    private fun resultCode(status: Int, challenge: Boolean): String = when {
        challenge -> "CLOUDFLARE_CHALLENGE"
        status == 401 || status == 403 -> "ACCESS_DENIED"
        status == 429 -> "RATE_LIMITED"
        status >= 400 -> "HTTP_ERROR"
        else -> "HTTP_RESPONSE"
    }

    // Only standard, explicitly published HTML5 media elements. Never execute
    // scripts, solve challenges, or import credentials. The separate StreamC
    // adapter reads public serialized player configuration only.
    private fun publicMediaType(url: String, mime: String = ""): ExtractorLinkType? {
        val path = URI(url).path.orEmpty().lowercase()
        val type = mime.substringBefore(';').trim().lowercase()
        return when {
            path.endsWith(".m3u8") || type == "application/vnd.apple.mpegurl" ||
                type == "application/x-mpegurl" || type == "audio/mpegurl" ||
                type == "audio/x-mpegurl" -> ExtractorLinkType.M3U8
            path.endsWith(".mpd") || type == "application/dash+xml" -> ExtractorLinkType.DASH
            path.endsWith(".mp4") || path.endsWith(".webm") ||
                type == "video/mp4" || type == "video/webm" -> ExtractorLinkType.VIDEO
            else -> null
        }
    }

    private suspend fun publicHtmlCandidates(url: String, watchUrl: String, label: String, number: Int): List<ExtractorLink> {
        return try {
            val head = app.head(url, referer = watchUrl, timeout = 5L)
            val headChallenge = head.headers["cf-mitigated"]?.equals("challenge", true) == true
            val headMime = mimeOnly(head.headers["content-type"])
            diagnostic("server=$number phase=embed_head host=" + hostOnly(url) +
                " http=" + head.code + " mime=" + headMime +
                " cf=" + (head.headers["cf-ray"] != null) +
                " result=" + resultCode(head.code, headChallenge))
            if (!head.isSuccessful || headChallenge || headMime != "text/html") return emptyList()

            val response = app.get(url, referer = watchUrl, timeout = 8L)
            val challenge = response.headers["cf-mitigated"]?.equals("challenge", true) == true
            val mime = mimeOnly(response.headers["content-type"])
            diagnostic("server=$number phase=html5 http=" + response.code + " mime=" + mime +
                " cf=" + (response.headers["cf-ray"] != null) +
                " result=" + resultCode(response.code, challenge))
            if (!response.isSuccessful || challenge || mime != "text/html") return emptyList()

            val candidates = response.document.select("video[src], video source[src], " +
                "meta[property=og:video], meta[property=og:video:url], meta[property=og:video:secure_url], " +
                "meta[itemprop=contentUrl], link[itemprop=contentUrl]")
                .mapNotNull { element ->
                    val raw = when (element.tagName()) {
                        "meta" -> element.attr("content")
                        "link" -> element.attr("href")
                        else -> element.attr("src")
                    }.trim()
                    if (raw.isBlank()) return@mapNotNull null
                    val mediaUrl = absolute(raw, url) ?: return@mapNotNull null
                    val type = publicMediaType(mediaUrl, element.attr("type")) ?: return@mapNotNull null
                    mediaUrl to type
                }.distinctBy { it.first }.take(3)
            diagnostic("server=$number phase=html5 candidates=" + candidates.size)
            val links = mutableListOf<ExtractorLink>()
            for ((mediaUrl, type) in candidates) {
                links.add(newExtractorLink(name, "$label · HTML5", mediaUrl, type) { referer = url })
            }
            if (StreamCResolver.supports(url)) {
                val streamc = response.document.select("[data-obf]").take(3)
                    .mapNotNull { StreamCResolver.resolve(url, it.attr("data-obf")) }
                    .distinct().filter { mediaUrl -> candidates.none { it.first == mediaUrl } }
                diagnostic("server=$number phase=streamc_config candidates=" + streamc.size)
                for (mediaUrl in streamc) {
                    links.add(newExtractorLink(name, "$label · StreamC", mediaUrl, ExtractorLinkType.M3U8) { referer = url })
                }
            }
            links
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            diagnostic("server=$number phase=html5 result=REQUEST_FAILED kind=" + e.javaClass.simpleName)
            emptyList()
        }
    }

    /** Validate direct manifests without changing access controls or credentials. */
    private suspend fun isPlayableManifest(link: ExtractorLink, number: Int): Boolean {
        if (absolute(link.url) == null) {
            diagnostic("server=$number phase=manifest result=UNSUPPORTED_URL")
            return false
        }
        if (link.type == ExtractorLinkType.VIDEO) {
            return try {
                val response = app.head(link.url, headers = link.getAllHeaders(), timeout = 5L)
                val challenge = response.headers["cf-mitigated"]?.equals("challenge", true) == true
                val mime = mimeOnly(response.headers["content-type"])
                val valid = response.isSuccessful && !challenge &&
                    (mime.startsWith("video/") || mime == "application/octet-stream")
                diagnostic("server=$number phase=media http=" + response.code + " mime=" + mime +
                    " cf=" + (response.headers["cf-ray"] != null) +
                    " result=" + (if (challenge || !response.isSuccessful) resultCode(response.code, challenge)
                        else if (valid) "VIDEO_HEADERS_VALID" else "VIDEO_HEADERS_INVALID"))
                valid
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                diagnostic("server=$number phase=media result=REQUEST_FAILED kind=" + e.javaClass.simpleName)
                false
            }
        }
        if (link.type != ExtractorLinkType.M3U8 && link.type != ExtractorLinkType.DASH) {
            diagnostic("server=$number phase=media type=" + link.type.name + " result=UNSUPPORTED_TYPE")
            return false
        }
        return try {
            val response = app.get(link.url, headers = link.getAllHeaders(), timeout = 8L)
            val body = response.text.trimStart('\uFEFF', ' ', '\r', '\n', '\t')
            val challenge = response.headers["cf-mitigated"]?.equals("challenge", true) == true
            val mime = mimeOnly(response.headers["content-type"])
            val hls = if (response.isSuccessful && !challenge && link.type == ExtractorLinkType.M3U8) {
                HlsManifestInspector.inspect(body)
            } else null
            if (hls != null) diagnostic("server=$number phase=hls_parse kind=" + hls.name)
            val valid = response.isSuccessful && !challenge && when (link.type) {
                ExtractorLinkType.M3U8 -> hls?.accepted == true
                ExtractorLinkType.DASH -> Regex("""<(?:[a-zA-Z_][\w.-]*:)?MPD(?:\s|>)""").containsMatchIn(body)
                else -> false
            }
            val result = when {
                challenge || !response.isSuccessful -> resultCode(response.code, challenge)
                valid -> "MANIFEST_VALID"
                else -> "MANIFEST_INVALID"
            }
            diagnostic("server=$number phase=manifest host=" + hostOnly(link.url) +
                " type=" + link.type.name + " http=" + response.code + " mime=" + mime +
                " cf=" + (response.headers["cf-ray"] != null) + " result=" + result)
            valid
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            diagnostic("server=$number phase=manifest result=REQUEST_FAILED kind=" + e.javaClass.simpleName)
            false
        }
    }

    override suspend fun loadLinks(data: String, isCasting: Boolean, subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit): Boolean {
        diagnostic("version=7 phase=start selected=" + (selectedServer?.toString() ?: "auto"))
        val watchUrl = own(data, episodePath) ?: run {
            diagnostic("phase=watch result=INVALID_WATCH_URL")
            return false
        }
        val page = try { app.get(watchUrl, timeout = 10L) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            diagnostic("phase=watch result=REQUEST_FAILED kind=" + e.javaClass.simpleName)
            return false
        }
        val challenge = page.headers["cf-mitigated"]?.equals("challenge", true) == true
        diagnostic("phase=watch http=" + page.code + " mime=" + mimeOnly(page.headers["content-type"]) +
            " cf=" + (page.headers["cf-ray"] != null) + " result=" + resultCode(page.code, challenge))
        if (!page.isSuccessful || challenge) return false
        val doc = page.document
        val servers = doc.select("a.streaming-server[data-link]").distinctBy { it.attr("data-link") }
        diagnostic("phase=watch servers=" + servers.size)
        if (selectedServer != null && selectedServer !in 1..servers.size) {
            diagnostic("phase=end accepted=0 result=SELECTED_SERVER_UNAVAILABLE")
            return false
        }
        var found = false
        var accepted = 0
        for ((index, server) in servers.withIndex()) {
            val number = index + 1
            if (selectedServer != null && number != selectedServer) continue
            val raw = server.attr("data-link")
            val link = absolute(raw, watchUrl)
            if (link == null) {
                diagnostic("server=$number phase=source result=INSECURE_OR_INVALID_URL")
                continue
            }
            val serverTitle = server.text().trim().take(80)
            val label = "Máy chủ $number" + if (serverTitle.isBlank()) "" else " · $serverTitle"
            val directType = publicMediaType(link)
            diagnostic("server=$number phase=source host=" + hostOnly(link))
            try {
                when {
                    directType != null -> {
                        val candidate = newExtractorLink(name, label, link, directType) { referer = watchUrl }
                        if (isPlayableManifest(candidate, number)) { callback(candidate); found = true; accepted++ }
                    }
                    server.attr("data-type").equals("embed", true) -> {
                        val candidates = java.util.Collections.synchronizedList(mutableListOf<ExtractorLink>())
                        val handled = loadExtractor(link, watchUrl, subtitleCallback) { result -> candidates.add(result) }
                        diagnostic("server=$number phase=extractor handled=$handled candidates=" + candidates.size)
                        val before = accepted
                        for (candidate in candidates.toList().distinctBy { it.url }) {
                            if (isPlayableManifest(candidate, number)) {
                                // Preserve extractor identity and playback metadata. Only relabel plain links;
                                // specialized link subclasses may carry additional metadata.
                                val named = if (candidate.javaClass == ExtractorLink::class.java) {
                                    newExtractorLink(candidate.source, "$label · ${candidate.name}", candidate.url, candidate.type) {
                                        referer = candidate.referer
                                        quality = candidate.quality
                                        headers = candidate.headers
                                        extractorData = candidate.extractorData
                                        audioTracks = candidate.audioTracks
                                    }
                                } else candidate
                                callback(named); found = true; accepted++
                            }
                        }
                        if (accepted == before) {
                            for (candidate in publicHtmlCandidates(link, watchUrl, label, number)) {
                                if (isPlayableManifest(candidate, number)) {
                                    callback(candidate); found = true; accepted++
                                }
                            }
                        }
                    }
                    else -> diagnostic("server=$number phase=source result=UNSUPPORTED_TYPE")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                diagnostic("server=$number phase=source result=FAILED kind=" + e.javaClass.simpleName)
            }
        }
        diagnostic("phase=end accepted=$accepted result=" + if (found) "LINKS_AVAILABLE" else "NO_COMPATIBLE_LINKS")
        return found
    }
}
