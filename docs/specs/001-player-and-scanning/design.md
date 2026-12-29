# 001 Design

Status: approved by the owner's delegation on 2026-12-27 ("keep working until you reach a usable app and test it"). Satisfies the requirements in `requirements.md`.

## 1. Architecture (FR-01 to FR-12, C-02)

One Gradle module `app`, package `app.mugi.reader`. Kotlin, Jetpack Compose, Material 3 as a base. Dependency wiring is a hand-written `AppContainer` (no Hilt: the app is small, and Hilt adds a code-generation step to every build; C-02 amended, see requirements changelog).

```
core/      pure Kotlin, JVM-testable, no Android imports
player/    libmpv wrapper (MpvEngine) and PlayerController (state, intents)
dict/      hoshidicts bridge, dictionary import, profiles, lookup, popup HTML
data/      DataStore settings, resume positions, offsets, last-used profile
ui/        Compose theme, Home, Player, Settings, Popup
```

Rule: everything with a decision in it lives in `core/` so it can be tested on the JVM without a device. `player/` and `dict/` are thin adapters over native libraries.

## 2. Core (pure) units and their seams

| Unit | Satisfies | Contract |
| --- | --- | --- |
| `CueText.clean(raw)` | FR-04 | Strips ASS override blocks `{...}`, converts `\N` and `\n` to newlines, strips `<i>`/`<b>`/`<font>` tags, trims. Keeps text otherwise. |
| `LookupText.from(cue, index)` | FR-05 | Text from the tapped character offset to the end of the line (code points, not UTF-16 units). |
| `TapZones.classify(x, width, cfg)` | FR-06 | Left, Middle, Right or Dead. Default 35/30/35 with a 3% dead band each side of each boundary. |
| `GestureInterpreter` | FR-06, FR-07 | Input: tap(x, onCueChar?) or swipe(dx, dy, duration). Output: `Intent` (`PreviousCue`, `NextCue`, `ToggleControls`, `Scan(index)`, `None`). Tap on cue char beats zones. Swipe needs `abs(dx) > 48dp` and `abs(dx) > 2*abs(dy)`. |
| `SubtitleFileMatcher` | FR-03 | From a video file name and sibling names, returns subtitle files with language tags (`Name.en.srt`, `Name.zh-CN.ass`, `Name.srt`). Fuzzy like mpv `sub-auto=fuzzy`: sibling name starts with the video's base name. |
| `LanguageResolver` | FR-08 | Subtitle language tag to profile (`ja`, `zh`) or null; null falls back to last used. |
| `OffsetModel` | FR-09 | `alignTo(cueStart, now)`, `nudge(ms)`; offset in ms. |
| `ResumePolicy` | FR-01 | Offer resume when position > 5 s and < duration - 10 s. |
| `StructuredContent.toHtml(json)` | FR-05 | Converts Yomitan structured-content to HTML, with a whitelist of tags and styles. |

## 3. Player (FR-02, FR-03, FR-04, FR-06, FR-07, FR-09, ADR-0002, ADR-0003)

`MpvEngine` wraps `is.xyz.mpv.MPVLib` (marlboro-advance `mpv-android` 1.0.0, LGPL-2.1, from Maven Central, as mpvEx does). Options: `sub-visibility=no` (mpv never draws subtitles, ADR-0003), `hwdec=mediacodec-copy` (falls back to software), `vo=gpu`, `gpu-context=android`, `keep-open=yes`.

- The cue comes from the observed `sub-text` string property. `sub-start` and `sub-end` give timing. An empty `sub-text` means no cue.
- Cue navigation uses the app's own cue index (`core/CueIndex.kt`, ADR-0005) with mpv's `sub-seek` semantics from OQ-03, then `seek <start+delay> absolute+exact`. It falls back to `sub-seek` only while an embedded track is still being indexed.
- Tracks come from `track-list` (node). Selecting sets `sid`; secondary uses `secondary-sid` (FR-10).
- External subtitle files are added with `sub-add <path> select <title> <lang>`.
- Offset uses `sub-delay` (seconds). `OffsetModel` computes it; mpv applies it.
- File access: the picker returns a `content://` URI. mpv-android reads it with `fdclose://` (mpv closes the descriptor) after `ContentResolver.openFileDescriptor`. Sibling subtitles are found through the folder tree grant (SAF `DocumentFile`), not file paths.

`PlayerController` exposes `StateFlow<PlayerUiState>` (position, duration, paused, cue, tracks, controlsVisible) and an `onIntent(Intent)` that the UI feeds. It restores the pre-scan paused state (BR-01).

## 4. Dictionary (FR-05, FR-08, ADR-0004)

- Native library: git submodule `third_party/hoshidicts-kotlin-bridge` (HuangAntimony, branch `codex/hoshidicts-multilingual-bridge`, JNI over `hoshidicts`, GPL-3.0) built with CMake through the app's `externalNativeBuild`. Gradle needs the NDK and CMake from the SDK.
- `DictionaryManager`: imports a Yomitan zip with `HoshiDicts.importDictionary` into `filesDir/dicts/<profile>/<title>`, lists dictionaries, deletes, orders. Term, frequency, pitch and kanji dictionaries are split by what the importer reports.
- `LookupEngine` (interface): `lookup(profile, text): List<Entry>`. `HoshiLookupEngine` is the production adapter; unit tests use a fake.
- Profiles: `ja` and `zh`, each with a lookup session created with `createLookupObject(languageId)`.
- Popup: a WebView, either in the default word popup (anchored above or below the tapped word, `WordPopup` in `ui/PlayerScreen.kt`) or in the side panel style (`LookupPanel`). HTML is built from lookup results, dictionary CSS from `getStyles`, and structured-content from `StructuredContent`. No network, `javaScriptEnabled=false`. Matched headword, reading, frequency badges, pitch pattern text and one glossary block per dictionary.

## 5. Data (FR-01, FR-08, FR-09)

DataStore Preferences for settings (pause on scan, font, size, outline, position, tap zone widths, last profile). `LibraryStore` (`data/Stores.kt`) is a JSON file with folders, recent videos, resume positions, picked tracks and per-track offsets, keyed by the video URI. Track identity: `ext:<file name>` for external files, `emb:<track number>:<lang>:<codec>` for embedded ones (`PlayerController.keyOf`). Nothing leaves the device (NFR-04).

## 6. UI (all FRs, NFR-02)

Visual language follows GTM Lab (`web/app/globals.css`): near-black background `#0D0D0D`, surfaces `#141414`/`#1A1A1A`, 1 dp borders `#1F1F1F`, text `#F5F5F5` and `#9A9A9A`, 12 dp radius, Space Grotesk for headings and JetBrains Mono for numbers and timecodes (both OFL, bundled), one accent. The accent is warm wheat `#E8C46A`, used only for the logo mark, the playback position and the active cue marker. Section colors from GTM Lab (violet `#A78BFA`, sky `#38BDF8`, orange `#FB923C`, pink `#F472B6`, green `#34D399`) tag dictionary categories (term, frequency, pitch, kanji).

Screens:
- **Home:** logo, "Open video" primary button, "Open folder", a resume row with the last video and a progress bar, a list of recent videos, a dictionaries shortcut.
- **Player:** full-bleed video, cue overlay (bottom, outlined text, tappable characters), auto-hiding controls (top: back and title, track and offset sheets; bottom: seek bar with mono timecodes, play/pause, previous cue, next cue, speed). Popup sheet rises from the bottom when scanning.
- **Dictionaries:** profile switch (日本語 / 中文), imported list with counts, import button, per-dictionary enable.
- **Settings:** subtitle font, size, outline, bottom offset, pause on scan, tap zone preview, seek step.

Landscape is the player default. Portrait works (video letterboxed, cue below the video).

## 7. Test seams (agreed by owner's instruction to be deterministic)

| Layer | Tool | What it proves | Requirements |
| --- | --- | --- | --- |
| JVM unit | JUnit 4 | Every `core/` unit, with fixed inputs and expected outputs | FR-03, 04, 05, 06, 07, 08, 09 |
| Instrumented, native | AndroidJUnit4 on emulator | Import fixture Yomitan zips and look up Japanese (with deinflection) and Chinese words, byte-compare the entries | FR-05, FR-08 |
| Instrumented, player | AndroidJUnit4 on emulator | Play a generated MKV with an embedded SRT and an external SRT; at set times (`seek`, `sub-text`), the cue text is exact; `sub-seek ±1` lands on known cue starts | FR-02, FR-03, FR-04, FR-06, FR-07 |
| Compose UI | `createAndroidComposeRule` | Tap on a cue character opens the popup with the expected headword; tap zones call the right intents; pause-on-scan on and off, BR-01 | FR-05, FR-06, BR-01 |
| Agent smoke | mobile-mcp on emulator | Screenshots and taps through install, import, play, scan. Not an assertion layer; evidence only | all |

Fixtures are generated by scripts in `tools/fixtures/` with ffmpeg and Python from fixed text, so the files are reproducible. No test uses the network or the clock for assertions.
