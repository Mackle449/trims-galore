# Handoff
_Updated: 2026-12-22 - at most 45 lines; update in place, don't append._

## Goal right now
Compat (`docs/plans/compat.md` K1-K9), then 26.4, then backports (`multiloader-backports.md`). User 2026-12-22: work
autonomously; don't ask the user to merge (merging worker PRs is blocked by the permission classifier, so leave PRs
open and stack). Open PRs: #193 K1 dust on any pattern (merge first), #194 K2 modded pigments, #195 K9a `-Pcompat`
run + baseline, #196 K6 config screen (Fabric shot OK; NeoForge shot owed: its runClient hung twice at 'Loaded 1897 advancements', cause unknown, take it when no other client runs), #198 K8 LDL on NeoForge (same data file, `-Pldl` on both loaders), #197 workers -> claude-sonnet-5-6 (pass `--model
claude-sonnet-5-6` until merged). Running workers: compat-k5 (JEI; restarted 21:00 on Sonnet 5.6, first start never got its brief), compat-k7. Dispatch gotcha: state `start_unknown` = brief typed, not sent; fix with `orca terminal send --terminal <t> --enter`. Undispatched specs (reviewed) in `<git dir>/lean/specs/`: compat-k10 (config options; base
on `origin/Mackle449/compat-k6`, dispatch after K6 lands).
Then K3 (elytra/shield trims, render spike first), K4, REI, K9b. Max 2 workers.

## Decisions for this phase (and why)
- 2026-12-22 (user): Dust Tuner prices/bills/slots use vanilla materials only (minecraft + trimsgalore:coal,
  `PigmentTable.isPricingMaterial`); modded pigments only color mortar dust. Config options picked (K10): moddedPatternsTakeDust,
  moddedMaterialsInDust, allowGlow, grindstoneStripsTrims, per-effect client toggles, shaderGlowStrength, trimItemIcons.
- Ports (user, 2026-12-21; players asked): template split (no Architectury dependency), FULL parity on every version,
  NeoForge 26.3 -> 1.21.1 (NeoForge+Fabric) -> 1.20.1 (Forge+Fabric) planned now; 26.4 waits. Bedrock: not possible (said publicly).
  Unmatched effect on a version = ship with that effect off, fixed later; knowledge/journal carry over between loaders (both user).
- Money (user, 2026-12-21): CurseForge Rewards joined (user still enables 2FA); Modrinth payouts at first withdraw; Ko-fi LATER.
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying obsidian + written/blank -> 2;
  designs offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114). Advancements (2026-11-23): per special style, wear a full 4-piece set; hidden capstone for all seven.
## Done (newest first)
- 2026-12-22 PRs #193-#197 opened (see Goal). K9a baseline: no crashes/mixin conflicts with ~80 mods; 4th stand color shift likely the scene picking dust by material index. Flaky: `PlaytestPacksGameTests.shaderLabBuilds`. Concurrent dev clients hang at world load / OOM: run client shots one at a time.
- 2026-12-22 #192 compat plan slices K1-K9 (order: K1+K2, K9a baseline + K5 JEI, K3 spike, K4, K6-K8, REI, K9b). EMI: no 26.3 build.
- 2026-12-22 #191 NeoForge tuner preview draws the trim: NeoForge's `TrimmedArmorModel.Unbaked` replaced vanilla's trim select, so `ItemModelBakeMixin` now unwraps its baseModel (`ItemModelWrapping.wrap` unbakedIsBase flag). Shot a3b-match/neoforge/tuner.png; a3d-match/neoforge/tuner.png still the old no-trim one.
- 2026-12-22 #190 G grindstone: lone trim template -> shards (1/template, +1 written design; >64 or 0 = no result; two templates = none), `GrindstoneInputSlotMixin` (8 mixins), shards.json `template:1`. GameTests Fabric 176, NeoForge 13. User OK'd the hint in game.
- 2026-12-22 #189 plan docs: user decisions (order, compat scope, pigments, Trimica features) in compat.md + multiloader-backports.md.
- 2026-12-22 #188 A3d: NeoForge `-Pshaders` (Iris 1.12.3 + Sodium 0.9.3 dev; Fabric dev keeps 1.11.7/0.9.2), `dev_scene shaders` + night shots in `DevSceneCapture` (pack via `trimsgalore.shaderpack` on runClient), star pass = same `LevelExtractor.extract` end on both loaders; user OK'd shots (docs/images/a3d-match), nothing gated. Found: NeoForge tuner preview shows no trim (also in A3b shots).
- 2026-12-22 #187 A3b: NeoForge client (3 client services, `ClientEffectsCommand` twin); item-model wrappers in common (`ItemModelWrapping`; Fabric via model API, NeoForge via `ItemModelBakeMixin`, same point as Fabric API). Dev match scene: `runClient -PsceneShots=<dir>` (shots in docs/images/a3b-match; user OK'd by eye). #186 A3c: `SaveCarryOver` (pure, JUnit 499) + `PlayerDataStorageMixin` (common, `PlayerDataStorage.load`) move journal/knowledge between `fabric:attachments` (bare value) and `neoforge:attachments` (`{v: value}`); own loader wins. GameTests Fabric 169, NeoForge smoke 12 (+1 vanilla = 13). #185 A3a: `neoforge/` (MDG, NeoForge 26.3.0.119), 8 server services, `ConfigFlagCondition` ICondition + `neoforge:conditions`, 11 smoke GameTests (`:neoforge:runGameTestServer`, own mock player via `NetworkRegistry.configureMockConnection`). NeoForge hooks only inside the `@Mod` constructor (`NeoForgeBus.MOD` null after; late call throws). NeoForge attachments save as `{v: value}` (A3c). Dynamic registries via `NewDatapackRegistryEvent.worldRegistry`. EGM audit 2026-12-22: ~25-30% of major findings real defects (build wiring, code claims); keep spec reviews.
- 2026-12-21 #183 A3a0: service hooks take `Supplier`s (creative tab, tooltip, game-rule change, BE renderer, menu screen); `EasierRecipes.RULE` = `Registered<GameRule<Boolean>>` via `CONTENT.booleanGameRule` (Fabric build() + Registry.register = old buildAndRegister). #184 A3 design `docs/plans/multiloader-a3-neoforge.md` (EGM-reviewed). 2026-12-21 A2 DONE (#177 services, #179 `Registered<T>` registration, #180 server NETWORK/PLAYER_DATA/MENUS/SERVER_EVENTS, #181 `ClientServices`, #182 the move): all game code, mixins, resources in `common/` (AT = AW, Mixin 0.8.7 + MixinExtras 0.5.5 compileOnly); `fabric/` keeps entrypoints (`fabric/TrimsGaloreFabric[Client]`), `platform/fabric`, `client/model` wrappers, `ClientEffectsCommand`, `ConfigFlagCondition`; Fabric source sets un-split, `CommonModuleRulesTest` guards no-loader refs / client-free server code / AT=AW. JUnit 490, GameTests 168, client GameTests 21/21. #175 A1a: Fabric build in `fabric/`. #176 A1b: `common/` (ModDevGradle 2.0.151, NeoForm 26.3-2).
- 2026-12-21 Analytics: Instagram is the big platform (Mortar 32K, Glow 5.9K); top asks = older versions/loaders, Bedrock. Reddit post drafted (trailer/outreach/reddit-posts.md, user posts); creator pitches drafted in chat (AsianHalfSquat, demonjoeTV, Lupin, Rekrap; EnderVerse after backports).
## Next (user 2026-12-22: order A3d, A4, compat, 26.4, backports; everything else cleared but these)
M. A4 release 0.2.0+26.3 (jar renames) ON HOLD (user 2026-12-22: no full release for a while). NEXT: compat
   (`docs/plans/compat.md`: content + armor mods; modded material palettes = k-means 8 colors from the item texture by
   brightness, server reads mod jars; build in trimmable shields, any equipment via tag, procedural per-pattern icon
   overlays (else drop); no stacked trims/rainbow). Then 26.4 (26.3 and 26.4 both supported), then backports.
V. Voided star blend: user OK'd workbench v228 2026-12-22 (https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx); port to game (spec, worker).
S. Stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- Paths: everything is under fabric/ now (fabric/src, fabric/build/libs, fabric/run). Workers stopping runClient must kill only their own PID, never all java.exe.
- New server GameTest classes must be listed in fabric/src/gametest/resources/fabric.mod.json or they silently don't run. Sodium breaks waitForChunksRender.
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
