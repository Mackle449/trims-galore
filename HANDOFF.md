# Handoff
_Updated: 2026-11-20 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): tuner step 1 (#64), grindstone (#65), journal (#66), stylish
gem (#68), trim shards (#69), journal designs (#70), tuner 2a (#71) merged. Next: tuner 2b, then steps 3-4.

## Decisions for this phase (and why)
- Style tuning (user): pulsing depth 7, twinkling strength 1.0 (2026-11-12); pulse floor dropped (#51). Cosmetics (user, 2026-11-10):
  every look change goes to the workbench artifact before any in-game test; mockups artifact-only; trim it as we go.
  Workbench (user, 2026-11-11): visuals + controls only, no prose; ask decisions as real questions, not lists.
- Portal styles (user, 2026-11-10; v34): Gateway = grayscale nether portal anim recolored by palette (light 11);
  Voided = exact end portal via patched shader (only custom-shader exception), layers recolored. Both ignore texel shades.
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `docs/plans/dust-tuner.md`, workbench Tuner tab): basic + per-style advanced options,
  break-it toggle for edge cases; settled style by style; discuss options before mocking.
- Rule (user, 2026-11-11): standard = tuner defaults; workbench = game's exact math (pinned JUnit).
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only shards source (1 + style + glow + design); journal holds at most 32 saved dusts.
- 2026-11-19 (user): essence -> trim shards; station = smithing table + 4 shards (corners) + 4 any templates (edges);
  copy = 7 diamonds + crying obsidian + written/blank -> 2; station writes journal-saved designs onto a blank
  (designs saved offhand like dusts, own list); Dust Tuner recipe + gradient palette (pins) in `dust-tuner.md`.
- 2026-11-20 (user): tuner step 2 split 2a/2b; standard looks win over JSON defaults (echoing life 110 / speed 0.75,
  twinkling size halo); pulsing timeline data deferred to step 3. Twinkling sparkle color "shade under it" (texel's own
  shade + lift; patterns use shades 0-2 for ~67% of texels); shade spread skipped; advanced page Reset (v162-v164).

## Done (newest first, keep the last few)
- 2026-11-20 #71 tuner 2a: `ResolvedTrim.params`; `client/render/StyleSettings` = effect -> special preset -> explicit
  params; StyleEffect gained shade/direction/peak/bloom fields; cache keys carry them.
- 2026-11-19 #70 journal designs: offhand written template saves its design (own list, cap 32); JournalData disk
  `{entries, designs}` (old forms load); C2S `journal_design_rename`/`_delete`; station "Journal..." popup loads one.
- 2026-11-19 #69 `trimsgalore:trim_shards` (was trimming_essence, no alias); `copy_template` recipe.
## Next
0. User checks in game: station Journal popup + Write onto blank, journal designs page, recipes (#69/#70).
1. Tuner 2b: port missing features from the workbench (pulsing loop/smooth, twinkling blink/sizes/colors incl. "under"/glow,
   voided star speed/layers/anchor, echoing breathing/idle/triggers/bloom color) + one client GameTest; the 2b PR also
   writes the 2026-11-20 decisions into dust-tuner.md. Then step 3 (block + screen; must sync pigments + tuning to clients, map the bill to items, cap/cache `nearest()` (O(n^3)), lenient param names).
   Journal gaps: tuner loading, tuned-palette dust preview, nothing writes mortar parts yet. Advancements last.
2. User to see Slime, rainbow Pulsing, Twinkling, Magmatic in game. Station polish (mocked v106): no swatch digits,
   "Shades" preview, < > arrows; then step 4 (3D viewer). Drafts: `trim-removal.md`, `dust-separator.md`.
3. Textures: user draws in workbench Paint (db `sprites`, pulled to repo). Workbench (v164; Paint: stylish_gem, trim shards may be redrawn): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, test notes); keep it at 80 lines or fewer.
- Client GameTest screenshots live in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
