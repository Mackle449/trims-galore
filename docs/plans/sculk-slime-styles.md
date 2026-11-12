# Echoing and Slime styles, rainbow uncolored Pulsing (plan)
_Drafted 2026-11-11 against MC 26.3. Builds on `portal-styles.md` and `phase-3-styles.md`. Mockup: workbench v48
(Styles bench: Echoing, Slime; Dust mixer with no materials + Pulsing for the rainbow)._

## Decisions (user, 2026-11-11)
- Echo shard style = **Echoing** (sculk look; named by user). Looks only, no gameplay effect. Rejected: sonic
  ripple, afterimage (v35), Warden heartbeat with anger (v36), kill-triggered bloom (v37-v39).
- Blooms answer **nearby sounds like a sculk sensor** (user): the wearer's own steps count, sneaking is silent,
  attacking always gives a bright bloom; 0.5 s rest; passive echoes every 4 s, subtle only. Speed 0.75 texels/tick, life 110.
- **Slime** style: a gradient scrolling vertically down the body.
- **Uncolored Pulsing** (milk) pulses through the rainbow: each pulse comes back as the next color.

## Echoing (`trimsgalore:echoing`, additive `minecraft:echo_shard`, uncolored: yes)
- Look: vanilla `block/sculk` read at runtime (4 frames, 20 ticks, interpolated; never committed). It has exactly
  8 colors: rank by luminance, rank i -> palette shade i. Trim texel shades are ignored (like Gateway).
- Light: specks (shades 0-1, faded to 2) full-bright; the rest takes world light.
- Sound bloom (client only, no packet): a sound within 8 blocks of a wearer triggers a bloom: a Gaussian ring
  (width 1.6 texels) from a hashed origin, radius = age x 0.75, plus a fading wake; full-bright, toward a near-white
  tint of shade 0. Strength = 1 - 0.75 x distance/8 (footsteps x0.6) scales brightness and life (55-110 ticks).
  Footsteps count, the wearer's own included; the wearer's own steps rise from the feet as a curved arch (user):
  distance = hypot(bodyX, 32 + 6 - bodyY) - 6 (+-0.5 texel jitter; bodyX = sideways distance from the body midline); sneaking entities make none (vanilla sensor rule). 10-tick rest after
  each accepted sound, so walking blooms on every other step.
- Attack: the wearer attacking blooms at strength 1.3 (wider white-hot core), ignoring the rest. Local player: an
  attack that hits an entity; other wearers: their swing that lands a hit (spec picks the client signal). Implemented (2026-11-11):
  the local player's entity hits only; other wearers' attacks have no client signal without a mixin (their victims
  still get hit blooms).
- Hit (user): when the wearer takes damage from a source with a position, a bloom (strength 1.15, ignores the rest)
  starts from the struck point: the face toward the source in the wearer's body yaw (or the head top if from above)
  at the source's height clamped to bodyY 0..32, on that face's horizontal centre. Projectiles (user): the arrow's
  own position gives the exact point, sideways offset included; melee (user): a ray from the attacker's eye along
  its view hits the wearer's box (miss = face-centre rule). Client trigger: `LivingEntity.handleDamageEvent`.
- Passive echo every 80 ticks at strength 0.35 (faint; never the white-hot core). Shared timings (user, 2026-11-11):
  4 phase groups (hash of entity id mod 4, offset group x 20 ticks), origin hashed per group and bloom; a wearer with
  only passive echoes draws its group's shared cached frames, and only real triggers (sound, step, attack, hit) give
  it its own texture (which includes its group's echo) until they expire.
- Hook: a client sound listener (sound position vs wearers in range); spec decides how per-entity bloom state reaches
  the trim texture (repaint only that wearer's texture, or a few shared bloom phases). Implemented: per-wearer overlay
  texture while blooming; the entity comes from the armor's render state (player id, else type + position).
- Uncolored: vanilla sculk colors exactly.

## Slime (`trimsgalore:slime`, additive `minecraft:slime_ball`, uncolored: yes) - DONE (2026-11-11)
- Look: shade = triangle wave of `bodyY / band_px - t / period_ticks` over shades 0..7, mixed with the trim's own
  shade (`mix` 0.3). Defaults: period 60 ticks, band 24 px, one step per tick (user, 2026-11-12). No lighting change.
- `bodyY` = height on the player in model pixels (0 head top .. 32 soles), from a fixed table of the 64x32 humanoid
  armor sheet (head 0-8, body and arms 8-20, legs and boots 20-32; top faces = part top, bottom faces = part
  bottom). Same table for both layers. Items and the dust icon: the icon row stretched to 0-32.
- Uncolored (user): a scrolling rainbow gradient: same phase, hue = phase x 360 (one wheel per band, seamless),
  lightness/chroma from the trim's own shade on the rainbow ramp (L 0.93..0.29, chroma 0.07-0.16).

## Rainbow uncolored Pulsing - DONE (2026-11-11)
- Pulsing joins the milk list. Uncolored (user, 2026-11-11: the step version): it pulses as usual and returns from
  each dark trough as the next rainbow color in order (OKLab hues 29, 60, 105, 145, 200, 262, 320); the color swaps
  at the darkest point (half a period in). Palette per hue: OKLab lightness ramp L = 0.93..0.29, chroma 0.07-0.16,
  then the normal pulse shift. Same on items. Rejected: a smooth hue fade with no pulse (v43), and a hue spread over
  the body (v37, read as scrolling).

## Order
Echoing first (needs the sound hook and per-entity bloom state), then Rainbow Pulsing and Slime (pure client, share
`bodyY`). Each style change: workbench first, then one client GameTest at the end.
