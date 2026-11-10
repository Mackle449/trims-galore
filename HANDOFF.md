# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer: trimming station, freeform designs) spec approved 2026-11-09
(`docs/plans/phase-4-designer.md`, all Defaults accepted). Step 1 (data) merged; step 2 (render) dispatched.

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests only at milestones (now in CLAUDE.md).
- Pulsing depth stays 7 (user, 2026-11-09): at peak the trim goes flat near-black; that is intended.
- Phase 4 (user, 2026-11-09): station as in design.md; per-piece editor, 3D viewer if feasible; player draws the
  shape, shades are procedural, advanced mode pins palette shades; written template consumed per use but copyable;
  some limit (spec: inline storage + validation + per-player write cooldown). Blank = netherite upgrade
  template + 4 crying obsidian + 4 popped chorus fruit; copy = vanilla duplication shape with a blank as the material block.

## Done (newest first, keep the last few)
- 2026-11-09 #33 phase 4 step 1: TrimDesign (deflate, 2048 raw bytes, cap 4096 compressed), Cells, PieceRegions,
  PatternSource union (Vanilla still a bare id, Design = {design:{name,cells}}), blank/written templates, blank,
  copy and DesignTrimRecipe (tag `trimsgalore:design_trim_additions`; armor stores partFor(slot)), tg1: share codes
- 2026-11-09 #32 phase 4 spec
- 2026-11-09 #31 phase 3 closed: architecture.md graduated (80 lines), test policy in CLAUDE.md, pulsing client
  GameTest (shift 0 = unstyled, half period differs, trim-only); full client GameTest run passed, screenshots reviewed

## Next
1. Review step 2 (render: DesignShader, mixin early return replaced, styles on designs); then step 3 (station).
2. Project workbench artifact (mixer, styles, crafting, data): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- None.

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
