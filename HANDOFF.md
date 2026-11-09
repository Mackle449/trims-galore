# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 3 (styles): spec `docs/plans/phase-3-styles.md` written 2026-11-09, 4 steps. Next: commit it, dispatch step 1
(data). Permanent decisions and code notes: `docs/claude/architecture.md`.

## Decisions for this phase (and why)
- Additive goes in the mortar grid (not a part; consumed); one style per dust; conflicting styles = no match.
- Styles: pulsing (blaze powder), glowing (glow ink sac), twinkling (glowstone dust), magmatic (magma cream);
  animate on armor, icons and the dust icon. No custom shaders (Iris compatibility).
- Styles are data (`trimsgalore:trim_style` dynamic registry, effects are code) so datapacks can add more.

## Done (newest first, keep the last few)
- 2026-11-09 #21 `.claude/settings.json` defaults sessions/workers to `bypassPermissions` (all lean projects)
- 2026-11-09 phase 2 closed: decisions graduated to `docs/claude/architecture.md`
- 2026-11-09 #20 Trimming Dust icon = vanilla redstone read at runtime, shades -> palette by luminance (#18 superseded)
- 2026-11-09 #16 step 4: Blend trims render on armor + icons, pixel-exact vs vanilla (incl. darker variants)

## Next
1. User OK on the spec's Defaults, then commit spec and dispatch step 1 (data: registry, component, mortar rules,
   smithing, tooltips). Step 2 cheap effects, step 3 animated overlay frames, step 4 mockup + docs.
2. Color-space mockup: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Misc features (phase 4+).

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
