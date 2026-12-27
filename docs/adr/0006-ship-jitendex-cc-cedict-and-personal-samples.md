# The personal build ships Jitendex, CC-CEDICT and sample clips; the repository does not

The owner wants the app to work on first launch: Jitendex (Hoshi Reader's recommended Japanese dictionary) and CC-CEDICT for Yomitan are imported from the APK's assets the first time the app opens, and two 50-second clips cut from the owner's own media (Brush Up Life EP01 with Japanese and English subtitles, The Bad Kids E01 with Chinese and English) are copied into a "Samples" folder. Both dictionaries are CC BY-SA 4.0 and may be redistributed with attribution, but they add about 47 MB of binaries, and the clips are copyrighted episodes that must not be published. So everything lives in the gitignored `app/bundled/`, filled by `tools/bundle/fetch_dictionaries.py` (pinned by SHA-256) and `tools/bundle/make_samples.py` (from the owner's `/mnt/media`). A clean clone builds an app with no bundled content and still passes every test except the ones that need it, which skip.

## Consequences

- The APK grows from 19 MB to about 99 MB for arm64.
- Jitendex unpacks to about 545 MB of JSON during import, so first launch takes a while and shows progress on Home.
- An APK built with samples must not be published as a release.
