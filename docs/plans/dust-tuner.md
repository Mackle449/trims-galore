# Dust tuner (plan, unscheduled)
_Drafted 2026-11-11 against MC 26.3 / Fabric API 0.165.2. Builds on phase 2 dust, phase 3 styles and the phase 4
station screen (`docs/claude/architecture.md`). Not scheduled yet; the user picks when (after phase 4 at the earliest).
Mockup: workbench artifact, "Tuner" tab (v49); its open-question toggles change the mockup live._

Done when: at a new station block, a player designs a dust down to every palette shade with real color pickers, picks
its style, sees the full bill of materials, puts those in, and gets tuned dust that trims armor like any dust; and a
trimmed armor piece put back in later can have its animation tuned. It is expensive: total freedom, paid for.

## Request (user, 2026-11-11)
- A crafting station where you **design a dust**: each palette shade picked with actual color pickers; shades need not
  differ in brightness.
- The station **lists every material** to put in to craft that dust.
- **Expensive**, in exchange for complete control of trim colors, styles "and whatever else".
- **Armor piece tuning:** put an already-trimmed armor piece into the station afterwards to tune its animation (not
  its colors).

## The constraint (why pricing needs new data)
The server has no palette colors (palettes are client PNGs), so it can't price a color by itself, and it must not trust
a price the client computes. So the plan adds a small **server-side pigment table**: per trim material, its 8 shade
colors as OKLab chroma (a, b), as datapack JSON (`data/<ns>/trimsgalore/pigment/<material>.json`). Packs add entries
for modded materials; a material with no pigment is never asked for. (One average color per material was tried in the
mockup and rejected: a pure gold palette priced as five materials.)

## Customization (user, 2026-11-11)
- "As much customization as possible": a **basic** mode (palette + one style) and an **advanced** mode.
- Advanced = **per-style advanced options**: each style exposes far more of its own settings. A layer stack (combining
  effects, styles as presets) was proposed and set aside for now ("dont need them yet"). Decided style by style,
  Pulsing first.
- **Pulsing advanced** (user, 2026-11-11; workbench v66): one palette only ("there has to be some limitations"), all
  at once (no ripple). A looping timeline: a color timeline on top, a result strip, a brightness curve below. The palette
  works in one of two modes:
  - **Slide** (color timeline unused): the old way; the curve slides each pixel through the palette's own shades.
    Basic Pulsing is this at default settings; its dark floor is dropped everywhere (user, 2026-11-11).
  - In both modes the curve only fades between shades: bottom = 7 shades darker, no extra darkening, no depth or
    dark-floor settings (user: "seems unnecessary"). "Past the darkest": hold on shade 7 (default) or loop back to the
    brightest (modular; the bottom is then a full 8-shade trip back to the start). Looping replaced the shade-rotation
    slider (user).
  - **Fade between colors**: color stops pick palette entries; at any moment the whole trim is one color (fading to the
    next), shaded with that color's generated 8-shade ramp, and the curve slides through that ramp. A ramp copies the
    shape (lightness steps, chroma ratio, hue drift around shade 2) of the vanilla material nearest in hue (grays: the
    nearest gray material by lightness), with the picked color as the main shade (index 2).
    Each color stop also has its own contrast and brightness (integers -20..20, default 0; workbench v210, 2026-11-24):
    `rampAdj` rescales the stop's ramp lightness around its mean by 1.05^con and shifts it 0.03 per brightness step.
  - Special Pulsing = the user's preset (2026-11-24, replaces the rainbow): palette #ff4f40 #f07e00 #96aa00 #00c436
    #00bfe5 #2184ff #a250ff #fa50c1; colors mode, hold, loop 320, smooth curve and fade, curve points (k/8, -1) and
    ((k+0.5)/8, 0), stops ((k+0.5)/8, shade k, contrast 6) for k = 0..7 (game: `SpecialPresets.specialPulsing`). A
    special dust put in the tuner loads it.
  - Timeline (2026-11-24, workbench v212-v218): dragging snaps a point's time to a stop's (and a stop's to a point's),
    and a point's height to another point's, within the hit radius; the "Snap: on/off" button above the timeline (UI
    only, not saved) turns it off, Alt frees one drag (`TimelineSnap`). Switching palette to "fade between its colors"
    lays out 8 stops ((k+0.5)/8, k, 0, 0), curve points (k/8, -1) and ((k+0.5)/8, 0), smooth fade, loop 320. The 3D
    preview has an "Armor:" cycle under "Trim:" (same armor as the main page). Generated ramps never use lapis as a template.
- **Twinkling** (user, 2026-11-11): standard sparkles are the palette's lightest shade, all equally bright, rendered
  procedurally (never repeating). **Advanced** (workbench v75): sparkles per tick (per 16x16 texels), sparkle length,
  shape (smooth / blink), size (1 pixel / soft halo / cross / big bloom), color (lightest shade, a picked palette
  shade, random shade per sparkle), peak, glow on/off. No timeline graph. Dropped: near-white + hue hint, peak
  variation, share of pixels, own-shade-lighter, flash/double shapes, sweeps, shade mask, trim dimming, rainbow.
- **Slime** (user, 2026-11-12; workbench v81): standard = period 60, band 24, down, triangle, mix 0.3, one time step
  per tick (32 per period read steppy). **Advanced:** period, band, direction (down / up), wave shape (triangle / smooth / sawtooth dark-to-light), own-shade mix,
  trim brightness blend (user, 2026-11-14: 0..1, OKLab lightness pulled toward the texel's own shade; standard 0, so flat
  palettes can still show the trim's shading). Game (2026-11-15): `shape` (tri / sine / saw) and `trim_brightness` are
  optional style JSON fields.
  Dropped: sideways, diagonals, drip, shade range (always all 8 shades).
- **Magmatic** (user, 2026-11-12; workbench v83, game #53): standard = lava value straight onto the palette, brightest =
  shade 0, darkest = shade 5; no hot spots, no hot color. **Advanced:** lava (flowing / still), speed, shade range
  (the same picker as Gateway and Voided, either order: light above dark inverts the lava; user, 2026-11-26).
- **Gateway** (user, 2026-11-13/15; workbench v96, game 2026-11-15): standard = portal shading over the whole palette
  (brightest swirl = shade 0, darkest = shade 7), light 11, frame smoothing on (4 sub-steps per frame). **Advanced:**
  speed, shade range (lightest and darkest, either order: light above dark inverts the swirl), light level, smoothing.
- **Voided** (user, 2026-11-14): standard and special brightness 2; the tuner goes up to 8 (game: `MAX_BRIGHTNESS` 8,
  color strip range 8). Other options still to discuss.
- **Echoing** (user, 2026-11-12; workbench v87): standard breathing is twice vanilla sculk speed (a frame every 10
  ticks). **Advanced:** breathing speed, bloom speed, bloom life, bloom color (lightest = standard / a palette shade),
  idle pulse interval (0 = off), blooms on footsteps / sounds / attacks / getting hit. Dropped: speck glow, picked color, shade remap.
- Gateway (user, 2026-11-15; v88, v97): standard = full range (brightest swirl shade 0, darkest 7, smooth, light 11;
  contrast dropped). Advanced, all kept: speed, shade range (palette picker, two markers, either order = inverted
  swirl), light level, smoothing.
- Voided (user, 2026-11-15; v99): standard brightness 2 (special too). Advanced: brightness (to 8), star speed,
  shade range (palette picker: nearest/farthest layer, standard 0/7, either order), star layers (1-15), stars fixed
  to the screen (standard) or to the armor. All kept, nothing added (user, 2026-11-15). Star scale goes to 8, and
  a black shade is black; advanced "background" = sky (standard, gray) / end sky (vanilla's colors, in the special preset,
  pickable by anyone; palette-shade backgrounds: separate design, pending) (user, 2026-11-26).
- Twinkling sparkle lift (user, 2026-11-15: "more apparent, especially on darker palettes like netherite"; v99):
  the sparkle color's OKLab L moves halfway to white (fixed 0.5; slider removed, user 2026-11-15). Netherite sparkle 90 -> 170.
- Special Twinkling = opal (user, 2026-11-15; v101; replaced v100's glitter, which needed an extra setting): only
  standard Twinkling settings. Palette = pale pastel rainbow, OKLab L 0.95 - 0.05k, C 0.05, hue 0.5 + k/7 turns;
  sparkle color = random shade.
- **No presets** in the tuner yet (user, 2026-11-11: "we'll get there"), except the special ones below.
- **Special = presets** (user, 2026-11-13: "special settings should be fully reproducible in the tuner"): a special
  trim is a palette that reproduces the style's own look plus that style's settings, and a special dust put in the tuner
  loads it. Texture styles take 8 shades from their texture by brightness (OKLab mean of each brightness band, brightest
  = shade 0); rainbow styles use `RAINBOW8` (OKLab L 0.7, C 0.15, hue 0.5 + k/8 turns, 8 distinct hues). Magmatic: lava palette, shades
  0 to 7. Gateway: portal palette, shades 0 to 7 (standard Gateway = the middle 6, 1..6). Echoing: the sculk's 8 colors. Voided: vanilla's layer colors
  normalized, brightness 2. Slime: `RAINBOW8`, saw, mix 0, trim brightness 1. Pulsing: the preset above. Game
  (2026-11-15): `SpecialPresets`; the wire stays `PaletteSource.None` + a special style.
- A **break-it toggle** lifts every limit in the mockup and flags what the server would clamp or reject.
- Extra controls (per-shade glow, per-piece palettes, animated palettes, timing curves) are decided style by style.

- **Tuner screen decisions (user, 2026-11-20):**
  - Twinkling sparkle colors: lightest / palette shade / random / **under** (the texel's own shade) / **white**; the OKLab lift
    (halfway to white) applies to all.
  - Advanced page has a **Reset** button (back to the style's defaults).
  - **Pins + Blend** replace the Gradient toggle: double-click a shade to pin it; Blend fills between at least 2 pins.
  - **Tune armor is its own page:** one piece, before | after preview; Craft becomes Apply.
    - *Superseded (user, 2026-11-23): Tune armor dropped, tuner = dust only.*
  - Whole-palette **Sat / Bri / Con / Hue -/+** in OKLab, about 5% per click, shift = 4 steps, all shades including pinned.
  - **Flip** reverses the palette and its pins; Undo / Redo.
  - The tuner screen renders like the station.

- **Rule (user, 2026-11-11):** every standard style is its tuner style at default settings (one parameterized
  renderer per style), and the workbench always runs the game's exact algorithm.

## Defaults (proposed; change any)
- **Block:** "Dust Tuner" (name open), its own block and screen; reuses the phase 4 preview widgets. Recipe: smithing
  table + 2 amethyst shards + 1 diamond + 1 copper block (tune later).
- **Design mode:**
  - 8 swatches. The selected one is edited with a saturation/value square, a hue bar and a hex field; OKLab L/C/h is
    shown. A lightness bar under the swatches shows each shade's brightness; no order is enforced.
  - Starting points: load any vanilla material or the mixer's blend, ramp from one shade, flat (all one color),
    reverse, rainbow. **Superseded (user, 2026-11-24, workbench v220):** Load... = a 6 x 2 popup of the 12 materials'
    item icons only (tooltip = name); no ramp/flat/reverse/rainbow.
  - Style: any style (its additive goes on the bill), plus an optional glow add-on (decided 2026-11-15: glow is an on/off flag, see `architecture.md`).
  - Live preview on armor and the dust icon, all styles animating; make 1-8 dusts.
- **Pricing (server, pure, deterministic):** the client sends the design; the server computes the bill, and the screen
  shows the server's answer (the client previews with the same function). **Superseded 2026-11-20 by "Pricing
  rework" below** (the weight-summing and base-cost bullets here are history).
  - Per shade: the nearest mix of 1-3 pigments in OKLab chroma (lightness is free), giving material weights. Material
    items = the weights summed over shades, rounded up per material (8 gold shades cost 8 gold ingots).
  - **Unreachable colors (superseded by "user 2026-12-12: exact colors, same bill"; was user, 2026-11-15: "no catalyst, just an approximate craft"):** no extra item. A shade no
    pigment mix reaches is crafted as its nearest reachable color, and the preview shows that approximation.
  - **Base cost per craft:** none for now (user, 2026-11-15). A style adds its additive; glow adds a glow ink sac.
  - Everything scales with the dust count. All numbers live in one recipe JSON (`trimsgalore:dust_tuning`).
- **Inputs:** input slots plus an output slot; the bill shows have/need per row; Craft unlocks when every row is met and
  consumes exactly the bill. Hoppers can fill the inputs.
- **Tune mode (animation only):** a trimmed armor piece in the slot keeps its pattern, colors and style. The player sets
  speed (x0.25-3), offset (a fraction of a cycle, so pieces of a set can run out of step) and the style's own numeric
  params, stored as `style_params` on that piece's trim. Cost per tune: 1 of the style's additive. Glow is
  an on/off flag (no levels), nothing to tune.
- **Data:**
  - Tuned dust carries its palette as the existing `PaletteSource.Colors` (wire id 1, 8 ARGB) plus the usual
    `trimsgalore:style`; no new palette kind.
  - `trimsgalore:trim` gains optional `style_params` (speed, offset, the style's numeric params), validated against
    ranges declared in the style JSON. Absent on all existing trims, so saves stay compatible.
- **Tuned dust is final:** the mortar, the styling recipe, the stylish gem and the dust separator all reject it (no composition).
  It stacks only with identical tuning.
- **Validation/limits:** alpha 255 only (no invisible trims); params in range; one craft or tune per second per player.

## Steps (one PR each)
1. **Data + pricing (server, JUnit):** pigment table + codec, `style_params` with range validation, the pricing
   function and `dust_tuning` recipe JSON. JUnit: codecs, old saves decode, pricing cases (a vanilla palette costs only
   its material, neon is approximated to its nearest reachable color, linear in count).
2. **Render** (split 2026-11-20; speed/offset on the shared clock dropped; one client GameTest at the end of 2b):
   - **2a (done): plumbing + every option that is already a value/constant in render code.** `ResolvedTrim.params`,
     `StyleSettings` (effect -> special preset -> params); pulsing `period_ticks`; twinkling rate/length/`peak`; slime
     all six; magmatic source/speed/shades; gateway speed/light/shades/smoothing; voided brightness/layer shades;
     echoing `bloom_speed`/`bloom_life`. Standard looks win: echoing bloom 110/0.75, twinkling size `halo`.
   - **2b (done): the missing features.** Pulsing loop/smooth (`fade` accepted, drawn as slide; color stops wait for step
     3); twinkling shape/size/color/glow; voided star speed/layers/anchor; echoing breathing speed, idle pulse, per-piece
     triggers, bloom color. Standard looks win: twinkling glow 1, echoing idle pulse 80.
2c. **Pricing rework (server, JUnit):** see "Pricing rework" below: distinct-material bill + `priceMixes`, stylish
   gem base, `dust_tuning` fields, coal material, styling recipe + 1 shard.
3. **Block + screen:** pickers, bill panel, craft payload with server re-pricing and cooldown, tune mode. Matches the
   approved workbench mockup. GameTests: exact consumption, under-paid rejection, tampered price ignored, tune keeps
   pattern/colors/style.
4. **Polish:** art, lang, advancement; phase-end client GameTest.

## Settled questions (user, 2026-11-15)
- Base cost: none for now ("ill think about it later"); a craft costs the color materials + the style's additive
  (+ glow ink sac). Revisit with pricing.
- Its own block ("Dust Tuner"), not a trimming station mode.
- Pigment table: vanilla's trim palette values, read at runtime (no copied files).

## Glow (user, 2026-11-15; workbench v98)
- Glowing is no longer a style: it felt insignificant as the only non-animated one. Glow is an on/off add-on for
  any trim: a glow ink sac on the dust (the dust keeps its style), and the trim is drawn full bright.
- Self-lit styles keep their own light (Magmatic full bright, Gateway light 11, Voided ignores light); glow raises
  them to full bright where they aren't already (Gateway 11 -> 15).
- Pulsing on a free palette (user, 2026-11-15): slides by shade number, whatever the colors' lightness order.

## Workflow (user, 2026-11-15; workbench v106)

> **Superseded (user, 2026-11-23): Tune armor dropped, tuner = dust only.** The Tune armor page, target/copy-from slots, mode toggle, Apply and the server tune path are removed; restyling a trimmed piece = craft a new dust and re-trim at the smithing table. Kept below as history.
- **Superseded (user, 2026-11-24, workbench v221): bill slots, no chests.** One ingredient slot per bill row in the
  tuner (ghost item + count when empty, red when short, leftovers of a changed design red after the rows); Craft and
  Modify take exactly the bill, extras stay; closing returns everything (no block entity). Creative stays free.
- **Materials come from an adjacent inventory (superseded above):** "it should pull the materials from an adjacent inventory as long as
  they are sufficient". No input slots. Craft takes the whole bill from a container next to the tuner, and only
  when it holds enough of everything. The screen shows ready / N missing / no chest.
- **Tune armor = the dust-tuning settings on an existing piece:** "you should not be able to change the palette".
  The piece goes in its slot. Style, glow and the advanced settings are editable, and the palette, picker and Load
  are locked. Apply costs 1 of the style's additive.
- **Screen (v108):** palette + picker left; previews, armor/count arrows, Style, Glow, Advanced right; Needs ->
  Craft -> output beside the inventory. Advanced is a second page with game sliders and cycle
  buttons beside a 3D preview.
- **Base cost idea (user, 2026-11-15): trim shards,** "a user could create some sort of mystical trimming
  shards/substance by grinding up trims". It ties in with the grindstone removal in `trim-removal.md`, so grinding
  a trim off armor yields shards.
  - **Yield (user):** more for fancier trims. Proposed: 1 for a plain vanilla trim, +1 for a style, +1 for glow, and
    +1 for a custom station design (numbers to tune).
  - **Uses (user):** tuner crafts, tune armor (Apply), station writes, and style dusts (dust + additive) all cost
    shards. Proposed: 1 each per craft or apply (to tune; the station write may cost more).
  - This loop makes collecting and grinding trims feed the creative tools.
- **Special stays an easter egg (user, 2026-11-15):** "the special options should be sorta easter eggs we'll expand
  on later". The tuner has no Special button and no gem load. The stylish gem on dust remains the only route, and the presets
  behind it are unchanged.
- **Settled (user, 2026-11-15; workbench v109-v112):**
  - Shards base cost: 1 trim shards per craft and per Apply, nothing else scales it (yet).
  - Tune armor: no speed or offset; it is the style's advanced page and nothing else.
  - Materials: every adjacent container (all 6 sides) is combined to meet the bill.
  - Needs: a short item's slot turns red and shows how many are missing; Craft stays greyed out.
  - No Advanced on/off button: opening the Advanced page turns advanced on for that style.

## Recipe and gradient palette (user, 2026-11-19)
- **Dust Tuner recipe:** shaped
  ```
  G . G
  . B .      G trimsgalore:stylish_gem, B minecraft:smithing_table, C minecraft:comparator
  G C G
  ```
- **Gradient palette:** a Gradient checkbox under the color picker.
  - On: pinned shades are color stops. Turning it on pins shades 0 and 7; editing a shade pins it. An Unpin button unpins
    the selected shade (at least one pin always stays).
  - Every unpinned shade is an even OKLab interpolation between its nearest pins (a copy of the nearest pin outside the
    outermost pins).
  - Off: the filled palette stays as it is and every shade is editable on its own. Loading a palette turns it off.
  - The workbench Tuner tab (v160) has the exact math (`tuFill`); the game must match it (pinned JUnit).

## Pricing rework (user, 2026-11-20; workbench v178) - spec for step 2c

> **Superseded (user, 2026-11-23): Tune armor dropped, tuner = dust only.** The Tune armor page, target/copy-from slots, mode toggle, Apply and the server tune path are removed; restyling a trimmed piece = craft a new dust and re-trim at the smithing table. Kept below as history.
Replaces the weight-summing price. The workbench Tuner tab (`mixCands`, `priceMixes`, `tuBill`) is the reference;
the game ports it exactly (pinned JUnit).
- **Bill (craft of n dusts):** 1 stylish gem per craft (not per dust; replaces trim shards); n of each **distinct
  pigment material** the design's mixes use (1 per material per dust, however many shades use it); n of the style's
  additive if styled; n glow ink sacs if glowing. A plain vanilla palette = 1 gem + n of its material.
- **Tune armor (Apply): free** (user, 2026-11-20); replaces the earlier "1 of the style's additive" and "1 shard" costs.
- **Price candidates per shade: scheme C "mix + lightness"** (user, 2026-11-20, chosen in the Pricing lab v182 over
  A current / B nearest shade / D grays by lightness; workbench `plMix3`). Points = every shade of every material
  except netherite (coal is the only dark neutral), ordered by material id then shade, duplicates kept. Space =
  full OKLab with lightness scaled: v = (L*sqrt(`mix_lightness`), a, b), `mix_lightness` 1 (0-4); target the same.
  - singles: every point, Euclidean distance; pairs: every i<j (skip |B-A|^2 < 1e-12) whose projection u lands
    strictly inside (0,1), distance to A+u(B-A), parts (i: 1-u, j: u). No triples.
  - keep every candidate within `best + mix_tolerance` (0.01) of the best distance. A candidate's materials = the
    distinct materials of its points.
- **Color candidates (unchanged, chroma only):** the dust's color still comes from the old `mixCands` on (a, b)
  (singles, pairs, triples among the 12 nearest); only the price uses scheme C.
- **`priceMixes` (pick one mix per shade):** pass 1: per material, the number of shades with any candidate using it
  (`freq`). Pass 2: shades in order 0-7, `used` starts empty; take the candidate with the lexicographically smallest
  key (new materials not in `used`, materials count, -sum of `freq` over its materials, distance), values equal within
  1e-9, ties keep the earlier candidate (singles, then pairs, in enumeration order); add its materials
  to `used`. The bill's materials = the union of the picks.
- **The color the dust gets** (superseded by "user 2026-12-12: exact colors, same bill"; was user, 2026-11-20): unchanged by the tolerance. A shade the closest mix reaches (< 1e-4) keeps
  the design's color, else it gets the closest mix's chroma at its own lightness (`approximated`, as today; user
  2026-11-20 kept this rule under scheme C). Price candidates never move a color.
- **Bill hover (screen, step 3):** hovering a material row marks every shade whose pick uses it (white bar on top);
  hovering a shade shows its pick as "60% Gold Ingot, 40% Copper Ingot" (point weights summed per material, rounded
  %). `DustBill` carries the per-shade picks (material -> fraction) so the screen shows the server's answer.
- **`dust_tuning.json`:** drop `items_per_shade`, `shards_item`, `shards_count`; add `items_per_material` (1),
  `mix_tolerance` (0.01, 0-0.1), `mix_lightness` (1, 0-4; scheme C), `base_item` (`trimsgalore:stylish_gem`), `base_count` (1, per craft). Keep `max_pigments`, `max_count`, `additive_count`, `glow_*`. Old fields are ignored.
- **Coal trim material** (coal or charcoal): `data/trimsgalore/trim_material/coal.json`; coal and charcoal get
  `provides_trim_material` through Fabric's default item component event (no mixin); palette PNG
  `textures/palettes/trim/coal.png` (`palette_id` `trimsgalore:trim/coal`; 26.3 has no trim atlas list) from the workbench colors `5a575b 3e3c40 302e32 2b282c 211e22 181619
  0e0c0f 080709` (neutral ramp at netherite's lightness steps, hue from the coal item; ours, not a Mojang copy);
  its pigment JSON generated like the others; lang name. Mortar, station
  and tuner pick it up as any material. Worker checks the worn render and the item icons with a modded material.
- **Styling recipe:** mortar + 1 dust + 1 additive **+ 1 trim shards** = 1 styled dust (`StyleDustRecipe`, item and
  count from the recipe JSON so packs can change it).
- **JUnit (few):** fixtures made by running the workbench functions in node on the game's pigment values: a vanilla
  palette = its material only; a two-material gradient where tolerance saves a third material; reuse order (an
  earlier pick decides a later shade's tie); linear in n; gem once per craft; neon still approximated. One test for
  coal on the station/mortar path; one for the styling recipe needing the shard.

## Tuner additions (user, 2026-11-22)

> **Superseded (user, 2026-11-23): Tune armor dropped, tuner = dust only.** The Tune armor page, target/copy-from slots, mode toggle, Apply and the server tune path are removed; restyling a trimmed piece = craft a new dust and re-trim at the smithing table. Kept below as history.
- **Color cycling on your own palette** = Pulsing "fade between colors" (color stops over palette entries); it must
  ship in step 3 with the color-stop timeline (the renderer already accepts `fade`, drawn as slide until then).
- **Voided:** add **star scale** (stars fixed to the armor need it; untuned in game); star speed up to 8 (the game
  already allows 8; the workbench must match); **star layers become a min/max range** (layers outside it hidden)
  instead of a single count (1-15 each; the sky always stays). Workbench v188: star scale 0.25-4, default 1, on both
  anchors (stars drawn bigger above 1); star speed 0.25-8; min above max = sky only (flagged). Game: `layers` ->
  `layer_min`/`layer_max`, new `star_scale`.
- **Load a dust (step 3):** placing any dust in the tuner loads its current settings (palette, style, glow, advanced).
  The player then either **modifies that dust** with the changes or **crafts new dust** with them. Special dusts load
  the same way, their preset settings shown (replaces "no gem load": special settings are no longer hidden in the
  tuner; the stylish gem stays the only way to make one). **Modifying is free** except materials the new design adds
  (a pigment material or style additive the dust lacked, glow ink sac); no stylish gem or shards base cost.
- **Copy a tune (step 3):** the Tune armor page gets a "copy from" slot; a tuned piece there loads its style, glow and
  advanced settings onto the target piece (the target keeps its palette); Apply stays free.
- Mock v189: dust slot right of the dust preview (count shown); with a dust in, Craft shrinks and Modify appears beside
  it; hovering Modify switches "Needs" to "Modify needs". Tune page: target slot < copy-from slot.

## Gaps kept for later discussion (2026-11-22)
Most texels use shades 0-2 (shades 3-7 barely show; no two-tone control); no style combining (layer stack); glow all-or-nothing (per-shade glow); no set coordination (offset /
wave across pieces); sparkle color can't be a free pick.

## Future: Gateway texture alignment (user, 2026-11-25; unscheduled)
A tuner advanced setting for how Gateway's `block/nether_portal` texture lines up on the trim (today: the fixed
mapping from `LavaShading`/`animated_texture`). To discuss before mocking (workbench first): which controls
(rotation 0/90/180/270, flip, offset, scale, swirl direction?), whether alignment is per face or continuous across
the piece/set, and whether Magmatic gets the same setting. Needs an `animated_texture` param, tuner UI, pricing
unchanged.
