# Handoff
_Updated: 2026-11-22 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): merged through pricing scheme C (#76). Next: steps 3-4.

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Portal styles (user, 2026-11-10): Gateway = grayscale portal anim recolored (light 11); Voided = patched end shader.
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit).
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only shards source (1 + style + glow + design); journal holds at most 32 saved dusts.
- 2026-11-19 (user): essence -> trim shards; station = smithing table + 4 shards (corners) + 4 any templates (edges);
  copy = 7 diamonds + crying obsidian + written/blank -> 2; station writes journal-saved designs onto a blank
  (designs saved offhand like dusts, own list); Dust Tuner recipe + gradient palette (pins) in `dust-tuner.md`.
- 2026-11-20 (user): tuner step 2 split 2a/2b; standard looks win over JSON defaults (echoing life 110 / speed 0.75,
  twinkling size halo); pulsing timeline data deferred to step 3. Twinkling sparkle color "shade under it" + pure white (texel's own
  shade + lift; patterns use shades 0-2 for ~67% of texels); shade spread skipped; advanced page Reset (v162-v164).
  Tuner mockup v165-v179 (pins/Blend, Tune armor page, OKLab nudges, game-like render; pricing = step 2c).
- 2026-11-20 (user): journal = Apotheosis-style categories -> entries, plain guide voice + one in-world line per
  category; sprite = user's own art (workbench db `sprites/journal`, 2026-11-22); screen = vanilla page mirrored to a spread (v185).
## Done (newest first, keep the last few)
- 2026-11-22 #81 Voided `star_scale` (0.25-4) + `layer_min`/`layer_max` (replace `layers`; old param ignored); strip 35 texels
  (33 = speed lo, min-1, 15-max; 34 = scale x8192); defaults encode as before. Workbench v188 matches.
- 2026-11-22 #80 journal item icon = user's own art (pulled from workbench db `sprites/journal`).
- 2026-11-20 #79 journal runs: entry `"continues": true` chains it to the previous (new page + title, paging/counter
  span the run, locked entries skipped; `Category.run`, `JournalLayout.layoutRun`); The Journal = one run; new `extras` category (coal).

## Next
0. User checks in game: station Journal popup + Write onto blank, journal designs, recipes (#69/#70), tuner 2a.
0b. In game: Voided star scale + layer range (#81; armor anchor needs a scale), Iris path (anchor ignored), echoing blooms, twinkling sizes.
0c. Step 3 adds (`dust-tuner.md` "Tuner additions", mock v189): load a
   dust (modify free but new materials, or craft new; specials too), Tune page "copy from" slot, Pulsing fade stops.
1. Step 3 (block + screen; sync pigments + tuning incl. `mix_lightness` to clients, map the bill to items, lenient param names).
   Step 3 screen must match the v178 + v189 mockups. Journal gaps: workbench mock (v187) lacks runs + Extras (user wants it updated), tuner loading, tuned dust preview, mortar parts, Dust Tuner icon/recipe once the block exists. Advancements last.
2. Station polish (mocked v106): no swatch digits, "Shades" preview, < > arrows; step 4 (3D viewer); drafts in docs/plans.
3. Textures: user draws in workbench Paint (db `sprites`, pulled to repo). Workbench (v189; Paint: stylish_gem, trim shards may be redrawn): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
