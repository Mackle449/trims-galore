# Handoff
_Updated: 2026-11-11 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). Styles: Echoing (#46), Slime + rainbow Pulsing (#47) merged; next polish and step 4.

## Decisions for this phase (and why)
- Tests (user): few JUnit + one build; client GameTests only at milestones, never a debug loop (CLAUDE.md).
- Phase 4 (user, 2026-11-09): see the spec; per-piece editor, procedural shades, advanced mode pins shades,
  written template consumed per use but copyable, inline storage + validation + write cooldown.
- Design shading (user, 2026-11-10, tuned by eye vs vanilla): local ramps + bevel + face light + noise/glints;
  constants tuned together (change one, re-render the vanilla comparison). CNN rejected.
- Style tuning (user): pulsing depth 7, twinkling 60%, pulse floor OKLab L 0.25. Cosmetics (user, 2026-11-10):
  every look change goes to the workbench artifact before any in-game test; mockups artifact-only; trim it as we go.
- Portal styles (user, 2026-11-10): Gateway (nether star) = grayscale nether portal anim recolored by palette
  (block-light floor 11). Voided (dragon's breath) = exact end portal look via our runtime-patched shader (only
  exception to no-custom-shaders; shader-free alts rejected), layers recolored by palette (peak-channel x 1.25).
  Trim texel shades ignored by both. Mockup: workbench v34.
- Style recipes (user, 2026-11-10): mixing takes no additives; styling = mortar + 1 dust + 1 additive -> 1 dust
  (-1 durability, restyle replaces); milk bucket + 1 styled dust -> 1 uncolored dust (bucket back), the only uncolored route.
- Next styles (user, 2026-11-11; all details in `docs/plans/sculk-slime-styles.md`, workbench v48): Echoing (echo
  shard, sculk look, sculk-sensor sound blooms), Slime (scrolling body gradient), uncolored Pulsing = next rainbow color each pulse.
- Dust tuner (user, 2026-11-11; `docs/plans/dust-tuner.md`, workbench Tuner tab): pick each shade, station lists the
  materials; "tune armor" = a trimmed piece put back in, animation only. Pricing deferred ("worry about price later").

## Done (newest first, keep the last few)
- 2026-11-11 #47 Slime (`client/render/slime`, slimeball) + rainbow uncolored Pulsing (`RainbowRamp`,
  `StyleRenderer.pulsedPalette`); `bodyY`/`bodyX` moved to `client/render/BodyMap`.
- 2026-11-11 #46 Echoing (`client/render/echoing`): sculk ranks -> palette, blooms on sounds/steps/attacks (entity
  hits)/hits (projectile pos, melee aim ray); 4 shared passive groups; mixins 5 (`LivingEntityDamageEventMixin`).

## Next
1. User to see Slime + rainbow Pulsing in game (only client GameTest screenshots so far).
2. Gateway follow-up: user to pick smooth/contrast (workbench v34). Station polish (small): preview button text truncated ("Preview: Gold Mater..."); swatch digits 0 and 2 render
   as odd glyphs; lang key `station.status.invalid` unused.
3. Spec/dispatch phase 4 step 4 (3D viewer); shading prototype `<git dir>/lean/specs/design-shading-*.py`.
4. Dust tuner mockups on the workbench Tuner tab (plan file uncommitted until the user asks). Then dust separator (`docs/plans/dust-separator.md`, decisions inside; user, 2026-11-10).
5. Workbench artifact (keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
