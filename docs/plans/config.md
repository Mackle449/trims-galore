# Config options (plan, draft)
_Drafted 2026-11-18 at the user's request: "config options to disable certain progression locks and reconfigure
the mod in general". Mostly future work (built so far: below). Decisions at the end._

## Built
`config/trimsgalore.json` (server side, read once at init, restart to change, synced to clients on join):
| Key | Default | Effect |
|---|---|---|
| `useObsidianInsteadOfCryingObsidian` | false | the mod's recipes use obsidian |
| `requireKnowledge` | true | false = every knowledge gate passes (station, tuner, styles, glow, special) and every journal chapter is open; knowledge is still counted and advancements work (user, 2026-11-28; replaces the `knowledge.enabled` candidate) |
| `allowDrawnTrims` | true | false = no drawing is written, applied or copied, and drawn trims render as plain armor (nothing is deleted; the grindstone still cleans them) |

`config/trimsgalore-client.json` (client side, applies at once):
| Key | Default | Effect |
|---|---|---|
| `showDrawnTrims` | true | false = drawn trims render as plain armor on this screen; the station and tuner previews still show them |

A file written before a key existed keeps that key's default; add the line to change it.

Done when: a server owner can turn progression locks off (all or one by one) and retune the mod's gameplay
numbers without a datapack, and a player can tune client-only visuals, all from one documented config.

## Principles
- **Two sides.** Gameplay settings are server-side (the server's value wins and syncs to clients, so a client can't
  unlock what the server locks). Visual settings are client-side and per player.
- **Data first, config on top.** Datapacks keep owning what they already own (`knowledge_levels.json`, recipes,
  trim patterns/materials). The config holds switches and multipliers that sit above the data, e.g. "ignore
  knowledge gates", never a second copy of the level table.
- **Safe defaults.** Every option defaults to today's behavior; a missing or broken file falls back to defaults
  and logs one warning.
- **Reload.** `/trimsgalore config reload` (op 2) re-reads the server file; changes sync to online players.

## Candidate options
### Progression (server)
| Option | Default | Effect |
|---|---|---|
| `knowledge.unlocked` | [] | feature keys that ignore their level (e.g. `"trimming_station"`, `"style:gateway"`) |
| `knowledge.level_scale` | 1.0 | multiplies every level (rounded), for shorter or longer progression |
| `knowledge.count_datapack_patterns` | true | whether non-vanilla trim patterns raise knowledge |
| `knowledge.feedback` | "action_bar" | "action_bar", "chat" or "none" for the "Needs knowledge N" message |

### Station and designs (server)
| Option | Default | Effect |
|---|---|---|
| `station.enabled` | true | false = the block can't open (custom trimming off) |
| `station.name_max_length` | 32 | max characters for a written template's name (`TrimDesign.cleanName`) |
| `station.copy_recipe` | true | allow copying written templates |
| `blank.consumes_template` | true | the blank recipe eats its template (false = template returned) |

### Styles and dust (server)
| Option | Default | Effect |
|---|---|---|
| `styles.disabled` | [] | style ids that can't be crafted (existing armor keeps its look) |
| `dust.special_enabled` | true | stylish gem / special route on or off |
| `tuner.enabled` | true | Dust Tuner on or off (once built) |

### Visuals (client)
| Option | Default | Effect |
|---|---|---|
| `render.animations` | true | false = animated styles render as their first frame (accessibility, performance) |
| `render.animation_speed` | 1.0 | global speed multiplier for Pulsing, Twinkling, Gateway, ... |
| `render.portal_styles` | true | false = Gateway/Voided fall back to a flat palette (low-end GPUs, shader packs) |
| `render.glint_written_templates` | true | the enchant glint on written templates |

## Implementation sketch
- Format: one JSON (or TOML) file per side in `config/` (`trimsgalore-server.json`, `trimsgalore-client.json`),
  loaded by our own small codec-based loader: no extra dependency.
- In-game screen: later, as optional Mod Menu + YACL/Cloth integration (see Decisions).
- Sync: the server config rides the same Fabric networking we use for knowledge; client UI (journal ???, action
  bar) reads the synced copy.
- Tests: JUnit for the codec (defaults, partial file, bad values); one server GameTest that `requireKnowledge=false`
  lets a level-0 player use every gate (built).

## Decisions (user, 2026-11-18)
1. **GUI:** config file first; an optional Mod Menu screen later, once options settle.
2. **Per-player overrides:** none; `/trimsgalore knowledge set` is enough (a player's level decides everything).
3. **First slice:** `knowledge.enabled` (built as `requireKnowledge`), `knowledge.unlocked`, `styles.disabled` (server only; no client file yet).
4. **Format:** JSON, read by our own codec loader (no dependency).
