# Trims Galore trailer: shot order v4 (2026-12-02)

User: no words at all; heavily visual, like someone learning by doing it themselves (first person, real hands/GUI);
cuts locked to the music. Escalation: plain trim -> mixing colors -> animated styles -> tuner + station.
Timed in bars of a ~120 BPM track (1 bar = 4 beats = 2 s), so it fits whatever track is picked; ~32 bars = ~64 s
plus the logo. Cut ON the beat; actions (click, grind hit, trim applying) land on beats or snares.

| Bars | Music | Shots (first person unless noted) | Cut rate |
|---|---|---|---|
| 1-2 | Quiet intro, single instrument | Player opens a chest: a plain trim template. Smithing table: applies a vanilla iron trim. Looks down at the chestplate. | 1 shot / bar |
| 3-4 | Same, a little tension | Third person: player stands in the plain trim, shrugs/looks around. Grindstone: grinds an old trimmed piece, a shard pops out (on beat 1 of bar 4). | 1 / bar |
| 5-6 | Beat starts (kick) | Mortar: drops in two different materials; each grind click on a kick; dust appears. | 1 / beat on the clicks |
| 7-8 | Beat continues | Applies the dust: the trim changes to a blended palette (change lands on bar 7 beat 1). Holds up the arm to look. | 1 / bar |
| 9-12 | Build, more layers | Quick swaps: same angle, the trim in 6-8 different blends, one per beat; the player's hand reaching for the next dust between some cuts. | 1 / beat |
| 13 | Riser, last beat silent | Player adds a magma cream to the mortar... cut to black on the silent beat. | 2 shots |
| 14-17 | DROP | Trim bursts into Magmatic (on the drop). Then one style per 2 beats, same armor/angle, darker backdrop: Oozing, Twinkling, Pulsing, Echoing (stomp = bloom on the beat), Gateway, Voided. Player turns/moves so the animation shows. | 1 / 2 beats |
| 18 | Drop tail | Third person orbit around a full Voided set in the dark, held. | 1 shot |
| 19-20 | Breakdown, music thins | Player walks up to the Dust Tuner, opens it. GUI: clicks a swatch, changes its color; the preview armor updates. | 1 / bar |
| 21-22 | Breakdown builds | Tuner: pins shades, Blend fills the ramp (on a beat), switches style, drags an Advanced slider in time with a riser. Takes the crafted dust. | 2 / bar |
| 23-24 | Build | Trimming Station: draws a pattern pixel by pixel (sped up so pixels land on hi-hats). | fast, 1 cut / bar |
| 25 | Riser, silent last beat | Smithing table: written template + the tuner dust... cut to black. | 2 shots |
| 26-31 | FINAL DROP | Payoff montage: the custom drawn trim appears worn (on the drop), then many fully custom outfits (8-12 made by the user; fashion show), runway walks, orbits, glow styles at night. | 1 / beat, last 2 bars 1 / 2 beats |
| 32 | Final hit, then silence | Hero shot: the player from bar 3, now in their own design, same pose/angle as bar 3 (before/after mirror). Hold. | 1 shot |
| +2-3 s | Silence / tail | Logo only (the only text), plus download links in the description/end screen. | |

## Shooting notes
- Same armor stand/player, angle and backdrop for bars 9-17 so only the trim changes (clean match cuts).
- Bar 3 and bar 32 mirror each other: same spot, camera and pose; plain vs custom.
- Hands and GUI visible: first-person screen capture at GUI scale 3-4, slightly slowed cursor movements.
- Pick the track first, then lay a beat grid in the editor and cut to it; record extra length on every action.
- Teasers: bars 5-12 (mixing), 14-18 (styles), 19-25 (tuner + station) each stand alone.

## Look (user, 2026-11-28)
- Basic shader pack (Complementary Reimagined) for lighting; glowing trims bloom under it (#144, strength 0.7).
  Voided renders under Complementary since #148: film every shot with shaders on.
- Tools: Flashback (keyframed camera) for orbit/hero shots, OBS for GUI shots; edited by hand in CapCut Pro.

## Decisions (user, 2026-12-02)
- 64 s full cut (32 bars); teasers cut from it. No new beats (no multi-glow, 3D panels, dynamic light, potion tease).
- Film client: `runClient -Pshaders -Pldl` with Flashback 0.50.0 in gitignored run/mods.
