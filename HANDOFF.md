# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 2 (dust): spec `docs/plans/phase-2-dust.md` (#11), mockup https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx.
Steps 1-4 merged (#13-#16); step 5 (dust icon) with worker `phase2-step5-dust-icon`. Phase 1 complete.

## Decisions for this phase (and why)
- MC 26.3 (latest release, checked 2026-11-08), Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap,
  MC is unobfuscated), Java 25. Mod id `trimsgalore`, package `io.github.mackle449.trimsgalore`, MIT.
- Loader: Fabric - simpler render hooks, Sodium/Iris audience; render code isolated to keep a NeoForge port open.
- Feature order: pipeline -> dust -> styles -> trim designer. Armor only first. Rules: `docs/plans/design.md`.
- Phase 2: dust stores composition (material keys, weights sum 840), never a palette: the server has no
  palette colors. Client blends in linear RGB, per armor piece honoring each input's palette `trim_overrides`.
  Mortar = crafting-grid tool (mortar + 1-8 inputs), -1 durability per craft; inputs = any
  `provides_trim_material` item or dust.
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-09 #16 step 4: `BlendPaletteResolver` (vanilla `Palette.load`, own `EquipmentAssetManager` copy), pixel-exact
- 2026-11-09 #15 step 3: `DustTrimRecipe` (18 checked-in JSONs), `SmithingTrimRecipeMixin`, trim tooltip

## Next
1. Review + merge step 5 PR (runtime-remapped redstone icon); then close phase 2 (graduate decisions, plan phase 3).

## Open questions (for the user)
- Style list/rules; misc features.

## Gotchas / don'ts
- Data formats (#4): palette = 8 ARGB ints (hex `#RRGGBB`/`#AARRGGBB` accepted, encoded as ints);
  PaletteSource wire ids are fixed (REF=0, COLORS=1, BLEND=2; never reorder); bare id string decodes to Ref.
- 26.3: `ArmorTrim.material()/pattern()`, `TrimMaterial.paletteId()`; trims runtime-paletted, icons baked.
- GameTests: `helper.assertTrue`/`fail`; crafting via `CraftingMenu` + `ContainerLevelAccess.create` (NULL never
  recalculates), shift-click via `clicked(QUICK_MOVE)`. Crafter block: no Unbreaking (no level), accepted.
- Cache API: `CustomTrimTextures.cache().getOrBuild(resources, base, TrimPalette)` -> `Optional<Entry>` (a
  `PalettedTextureManager.Handle`). Empty = fall back; never retain an Entry across frames/reloads. ARGB, alpha honored.
- Tooltips: Fabric `ItemComponentTooltipProviderRegistry.addLast` (26.3 shows only vanilla components).
- Client classes are on the JUnit test classpath (build.gradle), so pure render logic is testable in src/test.
- Custom trims skip vanilla's memoized lookup and ignore `trim_overrides` (Blend will honor palette ones, step 4).
- Icons: wrapper applies to items with a `select` on `trim_material`; base texture is per equipment slot
  (`trims/items/<slot>_trim`, no `.mcmeta` -> cache defaults base palette to `trim_base`). A `Ref` palette in our
  component without `minecraft:trim` shows no icon trim. Texture ids are recycled (render types bind by id).
- Client GameTests: `./gradlew runClientGameTest` (local only, not in `build`); readback callbacks are async
  (start on render thread, waitFor); locate items-atlas sprites by `getU0/getV0`; icon compare ignores RGB at alpha 0.
- `javap` is at `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars in `~/.gradle/caches/fabric-loom/minecraftMaven`.
