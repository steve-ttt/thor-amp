# Thor-Amp — Build Walkthrough & Verification

**Thor-Amp** is a 100% offline, zero-telemetry Android music player inspired by classic 90s desktop audio players, built with Kotlin, Jetpack Compose, and AndroidX Media3.

## Live Screenshots

### Main Player, 10-Band EQ & Playlist
![Thor-Amp playing local WAV audio with 19-band live FFT spectrum analyzer, Mjölnir Thunder 10-band EQ, and classic Playlist](docs/screenshots/thoramp_playing.png)

### Live OS Permission Audit
![Thor-Amp live runtime OS Permission Audit proving zero Internet, Network State, or Microphone permissions](docs/screenshots/thoramp_privacy.png)

---

## Zero-Internet / Zero-Telemetry Proof

Verified automatically at build time (`:app:verifyNoForbiddenPermissions`), in JVM unit tests (`app/src/test/java/com/thoramp/PrivacyManifestTest.kt`), in Android runtime tests (`app/src/androidTest/java/com/thoramp/ThorAmpInstrumentedTest.kt`), and via `aapt2 dump permissions` on the compiled APK:

```text
package: com.thoramp
uses-permission: name='android.permission.FOREGROUND_SERVICE'
uses-permission: name='android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK'
uses-permission: name='android.permission.WAKE_LOCK'
uses-permission: name='android.permission.POST_NOTIFICATIONS'
uses-permission: name='android.permission.READ_MEDIA_AUDIO'
uses-permission: name='android.permission.READ_EXTERNAL_STORAGE' maxSdkVersion='32'
```

- **No `INTERNET` permission** — Android's kernel/SELinux strictly blocks socket creation.
- **No `ACCESS_NETWORK_STATE`** — explicitly stripped even from transitive Media3 manifests via `tools:node="remove"`.
- **No `RECORD_AUDIO` permission** — the 19-band FFT Spectrum Analyzer and Oscilloscope read directly from our own PCM stream inside `app/src/main/java/com/thoramp/audio/ThorAudioProcessor.kt`.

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

## Build & Sideload Instructions

```bash
export JAVA_HOME=/home/linuxbrew/.linuxbrew/opt/openjdk@21
export PATH="$JAVA_HOME/bin:$PATH"

# Build & run all unit tests + privacy manifest gate
./gradlew testDebugUnitTest verifyNoForbiddenPermissions assembleDebug

# Install onto a connected Android phone via USB debugging
~/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```
