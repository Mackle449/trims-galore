# Handoff
_Updated: 2026-11-22 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): merged through pricing scheme C (#76). Next: steps 3-4.

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit).
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only shards source (1 + style + glow + design); journal holds at most 32 saved dusts.
- 2026-11-19 (user): essence -> trim shards; station = smithing table + 4 shards (corners) + 4 any templates (edges);
  copy = 7 diamonds + crying obsidian + written/blank -> 2; station writes journal-saved designs onto a blank
  (designs saved offhand like dusts, own list); Dust Tuner recipe + gradient palette (pins) in `dust-tuner.md`.
- 2026-11-20 (user): journal = Apotheosis-style categories -> entries, plain guide voice + one in-world line per
  category; sprite = user's own art (workbench db `sprites/journal`, 2026-11-22); screen = vanilla page mirrored to a spread (v185).
- 2026-11-22 (user, v190 mocked, awaiting OK): custom design pixels clip to the WORN armor's own texture alpha (per
  material; chainmail holes clip too); editor dims cells the previewed armor lacks, blocks cells no armor covers;
  station armor cycle adds chainmail (+ turtle on helmet). Echoing heard blooms start on the face toward the sound
  (`hitPoint`), heard steps strength max(0.5, 1-0.75d/8) without x0.6. Voided special preset too bright (brightness 2).
## Done (newest first, keep the last few)
- 2026-11-22 #84 station swatches: colors only, no shade digits.
- 2026-11-22 #83 mortar restyle of special dust costs a stylish gem (`special_item`/`special_count`), colored dust a shard.
- 2026-11-22 #81 Voided `star_scale` (0.25-4) + `layer_min`/`layer_max` (replace `layers`; old param ignored); strip 35 texels
  (33 = speed lo, min-1, 15-max; 34 = scale x8192); defaults encode as before. Workbench v188 matches.
- 2026-11-22 #80 journal item icon = user's own art (pulled from workbench db `sprites/journal`).

## Next
0. User checks in game: station Journal popup + Write onto blank, journal designs, recipes (#69/#70), tuner 2a.
0b. In game: Voided star scale + layer range (#81; armor anchor needs a scale), Iris path (anchor ignored), echoing blooms, twinkling sizes.
0c. Museum test world: real checkout `run/saves/Trims Galore Museum` (`/function museum:build` rebuilds).
1. PR #82 (Step 3 Dust Tuner, worker `tuner-step3`): reviewed + fixed; pending one client GameTest (Advanced + Tune
   shots, Voided armor-anchor dust icon), then merge. Then: v190 game port (design clipping + echoing heard blooms),
   Voided special brightness (`SpecialPresets.VOIDED_BRIGHTNESS`). Journal gaps: workbench mock (v187) lacks runs + Extras (user wants it updated), tuner loading, tuned dust preview, mortar parts, Dust Tuner icon/recipe once the block exists. Advancements last.
2. Station polish (mocked v106): "Shades" preview, < > arrows; step 4 (3D viewer); drafts in docs/plans.
3. Textures: user draws in workbench Paint (db `sprites`, pulled to repo). Workbench (v190; Paint: stylish_gem, trim shards may be redrawn): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
