# Compatibility and similar mods (research notes, 2026-11-10)
Web research via Modrinth/GitHub; versions and download counts as of 2026-11-10, internals mostly unverified.
Use as a test list before release; re-check versions then.

## Similar mods (overlap)
- No mod found with: an in-game freeform trim designer, blended dust materials, or textured styles
  (magmatic/gateway/voided). Those look unoccupied.
- Glow/pulse is crowded: Glowing Trims Mod (Fabric, 26.3, ~653k), Glowing Trims (multi, ~15k), Glore (~213k),
  Pulse Trims (Fabric, 26.3, ~13k; presets + waveform editor; does nothing under Iris; ARR),
  Emissive Trims (resource pack, CC BY 4.0).
- Ectoluminescence (Fabric, 1.21.11): fade/twinkle/color-cycle trims via glow ink sac / echo shard; closest idea.
- Dynamic Trim (MIT, 1.21, ~4M): runtime trim rendering; dead, maybe useful reference code.
- Patterns/materials by data: More Armor Trims (~2.9M), Trims - Color Splash! (~52k), Trims Expanded, Too Many
  Trims, TaTe's Extra Trims. Recipe-side: Reimagined Trims, Naturally Trimmed, Better Smithing Table.

## Test against (why)
- Iris: ignores mod custom core shaders while a shader pack is loaded and asks mods for a fallback
  (github.com/IrisShaders/Iris docs/development/compatibility/core-shaders.md, docs/usage/limitations.md).
  Voided needs a non-custom-shader fallback under Iris. Vanilla end_portal under packs: undocumented (informal
  reports say packs replace it). Reactive's workaround: map its block to `minecraft:end_gateway` in pack
  block.properties (pack-dependent).
- Sodium: low risk (terrain), listed compatible by other trim mods. Indium: obsolete.
- Entity Texture Features / Entity Model Features: ETF does OptiFine-style emissive trims (`*_e.png`) and may
  replace trim layers; test with our runtime textures.
- ModernFix: broke Armor Trim Item Fix (`dynamic_resources`) and Pulse Trims (`faster_texture_stitching`);
  test our runtime textures/atlas with it.
- Armor Trim Item Fix (~1M, 26.3): per-trim item icons; overlaps our item quads.
- Trim Patcher (26.3): trims from any mod on all armor; same lookup paths.
- Show Me Your Skin! (~7.2M): hides armor/trims per piece; our trims must hide too.
- 3D Armor (~608k, 26.3), GeckoLib (~77M), I See My Armored Hand (~494k): other armor render paths / mixins.
- Elytra Armor Trims, Animal Armor Trims: trims on non-humanoid layers; don't assume humanoid armor.
- CIT Resewn (26.1): armor CIT on the equipment renderer; item model interplay.
- Figura / player-animator: replace the player model (unchecked).
- Recipe viewers: JEI (26.3), EMI (check 26.3), REI (unchecked): our special recipes (mortar, styling, stylish gem,
  designs) show nothing useful without plugin work; JEI Trim Hider exists because trim recipes flood JEI.
  2026-11-23 (user): plan JEI and similar recipe-viewer support down the line. Needs: categories for the Dust Tuner,
  station, mortar styling and grindstone shards; keep those recipes data-readable so a plugin (and the journal)
  can list them without duplicating logic.

## Shader packs (2026-11-28; Iris 1.11.7, Sodium 0.9.2, Complementary Reimagined r5.10, MC 26.3)
- Glow item: built, **look unverified** (`ShaderGlow`, see architecture.md). Two client runs failed to shoot it: a wrong
  Iris shadow program name (fixed), then the client closed 12 s into the test. Next: `./gradlew runClientGameTest
  -Pshaders` (screenshots in `build/run/clientGameTest/shader-screenshots/`), `ShaderGlow.STRENGTH` = 0.7 (user, 2026-11-28, from the screenshots).
- What Complementary treats as emissive on entities (from its sources): `emission` from IPBR entity/item ids, or
  LabPBR specular maps (pack setting); its "Glowing Armor Trims" option (off by default) covers only item ids
  `trim_<vanilla material>` (our trims report `trim_custom`). Bloom is whole-image, so brighter pixels bloom more.
  `gbuffers_spidereyes` writes unlit color^1.5 (boost only on endermen and wardens).
- Voided: was **solid black** on armor: our fallback drew vanilla's `END_PORTAL` (position-only vertices), which Iris
  maps to `gbuffers_block`; that program multiplies by a vertex color it never got (GL default 0). Fixed 2026-11-28
  (user picked it): in the world a screen-projected, CPU-painted portal through `gbuffers_spidereyes`, in the GUI our
  real shader (see architecture.md). Seen in the shader client run: stars on worn armor and the held item, the real
  shader on GUI icons. First version looked pale and lit (user review 2026-11-28): Iris blends
  `gbuffers_spidereyes` additively by default (`ProgramId.SpiderEyes`), so the armor's color showed through; it writes
  color only, so the armor's `colortex6` data also drove reflections and SSAO there; and the painted colors were not
  adjusted for the pack's tone mapping. A
  white pass through `gbuffers_textured` alone underneath blew the void out white; with the black clear pass through
  `gbuffers_armor_glint` added (seen in the third client run) the void is flat and dark, the same on every face.
  Colors (fourth run): the first curve left everything near black because `composite1` gamma-decodes (^2.2) after
  the eyes program's ^1.5, so linear light is painted^3.3. `VoidedPackColor` inverts that whole chain; void pixel
  means, shaders off vs pack: special close-up (4,10,19) vs (7,12,21), light close-up (32,34,34) vs (29,31,31);
  the wide sky-only shot runs darker (special (3,12,20) vs (5,7,14), light (17,20,21) vs (13,16,17)).
  Still the pack's: a floor of about (5,6,7) at night, a ceiling about 201, bloom, fog, sharpening, vignette. The
  fog floor was measured at night in the overworld; other times, dimensions, pack settings and packs untested. Don't assign our
  core shader to a pack program: Iris then runs the pack's program instead of ours.
- Styles bloom without the glow flag (2026-11-28; Twinkling sparkles, Gateway, Echoing blooms, Magmatic hot spots; what
  each pass covers and its strength: architecture.md). Same pack, wide night shot, mean luminance of a stand's screen box
  without -> with the pass: Twinkling 33.6 -> 49.3, Gateway 19.9 -> 23.5, Echoing 38.1 -> 53.9, Magmatic 38.7 -> 40.0
  (subtle: only small spots), unstyled control 15.0 -> 15.1. All strengths 0.7 (Gateway 0.7 x 11/15), not yet user
  tuned. Armor only: held, dropped and framed items don't take the pass (as with glow). Shaders off: no pass submitted;
  repeat shots differ by 1 per channel on the Gateway stand only (vanilla's block light flicker at its light 11). The
  client run flagged that as a failure; the check now allows 1, not rerun since. Other packs untested.

## Dynamic light (2026-11-30; LambDynamicLights 4.13.0+26.3)
- Built: glow-on trim = block light 7, white (LDL light is uncolored; colored light and per-style brightness are not
  planned here). Data only (see architecture.md, Platform); LDL is `suggests`, never required.
- LDL takes the max item luminance of each equipment slot of players, mobs and armor stands, so a glowing piece also
  counts when held; dropped or framed items follow LDL's own settings (unchecked).
- Seen (`runClientGameTest -Pldl -Pshaders` with a throwaway test, armor stand at midnight): item luminance 0 with glow
  off, 7 on, dynamic light 6.5 at the stand and 2.4 two blocks aside, the same under Complementary. Lit floor and wall
  are clear without a pack and faint under it. Other packs untested.
- NeoForge (2026-12-22, LDL 4.13.1+26.3, `:neoforge:runClient -Pldl`): the same data file works, no extra code; glow stand
  luminance 7, untrimmed and non-glow stands 0 (`docs/images/k8-ldl/neoforge.png`). Fabric dev stays on 4.13.0.

## APIs
- Fabric `ArmorRenderer` (fabric-rendering-v1) still the armor hook; check the 0.165.x changelog.
- No trim API beyond vanilla registries; Simple Trims (1.20.1) is stale.

## Compat plan: shaders and performance mods (user, 2026-11-28; unscheduled)
Goal: every style looks right (or degrades on purpose) with Iris shader packs and the common performance mods.
All integrations optional (compileOnly / soft checks); Fabric API stays the only required dependency.
1. Audit (read-only): every render path that needs a custom shader/pipeline (VoidedPipeline, the patched
   end_portal shader, any `RenderType.create` with a custom program) or a mixin target these mods replace
   (`EquipmentLayerRendererMixin` ordinals, item quads, GUI item rendering). Output: path -> risk -> fix.
2. Compat dev run: a separate Gradle run config (not the release build) with Sodium, Iris + one common pack
   (Complementary Reimagined or BSL), ModernFix (`dynamic_resources`, `faster_texture_stitching`), ImmediatelyFast,
   Entity Texture Features / Entity Model Features, Entity Culling, via `modLocalRuntime`.
3. Fixes:
   - Voided under a shader pack: detect via the Iris API (`isShaderPackInUse`) and draw a baked animated texture
     through the normal trim path (like the other styles). Close to the real look, not identical (the pack lights it).
     Under Complementary it currently draws solid black (see Shader packs); trailer: film Voided with shaders off.
   - Glow under shaders: done (#144; see Shader packs above): additive emissive pass under a pack, strength 0.7.
   - Whatever the matrix finds (ModernFix texture reloads, ImmediatelyFast batching of our item quads, ETF trim
     layer replacement).
4. One test pass: every style (incl. special, designs, glow) x each mod, side-by-side screenshots; record results
   in this file. Lunar Client is closed source: test only via player reports.

## Compat plan: other content mods (user, 2026-12-21: "as much compat as possible"; unscheduled)
Goal: other mods' trim patterns, materials and armor work with dust, designs, styles and loot, with no per-mod code
where data or vanilla registries can do it. Every integration optional; no new required dependency. Each item lands
on `main` and is ported to `mc/1.21.1` and `mc/1.20.1` like any feature. Status of today's code (from
architecture.md, untested with real mods): plain modded trims stay `minecraft:trim` and render as vanilla; dust
needs a per-pattern recipe and a pigment file per material, so modded ones are left out.

Decided (user, 2026-12-22): runs after A4, before the 1.21.1 backport (which now comes before 26.4); scope = content mods (1-4), armor mods (5-7) and
whatever else they need; loot stays vanilla-only by default (4: packs opt in via the tags). Pigment fallback (2), user
2026-12-22: from the material item's textures, k-means to 8 colors, ordered by brightness (All The Trims
lives on as Trimica: client-side, HSB grouping, any item a material). Also (user 2026-12-22): build Trimica's features into
Trims Galore (trimmable shields, any equipment trimmable via a tag incl. modded and elytra, per-pattern item icon overlays: procedural from the pattern textures, else dropped), every
version. Not: stacked trims, rainbow material (user). Not any item: only items that make sense as trim materials
(modded materials; vanilla ones already have pigments). Palettes: item registry id -> assets/<ns>/items/<id>.json ->
model -> texture, read from the mod's jar (works on servers too).

**Content mods (patterns, materials)**
1. Dust on any pattern: replace the per-pattern `*_dust_trim.json` with one `DustTrimRecipe` whose template is
   `#minecraft:trim_templates` and whose pattern is found at match time from the `SmithingTrimRecipe` with the same
   template (cached per reload; vanilla classes only, no mixin). A pack's explicit JSON still wins. Covers More
   Armor Trims, Too Many Trims, Trims Expanded and datapack patterns. Check the recipe book and recipe viewers.
   DONE (K1): `trimsgalore:dust_trim`, template tag `#trimsgalore:trim_templates` (no `#minecraft:trim_templates` exists in 26.3);
   the tag is display only: any template with a smithing trim recipe takes dust, tagged or not (GameTest `untaggedTemplateFitsTheSlotAndTakesDust`).
2. Modded materials in dust: today a material without `pigment/<material>.json` can't be priced or ground.
   (a) superseded by the user's k-means decision (K2): the server reads the mod jar's item texture;
   (b) generated pigment files for popular mods' materials (data only; inert when that mod is absent; generated
   like `PigmentGeneratorTest` from their palette PNGs, never copying textures). Also audit what the mortar and
   tuner accept as a material item (`provides_trim_material`?).
3. Designs: check the station's "Load design" lists modded patterns (it reads pattern textures) and the journal
   shows modded-pattern dust trims.
4. Loot: `RandomTrimFunction` takes `minecraft` entries only; packs can widen it with the `patterns`/`materials`
   tags. No default modded tag (user: loot stays vanilla-only).

**Armor mods**
5. Modded armor with equipment assets in `#minecraft:trimmable_armor`: dust trims, styles, glow and item icons on
   2-3 popular armor mods. Custom-renderer armor (GeckoLib, 3D Armor): vanilla trims don't show there either;
   out of scope unless the mod exposes a trim layer.
6. Elytra Armor Trims, Animal Armor Trims: our mixins must not break their layers; dust on them is a stretch.
7. Show Me Your Skin! and other armor hiders: every pass we add (styles, glow, blooms, Voided) hides with the piece.

**Trim-overhaul mods (overlap)**
8. All The Trims (1.20/1.20.1/1.21; Fabric, Forge, NeoForge; last update 2024-10): only meets us after the
   backports. Test its any-item materials as dust inputs (needs 2) and its trim rendering against ours; if they
   fight, list a known incompatibility instead of a hack.
9. Armor Trim Item Fix, Trim Patcher, glow mods (Glowing Trims, Glore, Pulse Trims): test; overlapping glow mods
   get a "pick one" note on the mod page.

**Integrations**
10. Recipe viewers (user, 2026-11-23): JEI, EMI, REI plugins with categories for the Dust Tuner, station, mortar
    styling, stylish gem and grindstone shards; a thin plugin per loader subproject, logic in `common`.
11. Config screens: Mod Menu (Fabric) and NeoForge's mod list config button for `trimsgalore.json` and the
    client config.
12. Jade / WTHIT: the mortar's contents and grind count.
13. LambDynamicLights on NeoForge and on the backport versions (data only; check it exists there).
14. Shader and performance stacks per loader and version: the shaders plan above, plus Iris/Sodium on NeoForge
    and Oculus/Embeddium on 1.20.1 Forge (B6/C6).

**Test harness**: a `-Pcompat` dev run per loader (like `-Pshaders`) loading the content mods above; one GameTest
per content item (modded pattern dust craft, modded material grind); render items end with screenshots.

## Implementation Plan (2026-12-22, coordinator; user away, decisions above are the scope)
Size: big (many worker PRs). Each slice is one worker PR on `main`, every integration optional (compileOnly or
data only, soft `isModLoaded` checks), logic in `common`, loader glue in `fabric/` and `neoforge/`. Mod versions:
the worker picks the newest build for 26.3 on Modrinth/Maven; a mod with no 26.3 build on a loader is skipped
there and listed in this file.
- K1 Dust on any pattern (item 1 + 3): one `DustTrimRecipe` over `#minecraft:trim_templates`, pattern from the
  matching `SmithingTrimRecipe` at match time (cached per reload); the 18 per-pattern JSONs go; explicit JSON
  still wins. GameTest with a datapack pattern. Check the station's Load design and the journal with it.
- K2 Modded material pigments (item 2): no `pigment/<material>.json` -> palette from the material item's model
  texture read from the mod's jar on the server (k-means 8 colors in OKLab, ordered by brightness), cached per
  reload; pack JSON wins. Audit mortar/tuner material acceptance. JUnit for the k-means on a fixture PNG.
- K3 (user, 2026-12-22: moved AFTER the 1.21.1 backport) Trimmable equipment (Trimica): `#trimsgalore:trimmable` item tag (default: elytra, shield; modded by tag)
  joins the trim smithing bases; render on elytra and shields from the humanoid pattern textures; drop a target
  whose look can't be made (log it in this file).
- K4 Pattern icon overlays (Trimica): procedural per-pattern item icon overlay from the pattern textures for any
  pattern without our icon; else none.
- K5 Recipe viewers: JEI (both loaders) first, then EMI, then REI: categories for the tuner, station, mortar
  styling, stylish gem, grindstone shards; recipe data read from the same rule classes (no duplicated logic).
- K6 Config screens: Mod Menu (Fabric), NeoForge `IConfigScreenFactory`, over `trimsgalore.json` + client config.
- K7 Jade (both loaders) / WTHIT (Fabric): mortar contents and grind count.
- K8 LambDynamicLights on NeoForge (data only if LDL exists there).
- K9 `-Pcompat` dev run per loader + one test pass: content mods (More Armor Trims etc.), armor mods (2-3),
  Show Me Your Skin!, Elytra/Animal Armor Trims, ETF, ModernFix, ImmediatelyFast; results in this file, each real
  failure becomes its own small fix slice.
Order: K1 and K2 in parallel, then K9a (the `-Pcompat` run config + a baseline pass on today's code, so failures
drive fix slices) + K5 (JEI), then K3 (starts with a render spike: elytra and shield trims drawn from the humanoid
pattern textures, user-judged screenshots; fail = that target dropped), K4, K6, K7, K8, REI, then K9b (the full pass).
Design review 2026-12-22 (EGM): K1/K2 blockers fixed in their specs (mechanism, precedence, tests); kept against
the review because the user decided them: k-means pigments, Trimica features, every integration ("as much compat
as possible"). EMI has no 26.3 build (Modrinth, 2026-12-22): skipped until it does.

## Baseline (K9a, 2026-12-22, today's code, MC 26.3)
`runClient -Pcompat -PsceneShots=<dir>` per loader (Fabric 80 mods, NeoForge with Immersive Armors + Show Me Your
Skin! etc.): both reached the scene and saved all 4 shots (`docs/images/k9a-compat/<loader>/`); no mixin conflicts,
no crashes, no errors from our mixins (only dev noise: missing refmaps, Iris `OuterWrappedRenderType` class absent
without Iris). One look difference vs `a3b-match` on both loaders: the 4th stand (amber/copper) is a brighter orange,
tuner/station look the same; cause not isolated (also on NeoForge, so not Glowing Trims / More Armor Trims).
Armor mod: Immersive Armors 1.8.3 (both loaders). The shots only cover our scene (vanilla diamond armor), so
other mods' own armor/elytra/trim looks are untested until K9b.
`:fabric:runGameTest -Pcompat`: the server boots with every mod; 1 failure, `smithing_game_tests_every_pattern_has_dust_recipe`
("no smithing_dust_trim recipe for ancient_aether:ancient"): a mod pattern has no dust recipe (K1 fixes it).
Not run: NeoForge GameTests (smoke only), client GameTests (out of scope).

| Mod | Loader | Loads? | What looks or breaks | Fix slice |
|---|---|---|---|---|
| More Armor Trims 1.5.4.1 | Fabric | yes | its patterns have no dust recipe (GameTest fail); scene unchanged | K1 (dust on any pattern), K2 for its materials |
| More Armor Trims | NeoForge | no 26.3 build | - | - |
| Elytra Trims 4.9.8 | both | yes (Fabric needs Fabric Language Kotlin) | no conflict; elytra not trimmed by us | K3 |
| ETF 7.2.11 + EMF 3.3.17 | both | yes | no conflict in scene; entity/armor model overrides untested | K9b look at ETF-emissive armor |
| ImmediatelyFast 1.17.2 | both | yes | no conflict; HUD/tooltip batching of our GUI untested | K9b |
| Entity Culling 1.12.3 | both | yes | none seen | none |
| Armor Trim Item Fix 2.1.6 | both | yes | none seen; trim icons of our dust-trimmed items unchecked | K4 / K9b |
| Trim Patcher 2.1 | both | yes | none seen (may be the 4th-stand color shift) | K9b isolate |
| GeckoLib 5.5.7, FerriteCore 9.0.0 | both | yes | none seen | none |
| Glowing Trims Mod 1.1.26.3 | Fabric | yes | no conflict with our glow; stacking of two glows untested | K9b |
| Glowing Trims Mod | NeoForge | no 26.3 build | - | - |
| Show Me Your Skin! (port 2.1.0+26.3) | NeoForge | yes | none seen; hidden-armor + our trims untested | K9b |
| Show Me Your Skin! | Fabric | no 26.3 build (latest 26.2) | - | - |
| Immersive Armors 1.8.3 | both | yes | own armor not shown in our scene; trimmable-armor tag untested | K9b |
| ModernFix, Too Many Trims, Trims Expanded, Animal Armor Trims, CIT Resewn, Trimica | both | no 26.3 build (Modrinth, 2026-12-22) | - | - |

## Result (K9b, 2026-12-22, all finished slices combined, MC 26.3)
One `runClient -PsceneShots` run each, shots in `docs/images/k9b/`: Fabric and NeoForge `-Pcompat -Pjei -Pjade`, Fabric
`-Pcompat -Pshaders`, Fabric `-Prei`. All four saved their shots (plus one NeoForge rerun after the icon fix); no mixin conflicts, registry errors or unexpected
disconnects. `:fabric:runGameTest -Pcompat`: 188/188 (the K9a failure is gone). K9a's "4th stand" color is not a
material-index mix-up: `DevSceneCommand` picks materials by key; that stand is Pulsing, whose colors move with time.
"Loads" means no error in our scene, not that the mod's own content was exercised.

| Mod | Loader | Result | Suggested fix |
|---|---|---|---|
| More Armor Trims | Fabric | works: dust takes all its patterns (GameTest). Known issue: JEI/REI list vanilla patterns only | list every smithing-trim pattern in `ViewerRecipes` |
| Armor Trim Item Fix | NeoForge | was broken: no dust trim on any item icon; fixed in `ItemModelBakeMixin`, seen in a second run | - |
| Armor Trim Item Fix | Fabric | works | - |
| Glowing Trims Mod | Fabric | known issue: under Complementary vanilla and styled trims look lit, unlike A3d (likely this mod, not isolated) | "pick one" note on the mod page |
| Elytra Trims | both | loads; we don't trim elytra | K3 |
| Immersive Armors | both | loads; its armor was not worn in the scene | manual look |
| Show Me Your Skin! | NeoForge | loads; hiding armor with our trim passes not exercised | manual look |
| ETF + EMF, ImmediatelyFast, Entity Culling, Trim Patcher, GeckoLib, FerriteCore | both | works in our scene | - |
| JEI | both | works | - |
| REI (incl. info page) | Fabric | works | - |
| Jade | both | works (mortar contents, grind count) | - |
| Iris + Sodium + Complementary | Fabric | works; Iris logs `BIOME_ICE_CAVES` and one GL error at pack load | - |

Not run in this pass: NeoForge shaders and REI, WTHIT, Mod Menu (the config screen was opened directly), LambDynamicLights.
