# Stretch goals: trim looks beyond armor (user, 2026-11-26; unscheduled)

Idea: bring the trim look system (material palettes, styled/glow dust, tuner settings) to other things players
color today with dyes.

## Candidates (rough priority)
1. Banners: dust on a banner layer instead of a dye color (palette ramp, animated styles on the pattern mask).
2. Wool and carpets: a styled/paletted block variant.
3. Beds: blanket uses the palette/style.
4. Sheep: dusted sheep shows the look and shears into matching wool.
5. Other dyeables to consider: leather armor/horse armor, shulker boxes, candles, concrete/terracotta, glass,
   wolf collars, signs/text.

## Open questions (discuss before mocking)
- How it is applied: mortar dust used on the item/block/mob, a crafting recipe, or the tuner?
- Is it an item component (banners, beds as items) vs block entity / new blocks (wool, carpet) vs mob data (sheep)?
- Which styles make sense on flat textures (Gateway/Voided on a banner yes; on wool?), and per-player effects toggle.
- Data-driven first (CLAUDE.md): vanilla dye colors are a fixed enum, so this likely needs render hooks or new
  blocks; keep mixins minimal.
- Workbench mockups first (artifact-first cosmetics).
