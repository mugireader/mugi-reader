# 002 Compact dictionary style (Zhongwen look, tone colors)

Status: draft, 2026-12-27. Requested by the owner; not started. Grill still to do for the open questions below.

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
| FR-01 | M | **Compact style.** A new dictionary style "Compact" for the word popup (spec 001 FR-05): per entry, the headword line (expression, then reading), then all glosses of that entry on one line joined by ` ◆ `. Entries stack with little spacing. It becomes the default style; the current card style stays selectable (default, confirm). |
| FR-02 | M | **Chinese tone colors.** In the 中文 profile, each pinyin syllable of the reading is colored by its tone. Tones come from the diacritics in the reading (ā á ǎ à, and no mark for neutral), or from tone numbers (`xiang2`) when the dictionary uses them. |
| FR-03 | M | **Palettes.** Tone palettes are a setting: Standard (default, matches the owner's screenshot) and Pleco. Values, from Zhongwen's `css/content.css`: Standard 1 `#ee363e`, 2 `#f47c36`, 3 `#73bb4f`, 4 `#649cd3`, 5 `#a0a0a0`. Pleco 1 `#e30000`, 2 `#02b31c`, 3 `#1510f0`, 4 `#8900bf`, 5 `#777777`. Pleco's tone 3 and 4 need lightening for a black background; record the adjusted values in the design (default, confirm). |
| FR-04 | S | **Traditional form.** When a Chinese entry has a traditional form different from the simplified one, it shows next to the headword, as in Zhongwen. CC-CEDICT for Yomitan stores the variant in the term data; the design checks where. |
| FR-05 | S | **Hanzi tone colors (option).** Optionally color each headword character by its syllable's tone, as Pleco does. Off by default (the screenshot keeps hanzi one color). |
| FR-06 | M | **Japanese compact.** In the 日本語 profile the compact style shows `expression reading` (reading in a single accent color, or ruby, OQ-02), then glosses joined by ` ◆ `, then frequency and pitch as small trailing chips. No tone colors. |
| FR-07 | S | **Structured content.** Jitendex glossaries are structured content (lists, examples, notes). The compact style flattens them to the gloss texts only, joined by ` ◆ `, and drops examples and notes (they stay in the card style). |

## Constraints

- C-01: Colors are facts copied from Zhongwen (GPL-2.0); no Zhongwen code is copied.
- C-02: Styling happens in our popup HTML (`core/PopupHtml.kt`, `core/Glossary.kt`), not in dictionary CSS. JVM-testable.

## Open questions

| ID | Blocks | Question |
| --- | --- | --- |
| OQ-01 | FR-01 | Should Compact replace the current card as the default for both languages, or only for Chinese? Recommended: both. |
| OQ-02 | FR-06 | Japanese reading: after the word in one color (Zhongwen-like), or as furigana above it? Recommended: after the word, to keep one line. |
| OQ-03 | FR-07 | Jitendex glosses can be long. Cap per entry (for example first 6 glosses) with "…", or show all? Recommended: cap at 6. |
| OQ-04 | FR-03 | Keep Zhongwen's exact black background `#000000`, or the app's `#141414` surface? Recommended: the app surface, with the same text colors. |

## Acceptance criteria

- FR-02/03: the CC-CEDICT entry 详细 `xiáng xì` renders `xiáng` in the tone-2 color and `xì` in the tone-4 color of the chosen palette; a neutral-tone syllable (`ma` in 什么 `shén me`) uses tone 5.
- FR-01/07: a Jitendex entry with structured content renders as one gloss line with ` ◆ ` separators and no example sentences.
- FR-06: 食べる shows `食べる たべる` and its glosses on one line, no tone colors.
- FR-04: 详细 shows `详细 詳細`; 我们 (same in both scripts except 們) shows `我们 我們`; 吃 shows only `吃`.
