# Handoff
_Updated: 2026-12-16 - at most 45 lines; update in place, don't append._

## Goal right now
First release, v0.1.0 (user, 2026-12-16); nothing published yet. Friends' playtest continues alongside.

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
- 2026-12-12 #162 mortar (user): raw materials count as colored dust for style/glow (min(N,M) pairing); style + glow
  in one grind (styled glow first); G special additives + G gems = G special dusts (colored parts come back). Refusal
  table in MortarRules Javadoc; new strings unseen in game. #163: tuned dust keeps exact tuner colors (user
  2026-12-12, bill unchanged; supersedes "approximate craft"); workbench still approximates: update it.
- 2026-12-13 #164 Easier Recipes (user): per-world game rule trimsgalore:easier_recipes (default off): 1 of each
  material + additive per tuner craft; 1 additive/gem per mortar bowl of 8 (gem + additive = 8 special). Synced on
  PricingDataPayload. In-game check dropped (user, 2026-12-16).
- 2026-12-16 #166 README, mod icon (user: written template, transparent), journal Knowledge text fixed (unseen in game). #167 public prep: no committed Claude settings (workers may now prompt: set the mode per machine), gradlew executable, Loom 1.19.7. #165 Voided icon stars keyed to icon origin (seen in game, user); release settings in workflow.md.
## Next
R. First release v0.1.0 (nothing published yet): checklist in workflow.md "Release". Passes rerun after #167 (2026-12-16); read them,
   user makes the repo public (user, 2026-12-16; history scanned: no secrets, no vanilla textures), `ship release`.
   Mod page text = README + trailer link (needs the user's URL) + player-facing changelog (not drafted).
0. In-game-only UI awaiting the later "workbench re-update pass": #154, #156, #157.
1. Trailer done: trailer/claude-cut/"Trims Galore - Official Trailer.mp4" + "Trims Galore - Thumbnail.png" (trailer/ is
   git-excluded; make_trailer.py / make_thumbnail.py re-render). User uploads. docs/plans/trailer-script.md superseded.
2. Potion-reactive trims plan: docs/plans/potion-reactive-trims.md (uncommitted). Lunar crash solved (user, 2026-12-16).
3. #145 compat plan. Unseen under packs: Voided day/Nether/End, scale/speed/anchor. Museum tg_checklist. JEI later.
   Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
4. Voided star blend (workbench v228, awaiting OK); VoidedClientGameTest rerun; dust-icon sparkles (#133).
   Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
