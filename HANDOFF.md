# Handoff
_Updated: 2026-12-23 - at most 45 lines; update in place, don't append._
## Goal right now
Compat (`docs/plans/compat.md` K1-K9), then 1.21.1 NeoForge + Fabric (`multiloader-backports.md` B), then 26.4, then 1.20.1. User 2026-12-22: work
autonomously; don't ask the user to merge (merging worker PRs is blocked by the permission classifier, so leave PRs
open and stack). Open PRs: #193 K1 dust on any pattern (merge first), #194 K2 modded pigments, #195 K9a `-Pcompat`
run + baseline, #196 K6 config screen (Fabric shot OK; NeoForge shot owed: its runClient hung twice at 'Loaded 1897 advancements', cause unknown, take it when no other client runs), #198 K8 LDL on NeoForge (same data file, `-Pldl` on both loaders), #199 Voided star blend (shots OK by coordinator; user look owed: click/drag on the background row, shader pack), #200 K10 config options (stacked on #196; both shots OK; options 1-2, modded patterns/materials, wait for K1/K2), #197 workers -> claude-sonnet-5-6 (pass `--model
claude-sonnet-5-6` until merged). #201 K7 Jade + WTHIT, #202 K5 JEI (also fixes 2 NeoForge bugs: CopyTemplateRecipe sync disconnect, tables sent too late on join); both reviewed, all shots OK. #203 REI both loaders (stacked on #202; reviewed, shots OK; Fabric info page shot left to K9b; JEI + REI share `client/compat/viewer/ViewerRecipes`). **#204 K9b = all of #193-#196 + #198-#203 combined (reviewed; JUnit 517, GameTests Fabric 188, NeoForge 13; merge it instead of them).** #205 JEI/REI pages rework (stacked on #204; reviewed; user has the shots, OK owed). #206 modded-content options (stacked on #205; reviewed): base new work on `Mackle449/viewer-spoilers`, the tip. COMPAT IS DONE. #207 special dusts hidden from JEI/REI (user: no spoilers), Dust Tuner = text page only (stacked on #206; reviewed; user's live check owed in workspace `viewer-spoilers`, remove it after). #208 B0 audit (`docs/plans/backport-1.21.1.md`, reviewed: no effect dropped; slices B0s, B1a, B1b, B2, B3, B4a, B4b, B5, B6a, B6b, B7, B8; EMI plugin is in, B7). Branch `mc/1.21.1` = tip + audit; port PRs go there. #209 B1a build + shared code (reviewed; JUnit 172 pass, 350 wait for their slice; list in the audit doc). #210 B1b server on both loaders (reviewed; JUnit 174, GameTests Fabric 195, NeoForge 197 from one shared suite in `common/src/gametest`). #211 B2 worn trims in game on both loaders (reviewed; JUnit 370; shots match 26.3 except Twinkling/Echoing/Voided = B5/B6; exclusions now in `gradle/not-ported.gradle`). Port PRs stack; tip `Mackle449/port-b2`. Running workers: port-b4a (tuner + config screens, Sonnet), port-b0s (3 rendering spikes, Opus; waits for RAM: start rule = 8 GB free, at most one other client, wishing-books clients are not ours). Workers may open game windows (user 2026-12-22), one at a time via the lock dir `<git dir>/lean/client.lock` (stale after a crash: rmdir). Finished workers' workspaces are removed once their PR is checked (user 2026-12-22); logs kept in `<git dir>/lean/kept/`. Owed: workspace `port-b1b` is half removed (only `.gradle` cache jars left, locked by a Gradle daemon that is not ours to kill): retry `orca worktree rm --force` later. Dispatch gotcha: state `start_unknown` = brief typed, not sent; fix with `orca terminal send --terminal <t> --enter`.
Viewer rework (#205) (user 2026-12-23: plain JEI-style pages, no custom art: one Mortar tab, Trimming Station + Dust Tuner tabs, alternating random dusts, dusts told apart + example dusts in the viewer lists only, follows easier_recipes; user looks at the shots). Next for 1.21.1: B3 once spike S1 reports, B4b after B4a. `lean.py send` to a waiting worker starts a duplicate: use `orca terminal send --terminal <t> --text ... --enter`. K4 (per-pattern item icons): asked the user (all patterns / modded only / skip; suggested: skip now, all patterns after 1.21.1 with mockups first). K3 (elytra/shield trims, render spike first) moved AFTER 1.21.1 (user 2026-12-22). Max 2 workers.
## Decisions for this phase (and why)
- 2026-12-22 (user): Dust Tuner prices/bills/slots use vanilla materials only (minecraft + trimsgalore:coal,
  `PigmentTable.isPricingMaterial`); modded pigments only color mortar dust. Config options picked (K10): moddedPatternsTakeDust,
  moddedMaterialsInDust, allowGlow, grindstoneStripsTrims, per-effect client toggles, shaderGlowStrength, trimItemIcons.
- Ports (user, 2026-12-21; players asked): template split (no Architectury dependency), FULL parity on every version,
  NeoForge 26.3 -> 1.21.1 (NeoForge+Fabric) -> 1.20.1 (Forge+Fabric) ; 1.21.1 goes BEFORE 26.4 (user 2026-12-22: top player ask). Bedrock: not possible (said publicly).
  Unmatched effect on a version = ship with that effect off, fixed later; knowledge/journal carry over between loaders (both user).
- Money (user, 2026-12-21): CurseForge Rewards joined (user still enables 2FA); Modrinth payouts at first withdraw; Ko-fi LATER.
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying obsidian + written/blank -> 2;
  designs offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114). Advancements (2026-11-23): per special style, wear a full 4-piece set; hidden capstone for all seven.
## Done (newest first; details in git log and `docs/claude/architecture.md`)
- 2026-12-22 PRs #193-#211 opened (see Goal). K9a baseline: no crashes/mixin conflicts with ~80 mods; 4th stand color shift likely the scene picking dust by material index.
- 2026-12-22 #188-#192: A3d shaders on NeoForge (user OK'd), grindstone template -> shards (user OK'd), NeoForge tuner preview fix, compat plan K1-K9. a3d-match/neoforge/tuner.png is still the old no-trim shot. EMI: no 26.3 build.
- 2026-12-21/22 #175-#187: A1-A3 multiloader (`common/`, `fabric/`, `neoforge/`), save carry-over. Baselines: JUnit 499, GameTests Fabric 176, NeoForge 13.
- 2026-12-22 Comments read (CurseForge + 4 reels; context only, user wants no replies/drafts): top ask by far NeoForge 1.21.1, then 26.4, 1.20.1, Bedrock, datapack/server plugin; many can't find it on Modrinth (pending approval). Ideas: client-side-only version (user floated it), holographic style (user likes it).
- 2026-12-21 Analytics: Instagram is the big platform (Mortar 32K, Glow 5.9K); top asks = older versions/loaders, Bedrock. Reddit post drafted (trailer/outreach/reddit-posts.md, user posts); creator pitches drafted in chat (AsianHalfSquat, demonjoeTV, Lupin, Rekrap; EnderVerse after backports).
## Next (user 2026-12-22: order compat, 1.21.1, 26.4, 1.20.1; everything else cleared but these)
M. A4 release 0.2.0+26.3 (jar renames) ON HOLD (user 2026-12-22: no full release for a while). NEXT: compat
   (`docs/plans/compat.md`: content + armor mods; modded material palettes = k-means 8 colors from the item texture by
   brightness, server reads mod jars; build in trimmable shields, any equipment via tag, procedural per-pattern icon
   overlays (else drop); no stacked trims/rainbow). Then 1.21.1, 26.4 (26.3 and 26.4 both supported), 1.20.1.
S. Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- Paths: everything is under fabric/ now (fabric/src, fabric/build/libs, fabric/run). Workers stopping runClient must kill only their own PID, never all java.exe.
- NeoForge hooks register only inside the `@Mod` constructor (`NeoForgeBus.MOD` is null after). Flaky: `PlaytestPacksGameTests.shaderLabBuilds` (seen again in K9b). Dev clients hang/OOM when two run: one at a time. Before `-PsceneShots` delete `<loader>/run/saves/a3b-scene`: reopening it seems to hang the client (likely the K6 hang too; unconfirmed).
- EGM spec reviews: ~25-30% of major findings are real; keep them.
- New server GameTest classes must be listed in fabric/src/gametest/resources/fabric.mod.json or they silently don't run. Sodium breaks waitForChunksRender.
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
