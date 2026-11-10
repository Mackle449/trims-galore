# Portal styles: Gateway and Voided (plan, after phase 4, before the dust separator)
_Drafted 2026-11-10 against MC 26.3 / Fabric API 0.165.2. Builds on phase 3 styles (`phase-3-styles.md`,
`docs/claude/architecture.md` "Styles" and "Rendering")._

Done when: two new trim styles, applied at the mortar like the others, make a trim look like a nether portal and
like an end portal, animated on worn armor, icons, held/dropped items and the dust icon.

## Request and decisions (user, 2026-11-10)
- One style that makes a trim look like the **nether portal**, one that makes it look like the **end portal**.
- Additives: **nether star** (nether portal), **dragon's breath** (end portal). Neither is a material or additive yet.
- Nether portal glows like the portal block (emissive, not full-bright).
- End portal: **the exact same effect as the vanilla end portal** (screen-fixed parallax stars), not an approximation.
- Schedule: after phase 4, before the dust separator.

## Constraints that shape it
- No copied Mojang art: vanilla textures may be **read at runtime** (as magmatic reads lava and the dust icon reads
  `item/redstone`), never committed.
- No custom shaders (Iris compatibility). Vanilla's end portal look is vanilla's own `end_portal` render type
  (screen-space parallax star layers). Using that render type is not a custom shader, so the exact look is allowed;
  the catch is that its shader takes no alpha mask, so it can't be clipped to trim pixels by texture. The end style
  clips by **geometry** instead (below).
- Styles are data, effects are code. One style per dust; an additive may not be a trim material or another
  style's additive (taken: glow ink sac, magma cream, blaze powder, glowstone dust).

## Gateway style (nether portal look; done, `trimsgalore:gateway`)
- **Look:** the trim is recolored per frame from vanilla `block/nether_portal` (read at runtime, its own animation
  frames and timing), like magmatic does with lava: value = the portal's luminance, shade from the trim's palette in
  OKLab, so a gold trim swirls gold and a diamond trim swirls cyan. Light (user): emissive like the portal block
  (block light 11 equivalent, not full-bright).
- **Uncolored:** yes (`"uncolored": true`): uncolored dust shows the portal's own purple.
- **Data route (shipped):** `trimsgalore:animated_texture` effect (`source`, `speed`, `light`) on the lava machinery, gateway as data; magmatic kept as its own effect (pixel-identical). Planned params were
  (`source` texture, `hot_color` optional, `light`), and express magmatic and nether portal as data on it. Magmatic's
  output must stay pixel-identical (client GameTest compares against the current shots); if that refactor costs
  more than it saves, ship `trimsgalore:nether_portal` as its own effect instead.
- **Additive:** `minecraft:nether_star`.

## End Portal style (exact vanilla look)
- **How:** draw the trim with vanilla's `end_portal` render type, so it is literally vanilla's effect (same stars,
  colors, parallax, screen-fixed). To clip it to the trim, build a **trim mesh**: for every opaque texel of the
  trim's base texture, one small quad on the armor model, placed by mapping that texel's UV rectangle onto the
  model cuboid face that owns it (bilinear on the face corners), pushed out a hair along the face normal so it
  doesn't z-fight the armor. Only trim texels get geometry, so only the trim shows the portal.
- Mesh cached per (base texture, model layer); a few thousand quads per piece, rebuilt only on reload or a new
  design. Works for drawn designs too (their generated base is just another base texture).
- **Items:** generated item models are already one quad per texel, so the icon/held/dropped path emits the trim
  layer's opaque texels with the same render type. GUI and dust icon: verify vanilla's end portal renders sensibly
  in the GUI (step 2 spike); fall back to a static star sample of `entity/end_portal` read at runtime if not.
- **Consequence:** the trim's material/palette doesn't change the look (vanilla's colors are fixed), so dust color
  is irrelevant on this style; uncolored dust works the same (`"uncolored": true`).
- **Light:** none needed; the portal ignores world light like vanilla.
- **Iris:** shader packs that restyle the end portal restyle this too (it's vanilla's render type). Accepted.
- **Additive:** `minecraft:dragon_breath`.
- **Fallback** if the spike shows a blocker (render type not reachable without a mixin per call, or GUI breaks):
  the texture-space drifting-stars approximation, but only after asking the user.

## Steps
1. Gateway: effect (or `animated_texture` refactor), style JSON, lang, JUnit for the recolor math;
   magmatic stays identical. Uncolored path.
2. End Portal: spike first (end_portal render type on a per-texel trim mesh: worn, item, GUI); then the mesh
   builder (pure, JUnit: one quad per opaque texel, quads inside the right face, normal offset), effect, style
   JSON, lang. Any new mixin minimal and documented.
3. Icons, held/dropped items, dust icon for both; one client GameTest pass at the end (project rule), screenshots
   reviewed with the user.

## Open questions (for the user)
- None until the step 2 spike reports.
