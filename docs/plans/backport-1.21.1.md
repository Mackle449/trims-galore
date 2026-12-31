# Backport to 1.21.1 (NeoForge + Fabric): audit and slices

Parent plan: [multiloader-backports.md](multiloader-backports.md) (Phase B). Status: B0 audit + B0s rendering spikes, 2026-12-23.
Base: #206 (26.3). Goal: full parity on both loaders.

Every 1.21.1 name below was seen in the decompiled 1.21.1 / NeoForge 21.1.268 / Fabric API 0.116.19+1.21.1 / compat mod
jars, unless marked **UNCHECKED**. The three rendering unknowns (S1 to S3) were drawn in game on both loaders: all work, see
3.2, 3.6, 3.7 and the shots in `docs/images/port-b0s/`. Effort: *same* (compiles or nearly), *rename*
(mechanical), *rewrite* (new code).

**Short answer.** Game rules, pricing, palettes, masks and shading carry over. Data and recipes are mechanical. The draw
layer and about 20 GUI files are rewritten, and mostly get simpler (immediate drawing, no picture-in-picture, no submit
order). All 36 vanilla armor trim textures, 14 material palettes, the grey base palette, 4 item trim textures and the 16
end portal colors are pixel-identical in both versions, so our textures come out identical too.

## 1. Toolchain

| Piece | 26.3 now | 1.21.1 | Note |
|---|---|---|---|
| Java toolchain, `release` | 25 | **21** | only JDK 25 is installed on this machine; install a 21 or let Gradle download it |
| Fabric plugin | `net.fabricmc.fabric-loom` 1.19.7 | `net.fabricmc.fabric-loom-remap` 1.19.7 | 1.21.1 is obfuscated, so jars are remapped |
| Fabric deps | `implementation` | `modImplementation`, `modCompileOnly`, `modRuntimeOnly` | every mod dependency, compat mods included |
| Loader / Fabric API | 0.20.1 / 0.165.2 | 0.20.1 / 0.116.19+1.21.1 | |
| NeoForm / NeoForge | 26.3-2 / 26.3.0.119 | 1.21.1-20240808.144430 / 21.1.268 | |
| Mixin / MixinExtras | 0.8.7 / 0.5.5 | same | configs: `compatibilityLevel` JAVA_25 -> JAVA_21 |
| Access widener / AT | 6 entries | 2 to 5 (see 2) | AW stays in `named`; Loom rewrites it to intermediary in the jar (seen) |

**Mappings: Mojang's official names on all three projects** (`mappings loom.officialMojangMappings()` on Fabric; NeoForm
and NeoForge use them already). Why: one source tree for both loaders, the same names as `main`, so features port by diff.

**Proof** (throwaway project outside the repo, versions above, Gradle 9.8.2 and ModDevGradle 2.0.151 as now, Temurin
21.0.13.1). Laid out like ours, with AT + AW and two mixins in `common`.
- `./gradlew build`: BUILD SUCCESSFUL, both jars built, class version 65. In the Fabric jar the mixin targets are remapped
  in place (`class_970`, `method_17157`); no refmap needed.
- Headless game on both loaders: one shared GameTest class, checking the server mixin, passed 1 of 1 on each.
- JUnit on Fabric with Minecraft bootstrapped: 1 of 1 passed.
- Not run: a client on either loader, or the built jars outside the dev setup.

## 2. API table

Counts are files in `common/src/main` (222 files, 31.6K lines; 48 files / 5.5K lines import no Minecraft code at all). Of
280 distinct Minecraft/Blaze3D imports, 180 exist unchanged, 17 moved package, 83 are gone (mostly rendering).

| Area | We use (files) | 1.21.1 | Effort | Risk |
|---|---|---|---|---|
| Ids, trim classes | `Identifier` (76), `equipment.trim.*` (~25) | `ResourceLocation`, `world.item.armortrim.*` | rename | low |
| Items, blocks, components | registries, `DataComponentType` | same system; `Item.Properties` needs no id | same | low |
| Trim material | `paletteId()` (12) | `assetName()` (a bare string), `ingredient()` (**one** item), `itemModelIndex()`, `overrideArmorMaterials()` | rewrite, small | medium: see note 1 |
| Trim pattern | `assetId`; item from recipe | adds `templateItem()` | same, simpler | low |
| Armor slot and material | `Equippable`, equipment assets (2+4) | `ArmorItem.getEquipmentSlot()/getMaterial()`, `ArmorMaterial.layers()` | rewrite, small | items that aren't `ArmorItem` can't show vanilla trims here |
| Player data | Fabric attachments + sync; NeoForge `AttachmentType.sync` | both exist: `AttachmentRegistry.Builder.syncWith`, `AttachmentType.Builder.sync(StreamCodec)` | same | see note 2 |
| Networking | `CustomPacketPayload` (13), `StreamCodec` (31) | same; Fabric `PayloadTypeRegistry.playC2S/playS2C`, NeoForge `RegisterPayloadHandlersEvent`, `PacketDistributor` | rename in loader code | low |
| Our 3 smithing recipes | `SimpleSmithingRecipe`, `CommonInfo`, `PlacementInfo`, displays | `SmithingRecipe`: `isTemplate/Base/AdditionIngredient`, `matches`, `assemble(input, provider)`, `getResultItem`; `RecipeSerializer` is an interface (`codec`, `streamCodec`). Copy recipe: `CustomRecipe(CraftingBookCategory)` | rewrite, small | low |
| Vanilla trim smithing | mixin on `applyTrim` | mixin on `SmithingTrimRecipe.assemble` | rewrite, small | low |
| Loot | loot.v3; `LootTableLoadEvent` | Fabric loot.v3 `MODIFY` and `LootTableSource` exist; NeoForge event has `getTable/getRegistries`. Our loot function: `getType()` returns `LootItemFunctionType` | same | low; all 29 chest tables we target exist |
| Menus, commands | `ExtendedMenuType/Provider`; `LEVEL_GAMEMASTERS` (2) | Fabric `ExtendedScreenHandlerType/Factory`, NeoForge `IMenuTypeExtension`; `source.hasPermission(2)` | rename | low |
| Grindstone | 3 mixins, `$2`, `$3`, `$4` | same methods, same inner class numbers; NeoForge returns early from `onTake` through `onGrindstoneTake` | same | low |
| Game rule | `GameRule` registry (3) | `GameRules.register` with `BooleanValue.create(default, onChange)`; Fabric `GameRuleFactory/Registry`; public on NeoForge | rewrite, small | low; values are no longer registry objects |
| Reload listeners | `ResourceLoader`; `Add*ReloadListenersEvent` | `ResourceManagerHelper` + `IdentifiableResourceReloadListener`; `AddReloadListenerEvent`, `RegisterClientReloadListenersEvent` | rename | low |
| Advancements | 7 triggers, trim predicate | `advancements.critereon.SimpleCriterionTrigger`; `ItemSubPredicate.Type`, `SingleComponentItemPredicate` | rename | low |
| Our item tooltips | component tooltip events | no such event: Fabric `ItemTooltipCallback`, NeoForge `ItemTooltipEvent` | rewrite, small | our lines must be inserted where they sit now, not appended |
| Data registry, recipe condition | trim styles; `trimsgalore:config_flag` | `DynamicRegistries`, `DataPackRegistryEvent.NewRegistry`; `ResourceCondition(Type)`, `ICondition` | rename | low |
| Worn armor; item icons | `EquipmentLayerRenderer` mixin; model wrappers (4+4) | `HumanoidArmorLayer` (3.1); `ItemRenderer.render` (3.2) | rewrite | medium; **high** |
| Mortar block entity | `ValueInput/Output`; extract/submit renderer | `loadAdditional/saveAdditional(CompoundTag, Provider)`; `BlockEntityRenderer.render(be, tick, pose, buffers, light, overlay)` | rewrite, small | low |
| Screens | `GuiGraphicsExtractor` (12), `MouseButtonEvent`/`KeyEvent` (5) | `GuiGraphics`; `mouseClicked(x, y, button)`, `keyPressed(key, scan, mods)` | rewrite, mechanical | medium: size (9K lines) |
| GUI items and 3D | picture-in-picture (3) | draw through `GuiGraphics.pose()`; `InventoryScreen.renderEntityInInventory` | rewrite, simpler | medium |
| Textures | `NativeImage.getPixel` ARGB (14) | `getPixelRGBA/setPixelRGBA`, which are **ABGR** | rename + swap | medium: silent red/blue swap; put it in one helper (`PixelImage`) |
| Particles, sounds | `ItemParticleOption`, dust | `ItemParticleOption(type, ItemStack)`; `DustColorTransitionOptions(Vector3f, Vector3f, scale)` | rename | low; all `SoundEvents` and the 6 vanilla sound files we name exist |
| Shaders, Iris | pipelines (11); reflection on `IrisApi` | `RenderType.create` + `CompositeState`, `ShaderInstance` (3.6); 3.7 | rewrite | **high** |

**Note 1, materials.** A material names one ingredient item. Coal keeps charcoal through a small mixin on
`TrimMaterials.getFromIngredient`. `coal.json` becomes `asset_name`, `ingredient`, `item_model_index`, `description`.
`asset_name` has no namespace: the palette file comes from the `permutations` map of the merged
`atlases/armor_trims.json`, so modded palettes must be looked up there. Our saved palette ids (`minecraft:trim/gold`) stay
the same on every version; only the id-to-file step changes, to `textures/trims/color_palettes/<name>.png`.

**Note 2, moving a world between loaders.** Two things differ from 26.3:
- NeoForge stores a codec attachment as the bare value here, not `{v: value}`. `SaveLayout.NEOFORGE` is unwrapped.
- In singleplayer the host's data comes from `level.dat` through `PlayerList.load`, which skips `PlayerDataStorage`. And
  `PlayerDataStorage.load(Player)` loads the entity *before* it returns. So the current hook would silently do nothing.
  Hook `Entity.load(CompoundTag)` at HEAD for `ServerPlayer` instead.

**Mixins after the port**: worn armor, item icon, damage event (`LivingEntity.handleDamageEvent`, same name), smithing,
trim ingredient, 3 grindstone, player data. AT/AW: `GrindstoneMenu.repairSlots`, `ModelPart.Cube.polygons` (private; the
Voided mesh needs it), `RenderType.create`, `GameRules` for Fabric only if its API isn't used.

### Data files (93 JSON files under `data/`)

| What | Change |
|---|---|
| Recipe ingredients (28 files) | `"minecraft:x"` -> `{"item": "minecraft:x"}`, `"#tag"` -> `{"tag": "tag"}` |
| Loot (6) | entry `"modifier": {"type": ...}` -> `"functions": [{"function": ...}]` |
| `root.json` advancement | `background` is a full texture path: `minecraft:textures/block/deepslate.png` |
| `copy.json` advancement | `recipe_crafted` takes one `recipe_id`, not a `recipes` list |
| `assets/*/items` (9) | gone; the item uses `models/item/<id>.json`. Three block items need one; the mortar's is a composite of two block models, so write one merged model |

Everything else keeps its format (minus section 4). Convert by script; a GameTest must check that every file loaded.

## 3. Rendering

1.21.1 draws at once into a `MultiBufferSource` instead of submitting for later. Types without their own buffer share one,
and are drawn in the order asked for. Types with a fixed buffer (item sheets, glints) are drawn **after** them. "Exact"
below means our pixels are the same; the light on them is 1.21.1's own, as on vanilla trims there.

### 3.1 Worn trims
- **Path**: `HumanoidArmorLayer.renderArmorPiece` -> `renderTrim(material, pose, buffers, light, trim, model, inner)`,
  which reads the `armor_trims` atlas. **Hook**: `@WrapOperation` on the `renderTrim` call in `renderArmorPiece`: entity
  and stack are in scope there, so no render state is needed. Draw with `model.renderToBuffer` and
  `RenderType.armorCutoutNoCull(ourTexture)`. NeoForge passes a `Model` instead of the layer's armor model type, and gives
  `renderArmorPiece` a second overload with 6 more floats: the common mixin needs one target per loader.
- **Carries over**: `CustomTrimTextureCache`, `TrimBase`, `TrimPixelMapper`, `LruCache`, blend math. Texture paths change
  (`trims/models/armor/<pattern>[_leggings]`), and `trim_overrides` becomes `overrideArmorMaterials`.
- **Match**: exact. Mods that draw armor themselves (Fabric `ArmorRenderer`) skip this layer, as vanilla trims do.

### 3.2 Item icons
- **Path**: vanilla swaps the whole model by the `trim_type` predicate (`ItemOverrides`), then `ItemRenderer.render` draws
  one quad list in one render type. No quad can carry its own texture or light, so our quad approach does not fit.
- **Hook (one common mixin, both loaders)**: in `ItemRenderer.render`, just before its `popPose`, draw our extruded quads
  with our own render types; the pose is already right for GUI, hand, ground and frames. Keep the untrimmed base model by
  making `trim_type` (a private `ItemProperties` entry: access entry or mixin) report "none" for trims we draw. This
  replaces the Fabric wrappers and the NeoForge bake mixin.
- **Carries over**: `ItemTrimGeometry`, the cache, `DustIconMapper`. Rewritten: `ItemTrimQuads/Layers`.
- **Spike S1: works**, both loaders; plain, Sodium, Iris without and with a pack; GUI, hand and frame. In GUIs an opaque
  trim is pixel-identical to vanilla's, and alpha 128 blends to within 1/255. Shots: `s1_*.png`.
- **Flush order**: `if (buffers instanceof BufferSource b) b.endBatch(ItemBlockRenderTypes.getRenderType(stack, true))`,
  then our quads. Without it the base (a fixed buffer) draws last and the trim is **gone**, not just badly blended.
  In the world Iris swaps in its own source, where `endBatch(type)` does nothing; its order was right anyway.
- **Render type**: `RenderType.entityTranslucentCull(ourTexture)`, the same state as the base sheet, on the same plane. No
  layering: it scales the view, which shifts GUI icons.
- **Enchanted**: don't use `getFoilBufferDirect`. The glint is placed by UV, so our 0 to 1 UVs make its pattern far too
  fine, over the whole icon. Request `RenderType.glint()` first and draw the same quads into it with the base sprite's
  atlas UVs (`model.getParticleIcon()`), then draw the trim. Same strength and scale as vanilla, only shifted.
- **Seen by players**: enchanted trimmed icons shine more than on 26.3. 1.21.1 draws the glint once per layer, for vanilla's
  own trims too, so ours follow vanilla.
- **Quads**: `FaceBakery` over a stand-in sprite must override `uvShrinkRatio()` to 0, or the UVs come out wrong.
- **Trap**: Indigo and Sodium cancel `render` before our hook for Fabric Renderer API models (read in the code, not tried).
  Vanilla armor is not one. Glowing-outline entities, dropped items: not tried.

### 3.3 Dust icon
- Same mixin: for our dust, skip `renderModelLists` and draw our recolored `item/redstone`. **Match**: exact; same flush
  and glint rules as 3.2.

### 3.4 Styles

| Style | How it draws now | 1.21.1 | Match |
|---|---|---|---|
| Pulsing, Magmatic, Slime | swaps the texture, repainted in place | same, `DynamicTexture.upload` | exact |
| Twinkling | extra translucent pass | `entityTranslucent` state + `VIEW_OFFSET_Z_LAYERING`, both exist | exact |
| Echoing | blooms from hits; needs player state | same pass; read the entity directly | exact |
| Gateway (animated texture) | portal texture, light 11 | same texture (identical), packed light argument | exact |
| Voided | patched end portal shader | 3.6, 3.7 | exact without a pack, same look under one |

All shading and timing code is untouched.

### 3.5 Glow
- Without a pack: full light (15/15) as an argument, for armor and icons. **Match**: exact.
- With a pack: vanilla's `rendertype_eyes` shader with `LIGHTNING_TRANSPARENCY` (source alpha, one), which is the blend
  our pipeline copies. Iris swaps that shader for the pack's spider-eyes program without being asked. No API call needed.

### 3.6 Voided without a shader pack
- **Path**: own `RenderType` whose shader is a `ShaderInstance` we build. Its constructor takes a `ResourceProvider`, so
  we hand it one that returns the patched source and a JSON listing `Sampler2`: no pipeline cache, no loader event.
  Vanilla binds texture slots 0 to 11 to `SamplerN` by itself. The mesh comes from `ModelPart.visit`, as now.
- **Spike S2: works**, both loaders, with and without Sodium or a pack-less Iris: worn, GUI, hand and frame.
  Average colors are within 1/255 of 26.3 on helmet and torso (`s2_voided_worn_*.png`).
- **Patch**: four changes. The loop bound is `EndPortalLayers` (was `PORTAL_LAYERS`). `in vec3 Position;` has no
  `layout(...)`. `uniform float GameTime;` is declared *after* `Sampler1`, so put our functions where `COLORS` was and
  replace `GameTime` only below that. `offscreenVertex` needs `#version 150` and a plain quad (no `gl_VertexIndex`).
- **ShaderInstance**: its `ResourceProvider` returns our three files and passes the rest on. A shader reload closes it:
  rebuild when `GameRenderer.getRendertypeEndPortalShader()` returns a new instance (tried with a resource reload).
- **Render type**: `POSITION_TEX` quads, `NO_TRANSPARENCY`, the two portal textures plus our strip as slot 2. Layering is
  vanilla's view scale at strength 2 worn, 1 for items in the world, none in GUIs. Icons use 3.2's hook and flush, plus
  `endBatch(RenderType.glint())` before our quads: else a GUI icon's glint lands on the stars, which 26.3 keeps clean.
- **Mesh**: humanoid armor models have no root part: walk head, hat, body, arms and legs, and skip parts that are not
  `visible` (`visit` ignores it). Baby scaling is applied outside the parts, so add it (read in the code, not tried).

### 3.7 Shader-pack passes
- Iris 1.8.14's `IrisApi` has `isShaderPackInUse` and `isRenderingShadowPass`, but **no `assignPipeline`**. Instead it
  replaces vanilla's shader getters while drawing the world, and skips any shader it doesn't know (unless the player
  turned on "allow unknown shaders"). So our own shader draws nothing in the world, but still works in GUIs.
- `VoidedProjected` maps one to one by choosing the vanilla shader: material pass = `getPositionTexShader` (Iris
  TEXTURED), clear pass = `getRendertypeArmorEntityGlintShader` (GLINT -> armor glint), color pass = eyes (3.5).
- The offscreen star pass uses our own shader, so it must run before the world is drawn: at the head of
  `GameRenderer.render` (common mixin, or NeoForge `RenderFrameEvent.Pre`). Stars then lag one frame (should not be
  visible).
- **Spike S3: works**, both loaders, Iris 1.8.14-beta.1 + Complementary Reimagined r5.10. The logged draw order was
  material, clear, color every time: worn, frames, and four stands of mixed armor, two of them enchanted. The look
  matches 26.3's (`s3_*.png`). No flush and no Iris call needed.
- **Why it holds**: Iris draws `NO_TRANSPARENCY` types first and the color pass (`LIGHTNING_TRANSPARENCY`) after them, so
  color is always last. Material before clear follows from the order we ask for the buffers, through Iris's graph: always
  request material, clear, color in that order, in one go. If a scene ever breaks it, the way out is giving the clear
  type a later kind, which needs Iris internals.
- **Render types**: material `POSITION_TEX`, layering 2; clear `POSITION_TEX`, 2.5; color `NEW_ENTITY`, 3, full bright.
  Items in the world: 1, 1.5, 2. All write color and depth. Skip all three in the shadow pass.
- **Star pass**: head of `GameRenderer.render`, then bind the main target again.
- **Iris without a pack** keeps vanilla's shaders: use 3.6, decided per draw by `isShaderPackInUse`. GUIs always use 3.6.
- **Not ours**: under the pack, vanilla's own trimmed icon in a frame lost its trim in both runs (the plain one on Fabric,
  the enchanted one on NeoForge). Ours never did.

### 3.8 Design, tuner and journal previews
- `InventoryScreen.renderEntityInInventory(g, x, y, scale, offset, pose, camera, entity)` draws a real client-side
  `ArmorStand`, as vanilla's smithing screen does. It has arm, leg, body and head pose setters, so Walk works.
- Rewritten: `PreviewViewer`, `PreviewStand`, `StationOutline` (all use render states). `getExtentsForGui` does not exist:
  measure the framing by drawing once into a `VertexConsumer` that only records bounds.
- `ScaledGuiItems` shrinks to a pose scale: items draw at screen resolution here. Voided's atlas special case goes too.
- GUI layering is by depth (items at z 150): push popups forward. **Match**: same layout; check framing by eye.

- **Trim item id** (B8): Iris gives a worn trim its own item id inside `renderTrim`, which our wrap skips, so under a
  pack our trims kept the armor's id and were shaded as it (diamond gloss, pale side faces; the "paler glow by day").
  `IrisCompat.asTrim` sets the unmapped id (-1), which is what 26.3's trims get.

## 4. Content that doesn't exist on 1.21.1

| Missing | Where we use it | Do |
|---|---|---|
| Resin (`minecraft:resin` material, `resin_brick`) | `pigment/resin.json`, `PreviewMaterials`, `RainbowPulse`, `DustTunerScreen` | drop the pigment file and the three list entries |
| Copper armor (4 items) | `loot_table/chests/trimmed_armor.json`, `ArmorSets`, `JournalScreen` | drop them; an unknown item makes the whole table fail to load. Copper *material* exists |

Present: all 18 patterns, the 10 other materials, every other item and block we name. Pale oak is absent and unused.

## 5. Java

**Zero** Java 22+ features. Checked by compiling with `javac --release 21`: common + Fabric main (241 files), Fabric
GameTests (49) and JUnit (93) all pass. NeoForge's 19 files: no language errors, API use **UNCHECKED**. For 1.20.1 (Java
17) later: `switch` patterns in 34 files, 88 `Math.clamp`, 30 `getFirst`/`getLast`-style calls, 1 file with record
patterns.

## 6. Compat mods on 1.21.1

| Mod | Loaders | What changes for us |
|---|---|---|
| JEI 19.76.1 | both | `IRecipeType` -> `RecipeType` (a class with `create`), `addCraftingStation` -> `addRecipeCatalyst`. Slot, text and arrow builders exist |
| REI 16.0.799 | both | `REICommonPlugin` -> `REIServerPlugin` (still the `rei_common` entrypoint); a `Display` has no `getSerializer`. Compiling also needs Cloth Config 15.0.166 and Architectury 13.0.12 |
| **EMI 1.1.24** | both | **new**: `EmiPlugin.register`, `BasicEmiRecipe` over the shared `ViewerRecipes` (which already holds all the logic). Its bridge to JEI plugins (`jemi`) is itself a JEI plugin, so without JEI players would see nothing |
| Jade 15.11 | both | `JadeUI.item` -> `IElementHelper.get().item`; the rest is the same |
| WTHIT 12.11, Mod Menu 11.0.5 | WTHIT **both** (ours is Fabric only), Mod Menu Fabric | same APIs; move the WTHIT plugin to `common` and add `waila_plugins.json` for NeoForge |
| LambDynamicLights 4.8.12 | both | same data format (`match`, `luminance`); our predicate type is registered as an `ItemSubPredicate`. In game: **UNCHECKED** |
| Iris 1.8.14-beta.1 + Sodium 0.8.15 | both | 3.7. The dev scene's Iris config calls work unchanged, and the NeoForge jar loads on 1.21.1 (both seen). Dev runs need help, see below |
| Shoulder Surfing Reloaded 5.2.0 | both | makes armor translucent; `IrisCompat` then orders our trims after it. Checked in game with Iris, shaders on and off. Armor seen through the faded player can vanish, plain armor too: not ours |

**Iris in dev runs (`-Pshaders`, B5).** Fabric: the Loader's dev remapper crashes on two Iris mixin selectors that have an
owner but no descriptor, so the build patches a local copy of the jar (`dropSelectorOwners` in `fabric/build.gradle`).
Loom also drops Iris's nested jars (antlr4-runtime, glsl-transformer, jcpp): they are added as `runtimeOnly`. NeoForge:
the build syncs both jars into `run/mods`; on the classpath Sodium's nested jar is not unpacked. Players are not affected.

**B7 (done).** EMI's plugin is `client/compat/emi` (Fabric `emi` entrypoint, `@EmiEntrypoint` on NeoForge). EMI copies JEI's
info pages, so the JEI plugin adds none when EMI is installed. The committed 26.3 REI shots in `docs/images/viewer-pages`
predate #215 (gem recipes still in them), so their Mortar tab has 11 pages where 1.21.1 has 6. Shots in `docs/images/port-b7/`.
EMI bakes its item list into vanilla's render types, which drops the dust icon: an item color provider (Fabric) and a
wrapped dust model (NeoForge) keep the dust unbatched (not a mixin: EMI warns about mixins into it). Checked in game:
LambDynamicLights lights the ground around a glow-trimmed stand (NeoForge).

### Armor and content mods (B8, `-Pcompat`, both loaders; shots `docs/images/port-b8/armor-mods.jpg`)

| Mod | Loaders | Result |
|---|---|---|
| More Armor Trims | both | works: its patterns take our dust, worn and as icons. Its patterns fill the journal's 27 knowledge squares, whose third row touches the line under it (same layout code as 26.3) |
| Armor Trim Item Fix | both | works: our dust trim stays on the icons. Vanilla trims beside **Trims Expanded**: both replace vanilla's armor item models and the upper pack wins, so Fabric shows the generic trim icon (`diamond_chestplate.json`: vanilla, armortrimitemfix, mr_trims_expanded), NeoForge the per-pattern one. Theirs: we ship no vanilla item model and leave vanilla trims' icons to vanilla |
| Trims Expanded | both | works: its materials blend into our dust |
| Immersive Armors | both | NeoForge: its armor shows worn trims, vanilla's and ours (styles and glow too). Fabric: it draws no worn trim on its armor, vanilla's or ours. Our icons show a trim layer where vanilla's show none |
| Animal Armor Trims | both | **gap**: horse armor shows vanilla trims, not our dust (our hook is the humanoid armor layer). No 26.3 build, so not parity work |
| Elytra Trims | both | works on Fabric (elytra icon trim). **NeoForge: crashes together with the Show Me Your Skin! port** (it looks up the Fabric mod's `nl.enjarai...ModConfig`; no frame of ours in the trace). Either alone loads |
| Show Me Your Skin! | both | loads; hiding armor was not exercised |
| ETF + EMF, ImmediatelyFast, Entity Culling, ModernFix, GeckoLib, FerriteCore | both | load, scene unchanged |
| Glowing Trims Mod, CIT Resewn | Fabric | load, scene unchanged (not tried under a shader pack) |
| Trimica, Trim Patcher, Too Many Trims | - | no 1.21.1 build on Modrinth |

## 7. Tests

| Suite | Carries over | How it runs |
|---|---|---|
| JUnit (93 files; 51 import Minecraft) | nearly all; renames, plus 1.21.1 fixtures for shader source, recipes, save layout | `./gradlew test`, `fabric-loader-junit` (proved) |
| Server GameTests (25 files) | logic yes; registration changes | Fabric: `fabric-gametest` entrypoint, `-Dfabric-api.gametest`. NeoForge: `gameTestServer` run (both proved) |
| NeoForge smoke tests (1 file) | yes | as above; can shrink if the shared tests run there |
| Client GameTests (24 files, 8.1K lines) | **no**: Fabric API for 1.21.1 has no client GameTest module | replace with `DevSceneCapture` shots (already loader-neutral, in `common`) compared by eye with 26.3's |

- **One suite for both loaders works**: a class in `common` with a `@GameTestGenerator` method returning `TestFunction`s
  (and an empty structure file of ours). Plain `@GameTest` methods don't: NeoForge files them under `minecraft` and
  filters them out.
- **Trap**: on NeoForge, zero tests found logs "No test functions were given!" and Gradle still reports BUILD SUCCESSFUL.
  The build must check that the log says `N GAME TESTS COMPLETE` with the expected N.

## 8. Slices

Changed from the outline: B1 is split (too big for one PR), client start-up moves into worn trims, styles join the slices
that draw them, and compat is its own slice. Files not ported yet are excluded in Gradle, and each slice removes its own
exclusions, so every PR builds. S, M, L compare the slices with each other.

| Slice | Content | Needs | Size |
|---|---|---|---|
| **B0s** Spikes | **done**: S1, S2, S3 all work on both loaders, so B6b goes ahead. Source: `.git/lean/kept/port-b0s/` | - | S |
| **B1a** Build + shared code | toolchain, 3 projects, Java 21, renames; everything outside `client/` compiles; JUnit for it | - | L |
| **B1b** Server on both loaders | server services, recipes, loot, data conversion, grindstone, save carry-over, shared GameTests. **Both loaders first start headless** | B1a | L |
| **B2** Client + worn trims | client entry points and services, texture cache (ABGR), palette lookup, worn mixin, texture-swap styles, scene capture, the `-Pshaders` dev run (6). **Both loaders first start in game** | B1b | M |
| **B3** Item icons, dust, mortar | 3.2, 3.3, mortar renderer, item models; a gem dust is an ordinary tuned dust there (no special path, no preset lookup) | B2 | M |
| **B4a** Tuner + config screens | shared widgets, `ScaledGuiItems`, `PreviewViewer`/`PreviewStand` | B2 | L |
| **B4b** Station + journal | both screens, outline, design editor; the journal's **Copy code / Paste code** buttons (#213; `DustCodes`, `ShareCode` and the server side are already ported) | B4a | L |
| **B5** Overlays and glow | Twinkling, Echoing, glow, glow under packs | B2; icon part B3 | M |
| **B6a** Voided, no pack | 3.6 | B3 | M |
| **B6b** Voided under packs | 3.7 | B6a, B5 | M |
| **B7** Compat | JEI, REI, EMI, Jade, WTHIT, Mod Menu, LambDynamicLights; armor-mod pass | B3, B4a | M |
| **B8** Release `+1.21.1` | full scene comparison on both loaders, release rows | all | S |

- **In parallel**: after B2: B3 and B4a. After B3: B5 and B6a (different folders). After B4a: B4b and B7.
- **Longest chain**: B1a, B1b, B2, B3, B6a, B6b, B8. **Gate for B2 to B6**: 26.3's scene shots on both loaders, side by
  side.

**B8 release readiness** (done; nothing published). Metadata: Minecraft exactly 1.21.1 (Fabric's `~1.21.1` also took
1.21.2-1.21.11); Fabric API `>=0.108.0` (was `*`); NeoForge `[21.1.197,)` (was `[21.1.268,)`). Attachment sync sets
both floors: 0.107.0 has no `AttachmentSyncPredicate`, 21.1.196 no `AttachmentType.Builder.sync`, and both servers die at
start. Both minimums pass all GameTests (NeoForge `-Pneoforge_version=21.1.197`: 207; Fabric 205) and, with the built
jars, a production client joining a separate server (Loader 0.20.1, Java 21): knowledge synced, a dust, a drawn and a
Voided trim worn, tuner and station opened, no WARN or ERROR of ours in either log (`docs/images/release-1.21.1/join.jpg`).
Fabric API 0.108.0 declares `syncWith` for a `FriendlyByteBuf` codec, so the sources don't compile against it; the
shipped bytecode is the same, and its GameTests ran with a raw cast added for that run only. Both synced codecs are
`ByteBuf` codecs: keep it so, or raise the floor to 0.109.0. Release rows: `docs/claude/workflow.md`; text:
`release-1.21.1.md`.

### Not ported yet (excluded from the build)

Nothing: B7 and B6b removed the last lines, and B8 deleted `gradle/not-ported.gradle`. Left out for good: 26.3's
`LegacyGemDustStackMixin` (no 1.21.1 release, so no old gem dust exists).

Client GameTests have no module on 1.21.1.

After B6b (Voided under shader packs): shots in `docs/images/port-b6b/`. `onLevelExtractionEnd` is the start of
`GameRenderer.render` (Fabric `GameRendererMixin`, NeoForge `RenderFrameEvent.Pre`). The three passes are render types
over vanilla's shaders (`TrimOverlays.layered`); the two underlays are marked opaque for Iris's batching
(`IrisCompat.asOpaque`), else a type built with the constructor counts as transparent. The offscreen stars are drawn at
that hook with a second `ShaderInstance`; a look samples black until then, so no target is created mid-world. 1.21.1's
end portal shader has no fog to patch out.

Iris keeps the order of draws only inside a render group. Its hand pass has none, and an entity's one group turns two
trimmed items into a cycle (base, layer, base), so an item layer could be painted over by its base. `IrisCompat.inOrder`
gives each item's layers a group of their own (26.3 orders its item submits itself).

After B6a (Voided without a shader pack): JUnit 504; GameTests unchanged; shots in `docs/images/port-b6a/`. Vanilla's
end portal shader is read and patched at runtime (`VoidedPipeline`), rebuilt when the game reloads it. In a GUI preview
the worn mesh takes the armor's one step of view-offset layering: that step also moves the armor sideways a fraction of a
pixel, and without it the armor covered Voided on whole faces (the inventory's player). 8 Voided wearers cost about
0.2-0.4 ms a frame over plain trims (26.3: about 0.3). Armor that is not a `HumanoidModel` draws the plain trim.

After B5 (Twinkling, Echoing, glow): JUnit 466; GameTests unchanged; shots in `docs/images/port-b5/`. The worn overlays
and the shader-pack pass are render types over vanilla's (`TrimOverlays.layered`), so no access entry or invoker mixin.
`RainbowPulse` carries resin's ramp shape as numbers, so Pulsing draws 26.3's colors and the workbench fixture is
26.3's again (this supersedes the resin note below).
Iris batches entity draws and reorders them by render type, and only vanilla's trim sheet is kept after the armor. Our
per-texture trim types are marked the same way (`IrisCompat.asDecal`), or a pack paints some trims over (leggings did).

After B3 (item icons, dust icon, mortar): JUnit 440, GameTests Fabric 200, NeoForge 202; shots in
`docs/images/port-b3/`. One common mixin (`ItemRendererMixin`, spec 3.2) replaces the item model wrappers on both
loaders. No coal atlas source: 26.3 draws no icon layer for a vanilla coal trim either. Items drawn through the Fabric
Renderer API (non-vanilla models) and armor that is not an `ArmorItem` get no trim layer.

After B2: JUnit 370 pass (522 on the base; the rest is B3 to B7 code). GameTests: Fabric 195 shared, NeoForge 197
(195 + 2). Data is converted by `tools/convert-data-1.21.1.mjs <dir>...` (rerunnable after a merge from the base).
Without a resin material, generated Pulsing ramps that copied resin's shape on 26.3 (orange, gold) differ slightly
here; `workbench_timeline.json` is regenerated with `tools/pulse-fixtures.mjs <workbench> --no-resin`.

After B4a (tuner and config screens): JUnit 431. Its icons of dust stay plain redstone, and of armor untrimmed, until B3.

After the share codes (#213) and "no special dust" (#215) merge: JUnit 423, GameTests Fabric 200, NeoForge 202, the
same tests gone and added as on 26.3, less two: no release ever ran on 1.21.1, so no old gem dust exists here and the
`ItemStack` mixin for it (`LegacyGemDustStackMixin`) and its two GameTests are left out. `LegacyGemDust` stays for the
shared codecs. Excluded files already hold the merged 26.3 text, so B3, B4b, B5, B6 and B7 port that.

After B4b (station, journal, grindstone hint): JUnit 463. No copper armor on the journal's home page. TexelFaces reads cube faces
through three new access entries (`ModelPart$Cube.polygons`, `$Polygon`, `$Vertex`); B6's Voided mesh can use them.

## 9. Decisions for the user

1. **EMI pages.** It has no 26.3 build but does have one here, so a native plugin would be extra to parity.
   Recommendation: yes, in B7. It is small because `ViewerRecipes` already does the work.

Nothing else for now: no effect is dropped. S3 works, so Voided keeps its look under shader packs.

**Biggest risks**: (1) Screens: about 9K lines rewritten and checked by eye, since client GameTests don't exist here.
(2) Item icons: a new hook on everything that draws items; it works, but only vanilla armor was tried. (3) Voided under
shader packs: only Complementary was tried, and Iris offers no promise about the order of our first two passes.
