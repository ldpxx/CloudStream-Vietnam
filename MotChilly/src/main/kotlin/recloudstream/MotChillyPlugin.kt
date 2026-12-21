package recloudstream
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.CloudstreamPlugin
@CloudstreamPlugin
class MotChillyPlugin : BasePlugin() {
    override fun load() {
        registerMainAPI(MotChillyProvider())
        for (number in 1..4) registerMainAPI(MotChillyProvider(number))
    }
}
