# Trims Galore

Armor trims in any color, with animated styles and patterns you draw yourself. A Fabric and Forge mod for Minecraft: Java Edition 1.20.1.

## Features

- **Blend colors.** Grind up to eight trim materials in the Mortar and Pestle to make Trimming Dust in colors no single
  material has. Use it at a smithing table like any trim material.
- **Seven animated styles.** Add one more ingredient to the grind:

  | Style | Ingredient | Look |
  |---|---|---|
  | Oozing | Slimeball | Slow, dripping gradient |
  | Pulsing | Blaze powder | Brightens and dims |
  | Twinkling | Glowstone dust | Sparkles |
  | Magmatic | Magma cream | Flowing lava |
  | Echoing | Echo shard | Breathes like sculk and reacts to sound |
  | Gateway | Nether star | A nether portal |
  | Voided | Dragon's breath | The starry void of the end portal |

- **Glow.** Glow ink sacs make any trim shine at full brightness.
- **Stylish Gems.** Try grinding one with a style's ingredient. You might be surprised.
- **Dust Tuner.** Set all eight shades of a palette yourself and adjust how each style moves.
- **Trimming Station.** Draw your own trim pattern for each armor piece, with a live 3D preview.
- **Take trims off.** A grindstone strips a trim and gives back Trim Shards, used for gems, templates and the station. A lone trim template ground the same way breaks into one trim shard, two if it carried a custom design.
- **Coal and charcoal** work as trim materials.

## Getting started

Craft a **Trimming Journal** from a book and any armor trim template. It explains every recipe and saves your favorite
dusts and designs. Finding more kinds of trim template unlocks more: glow at 4, styles at 6, the Trimming Station at 9
and the Dust Tuner at 10.

## Install

1. You need Minecraft 1.20.1 and Java 17 or newer.
2. Install one loader:
   - **Fabric:** [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer, plus Fabric API 0.92.0 or newer.
   - **Forge:** [Forge](https://files.minecraftforge.net/) 47.0.18 or newer. Nothing else.
3. Put the Trims Galore jar for your loader in the game's `mods` folder.

- Multiplayer needs the mod on **both the server and every client**.
- Optional, **Fabric only**: LambDynamicLights 4.4.0 or newer, so glowing trims light up the world around you. It has no
  Forge version for 1.20.1; on Forge the trim itself still shines.
- Shader packs work through Iris (Fabric) or Oculus (Forge).

## Options

Most of these are also on the in-game settings screen: open it from Mod Menu (Fabric, optional) or the Config button in
Forge's mod list.

| Where | Option | Default | What it does |
|---|---|---|---|
| Game rule | `trimsgalore:easier_recipes` | off | Cheaper dust in the mortar and the tuner |
| `config/trimsgalore.json` | `requireKnowledge` | `true` | `false` unlocks everything from the start |
| `config/trimsgalore.json` | `useObsidianInsteadOfCryingObsidian` | `false` | Cheaper blank templates and copies |
| `config/trimsgalore.json` | `allowDrawnTrims` | `true` | `false` turns off drawings for everyone; drawn trims look plain until it is back on |
| `config/trimsgalore-client.json` | `showDrawnTrims` | `true` | `false` hides drawn trims on your screen |
| `config/trimsgalore-client.json` | `animateStyles`, `twinklingSparkles`, `echoingBlooms`, `voidedEffect` | `true` | `false` turns off that trim effect; `/trimsgalore_client effects on\|off` sets all four |

Restart the game after editing `trimsgalore.json`.

## Building

With JDK 25: `./gradlew build`. The jars land in `fabric/build/libs/` and `forge/build/libs/`.

## License

[MIT](LICENSE). Not an official Minecraft product; not approved by or associated with Mojang or Microsoft.
