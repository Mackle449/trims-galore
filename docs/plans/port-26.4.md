# Port to Minecraft 26.4 (from 26.3)

26.4 is the main line, 26.3 keeps its own; every feature must look as on 26.3. Done: ported, tests and servers run,
looks compared with 26.3 by screenshots. Next: the user's by-hand checks.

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
  (file diff; shots match).
- Item model wrappers: vanilla's item model classes unchanged (source diff).
- Iris 1.12.5 hooks: `assignPipeline`/`assignPipelineShadow` signatures as used (`javap`).
- Smithing, grindstone, loot: smithing trim recipe unchanged; grindstone only gained slot sections; loot and
  ingredient changes don't touch our paths (source diff, GameTests).
- Recipe, advancement and loot JSON: no parse error in the GameTest and server logs.
- Pack formats: data 129 (playtest packs 121-129, check pack 129) (`version.json`).
- Vanilla trim patterns and materials: none added (jar data diff).
- World upgrade from 26.3: items, mortars, journal, knowledge and `easier_recipes` equal what both loaders' 26.3
  builds wrote (`OldSaves`, GameTests on both loaders).

## Looks compared with 26.3
`-PsceneShots` runs: Fabric 26.3 and 26.4 without a shader pack and with Complementary, NeoForge 26.4 both ways; every
animated look at game ticks 600 and 613. Sheets: `docs/images/port-26.4/`.
- Same: Oozing, Pulsing, Twinkling, Magmatic and Gateway trim pixels (no pack), glow at night, drawn trims shown and
  hidden, icons, tuner, station, journal, config, mortar.
- Echoing: the idle echo differs on some frames. Its timing follows the entity id, which differs between worlds.
- Voided: same stars and brightness; single-pixel speckle without a pack, cause not found (end portal shaders and
  textures are the same in both jars).
- With the pack: vanilla item frames are brighter on 26.4 (identical without it, so Iris or r5.10.1); clouds and grain
  differ between any two runs.
- Fixed: with the 3D panel open, the tuner's and station's inventory slots stayed where they were before the GUI moved.

## Excluded and known gaps
- Nothing of ours is excluded: every optional mod glue compiles against a 26.4 build. EMI still has none.
- `-Pcompat` mods without a 26.4 build are commented out: armor-trim-item-fix, trim-patcher, immersive-armors
  (NeoForge also show-me-your-skin). The rest are re-pinned, not run.
- On 26.3 and 26.4 alike: with a shader pack, Voided stars smear into stripes at the screen edges while the view is
  wider than the FOV setting (flying, sprinting). `VoidedProjected` uses the setting, not the frame's FOV.
- Not in the shots: Echoing's triggered blooms and sounds, and motion beyond the two frames.
- Client GameTests compile but have not run on 26.4.
