# Existing solutions (checked 2026-12-27)

Searched GitHub for Android apps or libraries that already combine a video player, subtitle scanning and Yomitan dictionaries.

| Project | What it is | Relevance |
| --- | --- | --- |
| [Hoshi-Reader-Android](https://github.com/HuangAntimony/Hoshi-Reader-Android) (GPL-3.0, Kotlin/Compose/Hilt, active) | EPUB reader with Yomitan lookup, profiles by language (Japanese, Chinese, Korean, English), Anki, Media3 audiobook with subtitles | Source of the dictionary engine, popup and profiles. No video player. Single `app` module, WebView popup (`hoshi-web`), native lookup through `hoshidicts` (C++/Rust, GPL-3.0). |
| [hoshidicts](https://github.com/Manhhao/hoshidicts) (GPL-3.0, C++) and `hoshidicts-kotlin-bridge` | Library to import and query Yomitan dictionaries | Candidate to depend on directly. |
| [jidoujisho](https://github.com/arianneorpilla/jidoujisho) (GPL-3.0, Flutter) | Video player with tap-to-lookup subtitles and Yomichan dictionaries | Archived. Does not support Yomichan `structured-content` dictionaries. |
| [Yukijisho](https://github.com/TougeFighter/Yukijisho) (GPL-3.0, Flutter, 0 stars, active) | Fork of jidoujisho with Mandarin support, per-language profiles | Closest existing app. Flutter, not mpv, not Hoshi's engine. Not evaluated on a device. |
| [mpvKt](https://github.com/abdallahmehiz/mpvKt) and [mpvEx](https://github.com/marlboro-advance/mpvEx) (Apache-2.0, Kotlin/Compose) | mpv-android based players with gesture handling, subtitle settings and track sheets | Source of player UI and gesture patterns. No dictionary. |
| [mpv-android](https://github.com/mpv-android/mpv-android) (MIT) and [libmpv-android](https://github.com/jarnedemeulemeester/libmpv-android) (MIT; bundles mpv 0.42, GPL FFmpeg) | libmpv builds and JNI bindings for Android | Candidate player core. |
| [Kamite](https://github.com/fauu/Kamite) (AGPL-3.0) | Desktop immersion assistant | Desktop only. |

Conclusion: no app combines mpv playback with Hoshi's dictionary engine. Parts exist for each half, so this project is mostly integration.

mpv's `sub-seek <n>` command does the cue skipping (`sub-seek 1` next, `sub-seek -1` previous, `sub-seek 0` start of the current cue), and the `sub-text`, `sub-start`, `sub-end` properties expose the current cue. This is what Ctrl+arrow does on desktop, so gesture seeking needs no thresholds of our own.

## asbplayer (added 2026-12-27)

[asbplayer](https://github.com/killergerbah/asbplayer) (AGPL-3.0, TypeScript, active, 1.5k stars) is a browser player that shows subtitles as selectable text for Yomitan. The owner used it and dropped it because browser video playback lags. Worth copying as ideas, not files (AGPL):

- Subtitle timing from the keyboard: `Ctrl+Left/Right` aligns the current timestamp to the previous or next subtitle (sets the offset), `Ctrl+Shift+Left/Right` moves the offset by 100 ms. On touch, the overlay UI has buttons: tap aligns to the left or right subtitle, hold nudges 100 ms. Source: `docs/docs/guides/subtitle-timing.md`, logic in `common/subtitle-collection/`.
- Auto-pause at the start or end of each subtitle, repeat, condensed playback (skips video with no subtitles).
- mpv equivalents: `sub-delay` property, `sub-step`, `sub-seek`.
