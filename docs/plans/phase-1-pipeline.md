# Phase 1 - custom trim pipeline (spec)
_Drafted 2026-11-08 against MC 26.3 / Fabric API 0.165.2. Parent plan: `design.md`._

Done when: vanilla trims render pixel-identical through our path (armor + item icon), and an item carrying a
hard-coded test palette renders correctly on worn armor, in the inventory and when dropped/held.

## What 26.3 already does (findings, from the deobfuscated jars)
- Trims are now **runtime-paletted**, not baked. `TrimMaterial(paletteId, description)`;
  `TrimPattern(assetId, description, decal)`. Palettes are 8x1 PNGs under `textures/palettes/` (base:
  `trim_base`, materials: `trim/<name>`, incl. `*_darker`). Trim textures carry `.mcmeta`
  `{"palette": {"base_palette": "trim_base"}}`.
- Armor: `EquipmentLayerRenderer` -> `TrimTextureKey(trim, layerType, equipmentInfo).getOrPrepareTexture()`
  -> `PalettedTextureManager.getOrPrepare(baseTexture, paletteId)`. Equipment JSON `trim_overrides` can swap
  palette/texture per material (that is how iron-on-iron gets `iron_darker`).
- `PalettedTextureManager` (client, reload listener): `NativeImage.mappedCopy(PaletteMapping)` into a
  `DynamicAtlasTree` atlas, overflow textures when full. Handles live in a plain map until resource reload;
  atlas slots can't be freed. Palettes are only those loaded from resource packs, keyed by id.
- Item icons are still **baked**: `items` atlas `paletted_permutations` (4 item trim textures x 16 palettes) +
  `select` on `trim_material` per armor item. A palette not known at resource load has no icon.
- Fabric API hooks worth using: `WrapperUnbakedItemModel`/`WrapperBakedItemModel` (model-loading-api) to wrap
  armor item models; `ArmorRenderer` replaces whole-item rendering, so it is not a fit.

## Design
**Data (common, `trim` package).**
- `TrimPalette`: exactly 8 ARGB colors, validated. `PaletteSource` = `Ref(Identifier)` (a resource palette,
  e.g. `minecraft:trim/gold`) or `Colors(TrimPalette)`. The server never sees resource palettes' pixels, so
  vanilla materials stay as refs.
- Component `trimsgalore:trim` = `{pattern: Holder<TrimPattern>, palette: PaletteSource, style: optional
  (empty in phase 1)}`. Codec + `StreamCodec`, synced like any component.
- Vanilla items keep `minecraft:trim`; we add ours only when vanilla can't express the trim (custom palette
  now, dust/styles/designs later). If both are present, ours wins. No data migration; uninstalling the mod
  leaves vanilla trims intact.
- `TrimResolver.resolve(stack) -> Optional<ResolvedTrim>` is the one entry point: reads ours, else converts
  `minecraft:trim` to `{pattern, Ref(material.paletteId)}`. Render code only ever sees `ResolvedTrim`.

**Textures (client, `client/render` package, isolated for a NeoForge port).**
- `Ref` palettes -> delegate to vanilla `PalettedTextureManager` (same pixels by construction, honors
  `trim_overrides` and resource packs).
- `Colors` palettes -> our `CustomTrimTextureCache`: key `(baseTexture, palette)`, build with vanilla
  `PaletteMapping.create(base, target)` + `NativeImage.mappedCopy`, one `DynamicTexture` per entry (armor
  layers are 64x32, icons 16x16), LRU-bounded (start at 256 entries, configurable), cleared on reload.
  Our own cache because vanilla's atlas can't evict.
- Darker variant for custom palettes: none in phase 1 (decided; phase 2 revisits).

**Armor rendering.** One minimal mixin in `EquipmentLayerRenderer`: where it reads the stack's trim, use
`TrimResolver` instead, and where it gets the `TrimTextureKey` handle, return our cache's handle for
`Colors` palettes. Exact injection points are step 3's spike (read `renderLayers` bytecode first).

**Item icons.** Wrap every armor item's model with a `WrapperBakedItemModel` that, when the resolved
palette is `Colors`, renders the base model plus a trim layer from our cache. `Ref` palettes fall through to
the vanilla baked model untouched. Risk: item layers normally sample the items atlas; a runtime texture needs
its own render type in the item submit path. Spike before building on it (step 4).

**Test hooks.** `TrimsGaloreTestPalettes.HOT_PINK` (hard-coded 8 colors) and a dev-only command
`/trimsgalore trim <pattern> <palette|test>` that sets our component on the held item.

## Steps (one PR each)
1. Data: `TrimPalette`, `PaletteSource`, component registration + codecs, `TrimResolver`. JUnit: codec and
   stream round trips, palette validation (wrong length, bad values). GameTest: component set on a chestplate
   survives save/load and resolves; vanilla `minecraft:trim` resolves to a `Ref`.
2. Custom texture cache: build/evict/clear-on-reload. JUnit: mapping output for a synthetic 8-color base +
   target equals expected pixels; LRU bound holds.
3. Armor: resolver + mixin; custom palettes render on worn armor (manual check under `runClient` with the
   test command, screenshot in PR).
4. Item icon spike, then implementation: wrapped models, custom palettes in inventory/hand/dropped.
5. Pixel-identity test: client GameTest that, for every vanilla pattern x palette x layer, compares our path's
   pixels with vanilla's handle. Needs `enableClientGameTests = true` (real client, slower; local only).

## Decisions (user, 2026-11-08)
- Vanilla items keep `minecraft:trim`; `trimsgalore:trim` is added only when vanilla can't express the trim.
- No darker variant for custom palettes in phase 1; phase 2 decides it (dust knows its inputs).
- Step 5 uses client GameTests (`enableClientGameTests = true`).
- If the item-icon spike fails, a minimal documented mixin in the item layer render path is acceptable.
