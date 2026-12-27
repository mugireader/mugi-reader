# Owner's learning setup (context for design decisions)

Written 2026-12-27 from the owner's description and their machine. Update it when the workflow changes.

## What the owner studies

Japanese and Mandarin Chinese, mostly through dramas and anime. Videos are local files, mostly `.mkv`, with external `.srt` next to them (`Name.en.srt`, `Name.zh.srt`) or embedded text tracks. Japanese videos usually have a single Japanese subtitle track. Chinese dramas are watched with English on top and Chinese below.

## Desktop (Linux, Omarchy)

- **Player: mpv.** `~/.config/mpv` has `mpv.conf` with a Yu Mincho subtitle font, a Chinese-font profile picked from the file path, `sub-auto=fuzzy`, and `input-ipc-server=/tmp/mpv-socket`.
- **Texthooker workaround.** mpv cannot scan its own subtitles. `mpv_websocket` streams the current cue to a local texthooker page (`texthooker-ui`, served on `:6678`, websocket on `:6677`), opened in Chrome by `~/.local/bin/texthooker-open`. Yomitan in Chrome scans the text there. `Ctrl+t` switches which subtitle track (primary or secondary) is streamed.
- **Dual subs** (`dual-subs.lua`): English primary on top, Chinese secondary at the bottom, for the Chinese series.
- **Cue navigation:** `Ctrl+Left/Right` (mpv's `sub-seek`).
- **Chrome extensions:** Yomitan, and Zhongwen for Chinese. Zhongwen works differently from Yomitan and the owner finds it finicky.
- **Media server:** `/mnt/media` (`drama`, `animeShows`, `animeMovies`, `movies`, `series`, `manga`, `books`).

## Phone

- **Hoshi Reader** daily for reading Japanese, with Yomitan dictionaries.
- No equivalent exists for video on the phone. This app fills that gap.

## What did not work

- **asbplayer** (browser player that shows subtitles as selectable text): the scanning is what the owner wants, but video playback lags. A browser should not be the video player.
- **Zhongwen** for Chinese: different behavior from Yomitan, so the owner wants Yomitan-style lookup for Chinese as well.

## What the owner likes in asbplayer

Subtitles as selectable text, gestures, and fast timing fixes: align the current time to the previous or next subtitle, and nudge the offset in small steps, from the keyboard. These are candidates for the touch UI.

## Design consequences

- Scanning has to work on the text of the cue, so the app draws the cue text itself (ADR-0003).
- Playback must match mpv's quality and lag-free behavior, so libmpv (ADR-0002).
- Japanese and Chinese are equal targets, with profile switching by language.
- Files first, network later (SMB likely).
