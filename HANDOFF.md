# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 3 (styles): spec `docs/plans/phase-3-styles.md` (#22), 4 steps. Step 1 merged (#23); step 2 (pulsing + glowing render) with Opus worker `phase3-step2-cheap-effects`. Permanent decisions and code notes: `docs/claude/architecture.md`.

## Decisions for this phase (and why)
- Additive goes in the mortar grid (not a part; consumed); one style per dust; conflicting styles = no match.
- Styles: pulsing (blaze powder), glowing (glow ink sac), twinkling (glowstone dust), magmatic (magma cream);
  animate on armor, icons and the dust icon. No custom shaders (Iris compatibility).
- Styles are data (`trimsgalore:trim_style` dynamic registry, effects are code) so datapacks can add more.

## Done (newest first, keep the last few)
- 2026-11-09 #23 step 1: `trimsgalore:trim_style` registry (data/trimsgalore/trimsgalore/trim_style), `trimsgalore:style`
  component, mortar additive rules (assemble reuses matches() result per thread), smithing carries style
- 2026-11-09 #22 phase 3 spec (user OK'd defaults: data-driven styles, separate `trimsgalore:style` component)
- 2026-11-09 #21 `.claude/settings.json` defaults sessions/workers to `bypassPermissions` (all lean projects)
- 2026-11-09 phase 2 closed: decisions graduated to `docs/claude/architecture.md`
- 2026-11-09 #20 Trimming Dust icon = vanilla redstone read at runtime, shades -> palette by luminance (#18 superseded)
- 2026-11-09 #16 step 4: Blend trims render on armor + icons, pixel-exact vs vanilla (incl. darker variants)

## Next
1. Review step 2 PR (I review: render + client GameTests, view screenshots before re-running); then step 3
   (twinkling + magmatic overlay frames), step 4 (mockup + docs).
2. Color-space mockup: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Misc features (phase 4+).

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
