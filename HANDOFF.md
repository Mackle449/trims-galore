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
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying
  obsidian + written/blank -> 2; designs saved offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114).
  Advancements (user, 2026-11-23): one challenge per special style = wear a full 4-piece special set, child of
  that style's advancement; hidden capstone for all seven.
- 2026-11-24 (user): tuner free in creative (#105); tuner/station remember work per session (#106); tuner Load =
  material icons (v220), bill slots (v221), default style None (v222). Styled dust blends only with same style.
## Done (newest first, keep the last few)
- 2026-11-28 #142-#147: recipes never knowledge-gated + `requireKnowledge` config; glow/Voided/special styles bloom
  under Iris packs (dev `-Pshaders` = Sodium+Iris+Complementary). Hours report: https://claude.ai/artifact/5MumQvR5jmP5ZTjZkMMYhE
- 2026-11-30 #148 Voided under packs: stars drawn every frame by our own shader offscreen at END_EXTRACTION
  (`VoidedStarTargets`, exact vanilla layers, sub-tick time; anchor = 2048 px target; inverse = LUT of VoidedPackColor);
  targets/LUT freed with no pack, STARS compiled lazily. Fixes pixelated + jittery stars (user, runClient -Pshaders).
- 2026-12-02 #149 glow-on trims give block light 7 via optional LambDynamicLights 4.13.0+26.3 (data-only: custom
  `trimsgalore:trim` component predicate + dynamiclights JSON; friends must install LDL; dev -Pldl). White only:
  colored light would need our own screen-space pass (deferred, user OK). Held pieces light too; faint under Complementary.
  #150 station 3D panel (workbench v234 approved): 3D On/Off opens a panel right of the GUI, stand wears only the
  focused piece with the unsaved design, drag yaw/pitch, wheel zoom, Reset, Walk On/Off (WalkCycle); hover texel
  outlined on every face (TexelFaces, JUnit); PreviewStand shared with tuner. Needs in-game look (framing, outline).
## Next
0. Magmatic whole-trim glow under packs (user picked A, 2026-11-29): cold glow 0.4 eased (smoothstep 0.1-0.55) to
   full on hot spots; local WIP commit on `Mackle449/magmatic-whole-glow` (unpushed; JUnit passes). Awaiting user OK of
   defaults via https://claude.ai/artifact/KhrRJYtMDrnmev39Uw1Sgc sliders, then build + ship. Check #148 smoothness in game.
1. Lunar crash (Twinkling stand + helmet; 'Jurassic splash potion'): need crash logs. Zip: `.../Playtest.zip`.
2. #145 compat plan + trailer look. Unseen under packs: Voided day/Nether/End, scale/speed/anchor, tuner
   3D preview. Tell playtesters to add LambDynamicLights. In-game checks of unseen work (Museum tg_checklist). JEI later. Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
3. Voided star blend (lighten/darken/mix + strength) + palette-shade backgrounds: workbench v228, awaiting user OK.
   Client rerun of VoidedClientGameTest due; in-game check dust-icon sparkles (special/random/under, #133).
4. Trailer kit: https://claude.ai/artifact/VbZj8Rhg3Y3KykwfPaC2xy. Stretch: dyeables, drawn template icon, Gateway align.
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
