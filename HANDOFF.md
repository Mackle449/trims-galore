# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 3 (styles): spec `docs/plans/phase-3-styles.md` (#22), 4 steps. Steps 1-2 merged (#23, #24). OKLab (#25), glow pulse (#26), overlay+twinkling (#28), magmatic lava (#27), uncolored magma (#29), pulse palette shift (#30) merged. In flight: step 4 worker (phase3-step4-close). Permanent decisions and code notes: `docs/claude/architecture.md`.

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests/screenshots only at milestones.
- Additive goes in the mortar grid (not a part; consumed); one style per dust; conflicting styles = no match.
- Pulsing = palette shift (OKLab, 1/4-step quantized, period 40, depth 7); no light/GUI color pulse (#26 superseded).
- Styles: pulsing (blaze powder), glowing (glow ink sac), twinkling (glowstone dust), magmatic (magma cream);
  animate on armor, icons and the dust icon. No custom shaders (Iris compatibility).
- Dust blends in OKLab (user, 2026-11-09; chosen over pigment mixing via the mockup toggle).
- Styles are data (`trimsgalore:trim_style` dynamic registry, effects are code) so datapacks can add more.

## Done (newest first, keep the last few)
- 2026-11-09 #30 pulsing = palette shift (StyleRenderer.shift/shiftPalette, 29 palettes) on armor, icons, dust icon
- 2026-11-09 #29 uncolored magma dust (PaletteSource.None id 3, style JSON uncolored:true)
- 2026-11-09 #27 magmatic = per-frame lava recolor (client/render/lava, source flow|still, speed), full-bright
- 2026-11-09 #28 overlay pass, 32 MiB byte cache, twinkling asset (generated loop, sin^2, halo, interp x4, near-white)
- 2026-11-09 #26 pulsing = glow pulse (light to full-bright; GUI color pulse via ItemDisplayContext.GUI); non-trim px test
- 2026-11-09 #25 dust blends in OKLab (50/50 gold+lapis = mockup's #9DB59D...)
- 2026-11-09 #24 step 2: pulsing + glowing (3rd wrap on trim submitModel; icon quad variants, GUI is always full-bright)
- 2026-11-09 #23 step 1: `trimsgalore:trim_style` registry (data/trimsgalore/trimsgalore/trim_style), `trimsgalore:style`
  component, mortar additive rules (assemble reuses matches() result per thread), smithing carries style
- 2026-11-09 #22 phase 3 spec (user OK'd defaults: data-driven styles, separate `trimsgalore:style` component)
- 2026-11-09 phase 2 closed: decisions graduated to `docs/claude/architecture.md`
- 2026-11-09 #20 Trimming Dust icon = vanilla redstone read at runtime, shades -> palette by luminance (#18 superseded)
- 2026-11-09 #16 step 4: Blend trims render on armor + icons, pixel-exact vs vanilla (incl. darker variants)

## Next
1. Review step 4 PR: review its client GameTest screenshots (paths in report) BEFORE merge; docs = architecture.md
   <= 80 lines, test policy in CLAUDE.md. Then close phase 3 and pick phase 4 scope with the user.
2. Project workbench artifact (mixer, styles, crafting, data): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Misc features (phase 4+).

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
