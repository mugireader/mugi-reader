# 002 Plan

Built in one session on 2026-12-27 under the owner's delegation. Vertical slices, test first.

| Task | Satisfies | Blocked by | Done when | Status |
| --- | --- | --- | --- | --- |
| T-01 `Pinyin.parse` and `TonePalette` | FR-02, FR-03 | none | JVM tests: diacritics, tone numbers, neutral, ü/v, `xiáng xì`, `shén me`, `shénme`, erhua | todo |
| T-02 `Glossary.flatten` and `traditionalForm` | FR-04, FR-07 | none | JVM tests on literal Jitendex and CC-CEDICT JSON | todo |
| T-03 Compact HTML (Chinese and Japanese), 6-gloss cap, OLED background, hanzi tones | FR-01, FR-05, FR-06, FR-07, FR-08 | T-01, T-02 | JVM structure tests | todo |
| T-04 Settings: `dictStyle`, `tonePalette`, `oled`, `hanziTones`, UI section, wiring in popup, panel, dictionaries preview | FR-01, FR-03, FR-05, FR-08 | T-03 | instrumented settings test | todo |
| T-05 Real dictionary rendering tests (Jitendex 食べる, CC-CEDICT 详细, 什么, 我们, 吃) | FR-02, FR-04, FR-06, FR-07 | T-03 | `BundledDictionaryTest` green | todo |
| T-06 Visual pass on the emulator with the bundled samples | FR-01, FR-02, FR-06, NFR-none | T-04 | screenshots reviewed, tuned | todo |
| T-07 Docs: status, changelog, handoff, glossary | all | T-06 | updated | todo |
