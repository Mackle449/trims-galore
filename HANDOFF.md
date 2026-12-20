# Handoff
_Updated: 2026-12-19 - at most 45 lines; update in place, don't append._

## Goal right now
v0.1.0 released on GitHub (2026-12-17); CurseForge and Modrinth pages both awaiting moderation. Friends' playtest continues alongside.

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
## Done (newest first)
- 2026-12-19 Modrinth page (modrinth.com/mod/trims-galore) complete, submitted for review; AI code+text and photosensitivity disclosed.
- 2026-12-19 #174 station auto shading relit + tidied per connected shape (user votes); old designs change look, pins don't.
- 2026-12-18 CurseForge page (project 1885468, user + Claude in Chrome): complete; 0.1.0 auto-publishes once approved.
## Next
R. v0.1.0 RELEASED 2026-12-17 (tag at fd1bccd; GitHub release has trimsgalore-0.1.0.jar + trailer/release-notes-0.1.0.md).
   Next: check Modrinth review (aims for a week; replies in its Moderation tab). Saved listing text:
   https://claude.ai/artifact/RnUCwvmMhqzPkDZ5VcraJ8 (db listing/main); values in workflow.md "Release".
   Check CurseForge approval; on 0.1.1 check default relations prefill. Then push local branch Mackle449/potion-reactive-plan.
   v0.1.1 tidy: fabric.mod.json homepage/issues, Windows paths out of workflow.md, cap RainbowPulse.rampCache and
   StyleParams string.
0. In-game-only UI awaiting the later "workbench re-update pass": #154, #156, #157.
1. Shorts (2026-12-19): one per module, user's own voice, no host, menus hover over blocks; user makes the long showcase.
   Mortar rough cut: trailer/shorts/mortar-storyboard/ (git-excluded; assets.py, cloud.py, run.py full 1080 3 "fps=30", mix.py).
   Cut 4 (28 s) script locked, awaiting the user's voice. Glowing Dust rough cut 6 (30 s, loops; new set trimmed next to the old one, never over it: dust is its own material): trailer/shorts/glow-storyboard/, approved 2026-12-19, awaiting the voice. Third: Animated styles rough cut 3 (43 s, loops; no stylish gems: easter egg, user) in trailer/shorts/styles-storyboard/, approved 2026-12-19, awaiting the voice. Fourth: Trimming Station rough cut 5 (36 s, loops; new auto shading; hand-drawn strokes in hand.py) in trailer/shorts/station-storyboard/, approved 2026-12-19, awaiting the voice (designs.js, stna_build.py, runst.py, tmix.py; creeper, heart, bolt, then a stand flicking small patterns like slow TV static; user: mirrored, never off the armor's solid pixels, NO pinned shades (auto shading + shape), built like vanilla trims: thin strokes, bare metal). Fifth: Dust Tuner rough cut 2 (51.6 s, loops; mortar + barrier gag, group shot on steps, fast short-band ooze) in trailer/shorts/tuner-storyboard/, approved 2026-12-19, awaiting the voice (times.py, scene.js, tuner_build.py, runu.py, umix.py). Sixth: Echoing rough cut 2 (35.2 s, loops; Fable naturalness pass, vanilla animations; cut 1 sources = *1.py, scene1.js; Steve in an ancient city, no stands: bell, arrow in the back, zombie, shrieker, warden catches him) in trailer/shorts/echo-storyboard/, approved 2026-12-19, awaiting the voice (times.py = story clock + the mod's real bloom rules, scene.js, build.py, run.py full 1080 4 "ss=1.5", chk.py, mix.py). SERIES REVIEW (2026-12-19, Fable, review only): ranked changes for all six go to trailer/shorts/SERIES-REVIEW.md; user picks, then new cuts. FIRST FOUR: armor stands are wrong, fix in the finals (user) by reusing the correct `figure()` in tuner_build.py. Only in-game particles; then retime to the voice. Auto-shading trainer (https://claude.ai/artifact/AZkRFTxhsoPFukfLcDDjSU, rule evolution dropped, now a model learned from vanilla trims + trained against flat groups and harsh steps; "Station, cleaned" won 13 of 14; voted recipe is final (page/final.js, plain rules, no network: user); in the game since #174 (DesignRelight), not yet seen in game; workbench station matches (stRelight): trailer/shading-trainer/README.md). Trailer done: trailer/claude-cut/"Trims Galore - Official Trailer.mp4" + "Trims Galore - Thumbnail.png" (trailer/ is
   git-excluded; make_trailer.py / make_thumbnail.py re-render). On YouTube: https://youtu.be/9mgMZwd-sbE. Once pages are live, drop its "Coming Soon" line.
2. Grindstone: lone trim template -> shards, plan awaiting user comments (~/.claude/plans/fdff850f-0f06-4ed7-88f4-63de0614c7c6-drafts/plan-for-review.md), no code. Potion-reactive trims plan: local branch Mackle449/potion-reactive-plan (see R). Lunar crash solved (user, 2026-12-16).
3. #145 compat plan. Unseen under packs: Voided day/Nether/End, scale/speed/anchor. Museum tg_checklist. JEI later.
   Workbench v224: https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx
4. Voided star blend (workbench v228, awaiting OK); VoidedClientGameTest rerun; dust-icon sparkles (#133). Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- New server GameTest classes must be listed in src/gametest/resources/fabric.mod.json or they silently don't run. Sodium breaks waitForChunksRender.
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
