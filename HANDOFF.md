# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phases 1 (pipeline) and 2 (mortar & pestle, trimming dust) are complete. Next: design phase 3 (styles,
`docs/plans/design.md`) with the user, then write `docs/plans/phase-3-styles.md`.
Permanent decisions and code notes: `docs/claude/architecture.md`.

## Decisions for this phase (and why)
- (none yet; phase 3 design not started)

## Done (newest first, keep the last few)
- 2026-11-09 #21 `.claude/settings.json` defaults sessions/workers to `bypassPermissions` (all lean projects)
- 2026-11-09 phase 2 closed: decisions graduated to `docs/claude/architecture.md`
- 2026-11-09 #20 Trimming Dust icon = vanilla redstone read at runtime, shades -> palette by luminance (#18 superseded)
- 2026-11-09 #16 step 4: Blend trims render on armor + icons, pixel-exact vs vanilla (incl. darker variants)

## Next
1. Phase 3 design talk with the user. Starting points from design.md: additives mixed into dust set its style
   (blaze powder -> pulsing, magma cream -> magmatic, glowstone dust -> twinkling); stacking rules (one style
   per dust?); where the additive goes (mortar grid slot?); styles avoid custom shaders (Iris compatibility):
   time-varying brightness, full-bright, CPU-animated frames, particles. `style` field already exists on
   `trimsgalore:trim` (always empty); `DustComposition` has no style yet.
2. Color-space mockup (Trimming Dust icon included): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Style list and rules; misc features.

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
