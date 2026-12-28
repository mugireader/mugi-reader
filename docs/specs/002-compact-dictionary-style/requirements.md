# 002 Compact dictionary style (Zhongwen look, tone colors)

Status: requirements approved by the owner, 2026-12-27 (grill answers D-01 to D-04). Design and plan approved by delegation; built and tested on the emulator.

## Owner decisions (27 Dec)

- **D-01** Compact is the default style for both Japanese and Chinese (OQ-01).
- **D-02** Japanese readings show as furigana above the word, like Yomitan (OQ-02).
- **D-03** Cap Jitendex glosses at 6 per entry, with "…" when more (OQ-03).
- **D-04** Background follows the app's near-black `#141414` by default; an "OLED mode" toggle switches the popup to pure black `#000000` (OQ-04).

## Context

The owner used the Zhongwen browser extension for Chinese and likes how its popup reads: small, dark, dense, one line of glosses per entry, pinyin colored by tone. The owner's reference screenshot (Zhongwen, black background, lookup of 详细) shows:

- Headword in simplified and traditional side by side (`详细 詳細`), large, in one color (`#7070e0`, Zhongwen's black-background hanzi color).
- Pinyin after the headword, one color per syllable by tone: `xiáng` (tone 2) orange `#f47c36`, `xì` (tone 4) blue `#649cd3`. These are Zhongwen's **Standard** tone colors, not its Pleco ones.
- Glosses on one line under the headword, separated by `◆`, white, small, bold.
- Further entries (here the single character `详 詳 xiáng`) stacked below with the same layout, slightly smaller.
- Black background, thin light border, small corner radius, drop shadow.

Japanese lookups get the same compact layout without tone colors.

## Requirements

| ID | Pri | Requirement |
| --- | --- | --- |
| FR-01 | M | **Compact style.** A new dictionary style "Compact" for the word popup (spec 001 FR-05): per entry, the headword line (expression, then reading), then all glosses of that entry on one line joined by ` ◆ `. Entries stack with little spacing. It is the default style for both profiles (D-01); the current card style stays selectable. |
| FR-02 | M | **Chinese tone colors.** In the 中文 profile, each pinyin syllable of the reading is colored by its tone. Tones come from the diacritics in the reading (ā á ǎ à, and no mark for neutral), or from tone numbers (`xiang2`) when the dictionary uses them. |
| FR-03 | M | **Palettes.** Tone palettes are a setting: Standard (default, matches the owner's screenshot) and Pleco. Values, from Zhongwen's `css/content.css`: Standard 1 `#ee363e`, 2 `#f47c36`, 3 `#73bb4f`, 4 `#649cd3`, 5 `#a0a0a0`. Pleco 1 `#e30000`, 2 `#02b31c`, 3 `#1510f0`, 4 `#8900bf`, 5 `#777777`. Pleco's tone 3 and 4 need lightening for a black background; record the adjusted values in the design (default, confirm). |
| FR-04 | S | **Traditional form.** When a Chinese entry has a traditional form different from the simplified one, it shows next to the headword, as in Zhongwen. CC-CEDICT for Yomitan stores the variant in the term data; the design checks where. |
| FR-05 | S | **Hanzi tone colors (option).** Optionally color each headword character by its syllable's tone, as Pleco does. Off by default (the screenshot keeps hanzi one color). |
| FR-06 | M | **Japanese compact.** In the 日本語 profile the compact style shows the expression with its reading as furigana above it, like Yomitan (D-02), then glosses joined by ` ◆ `, then frequency and pitch as small trailing chips. No tone colors. |
| FR-07 | S | **Structured content.** Jitendex glossaries are structured content (lists, examples, notes). The compact style flattens them to the gloss texts only, joined by ` ◆ `, and drops examples and notes (they stay in the card style). At most 6 glosses per entry, then "…" (D-03). |
| FR-08 | S | **OLED mode.** A setting switches the popup background to pure black `#000000`; off by default, when the popup uses the app surface `#141414` (D-04). Text and tone colors stay readable on both. |

## Constraints

- C-01: Colors are facts copied from Zhongwen (GPL-2.0); no Zhongwen code is copied.
- C-02: Styling happens in our popup HTML (`core/PopupHtml.kt`, `core/Glossary.kt`), not in dictionary CSS. JVM-testable.

## Open questions

| ID | Blocks | Question |
| --- | --- | --- |
| ~~OQ-01~~ | FR-01 | Should Compact replace the current card as the default for both languages, or only for Chinese? Recommended: both. |
| ~~OQ-02~~ | FR-06 | Japanese reading: after the word in one color (Zhongwen-like), or as furigana above it? Recommended: after the word, to keep one line. |
| ~~OQ-03~~ | FR-07 | Jitendex glosses can be long. Cap per entry (for example first 6 glosses) with "…", or show all? Recommended: cap at 6. |
| ~~OQ-04~~ | FR-03 | Keep Zhongwen's exact black background `#000000`, or the app's `#141414` surface? Recommended: the app surface, with the same text colors. |

## Acceptance criteria

- FR-02/03: the CC-CEDICT entry 详细 `xiáng xì` renders `xiáng` in the tone-2 color and `xì` in the tone-4 color of the chosen palette; a neutral-tone syllable (`ma` in 什么 `shén me`) uses tone 5.
- FR-01/07: a Jitendex entry with structured content renders as one gloss line with ` ◆ ` separators and no example sentences.
- FR-06: 食べる shows たべる as furigana above 食べる and its glosses on one line, no tone colors.
- FR-07: an entry with 9 glosses shows the first 6 and "…".
- FR-08: with OLED mode on, the popup background is `#000000`; off, `#141414`.
- FR-04: 详细 shows `详细 詳細`; 我们 (same in both scripts except 們) shows `我们 我們`; 吃 shows only `吃`.

## Changelog

- 2026-12-27: draft.
- 2026-12-27: grill answered (D-01 to D-04); FR-06 uses furigana, FR-07 caps at 6, FR-08 OLED mode added. Approved.
- 2026-12-27: design findings. CC-CEDICT readings have no spaces, so tone parsing segments syllables. The traditional form comes from the glossary's `headword-trad` span, not a field. FR-03: Pleco tones 1, 3, 4 and 5 are lightened (not only 3 and 4) to reach 4.5:1 on `#141414`; values in design §4 (default, confirm). FR-04: when an entry has several headword records that disagree (吃 and its variant 喫), no traditional form is shown.
