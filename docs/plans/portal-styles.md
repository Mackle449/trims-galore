# Portal styles: Gateway and Voided (plan, after phase 4, before the dust separator)
_Drafted 2026-11-10 against MC 26.3 / Fabric API 0.165.2. Builds on phase 3 styles (`phase-3-styles.md`,
`docs/claude/architecture.md` "Styles" and "Rendering")._

Done when: two new trim styles, applied at the mortar like the others, make a trim look like a nether portal and
like an end portal (Voided), animated on worn armor, icons, held/dropped items and the dust icon.

## Request and decisions (user, 2026-11-10)
- One style that makes a trim look like the **nether portal**, one that makes it look like the **end portal**.
- Additives: **nether star** (nether portal), **dragon's breath** (end portal). Neither is a material or additive yet.
- Nether portal glows like the portal block (emissive, not full-bright).
- End portal: **the exact same effect as the vanilla end portal** (screen-fixed parallax stars), not an approximation.
- Schedule: after phase 4, before the dust separator.

## Constraints that shape it
- No copied Mojang art: vanilla textures may be **read at runtime** (as magmatic reads lava and the dust icon reads
  `item/redstone`), never committed.
- No custom shaders (Iris compatibility), except Voided's runtime-patched copy of vanilla's end portal shader (user,
  2026-11-10). That shader takes no alpha mask, so Voided clips by **geometry** (below).
- Styles are data, effects are code. One style per dust; an additive (since 2026-12-31 it may also be a trim material) may not be another
  style's additive (taken: glow ink sac, magma cream, blaze powder, glowstone dust).

## Gateway style (nether portal look; done, `trimsgalore:gateway`)
- **Look:** the trim is recolored per frame from vanilla `block/nether_portal` (read at runtime, its own animation
  frames and timing), like magmatic does with lava: value = the portal's luminance, shade from the trim's palette in
  OKLab, so a gold trim swirls gold and a diamond trim swirls cyan. Light (user): emissive like the portal block
  (block light 11 equivalent, not full-bright).
- **Special:** yes (`"special": true`): special dust shows the portal's own purple.
- **Data route (shipped):** `trimsgalore:animated_texture` effect (`source`, `speed`, `light`) on the lava machinery, gateway as data; magmatic kept as its own effect (pixel-identical). Planned params were
  (`source` texture, `hot_color` optional, `light`), and express magmatic and nether portal as data on it. Magmatic's
  output must stay pixel-identical (client GameTest compares against the current shots); if that refactor costs
  more than it saves, ship `trimsgalore:nether_portal` as its own effect instead.
- **Additive:** `minecraft:nether_star`.

## Voided style (end portal look; done, `trimsgalore:voided`)
Decisions (user, 2026-11-10) override the earlier draft: own copy of the end portal shader with the 16 layer colors as
an input, recolored by the palette; the no-custom-shader rule is waived for Voided only.
- **Look:** every trim texel shows vanilla's end portal sky: the same math as `rendertype_end_portal.fsh` (end_sky plus
  15 parallax star layers, screen-space, GameTime drift), fixed to the screen, ignoring world light and the trim
  texture's own shades.
- **Recolor:** layer i takes palette shade `round(7 - i*7/15)` (back dark, front light) in linear RGB, scaled so its
  strongest channel equals vanilla's color's strongest channel, times the style's `brightness` (default 1.25, max 2;
  workbench v31 `epTints`; v29's luminance match over-drove reds). Special dust: vanilla's colors, exact.
- **Shader, no Mojang code committed:** vanilla's fragment source is read from client resources at runtime and the
  `COLORS` constant is patched into a 32x1 color-strip sampler (`Sampler2`, 16 bits per channel); the vanilla vertex
  shader is used by id. Our pipeline is compiled with our own `ShaderSource` and inserted into the current
  `PipelineCache`, recompiled after a shader reload (see architecture.md for the swap trick and its risk). A failed
  read, patch or compile logs once and draws the ordinary trim.
- **Geometry:** the shader has no texture mask, so the mesh is the mask. Worn: one quad per opaque trim texel on the
  cube face that owns it (bilinear on the face corners by UV), no normal offset; it beats the armor's depth by a
  stronger view-offset layering (strength 2 vs armor's 1), which keeps silhouettes exact (the spike's 0.04 px normal
  offset left 1-px slivers). Items (icon, held, dropped, frame) and the dust icon: a special-model layer with a texel
  slab (front, back and open-edge side quads). Meshes are cached per base texture (and cube), bounded, cleared on
  reload; drawn designs work through their generated base. Sentry: tens of quads per piece, not thousands.
- **GUI:** the screen-space effect renders in the GUI item atlas and animates; no static fallback was needed.
- **Iris:** Iris ignores mod core shaders while a shader pack is in use, so then the same mesh draws with vanilla's
  `END_PORTAL` pipeline (special sky, which the pack may restyle). Detected by reflection, no dependency; untested.
- **Additive:** `minecraft:dragon_breath`; `"special": true`; armor tooltip "Material: Void".

## Steps
1. Gateway: effect (or `animated_texture` refactor), style JSON, lang, JUnit for the recolor math;
   magmatic stays identical. Special path.
2. Voided (done): spike (patched shader on a per-texel mesh: worn, item, GUI), then the mesh builder (pure, JUnit),
   effect, style JSON, lang, colors (JUnit against the mockup formula). No new mixin.
3. Icons, held/dropped items, dust icon for both; one client GameTest pass at the end (project rule), screenshots
   reviewed with the user.

## Open questions (for the user)
- None.
