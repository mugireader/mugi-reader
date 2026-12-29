# 006 Replay the lines you looked up

Status: **draft**, not approved. Written 2026-12-29 as a proposal for the grill. Nothing here is an owner decision yet.

## Context

Today a lookup is lost when the popup closes. The app already knows, at that moment, the word, the full line, its exact start and end, and the video. It also holds the whole episode's text, because it indexes embedded tracks completely (ADR-0005).

The idea: the episode itself is the review. After watching, the app plays back only the lines where the user looked something up, a few seconds each, first without the meaning. No cards to make, no other app. This is not Anki (001 D-08 still stands), and it does not replace it.

Prior art, checked in source on 2026-12-29: Fushi has built-in review cards that link back to the video, but the user makes each card. Mizune, Chimahon and Yukijisho make Anki cards. No automatic replay of looked-up lines was found in the four; that is a search of their code, not proof.

## Requirements

| ID | Pri | Requirement |
| --- | --- | --- |
| BR-01 | M | Recording never interrupts watching. A lookup is saved without a prompt, a button or a delay. |
| FR-01 | M | **Lookup log.** Each lookup that found an entry saves the dictionary form, reading, matched text, line text, line start and end in file time, second line text, video, profile and date. The same word in the same line is saved once. |
| FR-02 | M | **Lines of this episode.** From the player and the folder list, the user opens the lines they looked up in a video, in order. Tapping one plays it in place. |
| FR-03 | M | **Replay.** One button plays those lines one after another, with a configurable lead-in. The looked-up word is highlighted; its meaning shows on tap. The user marks each line "got it" or "again". |
| FR-04 | M | **Remove.** The user can delete one lookup, or all lookups of a video. |
| FR-05 | S | **Come back later.** Lines marked "again" or never replayed are offered on Home after a day, across videos whose file is still available. |
| FR-06 | S | **Transcript.** The full text of the selected track, scrolling with playback. Tapping a line jumps to it; looked-up words are marked. |
| FR-07 | C | **Seen again.** When a looked-up word appears in a later line, the line shows a small mark, so the user can test themselves before tapping. |
| FR-08 | C | **Export.** The log can be saved as a TSV file. |

## Non-functional requirements and constraints

| ID | Requirement |
| --- | --- |
| NFR-01 | Recording adds less than 5 ms to a scan (default, confirm). |
| NFR-02 | The log handles 50,000 lookups with no visible delay on Home (default, confirm). A JSON file rewritten on every change will not; storage is a design decision and an ADR. |
| C-01 | Everything stays on the device (001 NFR-04). |
| C-02 | Times are stored in file time, before the offset, so fixing the timing later does not break saved lines. |

## Assumptions

- A-01 A video keeps the same content URI between sessions. To verify in a spike: a moved or renamed file changes it, so matching by name and size may be needed.
- A-02 Tapping a word is a good enough sign that the user did not know it. Misfires are removed with FR-04.

## Open questions

| ID | Blocks | Question |
| --- | --- | --- |
| OQ-01 | FR-03 | Is replay something you would do right after an episode, or the next day before the next one? This decides where the button lives. |
| OQ-02 | FR-05 | Fixed intervals (1, 3, 7 days) or a real scheduler? Recommended: fixed until you have used it for two weeks. |
| OQ-03 | FR-01 | Should lookups on the second line be logged too? Recommended: yes. |
| OQ-04 | FR-08 | Is TSV enough for the few words you would send to Anki? |

## Acceptance criteria

- FR-01: scanning 食べた in ご飯を食べた (6 to 8 s in `cues.mkv`) saves 食べる, たべる, that line and 6000 to 8000 ms, once, even when tapped twice.
- FR-02: after scanning in two of three lines, the list shows those two, in order; tapping the second lands inside that cue.
- FR-03: replay of two lines plays both cue ranges and stops; no other cue is shown.
- FR-04: a deleted lookup does not come back after a restart.
- FR-05: a line marked "again" yesterday is on Home today; one marked "got it" is not.
- FR-06: the transcript of `cues.mkv` lists three lines as soon as indexing ends, before any has been played.
- FR-07: with 学校 looked up earlier, a later line with 学校 shows the mark and no meaning.
- FR-08: the export has one row per lookup and opens as UTF-8.

## Success check

Two weeks of the owner's own use. If replay is used after fewer than half of the episodes watched, stop at FR-02 and FR-06.

## Changelog

- 2026-12-29: first draft.
