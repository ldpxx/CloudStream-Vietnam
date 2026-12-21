package recloudstream

import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin

@CloudstreamPlugin
class OpenMediaPlugin : BasePlugin() {
    override fun load() {
        registerMainAPI(OpenMediaProvider())
    }
}
