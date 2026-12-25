# Oozing: more gradient directions, and both ways at once

_Ideas only, not agreed (user 2026-12-24: "we will talk about it later"). Don't start. It brings back sideways and diagonal, which the user dropped from Oozing on 2026-11-12._

## What you'd see in the Dust Tuner (Oozing > Advanced)
- **Path (new):** the route the gradient takes over the armor.
  - **Straight:** today's look, now at any angle.
  - **Front to back:** passes through the body from chest to back.
  - **Around:** circles the body.
  - **Spiral:** circles while it climbs or falls.
  - **Rings:** spreads out from the middle of the chest.
- **Angle (new, Straight only):** 0 to 165 degrees in steps of 15. 0 is vertical, 90 is sideways, and the rest are diagonals.
- **Direction (already there):** flips the flow. Together with Angle that covers every direction.
- **Travel (new):** **one way** (today), **both ways** (starts in the middle and flows to both sides; Direction makes it flow inward), or **back and forth** (flows one way, then returns).
- Speed, band width, wave shape, shade mix and trim brightness work with every path.

## What stays the same
- Oozing's normal look, and every dust and trim people already have.
- Gem dusts with Oozing keep their look. They're ordinary dusts, so they get the same new settings.

## The main problem: arms and legs
- Minecraft uses one armor texture for both arms and one for both legs, mirrored. A one-way sideways or diagonal flow, or one circling the body, would run the wrong way on one arm and one leg.
- **Both ways** can avoid this for sideways and diagonal by being mirrored left to right. Diagonals become a V shape across the body.
- For one-way flows, Around and Spiral, I'd test drawing the left and right limbs separately. If that's too slow or breaks shader packs, those limbs stay mirrored and you decide whether it looks good enough.

## How it's built
- `BodyMap` knows each pixel's height and its distance from the middle. It also needs left/right and front/back.
- `SlimeShading` then measures along the chosen path instead of only by height. Around and Spiral adjust the band width slightly so there's no visible seam.
- Item and dust icons are flat, so they show a simple flat version of each path.
- The new settings are saved on the dust like the others, so share codes carry them. An older version of the mod can't show the new paths; I'll check that it still reads the code.

## Order
1. You settle the choices below.
2. Mockup in the workbench, using the same math the game will use, for you to try.
3. The arms-and-legs test in the game, including with a shader pack.
4. Build on 26.3, then carry it to 1.21.1 and 26.4. Check that old dusts look identical, there are no seams, and it doesn't slow the game.
5. This starts after the 26.4 port, since you said ports come first.

## Your choices
- By "bidirectional", did you mean **both ways**, **back and forth**, or both? The plan has both.
- Do you want all five paths? If not, I'd keep Straight, Around and Rings.
- Should Angle be a slider (suggested) or a button that steps through 8 arrows?
