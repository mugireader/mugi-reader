# Mugi Reader

Android app for watching dramas with a mpv/VLC-like player and scanning subtitle text with a hover dictionary. Terms are added as the grill settles them.

## Player

**Cue**:
One timed subtitle line. Swiping skips between cues.
_Avoid_: Line, caption

## Dictionary

**Scan**:
Selecting text in a **Cue** to look it up in the dictionary popup.
_Avoid_: Tap-lookup, hover (on touch, the gesture is a scan)

**Tap zone**:
One of three horizontal regions of the video surface: left (previous **Cue**), middle (toggle pause and controls) and right (next **Cue**). A dead band between zones prevents misfires.
_Avoid_: Hotspot, area
