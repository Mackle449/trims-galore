# Phase 4 - trim designer (spec)
_Drafted 2026-11-09 against MC 26.3 / Fabric API 0.165.2. Parent plan: `design.md`. Builds on phases 1-3
(`docs/claude/architecture.md` has the current pipeline)._

Done when:
- a player draws a trim at the trimming station, writes it onto a blank template, and applies it at the smithing
  table with any material or dust (styles included);
- the trim renders on worn armor like a vanilla pattern, with shades generated from the drawn shape;
- written templates copy, and designs round-trip through share codes;
- the server rejects malformed or oversized designs and rate-limits writes.

## Decisions (user, 2026-11-09)
- **Scope:** the trimming station as planned in `design.md`.
- **Editor view:** one armor piece at a time, with a 3D viewer if feasible.
- **Shape first:** by default the player draws only the trim's shape (on/off pixels). Shades are generated from
  the shape by a procedural shader-like pass.
- **Advanced shades:** an advanced mode lets the player pin specific palette shades (0-7) on chosen pixels; pinned
  pixels override the generated shade.
- **Templates:** a written template is used up per application (like vanilla), but can be copied.
- **Limits:** yes, some limit (see Defaults).

## Defaults (coordinator; veto any)
- **One design covers the whole set.** Like a vanilla template, one design has a part for each armor piece
  (helmet, chestplate, leggings, boots); smithing uses the part for the item's slot. The station edits one piece at
  a time via tabs. Empty pieces are allowed (that piece gets no trim).
- **Canvas = the vanilla armor UV layout.** Each piece paints the UV regions it occupies on the 64x32 humanoid
  sheets (helmet: head box on layer 1; chestplate: body + arms on layer 1; leggings: body + legs on layer 2;
  boots: legs on layer 1). So a design is two 64x32 masks plus pinned shades, and renders through the same path as
  a vanilla pattern texture. Pixels outside a piece's regions are ignored.
- **Storage inline, no world registry.** The design lives in a component on the item (`trimsgalore:design` on the
  written template, copied into the armor's trim). Items stay self-contained: no saved data to grow, designs survive
  moving between worlds, and share codes are just the component encoded.
  - Pixel cell (4 bits): 0 = empty, 1 = drawn (generated shade), 2-9 = pinned shade 0-7. Packed per layer,
    run-length or deflate compressed on the wire; at most 2 x 2048 cells, about 2 KiB raw.
- **Pattern becomes a union.** `trimsgalore:trim.pattern` changes from `Holder<TrimPattern>` to `PatternSource`:
  `Vanilla(holder)` wire id 0, `Design(TrimDesign)` wire id 1 (fixed forever, like `PaletteSource`). A bare id
  decodes to `Vanilla`, so saved data stays compatible. `ResolvedTrim` exposes the union.
- **Limits:**
  - Per design: fixed canvas size, cell values validated, at least one drawn pixel, compressed size capped.
  - Per player: one station write per second (server-side cooldown); oversized or malformed packets are dropped
    and logged once per player.
  - Client: generated base textures go into the existing 32 MiB byte-bounded `CustomTrimTextureCache`, so many
    distinct designs on one server evict instead of growing.
  - No per-world design count (inline storage needs none). Revisit if servers ask.
- **Items and recipes (original art; recipes are data and can be retuned):**
  - Blank Trim Template (user, 2026-11-16): plus shape, any armor trim template (`#trimsgalore:trim_templates`) in the
    center and 4 crying obsidian on the edges (corners empty); makes 1, the template is used up. Needs knowledge 11.
  - Written Trim Template: produced only by the station from a blank. Tooltip shows the design's name (optional,
    set in the station).
  - Copy (user): the vanilla template duplication shape, with a blank template as the material block: written
    template + 7 diamonds + 1 blank gives 2 written templates.
  - Smithing: written template + armor + material or dust gives the trimmed armor; the template is consumed.
  - Trimming Station: crafted from a smithing table + 2 copper ingots + 2 amethyst shards.
- **Station flow:** put in a blank (or a written template to load and edit its design), draw, press Write; the
  output slot gives a written template. Loading a written template doesn't consume it; Write does, rewriting it
  (one of a stack; user, 2026-11-27).
- **Item icons:** custom designs use the vanilla per-slot trim icon overlay (vanilla icons don't vary by pattern
  either). The written template has its own icon.
- **Share codes:** `tg1:` + base64url of the compressed design. Export copies to the clipboard; import pastes into
  the editor (the server validates on Write, like any drawing).

## Design
**Data (common).** `TrimDesign(name Optional<String>, layer1 Cells, layer2 Cells)` with a codec and a stream codec;
`Cells` is the packed 64x32 4-bit grid. `TrimDesign.validate()` is the one check used by the codec, the C2S packet
and share-code import. `PieceRegions` maps each equipment slot to its UV rectangles (pure, tested).

**Procedural shading (client, pure).** `DesignShader.shade(design, layer) -> int[] grayscale` produces a base
texture in the vanilla trim grayscale key, so palettes, dust and all styles apply unchanged.
- Works per UV face (faces are separate on the sheet, so shading never bleeds across an unwrap seam).
- Starting point: a bevel/emboss from the shape. Distance to the shape edge sets the base shade, light from the
  top-left brightens upper-left edges and darkens lower-right ones, mapped to the 8 shades. Pinned cells override.
- Tuned against vanilla patterns by eye in step 2; parameters are constants first, not player settings.

**Rendering (client).** `EquipmentLayerRendererMixin` already chooses the trim base texture. For a `Design` it
asks `DesignTextureCache` for the shaded layer (keyed by design hash + layer) instead of the pattern's texture, and
the rest of the pipeline (palette, pulsing, overlay mask, magmatic alpha) runs as for vanilla. Spike: confirm every
style takes a generated base texture without its own special case.

**Station (common + client).** `TrimmingStationBlock` + `TrimmingStationMenu` (input slot, output slot). The
client `TrimmingStationScreen` holds the in-progress design; Write sends `WriteDesignPayload(design)` C2S; the
server validates, checks the cooldown and that the input is a blank or written template, consumes one, then puts the
written template in the output.
- **Editor:** piece tabs, draw/erase, advanced toggle with a shade picker (0-7), undo, clear, name field,
  export/import, preview material picker (any palette, preview only).
- **Flat view:** the piece's UV faces laid out as a net, always available.
- **3D view (if feasible):** the piece's armor model parts rendered in the screen with the live texture, drag to
  rotate. Painting on the model ray-picks the boxes and maps the hit to a UV cell. If picking proves too costly,
  the 3D view ships view-only and painting stays on the flat view.

## Steps (one PR each)
1. **Data.** `TrimDesign`, `Cells`, `PieceRegions`, `PatternSource` union and compatible codec, blank and written
   template items, `trimsgalore:design` component, smithing (consumes the template) and copy recipes, share-code
   codec. JUnit: codecs, validation, share-code round trip, old saves decode. GameTests: smithing, copy, template
   consumed, save/load. No visuals yet (render falls back to no trim).
2. **Render.** `DesignShader` (JUnit on fixture shapes), `DesignTextureCache`, mixin branch, styles on designs.
   Client GameTest: a fixed design renders only inside its drawn pixels on each piece; pinned shades read back as
   the palette's shade; a styled design animates. Screenshots.
3. **Station + flat editor.** Block, menu, screen, flat net editor, advanced shades, `WriteDesignPayload`,
   validation and cooldown. GameTests: write from blank, rewrite a written one, reject without a template, reject a malformed design,
   cooldown.
4. **3D viewer.** Model preview with rotation; then paint-on-model picking (or view-only fallback, decided in the
   step).
5. **Share codes UI, art and close.** Export/import buttons, final original textures, graduate decisions to
   `architecture.md`, phase-end client GameTest.

## Out of scope
Designs for non-armor items (horse/wolf armor, shields, elytra), editing an applied trim on armor, free colors
outside the palette, animated designs, per-world design registries, a design browser/gallery.

## Future goals (unscheduled)
- Custom written-template icon (user, 2026-11-27): the player draws their own icon for a written template in the
  station (an "Icon" tab beside the four pieces). Drawing only uses the 3 blue shades of the written-template art,
  painted over the blank trim template icon as the base. Default = today's question-mark written-template icon.
  Stored in the design component; shown as the item icon, in the journal and in the Load popup.
  Open: whether copies keep it.
