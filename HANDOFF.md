# Handoff
_Updated: 2026-12-26 - at most 45 lines; update in place, don't append._
## Goal right now
**Everything reviewed is MERGED (2026-12-26, user asked).** One branch per Minecraft version; new work and PRs go there:
`main` = 26.3, `mc/26.4`, `mc/26.2`, `mc/1.21.11`, `mc/1.21.1`, `mc/1.20.1`. Old `Mackle449/*` branches deleted (ids:
`<git dir>/lean/refs-before-cleanup-2026-12-26.txt`; the full port history: `git show db67b86:HANDOFF.md`).
- **Release 0.2.0: 1.20.1 passed every check (2026-12-26); 1.21.1 waits for one look by the user** (lineup + 'Show drawn trims' off/on). Publish each as a GitHub release (tag its branch by hand: `ship release` only does `main`; mod sites by the user); ask before publishing. 1.20.1: user passed Fabric (with fix #258: enchanted armor went black beside Voided with Iris) and Forge (old jar; the user needn't look again); Claude ran the 131-shot tour on both loaders, the enchanted stands on Forge (fine with the fix; the old code did not go black there either, so not a proof), and both new jars on a clean install + server. Jars `build/release-0.2.0/` here: 1.20.1 from `mc/1.20.1` `fb408bc`, 1.21.1 from `ac8f26d`; never release `build/release-0.2.0-superseded/`. Texts `docs/plans/release-<mc>.md`.
- **Echoing short** (user, 2026-12-26: post it without voiceover): final, cover and text ready in `trailer/shorts/final/` (local only); waits for the user to drag the mp4 into YouTube, TikTok and Instagram, then Claude fills in, posts, pins the links and records them in `final/upload.md`.
- **The user's check world is now a look-only lineup** (user, 2026-12-26: every version from here on): `checksWorld -Plineup`, on `mc/1.20.1` (#259) and `mc/1.21.1`; zips in `build/lineup-worlds/`; owed on `main`, 26.4, 26.2, 1.21.11. Crafting, menus and saving are checked by Claude. Workspace `lineup` builds them. 1.20.1: Immersive Armors shows no trims (user: fine); Fabric with Create + Sodium needs Indium, which `-Parmors -Pshaders` lacks (crash is not ours).
- **#257 (client-side S0: join servers without the mod) is the only open PR, held on purpose**: merging it into `mc/1.21.1` changes what 0.2.0 was built from. Merge after the 1.21.1 release.
- **Two specs wait for 6 GB free memory** in `C:/Users/dowellmw/Desktop/trims-galore/.git/lean/specs/`: `lean.py dispatch --topic T --title .. --spec-file F --model claude-sonnet-5-6 --effort high --base origin/<base>`: 1) `fixes.md`, topic `fixes-26.3`, base `main`; 2) `client-looks.md` (S1), topic `client-looks`, base `Mackle449/client-join`. Max 2 workers.
- Then client-side S2 screens, S3 client-only jar, other versions (`docs/plans/client-side-bedrock.md`), then a Paper plugin.
- User's by-hand checks owed (keep the workspaces, their worlds are not in git): `looks-1.21.11`, `looks-26.4`, `port-26.2` (NeoForge + shaders never run), `port-c7b`. `checks-join` was removed (user, 2026-12-26); its check worlds can be rebuilt with the `checksWorld` Gradle task. Also: a 1.21.1 world opened in 26.3, Voided under a pack while sprinting/flying.
- Owed fixes: 26.3 + 26.4 block loot tables use `conditions` (26.3 wants `condition`), proven `fabric-api` minimums, README's old `reduceTrimEffects` on 26.3/26.4/26.2/1.21.11 (all in `fixes.md`, with the bare icon of `trimsgalore:trim` + vanilla palette, every version, not craftable); 26.3 glint on our trimmed icons too fine (audit doc 3.2 in `docs/plans/backport-1.21.1.md` on `mc/1.21.1`); 26.3 lang key `tag.item.trimsgalore.any_trim_templates` (check).
- User rules: no special dusts/flags anywhere; ports before Bedrock; `IDEA.md` (local only, never commit) untouched until they pick; never post comments; no Mojang assets; test clients never grab the mouse; never stop other projects' programs.
- Decided by me, open to change: looks work only on servers without the mod, first fitting rule wins, 'just me' looks don't change icons, version 0.2.0, "Seen It All" = 16 patterns on 1.20.1, no world lighting from glow on Forge 1.20.1.
## Decisions for this phase (and why)
- 2026-12-22 (user): Dust Tuner prices/bills/slots use vanilla materials only (minecraft + trimsgalore:coal,
  `PigmentTable.isPricingMaterial`); modded pigments only color mortar dust. Config options picked (K10): moddedPatternsTakeDust,
  moddedMaterialsInDust, allowGlow, grindstoneStripsTrims, per-effect client toggles, shaderGlowStrength, trimItemIcons.
- Ports (user, 2026-12-21; players asked): template split (no Architectury dependency), FULL parity on every version,
  NeoForge 26.3 -> 1.21.1 (NeoForge+Fabric) -> 1.20.1 (Forge+Fabric) ; 1.21.1 goes BEFORE 26.4 (user 2026-12-22: top player ask). Bedrock: not possible (said publicly).
  Unmatched effect on a version = ship with that effect off, fixed later; knowledge/journal carry over between loaders (both user).
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying obsidian + written/blank -> 2;
  designs offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114). Advancements (user 2026-12-23, replaces the armor sets + capstone): one per gem dust, for making it in the mortar, detected from the mortar recipe.
## Done (newest first; details in git log and `docs/claude/architecture.md`)
- 2026-12-26 #193-#254 merged: compat, share codes, no special dust, drawn-trims switches, ports 1.21.1, 1.20.1, 1.21.11, 26.2, 26.4.
## Next
- After the above: K3 elytra/shield trims, K4 per-pattern icons (ask, mockups first); stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- Paths: everything is under fabric/ now (fabric/src, fabric/build/libs, fabric/run). Workers stopping runClient must kill only their own PID, never all java.exe.
- NeoForge hooks register only inside the `@Mod` constructor (`NeoForgeBus.MOD` is null after). Flaky: `PlaytestPacksGameTests.shaderLabBuilds` (seen again in K9b). Dev clients hang/OOM when two run: one at a time. Before `-PsceneShots` delete `<loader>/run/saves/a3b-scene`: reopening it seems to hang the client (likely the K6 hang too; unconfirmed).
- EGM spec reviews: ~25-30% of major findings are real; keep them.
- New server GameTest classes must be listed in fabric/src/gametest/resources/fabric.mod.json or they silently don't run. Sodium breaks waitForChunksRender.
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
- 1.21.1 `build` needs `--no-parallel`. Rerun `tools/convert-data-1.20.1.mjs` after merging data into 1.20.1. `lean.py send` to a waiting
  worker starts a duplicate: use `orca terminal send --enter`. Client windows one at a time: lock dir `<git dir>/lean/client.lock`.
