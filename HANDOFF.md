# Handoff
_Updated: 2026-11-28 - at most 45 lines; update in place, don't append._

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
- 2026-11-24 (user): tuner free in creative (#105); tuner/station remember work per session (#106); tuner Load =
  material icons (v220), bill slots (v221), default style None (v222). Styled dust blends only with same style.
## Done (newest first, keep the last few)
- 2026-11-27 (playtest reports) #135 mortar: N dusts + M same-style additives -> min(N,M), colored dusts blend first,
  leftovers pop out, mixed additives refused; special = 1 gem per dust. #136 station Load popup: saved designs + all
  trim patterns (exact pinned copy), per-piece tick boxes. #137 Twinkling repaints one texture in place, release deferred to tick end.
  #138 designs unclipped + darker palette on same material (like vanilla), editor draws any cell (workbench v229).
  #139 station rewrites written templates; saved designs show the written icon. #140 perf pass (one repainted
  texture per animation stream, memos; 9940 frames identical by JUnit). Playtest jar + zip rebuilt (20:02).
- 2026-11-28 (user, hours report v2 https://claude.ai/artifact/5MumQvR5jmP5ZTjZkMMYhE) #142 recipes never knowledge-
  gated; station use 9, tuner use 10, styles 6, glow 4 stay; `requireKnowledge` config (false = no gates; recipe
  pages stay hidden until chapters unlock). #143 tuner Advanced with style None = 3D viewer only. #144 glow blooms under Iris packs (additive
  emissive pass, ShaderGlow.STRENGTH 0.7; dev `-Pshaders` = Sodium+Iris+Complementary). #146 Voided under packs:
  CPU-projected flat void (3 opaque passes, VoidedPackColor calibrated to Complementary night); GUI = real shader. #147 Twinkling sparkles, Gateway, Echoing blooms, Magmatic hot spots bloom under packs.
  Zip predates #141.
## Next
1. Lunar crash (Twinkling stand + helmet; 'Jurassic splash potion'): need crash logs. Zip: `.../Playtest.zip`.
2. #145 compat plan + trailer look. Unseen under packs: Voided day/Nether/End, scale/speed/anchor, tuner
   3D preview. In-game checks of unseen work (Museum tg_checklist). JEI later. Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
3. Voided star blend (lighten/darken/mix + strength) + palette-shade backgrounds: workbench v228, awaiting user OK.
   Client rerun of VoidedClientGameTest due; in-game check dust-icon sparkles (special/random/under, #133).
4. Trailer kit: https://claude.ai/artifact/VbZj8Rhg3Y3KykwfPaC2xy. Stretch: dyeables, drawn template icon, Gateway align.
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
