# Handoff
_Updated: 2026-11-10 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). In parallel: portal styles, Gateway in progress (worker `gateway-style`), Voided waits.

## Decisions for this phase (and why)
- Tests (user): few JUnit + one build; client GameTests only at milestones, never a debug loop (CLAUDE.md).
- User, 2026-11-09: pulsing depth 7 (flat near-black peak, intended); twinkling 60% (HALO_SCALE 0.54).
- Phase 4 (user, 2026-11-09): see the spec; per-piece editor, procedural shades, advanced mode pins shades,
  written template consumed per use but copyable, inline storage + validation + write cooldown.
- Design shading (user, 2026-11-10, tuned by eye vs vanilla): local only; ramps along strokes, top-left lit thick
  areas, lit-cylinder face light, smooth noise + glints. Constants tuned together: change one, re-render the
  vanilla comparison. A CNN was rejected (no learnable signal; asset risk).
- Pulse floor (user, 2026-11-10): palettes whose index 7 is lighter than OKLab L 0.25 darken toward it.
- Cosmetics (user, 2026-11-10): every look change goes to the workbench artifact for review before any in-game
  test; all mockups are artifact-based; trim unneeded artifact parts as we go.
- Portal styles (user, 2026-11-10), pulled ahead of phase 4's end: Gateway (nether star) = grayscale nether portal
  anim recolored by palette (one `animated_texture` effect, magmatic as alias, pixel-identical); Voided (dragon's
  breath) = own copy of the end_portal shader with the 16 layer colors as input, palette shades at vanilla
  luminance (back dark, front light). Overrides the no-custom-shader rule for Voided only (Iris may draw it
  plainly). Trim texel shades ignored by both. Voided starts after Gateway merges (same files). Mockup: workbench v29.

## Done (newest first, keep the last few)
- 2026-11-10 #42 `StationClientGameTest` (block, nets, armor backdrops, advanced; screenshots, reusable for step 5);
  4 public test hooks on TrimmingStationScreen. Milestone client run: all suites pass.
- 2026-11-10 #38/#39/#41 station block/menu/flat editor, DesignWriter; armor sheet backdrop, DesignShader.

## Next
1. Review/merge Gateway PR (worker `gateway-style`), then spec + dispatch Voided: spike first (own end_portal
   shader copy with color uniform on a per-texel trim mesh: worn, item, GUI), Opus worker.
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
