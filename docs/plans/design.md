# Trims Galore - design plan

Goal: make armor trims as customizable as possible. Three headline features, built in order, each on top of one
custom trim pipeline. Misc features come later and get their own plans.

## Core model (everything depends on this)
A trim on an item = **pattern** x **palette** x **style**, stored in our own data component on the item.
- Pattern: a vanilla trim pattern, or a custom freeform design (pixel mask drawn by the player).
- Palette: a list of colors (vanilla materials map to their vanilla palettes; dust carries a blended one).
- Style: optional animation/visual effect (pulsing, magmatic, twinkling, ...); independent of palette.
- Vanilla trims are converted into / rendered through the same pipeline, so there is one render path.
- Data components sync to clients for free; the server validates anything a client submits.

## Rendering
- Vanilla bakes trim textures from a fixed registry at resource load; ours are generated at runtime from
  (pattern, palette), cached by key, with a bounded cache (eviction) for servers with many custom designs.
- Render on: worn armor, the item icon (inventory/GUI), dropped/held items.
- Styles avoid custom GPU shaders where possible (Iris/shaderpack compatibility): time-varying brightness,
  full-bright light for glowing styles, CPU-animated texture frames, particles. A shader only if a style truly
  needs it.
- Render code lives in its own isolated package so a NeoForge port stays possible.

## Phase 1 - custom trim pipeline (done 2026-11-09, #4-#10)
Data component, runtime texture generation + cache, armor and item-icon rendering, vanilla trims routed through
it. Done when vanilla trims look identical via our path and a hard-coded test palette renders correctly.

## Phase 2 - mortar and pestle, trimming dust (done 2026-11-09, #11-#18)
- Mortar and pestle blends up to 8 items (vanilla trim materials, or existing dust) into trimming dust.
- Output count = number of input items. Every input counts as 1 part, including dust (re-blending 1 dust with
  1 item is a 50/50 mix and yields 2 dust). Palette = per-index average of the input palettes.
- Dust is accepted as the trim material at the smithing table; it carries its composition (and, once phase 3
  lands, style). The client derives the palette (the server has no palette colors). Spec: `phase-2-dust.md`.

## Phase 3 - styles
- Additive in the mortar grid sets the dust's style (one per dust): blaze powder -> pulsing, glow ink sac ->
  glowing, glowstone dust -> twinkling, magma cream -> magmatic. Spec: `phase-3-styles.md`.

## Phase 4 - custom trim template and trimming station
- Custom trim template + new trimming station block with its own menu/screen.
- Freeform pixel drawing on the armor texture layout; the design is stored on the template item.
- Designs export/import as share codes.
- Client sends design -> server validates size/content -> stored on item. Spec: `phase-4-designer.md`.

## Scope
- Armor only at first (incl. modded armor that uses vanilla-style rendering). The data and render model are
  item-agnostic so horse/wolf armor, shields, elytra and tools can follow later without a rewrite.

## Open
- Loader: Fabric (decided 2026-11-08: simpler render hooks, Sodium/Iris audience).
- Exact MC version (latest release): check before scaffolding; armor rendering changed in recent versions,
  which decides where the hooks go.
- Style list and rules; misc features; art (placeholders first?).
