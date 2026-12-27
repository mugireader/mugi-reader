# Cue navigation uses our own cue index, not mpv's `sub-seek`

mpv's `sub-seek` only knows subtitle events it has already read. For external files it reads everything up front, but for tracks embedded in Matroska it only sees what has been played or prefetched, so on an embedded track `sub-seek 1` does nothing (tested 2026-12-27 on mpv with `tools/fixtures/out/cues.mkv`, same result with subtitles visible or hidden). Re-adding the MKV as an external subtitle source with `sub-add` makes mpv read all of it, but it took 4.0 s on a 1.4 GB episode, blocks the player while it runs, and `sub-seek` still did not move on that episode's ASS track. So the app builds its own index of cue start and end times: a Kotlin parser for SRT, ASS/SSA and WebVTT files, and a small Matroska reader that walks the file's clusters and reads only the blocks of text subtitle tracks, skipping video and audio data. Navigation seeks with `seek <start + sub-delay> absolute+exact` and keeps mpv's `sub-seek` semantics (OQ-03). mpv still provides the text that is drawn, through `sub-text`.

## Consequences

- Indexing an embedded track runs in the background when a file opens. Until it finishes, navigation falls back to `sub-seek`.
- Image-based tracks stay out of scope (ADR-0003); the reader ignores them.
- The same index can later back a transcript view or cue repeat (FR-11).
