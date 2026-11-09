# Handoff
_Updated: 2026-11-08 - at most 45 lines; update in place, don't append._

## Goal right now
Design phase: agree on the feature set, then pick loader and MC version, then scaffold the Gradle project.

## Decisions for this phase (and why)
- MC version: latest stable release - user's choice; confirm the exact number when scaffolding.
- Loader: undecided on purpose - some planned features may only be feasible on one loader; decide after the
  feature list is settled.
- First focus areas: new trim patterns/materials and a visual overhaul of trim rendering (details to discuss).
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-08 lean-project bootstrap (CLAUDE.md, workflow.md, HANDOFF.md)

## Next
1. Design chat: list features (patterns, materials, visuals, functionality), note loader constraints of each.
2. Pick loader + MC version; write the scaffold plan in `docs/plans/`.
3. Set up the coordinator worktree.

## Open questions (for the user)
- Which features exactly? Any must-have that forces a loader choice?

## Gotchas / don'ts
- None yet.
