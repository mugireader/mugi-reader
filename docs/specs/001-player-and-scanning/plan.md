# 001 Plan

All tasks were built in one session on 2026-12-27 under the owner's delegation. Status is checked against `main`.

| Task | Satisfies | Blocked by | Done when | Status |
| --- | --- | --- | --- | --- |
| T-01 Gradle project, libmpv (mpv-android 1.0.0) and hoshidicts (submodule) build for arm64 and x86_64 | C-01, C-02, NFR-05 | none | `assembleDebug` green | done |
| T-02 Core units: cue text, lookup text, tap zones, gestures, offsets, resume, profiles, subtitle matching | FR-03 to FR-09, BR-01 | T-01 | JVM tests green | done |
| T-03 Own cue index: SRT/ASS/VTT parser and Matroska text-track reader | FR-06, FR-07, ADR-0005 | T-02 | JVM tests on fixtures green; real 1.4 GB episode matches ffprobe | done |
| T-04 Dictionary manager over hoshidicts: import, enable, order, delete, lookup per profile | FR-05, FR-08 | T-01 | instrumented dictionary tests green on the emulator | done |
| T-05 Player: mpv surface, controller, tracks, sibling subtitles, cue overlay | FR-01 to FR-04, FR-10 | T-03 | instrumented player tests green | done |
| T-06 Gestures and scanning in the player, popup, pause-on-scan | FR-05, FR-06, FR-07, BR-01 | T-04, T-05 | instrumented gesture and scan tests green | done |
| T-07 Timing panel (align, nudge, persist) | FR-09 | T-05 | instrumented offset test green | done |
| T-08 Home, folders, dictionaries and settings screens in the GTM Lab visual language | FR-01, FR-04, FR-06, FR-08 | T-05 | screenshots reviewed on the emulator | done |
| T-09 Resume and recent videos | FR-01 | T-05 | instrumented resume test green | done |

| T-10 Bundled Jitendex, CC-CEDICT and samples, first-launch install (ADR-0006) | FR-05, FR-08 | T-04 | `BundledDictionaryTest` green with the real dictionaries | done |
| T-11 Word popup style, second line on top and scannable, remembered tracks and per-track offsets (rev 2) | FR-03, FR-05, FR-09, FR-10 | T-06, T-07 | popup, dual-sub and memory tests in `PlayerFlowTest` green | done |

Not built in this spec: FR-11 (cue repeat, auto-pause, C), FR-12 vertical brightness and volume drags (S, deferred: conflicts with nothing but was not needed for the first release).
