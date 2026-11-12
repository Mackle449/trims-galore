# Architecture
Permanent decisions and gotchas; specs in `docs/plans/` hold the why (styles: `phase-3-styles.md`, `portal-styles.md`).

## Platform
- MC 26.3, Fabric Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap), Java 25. Mod id `trimsgalore`,
  package `io.github.mackle449.trimsgalore`, MIT. Repo `Mackle449/trims-galore` (private).
- Fabric (Sodium/Iris audience); render code stays in `client/render`, `client/model` (NeoForge port).

## Data (common)
- A trim is `trimsgalore:trim` = `{pattern, palette: PaletteSource, style: optional holder}`. Vanilla items keep
  `minecraft:trim`; ours is added only when vanilla can't express it, and wins when both exist.
  `TrimResolver.resolve(stack)` is the one entry point; render code only sees `ResolvedTrim`.
- `PaletteSource` wire ids are fixed forever: `Ref(paletteId)` 0, `Colors(TrimPalette)` 1 (8 ARGB), `Blend` 2,
  `None` 3 (no palette: only an `uncolored` style draws it, else trim_base gray). A bare id string decodes to `Ref`.
- Dust: `trimsgalore:dust` = `DustComposition`, a sorted map `ResourceKey<TrimMaterial> -> weight`: 1-16 entries,
  weights > 0, sum exactly 840 (LCM of 1..8). `blend` counts each input as one part, rounds by largest remainder,
  caps at 16 by dropping the smallest. It stores a composition, never a palette: **the server has no palette
  colors** (palettes are PNGs in resource packs), so packs recolor dust consistently.
- Styles: dynamic registry `trimsgalore:trim_style` (JSON under `data/<ns>/trimsgalore/trim_style/`: `additive`,
  `effect`, `description`, params). Effects are code, styles are data. Dust carries it in `trimsgalore:style`;
  smithing copies it into `trimsgalore:trim.style` (wire = id). An additive may not be a trim material; an item matching
  two styles is a datapack error (log once, first by id wins).
- Mixing (`MortarBlendRecipe`): mortar + 1-8 parts (materials or dust) = that many dusts; an additive = no match. A style
  is kept only if every part is dust of it; uncolored dust = no match. Mortar: -1 of 64 durability per craft, Unbreaking/
  Mending via `#minecraft:enchantable/durability`, no repair; Unbreaking needs a level (`ResultSlotMixin`).
- Styling (`StyleDustRecipe`): mortar + 1 dust + 1 additive = 1 dust, same composition, the additive's style (replaces
  any; same = no match; uncolored dust takes only `uncolored` styles). Uses level registries or `TrimStyles.registries()`.
- Uncolored: `"uncolored": true` needs an effect with `supportsUncolored()` (magmatic, animated_texture, end_portal, echoing, slime, pulsing). Only source:
  milk bucket + 1 colored dust of it (`UncoloredDustRecipe`) = dust with only `trimsgalore:style`; smithing gives `{palette: None, style}`.
- Smithing: `DustTrimRecipe` (one JSON per vanilla pattern) writes `trimsgalore:trim` with `Blend` and removes
  `minecraft:trim`; a vanilla trim drops ours (`SmithingTrimRecipeMixin`).

## Rendering (client)
- `Ref` palettes use vanilla `PalettedTextureManager`; `Colors`/`Blend` use our LRU `CustomTrimTextureCache` (vanilla's
  atlas can't evict), keyed by kind (`TRIM` | `DUST_ICON`), base texture and palette (or style frame keys), 32 MiB,
  cleared on reload. `BlendPaletteResolver`: vanilla `Palette.load`, per-index OKLab blend (one material = its palette),
  material-only `trim_overrides`, own `EquipmentAssetManager` copy; memoized, cleared on reload.
- Armor: `EquipmentLayerRendererMixin`; icons: Fabric model wrappers in `client/model`. Dust icon: vanilla `item/redstone`
  read at runtime (never copied), shades ranked by Rec.709 luminance.
- Style effects share one clock (`StyleRenderer`, game time; tests pin it with `overrideClock`). No custom shaders except
  Voided's (below). All effects animate on armor, icons, held/dropped items and the dust icon.
  - Glowing: full-bright (armor: the mixin's light argument; items: quad emission; GUI is always full-bright).
  - Pulsing: palette shift, never light; bright shades slide toward index 7 in OKLab, quantized to 1/4 steps; palettes
    lighter than OKLab L 0.25 at index 7 also lose `(s/7)(L7 - 0.25)` so they pulse to near-black. Uncolored: the
    `RainbowRamp` palette (L 0.93..0.29) of OKLab hue 29/60/105/145/200/262/320, index `floor(t/period+0.5) mod 7`
    (swaps at the darkest point), then the same shift (`StyleRenderer.pulsedPalette`).
  - Slime (`client/render/slime`): trim texture recolored per frame (`SlimeKey`: base, palette/uncolored, 32 phases per
    period): triangle wave of `BodyMap.bodyY/band - t/period` mixed with the texel's own shade; uncolored = rainbow hue.
  - Twinkling (`client/render/overlay`): second full-bright translucent pass, a white alpha mask computed from `sparkles_per_tick`/
    `sparkle_ticks` (`TwinklingMask`: seeded by pixel + cycle, never repeats). Frame keys are `long` steps; cache keeps few.
  - Magmatic / animated_texture (`client/render/lava`): the trim texture recolored per frame from a vanilla animated
    texture read at runtime (value = luminance, shade from the palette in OKLab; magmatic adds hot spots). Gateway =
    `animated_texture` on `block/nether_portal`, block-light floor 11. Uncolored = the texture's own colors.
  - Voided (`client/render/voided`, end_portal): vanilla's `rendertype_end_portal.fsh` is read from resources at runtime
    and patched (`VoidedShaderPatch`): `COLORS` becomes a 32x1 color strip on `Sampler2` (16-bit per channel). Colors
    (`VoidedColors`): layer i = palette shade `round(7 - i*7/15)`, peak channel matched to vanilla's x brightness;
    uncolored = vanilla's colors (parsed from the same source; nothing Mojang is committed). Geometry is the mask:
    `TrimTexelMesh`, a quad per opaque texel on its cube face (worn; view-offset layering 2) or a texel slab (items).
  - Voided pipeline (`VoidedPipeline`, no mixin): public `PipelineCache.insert`; `ensureCompiled` swaps the cache out and
    back (no getter), recompiles on shader reload; failure logs once and draws the ordinary trim; Iris uses `END_PORTAL`.
  - Echoing (`client/render/echoing`): `block/sculk`'s 8 colors ranked by luminance = palette shades. Lit base = the trim
    texture (`EchoKey`); specks and blooms = full-color frames in the twinkling overlay pass (`EchoingShading`). Blooms
    (`EchoBlooms`, pure): sounds, entity hits, damage; a live trigger gives a wearer its own overlay, passive echoes 4 groups.
- Designs (`DesignShader`, pure): local shading per piece (`PieceSurface`), tuned by eye 2026-11-10; pinned cells exact.

## Mixins (5; data/API routes first, each documented in its file)
- `EquipmentLayerRendererMixin`: armor trim; style light, texture swaps (pulsing, slime, magmatic), the twinkling overlay
  pass, Voided's mesh. `LivingEntityDamageEventMixin`: Echoing hit blooms. `RenderTypeAccessor`: invoker for package-private
  `RenderType.create`. `ResultSlotMixin`: mortar Unbreaking. `SmithingTrimRecipeMixin`: a vanilla trim drops ours.

## Testing notes
- Client classes and the MC client jar's assets are on the JUnit classpath: pure render logic is tested in `src/test`.
- GameTests: assert with `helper.assertTrue`/`fail`; craft via `CraftingMenu` + `ContainerLevelAccess.create`
  (`NULL` never recalculates); shift-click via `clicked(QUICK_MOVE)`.
- Client GameTests (`./gradlew runClientGameTest`, local, not in `build`): GPU readback is async (start on the render
  thread, then `waitFor`); icon comparisons ignore RGB at alpha 0; call `world.getConnection().waitForChunksRender()`
  before a world shot; compare trimmed shots against an untrimmed one. Screenshots land in `build/run/clientGameTest/`
  and are wiped by the next run (don't run it from a shell whose cwd is inside that folder).
- Tools: `javap` in `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars under `~/.gradle/caches/fabric-loom/minecraftMaven`.
  Tooltips: Fabric `ItemComponentTooltipProviderRegistry.addLast` (26.3 shows only vanilla components).
