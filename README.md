# Thor-Amp

**Thor-Amp** is a local-first, zero-telemetry Android music player inspired by classic Winamp 2.x desktop audio players. Built with Kotlin, Jetpack Compose, and AndroidX Media3, it plays local audio files from internal storage, microSD cards or USB-OTG drives, plus optional user-added internet radio streams — no analytics, no ads, no tracking. It includes an in-process 10-band DSP equalizer and FFT visualizer.

---

## Screenshots

| Main Player, 10-Band EQ & Playlist | Live OS Permission Audit |
| :---: | :---: |
| ![Thor-Amp playing local audio with 19-band live FFT spectrum analyzer, 10-band EQ, and Playlist](docs/screenshots/thoramp_playing.png) | ![Thor-Amp live runtime OS Permission Audit showing zero network or microphone permissions](docs/screenshots/thoramp_privacy.png) |

### Imported Winamp 2.x skin (TopazAmp)

![Thor-Amp rendering an imported TopazAmp .wsz skin with authentic main window, equalizer and playlist chrome](docs/screenshots/thoramp_winamp_skin.png)

---

## Features

- **Classic 3-Deck Interface**
  - **Main Deck**: Classic 3D beveled chrome, 7-segment LED time display, scrolling track marquee, transport & shuffle/repeat controls, volume and stereo balance sliders, and compact **Windowshade** mode.
  - **10-Band Graphic Equalizer**: Custom Media3 PCM `AudioProcessor` (`ThorAudioProcessor`) implementing a preamp (`-12 dB` to `+12 dB`), 10 peaking biquad filters (`60`, `170`, `310`, `600`, `1K`, `3K`, `6K`, `12K`, `14K`, `16K` Hz), live Catmull-Rom response spline, stereo balance, and a warm `tanh` soft-clipping limiter above 0.90 FS. Includes **19 built-in presets** (including *Flat*, *Mjölnir Thunder*, *Rock*, *Metal*, *Classical*, *Techno*, *Headphones*, etc.) plus custom preset save/delete.
  - **Playlist Editor**: Classic `ADD` / `REM` / `SEL` / `MISC` / `LIST` controls, track metadata inspector, Room persistence, and offline `.m3u` / `.m3u8` / `.pls` import and `.m3u8` export.
  - **Skins**: Four built-in palette skins (*Classic Slate*, *Mjölnir Gold*, *Amber CRT*, *Ice Blue*) plus **importable Winamp 2.x `.wsz` skins**. Imported skins render their real **275×116 sprite art** for the main window — skin titlebar/window buttons, transport, volume/balance, seek bar, `numbers.bmp` clock, `playpaus`/`monoster`, and the `text.bmp` bitmap marquee, kbps and kHz readouts — scaled uniformly to fit the screen, an authentic **windowshade** bar, the skin's **equalizer** (`eqmain.bmp`, 28 real fader states), and a resizable **playlist editor** (`pledit.bmp` chrome, skin buttons and scrollbar). `.wsz` archives with either BMP or PNG sprites are supported. Open **About → SKINS** to apply, import or delete a skin. See [docs/winamp-skins-plan.md](docs/winamp-skins-plan.md).
- **Zero-Permission 60fps Visualizer**
  - 19-band Radix-2 FFT Spectrum Analyzer and Oscilloscope tapped directly from Thor-Amp's own decoded PCM stream — **no `RECORD_AUDIO` microphone permission required**.
- **Flexible Local File & Folder Playback**
  - Browse folders recursively via Android's **Storage Access Framework (SAF)** (internal storage, microSD, USB-OTG drives) without broad storage permissions, open individual files (`ACTION_VIEW` / `ACTION_OPEN_DOCUMENT`), or run an optional one-tap MediaStore library scan.
  - Supported formats: `MP3`, `FLAC`, `WAV`, `OGG`, `OGA`, `OPUS`, `M4A`, `AAC`, `ALAC`, `MP4`, `MKA`, `WEBM`.
  - Automatic filename metadata fallback (e.g., `01 - Artist - Title.flac`) for untagged tracks.
- **Internet Radio (v1.2)**: Add an HTTPS stream URL (PLS, M3U, M3U8/HLS or direct audio) from **ADD → ADD STREAM URL**. Live streams show `LIVE`, disable seeking, display ICY/Shoutcast now-playing in the marquee, and expose BUFFERING / ERROR / RETRY states. Optional **Wi-Fi only** streaming lives in About and the Add Stream dialog. No background network activity.
- **Podcast RSS & Downloads (v1.2)**: Add an HTTPS RSS feed from **ADD → ADD PODCAST RSS**. Episodes appear in the mixed playlist with `PODCAST` badges, artwork, durations and per-source filters (`ALL / LOCAL / RADIO / PODCASTS`). Tap **DL** to download an episode into app storage for offline playback (tap the green ✓ to remove it); completed episodes show a played ✓. Refresh on demand from **MISC → REFRESH PODCASTS**, or manage/delete feeds and enable opt-in 24-hour auto-refresh from **MISC → MANAGE PODCASTS**. HTTP enclosures are skipped.
- **Background Playback**: Powered by AndroidX Media3 `MediaSessionService` (`ThorPlaybackService`) with media notification and lockscreen controls.

---

## No-Telemetry Guarantee

Thor-Amp contains no analytics, ads, trackers or background phone-home. Network access is user-controlled:

1. **User-initiated network only**: `INTERNET` is used only when you add a stream/podcast URL or play a network item. There are no automatic background requests unless you explicitly enable podcast refresh or a download.
2. **Manifest-level removals**: `ACCESS_WIFI_STATE`, `RECORD_AUDIO`, location and ad-ID permissions are never declared (the first two are also stripped with `tools:node="remove"`). Cloud backups are disabled (`android:allowBackup="false"`).
3. **Build-time gates**: `verifyNoForbiddenPermissions` / `verifyReleaseNoForbiddenPermissions` fail the build if telemetry, location, ad-ID or microphone permissions appear, and verify `INTERNET` is present for user-added streams.
4. **Automated tests**: JVM `PrivacyManifestTest` and on-device `ThorAmpInstrumentedTest` enforce the policy.
5. **Live in-app audit**: The **About / Privacy** dialog shows the runtime permission state and notes that network access is limited to user-added streams/podcasts.

### Declared Permissions

| Permission | Purpose |
| :--- | :--- |
| `INTERNET` | User-added radio streams and podcast feeds only |
| `ACCESS_NETWORK_STATE` | Connection/buffering status for streams |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Continuous background audio playback |
| `WAKE_LOCK` | Prevent CPU sleep while playing audio |
| `POST_NOTIFICATIONS` | Playback controls notification |
| `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Optional one-tap device MediaStore scan (SAF folder/file picking requires none) |

---

## Tech Stack

- **Language & Build**: Kotlin 2.1.20, Gradle Kotlin DSL, AGP 8.9.1, JDK 21
- **Android SDK**: `minSdk 26` (Android 8.0) / `targetSdk 36` / `compileSdk 36`
- **UI**: Jetpack Compose (BOM `2025.04.01`), Material 3, Custom Canvas & 3D Bevel Modifiers
- **Audio Engine**: AndroidX Media3 (`ExoPlayer`, `MediaSessionService`, HLS) 1.6.1 + custom PCM DSP (`BiquadFilter`, `FftAnalyzer`, `ThorAudioProcessor`)
- **Storage**: Room 2.7.1 (KSP), DataStore Preferences 1.1.4, DocumentFile (SAF)

---

## Project Structure

```text
thor-amp/
├── app/
│   ├── build.gradle.kts                # App config, R8 release signing, privacy gate tasks
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml     # Telemetry-free manifest with permission gates
│       │   └── java/com/thoramp/
│       │       ├── audio/              # Media3 service, 10-band biquad EQ, FFT analyzer, DSP bus
│       │       ├── data/               # SAF/MediaStore scanner, M3U/PLS codec, Room DB, DataStore
│       │       ├── state/              # ThorViewModel
│       │       └── ui/                 # Theme, bevel components, LED/FFT canvas, 3 decks & dialogs
│       ├── test/                       # Unit tests (DSP, PlaylistCodec, StreamResolver, Privacy)
│       └── androidTest/                # Instrumented UI & runtime privacy tests
├── docs/screenshots/                   # App & privacy audit screenshots
├── gradle/libs.versions.toml           # Version catalog
└── walkthrough.md                      # Phase-by-phase build & verification log
```

---

## Building & Installing

### Prerequisites

- **JDK 21**
- **Android SDK** (API 36) configured in `local.properties` (`sdk.dir=/path/to/Android/Sdk`)

### Debug Build & Verification

```bash
# Run unit tests, verify privacy manifest gate, and build debug APK
./gradlew testDebugUnitTest verifyNoForbiddenPermissions assembleDebug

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

Then run the release privacy gate and build the APK:

```bash
./gradlew verifyReleaseNoForbiddenPermissions assembleRelease
```

The signed APK is output to `app/build/outputs/apk/release/app-release.apk`.

---

## Further Documentation

See [walkthrough.md](walkthrough.md) for the phase-by-phase development history and verification notes.
