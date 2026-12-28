# Thor-Amp — Build Walkthrough & Verification

**Thor-Amp** is a local-first, zero-telemetry Android music player inspired by classic 90s desktop audio players, built with Kotlin, Jetpack Compose, and AndroidX Media3. It plays local audio from internal storage, microSD, or USB-OTG, plus optional user-initiated HTTPS internet radio and podcast feeds.

## Live Screenshots

### Main Player, 10-Band EQ & Playlist
![Thor-Amp playing local WAV audio with 19-band live FFT spectrum analyzer, Mjölnir Thunder 10-band EQ, and classic Playlist](docs/screenshots/thoramp_playing.png)

### Live OS Permission Audit
![Thor-Amp live runtime permission audit: network enabled only for user streams/podcasts, no microphone, analytics or background requests](docs/screenshots/thoramp_privacy.png)

---

## No-Telemetry & Network Policy

Verified automatically at build time (`:app:verifyNoForbiddenPermissions`), in JVM unit tests (`app/src/test/java/com/thoramp/PrivacyManifestTest.kt`), in Android runtime tests (`app/src/androidTest/java/com/thoramp/ThorAmpInstrumentedTest.kt`), and via `aapt2 dump permissions` on the compiled APK:

```text
package: com.thoramp
uses-permission: name='android.permission.INTERNET'
uses-permission: name='android.permission.ACCESS_NETWORK_STATE'
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK'
uses-permission: name='android.permission.WAKE_LOCK'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
uses-permission: name='android.permission.READ_MEDIA_AUDIO'
uses-permission: name='android.permission.READ_EXTERNAL_STORAGE' maxSdkVersion='32'
uses-permission: name='android.permission.RECEIVE_BOOT_COMPLETED'
uses-permission: name='tech.thorley.thoramp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
```

- **Local playback needs no network** — files opened through SAF, MediaStore, or a direct file URI play from the device.
- **Network is user-initiated** — `INTERNET` is used only for radio/podcast URLs the user adds, or downloads/refreshes they explicitly enable. No analytics, ads, trackers or background phone-home.
- **`RECEIVE_BOOT_COMPLETED`** is merged in by WorkManager so opt-in 24-hour podcast auto-refresh can be rescheduled after reboot. Auto-refresh stays off until the user enables it.
- **HTTPS only** — cleartext traffic is disabled in `network_security_config.xml`; HTTP stream entries are rejected.
- **Still no `RECORD_AUDIO`** — the 19-band FFT Spectrum Analyzer and Oscilloscope read directly from our own PCM stream inside `app/src/main/java/com/thoramp/audio/ThorAudioProcessor.kt`.
- **Location and AD_ID remain absent** — the Gradle gate fails the build if they appear.

---

## Git Commit History (All 7 Phases)

| Commit | Phase & Summary |
| :--- | :--- |
| `69291d9` | **Phase 0**: Offline-only Gradle Kotlin DSL scaffold, privacy manifest gate, Mjölnir + lightning launcher icon |
| `b62317e` | **Phase 1**: Media3 `ThorPlaybackService`, 10-band biquad DSP (`BiquadFilter`, `ThorAudioProcessor`), Radix-2 `FftAnalyzer`, `EqPresets` |
| `7552055` | **Phase 2**: SAF/USB-OTG/MediaStore `LocalFileScanner`, `.m3u`/`.m3u8`/`.pls` `PlaylistCodec`, Room `ThorDatabase`, DataStore `PlayerPrefs` |
| `1faeab6` | **Phase 3**: Classic 2.0 palette, 3D beveled chrome, 7-segment `LedTimeDisplay`, 60fps `SpectrumCanvas`, `MainDeck` & Windowshade mode |
| `2faf782` | **Phase 4**: 10-band `EqualizerDeck` with live Catmull-Rom spline, Preamp + 10 faders, and `EqPresetsDialog` (built-in + custom save/delete) |
| `7fb34d5` | **Phase 5**: `PlaylistDeck` (`ADD`/`REM`/`SEL`/`MISC`/`LIST`), `ThorViewModel`, `TrackInfoDialog`, live `AboutPrivacyDialog`, responsive portrait/landscape `ThorAmpScreen`, `MainActivity` SAF wiring |
| `2a4fca8` | **Phase 6**: Live AOSP Android 15 emulator tests (`ThorAmpInstrumentedTest`), dark edge-to-edge system bars, and untagged MediaStore title polish |

---

## Skin Support (P1)

The UI is now palette-driven instead of reading the `ThorColors` singleton directly:

- `ui/skin/SkinPalette.kt` — 45 color tokens with the exact `ThorColors` member names, plus the heat-ramp interpolation.
- `ui/skin/ThorSkin.kt` — `ThorSkin`, `SkinOrigin`, `LocalThorSkin` CompositionLocal and the built-in catalogue (*Classic Slate*, *Mjölnir Gold*, *Amber CRT*, *Ice Blue*).
- `ui/skin/SkinsDialog.kt` — live palette previews; tap a card to apply instantly.
- `MainActivity` provides the active skin; `PlayerPrefs` persists `skin_id`; the About/Options dialog exposes **SKINS…**.

Default rendering is pixel-identical to Phase 3–5 because `SkinPalette()` defaults to the original `ThorColors` values. `BuiltInSkinsTest` enforces unique ids, heat-ramp endpoints and WCAG contrast for LED/text/button pairs.

**P2 — `.wsz` import** (implemented): SAF `OpenDocument` picker, ZIP validation (10 MB archive cap, 5 MB/entry, 40 MB total, 64 entries, flat whitelist, no path traversal), sprite extraction, palette sampling from `main.bmp`/`cbuttons.bmp`/`text.bmp` plus `viscolor.txt`/`pledit.txt`, contrast-corrected tokens, real `main.bmp` preview thumbnails, per-skin delete, and DataStore persistence. Verified on-device with TopazAmp (1999) and Green-Dimension (2004), including `.cur`/`region.txt`/`text2..5.bmp` edge cases. Authentic sprite rendering is P3–P4: see [docs/winamp-skins-plan.md](docs/winamp-skins-plan.md).

**P3 — authentic main window** (implemented): `WszAtlases` decodes the extracted sprite sheets lazily per active skin; `SkinSprites` holds the canonical Winamp 2.x region table (header/buttons/clutterbar/transport/shufrep/posbar/volume/balance/numbers/nums_ex/playpaus/monoster/text) verified against the Webamp spec and the test corpus. `ClassicSurface` renders the deck at 275×116 design units and scales it uniformly (graphics-layer hit testing preserves gestures). `ClassicMainDeck` blits the skin art, draws the `text.bmp` marquee with 220 ms scrolling, bitmap kbps/kHz, `numbers` clock digits over the skin-painted colon, animated spectrum/oscilloscope into the skin's visualizer well, mapped volume/balance/seek drags, and every transport/toggle hit target. Verified on-device with TopazAmp and Green-Dimension during live playback (time, marquee, spectrum, seek thumb, shuffle/repeat, EQ/PL, About). Windowshade chrome is the remaining P5 polish item.

**P4 — authentic EQ + playlist** (implemented): `ClassicEqDeck` renders `eqmain.bmp` at 275×116 with the skin titlebar/close, ON/AUTO/PRESETS button states, the 113×19 response graph with a live spline, and 11 faders (preamp + 10 bands) using the 28 pre-rendered 14×63 slider backgrounds and 11×11 thumbs; vertical drags and the +12/0/-12 shortcuts are mapped. `ClassicPlaylistDeck` renders a resizable `pledit.bmp` 9-patch — fixed top corners/title, tiled top strip, seam-free stretched side rails, fixed bottom-left/right art with tiled filler, skin window buttons and scrollbar handle — with the skin's ADD/REM/SEL/MISC/LIST buttons wired to the existing menus, `pledit.txt` list colors, and the bottom-bar running time plus mini transport. Verified on a TopazAmp skin in portrait and landscape, including EQ on/off, fader drags, presets, EQ close and playlist close.

**P5 — polish** (implemented): authentic windowshade (`titlebar.bmp` 275×14 shade row, `text.bmp` mini-time, shade position thumb, mini transport/seek hit targets, expand/close buttons); pressed sprite frames for the main transport/shuffle/repeat/EQ/PL and titlebar buttons, the EQ ON/AUTO/PRESETS buttons and the playlist menu buttons; and PNG-only `.wsz` support (sprite lookup tries `.bmp` then `.png` in the archive, sampler, atlases, preview and repository checks). Added `SkinSpritesTest` coverage for all new regions and a PNG fixture verified on-device (`TopazPNG.wsz`). Signed release APK built with the privacy gate and sideloaded over the existing release install on the physical phone without losing data.

**S1 — internet radio** (implemented): replaced the zero-network policy with a no-telemetry policy (INTERNET + ACCESS_NETWORK_STATE, HTTPS-only network config, updated gates/tests/About audit). Added `StreamResolver` (PLS/M3U/HLS/direct, HTTPS-only, 1 MB cap, relative URLs), `ADD → ADD STREAM URL` dialog, Media3 HLS support, live-track persistence (`isStream` + Room migration), and `LIVE` UI states in the main deck, windowshade and authentic `.wsz` renderer. Unit tests cover PLS/M3U/HLS/HTTPS policy.

**S2 — radio polish** (implemented): lightweight ICY/Shoutcast metadata reader (separate connection, first metadata block only) feeds now-playing into the token and authentic marquees. Added the persisted **Wi-Fi only** setting (About + Add Stream dialog) enforced before playing streams, plus BUFFERING / STREAM ERROR / TAP TO RETRY states in the token live strip and the authentic `text.bmp` seek groove. Retry rebuilds the queue item so ExoPlayer leaves its error state. Verified on the emulator: ICY title in the marquee, Wi-Fi-off buffering then error, Wi-Fi-only play rejection message, and recovery after reconnecting. Station artwork is deferred — progressive radio streams do not expose artwork URLs.

**S3 — podcasts** (implemented): RSS 2.0 + iTunes parser (`PodcastFeedParser`) with HTTPS enclosure filtering, lenient date/duration parsing, HTML stripping and XXE hardening; Room v3 adds podcast feed metadata plus `sourceType`/`parentId`/`publishedAt` on queue rows. New Add Podcast dialog, podcast feed storage with ETag/Last-Modified, on-demand **MISC → REFRESH PODCASTS**, and mixed-playlist source filters (`ALL/LOCAL/RADIO/PODCASTS`) with LOCAL/RADIO/PODCAST badges. Token rows show Coil-loaded episode artwork; authentic `.wsz` rows stay text-only with the pledit 9-patch untouched. Verified with the NPR Planet Money feed: 45+ episodes imported, artwork loaded, podcast playback/seek, filters, refresh and persistence across restart. Played/unplayed state and episode downloads are scheduled for S4.

**S4 — downloads & release** (implemented): podcast episodes download into app-private `files/podcasts/` with progress, atomic temp files, a 300 MB cap and local-file playback (`playTrackAt` rebuilds media items so a freshly downloaded episode switches offline immediately). Downloaded rows show ✓ (tap to remove); completed episodes get a played ✓. Feed management (`MISC → MANAGE PODCASTS`) lists feeds with two-step delete and an opt-in 24-hour WorkManager auto-refresh (off by default; worker verified). Room v4 adds `downloadedPath`/`played`; missing downloads self-heal on startup. Verified on-device: download → Wi-Fi off → episode plays from local storage; delete feed removes episodes/downloads; worker runs when enabled. Version bumped to **1.2.1** (versionCode 7). v1.2.1 raises the podcast episode cap from 500 to 2000 after the 1,025-item Changelog feed exposed the truncation; a 501-item parser regression test was added.

---

## Build & Sideload Instructions

```bash
export JAVA_HOME=/home/stephen/.jdks/temurin-21
export PATH="$JAVA_HOME/bin:$PATH"

# Build & run all unit tests + privacy manifest gate
./gradlew testDebugUnitTest verifyNoForbiddenPermissions assembleDebug

# Install onto a connected Android phone via USB debugging
~/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```
