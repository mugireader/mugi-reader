# Specs (spec-driven development)

Each feature lives in `docs/specs/NNN-short-name/` and moves through three files, in order. A file isn't started until the one before it is approved.

| File | Answers | Contains | Approved when |
| --- | --- | --- | --- |
| `requirements.md` | What and why | Business rules (BR), functional (FR) and non-functional (NFR) requirements, constraints (C), assumptions (A), open questions (OQ), acceptance criteria | No blocking OQ left; every FR has acceptance criteria |
| `design.md` | How | Architecture, data model, interfaces, UI flows, test seams, decision records (ADR) | Every FR/NFR maps to a design element |
| `plan.md` | In what order | Tasks with IDs, dependencies, done-criteria, mapped to requirement IDs | Every task traces to ≥1 requirement |

## Conventions

- **IDs are permanent.** Never renumber. A dropped requirement is marked `~~FR-12~~ (dropped: reason)`.
- **Traceability:** design sections and plan tasks cite the requirement IDs they satisfy. Tests name the FR they verify.
- **Priority (MoSCoW):** `M` must, `S` should, `C` could, `W` won't (this time).
- **Language:** specs, code and IDs in English.
- A default the user hasn't confirmed is marked `(default, confirm)`.

## Index

| # | Feature | Status |
| --- | --- | --- |
| 001 | [Player with subtitle scanning and cue navigation](001-player-and-scanning/requirements.md) | requirements (rev 2), [design](001-player-and-scanning/design.md) and [plan](001-player-and-scanning/plan.md) approved by delegation 2026-12-27; built, 55 unit and 25 device tests green. Open: FR-11 (C), FR-12 (S), NFR-01 and NFR-02 on the owner's phone. |
| 002 | [Compact dictionary style (Zhongwen look, tone colors)](002-compact-dictionary-style/requirements.md) | requirements, [design](002-compact-dictionary-style/design.md) and [plan](002-compact-dictionary-style/plan.md) approved by delegation 2026-12-27; built, 86 unit and 35 device tests green. Not yet seen on the owner's phone. |
| 003 | EPUB reader (like Hoshi Reader) | planned, see `../roadmap.md` |
| 004 | Manga reader (like Tachiyomi/Mihon) | planned, see `../roadmap.md` |
| 005 | [Playback trust](005-playback-trust/requirements.md) | requirements, draft; only FR-01 approved 2026-12-28, built, 5 device tests green on the emulator |
| 006 | [Replay the lines you looked up](006-replay-looked-up-lines/requirements.md) | requirements, draft, not approved |

Dropped or deferred items are recorded with a date in the changelog of the spec that owns them.
