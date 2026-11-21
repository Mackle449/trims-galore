# Handoff
_Updated: 2026-11-20 - at most 45 lines; update in place, don't append._

## Goal right now
Progression (`docs/plans/progression-roadmap.md`): merged through tuner 2b (#72). Next: pricing rework spec, then steps 3-4.

## Decisions for this phase (and why)
- Cosmetics (user, 2026-11-10/11): every look change goes to the workbench artifact first (mockups artifact-only);
  workbench = visuals + controls, no prose; ask decisions as real questions. Pulse floor dropped (#51).
- Portal styles (user, 2026-11-10): Gateway = grayscale portal anim recolored (light 11); Voided = patched end shader.
- Style recipes (user, 2026-11-10): see architecture.md. 2026-11-18: Stylish Gem replaced milk; uncolored -> special.
- Dust tuner (user, 2026-11-11; `dust-tuner.md`): basic + per-style advanced, break-it toggle; discuss before mocking.
  Rule: standard = tuner defaults; workbench = game's exact math (pinned JUnit).
- 2026-11-18 (user): pigments = generated JSON from the client jar (servers lack palette PNGs); grindstone removal
  built now as the only shards source (1 + style + glow + design); journal holds at most 32 saved dusts.
- 2026-11-19 (user): essence -> trim shards; station = smithing table + 4 shards (corners) + 4 any templates (edges);
  copy = 7 diamonds + crying obsidian + written/blank -> 2; station writes journal-saved designs onto a blank
  (designs saved offhand like dusts, own list); Dust Tuner recipe + gradient palette (pins) in `dust-tuner.md`.
- 2026-11-20 (user): tuner step 2 split 2a/2b; standard looks win over JSON defaults (echoing life 110 / speed 0.75,
  twinkling size halo); pulsing timeline data deferred to step 3. Twinkling sparkle color "shade under it" + pure white (texel's own
  shade + lift; patterns use shades 0-2 for ~67% of texels); shade spread skipped; advanced page Reset (v162-v164).
  Tuner mockup (v165-v176): double-click shade = pin, Blend (>=2 pins) replaces Gradient; own Tune armor page (one
  piece, before|after, Craft->Apply); Sat/Bri/Con/Hue -/+ (OKLab, ~5%, shift x4, all shades) + Flip + Undo/Redo;
  tuner + station render like the game (1x canvases, whole-device-pixel GUI scale, hard-edged glyphs).
  Pricing rework (v178-v179; spec = step 2c in `dust-tuner.md`): distinct materials + `priceMixes`, 1 stylish gem
  per craft, coal material, styling +1 shard. Tolerance never moves a color; tune armor Apply is free (v179).

## Done (newest first, keep the last few)
- 2026-11-20 station previews resin + coal; netherite is no longer a pigment (coal = only dark neutral).
- 2026-11-20 #73/#74 tuner 2c: distinct-material bill + `priceMixes` port (fixtures: `node tools/pricing-fixtures.mjs`),
  `DustBill.base` + per-shade picks, new `dust_tuning` fields, coal material (`textures/palettes/trim/coal.png`), styling +1 shard.
- 2026-11-20 #72 tuner 2b: all 2b params wired (pulsing `fade` drawn as slide until step 3); `TrimStyle` codec now
  really decodes `params` (before, every style_params was dropped in game); voided speed/anchor in colors-strip texels.
## Next
0. User checks in game: station Journal popup + Write onto blank, journal designs, recipes (#69/#70), tuner 2a.
0b. In game: voided anchor=armor star scale (untuned), Iris path (anchor ignored), echoing blooms, twinkling sizes.
1. Pricing scheme: user compares A-D in the workbench Pricing lab tab (v182, temporary; pure white never asked for
   quartz since lightness is free). Port the winner, regen fixtures. Then step 3 (block + screen; must sync pigments + tuning to clients, map the bill to items, lenient param names).
   Step 3 screen must match the v178 mockup. Journal gaps: tuner loading, tuned dust preview, mortar parts. Advancements last.
2. Station polish (mocked v106): no swatch digits, "Shades" preview, < > arrows; step 4 (3D viewer); drafts in docs/plans.
3. Textures: user draws in workbench Paint (db `sprites`, pulled to repo). Workbench (v181; Paint: stylish_gem, trim shards may be redrawn): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data, wire ids, mixins, tests; <= 80 lines). Client GameTest screenshots live
  in the worker's worktree (wiped by the next run, removed at merge): review first.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch); plain `git fetch` too
  (`git -c credential.helper= -c "credential.helper=!gh auth git-credential" fetch`), or `ship merge` can't re-park.
