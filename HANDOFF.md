# Handoff
_Updated: 2026-11-18 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): Dust Tuner (step 1 merged #64), journal (#66 open, codec fix
pending), grindstone + essence (#65 open, user texture being added); then tuner steps 2-4, advancements last.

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
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only essence source (1 + style + glow + design); journal holds at most 32 saved dusts.

## Done (newest first, keep the last few)
- 2026-11-18 #64 Tuner step 1: pigment JSON (`data/minecraft/trimsgalore/pigment/`, regen
  `TRIMSGALORE_REGEN_PIGMENTS=1 ./gradlew test --tests '*PigmentGeneratorTest'`), `style_params` on trims (clamped,
  ranges in trim_style JSON), `DustPricing.price` -> `DustBill`; `dust_tuning.json` beside knowledge_levels.json.
- 2026-11-18 #61 Knowledge gate: attachment `trimsgalore:knowledge` (distinct patterns recorded; persistent, kept on
  death, synced; 10-tick inventory scan), `knowledge_levels.json` gates recipes/styles/glow/uncolored/station
  (CraftingMenuMixin, SmithingMenuMixin; Crafter level-0 only), mortar uses deepslate tag, `/trimsgalore knowledge` op 2.
- 2026-11-18 #63 Textures (user-drawn in workbench Paint): mortar, station 6 faces (cube model), blank (written
  reuses it); dust fallback model = vanilla redstone, no mod PNG. Config plan decided (`docs/plans/config.md`).
## Next
1. Merge #65, #66 after their follow-ups. Then tuner step 2 (render `style_params`) and step 3 (block + screen; must
   sync pigments + tuning to clients, map the bill to items, cap/cache `nearest()` (O(n^3)), lenient param names).
   Advancements last (need grind/write/tune/save triggers).
2. User to see Slime, rainbow Pulsing, Twinkling, Magmatic in game. Station polish (mocked v106): no swatch digits,
   "Shades" preview, < > arrows; then step 4 (3D viewer). Drafts: `trim-removal.md`, `dust-separator.md`.
3. Textures (user draws in workbench Paint; db `sprites`, pulled to repo): next journal, tuner faces.
   Workbench (v146): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
