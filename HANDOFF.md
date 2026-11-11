# Handoff
_Updated: 2026-11-11 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). Styles: Echoing (#46), Slime + rainbow Pulsing (#47) merged; next polish and step 4.

## Decisions for this phase (and why)
- Phase 4 (user, 2026-11-09): see the spec; per-piece editor, procedural shades, advanced mode pins shades,
  written template consumed per use but copyable, inline storage + validation + write cooldown.
- Design shading (user, 2026-11-10, tuned by eye vs vanilla): local ramps + bevel + face light + noise/glints;
  constants tuned together (change one, re-render the vanilla comparison). CNN rejected.
- Style tuning (user): pulsing depth 7, twinkling 60%, pulse floor OKLab L 0.25 (slide kept; v57 dim rejected). Cosmetics (user, 2026-11-10):
  every look change goes to the workbench artifact before any in-game test; mockups artifact-only; trim it as we go.
  Workbench (user, 2026-11-11, v53): visuals + controls only, no prose ("i dont really read any of the text");
  OKLab-only mixer, no Data tab, no status list, no reach/gamut/tray. Ask decisions as real questions, not lists.
- Portal styles (user, 2026-11-10; mockup v34): Gateway (nether star) = grayscale nether portal anim recolored by
  palette (block-light floor 11). Voided (dragon's breath) = exact end portal look via patched shader (only
  no-custom-shaders exception; shader-free alts rejected), layers recolored by palette (peak-channel x 1.25). Both ignore trim texel shades.
- Style recipes (user, 2026-11-10): mixing takes no additives; styling = mortar + 1 dust + 1 additive -> 1 dust
  (-1 durability, restyle replaces); milk bucket + 1 styled dust -> 1 uncolored dust (bucket back), the only uncolored route.
- Dust tuner (user, 2026-11-11; `docs/plans/dust-tuner.md`, workbench Tuner tab): pick each shade, station lists the
  materials; "tune armor" = a trimmed piece put back in, animation only. Pricing deferred ("worry about price later").
  Max customization (user): basic mode + per-style advanced options (no layer stack yet); "break-it" toggle lifts
  limits for edge-case testing. Style by style; Pulsing mocked (v66, no presets yet); extras (glow, per-piece...) decided per style.

## Done (newest first, keep the last few)
- 2026-11-11 #49 dust tuner plan: per-style advanced Pulsing (slide / fade-between-colors with vanilla-shaped ramps,
  loop past darkest). Workbench v66: Tuned dust in mixer/Worn, prose cut, Tuner 3D view + timeline.
- 2026-11-11 #47 Slime (`client/render/slime`, slimeball) + rainbow uncolored Pulsing (`RainbowRamp`,
  `StyleRenderer.pulsedPalette`); `bodyY`/`bodyX` moved to `client/render/BodyMap`.

## Next
1. User to see Slime + rainbow Pulsing in game (only client GameTest screenshots so far).
2. Gateway: user picks smooth/contrast (v34). Station polish: preview button text truncated; swatch digits 0/2 odd glyphs.
3. Spec/dispatch phase 4 step 4 (3D viewer); shading prototype `<git dir>/lean/specs/design-shading-*.py`.
4. Dust tuner: next style's advanced options (style by style, after Pulsing); 3 open questions on the Tuner tab. Then dust separator (`docs/plans/dust-separator.md`, decisions inside; user, 2026-11-10).
5. Workbench artifact (v66; keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
