# 002 Design

Status: approved by the owner's delegation, 2026-12-27. Satisfies FR-01 to FR-08, C-01, C-02 of `requirements.md`.

## 1. Findings from the real dictionaries

Read from `app/bundled/dicts/*.zip` (term_bank JSON), not assumed:

- **CC-CEDICT readings have no separators**: `xiángxì`, `shénme`, `wǒmen`, `huār`, `nǚ'ér`, `Sānlüè`, `ZhōngguóXiǎoshuōShǐlüè`, `yāoyāolíng`. Some have an apostrophe (`nǚ'ér`) or digits (`xx5`, `11Qū`). Diacritics, never tone numbers. So tone parsing must **segment** the string into syllables first (FR-02). Spaces and tone numbers (`xiang2`) are also handled, for other Chinese dictionaries.
- **The traditional form is not in a field.** `term[2]` and `term[3]` are empty. It is in the glossary's structured content: `span` nodes with `data.cccedict = "headword-trad"` and `"headword-simp"` inside the `data.cccedict = "headword"` div (`【詳細・详细】`). One expression can have several entries; the second 吃 entry is a variant record (`headword-trad` 喫). FR-04 therefore reads the trad span of the **first** CC-CEDICT glossary block of the grouped entry, and shows it only if it differs from the expression.
- **Glosses in CC-CEDICT**: `ul[data.cccedict=definition] > li`. An `li` may contain labels (`(bound form)`), references and links; the plain text of the `li` is the gloss.
- **Glosses in Jitendex**: `ul[data.content=glossary] > li`, one per gloss, inside `li[data.content=sense]` inside `ol`. Everything else (part-of-speech tags, `extra-info`, example sentences, notes, xrefs) is outside those `ul`s and gets dropped.
- Plain Yomitan glossaries (array of strings, as in fixtures) have one gloss per string.

## 2. Style setting vs lookup style (FR-01)

Two independent settings:

| Setting | Values | Answers |
| --- | --- | --- |
| `lookupStyle` (exists, spec 001 FR-05) | Popup by the word, Side panel | **Where** results appear |
| `dictStyle` (new) | Compact (default, D-01), Card | **How** each entry is drawn |

Compact and Card both work in the popup and in the side panel. The old popup-only tightening (`compact = true` in `PopupHtml.document`) is renamed `tight` and only controls spacing of the Card style in the popup. Reason: orthogonal, no combinatorial option list, and the owner can have Zhongwen-style entries in the panel too. Settings UI: a "Dictionary" section with a Compact/Card segmented control, a Standard/Pleco segmented control, switches for "OLED black" and "Color hanzi by tone".

## 3. Where code lives (C-02)

All pure Kotlin in `app/src/main/kotlin/app/mugi/reader/core/`, JVM-tested:

| Unit | File | Responsibility |
| --- | --- | --- |
| `Pinyin` | `core/Pinyin.kt` | `parse(reading): List<Piece>`; a `Piece` is a pinyin syllable with tone 1..5 or plain text (tone 0). Greedy segmentation, diacritics, trailing tone digit, ü/v, apostrophe and space separators, erhua `r` attached to the previous syllable, non-pinyin runs (`AA`, `11`) kept as plain text. `charTones(expression, pieces)` maps hanzi to tones for FR-05 (equal counts, or erhua with 儿). |
| `TonePalette` | `core/TonePalette.kt` | Enum Standard, Pleco with five hex colors each (FR-03). |
| `DictStyle`, `PopupOptions` | `core/PopupOptions.kt` | `DictStyle { Compact, Card }`; `PopupOptions(style, palette, oled, hanziTones)`. |
| `Glossary.flatten(raw): List<String>` | `core/Glossary.kt` | Gloss texts of a glossary (FR-07). `Glossary.traditionalForm(raw): String?` (FR-04). |
| `PopupHtml.compactCard`, `PopupHtml.document(options)` | `core/PopupHtml.kt` | Compact HTML and CSS (FR-01, FR-02, FR-06, FR-08). |

### Tone parsing (FR-02)

Lower-case, strip diacritics for matching, remember tone from the diacritic. A syllable is: optional initial (`zh ch sh` or one of `b p m f d t n l g k h j q x z c s r y w`), a vowel run (`a e i o u ü v` and marked forms), an optional final `ng` or `n`, an optional erhua `r`. A final `n`/`ng` is taken only when it is not followed by a vowel (so `xiángxì` gives `xiáng|xì`, `xīnàn` gives `xī|nàn`); an `r` is part of the previous syllable when no vowel follows it. A trailing digit 1..5 right after a syllable sets the tone and is shown as typed. No mark and no digit means tone 5 (neutral). Text that cannot form a syllable (no vowel) is a plain piece.

### Gloss flattening (FR-07)

`flatten` parses the glossary JSON. It collects the `li` children of `ul` nodes tagged `data.content=glossary` or `data.cccedict=definition`, each as the concatenated text of the `li` (whitespace collapsed). A glossary with no such list yields one gloss per top-level string, or the whole text as one gloss. `PopupHtml` joins at most 6 glosses (across all glossary blocks of the entry from one dictionary, in order) with ` ◆ ` and adds `…` when more existed (D-03). Different dictionaries each get their own line, prefixed by a dim dictionary name chip.

### Compact HTML (FR-01, 02, 04, 05, 06)

```
<section class="entry c">
  <div class="hw"><span class="hz">详细</span> <span class="hz trad">詳細</span> <span class="py"><span class="t2">xiáng</span><span class="t4">xì</span></span></div>
  <div class="gl">detailed ◆ in detail ◆ minute</div>
  <div class="chips">…</div>   (frequency, pitch, deinflection; small)
</section>
```

- Chinese: `hz` is `#7070e0` (Zhongwen black-background hanzi color, 4.5:1 on `#141414`, 5.1:1 on `#000`). Traditional form after it when it differs. Pinyin: one `span.tN` per syllable, colored by the palette; plain pieces stay uncolored. With hanzi tones on (FR-05), each hanzi gets `tN` instead of the single color. Pinyin keeps the dictionary's spelling (no inserted spaces between syllables, as in the reference: `xiáng xì` in the screenshot shows a gap, so a thin margin is added between syllable spans in CSS).
- Japanese: `<ruby>食べる<rt>たべる</rt></ruby>`, glosses, then chips; no tone classes (FR-06).
- Glosses: small, bold-ish white (`#f0f0f0`), one wrapping line block per dictionary.
- Dictionary CSS is not injected in Compact (the text is flattened). Card keeps the old behavior.
- Entries separated by 6 px and a hairline; later entries slightly smaller than the first (`.entry.c+.entry.c .hz{font-size:…}`).

## 4. Palettes and OLED (FR-03, FR-08)

Contrast is WCAG ratio against `#141414` / `#000000`.

| Tone | Standard | Pleco (as in Zhongwen) | Pleco, adjusted for dark (chosen) |
| --- | --- | --- | --- |
| 1 | `#ee363e` (4.6 / 5.2) | `#e30000` (3.7 / 4.3) | `#ff4d4d` (5.6 / 6.4) |
| 2 | `#f47c36` (6.8 / 7.8) | `#02b31c` (6.5 / 7.5) | `#02b31c` unchanged |
| 3 | `#73bb4f` (7.9 / 9.0) | `#1510f0` (2.1 / 2.4) | `#7a8cff` (6.2 / 7.0) |
| 4 | `#649cd3` (6.4 / 7.2) | `#8900bf` (2.5 / 2.8) | `#c56cf0` (6.0 / 6.8) |
| 5 | `#a0a0a0` (7.0 / 8.0) | `#777777` (4.1 / 4.7) | `#8c8c8c` (5.5 / 6.3) |

The requirement named tones 3 and 4. Tones 1 and 5 of Pleco are also below 4.5:1 on `#141414`, so they are lightened too (default, confirm). Standard is unchanged, so it matches the owner's screenshot.

OLED: the popup container and the WebView background use `#000000` instead of `#141414`; the CSS variable `--bg` carries it. The border stays `#2a2a2a`.

## 5. Settings and data (FR-01, 03, 05, 08)

`Settings` gains `dictStyle = Compact`, `tonePalette = Standard`, `oled = false`, `hanziTones = false`, stored in DataStore as enum names (unknown values fall back to the defaults). `PlayerScreen` builds `PopupOptions` from them for both the word popup and the side panel, and the popup's container color follows `oled`. `DictionariesScreen`'s search preview uses the same options.

## 6. Requirement map

| ID | Design element |
| --- | --- |
| FR-01 | §2, §3 compact HTML, `DictStyle`, default Compact |
| FR-02 | §3 tone parsing, `Pinyin`, tone spans |
| FR-03 | §4, `TonePalette`, setting |
| FR-04 | §1 finding, `Glossary.traditionalForm`, headword line |
| FR-05 | `Pinyin.charTones`, setting `hanziTones` |
| FR-06 | §3 Japanese branch (ruby, chips) |
| FR-07 | §3 `Glossary.flatten`, cap 6 with `…` |
| FR-08 | §4 OLED, setting |
| C-01 | colors only, no Zhongwen code |
| C-02 | all styling in `core/`, no dictionary CSS in Compact |

## 7. Test seams

1. `Pinyin.parse` and `charTones` (JVM). Catches tone and segmentation bugs. Misses nothing about rendering.
2. `Glossary.flatten`, `traditionalForm` (JVM) on literal JSON copied from the real dictionaries.
3. `PopupHtml.compactCard` / `document` (JVM): asserts structure (classes, order, separators, cap, colors in CSS). Misses real WebView layout.
4. `SettingsStore` round trip and `DictionaryManager` + `PopupHtml` with the real bundled dictionaries (instrumented, `BundledDictionaryTest`).
5. Settings UI toggles (instrumented Compose test) and screenshots on the emulator for legibility, which no assertion can judge.
