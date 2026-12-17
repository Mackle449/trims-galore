# Handoff
_Updated: 2026-12-17 - at most 45 lines; update in place, don't append._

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
- 2026-12-17 #168 (user): journal mortar recipes (dust, glow, 7 styles) drawn as crafting trees (shared with entry
  pages); dust example = diamond + 2 amethyst -> 3; mortar recipe shows deepslate only (tag unchanged). Gallery
  crops redone; mod page (db listing/main): special colors only hinted ("grind a gem with a style's ingredient").
- 2026-12-12 #162 mortar: raw materials count as colored dust; style + glow in one grind; gems + special additives =
  special dusts. Refusal table in MortarRules Javadoc. #163 tuned dust keeps exact tuner colors; workbench approximates.
- 2026-12-16 #166 README, mod icon (user: written template, transparent), journal Knowledge text fixed (unseen in game). #167 public prep: no committed Claude settings (workers may now prompt: set the mode per machine), gradlew executable, Loom 1.19.7. #165 Voided icon stars keyed to icon origin (seen in game, user); release settings in workflow.md.
## Next
R. First release v0.1.0: passes were clean for b86e2b7; #168 merged since, so rerun them. Repo PUBLIC (2026-12-16).
   Client suite (2026-12-17, #168 worker): Station, VanillaMatch, Perf fail, ReduceEffects flaky; not checked on main.
   Gallery #169 (worker, round 2: real lighting/timing, per-style + tree GIF frames, tuner on Silence): copy frames out, build GIFs (no smoothing, one palette), update artifact.
   Awaiting user yes: tag v0.1.0 + GitHub release (jar + trailer/release-notes-0.1.0.md). Trailer https://youtu.be/9mgMZwd-sbE.
   Mod page: trailer/mod-page.md + trailer/gallery (item by item, journal recipe crops); editor artifact
   https://claude.ai/artifact/RnUCwvmMhqzPkDZ5VcraJ8 (user saves in db listing/main). After release: images to docs/images.
0. In-game-only UI awaiting the later "workbench re-update pass": #154, #156, #157.
1. Trailer done: trailer/claude-cut/"Trims Galore - Official Trailer.mp4" + "Trims Galore - Thumbnail.png" (trailer/ is
   git-excluded; make_trailer.py / make_thumbnail.py re-render). User uploads. docs/plans/trailer-script.md superseded.
2. Potion-reactive trims plan: docs/plans/potion-reactive-trims.md (uncommitted). Lunar crash solved (user, 2026-12-16).
3. #145 compat plan. Unseen under packs: Voided day/Nether/End, scale/speed/anchor. Museum tg_checklist. JEI later.
   Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
4. Voided star blend (workbench v228, awaiting OK); VoidedClientGameTest rerun; dust-icon sparkles (#133). Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
