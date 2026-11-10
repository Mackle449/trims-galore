# Dust separator (plan, after phase 4)
_Drafted 2026-11-10 against MC 26.3 / Fabric API 0.165.2. Builds on phase 2 dust (`phase-2-dust.md`,
`docs/claude/architecture.md` "Dust"). Scheduled after phase 4 (user, 2026-11-10)._

Done when: a block takes unused trimming dust and gives back the trim-material items it represents, exactly
(no gain, no loss of material), and each extraction costs something on top of the dust.

## Request (user, 2026-11-10)
- A block that extracts materials from unused dust, **mathematically equivalent** to the materials used in it.
- It must **also cost something extra** (the dust alone is not enough to pay for it).

## The math (why it is exact)
- A dust's composition is `material -> weight`, weights summing to 840 (`DustComposition`). The mortar makes N dusts
  from N parts, so **one dust = one material item's worth**, split by weight: dust `d` holds `d[m] / 840` of
  material `m`.
- Extraction adds `d[m]` (in 840ths) to a per-material **buffer** in the block entity; each time a buffer reaches
  840 it pays out one item of `m` and keeps the remainder. So 2 dusts of gold+lapis 50/50 give 1 gold + 1 lapis;
  one such dust gives nothing yet and leaves 420/420 in the buffer.
- Totals are conserved: N dusts in = N items out (plus what sits in the buffer). The block never rounds up.
- Known leak, small: mortar re-blends round by largest remainder (a few 840ths can move between materials per
  craft), and the 16-material cap redistributes dropped weights. Vanilla has 11 trim materials, so the cap only
  bites with datapack materials. The extra cost (below) is what makes farming the rounding pointless; step 1
  measures the worst-case drift per re-blend in a JUnit test and records the bound here.

## Defaults (proposed; change any)
- **Block:** "Dust Separator", crafted from original-art textures (recipe: 1 grindstone + 2 iron + 1 hopper +
  1 amethyst shard, shaped; tune later). Menu: dust input slot, catalyst slot, 9 output slots,
  a buffer readout per material (tooltip: "Gold 420/840").
- **Extra cost (user, 2026-11-10): ghast tears.** 1 `minecraft:ghast_tear` per item paid out, consumed at payout;
  no tear, no payout (the buffer keeps filling). Data-driven: one recipe JSON (`trimsgalore:dust_separation`) sets
  the catalyst ingredient and count, so packs can change it. Ghast tear is not a trim material or a style additive
  (blaze powder, glowstone, magma cream and glow ink sac are). Not a yield cut: the request is an exact return.
- **Item per material:** the item whose `provides_trim_material` is that material (vanilla: one each). If several
  items provide one material, an item tag `trimsgalore:separator_output/<material>` picks; else the first by id.
  A material with no item (datapack removed) keeps its buffer and logs once.
- **Styles:** the style additive is not returned (the mortar consumed it as a non-part); styled dust separates
  like unstyled. **Uncolored dust** (style only, no composition) is rejected by the input slot.
- **Breaking the block (user, 2026-11-10):** drops its inventory; fractional buffers are lost (tooltip says so).
- **Automation:** hoppers insert dust (top) and catalyst (side), extract outputs (bottom).

## Steps
1. Data + logic (server, JUnit + GameTest): buffer math (`DustComposition` -> 840ths, payout, remainder),
   material -> item lookup, the `dust_separation` recipe JSON and serializer, rounding-leak bound test.
2. Block, block entity, menu and screen (original art), hopper sides; GameTests for exact return, catalyst
   consumption, uncolored rejection, buffer persistence across save/load.
3. Polish: buffer tooltips, advancement, lang. Client GameTest only at the end (project rule).

## Open questions (for the user)
- Ghast tears per item: 1 (default) or fewer, e.g. 1 per 4 items? Settle when the spec is written.
