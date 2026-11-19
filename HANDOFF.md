# Handoff
_Updated: 2026-11-18 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): tuner step 1 (#64), grindstone + essence (#65), journal (#66)
merged. Next tuner steps 2-4, advancements last.

## Decisions for this phase (and why)
- Design shading (user, 2026-11-10): local ramps + bevel + face light + noise/glints, constants tuned together vs vanilla.
- Style tuning (user): pulsing depth 7, twinkling strength 1.0 (2026-11-12); pulse floor dropped (#51). Cosmetics (user, 2026-11-10):
  every look change goes to the workbench artifact before any in-game test; mockups artifact-only; trim it as we go.
  Workbench (user, 2026-11-11, v53): visuals + controls only, no prose ("i dont really read any of the text");
  OKLab-only mixer, no Data tab, no status list, no reach/gamut/tray. Ask decisions as real questions, not lists.
- Portal styles (user, 2026-11-10; v34): Gateway = grayscale nether portal anim recolored by palette (light 11);
  Voided = exact end portal via patched shader (only custom-shader exception), layers recolored. Both ignore texel shades.
- Style recipes (user, 2026-11-10): see architecture.md (mixing, styling, milk = the only uncolored route).
- Dust tuner (user, 2026-11-11; `docs/plans/dust-tuner.md`, workbench Tuner tab): basic + per-style advanced options,
  break-it toggle for edge cases; settled style by style; discuss options before mocking.
- Rule (user, 2026-11-11): standard = tuner defaults; workbench = game's exact math (pinned JUnit).
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only essence source (1 + style + glow + design); journal holds at most 32 saved dusts.

## Done (newest first, keep the last few)
- 2026-11-18 #66 Journal: item (book + template, template returned), attachment `trimsgalore:journal` (32 entries,
  lenient load), offhand save/rename/delete payloads, `KnowledgeLevelsPayload` sync, `client/journal/JournalScreen`.
- 2026-11-18 #65 Grindstone removes both trim components and gives `trimsgalore:trimming_essence` (user texture) to
  the inventory: 1 + style + glow + design (`essence.json`); GrindstoneMenuMixin + GrindstoneResultSlotMixin.
- 2026-11-18 #64 Tuner step 1: pigment JSON (`data/minecraft/trimsgalore/pigment/`, regen
  `TRIMSGALORE_REGEN_PIGMENTS=1 ./gradlew test --tests '*PigmentGeneratorTest'`), `style_params` on trims (clamped,
  ranges in trim_style JSON), `DustPricing.price` -> `DustBill`; `dust_tuning.json` beside knowledge_levels.json.
## Next
1. Tuner step 2 (render `style_params`) and step 3 (block + screen; must
   sync pigments + tuning to clients, map the bill to items, cap/cache `nearest()` (O(n^3)), lenient param names).
   Journal gaps: tuner loading, tuned-palette dust preview, nothing writes mortar parts yet. Advancements last.
2. User to see Slime, rainbow Pulsing, Twinkling, Magmatic in game. Station polish (mocked v106): no swatch digits,
   "Shades" preview, < > arrows; then step 4 (3D viewer). Drafts: `trim-removal.md`, `dust-separator.md`.
3. Textures (user draws in workbench Paint; db `sprites`, pulled to repo): next journal (tuner done: `dust_tuner_side`/`_bottom`, top = vanilla).
   Workbench (v146): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots are wiped by the next run and live in the worker's worktree (removed at merge);
  review them there before merging, or re-run in the real checkout.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
