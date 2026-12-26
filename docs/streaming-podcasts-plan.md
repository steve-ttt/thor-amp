# Streaming Radio & Podcasts — Implementation Plan

**Status:** S1–S4 implemented — shipped as **v1.2.1**.
**Branch:** `feature/streaming-and-podcasts`
**Base:** `main` @ `61231d7` (v1.1.3, versionCode 5)
**Mockup:** `docs/mockups/streaming-podcasts-ui.svg` / `.png`

---

## 1. Product decision

Thor-Amp is moving from **one offline-only build** to **one online-capable build**:

- **Drop:** the "zero network / 100% offline" claim.
- **Keep:** no telemetry, no analytics, no ads, no trackers, no background phone-home.
- **Network is user-initiated:** connections happen only when the user adds a stream / podcast feed or presses play on a network item. No automatic background refresh unless explicitly enabled.

This is a deliberate identity change, not just a feature. README, About/Privacy dialog, tests and Gradle privacy gates all need to be updated together.

### What the privacy promise becomes

> **No telemetry. No analytics. No ads.** Thor-Amp only uses the network for radio streams, podcast feeds and episode downloads that you add yourself. Nothing about your listening is sent anywhere.

---

## 2. Scope

### In scope

1. **Radio / stream URLs**
   - Paste a stream URL (`https://…/stream.pls`, `.m3u`, `.m3u8`, or a direct MP3/AAC/OGG URL).
   - Resolve PLS / M3U / M3U8 playlists server-side-of-the-app (in-app HTTP fetch).
   - Play HTTP/HTTPS progressive streams, HLS (`.m3u8`) and optional DASH.
   - LIVE UI: no seek, `LIVE` instead of duration, reconnect/retry states.
   - Now-playing metadata via ICY/Shoutcast tags where available.
   - Persist stations; reconnect on app restart.

2. **Podcast RSS**
   - Add an RSS feed URL.
   - Parse RSS 2.0 + iTunes namespace: title, author, artwork, episodes, enclosures, duration, published date, description.
   - Episode list ordered newest-first, with played/unplayed and download state.
   - Manual refresh forces a full fetch; background auto-refresh uses ETag / Last-Modified.
   - Optional: download episodes for offline playback (S4).

3. **UI**
   - `ADD` menu entries: **ADD STREAM URL…** and **ADD PODCAST RSS…**.
   - Add-stream dialog with URL, resolve preview and Wi-Fi-only option.
   - Add-podcast dialog with feed preview.
   - Playlist source filter: `ALL / LOCAL / RADIO / PODCASTS`.
   - Mixed playlist rows with `LOCAL`, `RADIO`, `PODCAST` badges.
   - LIVE main-deck state.
   - Updated About/Privacy copy and audit.

### Out of scope (for now)

- Searching/browsing a radio directory or podcast directory (user supplies URLs).
- Spotify/Apple/YouTube integrations or account logins.
- Cloud sync, recommendations, analytics.
- DRM-protected streams.
- Video podcasts.

---

## 3. Permissions, manifest and privacy gates

### Manifest

Add:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

Remove the `tools:node="remove"` entries for `INTERNET` and `ACCESS_NETWORK_STATE`.

Keep forbidden (still removed / never added):

- `RECORD_AUDIO`
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`
- `com.google.android.gms.permission.AD_ID`
- Any telemetry/analytics permissions pulled in transitively

### Network security

Default to **HTTPS only**:

- `android:usesCleartextTraffic="false"`
- `res/xml/network_security_config.xml` with `cleartextTrafficPermitted="false"`.

Some legacy radio streams are HTTP-only. Decision requested: keep HTTPS-only in v1 (recommended), or add an explicit "allow HTTP" toggle in S2. Do not silently allow cleartext.

### Gradle gates

Rename and split the current gates:

| Old | New |
| :--- | :--- |
| `verifyNoForbiddenPermissions` | `verifyNoTelemetryPermissions` |
| `verifyReleaseNoForbiddenPermissions` | `verifyReleaseNoTelemetryPermissions` |

New forbidden list:

- `RECORD_AUDIO`
- location permissions
- `AD_ID`
- known analytics/tracking permissions
- **INTERNET is allowed** (and `ACCESS_NETWORK_STATE`)

Add an assertion that `INTERNET` *is* present, so a stripped manifest fails loudly.

### Tests

- `PrivacyManifestTest`: assert `INTERNET` present; assert mic/location/AD_ID absent.
- Instrumented audit test: update the About/Privacy screenshot expectations.
- About/Privacy dialog: replace "INTERNET SOCKET — BLOCKED BY OS" with:
  - `NETWORK — ENABLED (USER STREAMS/PODCASTS ONLY)`
  - `ANALYTICS / ADS — NONE COMPILED`
  - `MICROPHONE — ABSENT`
  - `BACKGROUND REQUESTS — NONE (unless download/refresh enabled)`

### Docs

- README title/claims: remove "100% offline" and "zero network".
- Reword to "local-first, no-telemetry player with optional radio and podcasts".
- Update the permissions table, privacy section and tests references.

---

## 4. Architecture

### 4.1 Domain model

The current `Track` is a local-file Room entity. Radio stations and podcast episodes need to live in the same queue and playlist. Recommended: a type-discriminated `PlayableItem` domain model.

```kotlin
enum class SourceType { LOCAL, RADIO, PODCAST_EPISODE }

data class PlayableItem(
    val id: String,
    val sourceType: SourceType,
    val title: String,
    val subtitle: String,          // artist / station / podcast
    val uri: String,               // file/content/network URL
    val mimeType: String? = null,  // e.g. application/x-mpegURL for HLS
    val isLive: Boolean = false,
    val durationMs: Long = 0L,     // 0 for live
    val artworkUrl: String? = null,
    val parentId: String? = null,  // podcast feed id for episodes
    val description: String? = null,
    val publishedAt: Long? = null,
    val downloadState: DownloadState = NONE
)
```

Room: either

- one `playable_items` table with a `type` column (recommended for a flat playlist/queue), plus `podcasts` and `stations` metadata tables; or
- separate `stations`, `podcasts`, `episodes`, `tracks` tables plus a queue table of `(type, id)`.

Recommendation: **unified `PlayableItem` table + feed/station metadata tables**, because the playlist, queue, Media3 media IDs and selection model are already flat.

Migration: add `source_type`, `stream_url`, `artwork_url`, `parent_id`, `is_live`, `published_at`, `download_state` to the existing `Track` table, or introduce the new table and migrate local rows into it. A clean new table avoids nullable columns everywhere; the ViewModel still maps to UI models.

### 4.2 Network layer

Introduce `data/net/`:

- `HttpClient` — a thin wrapper over Media3's `HttpDataSource` or OkHttp for text fetch (PLS/M3U/RSS/artwork). Use OkHttp if we want simple redirects/timeouts/ETag and a single connection pool; Media3 already ships `media3-datasource-okhttp` if we prefer.
- `AllowedUrl` validation: `https` scheme (v1), no `file://`, no `content://` from remote, max length.
- Response limits: **1 MB** for playlists/RSS, timeouts (10 s connect / 20 s read), max 5 redirects, gzip.
- User agent: `Thor-Amp/1.1.3`.
- No cookies, no auth headers, no tracking params added.
- Cache: ETag / Last-Modified for RSS; in-memory DNS/connection reuse; no disk cache of streams.

### 4.3 Media3 playback

Add dependencies:

- `media3-exoplayer-hls` (HLS)
- optionally `media3-exoplayer-dash`
- `media3-datasource-okhttp` (if using OkHttp)
- `coil-compose` for network artwork (no telemetry, disk-cached)

The existing `ThorPlaybackService` / `MediaController` flow stays. `MediaItem` building gains:

```kotlin
MediaItem.Builder()
    .setMediaId(item.id)
    .setUri(item.uri)
    .apply { item.mimeType?.let(::setMimeType) }
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(item.title)
            .setArtist(item.subtitle)
            .setArtworkUri(item.artworkUrl?.toUri())
            .build()
    )
    .build()
```

- Live streams: use `Player.isCurrentMediaItemLive`; hide seek, show `LIVE`, disable next/prev repositioning assumptions.
- Buffering/error: map `Player.STATE_BUFFERING`, `PlaybackException` to UI states (`CONNECTING`, `BUFFERING`, `RETRYING`, `OFFLINE`).
- Retry: bounded exponential backoff for live streams; user "RETRY" action.
- Background playback already works; the media notification gets station/episode metadata automatically.
- ICY now-playing: custom `DataSource`/`IcyInputStream` reading `Icy-MetaData: 1` + `icy-metaint` + `StreamTitle`; expose via `ThorDspBus` or a `NowPlayingState` flow. Fallback: none.
- Data usage: first-play warning, optional `Wi-Fi only` setting (DataStore) enforced for network items.

### 4.4 Playlist / stream resolution

Extend `PlaylistCodec` or add `StreamResolver`:

```
resolve(url): StreamDescriptor
  GET url → detect by content-type + extension
    - PLS: parse File1..N, Title1..N, Length1..N
    - M3U/M3U8: parse #EXTINF + URI; if HLS master, keep the playlist URL + MIME
    - ASX/XSPF: optional (S2) or reject with a clear message
    - audio/*: direct stream
  resolve relative URLs against the playlist URL
  choose first playable entry; expose alternatives if multiple
```

Rules:

- Prefer `https` entries.
- Cap 64 entries.
- Reject empty/unsupported.
- PLS `Length=-1` → live.
- HLS playlists must not be expanded into individual segments; hand the `.m3u8` URI to ExoPlayer with `application/x-mpegURL`.
- Station title: PLS `Title1`, M3U `#EXTINF` title, else URL host.

### 4.5 Podcast RSS

`data/podcast/PodcastFeedParser` using `XmlPullParser`:

- RSS 2.0 `<channel>`: title, link, description, `itunes:author`, `itunes:image`, `image`.
- `<item>`: title, `guid`, `pubDate`, `description`/`content:encoded` (strip HTML), `itunes:duration`, `itunes:episode`, `enclosure url/type/length`.
- Validate enclosure: `https`, `audio/*` (or unknown → allow if extension looks audio), length cap.
- Reject feeds > 10 MB or with no playable enclosures.
- Normalize relative artwork/enclosure URLs.
- Deduplicate by GUID.
- Store feed + episodes; preserve played state by GUID across refreshes.

Refresh:

- Manual "REFRESH" button per feed.
- ETag/Last-Modified; 304 → no change.
- Optional WorkManager refresh (off by default, user enables "auto-refresh" and interval).
- No background refresh if the user hasn't added a feed.

### 4.6 Downloads (S4)

- Download episode audio to app-private storage (`filesDir/podcasts/<feed>/<guid>.m4a`).
- Resume/cancel, progress in the playlist row.
- When downloaded, the episode plays from the local file even offline.
- Delete download action.
- Keep downloads out of the media scan / Room queue semantics.

---

## 5. UI changes

See the mockup: `docs/mockups/streaming-podcasts-ui.png`.

### Main deck

- Time area shows **LIVE** (red/green status dot) for live items; elapsed time for podcast episodes.
- Marquee: station name + ICY now-playing, or podcast episode title.
- Seek bar hidden/disabled for live items, replaced with a `LIVE STREAM` strip.
- Buffer/connection indicator (`CONNECTING`, `BUFFERING 1.2s`, `RETRY`).
- kbps/kHz/stereo still come from `AudioStreamInfo`.
- Existing transport controls remain; prev/next disabled when not applicable.

### Playlist

- Source filter chips above the list: `ALL / LOCAL / RADIO / PODCASTS`.
- Rows gain a small badge: `LOCAL`, `RADIO`, `PODCAST`.
- Radio rows show `● LIVE` and now-playing text instead of a duration.
- Podcast rows show duration + download state + progress.
- `ADD` menu gains:
  - `ADD STREAM URL…`
  - `ADD PODCAST RSS…`
- Multi-select/remove/sort work across mixed sources.
- Status line shows resolve/refresh errors.

### Dialogs

**Add Stream URL**
- URL field.
- `RESOLVE` shows the station name, codec, bitrate, sample rate, HLS/live flags.
- `ADD` stores the station and (optionally) starts playback.
- `Wi-Fi only` checkbox.
- Note: "Network is used only when you press Play."

**Add Podcast RSS**
- Feed URL + `ADD`.
- Preview card: artwork, title, author, episode count, last refreshed.
- On confirm, episodes are imported into the playlist/podcast section.

### About / Privacy

- Replace the "INTERNET BLOCKED" audit line with "NETWORK ENABLED — USER STREAMS/PODCASTS ONLY".
- Keep "ANALYTICS / ADS — NONE COMPILED" and "MICROPHONE — ABSENT".
- Add "BACKGROUND REQUESTS — NONE" (or "DOWNLOADS/REFRESH ONLY WHEN ENABLED").
- Add a line: "No listening data leaves this device."

---


### 5.1 Winamp skin compatibility (non-negotiable)

The authentic `.wsz` renderer must remain pixel-compatible. Streaming/podcast features are **additive** and live inside existing skin regions; they must not change sprite coordinates, widget rects or the 275×116 geometry.

| New feature | Authentic-mode treatment |
| :--- | :--- |
| `LIVE` state | Drawn with the skin's own `text.bmp` glyphs inside the clock well; the seek thumb is hidden. No new sprites or moved regions. |
| Now-playing / buffer status | Uses the existing marquee and status areas; no titlebar or chassis changes. |
| Playlist source badges | Rendered as text inside the list center using `pledit.txt` colors. `pledit.bmp` 9-patch, buttons, scrollbar and rails are untouched. |
| Source filter | Lives inside the list center header or the existing `MISC` menu — never over the rails/titlebar. |
| Add Stream / Add Podcast | New `ADD` menu items; dialogs follow the existing token-styled dialog pattern (same as About/Presets). |
| Podcast artwork | Token mode / podcast detail view only. Authentic playlist rows stay text-first so row geometry is unchanged. |
| Downloads | Row state text/icon within the list center; bottom-bar chrome unchanged. |

**Rules**

1. No changes to `WszArchive`, `SkinSprites`, `WszAtlases` or the 275×116 / 280×186 design sizes.
2. No new mandatory sprite files; a skin missing optional art still renders.
3. Every new visual state must fit inside an existing named region.
4. Add regression tests for the sprite region table and a manual/automated matrix: TopazAmp, Green-Dimension, Classic Slate token mode.
5. The review mockup (`docs/mockups/streaming-podcasts-ui.png`) is **token mode only**; imported skins use their own titlebar, clocks and chrome. See `docs/mockups/authentic-skin-compatibility.png` for the authentic-mode annotation.

## 6. Testing

### Unit (JVM)

- `StreamResolverTest`: PLS, M3U, HLS M3U8 passthrough, relative URLs, malformed/oversized, http vs https policy, multiple entries.
- `PodcastFeedParserTest`: RSS2 + iTunes, missing enclosures, HTML stripping, relative artwork, duplicate GUIDs, bad dates/durations, oversized feed.
- `UrlPolicyTest`: rejects `file://`, `content://`, non-https (v1), overlong URLs.
- `PrivacyManifestTest`: INTERNET present; mic/location/AD_ID absent.
- Room migration test for the new table/columns.

### Instrumented

- MockWebServer (new test dependency) serving PLS/M3U/RSS/audio.
- Add Stream dialog → resolve → playback with ExoPlayer against MockWebServer.
- Network loss / retry path.
- Add Podcast → episode list → play → download (S4).
- Existing skin/privacy/UI tests updated for the new audit copy.

### Manual

- Real station: `https://radio.cliamp.stream/synthwave/stream.pls`.
- HLS station.
- Podcast feed with artwork and mixed enclosure types.
- Background playback, Bluetooth, notification, Wi-Fi/cellular switch.
- Airplane mode: clear offline error, no crash.

---

## 7. Phases

| Pass | Scope | Exit criteria |
| :--- | :--- | :--- |
| **S1 — Foundation + radio** ✅ | No-telemetry policy + HTTPS-only network config; PLS/M3U/M3U8 resolver; ADD STREAM URL dialog; media3 HLS; LIVE UI in token + authentic modes; `isStream` persistence + Room migration; tests | Real PLS URL plays; live state correct; privacy tests/gates updated |
| **S2 — Radio polish** ✅ | ICY now-playing via a lightweight metadata reader; Wi-Fi-only setting (About + Add Stream) with connectivity enforcement; BUFFERING/ERROR/RETRY states in token + authentic renderers; station artwork deferred (streams expose no artwork URL) | Now-playing marquee works; Wi-Fi-only blocks cellular; retry rebuilds the media item |
| **S3 — Podcasts** ✅ | RSS 2.0+iTunes parser, feed/episode Room v3 migration, Add Podcast dialog, mixed playlist badges + ALL/LOCAL/RADIO/PODCASTS filters, Coil artwork, manual force refresh (auto-refresh uses ETag) | Feed imports episodes; refresh works; playback/seek works in token + authentic modes |
| **S4 — Downloads + ship** ✅ | Episode downloads to app storage with offline playback; played ✓ state; feed management/delete; opt-in 24h WorkManager auto-refresh; v1.2.1 release | Download → Wi-Fi-off playback; delete feed; auto-refresh worker verified |

Each pass is independently shippable; S1 alone already delivers radio.

---

## 8. Risks & mitigations

| Risk | Mitigation |
| :--- | :--- |
| Privacy claim erosion | One build, but explicitly user-initiated network only; update gates/tests/docs in S1 |
| Cleartext radio streams | HTTPS-only v1; optional explicit HTTP toggle later |
| Feed/PLSs vary wildly | Strict limits, clear errors, fixtures, graceful fallback |
| Live stream reconnects | Bounded backoff + manual retry; do not spin forever |
| Room migration | New table + migration test; keep local rows intact |
| Artwork memory/disk | Coil disk cache with size limits; no prefetch off-screen |
| Breaking `.wsz` fidelity | Additive-only rule (§5.1); region-table tests; authentic render matrix |
| Background battery/data | No background refresh by default; Wi-Fi-only; downloads opt-in |
| ExoPlayer HLS dependency size | Add only HLS in S1; DASH optional |
| Security of remote URLs | Scheme allowlist, size caps, timeouts, no cookies/auth, no `file://` |

---

## 9. Decisions (resolved)

| # | Decision | Resolution |
| :--- | :--- | :--- |
| 1 | HTTP streams | **HTTPS-only in v1.** No cleartext; no silent fallback. |
| 2 | Podcast UI | **Mixed playlist + source filters** (`ALL / LOCAL / RADIO / PODCASTS`). No separate deck. |
| 3 | Downloads | **Yes** — optional per-episode download to app storage (S4), playable offline. |
| 4 | Auto-refresh | **Yes**, but **opt-in per feed, default OFF**. User chooses interval; WorkManager runs only for enabled feeds. |
| 5 | Artwork | **Coil** for podcast artwork (memory + disk cache, no telemetry). Implemented in S3. |
| 6 | Version | **v1.2.1** when this ships. |

### Coil (explanation)

Coil is an Android image-loading library: it fetches an image URL, decodes it off the main thread, and caches it in memory and on disk for Compose. It adds a small dependency but no network activity of its own — it only loads artwork URLs we explicitly pass (stations we add, episode images). If you prefer zero new dependencies, we can write a ~100-line loader instead; recommendation is Coil for S3.

---

## 10. Files expected to change

```
app/src/main/AndroidManifest.xml
app/src/main/res/xml/network_security_config.xml        (new)
app/build.gradle.kts                                     (gates, deps)
gradle/libs.versions.toml                                (media3-hls, coil, mockwebserver)
README.md, walkthrough.md, docs/screenshots/*

data/
  PlaylistCodec.kt        (remote playlist resolution)
  Track.kt / new PlayableItem.kt + Room entities/DAOs
  net/HttpClient.kt, net/UrlPolicy.kt
  stream/StreamResolver.kt, stream/IcyMetadata.kt
  podcast/PodcastFeedParser.kt, podcast/PodcastRepository.kt
audio/ThorPlaybackService.kt (MediaItem metadata, live handling)
state/ThorViewModel.kt        (add stream/feed, states, retry)
ui/decks/MainDeck.kt + ui/skin/ClassicMainDeck.kt (LIVE mode)
ui/decks/PlaylistDeck.kt + ui/skin/ClassicPlaylistDeck.kt (badges/filter)
ui/decks/AddUrlDialog.kt      (new)
ui/decks/AboutPrivacyDialog (audit copy)
ui/components/*               (badges, download progress)
```

---

## 11. Out-of-scope reminders

- No station/podcast directory browsing.
- No accounts, sync, recommendations or analytics.
- No scraping of podcast platforms; user supplies feed URLs.
- Modern `.wal` skins remain unsupported (unchanged).
