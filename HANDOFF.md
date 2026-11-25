# Handoff
_Updated: 2026-11-24 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): in-game checks once clients render (journal, mortar, advancements all unseen in game).

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source (1 + style +
  glow + design); journal max 32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying
  obsidian + written/blank -> 2; designs saved offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-23 (user): journal = ONE continuous book (#96). Shards pay for making trim things, not decorating (#88);
  gem = 2 diamonds + 2 shards (#89).
  Advancements (user, 2026-11-23): one challenge per special style = wear a full 4-piece special set, child of
  that style's advancement; hidden capstone for all seven.
- Mortar look (user, 2026-11-23, workbench v205): deepslate-tiles bowl (runtime vanilla texture), flint pestle 2x8x2
  with hand-placed face uvs, items upright quarter-scale spokes sinking per grind, pestle+items spin 1 turn+137.5deg.
- 2026-11-24 (user): tuner free for infinite-materials players (#105). Tuner/station remember work per player,
  client session only (#106). Tuner Load = compact popup of material icons only (no ramp/flat/reverse/rainbow;
  v220). Tuner bill = one ingredient slot per bill row, no chests; items return to inventory on close; craft takes
  only the bill (v221); default style None (v222). Approved. Mortar: styled dust blends only with same-style dust
  (glow not a style); no dust salvage (2026-11-23).
## Done (newest first, keep the last few)
- 2026-11-24 #110 config/trimsgalore.json useObsidianInsteadOfCryingObsidian (restart) swaps the copy recipe, blank
  recipes (trimsgalore:config_flag condition) and journal (ConfigSyncPayload on join). Unseen in game.
- 2026-11-24 #112 journal grinding line notes the styled rule. #109 mortar: styled dust blends only with same-style
  dust (styled_recolor refusal); grind particles colored via MortarParticles (pigment shades / per-style). Unseen.
- 2026-11-24 #108 mortar item = composite of block/mortar_and_pestle + mortar_pestle (old 2D icon removed). #107
  Voided GUI preview = world look (VoidedGuiView: 3-block virtual camera stars + depth lift under ortho); enlarged
  tuner icons via ScaledGuiItems PiP (Journal's scaled icons could use it later). Both unseen in game.
- 2026-11-24 #106 GuiMemory (client, cleared on DISCONNECT+JOIN) restores tuner/station work; #105 creative tuner
  free. Both unseen in game.
## Next
1. PR #111 tuner bill slots (19 slots by client Layout payload; TunerStock removed; icon Load; style None):
   worker merging main to fix conflicts, then merge.
2. Nit: k18 counts any patterns. Snap radius: game strict < radius (workbench < radius+1, harmless).
3. PR #94 waits on the user's client test (clients black since 11-23), then in-game checks (Museum tg_checklist).
4. JEI later. Workbench v222: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
