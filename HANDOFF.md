# Handoff
_Updated: 2026-11-24 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): in-game checks once clients render (journal, mortar, advancements all unseen in game).

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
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
- 2026-11-24 (user): tuner free for infinite-materials players (#105). Tuner/station remember work per player,
  client session only (#106). Tuner Load = compact popup of material icons only (no ramp/flat/reverse/rainbow;
  workbench v220). Tuner bill = one ingredient slot per bill row, no chests; items return to inventory on close;
  craft takes only the bill (workbench v221). Both await the user's look review, then a worker spec.
## Done (newest first, keep the last few)
- 2026-11-24 #106 GuiMemory (static, cleared on DISCONNECT and JOIN) restores tuner palette+history, style, glow,
  advanced, count and station drawing+history, name; dust in slot / template in input still win. #105 creative
  tuner: no chest, no consume, "Creative: free". Both unseen in game.
- 2026-11-24 #104 tuner batch v212-v218 (snap, fade layout, 3D armor cycle, no-lapis ramps, user special Pulsing,
  RAINBOW8 k/8, gateway 1..6); #103 v190 port (ArmorCoverage reads/downsamples armor alpha, never blocks on a read
  failure; station armor cycle; Echoing hitPoint; heard steps keep x0.6). All unseen in game.
- 2026-11-24 #102 advancement icons = styled dust; #101 color stops [u, shade, con, bri]; #97-#100. Unseen in game.
## Next
1. User reviews workbench v220 (Load popup) + v221 (bill slots), then spec the port (replaces #105's chest skip;
   creative stays free). Worker voided-preview (Opus) fixing Voided starfield + z-fighting in the tuner preview.
2. Nit: k18 counts any patterns. Snap radius: game strict < radius (workbench < radius+1, harmless).
3. PR #94 waits on the user's client test (clients black since 11-23), then in-game checks (Museum tg_checklist).
4. JEI later. Workbench v221: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
