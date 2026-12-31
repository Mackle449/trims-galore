# Phase 3 - styles (spec)
**Phase closed 2026-11-09 (#22-#31); decisions graduated to `docs/claude/architecture.md`.**
_Drafted 2026-11-09 against MC 26.3 / Fabric API 0.165.2. Parent plan: `design.md`. Builds on phases 1-2
(`docs/claude/architecture.md` has the current pipeline)._

Done when:
- an additive in the mortar grid gives dust a style;
- the smithing table carries that style onto the armor's trim;
- all four starter styles animate on worn armor, armor icons, held/dropped items and the Trimming Dust icon,
  with no custom shaders.

## Decisions (user, 2026-11-09)
- **Additive in the mortar grid:** the mortar plus 1 additive plus 1-7 materials or dusts.
  - The additive is consumed but is not a part, so it changes neither the colors nor the output count.
  - Restyling a dust: mortar + that dust + an additive.
- **One style per dust:** blending keeps a shared style, and styled + unstyled keeps the style.
  - Two different styles among the inputs, two additives, or an additive whose style conflicts with a styled
    input means the craft doesn't match.
- **Starter styles:**

  | Style | Additive | Effect |
  |---|---|---|
  | Pulsing | blaze powder | palette slides toward its darkest shade and back |
  | Twinkling | glowstone dust | random pixels sparkle |
  | Magmatic | magma cream | vanilla lava flows through the trim like a glowing crack |

- **Styles animate everywhere:** worn armor, armor icons, held/dropped items and the Trimming Dust icon.

## Defaults (coordinator; veto any)
- **Data-driven styles:** a synced dynamic registry `trimsgalore:trim_style`, one JSON per style under
  `data/<ns>/trimsgalore/trim_style/`:
  `{"additive": <item or #tag>, "effect": "trimsgalore:pulsing", "description": {...}, ...effect params}`.
  - Effects are code (the four kinds above); styles are data, so datapacks can add styles that reuse an effect
    with other params or additives.
  - Additives must not be trim materials (no overlap with `provides_trim_material`).
    Superseded 2026-12-31 (user): an item that is both counts as the additive (AllTheTrims).
- **Storage:** a new component `trimsgalore:style` (`Holder<TrimStyle>`) on dust. `trimsgalore:dust` stays a
  bare `DustComposition`, so the phase 2 codecs don't change. Stacking stays correct because components compare
  equal.
- **Smithing:** the style goes into the existing `trimsgalore:trim.style` field, which changes from
  `Optional<Identifier>` to `Optional<Holder<TrimStyle>>`. The wire stays an id, so saved data is compatible.
  `TrimResolver`/`ResolvedTrim` expose it.
- **Tooltips:** dust and trimmed armor show "Style: Pulsing" (from the style's description) under the materials.
- **One additive per craft styles every dust that craft makes.**
- **Render rules:**
  - No custom shaders.
  - Pulsing shifts the trim palette (no light change); glow (a flag, not a style: `glow-addon`, 2026-11-15) raises light on the trim layer.
  - Twinkling and magmatic use CPU-animated frames. Prefer a **palette-independent overlay** (sparkle or band
    masks keyed by base texture and frame, drawn as a second trim pass) over re-baking every palette per frame.
  - Frames come from the game time, so all pieces stay in sync.
  - The texture cache bounds memory in bytes, not entries, once frames exist.
- **Speeds:** effect params have sensible defaults (e.g. a pulse period of 40 ticks). No player config yet.

## Design
**Data (common).** `TrimStyle(additive Ingredient, effect StyleEffect, description Component)`.
- `StyleEffect` is a dispatch codec over the effect types: `pulsing{period_ticks, depth}`,
  `twinkling{sparkles_per_tick, sparkle_ticks}` (computed at runtime, never repeating; a committed loop texture `animation` replaced it in step 3a and was dropped again) and `magmatic{source, speed}` (`flow`|`still` lava texture, time multiplier; was `{period, width}` until step 3b).
- Registered with Fabric's dynamic registry API and synced, so clients know the params.
- `MortarBlendRecipe` resolves additives by matching an item against all styles' `additive`. An item matching
  more than one style is a datapack error: log it once and match the first by id.

**Rendering (client, `client/render`).** `StyleRenderer.apply(style, gameTime, layer)`.
- **Armor:** `EquipmentLayerRendererMixin` already owns the trim layer. Pulsing and glow alter the
  color/light arguments; twinkling and magmatic add an overlay pass. Spike the exact injection points first.
- **Icons:** the `client/model` wrappers add the same effect to the trim or dust layer. Item models re-render
  every frame, so animation needs no extra hook. The spike confirms whether light-level overrides reach icon
  rendering in the GUI (it may need emissive quads).

## Steps (one PR each)
1. **Data.**
   - The style registry, 4 style JSONs, effect codecs and the `trimsgalore:style` component.
   - The `trim.style` field becomes a holder; mortar additive handling and conflict rules; smithing copies the
     style; tooltips.
   - JUnit: codecs.
   - GameTests: every rule in Decisions; save/load of a styled dust and styled armor; a datapack-style addition
     works.
   - Styles have no visual effect yet; render falls back to no style.
2. **Cheap effects:** pulsing and glow on armor, icons and the dust icon.
   - Spike the light/color injection first.
   - Client GameTest: glow armor at block light 0 reads back brighter than unstyled; pulsing differs between
     two game times and matches the unstyled trim at peak brightness. Screenshots.
3. **Animated effects:** twinkling and magmatic.
   - The overlay frame system and the byte-bounded cache.
   - Client GameTest: frames differ over time, the trim shape is respected (no pixels outside trim pixels), and
     there are no frame leaks after a reload. Screenshots or a short GIF of each.
4. **Mockup and docs:** graduate decisions to `architecture.md` and run the phase-end client GameTest. (The mockup item is covered by the project workbench artifact.)

## Out of scope
More styles beyond the four, per-player speed or intensity settings, styles on vanilla-material trims without
dust (use mortar + 1 material + additive), particles.
