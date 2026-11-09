# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 1 (`docs/plans/phase-1-pipeline.md`) complete: steps 1-5 merged (#4, #5, #7, #9, #10). Next: design phase 2
(mortar & pestle / trimming dust, `docs/plans/design.md`) with the user, then write its spec.

## Decisions for this phase (and why)
- MC 26.3 (latest release, checked 2026-11-08), Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap,
  MC is unobfuscated), Java 25. Mod id `trimsgalore`, package `io.github.mackle449.trimsgalore`, MIT.
- Loader: Fabric - simpler render hooks, Sodium/Iris audience; render code isolated to keep a NeoForge port open.
- Feature order: custom trim pipeline -> mortar & pestle/trimming dust -> styles -> custom trim designer
  (trimming station). Armor only first. Details and rules: `docs/plans/design.md`.
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-09 #10 phase 1 step 5: local-only client GameTest `TrimPixelIdentityClientGameTest` (+ `GpuReadback`,
  `PixelImage`): GPU readback, armor 576 + icons 64 exact, screenshot pair; asserts its own counts
- 2026-11-08 #9 phase 1 step 4: item icons via Fabric AfterBakeItem wrapper (`client/model`), no mixin; quads
  carry `RenderTypes.itemCutout(textureId)`; `ItemTrimGeometry` ports vanilla extrusion; cache ids from `IdPool`
- 2026-11-08 #7 phase 1 step 3: EquipmentLayerRendererMixin (wraps `ItemStack.get(TRIM)` + `Function.apply`
  ord 1, synthetic ArmorTrim w/ sentinel material), helper `ArmorTrimTextures`, dev `/trimsgalore trim`, HOT_PINK

## Next
1. Phase 2 design talk with the user (dust inputs, darker variant for custom palettes), then spec + dispatch.
2. PR #8 (after_merge `.\gradlew.bat`) still open: needs the user's merge.

## Open questions (for the user)
- Style list/rules; misc features; art approach (placeholders first?).

## Gotchas / don'ts
- Data formats (#4): palette = 8 ARGB ints (hex `#RRGGBB`/`#AARRGGBB` accepted, encoded as ints);
  PaletteSource wire ids are fixed (REF=0, COLORS=1; never reorder); bare id string decodes to Ref.
- 26.3 accessors: `ArmorTrim.material()/pattern()`, `TrimMaterial.paletteId()`.
- GameTests: assert with `helper.assertTrue`/`fail`, not plain Java asserts.
- 26.3 trims are runtime-paletted (`PalettedTextureManager`); item icons still baked. See phase-1 spec.
- Step 2 API: `CustomTrimTextures.cache().getOrBuild(resources, baseTexture, TrimPalette)` -> `Optional<Entry>`
  (Entry implements `PalettedTextureManager.Handle`). Empty = fall back; never retain an Entry across frames or
  reloads (evict/clear closes it). Colors are ARGB end-to-end; alpha is honored (0x00RRGGBB is invisible).
- Client classes are on the JUnit test classpath (build.gradle), so pure render logic is testable in src/test.
- Custom trims skip vanilla's memoized trim lookup and ignore `trim_overrides` (material-keyed), by design.
- Icons: wrapper applies to items with a `select` on `trim_material`; base texture is per equipment slot
  (`trims/items/<slot>_trim`, no `.mcmeta` -> cache defaults base palette to `trim_base`). A `Ref` palette in our
  component without `minecraft:trim` shows no icon trim. Texture ids are recycled (render types bind by id).
- Client GameTests: `./gradlew runClientGameTest` (local only, not in `build`); readback callbacks are async
  (start on render thread, waitFor); items-atlas sprites are located by `getU0/getV0`, not `getX/getY`.
  Icon compare ignores RGB under alpha 0 (vanilla atlas keeps it, ours is 0).
- `javap` is at `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars in `~/.gradle/caches/fabric-loom/minecraftMaven`.
