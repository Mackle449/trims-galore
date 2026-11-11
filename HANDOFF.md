# Handoff
_Updated: 2026-11-10 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer) spec approved 2026-11-09 (`docs/plans/phase-4-designer.md`). Steps 1-3 merged and seen
in game (#42 station test). Portal styles (#43, #45) and style recipes (#44) merged; next: small polish, then step 4.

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

## Done (newest first, keep the last few)
- 2026-11-10 #44 StyleDustRecipe (`style_dust`), UncoloredDustRecipe (`uncolored_dust`, milk); mixing keeps a style
  only if every part has it; static `TrimStyles.registries()` lets assemble() see styles (set on server start/join).
- 2026-11-10 #45 Voided: runtime-patched vanilla end_portal shader + color strip (PipelineCache insert, recompile on
  reload), per-texel mesh, Iris fallback = vanilla END_PORTAL (untested). architecture.md back to 80 lines.
- 2026-11-10 #43 Gateway style (`trimsgalore:gateway`, nether star, uncolored); per-style uncolored keys
  `item.trimsgalore.trim.uncolored.<style>` (trimsgalore namespace only); failed source draws unstyled.

## Next
1. Ship `docs/plans/compat.md` (local, untracked) with the next PR.
   Gateway follow-up: user to pick smooth/contrast in workbench v34, then a small worker change.
2. Station polish (small): preview button text truncated ("Preview: Gold Mater..."); swatch digits 0 and 2 render
   as odd glyphs; lang key `station.status.invalid` unused.
3. Spec/dispatch phase 4 step 4 (3D viewer). Shading prototype: `<git dir>/lean/specs/design-shading-*.py`.
4. Then dust separator (`docs/plans/dust-separator.md`; exact return via 840ths buffer, 1 ghast tear per
   item out, partial buffers lost on break; user, 2026-11-10).
5. Workbench artifact (keep Station and Styles tabs in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- Stacked PRs: `ship merge` deletes the base branch, which closes the stacked PR; reopen it against main.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch).
