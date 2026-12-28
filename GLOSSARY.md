# Mugi Reader

Android app for watching dramas with a mpv/VLC-like player and scanning subtitle text with a hover dictionary. Terms are added as the grill settles them.

## Player

**Cue**:
One timed subtitle line. Swiping skips between cues.
_Avoid_: Line, caption

**Second line**:
The second subtitle track shown with the scanned **Cue**, at the top of the screen by default. English by default.
_Avoid_: Secondary subs (in UI copy), dual subs (for one track)

**Offset**:
The per-track subtitle delay in milliseconds, applied as mpv `sub-delay`.
_Avoid_: Sync, timing shift

## Dictionary

**Scan**:
Selecting text in a **Cue** to look it up in the dictionary popup.
_Avoid_: Tap-lookup, hover (on touch, the gesture is a scan)

**Profile**:
A language with its own dictionary set: 日本語 (`ja`) or 中文 (`zh`). Picked from the subtitle language, overridable per video, falling back to the last used.
_Avoid_: Language pack

**Word popup**:
The default lookup style: a compact card by the tapped word. The alternative style is the side panel.

**Tap zone**:
One of three horizontal regions of the video surface: left (previous **Cue**), middle (toggle pause and controls) and right (next **Cue**). A dead band between zones prevents misfires.
_Avoid_: Hotspot, area

**Dictionary style**:
How one dictionary entry is drawn: Compact (headword, one line of glosses joined by ◆, like Zhongwen) or Card (full entry). Independent of the lookup style (popup or side panel).
_Avoid_: Theme, layout

**Tone color**:
The color of a pinyin syllable (or hanzi) by its tone 1 to 5, from the Standard or Pleco palette.
