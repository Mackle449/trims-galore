# A3: NeoForge 26.3
Parent plan: [multiloader-backports.md](multiloader-backports.md) (Phase A). Status: design, reviewed once 2026-12-21 (EGM design review; fixes applied).

## Goal
The same mod on NeoForge 26.3, built from the same `common/` code as the Fabric jar: same items, recipes, data,
looks and save data, a NeoForge jar next to the Fabric one. Fabric behaviour is unchanged except: the service hooks
that take registered objects take them lazily (A3a), and Fabric learns to read NeoForge's saved player data (A3c).
Non-goals: a Fabric client joining a NeoForge server or the reverse (each loader's network stack is its own); jar
renames (A4).

## Decisions (user, 2026-12-21) and why
- Four slices (A3a-A3d, below), one worker PR each, so each can be reviewed and debugged alone.
- Loot: NeoForge's `LootTableLoadEvent` (javap, 26.3.0.119) gives the table, its key and registries, not where the
  table came from, so Fabric's "skip tables another mod replaced" rule cannot be checked. NeoForge always adds the
  three pools; Fabric keeps its skip. Consequence: only when another mod replaces one of our chest tables does
  NeoForge still add our pools (Fabric would not). Vanilla's own feature packs (`trade_rebalance`'s
  `pillager_outpost`, `ancient_city`) get the pools on both loaders, so the parent plan's loot rule holds. The odds
  are the same JSON; the A3a smoke test checks the pools are added, not the odds. `architecture.md` gets the
  difference in A3a.
- Unmatched effect on a loader ships off, fixed later (parent plan); applies to A3d (shader packs).
- Saves carry over between loaders in both directions (parent plan); A3c.

## Starting point (after A2, #182)
- `common/` holds all game code, mixins (`trimsgalore.mixins.json`, `trimsgalore.client.mixins.json`), resources and
  `META-INF/accesstransformer.cfg`; every loader call goes through 8 server services (`Services`: `PLATFORM`,
  `CONTENT`, `DATA`, `REGISTRATION`, `NETWORK`, `PLAYER_DATA`, `MENUS`, `SERVER_EVENTS`) and 3 client services
  (`ClientServices`: `NETWORK`, `EVENTS`, `RENDER`). Fabric's implementations are the reference.
- Fabric-only glue a NeoForge port must replace: entrypoints, `ConfigFlagCondition` (resource condition),
  `client/model/*` (item model wrappers via Fabric model loading), `ClientEffectsCommand` (client command source type).
- `CommonModuleRulesTest` (JUnit, in `fabric/`) keeps `common` loader-free.

## How NeoForge differs (checked 2026-12-21: docs.neoforged.net 26.1 pages and javap of neoforge-26.3.0.119)
Everything NeoForge does at registration time happens inside events on the mod bus, after the `@Mod` constructor.
Our services are called from `TrimsGalore.init()`, which the constructor runs, so NeoForge implementations add a
listener for the matching event when they are called (`modBus.addListener` / `NeoForge.EVENT_BUS.addListener`),
or collect calls for an event that needs them all at once.
**Lazy arguments (decision, coordinator 2026-12-21, from review B1):** several `init()` calls pass a registered object's
value, e.g. `Services.CONTENT.addTooltipProvider(DUST.get())`, `addToCreativeTab(..., ITEM.get())`,
`registerMenuScreen(MENU.get(), ...)`, `registerBlockEntityRenderer(BLOCK_ENTITY.get(), ...)`. On NeoForge
`DeferredHolder.get()` throws before its registry event, so these fail in the constructor. A3a changes every hook
parameter that receives a registered object to `Supplier<...>` (callers pass the `Registered` itself), and
`registerBooleanGameRule` to return `Registered<GameRule<Boolean>>`. Fabric implementations call `.get()` at once,
so Fabric behaviour is unchanged. The A3a spec lists every hook and caller (`grep '\.get()'` inside `init()` paths).
Mapping (classes present in the neoforge-26.3.0.119 jar; methods per the 26.1 docs; rows marked *open* are decided
in the named slice's spec):
| Service call | NeoForge |
|---|---|
| `REGISTRATION.register` | one `DeferredRegister` per registry, registered on the mod bus; `Registered` = the `DeferredHolder` |
| `CONTENT.registerSyncedDynamicRegistry` | `DataPackRegistryEvent.NewRegistry` |
| `CONTENT.registerBooleanGameRule` | game rules are a registry in 26.3 (`Registries.GAME_RULE`): a `DeferredRegister` entry. One caller (`EasierRecipes.RULE`); its 5 use sites in 4 files read `.get()` at use time; `ServerEventHooks.onGameRuleChange` takes the `Supplier` |
| `CONTENT.addToCreativeTab` / `addTooltipProvider` / `modifyDefaultComponents` | `BuildCreativeModeTabContentsEvent` / tooltips *open, A3a* (NeoForge may render `TooltipProvider` components itself) / `ModifyDefaultComponentsEvent` |
| `DATA.registerServerReloadListener` / `registerCommands` / `modifyLootTables` | `AddServerReloadListenersEvent` / `RegisterCommandsEvent` / `LootTableLoadEvent` (`getTable()` + pool add) |
| `NETWORK` | `RegisterPayloadHandlersEvent` registrar (version "1"; handlers run on the main thread by default) / `PacketDistributor.sendToPlayer` |
| `PLAYER_DATA.create` | `AttachmentType.builder(() -> empty).serialize(codec).copyOnDeath().sync((holder, to) -> holder == to, streamCodec)` (owner only, as Fabric's `targetOnly()`) in a `DeferredRegister` for `NeoForgeRegistries.ATTACHMENT_TYPES`; same ids |
| `MENUS.menuType` / `open` | `new MenuType<>(factory, FeatureFlags.DEFAULT_FLAGS)` (NeoForge makes it accessible) or `IMenuTypeExtension.create`; `ServerPlayer.openMenu` |
| `SERVER_EVENTS` | `PlayerEvent.PlayerLoggedInEvent` / `LoggedOutEvent`, `ServerTickEvent.Post`, data-pack reload end *open, A3a* (`OnDatapackSyncEvent` fires per player on join too; Fabric's `END_DATA_PACK_RELOAD` does not), `GameRuleChangedEvent.runIfMatching` |
| `ClientServices.NETWORK` | `RegisterClientPayloadHandlersEvent` / `ClientPacketDistributor.sendToServer` |
| `ClientServices.EVENTS` | client tick, `ClientPlayerNetworkEvent`, `AttackEntityEvent`, `ScreenEvent.Init.Post` / `ScreenEvent.Render.Post`, `ExtractLevelRenderStateEvent` for Voided's pre-world draw |
| `ClientServices.RENDER` | `AddClientReloadListenersEvent`, `RegisterMenuScreensEvent`, `EntityRenderersEvent.RegisterRenderers`, `RegisterPictureInPictureRenderersEvent`, standalone models (`StandaloneModelKey`, `SimpleUnbakedStandaloneModel`, `ModelEvent`) |
| Recipe condition (`ConfigFlagCondition`) | an `ICondition` with a `MapCodec`, registered in `NeoForgeRegistries.Keys.CONDITION_CODECS`; each `blank_trim_template*.json` gets a `neoforge:conditions` key next to `fabric:load_conditions` |
| Item model wrappers (`client/model`, Fabric glue, not a service) | NeoForge glue: `RegisterItemModelsEvent` (custom item model types) or `ModelEvent.ModifyBakingResult`, *open, A3b*. The pestle is a service method (`registerExtraBlockModel`), the wrappers are not |
Each A3 slice spec re-checks the exact signatures with javap; this table names the routes, not every method.
Menus: both menus carry no opening data, so plain `MenuType` + `openMenu(provider)` is enough.

## Alternatives considered
- Architectury: players would need an extra library mod installed (user, 2026-12-21: template split instead).
- NeoForge implementations registering directly at call time: registries and payload registrars exist only inside
  their events, so calls become listeners instead.
- Global loot modifiers instead of `LootTableLoadEvent`: GLMs add items after a roll, not pools, so odds and
  datapack overrides of our nested tables would differ from Fabric. Rejected.

## Risks
- Event timing: a queued call replayed in the wrong event (e.g. creative tab before items exist) fails at startup;
  the server smoke tests start the game, so this shows in A3a.
- Two different GameTest APIs: Fabric's GameTests (12.7K lines) do not run on NeoForge. NeoForge gets a small
  smoke suite (parent plan's list) registered with `RegisterGameTestsEvent`, plus a shared JUnit suite already in
  `fabric/` for pure logic. Behaviour parity beyond the smoke list rests on the shared code.
- Item model wrappers and Voided/shader passes depend on render hooks that differ most between loaders: A3b/A3d,
  checked by side-by-side screenshots of `VanillaMatchClientGameTest`'s scenes.
- The `GameRule` hook change touches `common` and Fabric (A3a), so Fabric's GameTests re-run there.
- Mixins: `trimsgalore.mixins.json` / `.client.mixins.json` declared as `[[mixins]]` in `neoforge.mods.toml` (the client
  config lists its mixins under `"client"`, so a server skips them).
- A service called after its event already fired (e.g. a late `addListener`) silently does nothing: the smoke tests
  assert each registered thing exists. Client services must never load on a dedicated server: the `gameTestServer`
  run is a dedicated server, so it catches that.
- Access transformer: the smoke tests exercise one mixin and one AT'd field (the grindstone shard grant reads
  `GrindstoneMenu.repairSlots`).

## Implementation Plan
Every slice: `./gradlew build` green for both loaders; Fabric JUnit/GameTest counts unchanged unless the slice says.
- **A3a NeoForge build and server side** (medium-big). `neoforge/` subproject (ModDevGradle, `version = 26.3.0.119`,
  AT from `common`, `commonJava` + `commonResources` as the template's `multiloader-loader.gradle`, runs `client`,
  `server`, `gameTestServer` with `neoforge.enabledGameTestNamespaces=trimsgalore`), `neoforge.mods.toml` (mixins,
  dependencies), `@Mod` entrypoint calling `TrimsGalore.init()`, the 8 server services (queue-and-replay),
  `ConfigFlagCondition` twin + `neoforge:conditions` keys, the `GameRule` hook change, jar name
  `trimsgalore-neoforge-<version>.jar` (Fabric jar renamed `trimsgalore-fabric-...` per parent plan). Smoke GameTests
  (server): registration, a mortar craft, smithing a dust trim, a payload codec round trip, knowledge and journal
  attachments set/get and survive death, loot pools added, the recipe condition, coal's default component, a menu
  opens, the easier-recipes rule exists, a grindstone strip grants shards (mixin + AT), the join-time config sync
  is sent. Smoke tests cover the NeoForge glue; game logic stays covered by JUnit and Fabric's GameTests (shared code).
  Build wiring: copy the `commonJava`/`commonResources` wiring from `fabric/build.gradle` (no shared Gradle plugin
  yet); NeoForge version in `gradle.properties` `neoforge_version=26.3.0.119`. Checkpoint inside the slice: the
  subproject builds and `runServer` starts before the services land.
- **A3b NeoForge client** (medium-big). The client entrypoint, 3 client services, item model wrappers and the pestle
  standalone model, a NeoForge copy of `ClientEffectsCommand` (`RegisterClientCommandsEvent`). Match check: Fabric's
  client GameTests cannot run on NeoForge, so the slice adds a dev-only command that builds the same scene on both
  loaders (armor stands with each style, icons, the station and tuner screens); screenshots from both loaders at the
  same window size go into the workbench artifact and the user compares them by eye. Iris absent here.
- **A3c Save carry-over** (medium). Fabric stores attachments under its own player-NBT key, NeoForge under its own.
  A pure `CompoundTag -> CompoundTag` migration in `common` (JUnit-tested in `fabric/src/test` with fixtures of both
  layouts): when the own loader's key lacks `trimsgalore:journal` / `trimsgalore:knowledge` and the other's has it,
  copy it over and remove it from the other's key (so a later switch back cannot resurrect stale data); if both
  have it, the own loader's wins. Each loader calls it where player data is read (a hook or a minimal mixin, chosen
  in the spec from both jars). Touches Fabric on purpose.
- **A3d Shader packs on NeoForge** (medium). Iris for NeoForge (availability for 26.3 checked in the spec):
  `IrisCompat` (reflection, v0 API), Voided's pre-world star pass (`ExtractLevelRenderStateEvent` as the
  `END_EXTRACTION` window, unverified), the glow passes. One client run with Iris + Complementary (`-Pshaders` picks
  NeoForge jars), screenshots compared by the user as in A3b. Anything that does not match ships off on NeoForge
  (the existing `IrisCompat` check returns "no shader pack" there), recorded in `architecture.md` and the release notes.
- Then **A4** release `0.2.0+26.3` for both loaders (parent plan), including the jar renames
  (`trimsgalore-<loader>-X.Y.Z+<mc>.jar`, `workflow.md` release rows). A4 needs A3a-A3c; A3d may follow in a patch.
Ordering: A3b and A3c in parallel once A3a merges; A3d after A3b.
This section is an outline: each slice gets its own spec (exact files, decisions marked *open* above, test cases),
sized and reviewed before dispatch.
