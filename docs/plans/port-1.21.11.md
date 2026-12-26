# Port to Minecraft 1.21.11 (from 26.3)

Ordered 2026-12-24. Every feature must look as on 26.3. Done: builds, tests and servers run on both loaders (D1);
every look compared with 26.3 by screenshots (D2). Next: the user's by-hand checks.

## Versions
Minecraft exactly 1.21.11, Java 21, Mojang mappings (Fabric jar remapped to intermediary by Loom). NeoForm
1.21.11-20251209.172050, NeoForge `[21.11.42,)` (built on 21.11.48; booted a dedicated server on 21.11.42 and
21.11.48), Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Loom 1.20.2, ModDevGradle 2.0.151, Gradle 9.9.4.
Data pack format 94.1, resource pack format 75.0. JEI 27.55.0.122, REI, Jade, WTHIT, Mod Menu 17.0.1,
LambDynamicLights 4.9.1, Iris 1.10.8, Sodium 0.8.15.

## What changed (API -> what we did)
- Trim textures are the `armor_trims` atlas's paletted permutations, materials carry an asset name instead of a
  palette id -> `trim/PaletteIds` maps the two (saved palette ids are unchanged), `client/render/TrimAtlas` reads
  each texture's base palette from the atlas, coal is added to it (`assets/minecraft/atlases/armor_trims.json`).
  `client/render/Palette` replaces vanilla's 26.3 class.
- Item models: one render type per layer and no item transforms; `BakedQuad` is a record. NeoForge has no trim
  model of its own here -> `ItemModelBakeMixin` only wraps vanilla's.
- Render pipelines: the 1.21.11 builder; shaders are GLSL 330 and our source resolves its own `#moj_import`s.
  Two projection buffer classes -> `PerspectiveProjectionMixin` (world) and `HudProjectionMixin` (hand).
- Item icons: vanilla draws the base item from a fixed buffer after other render types, so a coplanar trim was
  painted over (found in the client shots: the tuner preview had no trim) -> our icon quads stand 0.02/16 off the
  base (`ItemTrimQuads.LIFT`; the Voided icon's front and back too, not its slab's sides).
- Dev captures mark the window inactive with `Minecraft.setWindowActive` (26.3's `Window` field is gone).
- GUI: `GuiGraphics`; screens draw their own tooltips; picture-in-picture renderers draw through the feature
  dispatcher.
- Recipes: `assemble(input, registries)`, no `CommonInfo`; trim material ingredients use `ProvidesTrimMaterial`.
- NeoForge 21.11: no tooltip appender API (our lines are inserted by `ItemTooltipEvent`, where 26.3 shows them),
  default components are a patch builder, synced registries come from `DataPackRegistryEvent`.
- Data: loot functions are `functions`/`function` (26.3: `modifier`/`type`) and `recipe_crafted` takes one
  `recipe_id`. 26.3's keys load without an error and do nothing, or fail only in the log.
- Java 22-25 features in our sources: 0 (nothing to remove).

## Excluded
- EMI: no 1.21.11 build; this line has no EMI plugin (nor does 26.3).
- Dev-only `-Pcompat` mods without a 1.21.11 build are commented out: Immersive Armors; on NeoForge also Trim
  Patcher and the glowing-trim mods.
- No pattern, material or item of ours is missing: 1.21.11 has all 11 trim materials and 18 patterns.

## Known gaps
- No effect falls back to the plain trim.
- With a shader pack, items in item frames are darker than on 26.3 (a held dust slightly), vanilla pixels too; framed
  diamond armor reads 156 red against 197. The pack is the same (Complementary r5.10); Iris is 1.10.8, 26.3 has 1.11.7.
- No armor mod we test with has a working 1.21.11 build: no `-Parmors`, and the quick check world has 10 checks
  instead of 12.
- The full check world still has its EMI check; this line has no EMI.
- Client GameTests compile but were not run (milestone runs only).

## Looks compared with 26.3 (D2)
Sheets: `docs/images/port-1.21.11/`. Without a pack every subject matches (under 1% of pixels over 8 of 255). Under the
pack a trim's mean color is within 1 of 26.3's; larger pixel counts are the pack's frame-to-frame noise (Fabric and
NeoForge 1.21.11 differ from each other by up to 3.5%) and the frame lighting above.
- Fixed: the tuner's and station's 3D preview was black wherever block 0,0,0 is unlit -> `PreviewStand` draws at full
  light, as 1.21.11's inventory does.
- Fixed: `-Pshaders` loaded no pack on Fabric (Iris's nested libraries are missing from the dev classpath) and crashed
  NeoForge (its Blaze3D validation is turned off in the run folder's config).

## Checked for changed behaviour
| Item | Result | How |
|---|---|---|
| `EquipmentLayerRendererMixin` (trim sprite = `Function.apply` 1, trim submit = `submitModel` 2) | changed | `javap` on both loaders' jars, client start |
| Armor trim palette textures | changed: atlas sprites | JUnit pixel tests, source |
| `LegacyGemDustStackMixin` (constructor takes `ItemLike`) | changed | JUnit |
| `GrindstoneResultSlotMixin` (Fabric leaves `this$0` as `field_16780`) | changed | JUnit, GameTests |
| `SmithingTrimRecipeMixin` (`applyTrim` takes registries) | changed | JUnit |
| Projection mixins | changed: two | source, client start |
| NeoForge `ItemModelBakeMixin` (`lambda$bakeModels$4`) | changed | `javap`, client start |
| Grindstone menu/input, player data, block entity schema, game rule fix, damage event, render type mixins | OK | GameTests, client start |
| Render pipelines and Voided shaders | changed | source, client start and log |
| Item model wrappers | changed | source, client start |
| Item icon draw order | changed: quads lifted | client shot, source, JUnit |
| Iris 1.10.8: no `assignPipelineShadow` | changed: main assignment only (nothing draws in the shadow pass) | `javap` on the Iris jar |
| Smithing | changed: recipe API | JUnit, GameTests |
| Grindstone | OK | GameTests |
| Loot tables | changed: keys | GameTests (3 failed before the fix) |
| Recipes, tags | OK | GameTests, no parse error in the logs; `trimmable_armor` and `trim_materials` exist |
| Advancements | changed: `recipe_id` | GameTest log |
| Item definitions, block states, models | OK: ordinary types | source, client start |
| Pack formats (data 94.1; playtest packs 94-121, check pack 94) | changed | `version.json`, GameTests |
| Patterns, materials, items | OK | every `minecraft:` item id we name is in 1.21.11 |
| Worlds from our 1.21.1 build | OK | `OldSaveGameTests` (1.21.1 fixtures) |

## Tests
JUnit 522 (26.3: 520, plus the icon lift and the preview light), Fabric GameTests 204 (204), NeoForge GameTests 13
(13). Changed tests, all because 1.21.11's API differs. Both servers start with the built jars with no WARN or ERROR
naming us. `-PsceneShots` reaches every scene on both loaders, with and without the shader pack.
- `BlendPaletteResolverTest`: materials carry asset names and per-armor overrides. 26.3's pattern-specific and
  texture-only overrides don't exist here; an override for another armor is checked instead.
- `ArmorTrimTexturesTest`: textures are ids; a `Ref` looks up colors, then the texture.
- `LegacyTrimFrames`, `VanillaResources`: the base palette comes from the atlas.
- Palette PNG paths (`DustIconsTest`, `PulseTimelineTest`, `GemLooks`, `PigmentGeneratorTest`).
- `GemDustPinTest`, `TunerStep2bTest`: an ingredient only decodes with the item registry.
- `KnowledgeTest` and GameTests: recipe, material and command API names.
- Client GameTests (pixel identity, blend trim) compare against the atlas sprites.
