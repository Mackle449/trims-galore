# Handoff
_Updated: 2026-12-30 - at most 45 lines; update in place, don't append._
## Goal right now
**Everything reviewed is MERGED (2026-12-26, user asked).** One branch per Minecraft version; new work and PRs go there:
`main` = 26.3, `mc/26.4`, `mc/26.2`, `mc/1.21.11`, `mc/1.21.1`, `mc/1.20.1`. Port history: `git show db67b86:HANDOFF.md`.
- **Same mod on every version** (user; rule in CLAUDE.md).
- **0.2.1 is released** (2026-12-29, user's yes): GitHub, Modrinth and CurseForge, all six versions, both loaders. Only change: the #282 crash fix (#284-#289; `GrindstoneMenuMixin` skips slots another mod replaced). Tags `v0.2.1+<mc>`; files in `build/release-0.2.1/`. Modrinth still under review, not public.
- **Two bugs from CurseForge (2026-12-30), 1.21.1 + 1.20.1 only:** Shoulder Surfing's translucent armor hid dust trims under Iris; the smithing stand never showed a dust result. Fixed and committed on local branches `Mackle449/iris-dust-trims-<mc>` (worktrees `iris-dust-trims*` also hold TEMPORARY test edits, uncommitted: drop them). Real mod 5.2.0 passes on 1.21.1 Fabric; shots of 1.21.1 NeoForge and 1.20.1 (`build/shots/real-*`) not looked at yet. Then merge both (user's yes); release 0.2.2 needs a yes.
- **Share codes for written trims (user, 2026-12-30):** `tg1:`, separate from dust codes, format frozen. 26.3 merged (#290); ports to the other five running (worker `design-codes-ports`, five PRs). The user writes the in-game book line. Untested by hand: Paste in the station and journal.
- **Owed to the user:** ranked list of development speedups (tokens and time); measured so far: `<git dir>/lean/speedups-2026-12-30.md`.
- Store files: Fabric API required on Fabric files only, LambDynamicLights optional except on Forge 1.20.1 (CurseForge's default relations hold both: switch them off for NeoForge/Forge and check the saved file). The user writes the page descriptions.
- **Short in progress: the enderman helmet** (user's concept). Rough cut 12 is with the user: `trailer/shorts/rough-cuts/Enderman rough cut 12.mp4`. State, rulings, voice timings: `trailer/shorts/enderman-storyboard/NOTES.md` (local only; read it first). They add the humor and the attack's voice. **Waiting for the user:** verdict on cut 12, voice recordings. Then place the voice, captions, final, `RELEASE-PROTOCOL.md`. Later: trim reveals, "Rekrap is cooked", special styles (`IDEA.md`). No Modrinth mentions until it's public.
- **Echoing short posted** (2026-12-26; links in `trailer/shorts/final/upload.md`). Left to the user: Instagram's cover (phone app only) and the pinned link comments on TikTok + Instagram (the user posts comments).
- **The user checked all six versions on both loaders, shaders on and off, and passed them all** (2026-12-27; open a lineup: `bash build/open-lineup.sh <version> <loader> -Pshaders`). Don't ask for these looks again unless rendering changes. 26.2 NeoForge + shaders needs our dev flag (#281; players unaffected).
- **#257 (client-side S0: join servers without the mod) is 1.21.1 only, held**: under the same-on-every-version rule it needs a port plan for all six before it merges.
- Next worker: `client-looks.md` (S1), base `Mackle449/client-join`. Specs in `C:/Users/dowellmw/Desktop/trims-galore/.git/lean/specs/`, needs 6 GB free, max 2 workers. Then client-side S2 screens, S3 client-only jar, other versions (`docs/plans/client-side-bedrock.md`), then a Paper plugin.
- Still owed: a 1.21.1 world opened in 26.3, Voided under a pack while sprinting/flying.
- Owed fixes: 26.3 glint on our trimmed icons too fine (audit doc 3.2 in `docs/plans/backport-1.21.1.md` on `mc/1.21.1`).
- User rules: **never draft text or video scripts, outlines at most** (2026-12-30); no special dusts/flags anywhere; ports before Bedrock; `IDEA.md` (local only, never commit) untouched until they pick; never post comments; no Mojang assets; test clients never grab the mouse; never stop other projects' programs.
- Decided by me, open to change: looks work only on servers without the mod, first fitting rule wins, 'just me' looks don't change icons, version 0.2.0, "Seen It All" = 16 patterns on 1.20.1, no world lighting from glow on Forge 1.20.1.
## Decisions for this phase (and why)
- 2026-12-22 (user): Dust Tuner prices/bills/slots use vanilla materials only (minecraft + trimsgalore:coal,
  `PigmentTable.isPricingMaterial`); modded pigments only color mortar dust. Config options picked (K10): moddedPatternsTakeDust,
  moddedMaterialsInDust, allowGlow, grindstoneStripsTrims, per-effect client toggles, shaderGlowStrength, trimItemIcons.
- Ports (user, 2026-12-21): template split (no Architectury dependency), FULL parity on every version,
  NeoForge 26.3 -> 1.21.1 (NeoForge+Fabric) -> 1.20.1 (Forge+Fabric) ; 1.21.1 goes BEFORE 26.4 (user 2026-12-22: top player ask). Bedrock: not possible (said publicly).
- Dust tuner (`dust-tuner.md`): discuss before mocking. Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit). Tune armor DROPPED (#91).
  Mortar = physical block, no GUI: up to 8 items, empty-hand right-clicks grind, replaces grid recipes (#93).
- 2026-11-18/19 (user): pigments = generated JSON from the client jar; grindstone = only shards source; journal max
  32 dusts. Station = smithing table + 4 shards + 4 templates; copy = 7 diamonds + crying obsidian + written/blank -> 2;
  designs offhand like dusts. Tuner recipe + gradient palette in `dust-tuner.md`.
- 2026-11-24 review (user): 1 shard per grind (+1 design); gem = 2 diamonds + 2 shards; mortar stone + cobble/
  blackstone; gating levels kept (playtesters use /trimsgalore knowledge set); all styles one group at 6 (#114). Advancements (user 2026-12-23, replaces the armor sets + capstone): one per gem dust, for making it in the mortar, detected from the mortar recipe.
## Next
- After the above: K3 elytra/shield trims, K4 per-pattern icons (ask, mockups first); stretch: dyeables, template icon, Gateway align.
## Gotchas / don'ts
- Paths: game code, mixins, resources in `common/`; loader glue in `fabric/`, `neoforge/`; tests in `fabric/src`; jars in `<loader>/build/libs`. Workers stopping runClient must kill only their own PID, never all java.exe.
- NeoForge hooks register only inside the `@Mod` constructor (`NeoForgeBus.MOD` is null after). Flaky: `PlaytestPacksGameTests.shaderLabBuilds` (seen again in K9b). Dev clients hang/OOM when two run: one at a time. Before `-PsceneShots` delete `<loader>/run/saves/a3b-scene`: reopening it seems to hang the client (likely the K6 hang too; unconfirmed).
- EGM spec reviews: ~25-30% of major findings are real; keep them.
- New server GameTest classes must be listed in fabric/src/gametest/resources/fabric.mod.json or they silently don't run. Sodium breaks waitForChunksRender. See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (removed at merge): review first; copy shots out of build/ before rebuilding.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
- 1.21.1 `build` needs `--no-parallel`; its NeoForge server GameTests stalled once beside another test server (passed on rerun, cause unknown). Rerun `tools/convert-data-1.20.1.mjs` after merging data into 1.20.1. `lean.py send` to a waiting
  worker starts a duplicate: use `orca terminal send --enter`. Client windows one at a time: lock dir `<git dir>/lean/client.lock`.
