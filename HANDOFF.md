# Handoff
_Updated: 2026-12-06 - at most 45 lines; update in place, don't append._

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
- 2026-12-06 #159 tuner Load (Materials + Journal) replaces only unpinned shades, one undo, no auto-Blend; dust slot
  still full-replaces. Workbench tuLoad still clears pins (re-update pass).
- 2026-12-03 #157 pickers = IconPicker tabs Materials + Journal (station preview + tuner Load; DustLoadPlan: colored/
  tuned -> palette+style+glow(+params), special -> style+glow); JournalEntry.params optional (disk+wire, in sameLook).
  Design lists (station Load, tuner pattern) = DesignPage: vanilla page + "Journal designs" switch; icon left of button.
  Popups place by PopupPlacement (adjacent to their button, keep clear of tuner previews) except station Load (fixed).
- 2026-12-02 #154 one 3D viewer (PreviewViewer/ViewerLayout/ArmorSets): toggle top-right 80x12 on every screen; panel
  156 wide, gap 2, shrinks to 112 then overlays with Close. #156 IconPicker: station tabs Materials/Inventory/Journal/
  Styles; 18 px corner buttons in the 3D well (armor left, pattern/material right; hidden with 3D off); tuner 314 wide.
## Next
0. In-game-only UI awaiting the later "workbench re-update pass": #154, #156, #157, #159.
1. Trailer v5 (docs/plans/trailer-script.md; v5 uncommitted on branch trailer-script-v4, PR #158 = v4): Blippy
   Trance (MacLeod, CC BY 4.0), full song 48 bars @100 BPM, ~1:55 + logo; user makes 8-12 outfits; shaders on.
   Film via desktop shortcut "Trims Galore Trailer" -> real checkout run/Launch Trailer.bat (shaders+LDL+Flashback,
   world "Trims Galore Trailer"); don't film during a merge (after-merge build uses that checkout).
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
