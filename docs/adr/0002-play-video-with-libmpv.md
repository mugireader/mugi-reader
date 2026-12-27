# Video plays through libmpv, not a custom player or Media3

The owner uses mpv on desktop and wants the same behavior on Android: mpv's subtitle handling (`sub-seek`, embedded Matroska tracks, ASS) and codec coverage. We embed libmpv through an existing Android binding and take player UI patterns from mpvKt/mpvEx, rather than writing a player or using Media3 (ExoPlayer), which has weaker subtitle seeking and no `sub-seek` equivalent.

## Considered Options

- **Media3 (ExoPlayer):** already used by Hoshi for audiobooks, but cue-to-cue seeking and ASS support would be ours to build.
- **libmpv:** more native build weight, but the behavior matches the owner's desktop setup.
