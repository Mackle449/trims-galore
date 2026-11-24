# Handoff
_Updated: 2026-11-24 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): in-game checks once clients render (journal, mortar, advancements all unseen in game).

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). 2026-11-23: Tune armor DROPPED
  (tuner = dust only; restyle = new dust + re-trim; no dust salvage; #91). Mortar = physical block, no GUI: up to
  8 items, empty-hand right-clicks grind (~2/item), chat error if invalid; replaces ALL grid mortar recipes
  (#93, placeholder art).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source (1 + style +
  glow + design); journal max 32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying
  obsidian + written/blank -> 2; designs saved offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-23 (user): journal = ONE continuous book (next/prev always; locked entries skipped; saved dusts/designs
  last); old TOC + per-chapter contents pages. Home chestplate cycles known styles. Shards pay for making trim things,
  not decorating (#88); gem = 2 diamonds + 2 shards (#89).
  Advancements (user, 2026-11-23): one challenge per special style = wear a full 4-piece special set, child of
  that style's advancement; hidden capstone for all seven.
- Mortar look (user, 2026-11-23, workbench v205): deepslate-tiles bowl (runtime vanilla texture), flint pestle 2x8x2
  with hand-placed face uvs, items upright quarter-scale spokes sinking per grind, pestle+items spin 1 turn+137.5deg.
- 2026-11-22 (user, v190 mocked, awaiting OK): design pixels clip to the worn armor's texture alpha; editor dims
  cells the armor lacks; station armor cycle + chainmail/turtle; echoing blooms toward the sound (`hitPoint`) (#85).
## Done (newest first, keep the last few)
- 2026-11-24 #101 color stops = [u, shade, con, bri] (ints +-20, omitted when 0; wire 4 doubles/pair); tuner
  Advanced Contrast/Brightness rows + adjusted-ramp preview; rainbow preset unadjusted. #100 Keepsake/Archives.
- 2026-11-24 #98 advancements: 30 JSONs, triggers grind_dust/journal_save/write_design/grind_trim/tune_dust/
  knowledge_count/special_set; full-set check every 10 ticks. #99 mortar nits.
- 2026-11-24 #97 mortar look (spring-spun pestle extra model, items cropped at the floor via FloorCrop).
- 2026-11-24 #96 journal port: one continuous book (home -> chapter contents + entries -> saved dusts/designs),
  shard 15% / gem 3% chest loot, trimmed_loot GameTest fixed (skip only REPLACED tables). Not yet seen in game.
## Next
1. v190 port (see Decisions) shown again 11-24, awaiting user OK. Nit: k18 counts any patterns.
2. PR #94 (black-frame guard) waits on the user's client test after a reboot (clients render black since 11-23). Then in game: journal flow, tuner, station, Voided, Iris, twinkling. Test pack: Museum
   `datapacks/tg_checklist` (`/function tg:checklist`, `tg:sets`).
3. JEI later. Workbench v210: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
