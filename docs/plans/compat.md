# Compatibility and similar mods (research notes, 2026-11-10)
Web research via Modrinth/GitHub; versions and download counts as of 2026-11-10, internals mostly unverified.
Use as a test list before release; re-check versions then.

## Similar mods (overlap)
- No mod found with: an in-game freeform trim designer, blended dust materials, or textured styles
  (magmatic/gateway/voided). Those look unoccupied.
- Glow/pulse is crowded: Glowing Trims Mod (Fabric, 26.3, ~653k), Glowing Trims (multi, ~15k), Glore (~213k),
  Pulse Trims (Fabric, 26.3, ~13k; presets + waveform editor; does nothing under Iris; ARR),
  Emissive Trims (resource pack, CC BY 4.0).
- Ectoluminescence (Fabric, 1.21.11): fade/twinkle/color-cycle trims via glow ink sac / echo shard; closest idea.
- Dynamic Trim (MIT, 1.21, ~4M): runtime trim rendering; dead, maybe useful reference code.
- Patterns/materials by data: More Armor Trims (~2.9M), Trims - Color Splash! (~52k), Trims Expanded, Too Many
  Trims, TaTe's Extra Trims. Recipe-side: Reimagined Trims, Naturally Trimmed, Better Smithing Table.

## Test against (why)
- Iris: ignores mod custom core shaders while a shader pack is loaded and asks mods for a fallback
  (github.com/IrisShaders/Iris docs/development/compatibility/core-shaders.md, docs/usage/limitations.md).
  Voided needs a non-custom-shader fallback under Iris. Vanilla end_portal under packs: undocumented (informal
  reports say packs replace it). Reactive's workaround: map its block to `minecraft:end_gateway` in pack
  block.properties (pack-dependent).
- Sodium: low risk (terrain), listed compatible by other trim mods. Indium: obsolete.
- Entity Texture Features / Entity Model Features: ETF does OptiFine-style emissive trims (`*_e.png`) and may
  replace trim layers; test with our runtime textures.
- ModernFix: broke Armor Trim Item Fix (`dynamic_resources`) and Pulse Trims (`faster_texture_stitching`);
  test our runtime textures/atlas with it.
- Armor Trim Item Fix (~1M, 26.3): per-trim item icons; overlaps our item quads.
- Trim Patcher (26.3): trims from any mod on all armor; same lookup paths.
- Show Me Your Skin! (~7.2M): hides armor/trims per piece; our trims must hide too.
- 3D Armor (~608k, 26.3), GeckoLib (~77M), I See My Armored Hand (~494k): other armor render paths / mixins.
- Elytra Armor Trims, Animal Armor Trims: trims on non-humanoid layers; don't assume humanoid armor.
- CIT Resewn (26.1): armor CIT on the equipment renderer; item model interplay.
- Figura / player-animator: replace the player model (unchecked).
- Recipe viewers: JEI (26.3), EMI (check 26.3), REI (unchecked): our special recipes (mortar, styling, stylish gem,
  designs) show nothing useful without plugin work; JEI Trim Hider exists because trim recipes flood JEI.
  2026-11-23 (user): plan JEI and similar recipe-viewer support down the line. Needs: categories for the Dust Tuner,
  station, mortar styling and grindstone shards; keep those recipes data-readable so a plugin (and the journal)
  can list them without duplicating logic.

## Shader packs (2026-11-28; Iris 1.11.7, Sodium 0.9.2, Complementary Reimagined r5.10, MC 26.3)
- Glow item: built, **look unverified** (`ShaderGlow`, see architecture.md). Two client runs failed to shoot it: a wrong
  Iris shadow program name (fixed), then the client closed 12 s into the test. Next: `./gradlew runClientGameTest
  -Pshaders` (screenshots in `build/run/clientGameTest/shader-screenshots/`), `ShaderGlow.STRENGTH` = 0.7 (user, 2026-11-28, from the screenshots).
- What Complementary treats as emissive on entities (from its sources): `emission` from IPBR entity/item ids, or
  LabPBR specular maps (pack setting); its "Glowing Armor Trims" option (off by default) covers only item ids
  `trim_<vanilla material>` (our trims report `trim_custom`). Bloom is whole-image, so brighter pixels bloom more.
  `gbuffers_spidereyes` writes unlit color^1.5 (boost only on endermen and wardens).
- Voided: **solid black** on armor under this pack (the vanilla `END_PORTAL` fallback shows no stars). Not fixed.

## APIs
- Fabric `ArmorRenderer` (fabric-rendering-v1) still the armor hook; check the 0.165.x changelog.
- No trim API beyond vanilla registries; Simple Trims (1.20.1) is stale.

## Compat plan: shaders and performance mods (user, 2026-11-28; unscheduled)
Goal: every style looks right (or degrades on purpose) with Iris shader packs and the common performance mods.
All integrations optional (compileOnly / soft checks); Fabric API stays the only required dependency.
1. Audit (read-only): every render path that needs a custom shader/pipeline (VoidedPipeline, the patched
   end_portal shader, any `RenderType.create` with a custom program) or a mixin target these mods replace
   (`EquipmentLayerRendererMixin` ordinals, item quads, GUI item rendering). Output: path -> risk -> fix.
2. Compat dev run: a separate Gradle run config (not the release build) with Sodium, Iris + one common pack
   (Complementary Reimagined or BSL), ModernFix (`dynamic_resources`, `faster_texture_stitching`), ImmediatelyFast,
   Entity Texture Features / Entity Model Features, Entity Culling, via `modLocalRuntime`.
3. Fixes:
   - Voided under a shader pack: detect via the Iris API (`isShaderPackInUse`) and draw a baked animated texture
     through the normal trim path (like the other styles). Close to the real look, not identical (the pack lights it).
     Under Complementary it currently draws solid black (see Shader packs); trailer: film Voided with shaders off.
   - Glow under shaders: done (#144; see Shader packs above): additive emissive pass under a pack, strength 0.7.
   - Whatever the matrix finds (ModernFix texture reloads, ImmediatelyFast batching of our item quads, ETF trim
     layer replacement).
4. One test pass: every style (incl. special, designs, glow) x each mod, side-by-side screenshots; record results
   in this file. Lunar Client is closed source: test only via player reports.
