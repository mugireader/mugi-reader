# 001 Player with subtitle scanning and cue navigation

Status: approved by the owner's delegation, 2026-12-27 ("keep working until you reach a usable app and test it"). Owner decisions from the grill are recorded below. No blocking open questions remain.

## Context

The owner learns Japanese and Mandarin from dramas and anime, and reads daily with Hoshi Reader on the phone. On the desktop mpv cannot scan its own subtitles, so the owner streams each cue to a texthooker page in Chrome and scans it with Yomitan there. asbplayer showed subtitles as selectable text but lags as a browser player. There is no phone equivalent. See `../../context/owner-workflow.md` and `../../research-existing-solutions.md`.

This spec is the first slice: play a local video with mpv, show the cue as scannable text, look words up with Hoshi's dictionary, and move between cues by touch.

## Owner decisions (grill, 27 Dec)

- **D-01** Play with libmpv. Do not write a player (ADR-0002).
- **D-02** Draw the cue text in the app and hide mpv's subtitle rendering. Losing ASS styling is fine; a custom font replaces it (ADR-0003).
- **D-03** Image-based subtitles are out of scope.
- **D-04** New repository, same stack as Hoshi, copy code as needed (ADR-0004). GPL-3.0-or-later (ADR-0001).
- **D-05** Local files and local subtitles first. Network sources (SMB likely) come in a later spec.
- **D-06** Pausing on scan is a setting. The owner prefers playback to keep going.
- **D-07** Japanese and Chinese are equal targets, with a dictionary profile per language.
- **D-08** Anki is far down the backlog and not in this spec.
- **D-10** A scan starts by tapping a character. No drag-selection of phrases (OQ-01, 27 Dec).
- **D-11** With no language tag on a subtitle, the last used profile applies (OQ-07, 27 Dec).
- **D-12** Test device: Xiaomi Redmi Note 13 Pro, Android 16 (BP2A250605031.83), HyperOS 3.0.308.0 (OQ-02, 27 Dec, model to confirm over adb). Automated tests also run on an emulator.
- **D-09** Tap-zone geometry is not a concern for the owner. We pick defaults and make them adjustable (see FR-06).

## Requirements

| ID | Pri | Requirement |
| --- | --- | --- |
| BR-01 | M | Scanning never loses the user's place. Whatever the pause setting, dismissing the popup returns to the same playback state it had before (playing or paused), unless the user changed it meanwhile. |
| FR-01 | M | **Open a video.** Pick a file with the Android file picker, or browse a chosen folder. The app remembers the last position per video and offers to resume. |
| FR-02 | M | **Playback.** libmpv plays the video with hardware decoding. Controls: play and pause, seek bar, playback speed, audio track, subtitle track. |
| FR-03 | M | **Subtitle sources.** The tracks the user picks (scanned and second line, or off) are remembered per video (rev 2). On load the app picks up external subtitle files next to the video (`Name.<lang>.srt`, `.ass`, `.ssa`, matched by filename, same rule as the owner's mpv `sub-auto=fuzzy`) and the embedded text tracks of the container (MKV). The user can pick another file manually. Text subtitles only (D-03). |
| FR-04 | M | **Cue overlay.** The app shows the current cue of the selected subtitle track as text, drawn by the app. mpv's own subtitle rendering is off. Formatting tags are stripped. Font (including an imported font file), size, color, outline and vertical position are settings. |
| FR-05 | M | **Scan.** Tapping a character in the cue overlay opens the dictionary popup for the text starting at that character (the same lookup behavior as Hoshi's reader). The popup shows Yomitan term, frequency and pitch dictionaries as in Hoshi. Default style: a compact popup by the tapped word that never moves or covers the subtitle lines; the side panel is a second style in Settings (rev 2, 27 Dec). Setting "pause when scanning" is off by default (D-06); when on, the video pauses on scan. |
| FR-06 | M | **Cue navigation by tap zones.** Tapping the left zone restarts the current cue when more than 1 s of it has played (`sub-seek 0`), otherwise goes to the previous cue (`sub-seek -1`), like a Kindle page-back (OQ-03). Tapping the right zone goes to the next cue. Tapping the middle zone toggles the controls and play/pause. A neutral band between zones keeps near-boundary taps from misfiring. Default zones are 35% left, 30% middle, 35% right of the video width (default, confirm), and the cue overlay always takes taps on its text first. |
| FR-07 | M | **Cue navigation by swipe.** A horizontal swipe over the video moves to the previous or next cue, exactly like `Ctrl+Left/Right` in mpv (`sub-seek -1` and `sub-seek 1`, no restart rule). |
| FR-08 | M | **Dictionaries and profiles.** The user imports Yomitan dictionary zips (term, frequency, pitch, kanji). There is a profile for Japanese and one for Chinese, each with its own dictionary set. The profile is picked from the subtitle track's language and can be overridden per video and in settings. The app ships no dictionaries. |
| FR-09 | S | **Subtitle timing.** From the controls the user can align the current time to the previous or next cue (sets the offset so that cue starts now) and nudge the offset by 100 ms. The offset is remembered per video and per subtitle track (rev 2). (asbplayer's model, `../../research-existing-solutions.md`.) |
| FR-10 | S | **Second subtitle track.** The user can show a second track (for example English with Chinese). By default it sits at the top of the screen and the scanned line at the bottom, like the owner's mpv `dual-subs.lua`; a setting stacks it above the scanned line instead. English is picked automatically. A second line in Japanese or Chinese is scannable with its own dictionary (rev 2, 27 Dec). |
| FR-11 | C | **Cue repeat and auto-pause.** Repeat the current cue, or pause at the end of each cue. |
| FR-12 | S | **Other gestures.** Time seeking uses the seek bar, and horizontal swipes are reserved for cue navigation (FR-07). Vertical drags on the left and right halves change brightness and volume (default, confirm). |
| W-01 | W | Network sources (SMB, WebDAV, HTTP). Next spec. |
| W-02 | W | Anki card creation. Later spec. |
| W-03 | W | Image-based subtitles (PGS, VobSub) and ASS typesetting. Not planned (D-02, D-03). |

## Non-functional requirements and constraints

| ID | Requirement |
| --- | --- |
| NFR-01 | 1080p HEVC and H.264 (10-bit included) play without dropped-frame stutter on the Redmi Note 13 Pro (D-12), with hardware decoding on when available. |
| NFR-02 | From tap to popup visible takes under 300 ms for a lookup on a warm dictionary (default, confirm), measured on the owner's phone. |
| NFR-03 | A cue navigation (tap or swipe) shows the new cue within 500 ms. |
| NFR-04 | Works offline. The app makes no network calls in this spec. |
| NFR-05 | Android 8.0 (API 26) or newer, arm64-v8a (same floor as Hoshi, default, confirm). |
| C-01 | GPL-3.0-or-later. Copied code keeps its license and attribution (ADR-0001, ADR-0004). |
| C-02 | Kotlin, Jetpack Compose, manual dependency wiring (no Hilt, see changelog). libmpv for playback, `hoshidicts` for dictionary queries (ADR-0002, ADR-0004). |
| C-03 | Tests do not reach the network. |

## Assumptions

- A-01 `sub-text`, `sub-start` and `sub-end` from libmpv are available for both external and embedded text tracks and update on seek. To verify in the first spike.
- A-02 The owner's dictionaries are standard Yomitan zips that `hoshidicts` can import (Hoshi already does).
- A-03 Hoshi's lookup popup can be driven from a cue string and a character offset, not only from an EPUB selection. Hoshi's "Process Text" external lookup path suggests it can. To verify when reading its code.

## Open questions

| ID | Blocks | Question |
| --- | --- | --- |
| ~~OQ-01~~ | FR-04, FR-05 | (answered 2026-12-27) How exactly does a scan start? Hoshi scans by tapping a character, the lookup runs from that character to the end of the cue. Answered: tap only (D-10). |
| ~~OQ-02~~ | NFR-01 | (answered 2026-12-27) Which phone? Redmi Note 13 Pro, Android 16, HyperOS 3 (D-12). |
| ~~OQ-03~~ | FR-06 | (answered 2026-12-27, tested with mpv on the desktop, `/tmp` script in the log below) Inside a cue, `sub-seek -1` goes to the **previous** cue's start, never to the current cue's start. `sub-seek 0` goes to the current cue's start; between cues it goes to the previous cue's start. `sub-seek -1` on the first cue and `sub-seek 1` on the last cue do nothing. Seeks land about 40 ms after the cue start. So the left tap adds a restart rule (FR-06). |
| OQ-04 | FR-05 | Should the popup stay where the video is playing (overlay at the bottom or top), or take the lower half of the screen like Hoshi's reader? |
| OQ-05 | FR-06, FR-07 | Does a swipe also seek by time when started on the seek bar only, as proposed? Any other gesture you want (double-tap, long-press for speed)? |
| OQ-06 | FR-09 | You mentioned `Ctrl+Shift+Alt+arrows` in asbplayer. Its docs list `Ctrl+Left/Right` (align to the previous or next subtitle) and `Ctrl+Shift+Left/Right` (nudge 100 ms). Is that the behavior you mean? |
| ~~OQ-07~~ | FR-08 | (answered 2026-12-27) No language tag: the last used profile applies (D-11). |

## Acceptance criteria

- FR-01: choosing `Name.mkv` shows it playing; closing and reopening offers to resume within 2 seconds of where it stopped.
- FR-03: with `Name.mkv`, `Name.en.srt` and `Name.zh.srt` in one folder, both external tracks appear in the subtitle track list. With an MKV that has an embedded SRT track, that track appears too. Image-based tracks are listed as unsupported.
- FR-04: the overlay shows the same text mpv would render for that cue, in the chosen font, and no subtitle is drawn into the video frame.
- FR-05: tapping the 3rd character of a cue opens a popup whose headword is the longest dictionary match starting there. With "pause when scanning" off the video keeps playing; with it on the video pauses, and dismissing the popup resumes (BR-01).
- FR-06: taps at 10%, 50% and 90% of the width trigger previous, controls and next. A tap at the boundary between zones triggers nothing. A tap on a cue character scans instead.
- FR-07: a horizontal swipe right-to-left shows the next cue and left-to-right the previous one.
- FR-08: a Japanese track uses the Japanese profile's dictionaries; a Chinese track uses the Chinese profile's.
- FR-09: after "align to previous cue", that cue's text shows at the current time; the offset persists after closing the video.

## Out of scope

Network sources, Anki, PGS and ASS typesetting, YouTube, a library or bookshelf beyond FR-01, audio-only playback, Chromecast.

## Changelog

- 2026-12-27: first draft.
- 2026-12-27: OQ-01, OQ-02 and OQ-07 answered (D-10, D-11, D-12).
- 2026-12-27 (owner, after first use): FR-05 default lookup is a compact popup by the tapped word that never moves the subtitles; the side panel stays as a style. FR-10 second line shows at the top of the screen by default (like the owner's mpv dual-subs) and is scannable when it has a dictionary. FR-03/FR-09: the tracks picked and an offset per track are remembered per video. ADR-0006: the personal build ships Jitendex, CC-CEDICT and two sample clips.
- 2026-12-27: OQ-03 answered by test. FR-06 left tap gets a restart rule, FR-07 stays plain `sub-seek`. C-02 drops Hilt: the app is small and Hilt adds code generation to every build. Spec approved by delegation.
