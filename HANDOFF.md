# Handoff
_Updated: 2026-11-23 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): Dust Tuner step 3 merged (#82). Next: v190 port, step 4.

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
  (`hitPoint`), heard steps strength max(0.5, 1-0.75d/8) without x0.6. Voided special preset brightness 1 (#85).
- 2026-11-22 (user): shards pay for making trim things (gems, templates, station), not decorating: mortar styling
  drops the shard; every dust crafting recipe needs the mortar (#88). Gem = 2 diamonds + 2 shards, diamond shape (#89).
## Done (newest first, keep the last few)
- 2026-11-23 #90 stylish gem texture: 10-color gradient (user's Paint edit; a db `sprites` save overrides the
  workbench's built-in icon, so update the db doc too when swapping a sprite). #88 mortar styling costs no shard; glow + special need the mortar. #87 trimmed loot: 20% one
  leather/chain/copper/gold/iron piece in common chests (`loot/`, `trimsgalore:random_trim`, built-in tables only).
- 2026-11-22 #82 Dust Tuner block+screen (`tuner/`, `client/tuner/`): server re-prices, pays from adjacent openable
  `#trimsgalore:tuner_storage`; tuned dust `trimsgalore:tuned {palette, params}`; Modify (special stays special);
  Tune armor + copy-from; Pulsing color-stop timeline (`stops`/`curve`/`color_fade`); `PricingDataPayload`; dust
  icons honor tuned params; plain dust grayscale (trim_base ramp).
## Next
0. In game: Dust Tuner (#82), station Journal popup + Write, Voided scale/layers (#81), Iris path, twinkling sizes.
1. PR #89 (gem recipe) awaits merge. Museum world: real checkout run/saves. After user OKs v190: port design clipping + echoing heard blooms (+ station armor cycle, workbench Voided special 1).
   Journal gaps: mock (v187) lacks runs + Extras; tuner loading, tuned dust preview, mortar parts, tuner. Advancements last.
2. Station polish (mocked v106): "Shades" preview, < > arrows; step 4 (3D viewer); drafts in docs/plans.
3. Textures: user draws in workbench Paint (db `sprites`, pulled to repo). Workbench (v192): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
