# Port to Minecraft 26.2 (from 26.3)

Ordered 2026-12-25 (players asked), Fabric and NeoForge. Every feature must look as on 26.3. 26.2 is its own line.

## One jar or two
Two. With only the 26.2 versions in `gradle.properties` (commit 45578e1) the unchanged source does not compile:
the GPU API package, trim palettes, item quads, the pipeline cache, triggers and loot functions all differ.

## Versions
Minecraft exactly 26.2 (there is no 26.2.x), Java 25. NeoForm 26.2-2. NeoForge `[26.2.0.57,)`, built on
26.2.0.95. Fabric Loader 0.20.1, Fabric API `>=0.152.1` (first build for the 26.2 release), built on 0.161.2.
Data pack format 107.1, resource pack format 88.0. JEI 30.48.0.244, REI, Jade, WTHIT, Mod Menu 20.0.5,
LambDynamicLights 4.12.5, Iris 1.11.4 with Sodium 0.9.2, Complementary r5.10 (as on 26.3).
Each range end was checked: the built jar on a dedicated server (Fabric API 0.152.1 and 0.161.2, NeoForge
26.2.0.57 and 26.2.0.95; no WARN or ERROR naming us) and the GameTests on both floors.
Fabric API 0.145.x "+26.2" are snapshot builds and do not load on 26.2. On 0.152.1 the client GameTest sources
don't compile (a renamed test method), so that trial left them out; nothing else changes.

## What changed (API -> what we did)
- `com.mojang.renderpearl.api.*` is `com.mojang.blaze3d.*` on 26.2.
- Trim textures are the `armor_trims` atlas's paletted permutations and materials carry an asset name, not a palette
  id -> `trim/PaletteIds` maps the two (saved palette ids are unchanged), `client/render/TrimAtlas` reads each
  texture's base palette from the atlas, coal is added to it (`assets/minecraft/atlases/armor_trims.json`),
  `client/render/Palette` replaces vanilla's 26.3 class (taken from the 1.21.11 port).
- Render pipelines and shaders: the device precompiles from a `ShaderSource`; no `PipelineCache`; shaders are GLSL 330
  and our source resolves its own `#moj_import`s.
- Item layers: no glint render types on quads (26.2 draws foil in a second pass); quads are a list.
- JEI 30: no `setRecipeCategory` (dev scene only).
- Data: loot functions are `functions`/`function` (26.3: `modifier`/`type`) and `recipe_crafted` takes one
  `recipe_id`. 26.3's keys load without an error and do nothing, or fail only in the log.
- NeoForge: synced registries come from `DataPackRegistryEvent`.

## Checked for changed behaviour
| Item | Result | How |
|---|---|---|
| `EquipmentLayerRendererMixin` (trim sprite = `Function.apply` 1, trim submit = `submitModel` 2) | changed: the sprite wrap returns no sprite | `javap` on both loaders' jars |
| `ProjectionMatrixBufferMixin`, `LivingEntityDamageEventMixin`, `RenderTypeAccessor` | OK | `javap`, source |
| NeoForge `ItemModelBakeMixin` (`lambda$bakeModels$1`) | OK | `javap` |
| Server mixins (grindstone, smithing, player data, datafixers) | OK | GameTests |
| Armor trim palette textures | changed: atlas sprites | JUnit pixel tests, source |
| Voided shaders and pipelines | changed: compile path, GLSL syntax | jar diff, client |
| Item model wrappers, item draw order | OK | client |
| Iris 1.11.4 `assignPipeline` / `assignPipelineShadow` | OK: same signatures | `javap` |
| Smithing, grindstone | OK | GameTests |
| Loot tables | changed: keys | GameTests (3 failed before the fix) |
| Recipes, tags | OK | GameTests, no parse error in the logs |
| Advancements | changed: `recipe_id` | GameTest log |
| JSON keys 26.3 has and 26.2 doesn't | only the two changes above touch our files | key diff of both client jars |
| Pack formats (data 107.1; playtest packs 107-121, check pack 107) | changed | `version.json`, GameTests |
| Patterns, materials, items | OK: same 18 patterns and 11 materials, every `minecraft:` id we name exists | jar diff |
| Worlds from our 1.21.1 build | OK | `OldSaveGameTests` (1.21.1 fixtures) |
| Check world generator | 26.2 row added; 26.3 and 1.21.1 output byte for byte unchanged | diff of generated packs |

## Looks compared with 26.3
CLIENT_RESULTS

## Excluded and known gaps
- Nothing of ours is excluded: every optional mod glue compiles against a 26.2 build. EMI still has none.
- `-Pcompat` mods are re-pinned to their 26.2 builds, not run. More Armor Trims and Glowing Trims have no NeoForge
  build (as on 26.3).
- Client GameTests compile; not run (milestone runs only).
- Seen, not changed (26.3 too): our three block loot tables use `conditions`, which 26.3 ignores (`condition`), so on
  26.3 the blocks also drop when blown up. 26.2 reads them.
