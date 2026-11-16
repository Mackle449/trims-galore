# Handoff
_Updated: 2026-11-15 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). Styles: Echoing (#46), Slime + rainbow Pulsing (#47) merged; next polish and step 4.

## Decisions for this phase (and why)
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
  limits for edge-case testing. Style by style (Pulsing..Gateway mocked); discuss options before mocking.
- Rule (user, 2026-11-11): standard = tuner defaults; workbench = game's exact math (pinned JUnit).

## Done (newest first, keep the last few)
- 2026-11-15 #57 Twinkling sparkle lift 0.5 fixed (`StyleRenderer.liftSparkle`); uncolored Twinkling = opal preset
  (`UncoloredPresets.OPAL`, random lifted shade per sparkle). User to see both in game.
- 2026-11-15 #56 Glow = on/off flag (`GlowDustRecipe`: dust + glow ink sac); Glowing style removed (old ids -> glow).
- 2026-11-15 #55 Uncolored = tuner presets (`UncoloredPresets`); Gateway 0-7; Voided 2; Slime `shape` + `trim_brightness`.

## Next
1. Dust tuner (decisions in `docs/plans/dust-tuner.md`): Gateway full range + all options kept (v88/v97); Voided advanced (all kept),
   Twinkling sparkle lift 0.5, milk Twinkling = opal (v99-101). Uncolored = tuner preset (palette + settings).
   Workbench menus look exactly in-game (user 2026-11-15): Station done (v103, vanilla font/sprites); Tuner screen
   next (palette left, bill right; Advanced = page 2), after the tuner workflow discussion the user asked for.
2. User to see Slime, rainbow Pulsing, Twinkling, Magmatic in game (GameTest screenshots only so far).
3. Station polish (preview button text; dark swatch digits drawn without shadow, `TrimmingStationScreen:499`); then step 4 (3D viewer; `<git dir>/lean/specs/design-shading-*.py`).
4. Tuner questions settled (own block, vanilla pigments, no base cost yet, no catalyst). Drafts to discuss (uncommitted):
   `docs/plans/trim-removal.md`, `docs/plans/trimming-journal.md` (per-player knowledge from templates gates crafts; journal = its view). Then dust separator (`docs/plans/dust-separator.md`).
   Workbench (v103; keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
