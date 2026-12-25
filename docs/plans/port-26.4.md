# Port to Minecraft 26.4 (from 26.3)

26.4 is the main line, 26.3 keeps its own; every feature must look as on 26.3. This slice: ported, tests and servers
run. Next slice: compare every look with 26.3 by screenshots; then the user's by-hand checks.

## Versions
Built against 26.4.1. Fabric `>=26.4 <26.5`; NeoForge Minecraft `[26.4,26.5)`, NeoForge `[26.4.0.34-beta,)` (only
betas exist). Each range end was checked by booting the jar on a dedicated server: Fabric 26.4 and 26.4.1, NeoForge
26.4.0.34-beta and 26.4.1.5-beta. Gradle 9.9.4 (Loom 1.20). Data pack format 129. Complementary r5.10.1.

## What changed (API -> what we did)
- `DynamicTexture`/`AbstractTexture` gone (textures are `TextureHandle`s) -> our `client/render/DynamicTexture`,
  same size, format and sampler as vanilla's.
- GUI extract methods lost mouse and tick arguments -> read them from the graphics object and `DeltaTracker`.
  Inventory slots are widgets; `Slot` takes a section -> the tuner's ghost slots are a `SlotWidget` subclass.
- Pipelines and passes: `ENTITY_TRANSLUCENT`, `EYES`, `CELESTIAL` are built by parameter; render passes and compiled
  pipelines carry a `RenderPassLayout` -> Voided compiles through `RenderSystem.getPipelineBuilder()` for the
  color + depth layout (stars: color only).
- Menu screens and block entity renderers are client registries -> Fabric registers into them at init, NeoForge on
  `RegisterEvent`.
- Commands reject Brigadier's own argument types (runtime only) -> `IntegerArgument`; test function parsing uses
  `ParseBox`.
- New living entities start at a random yaw over 0-360 degrees (was 0-6.28; compiles either way, found in the shots)
  -> the dev scene's and client GameTests' armor stands set yaw 0. GUI previews already force their facing; the check
  worlds set `Rotation`.
- `renderLayers` returns `int` -> the `EquipmentLayerRendererMixin` descriptor (compiles either way).

## Checked for changed behaviour
- Mixin targets and ordinals: `renderLayers` body unchanged but for its return value; the other targets unchanged or
  signature-only (source diff; `ItemModelBakeMixin`'s lambda by `javap` on NeoForge's jar).
- Voided: end portal and position-texture shaders unchanged (jar diff). Vanilla moved fog in `entity`/`item` shaders
  and changed `sample_lightmap`; our passes use vanilla's, so they follow (jar diff).
- Shader pack: `gbuffers_spidereyes`, `composite5`, `final` of r5.10.1 equal r5.10's, so `VoidedPackColor` holds
  (file diff; not re-measured by shots).
- Item model wrappers: vanilla's item model classes unchanged (source diff).
- Iris 1.12.5 hooks: `assignPipeline`/`assignPipelineShadow` signatures as used (`javap`).
- Smithing, grindstone, loot: smithing trim recipe unchanged; grindstone only gained slot sections; loot and
  ingredient changes don't touch our paths (source diff, GameTests).
- Recipe, advancement and loot JSON: no parse error in the GameTest and server logs.
- Pack formats: data 129 (playtest packs 121-129, check pack 129) (`version.json`).
- Vanilla trim patterns and materials: none added (jar data diff).
- World upgrade from 26.3: items, mortars, journal, knowledge and `easier_recipes` equal what both loaders' 26.3
  builds wrote (`OldSaves`, GameTests on both loaders).

## Excluded and known gaps
- Nothing of ours is excluded: every optional mod glue compiles against a 26.4 build. EMI still has none.
- `-Pcompat` mods without a 26.4 build are commented out: armor-trim-item-fix, trim-patcher, immersive-armors
  (NeoForge also show-me-your-skin). The rest are re-pinned, not run.
- Looks are not yet compared with 26.3.
- Client GameTests compile but have not run on 26.4.
