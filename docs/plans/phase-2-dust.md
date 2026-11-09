# Phase 2 - mortar and pestle, trimming dust (spec)
_Drafted 2026-11-09 against MC 26.3 / Fabric API 0.165.2. Parent plan: `design.md`. Builds on `phase-1-pipeline.md`._

Done when: a mortar and pestle in the crafting grid blends 1-8 trim-material items and/or dusts into trimming
dust. The dust trims armor at the smithing table, and the trim renders on worn armor and on the item icon. Dust
made only from gold looks pixel-identical to a vanilla gold trim, including gold-on-gold armor (darker palette).

## Constraint that shapes everything (finding, 2026-11-09)
The server has no palette colors. Palettes are 8x1 PNGs in resource packs, and `TrimMaterials$Palette` holds
only ids. So dust stores its **composition**, never a palette. The client blends the input palettes at render
time. Side effects: resource packs recolor dust consistently, and `trim_overrides` (darker variants) can be
applied per input material.

## Decisions (user, 2026-11-09)
- Mortar and pestle is a **crafting-grid tool**: the mortar plus 1-8 inputs (exactly the 9 slots), and the
  mortar is returned. No block or screen in this phase.
- The mortar has **durability**: it loses 1 per craft, whatever the input count, and breaks at 0 (no remainder).
  Its recipe is shaped: flint on top, bowl in the center, 5 blackstone around and beneath it:
  ```
  " F "    F = minecraft:flint
  "KBK"    B = minecraft:bowl
  "KKK"    K = minecraft:blackstone
  ```
- Valid inputs: **any item with `minecraft:provides_trim_material`** (so modded and datapack materials work),
  plus trimming dust.
- Darker variant: **blended per armor piece**. For the equipment asset being rendered, each input material uses
  its `trim_overrides` palette if it has one, otherwise its normal palette. Nothing extra is stored.
- Dust shows its composition in the tooltip. Dusts stack only when their compositions are equal.

## Defaults (coordinator; veto any)
- Blend math: per-index weighted average in **OKLab** (sRGB -> linear -> OKLab -> average -> back); alpha is
  averaged linearly. Why: perceptual, even lightness, cleaner mixes; chosen over pigment mixing on 2026-11-09.
- Weights are whole numbers summing to **840** (the LCM of 1..8), so 1-8 equal parts are exact. A re-blend that
  doesn't divide evenly is rounded by largest remainder, so the sum stays 840. Zero weights are dropped.
- A composition holds at most **16 materials**. Past that, the smallest weights are dropped and the rest
  renormalized. This keeps the network and NBT payloads bounded.
- Mortar durability is **64 crafts**. **Unbreaking** can be applied (user, 2026-11-09): the mortar gets the
  `enchantable` component (table + anvil) and joins `#minecraft:enchantable/durability`. No repair yet: no
  `repairable` component, so the anvil can't repair it. Mending is allowed too (user, 2026-11-09: it comes
  with the shared tag). Spike: 26.3 rolls Unbreaking in `EnchantmentHelper.processDurabilityChange(ServerLevel, ...)`, but
  `getRemainingItems` has no level. Find a level-aware hook (crafting result take) before falling back to a
  minimal documented mixin.
- Art: original placeholder textures for `mortar_and_pestle` and `trimming_dust`. The dust icon is tinted at
  runtime from its blended palette.

## Design
**Data (common, `trim` package).**
- `DustComposition`: a sorted map `ResourceKey<TrimMaterial> -> int weight` (sum 840, 1-16 entries, validated).
  It is keyed by `ResourceKey`, not `Holder`, so the codecs stay registry-free like `PaletteSource`. Pure
  functions:
  - `of(material)`: a single material at 840.
  - `blend(List<DustComposition>)`: each input counts as one part.
  - Rounding and capping as above.
- Component `trimsgalore:dust` = `DustComposition` (Codec + StreamCodec) on the `trimming_dust` item.
- `PaletteSource.Blend(DustComposition)`, wire id **2** / name `blend`. REF=0 and COLORS=1 stay unchanged.
- Smithing writes `trimsgalore:trim {pattern, palette: Blend(composition)}` onto the armor. It never writes
  `minecraft:trim` (vanilla can't express a dust trim).
- Tooltip: dust and dust-trimmed armor list materials by `TrimMaterial.description()` with percentages,
  largest first. Unknown keys (material removed by a datapack) are skipped. A composition with nothing
  resolvable shows no trim and falls back the same way an empty cache result does.

**Crafting (common).**
- `MortarBlendRecipe extends CustomRecipe` with type `trimsgalore:mortar_blend`, enabled by one recipe JSON so
  datapacks can disable it.
- Matches exactly one mortar plus 1-8 inputs, each a trim-material provider or a dust.
- Output: `trimming_dust` x (number of inputs), carrying the blended composition.
- The mortar stays in the grid with 1 damage added, via `getRemainingItems`; at 0 durability it leaves nothing.

**Smithing (common).**
- `DustTrimRecipe` has type `trimsgalore:smithing_dust_trim` and the same shape as vanilla `SmithingTrimRecipe`
  (template, base, addition = dust, pattern holder). One JSON per vanilla pattern, produced by Fabric datagen
  (check the output in). Vanilla trim recipes don't match dust (it doesn't provide a trim material), so there is
  no conflict.

**Rendering (client, `client/render`).**
- `BlendPaletteResolver.resolve(composition, equipmentAssetId?) -> Optional<TrimPalette>`.
  - Step 1: material key -> registry `TrimMaterial.paletteId()`.
  - Step 2: if the equipment asset has a `trim_overrides` entry for that material, use its palette instead.
  - Step 3: read the palette's 8 colors from resources.
  - Step 4: blend in linear RGB.
  - Results are memoized per (composition, asset) and cleared on resource reload.
  - Spike: how to read a resource palette's pixels in 26.3, via `PalettedTextureManager` or the resource
    manager directly.
- The resolved palette goes into the existing `CustomTrimTextures` cache unchanged. Blend is just a new way to
  produce a `TrimPalette`.
- Armor: the step 3 mixin path already knows the equipment asset; pass it through.
- Icons: use the armor item's `equippable` asset id for overrides, matching vanilla's darker icon selection.
- This relaxes phase 1's "custom trims ignore `trim_overrides`" rule: Blend honors **palette** overrides per
  material. Texture overrides stay ignored.

## Steps (one PR each)
1. **Data.**
   - `DustComposition` with blend, rounding and cap; the `trimsgalore:dust` component; `PaletteSource.Blend`.
   - `trimming_dust` and `mortar_and_pestle` items with placeholder art, lang entries and the tooltip.
   - JUnit: blend math (equal parts exact, 1 dust + 1 item = 50/50, nested re-blends sum to 840, cap at 16),
     codec and stream round trips, wire id 2.
   - GameTest: the dust component survives save/load.
2. **Mortar recipe.**
   - `MortarBlendRecipe`, its JSON and the mortar's own recipe.
   - GameTest via `CraftingInput`: counts 1-8, re-blend weights, a non-material input rejected, two mortars
     rejected, mortar returned with +1 damage, Unbreaking III sometimes skips the damage, a mortar on its last use breaks (empty remainder).
3. **Smithing.**
   - `DustTrimRecipe`, datagen for every vanilla pattern.
   - GameTest: template + chestplate + dust -> `trimsgalore:trim` with `Blend`, and the dust is consumed.
4. **Rendering.**
   - Resolver spike, then implementation for armor and icons.
   - JUnit: linear-RGB blend of synthetic palettes; override selection.
   - Client GameTest (extend `TrimPixelIdentityClientGameTest`):
     - pure-gold dust on iron armor matches vanilla gold pixels;
     - pure-gold dust on gold armor matches vanilla gold-darker pixels;
     - a 50/50 mix differs from both.
5. **Dust icon: a reskinned redstone dust, paletted at runtime** (user, 2026-11-09).
   - Our repo must not ship Mojang textures, so the vanilla redstone texture is never copied. At runtime the
     client reads `minecraft:textures/item/redstone.png` from its own resources, so resource packs apply.
   - Each opaque shade is remapped to one index of the dust's blended palette (vanilla 26.3 has 7 opaque shades
     plus transparent; checked locally). Shades are ranked by Rec.709 luminance, brightest first.
     n <= 8 shades: rank r -> index round(r*7/(n-1)) (n = 1 -> 0); n > 8: 8 equal luminance bins.
     Alpha-0 pixels are unchanged; other alpha is scaled by the palette's.
   - Palette: `BlendPaletteResolver.resolve(composition, Optional.empty())` (no armor overrides). A dust
     without a composition, or one that doesn't resolve, shows the original placeholder texture.
   - Render: an item model wrapper for `trimming_dust`, the same approach as the armor icons
     (`client/model`), drawing a `CustomTrimTextureCache`-style cached texture keyed by (source texture, palette).
     The cache is cleared on reload. Fallback is the static model.
   - Tests:
     - JUnit: the shade-to-index mapping on a synthetic image (7 shades, more than 8 shades, transparency kept).
     - Client GameTest: a pure-gold dust icon's pixels equal the redstone shape with gold palette colors (by
       readback), and a 50/50 mix differs from both.
     - A screenshot of a few dusts in the inventory.

## Out of scope
Styles (phase 3; the dust component gets a style field then), a mortar block, non-armor items.
