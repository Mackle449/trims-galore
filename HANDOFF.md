# Handoff
_Updated: 2026-11-08 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 1 (`docs/plans/phase-1-pipeline.md`): step 1 merged (#4). Next: step 2 (custom texture cache).

## Decisions for this phase (and why)
- MC 26.3 (latest release, checked 2026-11-08), Loader 0.20.1, Fabric API 0.165.2+26.3, Loom 1.19 (non-remap,
  MC is unobfuscated), Java 25. Mod id `trimsgalore`, package `io.github.mackle449.trimsgalore`, MIT.
- Loader: Fabric - simpler render hooks, Sodium/Iris audience; render code isolated to keep a NeoForge port open.
- Feature order: custom trim pipeline -> mortar & pestle/trimming dust -> styles -> custom trim designer
  (trimming station). Armor only first. Details and rules: `docs/plans/design.md`.
- Repo: GitHub `Mackle449/trims-galore` (private), PR-based lean-project workflow.

## Done (newest first, keep the last few)
- 2026-11-08 #4 phase 1 step 1: TrimPalette, PaletteSource (Ref/Colors), `trimsgalore:trim`, TrimResolver
- 2026-11-08 #3 phase 1 spec + decisions (docs/plans/phase-1-pipeline.md)
- 2026-11-08 #2 phase 0 scaffold: Fabric 26.3, gametests via `fabricApi.configureTests` (src/gametest)
- 2026-11-08 #1 coordinator worktree set up (moonfish, detached at origin/main)
- 2026-11-08 design plan (docs/plans/design.md), Fabric chosen

## Next
1. Verify `.\gradlew build` in the real checkout; if it passes, set `after_merge` in workflow.md (small PR).
2. Phase 1 step 2: `CustomTrimTextureCache` (build/LRU evict/clear on reload) + JUnit (spec step 2).

## Open questions (for the user)
- Style list/rules; misc features; art approach (placeholders first?).

## Gotchas / don'ts
- Data formats (#4): palette = 8 ARGB ints (hex `#RRGGBB`/`#AARRGGBB` accepted, encoded as ints);
  PaletteSource wire ids are fixed (REF=0, COLORS=1; never reorder); bare id string decodes to Ref.
- 26.3 accessors: `ArmorTrim.material()/pattern()`, `TrimMaterial.paletteId()`.
- GameTests: assert with `helper.assertTrue`/`fail`, not plain Java asserts.
- 26.3 trims are runtime-paletted (`PalettedTextureManager`); item icons still baked. See phase-1 spec.
- `javap` is at `C:\Program Files\Java\jdk-25.0.2\bin`; MC jars in `~/.gradle/caches/fabric-loom/minecraftMaven`.
