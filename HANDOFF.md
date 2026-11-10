# Handoff
_Updated: 2026-11-10 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). In parallel: portal styles, Gateway merged (#43), Voided next; additive-per-dust pending.

## Decisions for this phase (and why)
- Tests (user): few JUnit + one build; client GameTests only at milestones, never a debug loop (CLAUDE.md).
- Phase 4 (user, 2026-11-09): see the spec; per-piece editor, procedural shades, advanced mode pins shades,
  written template consumed per use but copyable, inline storage + validation + write cooldown.
- Design shading (user, 2026-11-10, tuned by eye vs vanilla): local ramps + bevel + face light + noise/glints;
  constants tuned together (change one, re-render the vanilla comparison). CNN rejected.
- Style tuning (user): pulsing depth 7, twinkling 60% (HALO_SCALE 0.54), pulse floor at OKLab L 0.25.
- Cosmetics (user, 2026-11-10): every look change goes to the workbench artifact for review before any in-game
  test; all mockups are artifact-based; trim unneeded artifact parts as we go.
- Portal styles (user, 2026-11-10), pulled ahead of phase 4's end: Gateway (nether star) = grayscale nether portal
  anim recolored by palette (`animated_texture`: block-light floor 11, sky unchanged; magmatic untouched); Voided (dragon's
  breath) = own copy of the end_portal shader with the 16 layer colors as input, palette shades at vanilla
  luminance (back dark, front light). Overrides the no-custom-shader rule for Voided only (Iris may draw it
  plainly). Trim texel shades ignored by both. Mockup: workbench v29.
- Additive per dust (user, 2026-11-10, proposal awaiting OK): mortar with N parts + K additives gives min(N,K)
  styled dust; the other parts stay in the grid as unstyled dust of the same blend (recipe remainders, no mixin).

## Done (newest first, keep the last few)
- 2026-11-10 #43 Gateway style (`trimsgalore:gateway`, nether star, uncolored); per-style uncolored keys
  `item.trimsgalore.trim.uncolored.<style>` (trimsgalore namespace only); failed source draws unstyled.
- 2026-11-10 #42 `StationClientGameTest` (screenshots, reusable for step 5); milestone client run all pass.

## Next
1. Spec + dispatch Voided: spike first (own end_portal shader copy with color uniform on a per-texel trim mesh:
   worn, item, GUI), Opus worker. Additive-per-dust: on user OK, update workbench Crafting tab, then dispatch.
2. Station polish (small): preview button text truncated ("Preview: Gold Mater..."); swatch digits 0 and 2 render
   as odd glyphs; lang key `station.status.invalid` unused.
3. Spec/dispatch phase 4 step 4 (3D viewer). Shading prototype: `<git dir>/lean/specs/design-shading-*.py`.
4. Then dust separator (`docs/plans/dust-separator.md`; exact return via 840ths buffer, 1 ghast tear per
   item out, partial buffers lost on break; user, 2026-11-10).
5. Workbench artifact (keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); it is 89/80 lines, trim it.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- Stacked PRs: `ship merge` deletes the base branch, which closes the stacked PR; reopen it against main.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch).
