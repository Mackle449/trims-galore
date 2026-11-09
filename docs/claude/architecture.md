# Architecture
Permanent decisions and how the pieces fit. Plans for each phase live in `docs/plans/` (phase specs have the
details and the why). Updated 2026-11-09 when phase 2 closed.

## Platform
- MC 26.3, Fabric Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap; MC is unobfuscated), Java 25.
  Mod id `trimsgalore`, package `io.github.mackle449.trimsgalore`, MIT. Repo `Mackle449/trims-galore` (private).
- Why Fabric: simpler render hooks and the Sodium/Iris audience. Render code stays in `client/render` and
  `client/model` so a NeoForge port stays possible.
- Feature order: pipeline -> dust -> styles -> trim designer. Armor only first (`docs/plans/design.md`).

## Data (common, `trim`)
- A trim is `trimsgalore:trim` = `{pattern, palette: PaletteSource, style: optional}`. Vanilla items keep
  `minecraft:trim`; ours is added only when vanilla can't express the trim. When both exist, ours wins.
  `TrimResolver.resolve(stack)` is the one entry point; render code only sees `ResolvedTrim`.
- `PaletteSource`, with wire ids fixed forever (never reorder or reuse):
  - `Ref(paletteId)` = 0, a resource palette;
  - `Colors(TrimPalette)` = 1, 8 ARGB ints;
  - `Blend(DustComposition)` = 2.

  A bare id string decodes to `Ref`.
- Dust: `trimsgalore:dust` = `DustComposition`, a sorted map `ResourceKey<TrimMaterial> -> weight`.
  - Limits: 1-16 entries, weights > 0, sum exactly 840 (the LCM of 1..8, so 1-8 equal parts are exact).
  - `blend` counts each input as one part, rounds by largest remainder, and caps at 16 by dropping the smallest.
  - It stores a composition, never a palette, because **the server has no palette colors** (palettes are PNGs in
    resource packs). Resource packs therefore recolor dust consistently.
- Applying a trim:
  - Dust at the smithing table (`DustTrimRecipe`, one checked-in JSON per vanilla pattern) writes
    `trimsgalore:trim` with `Blend` and removes `minecraft:trim`.
  - A vanilla trim drops ours (`SmithingTrimRecipeMixin`).
- The mortar and pestle is a crafting-grid tool (`MortarBlendRecipe`): the mortar plus 1-8 inputs (any
  `provides_trim_material` item or dust), giving that many dusts.
  - It loses 1 durability per craft, out of 64.
  - Unbreaking and Mending apply through `#minecraft:enchantable/durability`. It is not repairable.
  - The Unbreaking roll needs a level, hence `ResultSlotMixin`. The crafter block has no level, so no Unbreaking
    there (accepted).

## Rendering (client)
- `Ref` palettes go to vanilla `PalettedTextureManager`. `Colors` and resolved `Blend` palettes go to our LRU
  `CustomTrimTextureCache` (vanilla's atlas can't evict). The cache is keyed by kind (`TRIM` | `DUST_ICON`),
  base texture and palette, and is cleared on reload.
- `BlendPaletteResolver`:
  - reads palettes with vanilla `Palette.load`;
  - blends per index in OKLab (alpha linear): perceptual, even lightness, cleaner mixes; chosen over pigment
    mixing on 2026-11-09; a single material reproduces its palette exactly;
  - honors material-only `trim_overrides` palettes per equipment asset (the darker variants), and ignores
    pattern and texture overrides;
  - uses its own `EquipmentAssetManager` copy, because vanilla's instance is private;
  - memoizes results, cleared on reload or a registry change.
- Armor: one mixin, `EquipmentLayerRendererMixin`. Icons: Fabric model wrappers in `client/model`, no mixin.
- Trimming Dust icon: vanilla `minecraft:item/redstone` read at runtime (never copied; resource packs apply) and
  reskinned with the blend (no armor overrides). Opaque shades are ranked by Rec.709 luminance, brightest first:
  n <= 8 shades -> index round(r*7/(n-1)) (n = 1 -> 0); n > 8 -> 8 equal luminance bins. Alpha 0 is unchanged.
- Style pulsing is a glow pulse (`StyleRenderer`): world renders raise block and sky light toward 15 by
  `glow` (armor: exact, through the mixin's light argument; items: quad light emission, a floor that matches the
  formula in the dark). GUI items are always full-bright, so GUI icons get a color pulse instead; GUI vs world is
  `ItemDisplayContext.GUI` on the item model update.
- Tooltips: Fabric `ItemComponentTooltipProviderRegistry.addLast`, because 26.3 shows only vanilla components.

## Mixins (each documented in its file; data/API routes first)
`EquipmentLayerRendererMixin` (armor trim texture; style light/color on the trim submit), `ResultSlotMixin` (mortar Unbreaking), `SmithingTrimRecipeMixin`
(vanilla trim drops ours).

## Testing notes
- Client classes are on the JUnit classpath, so pure render logic is tested in `src/test`.
- GameTests:
  - assert with `helper.assertTrue`/`fail`;
  - craft via `CraftingMenu` + `ContainerLevelAccess.create` (`NULL` never recalculates);
  - shift-click via `clicked(QUICK_MOVE)`.
- Client GameTests:
  - run with `./gradlew runClientGameTest` (local only, not part of `build`);
  - GPU readback is async (start it on the render thread, then `waitFor`);
  - find items-atlas sprites by `getU0/getV0`;
  - icon comparisons ignore RGB at alpha 0.

  Screenshots land in `build/run/clientGameTest/` and are wiped by the next run. Call
  `world.getConnection().waitForChunksRender()` before a world shot: the horizon is in the compared regions.
- Tools: `javap` is in `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars are under
  `~/.gradle/caches/fabric-loom/minecraftMaven`.
