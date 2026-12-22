version = 7
cloudstream {
    description = "MotChilly v7 test: StreamC public player configuration adapter, validated HLS."
    authors = listOf("CloudStream Vietnam", "Phisher98 (architecture reference)")
    status = 3
    tvTypes = listOf("Movie", "TvSeries")
    isCrossPlatform = false
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
