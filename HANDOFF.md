# Handoff
_Updated: 2026-11-25 - at most 45 lines; update in place, don't append._

## Goal right now
Friends' playtest: CurseForge profile with a creative workshop world + survival world (user, 2026-11-25).

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying
  obsidian + written/blank -> 2; designs saved offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114).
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
- 2026-11-24 #114 styles one group at 6 ("styles": 6 int); #116 tuner/station QoL (tooltips, locked styles/glow,
  load keeps undo, Ctrl+Z/Y, Design N, Pieces tooltip); #117 /trimsgalore_client effects on|off (reduce effects),
  pause screens keep trim animation, Voided/Echoing allocations cut; #115 tab icon = written template, Runway Ready
  = netherite chestplate special Pulsing; #118/#119 root advancement = pick up a template. #121 Voided GUI icons
  animate on pause screens (strip time texel) and use slot grain at any atlas size.
- 2026-11-25 #122 tuner bill slots accepted nothing (lastLayoutTick overflow); fixed + server GameTest. #94 client
  GameTests keep running and flag blank screenshots. #123 creative = full knowledge (Knowledge.effectiveLevel).
  #124 journal knowledge squares = min(pattern count, 27) (creative showed 27). #125 shorter Trim Shards chapter
  intro (ran off page; Styled Dust intro may too) + workshop clears from ~ (no trench).
## Next
1. Playtest packs (#120: playtest/datapacks, ./gradlew playtestPacks; /function playtest:workshop|unlock).
   Plan (user, 11-25): ship a premade creative world (saves/) in the profile export; release jar + clean import.
   Release jar built at #125 (build/libs/trimsgalore-0.1.0.jar, tests pass). Draft world run/saves/Trims Galore
   Workshop (workshop at 0,-60,0) has the fixed pack zip; user still to check it in game (old trench?). Then the
   user exports the CurseForge profile and test-imports it on a clean install.
2. In-game checks of unseen work (Museum tg_checklist). JEI later. Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
