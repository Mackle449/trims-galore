# Handoff
_Updated: 2026-11-08 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 0 scaffold merged. Next: spec phase 1 (custom trim pipeline, `docs/plans/design.md`).

## Decisions for this phase (and why)
- MC 26.3 (latest release, checked 2026-11-08), Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap,
  MC is unobfuscated), Java 25. Mod id `trimsgalore`, package `io.github.mackle449.trimsgalore`, MIT.
- Loader: Fabric - simpler render hooks, Sodium/Iris audience; render code isolated to keep a NeoForge port open.
- Feature order: custom trim pipeline -> mortar & pestle/trimming dust -> styles -> custom trim designer
  (trimming station). Armor only first. Details and rules: `docs/plans/design.md`.
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-08 #2 phase 0 scaffold: Fabric 26.3, gametests via `fabricApi.configureTests` (src/gametest)
- 2026-11-08 #1 coordinator worktree set up (moonfish, detached at origin/main)
- 2026-11-08 design plan (docs/plans/design.md), Fabric chosen
- 2026-11-08 lean-project bootstrap (CLAUDE.md, workflow.md, HANDOFF.md)

## Next
1. Verify `.\gradlew build` in the real checkout; if it passes, set `after_merge` in workflow.md (small PR).
2. Spec phase 1 pipeline: first find where 26.3 armor/trim rendering hooks live.

## Open questions (for the user)
- Style list/rules; misc features; art approach (placeholders first?).

## Gotchas / don'ts
- None yet.
