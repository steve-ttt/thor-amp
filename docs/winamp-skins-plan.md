# Winamp Skin Support — Implementation Plan

**Status:** Proposal (rev 2 — authentic renderer is the primary path for `.wsz`)
**Scope:** Built-in Thor-Amp skins + import and application of classic Winamp 2.x `.wsz` skins, fully offline.

---

## 1. Goal & Fidelity Contract

Let the user pick a skin, apply it live, and have it survive restarts. Two classes of skin:

1. **Built-in skins** — token palettes shipped in the APK (cheap, instant switching).
2. **Imported `.wsz` skins** — the real Winamp 2.x format: a ZIP of fixed-size BMP sprite sheets (`main.bmp`, `titlebar.bmp`, `cbuttons.bmp`, `numbers.bmp`, `viscolor.txt`, …).

**Fidelity contract** — what "supporting old-school skins" means here:

- Main deck renders at the canonical **275×116** skin geometry with sprites drawn from the skin's own atlas: titlebar, chassis, transport buttons, sliders, seek bar, clock digits, LEDs. Not a re-tinted Compose approximation.
- EQ deck renders at **275×116** using `eqmain.bmp` (the skin's own fader/button art).
- Playlist uses `pledit.bmp` chrome and is **resizable**, exactly like Winamp's own playlist window; the skin's scrollbar sprites are used.
- Windowshade uses the skin's shade-mode titlebar rows.
- Decks are scaled as a unit (smooth fit by default, optional integer pixel-perfect mode). Sprites are never stretched independently of the deck.
- Where the app genuinely differs from Winamp 2 (our FFT sits in the spectrum box, our playlist is a live list, Unicode track titles need a system font), the plan states it explicitly rather than pretending pixel-perfection.

Everything else — palette tokens — exists so that an incomplete or corrupt `.wsz` still yields a usable player instead of a broken screen.

Hard constraint: **no network access**. Skins enter the app only through the Android Storage Access Framework.

### Honest limits

| Winamp 2 behaviour | Thor-Amp v1 |
| :--- | :--- |
| 275×116 pixel-exact windows | Yes, scaled to fit; optional integer scale |
| All sprites from the skin | Yes for main/EQ/playlist chrome, transport, sliders, digits, LEDs |
| Bitmap font for every label | Chrome/clock/ASCII yes; track titles and Unicode fall back to system mono |
| `text.bmp` glyph set | Used where ASCII-only; unsupported glyphs render via Compose |
| `region.txt` shaped windows | Not supported (rectangular decks) |
| User-resizable playlist | Yes |
| Modern `.wal` skins | Not supported (different format entirely) |

---

## 2. Rendering Modes

```
                    ┌──────────────────────────────┐
                    │        SkinRepository        │
                    │  built-ins + imported .wsz   │
                    └──────────────┬───────────────┘
                                   │ ThorSkin
                    ┌──────────────▼───────────────┐
                    │ LocalThorSkin (CompositionLocal) │
                    └──────┬───────────────┬───────┘
                           │               │
             ┌─────────────▼─────┐   ┌─────▼──────────────────┐
             │ AUTHENTIC mode    │   │ TOKEN mode             │
             │ fixed 275×116     │   │ responsive Compose     │
             │ sprite atlases    │   │ palette only           │
             │ imported .wsz     │   │ built-ins + fallback   │
             └───────────────────┘   └────────────────────────┘
```

| Mode | When used | Geometry | Art source |
| :--- | :--- | :--- | :--- |
| **Authentic** | Imported `.wsz` with usable `main.bmp` | Fixed design units (275×116 main/EQ), uniformly scaled | Skin sprite atlases + bitmap digits |
| **Token** | Built-in skins; imported skin with missing/corrupt sprites; user override | Existing responsive layout | `SkinPalette` tokens |

- The mode is chosen per skin at import time (`SkinOrigin.IMPORTED_WSZ` + `atlases.main != null` → authentic) and can be overridden by the user ("Render: Authentic / Palette") in the skins dialog.
- Built-in skins can also ship an authentic layout later; v1 keeps them token-based so the responsive tablet experience is preserved for the default look.

Rationale: authentic mode is what makes old school skins feel like old school skins; token mode guarantees the app never becomes unusable, and keeps the tablet/landscape layout that the current UI was designed around.

---

## 3. New Files

```
app/src/main/java/com/thoramp/
├── data/skin/
│   ├── ThorSkin.kt            # ThorSkin, SkinPalette, SkinAtlases, SkinOrigin, RenderMode
│   ├── BuiltInSkins.kt        # Classic Slate, Mjölnir Gold, Amber CRT, Ice Blue
│   ├── SkinRepository.kt      # list/install/select/delete, metadata, active-skin cache
│   ├── WszArchive.kt          # ZIP entry validation + atomic extraction (zip-slip safe)
│   ├── WszPalette.kt          # viscolor.txt / pledit.txt parsing + color sampling
│   ├── WszAtlases.kt          # atlas decode + named sprite region table
│   ├── SkinLayout.kt          # canonical 275×116 widget rects for main + EQ
│   └── SkinMetadata.kt        # JSON sidecar (name, source, schemaVersion, capabilities)
├── ui/skin/
│   ├── LocalThorSkin.kt       # CompositionLocal + composable modifiers
│   ├── ClassicSurface.kt      # scaled 275×116 design-unit host (smooth + integer)
│   ├── SpriteDraw.kt          # drawImage src/dst helpers, 9-patch, tiling, tint
│   ├── WszBitmapText.kt       # text.bmp / numbers.bmp glyph renderer (ASCII)
│   ├── ClassicMainDeck.kt     # authentic main deck composition
│   ├── ClassicEqDeck.kt       # authentic EQ deck composition
│   ├── ClassicPlaylistDeck.kt # resizable playlist chrome + list
│   └── SkinsDialog.kt         # picker grid, import, delete, render-mode toggle
└── app/src/test/java/com/thoramp/data/skin/
    ├── WszPaletteTest.kt
    ├── WszArchiveTest.kt      # traversal + size caps
    └── BuiltInSkinsTest.kt
```

Modified files:

| File | Change |
| :--- | :--- |
| `ui/theme/ThorColors.kt` | Values become the `ClassicSlate` palette; add `SkinPalette` type |
| `ui/theme/BevelModifiers.kt` | Convert to `@Composable fun Modifier.*` reading `LocalThorSkin` |
| 11 UI files using `ThorColors.*` | `ThorColors.X` → `skin.X` (~150 call sites) — keeps token mode/full fallback |
| `ui/ThorAmpScreen.kt` | Root `CompositionLocalProvider`; branch per active skin's render mode |
| `data/PlayerPrefs.kt` | Persist `skin_id`, `skin_render_mode`, `skin_schema_version` |
| `state/ThorViewModel.kt` | `skins`, `activeSkin`, `installSkin`, `selectSkin`, `deleteSkin`, `setRenderMode` |
| `ui/decks/ThorDialogs.kt` | `SKINS` entry in About/Options |
| `ui/components/WinampTitleBar.kt` | Long-press title opens skin picker |
| `MainActivity.kt` | `OpenDocument` launcher for skin import |
| `README.md`, `walkthrough.md` | Feature, privacy note, phase log |

---

## 4. Data Model

```kotlin
enum class SkinOrigin { BUILT_IN, IMPORTED_WSZ }
enum class RenderMode { AUTHENTIC, TOKEN, AUTO }

data class ThorSkin(
    val id: String,                        // "classic-slate", "wsz:<sha256-prefix>"
    val name: String,
    val author: String = "",
    val origin: SkinOrigin,
    val renderMode: RenderMode = RenderMode.AUTO,
    val palette: SkinPalette,
    val atlases: SkinAtlases? = null,      // null when no sprite art survived
    val capabilities: SkinCapabilities = SkinCapabilities()
)

data class SkinCapabilities(
    val bitmapDigits: Boolean = false,     // numbers.bmp
    val bitmapFont: Boolean = false,       // text.bmp
    val shadeMode: Boolean = false,        // titlebar shade rows
    val eqExtended: Boolean = false        // eq_ex.bmp
)

data class SkinAtlases(
    val main: ImageBitmap?, val titlebar: ImageBitmap?, val cbuttons: ImageBitmap?,
    val shufrep: ImageBitmap?, val posbar: ImageBitmap?, val volume: ImageBitmap?,
    val balance: ImageBitmap?, val numbers: ImageBitmap?, val playpaus: ImageBitmap?,
    val monoster: ImageBitmap?, val eqmain: ImageBitmap?, val eqEx: ImageBitmap?,
    val pledit: ImageBitmap?, val text: ImageBitmap?
)
```

`SkinPalette` carries ~40 color tokens mirroring today's `ThorColors` (chassis, titlebar, buttons, LCD, LEDs, heat ramp, playlist), plus `heatColor(fraction)`. Property names are identical to `ThorColors` so the token-mode refactor is a per-file find/replace.

`SkinLayout` holds **all** authentic-mode coordinates in one place:

```kotlin
object SkinLayout {
    const val WIDTH = 275f
    const val MAIN_HEIGHT = 116f
    const val EQ_HEIGHT = 116f
    // Widget rects in skin design units (verified against the Winamp 2 skin spec)
    val titlebar   = Rect(0f, 0f, 275f, 14f)
    val clock      = Rect(...)   // numbers.bmp digits area
    val spectrum   = Rect(...)
    val marquee    = Rect(...)
    val bitrate    = Rect(...)
    val volume     = Rect(...)
    val balance    = Rect(...)
    val eqButton   = Rect(...)
    val plButton   = Rect(...)
    val seek       = Rect(...)
    val cbuttons   = Rect(...)   // 5 transport + eject
    val shuffle    = Rect(...)
    val repeat     = Rect(...)
    // EQ deck: preamp, 10 faders, on/auto/presets
}
```

Sprite source rects are likewise named constants in `WszAtlases` (e.g. `CButtons.PLAY_NORMAL`), unit-tested against the fixture skin. A debug overlay can outline every region to catch coordinate mistakes.

---

## 5. `.wsz` Parsing & Import

### 5.1 Format reference

Winamp 2 skins are ZIPs of fixed-size BMPs. Reference dimensions (validate as minimums, never assume exact):

Observed sizes from two real skins (TopazAmp 1999, Green-Dimension 2004). Treat these as
**minimum bounds and derive frame counts from the actual sheet dimensions** — never
hardcode a single size:

| File | Observed size | Contents |
| :--- | :--- | :--- |
| `main.bmp` | 275×116 | Window background art; also the palette source |
| `titlebar.bmp` | 275–344×87 | Active/inactive titlebar, shade titlebar, window buttons |
| `cbuttons.bmp` | 136×36 | Transport buttons, 2 rows (normal/pressed) |
| `shufrep.bmp` | 92×85 | Shuffle/repeat/EQ/PL toggle states (4 columns × states) |
| `posbar.bmp` | 307×10 | Seek groove + thumb |
| `volume.bmp` | 68×419–433 | Volume slider frames (vertical strip of 28 frames) |
| `balance.bmp` | 47–68×419–433 | Balance slider frames |
| `numbers.bmp` / `nums_ex.bmp` | 99×13 / 108×13 | 9×13 seven-segment digit sheets; `nums_ex` often replaces `numbers` |
| `playpaus.bmp` | 42×9 | Play/pause/stop indicators |
| `monoster.bmp` | 56–58×24 | mono/stereo LEDs |
| `eqmain.bmp` | 275×315 | EQ background, sliders, buttons (panel 1 = 275×116) |
| `eq_ex.bmp` | 275×56–82 | EQ windowshade + extended states |
| `pledit.bmp` | 280×186 | Playlist chrome, scrollbar sprites |
| `text.bmp` | 155×18 | 5×6 bitmap font, 3 rows; `text2..5.bmp` variants may exist |

Sidecars: `viscolor.txt` (24-line spectrum palette), `pledit.txt` (`Normal=`/`Current=`/`NormalBG=`/`SelectedBG=`/`MBFG=`/`MBBG=` RGB triplets), `region.txt` (skipped in v1).

Real-skin field notes from the test corpus (`TopazAmp1-2.wsz` 1999, `Green-Dimension-V2.wsz` 2004):

- Case is not reliable — entries appear as `Main.bmp`, `CBUTTONS.bmp`, `Eqmain.bmp`; match case-insensitively.
- `titlebar.bmp` can be 344 px wide, not 275 — tile the extra grip art instead of assuming a fixed width.
- `nums_ex.bmp` frequently replaces `numbers.bmp` (both 99×13 and 108×13 variants exist).
- `volume.bmp`/`balance.bmp` are tall frame strips (419–433 px), not single 13 px sliders.
- `shufrep.bmp` is 92×85 in both corpus skins — region math must come from sheet dimensions.
- `eq_ex.bmp` heights vary (56, 82); `text2..5.bmp` alternate fonts may be present.
- Archive also contains `.cur` cursors and `region.txt` — both ignored in v1 without aborting the import.

### 5.2 Import pipeline (`WszArchive`)

1. `ContentResolver.openInputStream(uri)` → temp file in `cacheDir`, hard cap 10 MB while copying.
2. Validate ZIP: ≤ 64 entries, no absolute paths, reject `..` and symlinks, ≤ 5 MB per entry, ≤ 40 MB uncompressed total.
3. Extract only whitelisted filenames (case-insensitive) into `filesDir/skins/<sha256-prefix>.tmp/`, then atomic rename.
4. Decode each BMP/PNG with `BitmapFactory` using `inJustDecodeBounds` first; reject > 4096 px per side; decode `ARGB_8888`; isolate failures per file.
5. Build palette (`WszPalette`), atlases (`WszAtlases`), capabilities, and the JSON sidecar.
6. Persist selection, emit `ThorSkin`, dismiss the picker, flash `"Skin applied: <name>"`.

All work on `Dispatchers.IO` with a cancel-safe error path. A failed import leaves no partial directory.

### 5.3 Palette extraction (`WszPalette`)

Priority per token:

1. Explicit metadata — `pledit.txt` playlist colors, `viscolor.txt` heat ramp (24 colors → 5 stops).
2. Deterministic sampling from `main.bmp` — quantize, skip pure background, classify by luminance/saturation, pick representatives for chassis top/mid/bottom, button face, borders, titlebar gold.
3. Contrast correction — LED vs LCD ≥ 4.5:1, text vs chassis ≥ 3:1; failing pairs fall back to the matching Classic Slate token.
4. Nothing usable → Classic Slate palette while keeping the skin name/atlases (partial support).

The palette is what token mode and all dialogs use, so this extraction matters even in authentic mode (dialogs, About, playlist rows).

### 5.4 Security

- Archive paths are never used for writes; destination names are generated.
- Ignore `.exe`/`.dll`/`.url`, nested archives, unknown entries.
- Dimension/size caps + `justDecodeBounds` prevent decompression bombs.
- `java.util.zip` only — no new dependency, no network.

---

## 6. Token-Mode Refactor (enabling work, zero visual diff)

1. `SkinPalette` + `ThorSkin.ClassicSlate` replicating current `ThorColors` exactly.
2. `val LocalThorSkin = staticCompositionLocalOf { ThorSkin.ClassicSlate }`.
3. Modifiers become composable so they can read the local skin:
   ```kotlin
   @Composable fun Modifier.winampChassis(): Modifier
   @Composable fun Modifier.winampRecessedLcd(...): Modifier
   @Composable fun Modifier.winampButtonSurface(pressed: Boolean): Modifier
   ```
4. Add `val skin = LocalThorSkin.current` in each composable; replace `ThorColors.X` → `skin.X`.
5. Keep `ThorColors` as the default value source (deprecated alias).
6. Gate: `./gradlew testDebugUnitTest verifyNoForbiddenPermissions assembleDebug` + screenshot comparison.

**Acceptance:** default skin is visually identical to today.

---

## 7. Built-in Skins & Picker

Four token-only skins in `BuiltInSkins.kt`:

| Id | Name | Look |
| :--- | :--- | :--- |
| `classic-slate` | Classic Slate | Current Thor-Amp look (default) |
| `mjolnir-gold` | Mjölnir Gold | Gold chassis, bronze bevels, amber LEDs |
| `amber-crt` | Amber CRT | Near-black chassis, amber phosphor digits |
| `ice-blue` | Ice Blue | Cool steel chassis, cyan LEDs |

### `SkinsDialog`

- Winamp-chassis modal with `WinampTitleBar("SKINS")`.
- Grid of preview cards: each renders a live mini preview (titlebar + LCD + buttons) from that skin — for imported skins the preview is `main.bmp` scaled down, which is free and accurate.
- Per-card: name, origin badge (`BUILT-IN` / `WSZ`), active LED.
- Actions: `APPLY`, `IMPORT .WSZ…`, `DELETE` (imported only), `RENDER: AUTHENTIC / PALETTE` toggle for imported skins.
- Entry points: `SKINS` in About/Options (opened by the `O` clutter letter / titlebar bolt). Titlebar long-press is wired in P2 alongside import.
- Import uses `ActivityResultContracts.OpenDocument` (`application/zip`, `application/x-winamp-skin`, `application/octet-stream`, `*/*`); no persistable permission needed since the archive is copied.

### Persistence

DataStore keys: `skin_id`, `skin_render_mode`, `skin_schema_version`. Startup resolves the selection; missing/corrupt skin → fall back to `classic-slate`, clean the stale dir, flash a status message.

---

## 8. Authentic Renderer

### 8.1 Scaling host (`ClassicSurface`)

```kotlin
@Composable
fun ClassicSurface(
    designWidth: Float,
    designHeight: Float,
    integerScale: Boolean = false,
    content: @Composable (scale: Float) -> Unit
)
```

- `BoxWithConstraints` computes `fit = min(maxWidth / designWidth, maxHeight / designHeight)`.
- Smooth mode: `scale = fit`. Integer mode: `scale = floor(fit)`, clamped ≥ 1.
- Hosts a fixed `Modifier.requiredSize(designWidth.dp, designHeight.dp)` subtree with `graphicsLayer(scaleX = scale, scaleY = scale, transformOrigin = TopLeft)`, inside a correctly sized outer Box.
- Compose's `graphicsLayer` transforms hit testing, so existing drag/tap gestures work unscaled.
- Use `LocalDensity` so 1 design unit = 1 dp at scale 1 (dp→px density still applies; sprites are drawn in px within the canvas at design size).

### 8.2 Main deck composition

Fixed positions from `SkinLayout`; each widget draws skin sprites behind/under its Compose overlay:

| Region | Sprite source | Rendering |
| :--- | :--- | :--- |
| Chassis | `main.bmp` | `drawImage` 1:1 at design size (no stretching) |
| Titlebar | `titlebar.bmp` | Active/inactive strip + `SHADE`/`CLOSE` buttons; title text from `text.bmp` or Compose mono |
| Clock | `numbers.bmp` | Digit blits, `:` and `-` glyphs; play/pause/stop sprite from `playpaus.bmp` |
| Spectrum | `viscolor.txt` + `main.bmp` well | Existing FFT canvas rendered into the skin's spectrum rect, colored from the 24-entry ramp |
| Marquee | `text.bmp` (ASCII) | Sprite glyphs; Unicode falls back to Compose text clipped to the rect |
| Bitrate / kHz / mono-stereo | `numbers.bmp`, `monoster.bmp` | Digit + LED sprites |
| Volume / Balance | `volume.bmp`, `balance.bmp` | Frame strip tiled; thumb sprite; drag math reused |
| EQ / PL toggles | `shufrep.bmp` | 4-state sprites, hit target = sprite rect |
| Seek | `posbar.bmp` | Groove tiled, thumb at progress |
| Transport | `cbuttons.bmp` | Normal/pressed sprites; play state uses `playpaus.bmp` |
| Shuffle / Repeat | `shufrep.bmp` | 4-state sprites |
| Windowshade | `titlebar.bmp` shade rows | Compact mode; falls back to the current Compose mini-bar if absent |

Buttons keep invisible Compose `clickable`/`pointerInput` overlays of the right design size, so accessibility, ripples (disabled) and 48 dp minimum targets in token mode are preserved.

### 8.3 EQ deck

- `eqmain.bmp` panel 1 (275×116) as the background.
- Fader thumbs/grooves and ON/AUTO/PRESETS buttons drawn from `eqmain.bmp` sprite positions.
- The live response spline and 10 faders stay custom-drawn but positioned from `SkinLayout`, colored from `viscolor.txt`.
- `eq_ex.bmp` shade/extended states used when present.

### 8.4 Playlist deck

- Winamp's playlist window is resizable, so this deck keeps variable width/height.
- `pledit.bmp` drawn as a **9-patch**: titlebar strip tiled, borders/corners 1:1, scrollbar sprites for track/thumb, bottom bar tiled.
- Track rows use `pledit.txt` colors (`Normal`, `Current`, `NormalBG`, `SelectedBG`) and the system mono font; bitmap font is optional for the control labels (ASCII only).
- Minimum size clamps to the skin's 280×186 design size; below that, scale down.

### 8.5 Performance

- Decode once at import; only the active skin's bitmaps are held (≈1–3 MB ARGB).
- All sprites use `drawImage(srcOffset, srcSize, dstOffset, dstSize, filterQuality = None)` within a design-size canvas — no per-frame allocation.
- `graphicsLayer` scaling is GPU-composited; the 60 fps FFT canvas is unaffected.
- Skin switch releases the old `ImageBitmap`s.

---

## 9. Token Mode (fallback & built-ins)

Unchanged from the current UI: responsive decks, `LocalThorSkin` palette, composable bevel modifiers. This is what renders when:

- the active skin is built-in,
- an imported skin lacks `main.bmp`/sprites,
- the user overrides to "Palette",
- the device layout (e.g. wide tablet) is better served by the flexible layout.

Because every component already consumes the palette, an imported skin still feels themed even in token mode.

---

## 10. Privacy & Product Guarantees

- No new permissions; import is SAF-only. Manifest and both Gradle privacy gates untouched.
- Skins are local files; nothing is fetched, previewed remotely, or linked out.
- About/Privacy gains: **"Skins are stored on-device. Thor-Amp never fetches skins from the internet."**
- README feature list and `walkthrough.md` phase entry updated.

---

## 11. Testing

**Unit (JVM)**

- `WszPaletteTest` — `viscolor.txt`/`pledit.txt` parsing: RGB triplets, comments, CRLF, missing/malformed keys.
- `WszArchiveTest` — zip-slip, absolute paths, size/entry caps, unsupported-only archives, partial skins.
- `BuiltInSkinsTest` — all tokens set, contrast ratios, unique ids, heat-ramp monotonicity.
- `SkinLayoutTest` — widget rects within 275×116, non-overlapping where required, sprite rects within atlas bounds for the fixture skin.
- `SkinRepositoryTest` — install/list/select/delete, atomic rename, corrupt sidecar recovery.

**Instrumented**

- Import `androidTest/assets/fixture.wsz`; assert authentic mode is selected, titlebar/clock pixels change, selection persists across recreation.
- Apply built-in skins; assert token-mode colors on titlebar/LCD.
- Existing deck/EQ/privacy tests still pass.

**Manual**

- Three real skins: complete, palette-only, corrupt.
- Phone portrait + landscape, tablet; all three decks; windowshade; seek/volume drag in scaled authentic mode.
- Cold start with imported skin; delete skin dir → graceful fallback.

---

## 12. Work Passes

Estimates are **agent build/test passes**, not human developer-days. Each pass ends with a compiling, installable APK and a green `testDebugUnitTest verifyNoForbiddenPermissions assembleDebug`. The only genuinely uncertain work is sprite-coordinate verification against real `.wsz` files; everything else is mechanical.

| Pass | Scope | Exit criteria |
| :- | :--- | :--- |
| **P1** Foundation + built-ins | `ThorSkin`/`SkinPalette`/`LocalThorSkin`, composable bevel modifiers, migrate `ThorColors` sites, 4 built-in palettes, `SkinsDialog`, DataStore persistence, entry points | Default skin pixel-identical; skin picker switches built-ins live and survives restart |
| **P2** `.wsz` import (palette) | SAF launcher, `WszArchive` (zip caps/traversal), `WszPalette` (`viscolor`/`pledit` + `main.bmp` sampling), repository install/delete, fallbacks | Real `.wsz` imports and themes the existing UI; corrupt archives fail gracefully |
| **P3** Authentic main deck ✅ | `SkinSprites` region table, `ClassicSurface` scaled host, `WszAtlases` loader, sprite chassis/titlebar/transport/sliders/seek/clock, bitmap marquee/kbps/kHz/font, 60fps spectrum, full gesture mapping | Imported skin renders its own 275×116 art with working gestures — verified on-device |
| **P4** Authentic EQ + playlist ✅ | `eqmain` deck with real 28-state faders, ON/AUTO/PRESETS, response graph; resizable `pledit` 9-patch chrome with skin ADD/REM/SEL/MISC/LIST buttons, scrollbar and transport | All three decks skinned — verified on-device |
| **P5** Polish ✅ | Authentic windowshade (shade titlebar + bitmap mini-time + position thumb), pressed sprite frames for transport/toggles/EQ/playlist buttons, PNG-only `.wsz` sprite support, tests/docs/release gates | Release APK signed and gates pass |

**Ship-early point: end of P2.** ✅ Done — chooser, `.wsz` import, palette extraction, thumbnails, delete and persistence.
**P3 done.** ✅ Imported skins now render their real 275×116 main window: skin titlebar/buttons, transport, sliders, seek, volume/balance frames, `numbers`/`nums_ex` clock digits, `playpaus`, `monoster`, `text.bmp` marquee/kbps/kHz, and the live spectrum tinted from the skin palette.
**P4 done.** ✅ Authentic EQ: `eqmain.bmp` background/titlebar, ON/AUTO/PRESETS sprites, response graph and 11 faders using the 28 pre-rendered 14×63 slider states with 11×11 thumbs. Authentic playlist: resizable `pledit.bmp` 9-patch (fixed corners, tiled top/bottom, seam-free stretched rails), skin ADD/REM/SEL/MISC/LIST buttons with the existing menus, skin scrollbar handle, `pledit.txt` list colors and bottom-bar running time/transport. **P5 done.** ✅ Authentic windowshade bar (`titlebar.bmp` shade row, bitmap mini-time, shade/close buttons, mini transport and seek hit targets), pressed frames for the main transport/shuffle/repeat/EQ/PL/titlebar buttons and the EQ/playlist buttons, and PNG-only `.wsz` archives (all sprite lookups try `.bmp` then `.png`). Unit tests, both privacy gates and the signed release build pass.

### What actually costs time

1. **Sprite coordinates.** The Winamp 2 spec is public, but atlas offsets vary slightly across skin vintages. P3 needs 1–2 real `.wsz` files plus a fixture to verify named rects. This is discovery, not typing.
2. **Build/run verification.** Each pass needs at least one assemble + on-device screenshot to catch layout drift that compiling cannot.
3. **Not the refactor.** ~150 `ThorColors` references across 13 files is a mechanical rewrite; it is not a multi-day item.

If you have a couple of `.wsz` files handy, point me at them and P3 becomes mostly mechanical too.

Every pass is independently shippable and gated by `testDebugUnitTest verifyNoForbiddenPermissions assembleDebug`.

---

## 13. Risks & Mitigations

| Risk | Impact | Mitigation |
| :--- | :--- | :--- |
| 275-wide art too small/large on some screens | Usability | Uniform scaling to fit, integer mode, stacked decks in portrait |
| Skin layout differs from our widget positions | Misaligned art | All rects in one `SkinLayout`, fixture-based tests, debug region overlay |
| Unicode titles vs bitmap font | Garbled text | ASCII bakes from `text.bmp`; fallback to system mono with palette colors |
| Incomplete/corrupt `.wsz` | Broken UI | Per-entry isolation, atomic install, palette-only fallback, render-mode override |
| Zip bomb / huge images | OOM/ANR | Entry + size + dimension caps, `justDecodeBounds`, IO dispatcher |
| Unreadable color combinations | Usability | Contrast correction at extraction; minimum-ratio clamp |
| 150-site token refactor regressions | Visual drift | P1 no-op by design; screenshot diff; `ThorColors` remains default source |
| Sprite coordinate errors | Broken controls | Named region table, fixture tests, debug outline toggle |
| `.wsz` variants (PNG sprites, `eq_ex`, region masks) | Partial skins | BMP+PNG decode, nullable atlases, `region.txt` documented as unsupported |

---

## 14. Out of Scope (v1)

- Modern Winamp 5 freeform `.wal` / XML skins.
- `region.txt` non-rectangular window masks.
- AVS/plugin windows, animated cursors, video/gen windows.
- Downloading skins or an in-app store (violates zero-network design).
- Exporting/editing skins.
