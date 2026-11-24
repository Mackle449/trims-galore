# Progression roadmap (plan, draft)
_Drafted 2026-11-16 at the user's request ("where the events of progressing through this mod line up with a normal
player's playthrough"). Draft only: the stage table is a proposal, and the "Mismatches" are questions to settle._

Done when: each mod unlock sits at a vanilla stage where the player can both reach its knowledge level and gather
its ingredients, so no unlock arrives long before (or after) the player can use it.

## Inputs
- Knowledge = distinct armor trim patterns recorded (0-18); levels from `trimming-journal.md`.
- Where vanilla's 18 templates come from (26.3):

  | Stage | Templates | Source |
  |---|---|---|
  | Early overworld | Coast, Dune, Wild, Sentry | shipwreck, desert pyramid, jungle temple, pillager outpost |
  | Early overworld (brush) | Wayfinder, Raiser, Shaper, Host | trail ruins, suspicious gravel |
  | Early-mid overworld | Bolt | trial chambers, vault |
  | Nether | Rib, Snout | nether fortress, bastion remnant |
  | Mid overworld | Tide, Vex, Flow | elder guardian, woodland mansion, ominous vault |
  | Deep dark | Ward, Silence (very rare) | ancient city |
  | Pre-End | Eye | stronghold |
  | End | Spire | end city |

  So a player can reach about 9 before the Nether, about 11 after a first Nether trip, and 17 by the End.
  18 needs Silence, the rarest template in the game.

## Reworked levels (Claude, 2026-11-16, at the user's request "rework it on your own"; awaiting review)
Rule: an unlock's level falls in the stage where its ingredients first become available. Levels only move;
additives and recipes stay (data-only change later).

| Vanilla stage | Knowledge | Unlocks (level) | Ingredients |
|---|---|---|---|
| First days | 0-4 | Journal, mortar, dust, stylish gem and special dust (0); Glow (4) | flint, bowl, deepslate; stylish gem; glow ink sac |
| Exploring | 5-7 | Oozing (6) | slimeball |
| Nether | 8-9 | Pulsing, Twinkling, Magmatic (8); Trimming Station, blank template (9) | blaze powder, glowstone, magma cream; crying obsidian, any trim template |
| Mid overworld | 10-12 | Dust Tuner (10); Echoing (11); Gateway (12) | echo shard (ancient cities are mid-game); diamond, copper block, shards |
| Stronghold & End | 13-16 | Voided (13) | nether star (Wither), dragon's breath (End) |
| Deep dark (skippable) | 17-18 | nothing | Ward and Silence only add knowledge |

User review (2026-11-16): tune armor is not its own step (part of the Dust Tuner at 12); Pulsing, Twinkling and
Magmatic unlock together (10); custom trimming (station + blanks) stays behind the Nether (11), and blanks keep
crying obsidian. Blank recipe (user): any armor trim template in the center, 4 crying obsidian on the edges
(plus shape), makes 1 blank; the template is used up. The Nether gate is the knowledge level (11). Slime moved 4 -> 6 to fill Exploring, then 6 -> 3, then back to 6 and renamed Oozing; glow 2 -> 4 (user, 2026-11-23).
Progression approved (user, 2026-11-16: "the progression looks good"). Gate = no interaction below the level
(`trimming-journal.md` "No interaction without knowledge"). Journal chapters: Dust, Glow, Styles (6), Nether Styles (8), Station (9), Dust Tuner (10), Echoing (11), Portal Styles.
Workbench v127.

## Settled (user, 2026-11-16)
- **Mortar:** blackstone swapped for deepslate, so dust starts in the overworld (open: also accept cobbled
  deepslate, which is what mining drops without silk touch?).
- **Custom trimming behind the Nether (user):** station and blanks at 11; blanks still use crying obsidian.
- **Tune armor** is part of the Dust Tuner (10), not its own step (user; replaces "tune armor at 16").
- **Knowledge stays a simple count,** 1 per pattern.

## Advancements (user request 2026-11-16; draft names, workbench Advancements tab v130)
One "Trims Galore" tab (data-driven `data/trimsgalore/advancement/`), deepslate background. Frames: task, *goal*,
**challenge**. Root: pick up an armor trim template.
- Dust branch: Dear Diary (journal) -> Keepsake (save a dust) and Daily Grind (mortar) -> Dust to Dust (first dust)
  -> Fresh Threads (trim armor), Glow Up (glow), Slimed (Slime) -> *Nether Fashion* (Pulsing/Twinkling/
  Magmatic) -> Resonance (Echoing), *Beyond the Veil* (Gateway/Voided) -> **Runway Ready** (every style).
- Custom branch: Blank Slate (blank) -> *Original Work* (write a design) -> Copycat (copy a written template).
- Tuner branch: Shards of Style (grind a trim) -> *Fine Tuning* (tuner craft) -> Retrofit (restyle armor).
- Knowledge branch: Apprentice (6) -> Well Traveled (10) -> *Master Trimmer* (15) -> **Seen It All** (18).
- Needs custom triggers for the mod's actions (grind, write, tune, save) and the knowledge count.

## Open
1. **Portal styles at 15:** the ingredients (Wither, End) are the real gate; 15 is reachable pre-End. Fine?
2. **Blank recipe follow-up:** `blank_trim_template.json` and the phase-4 spec still say chorus fruit + netherite
   upgrade; update them (a `#minecraft:trim_templates` tag in the center) when this is implemented.

## Next
- Timeline mockup: workbench Roadmap tab (v127); amber-outlined ingredients come from a later stage (none now).
- User reviews the rework, then update the level table in `trimming-journal.md` and the affected recipe
  JSONs (data only; no code).

## Balance pass (user, 2026-11-23, from the progression hours report)
Pulsing/Twinkling/Magmatic 8, Echoing 11, Gateway 12, Voided 13, Trimming Station and its recipes (blank, copy, design) 9, Dust Tuner 10; stylish gem and special dust 0 (Oozing 6, glow 4 stay). Shard copy of a template costs 2 shards (grinding a glow trim returns 2). Tuner advanced options unlock with the tuner (user, 2026-11-23).
