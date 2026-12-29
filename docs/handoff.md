# Handoff

State on 2026-12-29, commit at the time of writing: see `git log -1`. Read `CLAUDE.md` first, then this file.

## Start here: open work from the 0.3.0 review

Review and evidence: `docs/reviews/2026-12-29-senior-review.md`. B-01, B-04, B-07, B-08, B-09, B-10, B-12 and B-14 are fixed on `claude/fix-review-bugs`, which is stacked on `claude/senior-review`.

1. **Run the device tests on this branch.** They have not run since the fixes: the cloud session had no emulator. Watch `PlayerFlowTest`, because `PlayerController` changed.
2. **Try the fixes on the phone.** Resume: with a saved position, open and press Back at once; the offer must come back. Ignore the offer and watch past 1:00; the new position must replace the old one. The minute is a guess (`ResumePolicy.KEEP_UNRESUMED_SEC`), to confirm with the owner. Profile chip: pick 中文 then 日本語 on a Japanese track, switch to a Chinese track; it must follow the track.
3. **Fix the open bugs, failing test first:**

| Bug | Where | Notes |
| --- | --- | --- |
| B-05 crash when a picked subtitle cannot be read | `PlayerController.addSubtitleFile` | `cacheSubtitle` throws inside `scope.launch`. Catch it and tell the user; a new `Flash.Kind` is the smallest way |
| B-13 left tap never restarts the line without an index | `PlayerController.cueJump` | `CueBackPolicy` holds the rule but nothing calls it. It needs mpv's `sub-start` and `sub-end`; check them on a device |
| B-03 black screen on a bad file | `PlayerController.event` | Handle `END_FILE` with an error and set `state.error`; `PlayerScreen` already shows it |
| B-06 file descriptor leak | `MediaFiles.mpvPath` | mpv's manual: `fdclose://` closes the descriptor. Confirm by counting `/proc/<pid>/fd` across several opens |
| B-11 tab switch during import | `DictionariesScreen`, `pick` | Read `profile` once before the loop, and keep failures in the final message |
| B-02 nothing pauses playback | player lifecycle | A new requirement (005 FR-01), so it waits for approval |

4. **Grill specs 005 and 006 with the owner.** Both are drafts. 005 C-02 (an interface for mpv) would let `PlayerController` be tested on the JVM, which B-03, B-05 and B-13 need.
5. **Add CI** for `testDebugUnitTest`. There is none.

Merging: PRs are squash-merged, so after the review PR lands, move the fixes with `git rebase --onto origin/main claude/senior-review claude/fix-review-bugs`.

## What exists

Spec 001 (player, subtitle scanning, cue navigation) is built and tested on the Android 16 emulator. Not yet run on the owner's phone (Xiaomi Redmi Note 13 Pro, HyperOS 3).

| Area | Where | Notes |
| --- | --- | --- |
| Pure logic (JVM-tested) | `app/src/main/kotlin/app/mugi/reader/core/` | Pinyin tone parsing (`Pinyin.kt`), tone palettes, popup options (`PopupOptions.kt`), Cue text, lookup text, tap zones, gestures, cue index with mpv `sub-seek` semantics, SRT/ASS/VTT parser, Matroska text-track reader, glossary HTML, popup HTML, timing, profiles |
| Player | `player/` | `MpvSurface` (libmpv options, one owner at a time), `PlayerController` (state, tracks, cue jumps, offsets, scan, memory), `Tracks` |
| Dictionaries | `dict/DictionaryManager.kt` | hoshidicts import/lookup per profile. Two locks: imports never block lookups (an ANR came from one lock) |
| Data | `data/` | `SettingsStore` (DataStore), `LibraryStore` (JSON), `MediaFiles` (SAF), `BundledContent` (first-launch install) |
| UI | `ui/` | Home, Folder, Player (overlay, gestures, word popup, side panel, tracks and timing panels), Dictionaries, Settings. Theme from GTM Lab (`Theme.kt`, `Kit.kt`) |
| Decisions | `docs/adr/0001`-`0006` | Read 0003 (we draw the cue), 0005 (own cue index), 0006 (bundled content) before touching those areas |

## Build and test

Environment and commands are in `docs/testing.md` §4a. In short:

```sh
git submodule update --init --recursive
python3 tools/fixtures/build_fixtures.py          # deterministic test fixtures (ffmpeg)
python3 tools/bundle/fetch_dictionaries.py        # Jitendex + CC-CEDICT, pinned (optional)
python3 tools/bundle/make_samples.py              # sample clips from /mnt/media (optional, owner's machine only)
export JAVA_HOME="$(mise where java@temurin-21)" ANDROID_HOME="$HOME/Android/Sdk" ANDROID_AVD_HOME="$HOME/.config/.android/avd"
./gradlew testDebugUnitTest                        # 107 tests
./gradlew connectedDebugAndroidTest                # 35 tests, emulator mugi-test must be booted
./gradlew assembleRelease                          # app/build/outputs/apk/release/app-release.apk
```

Last green runs: 107 unit tests on 2026-12-29 (one skipped: it needs a real MKV), and 35 device tests on 2026-12-27, before the review fixes (including the real Jitendex and CC-CEDICT tests). Builds that ship to the owner are copied to `~/Dev/milk/dist/` (outside the repo). The latest is `mugi-reader-0.2.0-arm64.apk`.

Gotchas:

- `app/bundled/` is gitignored and holds copyrighted sample clips. Never commit it or publish an APK built with it (ADR-0006).
- `connectedDebugAndroidTest` uninstalls the debug app afterwards.
- mpv calls observers on its own thread while holding a lock; never do work in those callbacks (see `PlayerController.post`).
- libmpv is one instance per process; `MpvSurface.start/stop` hand it over between screens.
- To screenshot a sample on the emulator: `am start -a android.intent.action.VIEW -d file:///data/data/app.mugi.reader.debug/files/Samples/<name>.mkv --es app.mugi.reader.FOLDER file:///data/data/app.mugi.reader.debug/files/Samples --ez app.mugi.reader.START_PAUSED true --ed app.mugi.reader.START_AT 5.5`. Without the FOLDER extra the sibling subtitles are not found.
- Instrumented tests launch the player with the extras `START_AT`, `START_PAUSED` and `SKIP_SETUP` (`MainActivity`).
- Files pushed with `adb` to shared storage only show in the system picker after a media scan: `adb shell content call --method scan_volume --uri content://media --arg external_primary`.

## Not done, and what to do next

1. **Phone validation (NFR-01, NFR-02).** Install on the Redmi, play a 1080p HEVC 10-bit episode (The Bad Kids), measure dropped frames (`hwdec-current` is shown in the Tracks panel) and tap-to-popup time. Record the results in the requirements and close or reopen NFR-01/02.
2. **Remote.** `origin` is https://github.com/mugireader/mugi-reader (public; the `milk` name was taken on GitHub, so the org is `mugireader`). The desktop app lives in https://github.com/mugireader/mugi-desktop.
3. **Open requirements of spec 001.** FR-11 (cue repeat, auto-pause, could) and FR-12 (vertical brightness and volume drags, should).
4. **Spec 002, compact dictionary style** is built (`docs/specs/002-compact-dictionary-style/`): Compact is the default, tone-colored pinyin, furigana, 6-gloss cap, Standard/Pleco palettes, OLED toggle, optional hanzi tone colors (Settings → Dictionary). Open: look at it on the owner's phone, confirm the lightened Pleco colors, and decide whether the `◆` glyph should be dimmer.
5. **Spec 003 EPUB reader, then spec 004 manga reader** (owner's order, `docs/roadmap.md`). The roadmap lists what Hoshi Reader and Mihon offer to copy and the open unknowns (manga OCR needs a spike first).
6. **Backlog:** SMB/network sources (note: the owner's share runs at about 17 MB/s, so the Matroska indexer must read clusters on demand instead of the whole file), then Anki export (far down the backlog).
7. **Release signing.** Release builds use the debug key so updates install over each other on the owner's phone. A real keystore is needed before any public release.

Every new feature starts with the `sdd` skill (grill, requirements, design, plan) under `docs/specs/NNN-name/`.
