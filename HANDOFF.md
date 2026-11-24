# Handoff
_Updated: 2026-11-23 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): balance pass + journal port (workers), then advancements.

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
- 2026-11-22 (user, v190 mocked, awaiting OK): design pixels clip to the worn armor's texture alpha; editor dims
  cells the armor lacks; station armor cycle + chainmail/turtle; echoing blooms toward the sound (`hitPoint`) (#85).
## Done (newest first, keep the last few)
- 2026-11-23 #95 balance merged: gates as below, shard copy 2 shards, special 0; tuner advanced unlocks with the
  tuner (user: not separate). Knowledge comes only from templates, never trimmed loot (user).
- 2026-11-23 #93 mortar block merged (Oozing 6, glow 4, refusal cooldown). #92, #91 (Tune armor removed) merged.
  Hours report: https://claude.ai/artifact/4BGYz9RjZRoyLFjpZsnbHc. User decisions from it: gates lowered (pulsing/
  twinkling/magmatic 8, station + its recipes 9, tuner 10, echoing 11, gateway 12, voided 13); shard copy costs 2;
  stylish gem/special at 0. Journal flow (workbench v197) OK'd.
## Next
1. Worker `journal-port` (continuous book, old TOC + chapter contents,
   content batch, shards/gems natural loot). Coordinator's unshipped work (mouse fix, tuner textures, journal
   recolor + showcase, lang, docs) moved into the journal-port PR via scratchpad `coordinator-local.patch`.
2. PR #94 (black-frame guard, suite wrapper) waits on the user's client test after a reboot (clients render black
   since ~18:16 on 11-23). Then in game: tuner, station, Voided, Iris, twinkling. Test pack: Museum
   `datapacks/tg_checklist` (`/function tg:checklist`, `tg:sets`).
3. Open: challenge titles (Goo All Out ... Haute Couture) await user review; advancements after the journal port;
   v190 port (design clipping, echoing blooms) awaits user OK; mortar art in workbench Paint; JEI later (`compat.md`).
   Pre-existing GameTest failure (logged, not fixed): `trimmed_loot_game_tests_modified_chest_tables_gain_the_
   trimmed_pool`: pillager_outpost gives 0 trimmed pieces in 600 rolls; `./gradlew build` fails on it.
   Workbench (v197): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
