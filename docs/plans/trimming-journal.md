# Trimming journal (plan, draft)
_Drafted 2026-11-15 at the user's request ("a trimming journal that keeps your designs for quick reproduction").
Nothing is decided: every item below is a proposed default to discuss before any spec._

Done when: a player can save a full trim look (pattern + dust) to their journal and later reproduce it quickly
at the station and the tuner, paying the normal costs but without redrawing or re-picking anything.

## What an entry holds
- **Pattern:** a vanilla pattern id or a station design (`TrimDesign`: cells, shades, name).
- **Dust:**
  - the palette (8 colors, or a material blend),
  - the style and its tuner settings,
  - glow, or uncolored.
- **Display:** a name and a small preview, drawn from the entry and never stored as an image.
- The journal also shows the player's **knowledge** (progression): see "Knowledge and progression".

## Proposed defaults (change any)
1. **Storage:** entries live on the player with their knowledge (see below), up to 32 entries, with cap and size
   limits checked by the codec. The journal item only opens them.
2. **Saving an entry:**
   - At the station and the tuner: a "Save" button stores the current design or palette for this player.
   - From armor: a "Record" button in the journal screen saves the look of the trimmed piece in the player's hand.
3. **Reproducing:**
   - Station: a journal button lists the player's entries. Picking one loads its pattern into the editor, and Write still needs a
     blank template.
   - Tuner: picking an entry loads its palette, style and settings. The bill shows the materials, and Craft still
     needs them.
   - Nothing is free: the journal only saves the clicks.
4. **Managing entries:** rename, delete, and reorder in a small journal screen opened by using the item.
5. **Sharing:** journals are per player and never copied (user). A single design can still be exported and imported
   as a text code, like the workbench's `tg1:` share code (open: allowed, or does it bypass progression?).

## Knowledge and progression (user, 2026-11-15)
Collecting vanilla trim templates raises your knowledge, and knowledge levels gate the mod's crafts ("things should
be locked behind certain knowledge levels").
- **Tied to the player (user):** knowledge and saved designs belong to the player, stored as a player data
  attachment that survives death and syncs to the client. The journal is only a view of them: "the journal should
  just be a representation of knowledge that is tied to the player". It never has to be carried, can't be copied or
  traded, and a lost journal is re-crafted showing the same contents.
- **Knowledge** = the number of distinct armor trim patterns the player has recorded, 0 to 18 for vanilla's 18.
  Datapack patterns count too, so the levels are thresholds on the count.
- **Recording is automatic (user):** any armor trim template that enters the player's inventory records its pattern.
  The template isn't consumed.
- **The gate:** gated recipes check the crafting player's knowledge.
  - Each recipe JSON has one data-driven `knowledge` field.
  - The result slot stays empty below that level, and the recipe book shows the recipe as locked.
  - Vanilla recipe matching has no player, so this needs the existing `ResultSlotMixin` (or a Fabric hook) to read the
    player.
  - The station and tuner screens refuse to work below their level.
- **Already-made things keep working (user):** only crafting is gated. Existing trims, dusts and placed blocks
  behave normally.
- **The journal item (user):** a book + any armor trim template, with the template returned. That template is the
  player's first recorded pattern. Using the journal opens the knowledge and designs screen.
- **Levels (user picked the draft; tune numbers later):**

  | Knowledge | Unlocks |
  |---|---|
  | 0 | Journal, mortar and pestle, material dust |
  | 2 | Uncolored (milk) dust |
  | 4 | Pulsing, Twinkling, glow add-on |
  | 6 | Trimming Station (custom designs) |
  | 9 | Slime, Magmatic, Echoing |
  | 12 | Dust Tuner (free palettes) |
  | 15 | Gateway, Voided; tuner advanced options |
  | 18 | (all templates) tuner "tune armor" mode |

## Open questions
- Entry cap: 32, or unlimited within the item size limit?
- Save from worn armor only, or also from dust items?
- Station and tuner: open the journal as a side panel, or as a list on its own page?

## Depends on
- The Dust Tuner (`dust-tuner.md`) for dust entries; the station's design format (`TrimDesign`) for patterns.
