# Removing trims and dust from armor (plan, draft)
_Drafted 2026-11-15 at the user's request ("add plans for removing dust/trims from armors"). Nothing is decided:
every item below is a proposed default to discuss before any spec._

Done when: a player can take a trim off a piece of armor entirely, or strip only its dust (colors, style, glow)
while keeping the pattern, and then re-dust or re-trim that piece.

## What a trim is made of (why there are two kinds of removal)
- **Pattern:** from the smithing template (a vanilla pattern or a station-written design).
- **Dust:** palette, style and glow flag (`TrimsGaloreTrim`: pattern, palette, style, glow).
- Vanilla can't remove trims at all, so whatever we pick is new behaviour.

## Proposed defaults (change any)
1. **Remove the whole trim at a grindstone.** Trimmed armor in a grindstone comes out untrimmed, like
   disenchanting. **It yields trimming essence** (user idea, 2026-11-15: "grinding up trims" makes a mystical
   essence), which becomes the tuner's extra cost (`dust-tuner.md` "Workflow").
   - Alternative: the grindstone gives back a blank trim template.
2. **Strip only the dust in a water cauldron.** Using trimmed armor on a water cauldron removes the palette, style
   and glow, and uses one water level, like washing dyed leather. The pattern stays, drawn in the plain special
   trim gray until it's re-dusted.
3. **Re-dust without a template.** Armor that already has a pattern + any trimming dust in a smithing table (empty
   template slot) applies the new dust. This also lets a player change colors without washing first.
   Check: does `DustTrimRecipe` already allow this?
4. **Remove just one part:**
   - Glow: wash removes everything; or an ink sac on the armor removes only glow, like un-glowing a sign.
   - Style: the stylish gem on the armor turns it special, or wash and re-dust?
5. **Refunds:** none. Getting materials back is the dust separator's job, and it only takes unused dust
   (`dust-separator.md`).

## Open questions
- Grindstone essence (user): more for fancier trims (proposed 1 + 1 per style, glow or custom design). Also XP?
- Should washing use a cauldron, or a bucket or bottle of water in the crafting grid?
- Partial removal (glow only, style only): worth it, or wash-everything only?
- Does removal work on station-written designs the same way as on vanilla patterns?

## Not in scope here
- The tuner's "tune armor" mode (it changes animation settings, never removes anything); the dust separator.
