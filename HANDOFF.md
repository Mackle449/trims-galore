# Handoff
_Updated: 2026-11-12 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). Styles: Echoing (#46), Slime + rainbow Pulsing (#47) merged; next polish and step 4.

## Decisions for this phase (and why)
- Phase 4 (user, 2026-11-09): see the spec.
- Design shading (user, 2026-11-10): local ramps + bevel + face light + noise/glints, constants tuned together vs vanilla.
- Style tuning (user): pulsing depth 7, twinkling strength 1.0 (2026-11-12); pulse floor dropped (#51). Cosmetics (user, 2026-11-10):
  every look change goes to the workbench artifact before any in-game test; mockups artifact-only; trim it as we go.
  Workbench (user, 2026-11-11, v53): visuals + controls only, no prose ("i dont really read any of the text");
  OKLab-only mixer, no Data tab, no status list, no reach/gamut/tray. Ask decisions as real questions, not lists.
- Portal styles (user, 2026-11-10; v34): Gateway = grayscale nether portal anim recolored by palette (light 11);
  Voided = exact end portal via patched shader (only custom-shader exception), layers recolored. Both ignore texel shades.
- Style recipes (user, 2026-11-10): see architecture.md (mixing, styling, milk = the only uncolored route).
- Dust tuner (user, 2026-11-11; `docs/plans/dust-tuner.md`, workbench Tuner tab): pick each shade, station lists the
  materials; "tune armor" = a trimmed piece put back in, animation only. Pricing deferred ("worry about price later").
  Max customization (user): basic mode + per-style advanced options (no layer stack yet); "break-it" toggle lifts
  limits for edge-case testing. Style by style; Pulsing, Twinkling, Slime, Magmatic, Echoing mocked; discuss options before mocking.
- Rule (user, 2026-11-11): standard style = its tuner style at defaults; workbench runs the game's exact math (pinned JUnit).

## Done (newest first, keep the last few)
- 2026-11-13 #54 Echoing breathes 2x vanilla (`EchoingAnimation.SPEED = 2`, a sculk frame every 10 ticks); blooms unchanged.
- 2026-11-12 #53 Magmatic and Gateway are palette shades only (`LavaShading.hotColor`, `LavaKey.hot`, `Animated.hot()`
  removed): lava v -> `shadeAt(pal, (1-v)*5)`. Twinkling `HALO_SCALE` 0.54 -> 1.0 ("twice as apparent").

## Next
1. Dust tuner: Gateway advanced options next (user, 2026-11-13; discuss options, then mock), then Voided / Glowing.
   Decisions per style in `docs/plans/dust-tuner.md`; advanced options are mock-only until tuner phase 2.
2. User to see Slime, rainbow Pulsing, Twinkling 1.0 and hot-spot-free Magmatic in game (GameTest screenshots only so far).
3. Gateway: user picks smooth/contrast (v34). Station polish: preview button text truncated; swatch digits 0/2 odd glyphs.
4. Spec/dispatch phase 4 step 4 (3D viewer); shading prototype `<git dir>/lean/specs/design-shading-*.py`.
5. Tuner: 3 open questions on the Tuner tab. Then dust separator (`docs/plans/dust-separator.md`).
   Workbench (v87; keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
