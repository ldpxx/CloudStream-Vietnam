package recloudstream

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.newExtractorLink

class OpenMediaProvider : MainAPI() {
    override var name = "Open Media Demo"
    override var mainUrl = "https://mirrors.mit.edu/kodi/demo-files/BBB"
    override var lang = "vi"
    override val hasMainPage = true
    override val supportedTypes = setOf(TvType.Movie)
    private val title = "Big Buck Bunny"
    private val id = "big-buck-bunny"
    private val details = "https://creativecommons.org/2008/06/13/big-buck-bunny-beautiful-cc-licensed-3d-short/"
    private val stream = "$mainUrl/bbb_sunflower_1080p_30fps_normal.mp4"

    private fun movie() = newMovieSearchResponse(title, details, TvType.Movie) { }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse =
        newHomePageResponse(listOf(HomePageList("Phim thử nghiệm giấy phép mở", if (page == 1) listOf(movie()) else emptyList())), false)

    override suspend fun search(query: String, page: Int): SearchResponseList? =
        (if (page == 1 && title.contains(query.trim(), ignoreCase = true)) listOf(movie()) else emptyList()).toNewSearchResponseList()

    override suspend fun load(url: String): LoadResponse? {
        if (url.trimEnd('/') != details.trimEnd('/')) return null
        return newMovieLoadResponse(title, details, TvType.Movie, id) {
            year = 2008
            plot = "Phim hoạt hình ngắn của Blender Foundation. Giấy phép CC BY 3.0; dùng làm video mẫu kiểm thử."
        }
    }

    override suspend fun loadLinks(data: String, isCasting: Boolean, subtitleCallback: (SubtitleFile) -> Unit, callback: (ExtractorLink) -> Unit): Boolean {
        if (data != id) return false
        callback(newExtractorLink(name, "Big Buck Bunny • CC BY 3.0", stream) {
            quality = Qualities.P1080.value
            referer = ""
        })
        return true
    }
}
