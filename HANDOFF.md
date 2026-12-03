# Handoff
_Updated: 2026-12-02 - at most 45 lines; update in place, don't append._

## Goal right now
Friends' playtest: CurseForge profile with a creative workshop world + survival world (user, 2026-11-25).

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying obsidian + written/blank -> 2;
  designs offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114).
  Advancements (2026-11-23): per special style, wear a full 4-piece set; hidden capstone for all seven.
- 2026-11-24 (user): tuner free in creative (#105); tuner/station remember work per session (#106); tuner Load =
  material icons (v220), bill slots (v221), default style None (v222). Styled dust blends only with same style.
## Done (newest first, keep the last few)
- 2026-12-02 #155 mortar grace: an ingredient click within 10 ticks of that player's last grind grinds instead of
  inserting (server-only). #153 mortar glow = N dusts + M sacs -> min(N,M) glowing, mixed like styling.
- 2026-12-02 #149 LambDynamicLights glow light (optional, -Pldl). #150-#152 station 3D panel, shader lab. User: shaders OK.
## Next
0. Open, stacked: #154 shared 3D viewer (PreviewViewer/ViewerLayout/ArmorSets; 3D toggle top-right 80x12 on every
   screen; panel 156 wide, gap 2, shrinks to 112 then overlays with Close) -> #156 preview pickers (IconPicker;
   station tabs Materials/Inventory/Journal/Styles; 18 px corner buttons bottom of the 3D well: armor left,
   pattern/material right, hidden with 3D off; tuner GUI 314 wide). Client launched on #156 for the user's look; merge
   #154 then #156. In-game-only UI (skip workbench until the later "workbench re-update pass"): #154, #156.
1. Trailer v4 (docs/plans/trailer-script.md, uncommitted in coordinator): 64 s, no new
   beats, user makes 8-12 montage outfits, shaders on for all. Film: `runClient -Pshaders -Pldl` + Flashback 0.50.0
   in gitignored run/mods. Next: pick track / bar-by-bar shot details. Kit: https://claude.ai/artifact/VbZj8Rhg3Y3KykwfPaC2xy
2. Lunar crash (Twinkling stand + helmet; 'Jurassic splash potion'): need crash logs. Potion-reactive trims plan:
   docs/plans/potion-reactive-trims.md (uncommitted). Tell playtesters to add LambDynamicLights.
3. #145 compat plan. Unseen under packs: Voided day/Nether/End, scale/speed/anchor. Museum tg_checklist. JEI later.
   Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
4. Voided star blend (workbench v228, awaiting OK); VoidedClientGameTest rerun; dust-icon sparkles (#133).
   Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
