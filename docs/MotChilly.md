# MotChilly beta

HTML observed on 2026-12-22. Catalog: a.myui-vodlist__thumb[title][href], CSS poster; categories and page query. Search: /?search=...&submit=. Details: h1.title, h6, .sketch.content; episodes: a.btn[href*='/tap-'][title]. Servers: a.streaming-server[data-link].

CI verifies the build and publication, not playback. On Android TV check six rows, search, movie metadata, a series episode list, and playback of authorized media. Unsupported/insecure embed servers return no links. No access-control or DRM bypass. Only HTTPS sources. No embedded media assets, tokens, or credentials in this repo.

## Build 2: manifest validation
HLS and DASH candidates are checked with the original link headers, 8 s timeout and normal HTTP status/content validation. Invalid manifests are omitted, remaining supported candidates are tried. This does not support newly incompatible embed hosts and does not bypass access restrictions. Device playback still requires confirmation.

## Build 3: local diagnostics
Every playback attempt logs status to Android Logcat tag `MotChillyDiag`. Watch-page and manifest response code, media type, CF presence, challenge indicator, extractor match and candidate count, and accepted total. Unmatched embeds receive at most one ordinary HTTPS HEAD request; HEAD can differ from GET. No access-control bypass. No raw URL path, query, token, cookie, or response body is logged by this diagnostic code. No log upload. Retrieve with `adb logcat -d -s MotChillyDiag:I` after reproducing; share only lines tagged MotChillyDiag. CloudStream may still show its standard no-links dialog.

## Build 4: server selection
Select MotChilly (automatic, tries all detected servers) or MotChilly - Máy chủ 1 through 4 in the CloudStream provider picker before searching/opening a film. Manual choices refer to the current episode's website order and do not fall back to other servers. The same catalog appears under each provider. Normal validated links show the website server label where possible; unsupported links remain excluded. No change to access controls or extractor support. Logcat now reports selected=auto or a server number. Device playback is not verified by the build.

## Build 5: standard public HTML5 media
Direct HTTPS MP4/WebM, HLS and DASH are recognized. Direct video candidates are checked using one HEAD request and a video or binary content type; a provider that disallows HEAD may be omitted. When an existing embed extractor returns no accepted link, the plugin checks ordinary HEAD then, only for successful HTML, one GET of that same embed. It accepts up to three explicit video[src] or video source[src] elements with recognized types, and validates each normally. No JavaScript execution, hidden URL decoding, challenge solving, credential copying, or access-control changes. This fallback only works when providers publish standard HTML5 URLs; dynamically generated or restricted players remain unsupported. Logcat records phase=html5 and candidate count. Build success does not prove device playback.
