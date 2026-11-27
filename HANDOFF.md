# Handoff
_Updated: 2026-11-27 - at most 45 lines; update in place, don't append._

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
- 2026-11-24 (user): tuner free for infinite-materials players (#105). Tuner/station remember work per player,
  client session only (#106). Tuner Load = compact popup of material icons only (no ramp/flat/reverse/rainbow;
  v220). Tuner bill = one ingredient slot per bill row, no chests; items return to inventory on close; craft takes
  only the bill (v221); default style None (v222). Approved. Mortar: styled dust blends only with same-style dust
  (glow not a style); no dust salvage (2026-11-23).
## Done (newest first, keep the last few)
- 2026-11-25 #122-#129 tuner bill slots, creative knowledge, enchanted-armor grind, shard copy, journal pass.
- 2026-11-26 #130 journal items >16 px via ScaledGuiItems. #131 Magmatic/Gateway/Voided share one 'shade range'
  picker (0..7, either order). #132 Voided star_scale max 8; recolors no end-portal hue (black shade = black, param
  background sky|end_sky; special = preset + end_sky, no special-only paths). #133 special Twinkling = preset color random. #134 plans:
  stretch-dyeables, fashion-show (+trailer research), trailer-script (beat-synced shot order, no words).
- 2026-11-27 (playtest reports) #135 mortar: N dusts + M same-style additives -> min(N,M), colored dusts blend first,
  leftovers pop out, mixed additives refused; special = 1 gem per dust. #136 station Load popup: saved designs + all
  trim patterns (exact pinned copy), per-piece tick boxes. #137 Twinkling repaints one texture in place, release deferred to tick end.
## Next
1. Lunar crash (Twinkling stand + helmet; also a 'Jurassic splash potion'): need crash logs. Profile jar predates
   #130: rebuild, swap into `curseforge/.../Trims Galore Playtest/` mods/, re-export. Perf review done: other animated
   styles still build a texture per step (perf pass next). Worker: designs match vanilla (no clip, darker palette).
2. In-game checks of unseen work (Museum tg_checklist). JEI later. Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
3. Voided star blend (lighten/darken/mix + strength) + palette-shade backgrounds: workbench v228, awaiting user OK.
   Client rerun of VoidedClientGameTest due; in-game check dust-icon sparkles (special/random/under, #133).
4. Trailer kit: https://claude.ai/artifact/VbZj8Rhg3Y3KykwfPaC2xy (user shortlists tracks -> fit bars). Stretch (unscheduled): trim looks on banners/wool/beds/sheep (`stretch-dyeables.md`); Gateway alignment (`dust-tuner.md`).
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
