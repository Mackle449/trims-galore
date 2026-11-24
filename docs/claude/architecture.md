# Architecture
Permanent decisions and gotchas; specs in `docs/plans/` hold the why (styles: `phase-3-styles.md`, `portal-styles.md`).

## Platform
- MC 26.3, Fabric Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap), Java 25. Mod id `trimsgalore`, package
  `io.github.mackle449.trimsgalore`, MIT. Fabric (Sodium/Iris audience); render code stays in `client/render`, `client/model` (NeoForge port).

## Data (common)
- A trim is `trimsgalore:trim` = `{pattern, palette: PaletteSource, style: optional holder}`. Vanilla items keep
  `minecraft:trim`; ours is added only when vanilla can't express it, and wins when both exist. `TrimResolver.resolve(stack)` is the one entry point; render code only sees `ResolvedTrim`.
- `PaletteSource` wire ids are fixed forever: `Ref(paletteId)` 0, `Colors(TrimPalette)` 1 (8 ARGB), `Blend` 2, `None` 3 (no palette: a `special` style's client preset, else trim_base gray). A bare id string decodes to `Ref`.
- Dust: `trimsgalore:dust` = `DustComposition`, a sorted map `ResourceKey<TrimMaterial> -> weight`: 1-16 entries, weights > 0, sum exactly 840 (LCM of 1..8). `blend` counts each input as one part,
  rounds by largest remainder, caps at 16 by dropping the smallest. It stores a composition, never a palette: **the server has no palette colors** (palettes are PNGs in resource packs).
- Styles: dynamic registry `trimsgalore:trim_style` (JSON under `data/<ns>/trimsgalore/trim_style/`: `additive`, `effect`, `description`, `params`). Effects are code, styles are data.
  Dust carries it in `trimsgalore:style`; smithing copies it into `trimsgalore:trim.style` (wire = id). An additive may not be a trim material; an item matching two styles is a datapack error (log once, first by id wins).
- `style_params` (optional on `trimsgalore:trim`, `StyleParams`): advanced options, name -> number, enum word or number pairs (Pulsing `stops`/`curve`). Each style declares ranges in `params` (`StyleParamSpec`: float/int/enum/stops/curve; switches are int 0..1). Names read
  leniently (camelCase/hyphens -> snake_case); decode and the stream codec **clamp** (`TrimsGaloreTrim.sanitized`: unknown names, wrong types and unlisted words dropped = default; no style = none), never reject. Absent on old trims.
- Pigments + pricing (`pricing/`, Dust Tuner step 1; plan `docs/plans/dust-tuner.md`): the server has no palette PNGs, so `data/<ns>/trimsgalore/pigment/<material>.json` = `{material, shades: 8 x [L,a,b]}` OKLab (`PigmentTable`
  reload listener; packs add modded materials). The 10 vanilla files (no netherite: coal is the only dark neutral, user 2026-11-20) are generated from the client jar's palettes by `PigmentGeneratorTest`: `TRIMSGALORE_REGEN_PIGMENTS=1 ./gradlew test --tests '*PigmentGeneratorTest'`, commit; the same test fails when stale.
  `DustPricing.price(design, count)` -> `DustBill` (port of the workbench `plMix3`/`plPick` + `mixCands`, fixtures from `tools/pricing-fixtures.mjs`): **price = scheme C** (user, 2026-11-20): per shade, mixes of 1-2 points (all shades of all materials by id text, no dedup)
  in full OKLab with lightness scaled by sqrt(`mix_lightness`) within `mix_tolerance` of the closest; each shade picks the mix adding the fewest new materials. **Color = chroma mixes** (1-3 points, triples among the 12 nearest). Bill = `items_per_material` x count per distinct material + additive + glow ink + 1 stylish gem per craft
  (`base`); `picks` = per-shade material fractions. The tolerance never moves a color (unreachable = nearest reachable chroma, `approximated`). Numbers: `dust_tuning.json` (`DustTuning`). `Oklab` = the one OKLab copy.
- Dust Tuner (`tuner/`, step 3; block `trimsgalore:dust_tuner`, no block entity): materials = adjacent storage the player could open (6 sides, `#trimsgalore:tuner_storage`, `TunerStock`; stock sent every 10 ticks). Client sends design + count only
  (`TunerPayloads`); `DustTuner` re-prices with the server tables, takes the exact bill (`TunerBill` rows: material = any item whose `provides_trim_material` matches), 10-tick cooldown. Tuned dust = `trimsgalore:tuned` {palette = `approximated`, params} + `style`, no composition (final: mortar/styling/glow/gem reject it;
  smithing -> `Colors` + params). Modify = new materials vs the dust's (composition keys / tuned price) + new additive + new glow, no gem; a special dust stays special (own style, `tuned` without palette). The tuner makes dust only (Tune armor dropped, user 2026-11-23; restyle = new dust + smithing table). Pigments + tuning synced to clients (`PricingDataPayload`).
- Coal (`CoalMaterial`): `trimsgalore:coal` trim_material (palette `textures/palettes/trim/coal.png`, ours); coal + charcoal `provides_trim_material` via Fabric's default item component event. Pigments for it come from the same generator.
- Mixing (`MortarBlendRecipe`): mortar + 1-8 parts (materials or dust) = that many dusts; an additive = no match. A style
  is kept only if every part is dust of it; special dust = no match. Every crafting recipe that outputs dust needs the mortar (user 2026-11-22; blend, style, glow, special share `MortarRecipe`). Mortar: -1 of 64 durability per craft, Unbreaking/ Mending via `#minecraft:enchantable/durability`, no repair; Unbreaking needs a level (`ResultSlotMixin`).
- Styling (`StyleDustRecipe`): mortar + 1 dust + 1 additive (no shard: user 2026-11-22; `shard_count` defaults 0 and stays in the JSON so packs can add a cost) = 1 dust, same composition, the additive's style (replaces any; same = no match;
  special dust takes only `special` styles; glow stays). Uses level registries or `TrimStyles.registries()`.
- Special: `"special": true` needs an effect with `supportsSpecial()`. Only source: stylish gem + 1 colored dust of it + the mortar (gem consumed; gem = diamond + 4 trim shards, `stylish_gem.json`) (`SpecialDustRecipe`); the mortar restyle of special dust costs a gem too (`special_item`/`special_count` in `style_dust.json`, not the shard; user 2026-11-22) = dust with only `trimsgalore:style`;
  smithing gives `{palette: None, style}`. Client: a tuner preset (`SpecialPresets`, user 2026-11-13) resolved where palettes are read (`TrimOverlays.palette`, `ItemTrimLayers.customPalette`, dust `iconPalette`).
- Glow (user, 2026-11-15; replaces the Glowing style): an on/off flag: `trimsgalore:trim.glow` and a dust's `trimsgalore:style` = `{style?, glow?}` (bare id when off; missing = false).
  `GlowDustRecipe`: mortar + 1 dust + 1 glow ink sac = glowing dust (already glowing = no match). Smithing copies style and glow; the gem and restyling keep it; a blend keeps it only if every part glows. Style id `trimsgalore:glowing` migrates in the codecs.
- Knowledge (user, 2026-11-16; `knowledge/`): recorded trim patterns per player (attachment `trimsgalore:knowledge`, persistent, kept on death, synced; level = count, 18 vanilla).
  A 10-tick server scan of inventory + cursor maps template -> pattern (`TemplatePatterns`, rebuilt on reload). Levels are data: `trimsgalore/knowledge_levels.json` (recipes, styles,
  `glow`, `special`, `features`; missing = 0; `KnowledgeLevels`; synced to clients by `KnowledgeLevelsPayload`). `KnowledgeGate`: below the level a craft/smithing result is empty and the station won't open (action bar + fail
  sound); dust results check style/glow/special. `/trimsgalore knowledge get|set|record|reset` (op 2). Tags `#trimsgalore:trim_templates` (vanilla templates), `#trimsgalore:any_trim_templates` (+ blank + written; station recipe), `#trimsgalore:mortar_stone`.
- Journal (`journal/`): item opens a client screen only; its guide is data (`assets/trimsgalore/journal/book.json`: categories -> entries -> text/spot/recipe pages, lenient; `client/journal/JournalBook` + `JournalLayout`, plan `trimming-journal.md`). Attachment `trimsgalore:journal` (as knowledge): <= 32 `JournalEntry` dusts + own list of <= 32 named `TrimDesign`s (disk `{entries, designs}`, bare list/missing designs still load; lenient). C2S save held (offhand, consumes nothing; written template -> design, else dust)/rename/delete (`journal_design_rename|delete` for designs). Station "Journal..." popup loads a saved design into the editor (client reads the synced attachment).
- Grinding (user, 2026-11-18; `grindstone/`): a lone trimmed piece in a grindstone loses both trims; taking it gives `trim_shards` (inventory, dropped if full; no XP): `shards.json` 1 + 1 each style/glow/design. Loot (`loot/`, user 2026-11-22): `TrimmedLoot` (Fabric `LootTableEvents.MODIFY`, no mixin) adds a 20% pool (1 roll, entry weight 1 vs empty 4) to the village_*, simple_dungeon, mineshaft, ruined_portal, shipwreck supply/treasure, desert_pyramid, jungle_temple, pillager_outpost chests; it nests `trimsgalore:chests/trimmed_armor` (edit it in a pack): leather 4/chainmail 3/copper 3/gold 2/iron 1 x 4 slots, `set_damage` 10-70% left, then `trimsgalore:random_trim` (`RandomTrimFunction`: plain vanilla `minecraft:trim`, optional `patterns`/`materials` tags; absent = every `minecraft`-namespace entry, so no coal). Grinds to 1 shard.
- Smithing: `DustTrimRecipe` (one JSON per vanilla pattern) writes `trimsgalore:trim` with `Blend`, removes `minecraft:trim`; a vanilla trim drops ours (`SmithingTrimRecipeMixin`).

## Rendering (client)
- `Ref` palettes use vanilla `PalettedTextureManager`; `Colors`/`Blend` use our LRU `CustomTrimTextureCache` (vanilla's atlas can't evict),
  keyed by kind (`TRIM` | `DUST_ICON`), base texture and palette (or style frame keys), 32 MiB, cleared on reload. `BlendPaletteResolver`: vanilla
  `Palette.load`, per-index OKLab blend (one material = its palette), material-only `trim_overrides`, own `EquipmentAssetManager` copy; memoized.
- Armor: `EquipmentLayerRendererMixin`; icons: Fabric model wrappers in `client/model`. Dust icon: vanilla `item/redstone` read at runtime (never copied), shades by Rec.709 luminance.
- Style effects share one clock (`StyleRenderer`, game time; tests pin `overrideClock`). No custom shaders except Voided's. All animate on armor, icons, held/dropped items and the dust icon.
- Params reach render (`ResolvedTrim.params`, `StyleSettings`): effect JSON -> special preset (`SpecialPresets.presetSettings`) -> each explicit param; absent = keep. The effective `StyleEffect` (fields incl. shades, direction, bloom speed/life, pulsing loop/smooth, twinkling shape/size/color/glow, voided star speed/layers/anchor, echoing breathing/idle/triggers) is what renderers and cache keys read (2b).
  - Glow (`ResolvedTrim.glow`, dust `glow`): `Look.glowing()` = light 15/15 over any style's look (armor: mixin light; items: quad emission). Gateway 11 -> 15.
  - Pulsing: palette shift, never light (`loop` wraps 8 shades, `smooth` 0 = triangle); shades slide toward 7 in OKLab (1/4 steps, no dark floor). Own `curve` or mode `fade` + `stops` = the workbench `advPal` timeline (`RainbowPulse.timeline`, half-tick steps; ramps from the 12 materials incl. coal). Special: `RAINBOW8` rainbow preset.
  - Slime (`client/render/slime`): trim texture recolored per frame (`SlimeKey`, one step per tick): `shape` (tri/sine/saw)
    of `BodyMap.bodyY/band - t/period` mixed with the own shade; `trim_brightness` pulls L to `RB_L[own]`. Special: RAINBOW8, saw, mix 0, 1.
  - Twinkling (`client/render/overlay`): second full-bright translucent pass, a white alpha mask computed from `sparkles_per_tick`/
    `sparkle_ticks` (`TwinklingMask`: seeded by pixel + cycle, never repeats). Frame keys are `long` steps; cache keeps few. Sparkle = lightest shade (or palette/random/under/white) lifted halfway to white (OKLab L, `liftSparkle`); `TwinklingParams.Kernel` footprints; glow 0 = world light. Special: opal, random lifted shade each.
  - Magmatic / animated_texture (`client/render/lava`): the trim texture recolored per frame from a vanilla animated
    texture read at runtime (v = luminance; `shadeAt(pal, light + (1-v)*(dark-light))`, `LavaShading.Range` Magmatic 0/5, Gateway
    and special Magmatic 0/7). Gateway = `block/nether_portal`, light 11; special palette = `texturePalette` (band means).
  - Voided (`client/render/voided`, end_portal): vanilla's `rendertype_end_portal.fsh` is read from resources at runtime
    and patched (`VoidedShaderPatch`): `COLORS` becomes a 32x1 color strip on `Sampler2` (16-bit per channel, range 8). Colors
    (`VoidedColors`): layer i = palette shade `round(7 - i*7/15)`, peak channel matched to vanilla's x brightness (default 2,
    max 8); special preset = vanilla's colors normalized (parsed from the same source; nothing Mojang committed). Star speed/anchor ride in two extra texels of the color strip (`VoidedColors.STRIP_TEXELS`; patched vertex shader reads `UV0` when anchored to armor). Mask:
    `TrimTexelMesh`, a quad per opaque texel on its cube face (worn; view-offset layering 2) or a texel slab (items).
  - Voided pipeline (`VoidedPipeline`, no mixin): public `PipelineCache.insert`; `ensureCompiled` swaps the cache out and
    back (no getter), recompiles on shader reload; failure logs once and draws the ordinary trim; Iris uses `END_PORTAL`.
  - Echoing (`client/render/echoing`): `block/sculk`'s 8 colors ranked by luminance = palette shades. Lit base = the trim
    texture (`EchoKey`); specks and blooms = full-color frames in the twinkling overlay pass (`EchoingShading`). Blooms
    (`EchoBlooms`, pure): sounds, entity hits, damage; per-piece trigger flags in `Timing`; a live trigger gives a wearer its own overlay, idle echoes (default every 80 ticks) 4 groups.
- Designs (`DesignShader`, pure): local shading per piece (`PieceSurface`), tuned by eye 2026-11-10; pinned cells exact.

## Mixins (10; data/API routes first, each documented in its file)
- `EquipmentLayerRendererMixin`: armor trim; style light, texture swaps (pulsing, slime, magmatic), the twinkling overlay pass, Voided's mesh. `LivingEntityDamageEventMixin`: Echoing hit blooms. `RenderTypeAccessor`: invoker for
  package-private `RenderType.create`. `ResultSlotMixin`: mortar Unbreaking. `SmithingTrimRecipeMixin`: a vanilla trim drops ours. `CraftingMenuMixin`/`SmithingMenuMixin`/`CrafterBlockMixin`: knowledge gate (Crafters level-0 only).
  `GrindstoneMenuMixin`/`GrindstoneResultSlotMixin`: trim removal, shards. Access widener: `SmithingTrimRecipe.pattern`, `GrindstoneMenu.repairSlots`.

## Testing notes
- Client classes and the MC client jar's assets are on the JUnit classpath: pure render logic is tested in `src/test`. GameTests: `helper.assertTrue`/`fail`; craft via `CraftingMenu` + `ContainerLevelAccess.create` (`NULL` never recalculates); shift-click via `clicked(QUICK_MOVE)`; players from `Knows.player(helper, level)` (gate on).
- Client GameTests (`./gradlew runClientGameTest`, local, not in `build`): GPU readback is async (start on the render
  thread, then `waitFor`); icon comparisons ignore RGB at alpha 0; call `world.getConnection().waitForChunksRender()`
  before a world shot; compare trimmed shots against an untrimmed one. Client test entrypoints are `ClientGameTestSuite` fields (add new tests there): a failing test is logged and the rest still run; the last entry fails the run. An all-black or flat screenshot means the client isn't rendering (machine GPU state, seen 2026-11-23), not a trim bug. Screenshots: `build/run/clientGameTest/` (wiped each run). Tools: `javap` in `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars under `~/.gradle/caches/fabric-loom/minecraftMaven`. Tooltips: Fabric `ItemComponentTooltipProviderRegistry.addLast`.
