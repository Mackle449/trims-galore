# Architecture
Permanent decisions and gotchas; specs in `docs/plans/` hold the why (styles: `phase-3-styles.md`). Updated 2026-11-09 (phase 3 closed).

## Platform
- MC 26.3, Fabric Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap), Java 25. Mod id `trimsgalore`,
  package `io.github.mackle449.trimsgalore`, MIT. Repo `Mackle449/trims-galore` (private).
- Fabric for simpler render hooks and the Sodium/Iris audience. Render code stays in `client/render` and
  `client/model` so a NeoForge port stays possible. Feature order: pipeline, dust, styles, trim designer.

## Data (common)
- A trim is `trimsgalore:trim` = `{pattern, palette: PaletteSource, style: optional holder}`. Vanilla items keep
  `minecraft:trim`; ours is added only when vanilla can't express it, and wins when both exist.
  `TrimResolver.resolve(stack)` is the one entry point; render code only sees `ResolvedTrim`.
- `PaletteSource` wire ids are fixed forever (never reorder or reuse): `Ref(paletteId)` 0 (resource palette),
  `Colors(TrimPalette)` 1 (8 ARGB ints), `Blend(DustComposition)` 2, `None` 3 (no palette: only an `uncolored`
  style draws it, else the trim_base gray). A bare id string decodes to `Ref`.
- Dust: `trimsgalore:dust` = `DustComposition`, a sorted map `ResourceKey<TrimMaterial> -> weight`: 1-16 entries,
  weights > 0, sum exactly 840 (LCM of 1..8). `blend` counts each input as one part, rounds by largest remainder,
  caps at 16 by dropping the smallest. It stores a composition, never a palette: **the server has no palette
  colors** (palettes are PNGs in resource packs), so packs recolor dust consistently.
- Styles: dynamic registry `trimsgalore:trim_style` (JSON under `data/<ns>/trimsgalore/trim_style/`:
  `additive`, `effect`, `description`, effect params). Effects are code, styles are data. Dust carries the style in
  its own component `trimsgalore:style` (`trimsgalore:dust` stays a bare composition); smithing copies it into
  `trimsgalore:trim.style` (wire = id). An additive may not be a trim material; an item matching two styles is a
  datapack error (log once, first by id wins).
- Mixing (`MortarBlendRecipe`): mortar + 1-8 parts (trim materials or dust) = that many dusts; any additive = no match.
  Output keeps a style only if every part is dust of that style (any other part = unstyled); uncolored dust = no match.
- Styling (`StyleDustRecipe`): mortar + 1 dust + 1 additive = 1 dust, same composition, the additive's style (replaces
  any; same style = no match); mortar -1; uncolored dust takes only an `uncolored` style. Stateless: additives resolve via the level or `TrimStyles.registries()`.
- Uncolored dust (only `trimsgalore:style`; smithing gives `{palette: None, style}`): a style may set `"uncolored": true`
  if its effect `supportsUncolored()` (codec rejects it elsewhere). Only source: milk bucket + 1 colored dust of such a
  style (`UncoloredDustRecipe`, no mortar, bucket returned). Tooltips: dust "Uncolored", armor "Material: Magma" / "Material: Portal" (key `item.trimsgalore.trim.uncolored.<style>`).
- Smithing: `DustTrimRecipe` (one JSON per vanilla pattern) writes `trimsgalore:trim` with `Blend` and removes
  `minecraft:trim`; a vanilla trim drops ours (`SmithingTrimRecipeMixin`).
- Mortar: loses 1 of 64 durability per craft; Unbreaking and Mending via `#minecraft:enchantable/durability`, not
  repairable. The Unbreaking roll needs a level (`ResultSlotMixin`); the crafter block has none (accepted).

## Rendering (client)
- `Ref` palettes use vanilla `PalettedTextureManager`; `Colors` and `Blend` palettes use our LRU
  `CustomTrimTextureCache` (vanilla's atlas can't evict), keyed by kind (`TRIM` | `DUST_ICON`), base texture and
  palette (or mask/frame/animation keys for styles), bounded to 32 MiB (w*h*4 per texture), cleared on reload.
- `BlendPaletteResolver`: reads palettes with vanilla `Palette.load`; blends per index in OKLab (alpha linear; one
  material reproduces its palette exactly); honors material-only `trim_overrides` (darker variants), ignores pattern
  and texture overrides; uses its own `EquipmentAssetManager` copy (vanilla's is private); memoized, cleared on
  reload or registry change.
- Armor goes through `EquipmentLayerRendererMixin`; icons through Fabric model wrappers in `client/model` (no
  mixin). Trimming Dust icon: vanilla `item/redstone` read at runtime (never copied), shades ranked by Rec.709
  luminance (n <= 8 -> index round(r*7/(n-1)); n > 8 -> 8 luminance bins), alpha 0 unchanged.
- Style effects share one clock (`StyleRenderer`, game time, so all pieces sync; tests pin it with `overrideClock`).
  No custom shaders (Iris compatibility). All effects animate on armor, icons, held/dropped items, dust icon.
  - Glowing: full-bright light (armor: the mixin's light argument; items: quad emission; GUI is always full-bright).
  - Pulsing: palette shift, never light. Bright shades slide toward index 7 and back (OKLab, alpha linear),
    quantized to 1/4 steps (29 palettes) for the cache; a `Ref` is read as colors first. Shift 0 = the unstyled trim.
    If the palette's index 7 is lighter than OKLab L 0.25 (`PULSE_FLOOR_LIGHTNESS`), all colors also lose
    `(s/7)(L7 - 0.25)` lightness, so flat and light palettes still pulse to near-black (user, 2026-11-10).
  - Twinkling (`client/render/overlay`, pure `OverlayMask`): a second full-bright translucent pass with a white
    alpha-mask frame; worn type = `entity_translucent` + armor layering. Samples the committed loop
    `textures/overlay/twinkling.png` (32x32 x 32 frames, `.mcmeta` interpolate; the style's `animation` names it, so
    packs can replace it). Tint = palette index 0, flared near-white in OKLab. Generated by
    `TwinklingAnimationGenerator` (`./gradlew generateTwinklingAnimation`); a JUnit test fails on drift.
  - Magmatic (`client/render/lava`): not an overlay; the trim texture is recolored per frame from vanilla lava
    (`lava_flow`/`lava_still`, read at runtime by `LavaAnimations`, never copied), full-bright. Value = contrast-stretched
    luminance, shade from the palette in OKLab, hot spots toward `#FF8018`; base supplies alpha only. Uncolored = the texture's colors (`RawLavaKey`).
  - Gateway = `animated_texture` (`source`, `speed`, `light`) on `block/nether_portal`, light 11 (`Look.glow` = 11/15):
    same machinery, no hot spot (`hot=false`), trim shades ignored. Magmatic stays its own record (pixel-identical).
- Designs (`DesignShader`, pure): shades per piece on its folded cube (`PieceSurface`; neighbors cross face seams),
  fully local (disjoint drawn regions never affect each other). Thin strokes ramp in shade from dark anchors (tips,
  corners, junctions; 4-step capped BFS), thick areas (a drawn 2x2 around the cell) run a top-left-light diagonal
  gradient; a per-face cylinder wrap light is added, then one smoothing pass, structured hash noise (damped on and
  next to anchors) and sparse glints on light cells. Pinned cells exact. Tuned by eye with the user (2026-11-10)
  from a Python prototype; the constants and steps are documented in the class javadoc, and the Workbench ports it.

## Mixins (4; data/API routes first, each documented in its file)
- `EquipmentLayerRendererMixin`: armor trim; applies style *light* (not color), swaps the texture for pulsing and
  magmatic, adds the overlay pass for twinkling.
- `RenderTypeAccessor`: invoker for package-private `RenderType.create` (the overlay render type).
- `ResultSlotMixin`: mortar Unbreaking. `SmithingTrimRecipeMixin`: a vanilla trim drops ours.

## Testing notes
- Client classes are on the JUnit classpath, so pure render logic is tested in `src/test`.
- GameTests: assert with `helper.assertTrue`/`fail`; craft via `CraftingMenu` + `ContainerLevelAccess.create`
  (`NULL` never recalculates); shift-click via `clicked(QUICK_MOVE)`.
- Client GameTests (`./gradlew runClientGameTest`, local, not in `build`): GPU readback is async (start on the render
  thread, then `waitFor`); find items-atlas sprites by `getU0/getV0`; icon comparisons ignore RGB at alpha 0; call
  `world.getConnection().waitForChunksRender()` before a world shot; world shots hold noise between shots, so take
  a second untrimmed shot and keep equal pixels, or compare trimmed shots. Screenshots land in
  `build/run/clientGameTest/` and are wiped by the next run.
- Tools: `javap` in `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars under `~/.gradle/caches/fabric-loom/minecraftMaven`.
- Tooltips: Fabric `ItemComponentTooltipProviderRegistry.addLast` (26.3 shows only vanilla components).
