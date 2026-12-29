# 005 Playback trust

Status: **draft**; only FR-01 is approved (owner, 2026-12-28). Written 2026-12-29 from a code review (`../../reviews/2026-12-29-senior-review.md`). No design or code starts for the rest until the owner approves it.

## Context

Spec 001 built the player. Four things a daily player must do are not covered by any requirement: behave when the phone interrupts it, report a file it cannot play, survive a damaged data file, and move to the next episode. The review also found bugs against spec 001; those need a failing test and a fix, not a new requirement, and are listed in the review as B-01 to B-14.

## Requirements

| ID | Pri | Requirement |
| --- | --- | --- |
| BR-01 | M | The app never lowers what it remembers about a video because of an action the user did not take. Opening a video, ignoring the resume offer, or closing it at once keeps the saved position. |
| FR-01 | M | **Interruptions.** Playback pauses when the app goes to the background, when headphones disconnect, and when another app takes audio focus. It does not resume on its own after the first two. |
| FR-02 | M | **Files that fail.** When mpv cannot open or decode a file, the player shows the existing error state with the reason, and Back works. |
| FR-03 | M | **Damaged data.** If `library.json` or `dictionaries.json` cannot be read, the app keeps the damaged file under another name, starts from the last good copy, and says so once. |
| FR-04 | S | **Next episode.** At the end of a video opened from a folder, the player offers the next video in that folder, in the folder's order. It keeps the subtitle languages, the dictionary profile and the speed. |
| FR-05 | S | **Backup.** The user can export and import settings, positions, offsets and track choices as one file. Dictionaries are listed by title, not included. |
| FR-06 | S | **Look up another word directly.** With the popup open, tapping another character looks that one up. Tapping elsewhere still closes the popup. BR-01 of spec 001 still holds. |

## Non-functional requirements and constraints

| ID | Requirement |
| --- | --- |
| NFR-01 | Indexing an embedded track reads less than 5 % of a Matroska file whose average video frame is over 16 KB. |
| NFR-02 | Saving positions does no file I/O on the main thread. |
| C-01 | No network (spec 001 NFR-04). |
| C-02 | `PlayerController` is testable on the JVM: it depends on an interface for mpv, not on `MPVLib` directly. |

## Open questions

| ID | Blocks | Question |
| --- | --- | --- |
| OQ-01 | FR-01 | Should audio keep playing in the background as an option (listening practice)? No for now (default, confirm). |
| OQ-02 | FR-04 | Start the next episode after a countdown, or wait for a tap? Recommended: wait for a tap. |
| OQ-03 | FR-05 | A release key that differs from today's debug key forces an uninstall, which deletes app data. Should FR-05 be a must before the key changes? Recommended: yes. |

## Acceptance criteria

- BR-01: with 20:00 saved, opening the video and pressing Back at 0:02 leaves 20:00 saved. Letting the resume offer expire at 0:09 also leaves 20:00 saved until the user has watched past the resume threshold agreed in the design.
- FR-01: pressing Home while playing leaves `pause` true; the position is saved.
- FR-02: opening a text file renamed to `.mkv` shows the error state within 5 s.
- FR-03: truncating `library.json` by 5 bytes and restarting keeps at least the previous save.
- FR-04: at the end of `Ep2` in a folder with `Ep1`, `Ep2`, `Ep10`, the player offers `Ep10`.
- FR-05: export, clear app data, import: positions, offsets and settings are the same.
- FR-06: with the popup open on 今日, tapping 学 in the same line shows 学校 with one tap.
- NFR-01: a counting `ByteSource` in a JVM test on a generated file.

## Out of scope

Picture-in-picture, casting, network sources, media notifications.

## Changelog

- 2026-12-29: first draft.
- 2026-12-28 (clock of the owner's machine, after the draft): FR-01 approved.
