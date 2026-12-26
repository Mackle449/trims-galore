# Backport to 1.20.1 (Forge + Fabric): audit and slices (C0)

Compared with the 1.21.1 line. Full parity on both loaders (user). `mc/1.20.1` branches from `mc/1.21.1`.
Checked against 1.20.1 sources/jars, a throwaway build, two production servers and a type-check of this branch's code
against 1.20.1. No client was run: everything about looks or client mixins is **UNCHECKED** until its slice.

Type-check (a lower bound; compat excluded): main **892 errors in 124 of 236 files**, shared GameTests 266 in 26 of 30,
JUnit 334 in 46 of 99 (527 `@Test`; test counts include cascades from main).

## 1. Toolchain

**Proof:** an empty mod in our three-project shape built both jars (class 61, Java 17), ran on a Forge 1.20.1-47.4.32
and a Fabric server (a server mixin and an AT/AW entry worked on both), ran a JUnit test with Minecraft bootstrapped
(Fabric) and one shared `@GameTestGenerator` test on both loaders ("1 GAME TESTS COMPLETE").

| Piece | Exact version / setting |
|---|---|
| Gradle / Java | 9.8.2 (wrapper as now); toolchain and `options.release` 17 (foojay 1.0.0 fetched Temurin 17.0.21) |
| Fabric | Loom 1.19.7, plugin id `net.fabricmc.fabric-loom-remap`; Loader 0.20.1; Fabric API 0.92.13+1.20.1 |
| `common`, `forge` | ModDevGradle **legacy** plugin `net.neoforged.moddev.legacyforge` 2.0.151; Forge 47.4.32; `common` uses `mcpVersion = '1.20.1'` (vanilla mode) |
| Why not ForgeGradle | MDG legacy supports Forge 1.17-1.20.1, keeps our `common` wiring and needed no extra plugin |
| Mappings | official Mojang everywhere (`loom.officialMojangMappings()`); jars are remapped to SRG (Forge) / intermediary (Fabric) |
| Mixins on Forge | `mixin { add sourceSets.main, '<refmap>'; config '<json>' }`, jar manifest `MixinConfigs`, AP `org.spongepowered:mixin:0.8.7:processor`, `"refmap"` in the JSON, `JAVA_17` |
| MixinExtras 0.5.5 | Forge: `jarJar mixinextras-forge` + `mixinextras-common` as compileOnly/AP; Fabric: bundled by the loader |
| Access | AT in `common` with **SRG** member names (`f_39560_ # repairSlots`), AW in `fabric`; `CommonModuleRulesTest` needs a name map to compare them |
| Traps | MDG `mod*` configurations are not transitive; publish the reobfuscated jar; no `pack.mcmeta` in our resources today (Forge wants one, format 15); `mods.toml` `loaderVersion="[47,)"` |

## 2. Data model (the hard part)

No item components: everything is `ItemStack` NBT.

**Recommendation:** store each component in the stack tag under its 1.21.1 id, encoded by the **same Codec** through
`NbtOps`. Shared records, codecs and logic stay; only access changes.

```java
public record StackData<T>(String key, Codec<T> codec) {      // TrimsGaloreComponents.TRIM = new StackData<>("trimsgalore:trim", ...)
  public T get(ItemStack s) {
    CompoundTag tag = s.getTag();                             // null on most stacks: the per-frame fast path
    Tag raw = tag == null ? null : tag.get(key);
    return raw == null ? null : DecodeCache.get(this, raw, RegistryView.current());  // LRU
  }
  public boolean has(ItemStack s) { return get(s) != null; }
  public void set(ItemStack s, T value) { /* encode with RegistryOps; s.getOrCreateTag().put(key, ...) */ }
  public void remove(ItemStack s) { s.removeTagKey(key); }    // also drops an emptied tag, so it stacks with plain items
}
```

| Component | Tag key `trimsgalore:` + | NBT form | Note |
|---|---|---|---|
| TRIM | `trim` | compound | Holder<TrimStyle/TrimPattern> need `RegistryOps` |
| DUST | `dust` | list of {material, weight} | codec already sorts, so equal mixes give equal NBT |
| STYLE | `style` | string or compound | |
| TUNED | `tuned` | compound | |
| DESIGN | `design` | {name?, cells: base64} | decode inflates and re-compresses: the reason to cache |

| Concern | 1.20.1 behaviour (seen) |
|---|---|
| Call sites | `.get/set/has/remove(TrimsGaloreComponents.X.get())` → `X.get(stack)`: main 82 in 33 files, GameTests 203 in 39. Vanilla `DataComponents`: main 17 in 12, tests 31 |
| Registry access | `TrimResolver.resolve(stack)` has none. `RegistryView.current()`: server thread → server's, else the client level's (set by client init, so `common` server code stays client-free). Cache key includes it |
| Cache | key = (StackData, sub-tag compared by value, registries); insert `raw.copy()` (tags are mutable); ~1024 entries, synchronized. Cost per hit = hash + equals of the sub-tag (timed below). Vanilla's `ArmorTrim.getTrim` itself parses every call |
| Equality, stacking | `isSameItemSameTags` = tag equality (+ Forge caps), type-strict (`1` ≠ `1b`); our codec writes are stable |
| Sync | the tag is sent with every stack (`shouldOverrideMultiplayerNbt` true) |
| Codec errors | DFU 6 `optionalFieldOf` **silently drops a bad value** (1.21.1 fails the decode). Port the reject tests; add a strict optional field where one depends on it. A failed decode = no trim, logged once, NBT left alone |
| Limits | stack NBT read quota 2 MiB, depth 512; custom payload 1 MiB to client, 32,767 bytes to server (designs are ≤ 4096 bytes packed; C1c asserts each serverbound payload's worst case) |
| Vanilla trim beside ours | vanilla's stays in `Trim` {material, pattern}; ours wins as now; dust smithing removes `Trim`, `SmithingTrimRecipeMixin` removes ours, grindstone both |
| `CUSTOM_DATA` preview mark | a plain key of our own |
| Default components (`LORE` on mortar, `ENCHANTMENT_GLINT_OVERRIDE`) | `appendHoverText`, `isFoil` overrides |
| `ITEM_NAME` on tuned dust | `getName(stack)` keyed on the tuned tag, for every tuned dust alike |

**Timed in C1a** (`StackDataPerfTest`, JDK 17, dev machine with other builds running, several runs):

| `get` on 1.20.1 | ns per call | Target 500 ns |
|---|---|---|
| Hit, largest design trim (2,486-char tag) | 425-860 | at or just over |
| Hit, dust trim, 2 materials | 700-1,100 | over |
| Hit, dust trim, 16 materials | 1,800-3,600 | over |
| Miss (first decode), largest design trim, 500 of them | 145,000-370,000 | - |
| Memo hit (C2, the worn renderer's per-tick memo), same three stacks | 9-25 | far under |

A hit walks the whole sub-tag twice (hash, then equals), so compounds in lists cost most. **C2:** the worn renderer
(`WornTrims.read`) keeps the last read per wearer and armor slot, keyed on the tag instance, for one client tick, so
`get` runs at most 20 times a second per piece instead of every frame; a change in place shows at most 50 ms late.

| Other data | Forge | Fabric |
|---|---|---|
| Journal, knowledge | `player.getPersistentData()` → `PlayerPersisted.<id>`: saved, and `ServerPlayer.restoreFrom` copies it on death and End return. No capability needed | data attachment API (0.92.13 has `persistent`, `copyOnDeath`) |
| Sync to client | our own packet on join and on change | same (this version has no attachment sync) |
| `SaveCarryOver` layouts | `ForgeData.PlayerPersisted` | `fabric:attachments` (bare value) |
| Mortar block entity | `load(CompoundTag)` / `saveAdditional(CompoundTag)` / `getUpdateTag()`; same `ContainerHelper` | same code |

## 3. API table

Effort: same / rename / rewrite. Both loaders unless noted.

| Area (files using it) | 1.20.1 equivalent | Effort | Risk |
|---|---|---|---|
| `ResourceLocation` factories (23) | constructors | rename | none |
| Registration (12) | Forge `DeferredRegister`; Fabric `Registry.register`; our `RegistrationHooks` stays | same (no component or sub-predicate registries) | low |
| Networking: 12 payload files, `StreamCodec` (33) | own `Payload` with `write(FriendlyByteBuf)`/reader. Forge `SimpleChannel`; Fabric `FabricPacket` + `ServerPlayNetworking`. Handlers must run on the main thread (Forge `enqueueWork`) | **rewrite** | medium |
| Recipes, smithing (9) | `Recipe<Container>`, `SmithingRecipe`; `getId()`, `assemble(Container, RegistryAccess)`; serializer `fromJson/fromNetwork/toNetwork`; no `RecipeHolder`, `SmithingRecipeInput`, `CraftingInput` | **rewrite** | medium |
| Recipe conditions | Forge `CraftingHelper.register(IConditionSerializer)`, key `conditions`; Fabric `ResourceConditions.register`, key `fabric:load_conditions` | rewrite, small | low |
| Loot (3) | Forge `LootTableLoadEvent`, posted for built-in packs' tables only (47.4.32), so data packs' copies get the pools from a global loot modifier (`DataPackLoot`); Fabric loot v2 `MODIFY` with `LootTableSource.REPLACED` | rewrite, small | keep the replaced-table skip; on Forge a table that only references a data pack's copy gets no pools |
| Menus, extended data (8) | Forge `IForgeMenuType.create`, `NetworkHooks.openScreen`; Fabric `ExtendedScreenHandlerType`/`Factory` | rewrite, small | low |
| Screens, `GuiGraphics` (13); `blitSprite` (7 calls) | no GUI sprite system: `blit`/`blitNineSliced` on vanilla `widgets.png` etc.; `mouseScrolled` has no X delta; `renderSlot` private (AT/AW) | **rewrite** | medium: by eye only |
| Commands (4) | Forge `RegisterCommandsEvent`/`RegisterClientCommandsEvent`; Fabric command API v2 | same | low |
| Game rules (7) | Forge `GameRules.register` (public there); Fabric `GameRuleRegistry` + `GameRuleFactory.createBooleanRule` | rename | low |
| Reload listeners (8) | same vanilla interfaces; Forge `AddReloadListenerEvent`; Fabric `ResourceManagerHelper` | rename | low |
| Advancements (5) | `CriteriaTriggers.register`; `SimpleCriterionTrigger.createInstance(JsonObject, ContextAwarePredicate, DeserializationContext)`; no item sub-predicates | **rewrite** | medium: our trim predicate has no vanilla home |
| Tooltips (8) | `appendHoverText(stack, Level, list, flag)`; Forge `ItemTooltipEvent`; Fabric `ItemTooltipCallback` | rename | low |
| Grindstone (3 mixins) | `createResult()` builds the result (no `computeResult`); slot classes `$2/$3/$4` as now, both loaders; curse check via `EnchantmentHelper.getEnchantments` | rewrite, small | Forge adds `onGrindstoneChange`/`removeNonCurses` |
| Armor / trim types (34) | `ArmorTrim` mutable-NBT API, `ArmorMaterial` enum + interface (no Holder), `TrimMaterial` without `decal` | rename, broad | low |
| Armor rendering | section 4 | rewrite hook | low |
| Item icons, models | `ModelEvent.RegisterAdditional` / Fabric `ModelLoadingPlugin`; `ItemProperties.registerGeneric` (AT/AW) | rename | low |
| Block entity renderer (3) | `BlockEntityRenderers.register` | rename | none |
| Vertex building, `NativeImage` (15) | `vertex().color().uv()...endVertex()`, `Tesselator.getBuilder().begin`, `renderToBuffer(..., r, g, b, a)`, `FaceBakery.bakeQuad(..., ResourceLocation)` | rewrite, mechanical | low |
| Particles (1), sounds (6) | `ParticleTypes.ITEM`; all sound files we name exist | same | none |
| Shaders, `RenderType` (14) | `ShaderInstance(ResourceProvider, String, VertexFormat)`; model-view stack is a `PoseStack` | rename | section 4 |
| Iris hooks (9) | section 4 | small changes | medium |
| DFU (`validate` 6, `withAlternative` 3, `sizeLimitedListOf` 3, `listOf(min,max)` 4, `getOrThrow` 11) | no `Codec.validate/withAlternative/sizeLimitedListOf`, no `listOf(min,max)`, no `isError/isSuccess`; `getOrThrow(boolean, Consumer)` | rewrite, small helpers | section 2 |
| Config screen | Fabric Mod Menu; Forge `ConfigScreenHandler.ConfigScreenFactory` | rewrite, tiny | none |

## 4. Rendering

1.20.1 is immediate mode like 1.21.1: our CPU textures, shapes and geometry code carry over. All 73 vanilla textures we
read (trims, end portal/sky, gateway, sculk, magma, lava, armor) are pixel-identical between 1.20.1 and 1.21.1.

Everywhere: vertices become `vertex().color().uv().overlayCoords().uv2().normal().endVertex()` and `renderToBuffer` takes
four color floats; the `MultiBufferSource`/`RenderType` flow is unchanged.

**Worn trims.** `renderArmorPiece` draws armor, then `ArmorTrim.getTrim(registryAccess, stack).ifPresent(...)`, then
glint. One `@WrapOperation` on that `getTrim`: draw ours there and return empty (also for hidden drawn trims). The
stand-in-trim trick goes. Forge passes its `Model` from `getArmorModel` (a local; use it, so modded models work), Fabric
the `HumanoidModel` argument: keep one mixin per loader. No decal patterns, so no decal render type. Exact look: yes.

**Item icons.** `ItemRenderer.render` has the same `renderModelLists` call and `popPose`; `ItemRendererMixin` carries
over. Forge loops render passes and types around it, so the wrap must draw our layer once. `unitSprite` and `bakeQuad`
change signature. Exact: yes.

**Dust icon.** Same mixin, base replaced. Exact: yes.

**Styles.** Animated CPU textures; `getTimer()` → `getFrameTime()`. Exact: yes.

**Glow.** Full light plus, under a pack, the extra `eyes` pass (1.20.1's eyes shader has fog). Without a pack: exact.

**Voided, no pack.** `rendertype_end_portal.vsh/.fsh` are **byte-identical** to 1.21.1's, so `VoidedShaderPatch` and the
pipeline carry over (`pushMatrix` → `pushPose`). Exact: yes (C6).

**Voided and glow under packs.** Oculus 1.8.0 + Embeddium 0.3.31 (Forge), Iris 1.7.6 + Sodium 0.5.13 (Fabric). Jars read:

| Our hook (`IrisCompat`) | Oculus 1.8.0 and Iris 1.7.6 |
|---|---|
| `iris.api.v0.IrisApi` (getInstance, isShaderPackInUse, isRenderingShadowPass) | same names |
| `batchedentityrendering.impl.BlendingStateHolder`, `TransparencyType.OPAQUE(_DECAL)` | same |
| `batchedentityrendering.impl.Groupable` (start/maybeStart/endGroup) | same |
| `iris.helpers.EntityState.interposeItemId/restoreItemId` | **absent**: `iris.uniforms.CapturedRenderingState.get/setCurrentRenderedItem` |
| mod id `iris` | Oculus is `oculus`; its `provides=["iris"]` means nothing to Forge 1.20.1: **check both ids** |

Iris tags the whole armor piece with the item's id; we override it with -1 around our trim, as now.

**S1: Voided's route under packs works with Oculus and with Iris 1.7.6.** Probe: Voided's three passes over solid
textures plus a `ShaderInstance` of our own, Complementary Reimagined r5.10; patch in `.git/lean/kept/port-s1/`.

| Question | Both mods |
|---|---|
| Do marks and groups keep our pass order? | Yes: worn, item frames and first person (`BlendingStateHolder.setTransparencyType`; `Groupable.maybeStartGroup/startGroup/endGroup`, which the hand's `FullyBufferedMultiBufferSource$UnflushableWrapper` also implements). The shadow pass orders them differently |
| Does a custom render type draw through the pack's programs? | Yes: `TrimOverlays.layered` types over `getPositionTexShader`, `getRendertypeArmorEntityGlintShader` and `RenderType.eyes` get `ExtendedShader` `textured`, `glint`, `entities_eyes` (`shadow_tex`, `shadow_entities_cutout` in the shadow pass) |
| Does our own `ShaderInstance` draw with a pack on? | Offscreen (also mid-world) and in GUIs: yes. In the world: no, `MixinShaderInstance.iris$lockDepthColorState` masks colour and depth for a shader that is neither `ExtendedShader` nor `FallbackShader` while `IrisRenderingPipeline.shouldOverrideShaders` |

**C6b must do differently:** in the first-person pass, 1.21.1's item offsets (material 1, clear 1.5, colour 2) are too
small: the clear pass loses the depth test and the material pass stays on top. Clear 8 with colour 10 works (nothing
in between was tried), so give the hand its own offsets. 1.21.1 has the same numbers; its hand was not tried here.
The item id is already `CapturedRenderingState` (C5). The rest maps as on 1.21.1: vanilla shaders for the three passes,
offscreen stars with our own shader.

**C6 (done):** as said. Held under Complementary on 1.20.1, 8/10 shows no shift or gap on either loader. 1.21.1's
small offsets draw a held Voided right on NeoForge (`docs/images/port-c6/held_1.21.1.jpg`).

**Previews.** `renderEntityInInventory(g, x, y, scale, pose, camera, entity)` has no offset vector (translate first);
`ScaledGuiItems` and `GuiGraphics.renderItem` carry over. Exact: yes.

## 5. Content that doesn't exist on 1.20.1

| Missing | Referenced by | Without it |
|---|---|---|
| Patterns `flow`, `bolt`, their templates | `bolt_template_shard_copy` + flow recipe, `trim_templates` tag, `armor_trims` atlas, playtest workshop | delete those entries (16 patterns; the "Seen It All" advancement `k18` asks for 16) |
| `breeze_rod` | flow template recipe | goes with it |
| `resin` material | nothing new (1.21.1 already has none) | 10 materials |
| Item components in data (`item_name` in 9 gem advancement icons, result `id`) | advancements, recipes | `{"item":..., "nbt":"<SNBT>"}`; result `{"item":...}` |
| Everything else (items, blocks, sounds, `trimmable_armor`, enchantments) | type-check and asset index | exists |

| Data change | 1.20.1 |
|---|---|
| Folders | `recipes`, `loot_tables`, `advancements`, `tags/items`, `tags/blocks`, `structures`; `trimsgalore/trim_style` (both loaders prefix the namespace) and `trim_material` unchanged |
| Conversion | `tools/convert-data-1.20.1.mjs`, rerunnable after merges, like 1.21.1's |
| LambDynamicLights 4.4.0 | `match` has no component predicates but has `nbt`: `trim_glow.json` matches `{"trimsgalore:trim":{glow:1b}}` (checked in game, C7a). Fabric only |
| Trim material overrides | keyed by the vanilla armor enum; modded armor gets the base palette. Modded armor stays general |

## 6. Java (17 instead of 21)

| Feature | Uses (main; tests) | Replacement |
|---|---|---|
| Pattern `switch` | 34 in 20 files | `if instanceof` chains (keep a final `throw` for sealed types) |
| Record patterns | 0; 1 GameTest | accessors |
| `Math.clamp` | 88 in 21; 1 | `Mth.clamp` |
| `List.getFirst/getLast` | 24 in 9; 25 | `get(0)`, `get(size()-1)` |
| `Math.ceilDiv`, `Math.TAU` | 2, 1; 1 | `Mth.positiveCeilDiv`, `2 * Math.PI` |

Records, sealed types, `instanceof` patterns, text blocks and switch expressions are fine.

## 7. Compat on 1.20.1

The plugins type-checked against the 1.20.1 API jars with one API error: JEI's `IRecipesGui.setRecipeCategory` →
`showRecipes`/`showTypes`. The rest are the Java/vanilla changes above. None was run.

| Mod (our plugin or data) | Fabric | Forge |
|---|---|---|
| JEI 15.75 · EMI 1.1.24 · Jade 11.13 · WTHIT 8.22 + Bad Packets 0.4 | yes | yes |
| REI 12.1.785 + Cloth Config 11 + Architectury 9 | yes | yes (beta) |
| Mod Menu 7.2.2 | yes | Forge's Mods-screen button instead |
| LambDynamicLights 4.4.0 | yes | **no build** |

| Tested-with only | Builds |
|---|---|
| both | Elytra Trims, ETF, EMF, ImmediatelyFast, Entity Culling, Armor Trim Item Fix, GeckoLib, FerriteCore, ModernFix, Immersive Armors, Trims Expanded, Animal Armor Trims, Deeper and Darker (Fabric beta), monolib |
| Fabric only | More Armor Trims, Show Me Your Skin + Cicada, CIT Resewn (beta), fabric-language-kotlin |
| Forge only | Create, Cataclysm + lionfish-api, Curios, The Undergarden (beta), Too Many Trims, kotlin-for-forge |
| none | Glowing Trims Mod |

## 8. Tests

| Suite | 1.20.1 |
|---|---|
| JUnit (`fabric/`, fabric-loader-junit, bootstrapped) | runs (proof). 53 files type-check as is; component and codec tests follow section 2 |
| Shared GameTests (212 `@SharedTest`; 205 on 1.21.1) | 206 run on both loaders (Fabric 206, Forge 209 with its own 3); `PlaytestPacksGameTests` (6) is C7. Gone with C1a's dropped v0.1.0 conversion: its 2 tests. `gametest-count.gradle` skips excluded files; `build` runs Forge's after Fabric's |
| Forge run | test source set as its own mod, `RegisterGameTestsEvent`, `forge.enabledGameTestNamespaces`, `gameTestServer` run |
| Client looks | no client GameTest module (as 1.21.1): `DevSceneCapture` shots beside 1.21.1's |
| `playtest/checks` | a `1.20.1` row needs more than `armorLists`: stacks `Count:1b, tag:{}`, command items `id{nbt} n`, `Trim`/`Enchantments` NBT for components, `functions/` and `tags/functions/`, pack_format 15, no macros (drop `append`/`copy_all`), no flow/bolt templates or newer mobs/items |

## 9. Slices

S, M, L compare slices with each other. Unported files are excluded in Gradle and each slice removes its own lines.

| Slice | Content (folders) | Needs | Size |
|---|---|---|---|
| **S1** spike (before C6b) | Oculus + Embeddium + Complementary: marks, groups, item id, a pack-route draw of a custom type, a custom `ShaderInstance` in GUI. Throwaway | C2 | S |
| **C1a** Build + data | branch, `settings`/`build.gradle`, `forge/`, AT/AW; `trim/`, `style/`, `design` codecs, `StackData` + cache, Java 17, DFU helpers; JUnit for them | - | L |
| **C1b** Game logic | all of `common` outside `client/`: `recipe/`, `loot/`, `advancement/`, `grindstone/`, `mortar/`, `station/`, `item/`, `command/`, payloads and hook interfaces, mixins, data conversion (LDL file included) | C1a | L |
| **C1c** Loader services | `fabric/` + `forge/`: hook implementations, player data, config condition, entrypoints; shared GameTests. **Both loaders first start headless**, so the mixins first run here | C1b | L |
| **C2** Client + worn | client entrypoints/services, texture cache, palette lookup, both armor mixins, texture-swap styles, scene capture. **Both loaders first start in game** | C1c | M |
| **C3** Icons, dust, mortar | `client/render` item classes, `client/mortar`, item models | C2 | M |
| **C4a** Tuner + config | shared widgets on 1.20.1 GUI, `client/tuner`, `client/config`, previews | C2 | L |
| **C4b** Station + journal | `client/station`, `client/journal`, design editor, share codes buttons, grindstone hint | C4a | L |
| **C5** Overlays + glow | Twinkling, Echoing, glow, glow under packs | C2 (icons: C3) | M |
| **C6a** Voided, no pack | `client/render/voided` | C3 | M |
| **C6b** Voided under packs | `IrisCompat`, pack passes | C6a, C5, S1 | M |
| **C7** Compat + playtest | `client/compat`, Forge config button, LDL light check in game, checks row, mod pass | C3, C4a | M |
| **C8** Release `+1.20.1` | scene comparison on both loaders, `workflow.md` rows | all | S |

Nothing is excluded since C7b (`gradle/not-ported.gradle` is gone).

**C2's worn shots** (`dev_scene worn`, sheets in `docs/images/port-c2/`; 1.21.1, 1.20.1 Fabric and 1.20.1 Forge, same
blocks, poses and style clock): on every wearer at most 0.11% of the trim's pixels differ by more than 8 of 255 between
any two (the zombie, whose bare armor differs by as much). Outside the wearers Forge alone differs, in 0.1-0.5% of the
frame: one-pixel seams between ground blocks. A new living entity faces 0-6 degrees off at random: shot scenes set it.

**C3** (icons, dust, mortar). Same mixin and classes as 1.21.1. Differences: item data is read once per stack and tick
(`ItemTrimLayers.read`, as `WornTrims.read`); the enchanted pass draws into `glintDirect` (what 1.20.1 draws the base
with); Forge's loops around `renderModelLists` end before the `popPose` hook, so the layer is drawn once. `LaterLooks`
keeps item icons plain where C5 (twinkling, Echoing) and C6a (Voided) will draw. Same limit as 1.21.1: Fabric Renderer
API models and armor that is not an `ArmorItem` get no trim layer.

**C3's shots** (`dev_scene items`, sheets in `docs/images/port-c3/`; same three builds, style clock pinned), pixels over 8
of 255 against 1.21.1, Fabric / Forge: icons 1.6 / 1.7% (only the unported styles and the enchanted icons, whose glint is
placed by the sprite's atlas position, so it also differs between the two 1.20.1 loaders; every other icon slot is
identical); frames 0.4 / 0.9%; mortar 0.1 / 0.5%; dropped 0.8 / 0.9%; first person 7.9 / 8.1% (HUD vignette still
fading in, the unported twinkle in the offhand) and 2.2 / 2.4% (the twinkle); grinding 1.6 / 1.6% (random particles).

**C4a** (Dust Tuner, config screen, shared widgets). Same screens and classes as 1.21.1; Forge's Mods list opens the
config. 1.20.1 has no GUI sprites: `client/GuiSheets` draws slot, button, slider, handle and checkbox from vanilla's
sheets; `renderSlot` is opened by AT/AW. `station/WalkCycle` and `station/DesignEditor` came along (pure; the 3D viewer
and `GuiMemory` use them), so C4b's exclusion names its other classes. Share codes are identical between the versions
(`ShareCodeTest`, one code per style). Vanilla widgets that differ by version: buttons, cycle buttons, sliders,
checkboxes, the text field, and the background (1.21.1 blurs the world, 1.20.1 dims it).

**C4a's shots** (`dev_scene items`, sheets in `docs/images/port-c4a/`; same three builds, GUI scale 2 at 640x360 and
320x240), pixels over 8 of 255 against 1.21.1 inside the GUI and 3D panel: outside vanilla widgets 0.00% on every tuner
shot and both loaders, except the pattern picker (4.4% small, 0.14% large: 1.21.1 also lists flow and bolt); inside the
widgets' rectangles 0.9-4.4% (their art; 8.9% where the picker covers them). Config: vanilla widgets over vanilla's
background; title and header text pixels identical.

**C4b** (Trimming Station, journal, grindstone hint). Same screens and classes as 1.21.1. Differences: 1.20.1's screens
dim the world themselves (`renderBackground` in both), text boxes are ticked for their cursor, the load popup's tick
boxes come from `GuiSheets`, and the shard copy page has no flow or bolt. A written design's `cells` are byte for byte
1.21.1's (`TrimDesignTest`).

**C4b's shots** (end of `dev_scene items`' run, sheets in `docs/images/port-c4b/`; same three builds, GUI scale 2 at
640x360 and 320x240), pixels over 8 of 255 against 1.21.1 inside the GUI, both loaders: station 0.00% outside vanilla
widgets on every shot but two kinds: the load list, 2.6% (16 patterns, so every entry sits one place earlier), and the
small 3D view, 0.9% (its panel buttons). Grindstone hint 0.00% (the template shot 0.4%, its glint). Journal, all 40
spreads: 0.00% on 25; the rest are 16 knowledge squares for 18, Twinkling, Echoing and Voided drawn plain until C5 and
C6a, the enchantment glint, and what cycles with the wall clock (showcase piece, template slots).
The `journal_designs` sheet's 1.21.1 column comes from a run that loaded Bolt, so its saved design has that name.

**C5** (Twinkling, Echoing, glow, glow under packs). Same classes as 1.21.1; `LaterLooks` keeps only Voided's calls.
`IrisCompat` checks both mod ids, `iris` and `oculus`, and takes the item id from `CapturedRenderingState`. `-Pshaders`
starts either loader with its pinned shader mods and Complementary Reimagined r5.10, the 1.21.1 run's pack. Loom drops
the libraries Iris nests (the build adds them) and runs LWJGL 3.3.2, which Sodium 0.5.13 refuses:
`-Dsodium.checks.issue2561=false`, in dev only.

**C5's shots** (`dev_scene lit` and `lit_items`, sheets in `docs/images/port-c5/`; same three builds, style clock
pinned), pixels over 8 of 255 against 1.21.1 without a pack: worn trims 0.01% by day and by night on both loaders;
whole frames at most 0.14% (worn), 0.19% (frames, first person), and every icon slot is identical (the icon shot as a
whole differs in the player preview and, on Forge, chat lines). Under Complementary (1.21.1 NeoForge as reference;
sheet `pack.jpg`) each trim's mean colour is within 4 of 255 by day and by night on both loaders (worst: the animated
twinkle).

**C6** (Voided, without and under packs). Same classes as 1.21.1; `LaterLooks` is gone. Differences: vertices and the
star pass use 1.20.1's `BufferBuilder`; model view and pose give view space together (the camera's rotation is in the
pose); enchanted items draw their base with `glintDirect`; Fabric's frame start is a `GameRenderer.render` mixin; and
first-person item draws have their own layering (above).

**C6's shots** (`dev_scene worn lit` with four Voided stands, `lit_items`, tuner, station; sheets in
`docs/images/port-c6/`; 1.21.1 NeoForge as reference). Voided's stars follow vanilla's game time, not the style clock:
the client's game time was pinned every frame, and the scenes ported to 1.21.1, both in temporary patches.

- Without a pack, pixels over 8 of 255, Fabric / Forge: other styles' wearers at most 0.06 / 0.06%; Voided wearers
  0.5-0.7 / 0.4-0.8% by day, 0.3-0.4 / 0.7-1.2% by night (the other Forge run: 0.1-0.3%); sprinting 0.04 / 0.05%;
  icon slots 0.06 / 0.06%; frames 0.1 / 0.3%; hands at most 0.1 / 0.7%; tuner and station at most 0.06%. Over 1%: the
  inventory's player preview (15.5%, 1.20.1's screen draws the player a few pixels lower) and dropped items (up to
  6.6%, one-pixel edges as they bob).
- Under Complementary, difference of each wearer's mean colour, Fabric / Forge: at most 3.0 / 0.9 by day, 4.4 / 1.3 by
  night (Fabric's worst is the animated twinkle). Pack off and on, F3+T and a window resize all draw Voided again.
- Pack off with Iris / Oculus loaded, against 1.21.1 without them: other wearers at most 0.11%; Voided 0.3-0.4% on
  Forge but 9-22% on Fabric, same star spots with thin edges off (likely a moment's star drift; not proven).
- Frame time, 1.20.1 Fabric, 8 Voided wearers over 8 plain ones, two 10 s rounds: +0.4 / +0.7 ms without a pack (1.21.1
  Fabric +0.4), +0.2 / +1.8 ms under it (1.21.1 NeoForge +2.9 to +6.1).

**C7a** (JEI, REI, EMI, Jade, WTHIT, Mod Menu, LambDynamicLights). Same plugins, pages and dev flags as 1.21.1;
versions in `gradle.properties`. Differences: JEI turns to a category with `showRecipes`; Forge dev loads JEI's
`mezz_config` by name (ModDevGradle is not transitive); Forge wraps the dust's inventory model for EMI, as 1.21.1;
`trim_glow.json` needed no change (a glow-trimmed stand lights the ground at night, a plain one doesn't). No flag
loads nothing. `-Pcompat` mods are resolved but were not run (C7b ran them).

**C7a's shots** (`-PsceneShots=<dir> -PextraShots` with a mod flag, sheets in `docs/images/port-c7a/`), pixels over 8
of 255 against 1.21.1 inside the viewer's panel: JEI 0.00-0.93% (the written template's glint; the tuner page's cycling icon and scrollbar), REI 0.00-0.28%,
EMI 0.21-0.27%, and 1.73% on the mortar page (two mixing rows alternate between random examples). Around the panels the
item lists differ (each version's own items). REI ignores the script's scroll, so only its first mortar page is shot.
On the mortar, WTHIT's box differs in 1.7% (title 0.05%); Jade 11 puts its box 1 GUI pixel to the side of 1.21.1's
(title 2.9% once shifted). Outside the boxes only the ground differs (1.21.1 built its scene at the spawn point, so the
stone turns differently). The 1.21.1 overlay shots have FOV 77, so the script sets it for that shot.

**C7b** (test worlds, playtest packs, a run beside other mods). `PlaytestPacksGameTests` is back (Fabric 212, Forge
215). The playtest packs and the check world are in 1.20.1's format; how to start them is in `playtest/README.md`.

- Check world against 1.21.1's: 95 checks, one fewer (`upgrade`: there is no 0.1.0 save to upgrade on 1.20.1); the
  light check says Fabric; no flow or bolt templates.
- Quick world, 12 checks: item data in NBT (keep, anvil, creative copy), villager trade, smithing, mortar, tuner,
  station, journal and a 1.21.1 share code, grindstone, drawn trims off and on, glint, Echoing's sounds, shaders.
- Automation (a temporary driver, not committed): both worlds on both loaders without optional mods, every room's blocks
  and entities equal the generated functions, every quick-world button and trade worked; shots in
  `docs/images/port-c7b/`. Both built jars boot on a production server of their loader and build the world, no line of
  ours above INFO.

`-Parmors` (Modrinth, all 1.20.1): Immersive Armors 1.7.3, Create 6.0.8 (Fabric: Create Fabric 6.0.8.1), Deeper and
Darker 1.3.3 (Fabric also owo-lib 0.11.2), and on Forge only Cataclysm 3.31 (+ lionfish-api, Curios) and The
Undergarden 0.8.14.

`-Pcompat`: Elytra Trims 3.10.1, ETF 7.2.11, EMF 3.3.17, ImmediatelyFast 1.5.6, Entity Culling 1.12.3, Armor Trim Item
Fix 1.2.0, GeckoLib 4.8.6, FerriteCore 6.0.1, ModernFix 5.25.2 (Forge 5.29.1), Immersive Armors 1.7.3, Trims Expanded
1.4.1, Animal Armor Trims 2.3.1, Deeper and Darker 1.3.3; Fabric only: More Armor Trims 1.5.4.1, Show Me Your Skin
1.9.0, CIT Resewn 1.1.5; Forge only: Create 6.0.8, Cataclysm 3.31, The Undergarden 0.8.14, Too Many Trims 1.3.0.

**The mod pass.** Fabric: `-Pcompat -Parmors -Pjei -Pemi -Pjade -Pmodmenu -Pldl` in dev (155 mods). Forge: a production
client (the 47.4.32 installer, our reobfuscated jar, every mod above unmodified, plus JEI, EMI, Jade): a dev run can't
load Elytra Trims, ETF, EMF, ImmediatelyFast or ModernFix (their mixins name SRG methods), so Forge's `-Pcompat` leaves
them out. Both join the quick world, every button and trade works, and no WARN or ERROR line or stack frame is ours
(one dev-only Fabric line: a `getRootPath` warning because dev has our mod in several folders).

| Theirs | What |
|---|---|
| Immersive Armors 1.7.3 | draws trims on its own armor itself from vanilla's `ArmorTrim.getTrim`: our dust and styled trims don't show on it, either loader |
| Trims Expanded 1.4.1 | its `armor_trims` atlas names `flow`, `bolt`, `frost` and other mods' patterns: missing-texture warnings |
| More Armor Trims, Too Many Trims, Create, Alex's Caves entries | missing elytra or armor trim textures in the same atlas, warnings only |
| Deeper and Darker (Fabric) | requires owo-lib (now pinned in the Fabric lists) |
| Deeper and Darker, The Undergarden | add dimensions: "experimental settings" question when a world opens |
| Elytra Trims (Forge) | two EventBus errors about its own Kotlin classes |
| Cataclysm, Create (Forge) | registry id warnings; Create also logs a missing Xaero's map class |
| EMI with JEI | "recipes loaded with the same id" for vanilla tags |


**C8** (release readiness, done; nothing published). Metadata: Minecraft exactly 1.20.1 on both (Fabric's `~1.20.1`
also took 1.20.2-1.20.6); Fabric API `>=0.92.0` (was `*`; 0.91.1 has no attachment API, the server dies at start);
Forge `[47.0.18,)` (was `[47,)`; 47.0.0 and 47.0.15 lack `LootTable.addPool`, 47.0.16 cannot read pools without a
name). Both minimums pass all GameTests (`-Pfabric_api_version=0.92.0+1.20.1`, `-Pforge_version=1.20.1-47.0.18`: 212
and 215) and, with the built jars, a production client joining a separate server: a dust, a drawn and a Voided trim
worn, tuner and station opened, no WARN or ERROR of ours in either log (`docs/images/port-c8/join.jpg`; Fabric Loader
0.20.1, Java 17). Jars: remapped, refmaps and mixin classes present, no texture identical to a vanilla one;
`DevSceneCapture` and `DevSceneCommand` ship, as in the 1.21.1 jars. Release rows: `docs/claude/workflow.md`; text:
`release-1.20.1.md`.

- **In parallel:** after C2: S1, C3, C4a, C5 (worn part). After C3: C6a. After C4a: C4b, C7.
- **Longest chain:** C1a, C1b, C1c, C2, C3, C6a, C6b, C8. No spike is needed before C1a.

## 10. 1.21.11 (next port), briefly

Start `mc/1.21.11` from **`main` (26.3)**, not 1.21.1. Official 1.21.11 mappings against our imports:

| Base | Imports missing in 1.21.11 | Use sites affected |
|---|---|---|
| `main` | 25 of 265 (mostly palette textures, `GuiGraphicsExtractor` rename, model/quad classes) | 53 of 1229 |
| 1.21.1 line | 30 of 237 (`ResourceLocation`, `RenderType`, trim types, `GameRules`, item predicates) | 209 of 1296 |

1.21.11 already has what decides it: submit-node rendering, equipment assets, item model definitions, `Identifier`.
The 1.21.1 draw layer (immediate mode, `ItemRenderer`, `ShaderInstance`) would all be rewritten again.
Main differences to port: 26.3's paletted-texture system and render-pipeline setup, Java 25 → 21. **UNCHECKED:** signatures.

## 11. Decisions for the user

| Decision | Recommendation |
|---|---|
| Forge 1.20.1 has no LambDynamicLights, so glowing trims light the world on Fabric only | ship so, say it on the mod page; no own Forge dynamic light |
| A world moved from 1.20.1 to 1.21.1+ loses dust trims and designs from sight: vanilla's upgrade should put our keys in `custom_data` (**UNCHECKED**), which we don't read; journal/knowledge location differs too | keep "no cross-version promise" (2026-12-21 plan); if players ask, a small reader on newer lines is possible because keys and encoding are identical |
