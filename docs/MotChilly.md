# MotChilly beta

HTML observed on 2026-12-22. Catalog: a.myui-vodlist__thumb[title][href], CSS poster; categories and page query. Search: /?search=...&submit=. Details: h1.title, h6, .sketch.content; episodes: a.btn[href*='/tap-'][title]. Servers: a.streaming-server[data-link].

CI verifies the build and publication, not playback. On Android TV check six rows, search, movie metadata, a series episode list, and playback of authorized media. Unsupported/insecure embed servers return no links. No access-control or DRM bypass. Only HTTPS sources. No embedded media assets, tokens, or credentials in this repo.

## Build 2: manifest validation
HLS and DASH candidates are checked with the original link headers, 8 s timeout and normal HTTP status/content validation. Invalid manifests are omitted, remaining supported candidates are tried. This does not support newly incompatible embed hosts and does not bypass access restrictions. Device playback still requires confirmation.
