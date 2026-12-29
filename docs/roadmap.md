# Roadmap

Mugi Reader becomes an all-in-one immersion app: video, books and manga, all scanned with the same Yomitan dictionaries and profiles. Owner decision, 2026-12-27.

| Order | Spec | What | Status |
| --- | --- | --- | --- |
| 1 | 001 | Video player with subtitle scanning and cue navigation | built |
| 2 | 002 | Compact dictionary style (Zhongwen look, tone-colored pinyin) | requirements approved, design next |
| 3 | 003 | EPUB reader, like Hoshi Reader | not started |
| 4 | 004 | Manga reader, like Tachiyomi (Mihon) | not started |
| later | | Network sources (SMB), Anki export | backlog |
| idea | | Scan hardsubbed videos with OCR | parked, not planned |

Desktop: **Mugi Desktop** is a separate app with its own repo and specs, [mugireader/mugi-desktop](https://github.com/mugireader/mugi-desktop) (`~/Dev/milk/mugi-desktop`), Qt/C++ on libmpv, sharing the hoshidicts engine and the visual style. Owner decision 2026-12-28.

Every spec starts with the `sdd` skill. Notes for the grills, gathered so far (not decisions):

## 003 EPUB reader

- Hoshi Reader Android already is this app's EPUB half, on the same stack and license (GPL-3.0): a Rust/UniFFI EPUB parser (`app/src/main/rust/hoshiepub/`), a WebView reader (`assets/hoshi-web/reader/`) with paginated and vertical modes, its lookup popup, bookshelf, progress and statistics. ADR-0004 says copy, not fork: the grill should decide which parts to copy and whether its Rust build (cargo-ndk) is acceptable here.
- The dictionary engine and profiles are already shared (hoshidicts), so scanning works the same as in the player.
- Questions to settle: vertical text and furigana, reading statistics, ッツ/TTU sync compatibility with the owner's Hoshi data, and how the home screen splits Videos / Books / Manga.

## 004 Manga reader

- Tachiyomi's maintained successor is Mihon (Apache-2.0, Kotlin, Compose). Its reader, library and extension system are candidates to copy; extensions are a separate ecosystem and a legal and maintenance question to settle in the grill.
- Scanning manga needs text from images: OCR (for example manga-ocr or a mokuro-style pre-pass) or pre-made mokuro files. This is the largest unknown and needs a spike before requirements: on-device OCR quality and speed for Japanese and Chinese, versus OCR on the desktop.
- Local files first (CBZ, folders of images), like the video player started with local files.

## Idea: scan hardsubbed videos (parked)

Owner idea, 2026-12-28: something like mokuro for videos whose subtitles are burned into the picture. Not planned. Nothing here has been tried.

- **Pre-pass on a computer.** OCR the subtitle area over the whole video and write a timed `.srt` next to it. The player already reads that file, so scanning and line navigation would need no new code. The drawn line would repeat the burned-in one, so it may need its own position or a hidden mode.
- **On the phone, on demand.** OCR the current frame when the user taps the burned-in text. No preparation, but no line navigation either, and speed on the phone is unknown.
- Cheapest first test: run an existing subtitle-extraction tool on one hardsubbed episode and see whether the text is good enough to look words up.
- ADR-0003 rejected OCR for subtitles that exist as text. That still holds; this is only for videos with no text track.
- Shares its main unknown, OCR quality for Japanese and Chinese, with 004.

## Consequences for the code now

- The app shell (`MainActivity` stack navigation, Home) will need sections per media type. Keep new player code in `player/` and shared lookup code in `core/` and `dict/` so the readers can reuse it.
- The word popup (`WordPopup`) and `PopupHtml` are meant to be shared by all three readers.
