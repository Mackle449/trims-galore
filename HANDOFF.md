# Handoff
_Updated: 2026-11-10 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer: trimming station, freeform designs) spec approved 2026-11-09
(`docs/plans/phase-4-designer.md`, all Defaults accepted). Steps 1 (data) and 2 (render) merged; step 3 (station + flat editor) dispatched 2026-11-10.

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests only at milestones, never as a
  debug loop (each run opens a client + world; both rules in CLAUDE.md).
- Pulsing depth stays 7 (user, 2026-11-09): at peak the trim goes flat near-black, designs included; intended.
- Twinkling at 60% strength (user, 2026-11-09): HALO_SCALE 0.54 (was 0.9); centre peaks 0/69/138/69.
- Phase 4 (user, 2026-11-09): station as in design.md; per-piece editor, 3D viewer if feasible; player draws the
  shape, shades are procedural, advanced mode pins palette shades; written template consumed per use but copyable;
  some limit (spec: inline storage + validation + per-player write cooldown). Blank = netherite upgrade
  template + 4 crying obsidian + 4 popped chorus fruit; copy = vanilla duplication shape with a blank as the material block.

## Done (newest first, keep the last few)
- 2026-11-10 #37 plans: portal styles, dust separator; #36 rule: no client GameTest debug loops
- 2026-11-10 #35 twinkling at 60% (generator HALO_SCALE 0.54, twinkling.png regenerated)
- 2026-11-10 #34 phase 4 step 2: DesignShader (edge-distance bevel {2,4,5}, top-left light, pinned exact, faces
  shade independently), DesignTextureCache (synthetic ids trimsgalore:design/N, 32 MiB LRU), designs always via our
  cache; `ArmorTrimTextures.baseTexture(ResolvedTrim, LayerType)` is the one base lookup; DesignClientGameTest
- 2026-11-09 #33 phase 4 step 1: TrimDesign, Cells, PieceRegions, PatternSource union, templates, recipes, tg1: codes

## Next
1. Review step 3 PR (station block/menu, flat editor, WriteDesignPayload + cooldown); then step 4 (3D viewer).
2. Post-merge client run (2026-11-10) passed; test design is a full-face fill in a test palette, so a realistic
   shading look waits for the editor (or a sample-design test in step 5).
3. After phase 4: portal styles (`docs/plans/portal-styles.md`; nether = portal texture recolor, nether star;
   end = exact vanilla end_portal render type on a per-texel trim mesh, dragon's breath; user, 2026-11-10).
4. Then dust separator (`docs/plans/dust-separator.md`; exact return via 840ths buffer, 1 ghast tear per
   item out, partial buffers lost on break; user, 2026-11-10).
5. Project workbench artifact (mixer, styles, crafting, data): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- None.

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge; for a visual check, run
  the client GameTest in the real checkout.
