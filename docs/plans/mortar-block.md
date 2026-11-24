# Mortar block: replace the crafting-grid mortar

## Design (settled with the user, 2026-11-23)
Replaces the crafting-grid mortar item (`MortarRecipe` family: blend, style, glow, special).
- **Physical, no GUI.** Right-click a placed mortar with an item: one goes into the bowl (max 8 items, shown on the
  block). Sneak + right-click with an empty hand: the last item comes back out. Right-click with an empty hand:
  grind one step (particles + sound). About 2 steps per item in the bowl (8 items = 16 clicks); the block shows
  progress. When done the product pops out on top and the bowl empties.
- **One place for every mortar recipe:** blending materials/dust into dust (N items -> N dust, as now), style
  (1 dust + 1 additive), glow (dust + glow ink), special (dust + stylish gem). Same results, knowledge gates and
  shard costs as the current grid recipes. The crafting-grid mortar recipes go away.
- **Invalid contents:** grinding refuses and sends one chat line that says why (e.g. "Styling takes exactly 1 dust
  + 1 additive", "Needs knowledge N", "Already glows"). Nothing is consumed.
- **Item:** the mortar item becomes the block's item (same id, same recipe), no durability.
- **Look:** placeholder model/texture first; the real look goes to the workbench for review (cosmetics rule).

## As built
- `mortar/MortarRules` (pure, JUnit `MortarRulesTest`), `MortarBlock`, `MortarBlockEntity`, `Mortars`; client
  `client/mortar/MortarRenderer` + `MortarSpin`.
- Look (user, approved in the workbench 2026-11-23): bowl = vanilla `block/deepslate_tiles` read at runtime; the flint-toned
  pestle is its own extra model (`models/block/mortar_pestle.json`). Items stand upright (FIXED, 4 px) as spokes on the floor
  and sink into the floor in whole pixels as the grind progresses (cropped at the floor, `FloorCrop`; nothing below the 1 px base). A client-only spring spins
  pestle + items (+1 turn + 137.5 deg per step, per block entity).
- Only mortar ingredients go into the bowl (materials, dust, additives, glow ink sac, stylish gem); anything else is
  used as usual. Changing the contents restarts the grind. Refusal lines: at most one per player per second.
- Removed: recipes `trimsgalore:mortar_blend`, `style_dust`, `glow_dust`, `special_dust` (and their serializers),
  `ResultSlotMixin`, the mortar's durability/enchantability (`#minecraft:enchantable/durability` entry). The styling
  JSON's `shard_count`/`special_count` knobs went with `style_dust.json`; the costs are fixed in code (0 shards,
  1 gem for restyling special dust).
- Art: `textures/block/mortar_and_pestle_pestle.png` is the pestle texture recolored to flint's tones; the item texture is unchanged.
