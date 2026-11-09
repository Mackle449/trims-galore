# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 2 (mortar & pestle / trimming dust): spec `docs/plans/phase-2-dust.md` (#11), 5 steps.
Step 1 merged (#13). Step 2 (mortar recipe) dispatched to worker `phase2-step2-mortar`. Phase 1 complete (#4, #5, #7, #9, #10).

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
- 2026-11-09 #13 phase 2 step 1: dust data, `PaletteSource.Blend` (id 2), items; #12 Mending allowed
- 2026-11-09 #11 phase 2 spec; color mockup https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Next
1. Review + merge step 2 PR when the worker reports; then dispatch step 3 (smithing `DustTrimRecipe` + datagen).
2. PR #8 (after_merge `.\gradlew.bat`) still open: needs the user's merge (until then after_merge fails in cmd).

## Open questions (for the user)
- Style list/rules; misc features.

## Gotchas / don'ts
- Data formats (#4): palette = 8 ARGB ints (hex `#RRGGBB`/`#AARRGGBB` accepted, encoded as ints);
  PaletteSource wire ids are fixed (REF=0, COLORS=1, BLEND=2; never reorder); bare id string decodes to Ref.
- 26.3: `ArmorTrim.material()/pattern()`, `TrimMaterial.paletteId()`; trims runtime-paletted, icons baked.
- GameTests: assert with `helper.assertTrue`/`fail`, not plain Java asserts.
- Step 2 API: `CustomTrimTextures.cache().getOrBuild(resources, baseTexture, TrimPalette)` -> `Optional<Entry>`
  (Entry implements `PalettedTextureManager.Handle`). Empty = fall back; never retain an Entry across frames or
  reloads (evict/clear closes it). Colors are ARGB end-to-end; alpha is honored (0x00RRGGBB is invisible).
- Component tooltips: 26.3 shows only a fixed vanilla list; add ours via Fabric
  `ItemComponentTooltipProviderRegistry.addLast` (dust does). `Blend` falls back silently until step 4.
- Client classes are on the JUnit test classpath (build.gradle), so pure render logic is testable in src/test.
- Custom trims skip vanilla's memoized lookup and ignore `trim_overrides` (Blend will honor palette ones, step 4).
- Icons: wrapper applies to items with a `select` on `trim_material`; base texture is per equipment slot
  (`trims/items/<slot>_trim`, no `.mcmeta` -> cache defaults base palette to `trim_base`). A `Ref` palette in our
  component without `minecraft:trim` shows no icon trim. Texture ids are recycled (render types bind by id).
- Client GameTests: `./gradlew runClientGameTest` (local only, not in `build`); readback callbacks are async
  (start on render thread, waitFor); locate items-atlas sprites by `getU0/getV0`; icon compare ignores RGB at alpha 0.
- `javap` is at `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars in `~/.gradle/caches/fabric-loom/minecraftMaven`.
