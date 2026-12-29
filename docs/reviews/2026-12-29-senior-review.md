# Review of Mugi Reader 0.3.0

2026-12-29, at `b168435`. Proposals only: nothing here is an owner decision.

## Verdict

The base is good: pure logic is separated and tested (86 JVM tests pass), the ADRs record real findings, and the code is small. Two things need attention before new features. The player loses the user's place in common situations, and the roadmap (EPUB, then manga) leads into the area where free GPL apps are already far ahead.

Recommended order: fix the bugs below, measure on the phone, build spec 006, deepen Chinese. Drop or freeze 003 and 004.

## How this was checked

- **Ran:** the real Kotlin classes on the JVM, with stubs for mpv, Android and hoshidicts.
- **Read:** found in the code or in mpv's manual, not run on a device.
- Not done: no Android build, no emulator, no phone. NFR-01 and NFR-02 of spec 001 are still unmeasured.

## Bugs

| ID | Violates | Problem | Checked |
| --- | --- | --- | --- |
| B-01 | 001 FR-01 | Opening a video overwrites its saved position. Saved 1200 s, opened, closed at 2 s: saved becomes 2 s and resume is never offered again. The 5 s autosave does the same while the 8 s resume pill is still showing. `PlayerController.savePosition` | Ran |
| B-02 | none | Nothing pauses playback on Home, a call or unplugged headphones: no lifecycle, audio focus or "becoming noisy" handling exists. | Read |
| B-03 | 001 FR-02 | A file mpv cannot open leaves a black screen. Only `FILE_LOADED` is handled; `END_FILE` with an error is not. | Read |
| B-04 | 001 FR-01 | A damaged `library.json` loads as empty, and the next save overwrites it: all positions, offsets and folders are gone. `LibraryStore.load` | Ran |
| B-05 | 001 FR-03 | If the picked subtitle file cannot be read, the exception is uncaught and the app crashes. `addSubtitleFile` | Ran |
| B-06 | none | One file descriptor leaks per content-URI video. mpv's manual says `fd://` does not close it; `fdclose://` does, if the URL is used once. The comment in `MediaFiles.mpvPath` says the opposite. | Read |
| B-07 | 001 FR-06 | ASS drawings (`{\p1}m 0 0 l 1 1`) are kept as cues. With 24 drawing events between two lines, "next line" took 25 presses. `SubtitleParserTest` asserts this wrong result. mpv drops drawings from `sub-text`. | Ran |
| B-08 | 001 FR-03, FR-08 | `.ja.sdh.srt`, `.ja.cc.srt` and `.ja.hi.srt` get language `sdh`, `cc`, `hi`, so the Japanese track is not recognized. `Show 1.mkv` also accepts `Show 10.ja.srt`. | Ran |
| B-09 | 001 FR-08 | Touching the profile chip pins the profile for that video forever: nothing in the UI clears the override. Switching to a Chinese track then keeps Japanese. | Ran |
| B-10 | 001 FR-08 | Updating a dictionary moves it to last place: A, B, C becomes B, C, A. `DictionaryManager.save` renumbers by position. | Ran |
| B-11 | 001 FR-08 | Switching the 日本語/中文 tab during a multi-file import sends the remaining files to the other profile. A failed file's message is replaced by the success message. | Read |
| B-12 | 001 FR-03 | UTF-16 subtitles give no index. GB18030 and Shift JIS index with broken text (invisible today, blocks a transcript). SRT files without blank lines collapse into one cue. | Ran |
| B-13 | 001 FR-06, FR-07 | While indexing, the left tap never restarts the line. MP4 embedded text is never indexed, so it always relies on `sub-seek`. | Ran, read |
| B-14 | ADR-0005 | The Matroska reader is meant to skip video but read 74 % of a 181 MB file, because every jump refills a 64 KB buffer. | Ran |

**Status, 2026-12-29:** B-01, B-04, B-07, B-08, B-09, B-10, B-12 and B-14 are fixed on `claude/fix-review-bugs`, each with a JVM test that failed first. The 107 unit tests ran in Gradle with no failures (one skipped: it needs a real MKV). The debug APK builds and the device tests compile; packaging the test APK stopped on a Maven Central rate limit. B-04 keeps the damaged file but does not restore it (005 FR-03). Later, B-03, B-05, B-06, B-11 and B-13 were fixed too, each with a device test that failed first (`ReviewBugsTest`), and all 43 device tests passed on the emulator. B-02 followed as 005 FR-01 (`InterruptionsTest`; 48 device tests pass). Not yet run on the phone.

B-14 measurements, same file, same 60 cues:

| Buffer | Read | Read calls |
| --- | --- | --- |
| 64 KB (today) | 74.1 % | 2,118 |
| 4 KB | 9.7 % | 4,364 |
| 512 B | 1.2 % | 4,389 |

The file is synthetic (1080p, about 8 Mbit/s). This also answers the SMB note in `handoff.md`.

## Spec and code disagree

- 001 FR-04 (must) asks for subtitle color and outline settings. Neither exists, and the index lists only FR-11 and FR-12 as open.
- 001 FR-06 and the glossary say the middle tap also toggles play/pause. It only shows the controls.
- 001 FR-08 says the app ships no dictionaries; ADR-0006 ships two in the personal build.
- The Tracks panel says "Second line · not scanned", but a Japanese or Chinese second line is scannable (FR-10).
- About says 0.1; the app is 0.3.0. `roadmap.md` says 002 is waiting for design; it is built.

## Slop

- `CueBackPolicy`, `seekBy`, `CueIndex.Empty`, `cueIndexForTest` and `MediaFiles.readText` are unused in the app. `CueBackPolicy` even has tests, and it is the rule missing in B-13.
- `MediaFiles.listFolder` has two branches that do the same thing.
- Test hooks are read aloud by TalkBack: `cue:…`, `secondary:…`, `headword:…`, `paused=true`.
- `PlayerScreen` (746 lines) collects the whole state, so each `time-pos` update recomposes the screen. Measure before splitting.
- All 28 commits went straight to `main`, against `CONTRIBUTING.md`, and there is no CI. The JVM tests need no Android SDK and run in under a second.

## Product friction

- With the popup open, tapping another word only closes it. Chimahon shipped the same behavior, treated it as a bug and fixed it (its changelog).
- "Continue watching" starts at 0:00 and asks again.
- "Open video", the main button, cannot see subtitles next to the file. Only "Add folder" can.
- There is no next episode.

## Similar tools

Checked in their repositories, not installed.

| App | Video + Yomitan lookup | EPUB, manga | Anki | Last commit seen |
| --- | --- | --- | --- | --- |
| [Fushi](https://github.com/hajisensai/Fushi) | yes, libmpv, Android and desktop | both | yes, plus its own review | 2026-12-28 |
| [Chimahon](https://github.com/Chimahon/chimahon) | yes, mpv | both, with on-device OCR | yes | 2026-12-28 |
| [Mizune](https://github.com/finchett/Mizune) | yes, Japanese only | no | yes, with line audio | 2026-12-29 |
| [Yukijisho](https://github.com/TougeFighter/Yukijisho) | yes, Mandarin support | both, manga through Mokuro | yes | 2026-12-26 |

`research-existing-solutions.md` concluded that no app combines mpv with Hoshi's engine. Chimahon does (mpv, hoshidicts), so that conclusion is out of date.

What Mugi can still own:

1. **Chinese and Japanese as equals.** No tone-colored pinyin was found in the four codebases.
2. **The whole episode's text at open.** Chimahon's line list reads mpv's `sub-lines`; ADR-0005 found mpv only knows embedded lines it has already read. Not tested side by side.
3. **Small, offline, no accounts.** Fushi and Mizune send daily usage data by default.

## Path

| Step | What | Done when |
| --- | --- | --- |
| 0 | Use Fushi and Mizune for a week on your own episodes | You can say in one sentence why you came back to Mugi. If you cannot, contribute there instead |
| 1 | B-01 to B-14, each with a failing test first, by PR, with CI | A week of daily use without losing your place |
| 2 | Redmi: dropped frames, tap-to-popup time, and spec 005 | NFR-01 and NFR-02 have numbers |
| 3 | Spec 006: replay the lines you looked up | You use it after at least half of your episodes in two weeks |
| 4 | Chinese depth: word boundaries, several readings per word, traditional input | Agreed in its own grill |

- **003 EPUB:** open books in Hoshi Reader instead. Its reader is about 20,000 lines of Kotlin tied to Hilt, and it already accepts EPUB files and `hoshi://search` from other apps.
- **004 manga:** freeze it. If it returns, start from `.mokuro` files, not OCR.
- **Release key:** create it before anyone else installs. Changing it later forces an uninstall, which deletes app data, so backup (005 FR-05) comes first.
- **Bridge licence:** `hoshidicts-kotlin-bridge` has no LICENSE file on the branch in use. Ask its author to add one.
- **Two codebases, one core:** Mugi Desktop reimplements `core/` in C++, and it already handles UTF-16 files and mpv open errors that this app does not. Keep one set of JSON cases (parser, matcher, cue index, pinyin) that both test suites run.
