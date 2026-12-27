# The app draws subtitle text itself, so it can be scanned

mpv renders subtitles into the video frame, so there is nothing to tap. The app hides mpv's subtitles, reads the current cue from mpv (`sub-text`, plus `sub-start` and `sub-end` for timing), and draws the text in an overlay it controls. This is the same approach asbplayer uses in the browser, and it replaces the owner's desktop texthooker workaround. The cost is that ASS styling and typesetting (signs, karaoke, positioning) are lost. The owner accepts this: the target is plain-text subtitles (SRT, simple ASS dialogue) in a font of their choice. Image-based subtitles (PGS, VobSub) are out of scope, since they have no text.

## Considered Options

- **OCR on mpv's rendered subtitles:** works for any subtitle but is slow and error-prone for a language learner.
- **Keep mpv's rendering and map taps to words:** mpv exposes no glyph geometry.
