# Multiloader and backports
Size: big (architecture + many worker PRs). Status: design reviewed once (EGM 2026-12-21), revised.

## Goal
Trims Galore runs on the loaders and Minecraft versions players actually use, with full feature parity
(user, 2026-12-21). Players on 1.21.1 NeoForge, 1.20.1 Forge and "older versions" asked in the first week's comments.

## Decisions (user, 2026-12-21) and why
- **Template split**, not Architectury: `common` + `fabric` + `neoforge` (later `forge`) subprojects, following
  jaredlll08/MultiLoader-Template (branches `26.1.1`, `1.21.1`, `1.20.1` exist). Why: no extra mod for players.
- **Full parity, ship with fallback**: a version ships when every feature matches `main`'s look. If one effect
  can't be matched (likely Voided or shader-pack glow), it ships with that one effect off: Voided draws as a plain
  trim (as under `reduceTrimEffects`), shader glow skips its extra pass (the trim still glows as without shaders),
  listed as a known gap and fixed in an update.
- **Order**: NeoForge 26.3 (Phase A), then 1.21.1 NeoForge + Fabric (B), then 1.20.1 Forge + Fabric (C, planned now).
  Revised (user, 2026-12-22, after reading player comments): compat, then 1.21.1 (B), then 26.4, then 1.20.1 (C).
  `mc/1.21.1` branches from `main` while it is still 26.3; 26.4 work is ported to it like any other feature.
  26.3 and 26.4 both stay supported (an `mc/26.3` line gets every feature, like the backport branches).
- **Non-goals**: Bedrock (not a port; add-ons can't do the core features); anything older than 1.20.1;
  1.21.11 (big on Fabric and close to our code: a cheap candidate later, not planned).

## Demand (Modrinth search API, 2026-12-21: mods / modpacks listing each version; Modrinth only)
| Version | Fabric | NeoForge | Forge | Modpacks (Fabric / NeoForge / Forge) |
|---|---|---|---|---|
| 26.3 (ours) | 12.5K | 7.3K | 3.6K | 1231 / 36 / 8 |
| 1.21.11 | 19.3K | 9.2K | 5.0K | 2984 / 86 / 19 |
| 1.21.1 | 21.3K | 23.8K | 6.0K | 3157 / 2368 / 26 |
| 1.20.1 | 18.7K | 5.5K | 26.5K | 4315 / 266 / 3079 |

## Where the code stands
- 28.5K lines of mod code (main 8.8K, client 19.7K), 10.1K JUnit (no Fabric imports), 12.7K GameTests (Fabric).
- 37 files in `src/main` + `src/client` (not gametest) import Fabric API. 6 mixins in two configs (main + client),
  an access widener with 6 entries (`SmithingTrimRecipe.pattern`, `GrindstoneMenu.repairSlots`,
  `GuiGraphicsExtractor.guiRenderState`, `ItemStackRenderState.layers`/`activeLayerCount`, `LayerRenderState.quads`).
- Built on 26.x-only vanilla systems: equipment assets (1.21.2), item model definitions (1.21.4), render pipelines
  (1.21.5), the submit render path, unobfuscated jars (26.1). Java 25.

## Where code lives (end of Phase A)
- `common` (ModDevGradle NeoForm-only, as the template): all game logic, data, networking payload types and their
  server-side validation, client rendering, screens, mixins on vanilla classes + both mixin JSON configs (each loader
  registers them; the client config client-only), resources and data. Access transformer here (template default).
- `fabric`: Fabric entrypoints, Fabric service implementations, `client/model` wrappers (Fabric model loading),
  access widener with the same 6 entries (kept in sync with the AT), `fabric.mod.json`, all GameTests, **JUnit**
  (stays here: it needs client classes and client-jar assets on its classpath, which Loom already gives it).
  Loom source sets are not split (A2e); `CommonModuleRulesTest` (JUnit) checks that common's server code stays client-free.
- `neoforge`: NeoForge entrypoints, `neoforge.mods.toml`, service implementations, item model wrappers (NeoForge glue), smoke GameTests.
- Rule enforced by a build check: nothing under `common` imports `net.fabricmc` or `net.neoforged`.

## Services (A2)
`Services.load(Class)` over `ServiceLoader`, registered in each loader's `META-INF/services` (the template's
pattern, used under FML by its users). One interface per area, each small:
platform info (config dir, `isModLoaded`, dev env), registration (items, blocks, block entities, menus incl.
extended menu data, creative tab, recipe serializers, data components, attachments, dynamic registries, game rules,
advancement triggers), networking (payload registration, send to server/player, client receivers), reload
listeners (`PigmentTable`, `DustTuning`, `KnowledgeLevels`, `ShardRules`, `TemplatePatterns`), events (server/client
tick, lifecycle, player join/copy, connection), loot modify (`TrimmedLoot`, keeping the `REPLACED` skip), default
item components (`CoalMaterial`), commands and client commands, tooltip providers, standalone models (the item model wrappers are loader glue, not a service), render events
(`END_EXTRACTION` for Voided under Iris), the two entrypoints. The A2 spec names each interface and method.

## Data that differs per loader
- Recipe conditions: `blank_trim_template*.json` use `fabric:load_conditions` (`ConfigFlagCondition`). Each file
  gets both keys (`fabric:load_conditions` and `neoforge:conditions`); each loader ignores the other's. Verified by
  the A3 smoke test. Same data, same wire ids (`PaletteSource` etc.) on every loader of one MC version.
- Attachments (user, 2026-12-21: carry over): Fabric and NeoForge store them under different player-NBT keys. Each
  loader also reads the other loader's key on load when its own is missing, and migrates it; a JUnit fixture pins
  each attachment's serialized form and A3 tests the migration both ways. No cross-version world promise beyond
  vanilla's own upgrade.

## Branches, versions, releases
- `main` = newest MC. `mc/1.21.1` branches from `main`; `mc/1.20.1` branches from `mc/1.21.1` (closer code). A
  feature lands on `main`, is ported to `mc/1.21.1`, then from there to `mc/1.20.1`. A branch keeps getting ported
  features until the user freezes it (frozen = bug fixes only).
- Version `X.Y.Z+<mc>` (e.g. `0.2.0+26.3`) in `gradle.properties` `version`; jars
  `trimsgalore-<loader>-X.Y.Z+<mc>.jar`. A full release = 3 branches x 2 loaders = 6 jars.
- `workflow.md` "Release" gains one row per (MC version, loader); the user uploads each jar to both sites.

## Verification gates
- A1a: same JUnit and GameTest counts as `main`; sorted `jar tf` identical; `runClient` reaches the title screen.
  A1b: same, the jar list gains only the new class.
- A2: as A1, plus one client GameTest run (milestone: client code moved) and the no-import build check.
- A3: NeoForge smoke GameTests: registration, a mortar craft, smithing a dust trim, a payload round trip, knowledge
  and journal attachments save and reload, loot injection, the recipe condition, coal's default component. One
  NeoForge client run without and with Iris + Complementary, screenshots of the `VanillaMatchClientGameTest` scenes
  compared side by side with Fabric's by the coordinator. `-Pshaders` picks loader-specific Iris/Sodium jars.
- B/C: per slice, named in its spec; render slices end with the screenshot comparison.

## Risks
- Scale: each backport rewrites most of the draw layer; every feature ships on 3 branches, 6 jars. Keep render
  logic pure and in `common` so only drawing forks.
- Voided and shader glow depend on Iris internals and render events that differ by loader and version (Fabric
  `END_EXTRACTION` vs NeoForge render-stage events; pre-1.21.5 shader setup; Oculus/Embeddium on 1.20.1 Forge
  instead of Iris/Sodium). Scheduled last per branch; fallback rule above.
- Loot: Fabric `LootTableEvents.MODIFY` vs NeoForge loot events or global loot modifiers; the vanilla-replaced-table
  check (`trade_rebalance`) must still hold.
- Java: unnamed variables (Java 22) must go on 1.21.1 (Java 21) and 1.20.1 (Java 17); record patterns and pattern
  switch (Java 21) only on 1.20.1. Owned by B1 and C1.
- 1.20.1 has no data components: an NBT adapter (C1, first) keeps each component's NBT form stable.
- Mojang assets: backports read vanilla assets at runtime, as now; never commit copies.

## Implementation Plan
Phase A slices are ready for specs. B and C are outlines, not ready until their audit (B0/C0) is done.

**Phase A: NeoForge on 26.3 (`main`)**
- A1a Move the build into `fabric/` (spec `multiloader-a1-skeleton.md`; PR #175, jar and test counts identical).
- A1b Add `common` (ModDevGradle NeoForm-only, as the template), one class, wired into the Fabric jar.
- A2 Services and the move into `common`, split into green-build steps by area (its spec maps every Fabric-importing
  file to an interface); `architecture.md` Mixins section gets the 6 AW entries; a build check keeps AT and AW equal. Split into A2a services, A2b registration, A2c server networking/attachments/menus/events, A2d client, A2e the move (user, 2026-12-21).
- A3 NeoForge 26.3 (NeoForge 26.3.0.119 or newer, ModDevGradle): `neoforge` subproject, services, recipe condition
  keys, smoke GameTests, client runs.
- A4 Release `0.2.0+26.3` for both loaders: release rows, README and mod-page lines.

**Phase B: 1.21.1 NeoForge + Fabric (`mc/1.21.1`; outline)**
- B0 Audit (read-only): each 26.3 API we use -> 1.21.1 equivalent or rewrite; mappings choice; Java 22+ features.
- B1 Common logic and data, Java 21 rewrites; JUnit green. B2 Armor trims. B3 Item icons. B4 Screens and previews.
  B5 Styles and glow. B6 Voided and shader-pack passes. B7 Release `+1.21.1`.

**Phase C: 1.20.1 Forge + Fabric (`mc/1.20.1` from `mc/1.21.1`; outline)**
- C0 Audit as B0 (components -> NBT, networking, Java 17, Forge glue). C1 NBT adapter, then logic and Java 17
  rewrites. C2-C7 as B2-B7 with a `forge` subproject.
