# Handoff
_Updated: 2026-12-12 - at most 45 lines; update in place, don't append._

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
- 2026-12-12 #160 UI sounds (user): custom clickables call client/UiSounds.click() (vanilla click; drags click once
  on release; slots/painting/text silent); tuner Craft/Modify = loom + amethyst chime, station Write = map scribble
  (sounds.json events in TrimsGaloreSounds, vanilla files, at the block, success only). In-game listen pending.
- 2026-12-03 #157 pickers = IconPicker tabs Materials + Journal (station preview + tuner Load; DustLoadPlan: colored/
  tuned -> palette+style+glow(+params), special -> style+glow); JournalEntry.params optional (disk+wire, in sameLook).
  Design lists (station Load, tuner pattern) = DesignPage: vanilla page + "Journal designs" switch; icon left of button.
  Popups place by PopupPlacement (adjacent to their button, keep clear of tuner previews) except station Load (fixed).
## Next
00. Color picker drag ticks (user liked them in the workbench): SV/hue drags tick (note_block.hat, quiet, pitch
   follows value, max 1 per 2 ticks) instead of one click on release. Workbench sfx.js to update, then worker.
0. In-game-only UI awaiting the later "workbench re-update pass": #154, #156, #157.
1. Trailer v4 (docs/plans/trailer-script.md, uncommitted in coordinator): 64 s, no new
   beats, user makes 8-12 montage outfits, shaders on for all. Film: `runClient -Pshaders -Pldl` + Flashback 0.50.0 + DevAuth (real skin)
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
