# Thor-Amp

**Current release:** v1.2.0 (versionCode 6)

**Thor-Amp** is a local-first, zero-telemetry Android music player inspired by classic Winamp 2.x desktop audio players. Built with Kotlin, Jetpack Compose, and AndroidX Media3, it plays local audio files from internal storage, microSD cards or USB-OTG drives, plus optional user-added **internet radio** and **podcast RSS** feeds — no analytics, no ads, no tracking. It includes an in-process 10-band DSP equalizer, FFT visualizer, and authentic Winamp 2.x `.wsz` skin support.

---

## Screenshots

| Main Player, 10-Band EQ & Playlist | No-Telemetry Permission Audit |
| :---: | :---: |
| ![Thor-Amp playing local audio with 19-band live FFT spectrum analyzer, 10-band EQ and Playlist](docs/screenshots/thoramp_playing.png) | ![Thor-Amp live runtime permission audit: network enabled only for user streams/podcasts, no microphone, analytics or background requests](docs/screenshots/thoramp_privacy.png) |

### Imported Winamp 2.x skin (TopazAmp)

![Thor-Amp rendering an imported TopazAmp .wsz skin with authentic main window, equalizer and playlist chrome](docs/screenshots/thoramp_winamp_skin.png)

### Internet radio

| Live Radio, ICY Now-Playing | Live Stream in an Imported .wsz Skin |
| :---: | :---: |
| ![Thor-Amp playing an HTTPS radio PLS with LIVE clock, ICY now-playing, live spectrum and no seek](docs/screenshots/thoramp_live_radio.png) | ![TopazAmp skin playing a live radio stream with LIVE in the skin's bitmap font and no seek thumb](docs/screenshots/thoramp_live_authentic.png) |

### Podcasts

| Podcast RSS, Artwork & Source Filters | Podcasts in an Imported .wsz Skin |
| :---: | :---: |
| ![Thor-Amp podcast episodes with artwork thumbnails, PODCAST badges, durations and ALL/LOCAL/RADIO/PODCASTS filters](docs/screenshots/thoramp_podcasts.png) | ![TopazAmp skin showing podcast episodes with PODCAST badges and source filters inside the list centre](docs/screenshots/thoramp_podcasts_authentic.png) |

### Downloads, offline playback and feed management

| Downloaded Episode Playing Offline | Podcast Feed Management |
| :---: | :---: |
| ![A downloaded podcast episode playing with Wi-Fi disabled](docs/screenshots/thoramp_offline_podcast.png) | ![Manage podcasts dialog with per-feed delete and opt-in 24-hour auto-refresh](docs/screenshots/thoramp_podcast_manage.png) |

---

## Features

- **Classic 3-Deck Interface**
  - **Main Deck**: 3D beveled chrome, 7-segment LED clock, scrolling marquee, transport & shuffle/repeat controls, volume and stereo balance sliders, and compact **Windowshade** mode.
  - **10-Band Graphic Equalizer**: Custom Media3 PCM `AudioProcessor` (`ThorAudioProcessor`) with a `-12 dB` to `+12 dB` preamp, 10 peaking biquad filters (`60`, `170`, `310`, `600`, `1K`, `3K`, `6K`, `12K`, `14K`, `16K` Hz), a live Catmull-Rom response spline, stereo balance and a `tanh` soft-clipping limiter. Includes **19 built-in presets** plus custom save/delete.
  - **Playlist Editor**: Classic `ADD` / `REM` / `SEL` / `MISC` / `LIST` controls, metadata inspector, Room persistence, source filters (`ALL / LOCAL / RADIO / PODCASTS`), `.m3u` / `.m3u8` / `.pls` import and `.m3u8` export (including saved radio stations).
  - **Skins**: Four built-in palette skins (*Classic Slate*, *Mjölnir Gold*, *Amber CRT*, *Ice Blue*) plus **importable Winamp 2.x `.wsz` skins**. Imported skins render their real **275×116 sprite art**: skin titlebar/window buttons, transport, volume/balance, seek bar, `numbers.bmp` clock, `playpaus`/`monoster`, `text.bmp` marquee/kbps/kHz, an authentic **windowshade** bar, the skin's **equalizer** (`eqmain.bmp`, 28 real fader states) and a resizable **playlist** (`pledit.bmp` chrome, skin buttons and scrollbar). BMP and PNG sprite archives are supported. Open **About → SKINS** to apply, import or delete a skin. See [docs/winamp-skins-plan.md](docs/winamp-skins-plan.md).

- **Internet Radio**
  - Add an HTTPS PLS / M3U / M3U8-HLS / direct-audio URL from **ADD → ADD STREAM URL**.
  - Live streams show `LIVE`, disable seeking, display **ICY/Shoutcast now-playing** in the marquee, and expose **BUFFERING / STREAM ERROR / TAP TO RETRY** states.
  - Optional **Wi-Fi only** streaming (About and the Add Stream dialog), enforced before playback.
  - Stations persist in the playlist and can be saved/reloaded as `.m3u8` playlists.

- **Podcast RSS & Downloads**
  - Add an HTTPS RSS 2.0 + iTunes feed from **ADD → ADD PODCAST RSS**.
  - Episodes appear in the mixed playlist with `PODCAST` badges, artwork, durations, played checks and per-source filters.
  - Tap **DL** to download an episode into app-private storage for **offline playback**; tap the green ✓ to delete the local copy. Downloads are app-private by design and are removed on uninstall/clear data.
  - Refresh on demand from **MISC → REFRESH PODCASTS**, or manage/delete feeds and enable opt-in **24-hour auto-refresh** from **MISC → MANAGE PODCASTS**.
  - HTTP-only enclosures are skipped; only HTTPS audio is accepted.

- **Zero-Permission 60fps Visualizer**
  - 19-band Radix-2 FFT Spectrum Analyzer and Oscilloscope tapped directly from Thor-Amp's own decoded PCM stream — **no `RECORD_AUDIO` microphone permission required**.

- **Flexible Local File & Folder Playback**
  - Browse folders recursively via Android's **Storage Access Framework (SAF)** (internal storage, microSD, USB-OTG) without broad storage permissions, open individual files (`ACTION_VIEW` / `ACTION_OPEN_DOCUMENT`), or run an optional one-tap MediaStore scan.
  - Supported formats: `MP3`, `FLAC`, `WAV`, `OGG`, `OGA`, `OPUS`, `M4A`, `AAC`, `ALAC`, `MP4`, `MKA`, `WEBM`.
  - Automatic filename metadata fallback (e.g. `01 - Artist - Title.flac`) for untagged tracks.

- **Background Playback**: AndroidX Media3 `MediaSessionService` (`ThorPlaybackService`) with media notification and lockscreen controls.

---

## No-Telemetry Guarantee

Thor-Amp contains no analytics, ads, trackers or background phone-home. Network access is user-controlled:

1. **User-initiated network only**: `INTERNET` is used only when you add a stream/podcast URL, play a network item, download an episode, or enable auto-refresh. Nothing about your listening is sent anywhere.
2. **HTTPS-only**: cleartext traffic is disabled in `network_security_config.xml`; HTTP stream entries and enclosures are rejected.
3. **Manifest-level removals**: `ACCESS_WIFI_STATE`, `RECORD_AUDIO`, location and ad-ID permissions are never declared (the first two are also stripped with `tools:node="remove"`). Cloud backups are disabled (`android:allowBackup="false"`).
4. **Build-time gates**: `verifyNoForbiddenPermissions` / `verifyReleaseNoForbiddenPermissions` fail the build if telemetry, location, ad-ID or microphone permissions appear, and verify `INTERNET` is present for user-added streams.
5. **Automated tests**: JVM `PrivacyManifestTest`, `StreamResolverTest`, `PodcastFeedParserTest` and the on-device `ThorAmpInstrumentedTest` enforce the policy.
6. **Live in-app audit**: The **About / Privacy** dialog shows the runtime permission state and notes that network access is limited to user-added streams/podcasts.

### Declared Permissions

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | User-added radio streams, podcast feeds, artwork and downloads |
| `ACCESS_NETWORK_STATE` | Connection/buffering status and Wi-Fi-only enforcement |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Continuous background audio playback |
| `WAKE_LOCK` | Prevent CPU sleep while playing audio |
| `POST_NOTIFICATIONS` | Playback controls notification |
| `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Optional one-tap device MediaStore scan (SAF folder/file picking requires none) |

---

## Tech Stack

- **Language & Build**: Kotlin 2.1.20, Gradle Kotlin DSL, AGP 8.9.1, JDK 21
- **Android SDK**: `minSdk 26` (Android 8.0) / `targetSdk 36` / `compileSdk 36`
- **UI**: Jetpack Compose (BOM `2025.04.01`), Material 3, custom Canvas & 3D bevel modifiers
- **Audio Engine**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`, HLS) 1.6.1 + custom PCM DSP (`BiquadFilter`, `FftAnalyzer`, `ThorAudioProcessor`)
- **Storage**: Room 2.7.1 (KSP, schema v4), DataStore Preferences 1.1.4, DocumentFile (SAF), app-private podcast downloads
- **Network / Media**: HTTPS-only `HttpURLConnection` text fetch, PLS/M3U/HLS resolver, ICY metadata reader, Coil 2.7.0 artwork, WorkManager 2.10.1 opt-in podcast refresh

---

## Project Structure

```text
thor-amp/
├── app/
│   ├── build.gradle.kts                # App config, R8 release signing, privacy/telemetry gates
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     # No-telemetry manifest with permission gates
│       │   └── java/com/thoramp/
│       │       ├── audio/              # Media3 service, 10-band biquad EQ, FFT analyzer, DSP bus
│       │       ├── data/               # SAF/MediaStore, playlists, Room DB, DataStore
│       │       │   ├── stream/         # StreamResolver, HTTP fetcher, ICY metadata
│       │       │   ├── podcast/        # RSS parser, downloads, WorkManager refresh
│       │       │   └── skin/           # .wsz archive/palette/sampler/atlas + repository
│       │       ├── state/              # ThorViewModel
│       │       └── ui/                 # Decks, dialogs, components, token + authentic skin UI
│       ├── test/                       # DSP, playlist, resolver, RSS, skin and privacy tests
│       └── androidTest/                # Instrumented UI & runtime privacy tests
├── docs/
│   ├── screenshots/                    # App, radio, podcast, skin & privacy audit screenshots
│   ├── mockups/                        # Skin/streaming UI mockups
│   ├── winamp-skins-plan.md            # Skin implementation plan
│   └── streaming-podcasts-plan.md      # Radio/podcast implementation plan
├── releases/                           # Signed APKs (gitignored)
├── gradle/libs.versions.toml           # Version catalog
└── walkthrough.md                      # Phase-by-phase build & verification log
```

---

## Building & Installing

### Prerequisites

- **JDK 21** (the build is pinned via `org.gradle.java.home` in `gradle.properties`; adjust it or set `JAVA_HOME` for your machine)
- **Android SDK** (API 36) configured in `local.properties` (`sdk.dir=/path/to/Android/Sdk`)

### Debug Build & Verification

```bash
export JAVA_HOME=/path/to/jdk-21

# Unit tests + privacy gate + lint + debug APK
./gradlew testDebugUnitTest verifyNoForbiddenPermissions lintDebug assembleDebug

# Install onto a connected Android device via ADB
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Instrumented Tests

With an Android device or emulator connected:

```bash
./gradlew connectedDebugAndroidTest
```

### Signed Release Build

Release builds enable R8 minification and resource shrinking (`applicationId = "tech.thorley.thoramp"`). Create a `keystore.properties` file in the project root (ignored by Git):

```properties
storeFile=/path/to/your-release-key.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

Then run the release telemetry gate and build the APK:

```bash
./gradlew verifyReleaseNoForbiddenPermissions lintDebug assembleRelease
```

The signed APK is output to `app/build/outputs/apk/release/app-release.apk`. Release artifacts are copied to `releases/` (gitignored), e.g. `releases/thor-amp-v1.2.0.apk`.

---

## Further Documentation

- [walkthrough.md](walkthrough.md) — phase-by-phase development and verification history
- [docs/winamp-skins-plan.md](docs/winamp-skins-plan.md) — `.wsz` skin support
- [docs/streaming-podcasts-plan.md](docs/streaming-podcasts-plan.md) — radio, podcast, download and auto-refresh design
- [docs/mockups/](docs/mockups/) — skin and streaming UI mockups
