# Mugi Reader

Android player for dramas and anime with subtitles you can scan. Video plays through mpv (libmpv), the current line is drawn as text, and tapping a word looks it up in your Yomitan dictionaries with Hoshi Reader's engine. Japanese and Chinese each have their own dictionary set.

Next: an EPUB reader and a manga reader in the same app (`docs/roadmap.md`).

Part of the **milk** organization (tools for language learning). GPL-3.0-or-later.

## Using it

- **Open video** plays one file. **Add folder** gives the app a folder of episodes; subtitles next to a video (`Name.ja.srt`, `Name.zh.ass`, `Name.en.srt`) load on their own, and text tracks inside MKV files work too.
- **Tap zones** while watching: left third goes back a line (or restarts the line if more than a second of it has played), right third goes to the next line, the middle shows the controls. There is a dead band between zones.
- **Swipe** left or right anywhere to move one line, like `Ctrl+←/→` in mpv.
- **Tap a character** of the subtitle to look up the text from there. The video keeps playing unless "Pause when I tap a word" is on in Settings.
- **Second line:** an English track shows above the scanned line automatically. Change it in the Tracks panel.
- **Timing:** the timer button opens "Previous/Next line starts now" and ±100 ms. The offset is saved per video.
- **Dictionaries:** Home → book icon. Pick 日本語 or 中文 and import Yomitan `.zip` files (term, frequency, pitch, kanji). The dictionary set follows the subtitle language; the chip in the player switches it per video.

## Install

`app/build/outputs/apk/release/app-release.apk` (arm64, signed with the debug key) after `./gradlew assembleRelease`. Debug builds install as "Mugi Debug" next to it.

## Build

```sh
git submodule update --init --recursive     # hoshidicts and its dependencies
python3 tools/fixtures/build_fixtures.py    # test fixtures (needs ffmpeg)
export JAVA_HOME="$(mise where java@temurin-21)" ANDROID_HOME="$HOME/Android/Sdk"
./gradlew assembleDebug testDebugUnitTest
./gradlew connectedDebugAndroidTest         # with an emulator or phone attached
```

Needs JDK 21, Android SDK platform 37.1, build-tools 37, NDK 29.0.14206865 and CMake 3.31.6. See `docs/testing.md`.

## How it's built

Spec-driven: `CLAUDE.md`, `docs/specs/`, `docs/adr/`. Prior art and why this is not a fork: `docs/research-existing-solutions.md`.

| Part | Source | License |
| --- | --- | --- |
| Playback | [mpv-android](https://github.com/marlboro-advance/mpv-android) libmpv build (as in mpvEx) | LGPL-2.1+ (mpv GPL-2.0+, FFmpeg GPL-3.0+) |
| Dictionary engine | [hoshidicts](https://github.com/Manhhao/hoshidicts) via [hoshidicts-kotlin-bridge](https://github.com/HuangAntimony/hoshidicts-kotlin-bridge), submodule | GPL-3.0 |
| Structured-content rendering | ported from Hoshi Reader Android's `popup.js` | GPL-3.0 |
| Fonts | Space Grotesk, JetBrains Mono | OFL-1.1 (`docs/licenses/`) |

## Bundled content (personal build)

`python3 tools/bundle/fetch_dictionaries.py` downloads Jitendex (Japanese, CC BY-SA 4.0, Stephen Kraus, jitendex.org) and CC-CEDICT for Yomitan (Chinese, CC BY-SA 4.0 data from MDBG, converter by MarvNC). `python3 tools/bundle/make_samples.py` cuts two 50 s samples with subtitles from `/mnt/media`. Both write to the gitignored `app/bundled/`, and the next build ships them: on first launch the app imports the dictionaries and adds a Samples folder. Never publish an APK built with the samples (ADR-0006).
