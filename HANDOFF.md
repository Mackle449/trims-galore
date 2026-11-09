# Handoff
_Updated: 2026-11-08 - at most 45 lines; update in place, don't append._

## Goal right now
Design phase: core features settled in `docs/plans/design.md`. Next: confirm MC version, scaffold.

## Decisions for this phase (and why)
- MC version: latest stable release - user's choice; confirm the exact number when scaffolding.
- Loader: Fabric - simpler render hooks, Sodium/Iris audience; render code isolated to keep a NeoForge port open.
- Feature order: custom trim pipeline -> mortar & pestle/trimming dust -> styles -> custom trim designer
  (trimming station). Armor only first. Details and rules: `docs/plans/design.md`.
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-08 #1 coordinator worktree set up (moonfish, detached at origin/main)
- 2026-11-08 design plan (docs/plans/design.md), Fabric chosen
- 2026-11-08 lean-project bootstrap (CLAUDE.md, workflow.md, HANDOFF.md)

## Next
1. Confirm exact MC version + Fabric/Fabric API versions; spec phase 0 scaffold + phase 1 pipeline.

## Open questions (for the user)
- Style list/rules; misc features; art approach (placeholders first?).

## Gotchas / don'ts
- None yet.
