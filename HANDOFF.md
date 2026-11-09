# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 3 (styles): spec `docs/plans/phase-3-styles.md` (#22), 4 steps. Steps 1-2 merged (#23, #24). OKLab (#25), glow pulse (#26), overlay+twinkling (#28), magmatic lava (#27), uncolored magma (#29) merged. In flight: pulse-palette-shift worker. Permanent decisions and code notes: `docs/claude/architecture.md`.

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests/screenshots only at milestones.
- Additive goes in the mortar grid (not a part; consumed); one style per dust; conflicting styles = no match.
- Styles: pulsing (blaze powder), glowing (glow ink sac), twinkling (glowstone dust), magmatic (magma cream);
  animate on armor, icons and the dust icon. No custom shaders (Iris compatibility).
- Dust blends in OKLab (user, 2026-11-09; chosen over pigment mixing via the mockup toggle).
- Styles are data (`trimsgalore:trim_style` dynamic registry, effects are code) so datapacks can add more.

## Done (newest first, keep the last few)
- 2026-11-09 #29 uncolored magma dust (PaletteSource.None id 3, style JSON uncolored:true)
- 2026-11-09 #27 magmatic = per-frame lava recolor (client/render/lava, source flow|still, speed), full-bright
- 2026-11-09 #28 overlay pass, 32 MiB byte cache, twinkling asset (generated loop, sin^2, halo, interp x4, near-white)
- 2026-11-09 #26 pulsing = glow pulse (light to full-bright; GUI color pulse via ItemDisplayContext.GUI); non-trim px test
- 2026-11-09 #25 dust blends in OKLab (50/50 gold+lapis = mockup's #9DB59D...)
- 2026-11-09 #24 step 2: pulsing + glowing (3rd wrap on trim submitModel; icon quad variants, GUI is always full-bright)
- 2026-11-09 #23 step 1: `trimsgalore:trim_style` registry (data/trimsgalore/trimsgalore/trim_style), `trimsgalore:style`
  component, mortar additive rules (assemble reuses matches() result per thread), smithing carries style
- 2026-11-09 #22 phase 3 spec (user OK'd defaults: data-driven styles, separate `trimsgalore:style` component)
- 2026-11-09 #21 `.claude/settings.json` defaults sessions/workers to `bypassPermissions` (all lean projects)
- 2026-11-09 phase 2 closed: decisions graduated to `docs/claude/architecture.md`
- 2026-11-09 #20 Trimming Dust icon = vanilla redstone read at runtime, shades -> palette by luminance (#18 superseded)
- 2026-11-09 #16 step 4: Blend trims render on armor + icons, pixel-exact vs vanilla (incl. darker variants)

## Next
1. Review pulse-palette-shift PR. Then step 4: docs (architecture.md over 80-line budget: trim; 4 mixins incl.
   RenderTypeAccessor; add test policy to CLAUDE.md Run & test) + one phase-end client GameTest run.
2. Project workbench artifact (mixer, styles, crafting, data): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Misc features (phase 4+).

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
