# Mugi Reader

Android all-in-one immersion app (Mugi Reader): an mpv-based video player with scannable subtitles today, then an EPUB reader like Hoshi Reader and a manga reader like Tachiyomi, all using the same Yomitan dictionaries. Order and notes: `docs/roadmap.md`. First project of the `milk` organization (language-learning tools). See `README.md` and `docs/`.

## How we work: spec-driven development

- Run the `sdd` skill for any new feature or change of scope. The flow is grill → `requirements.md` → `design.md` → `plan.md` → tickets → TDD. Details are in `docs/specs/README.md`.
- Requirement IDs (BR, FR, NFR, C, A, OQ) are permanent. Code, tests, tickets and design sections cite them. Run `spec-trace` before closing a spec stage.
- A decision that is hard to reverse, surprising, and a real trade-off goes in `docs/adr/` (format: `domain-modeling` skill). Domain terms go in `GLOSSARY.md`.
- Specs, code and identifiers are in English.
- Stack: Kotlin, Jetpack Compose, hand-wired `AppContainer` (no Hilt, spec 001 C-02), libmpv (`io.github.marlboro-advance:mpv-android`) for playback, `hoshidicts` (git submodule) for dictionaries (ADR-0002, ADR-0004). Code is copied from Hoshi Reader Android and mpvKt/mpvEx, never forked.
- **Start here when taking over:** `docs/handoff.md` (state, how to build and test, known gaps, next steps).
- Owner context (how they study, what they use today): `docs/context/owner-workflow.md`. Prior art: `docs/research-existing-solutions.md`.

## Repo rules (full text: `CONTRIBUTING.md`)

- Commits and PR titles use Conventional Commits: `<type>(<scope>): <subject>`, ≤ 72 chars, lower-case subject, no trailing period. Requirement IDs go in a `Refs:` footer. Spec/ADR changes are committed separately from code. The `.githooks/commit-msg` hook enforces this.
- Never commit to `main`. Work on `<author>/<slug>` branches; PRs are squash-merged.
- Tests never reach the network.
- Licenses: any code or data copied or ported from Hoshi Reader, Yomitan or other open-source projects must keep its license and attribution. Check the license before copying (record it in an ADR).

## Agent skills

### Issue tracker

GitHub Issues on the project repo via `gh`. Tickets cite their spec and requirement IDs. See `docs/agents/issue-tracker.md`.

### Domain docs

Single-context: `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.

### Testing

Android test targets, commands, mobile-mcp setup and the testing layers are in `docs/testing.md`. Run `testDebugUnitTest` and `connectedDebugAndroidTest` before every commit that touches `app/`.

### Owner's desktop setup

The owner's mpv configuration (prefixes, dual subs, texthooker) is described by the system-wide skill `~/.agents/skills/mpv-immersion/SKILL.md`. The app mirrors that behavior on the phone.
