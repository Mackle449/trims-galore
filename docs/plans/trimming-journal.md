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
  - glow, or special.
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
- **No interaction without knowledge (user, 2026-11-16; replaces "only crafting is gated"):** a player below an
  item's or block's level can't use it (scope settled by the user; feedback = action bar "Needs knowledge N" plus a
  soft fail sound):
  - Blocks: using the Trimming Station (11) or Dust Tuner (12) doesn't open it; the action bar says
    "Needs knowledge N".
  - Smithing: a dust whose style (or glow) is above the player's level, or a blank/written template below 11, gives
    no result.
  - Mortar, glow and stylish gem recipes: no result for a style the player can't use yet (as above).
  - Tuner: locked journal entries, styles and tune armor can't be picked.
  - Still allowed: holding, trading, dropping, placing and breaking the items/blocks, and wearing or seeing armor
    that is already trimmed (user: nothing else is blocked).
- **The journal item (user):** a book + any armor trim template, with the template consumed (user, 2026-11-20). That template is the
  player's first recorded pattern. Using the journal opens the knowledge and designs screen.
- **Levels (reworked 2026-11-16 to match ingredients, see `progression-roadmap.md`; awaiting user review):**

  | Knowledge | Unlocks |
  |---|---|
  | 0 | Journal, mortar and pestle, material dust |
  | 2 | Special (stylish gem) dust |
  | 4 | Glow add-on |
  | 6 | Oozing (`trimsgalore:slime`) |
  | 10 | Pulsing, Twinkling, Magmatic |
  | 11 | Trimming Station and blank templates (custom designs) |
  | 12 | Echoing; Dust Tuner (free palettes and tune armor) |
  | 15 | Gateway, Voided; tuner advanced options |

## Journal screen (user, 2026-11-15; reworked 2026-11-20)
- A two-page book spread (vanilla page mirrored, `textures/gui/journal_spread.png`; item sprite `trimming_journal.png`) with
  < > page corners and a red ribbon that returns home. Mock: workbench v186.
- **One continuous book (user, 2026-11-23; replaces categories -> entries navigation):** the pages are, in order, the home
  contents (knowledge + a link per chapter, "Saved dusts (n)" and "Saved designs (n)"), then for every unlocked chapter its
  own contents page (icon, title, intro; a link per entry) followed by its entries' pages (two per spread, the entry title
  on its first page), then the saved-dust pages and the saved-design pages last. Next/previous are always available and
  walk every unlocked page across chapters; locked chapters and entries are skipped (their links show ??? + lock). No
  flavor lines, no "< Back" or n/N: the red ribbon returns home. Plain guide voice.
- **Data:** `assets/trimsgalore/journal/book.json` lists categories (icon item, `level`, title/intro lang keys) and
  entries (icon, level, pages); all text is in `en_us.json` under `screen.trimsgalore.journal.book.*`. `level` = a number
  or a synced-level name (`style:slime`, `feature:dust_tuner`, `recipe:x`, `glow`, `special`). Pages: `text` (key, optional
  `pic`), `spot` (pic + caption), `recipe` (a name `JournalChapters.recipes` builds). A pic is an item, a
  dust (materials or palette, + style) or a sample armor piece. Text wraps at 118 px, flows onto new pages (13 lines on the
  titled page, 15 after); a pic folds under the last text when >= 36 px remain, else becomes a spot page (`JournalLayout`).
  Parsing is lenient: a bad category, entry or page is skipped and logged.
- **Recipes (user, 2026-11-16):** each chapter ends with its own recipe pages (crafting grid, smithing or grindstone),
  two per spread. A recipe above the player's knowledge shows as ??? with its level. Mockup v116: the Styles chapter
  holds all seven style recipes (so Living and Portal styles appear there locked); Living/Portal/Tuning Armor have none.
- **Saved dusts only** (no armor or pattern entries; user 2026-11-15), as pages in the same book.
- **Saving (user, 2026-11-16):** books have no slots, so the journal saves from the offhand: open it holding a dust
  or a trimmed armor piece (its dust is saved) in the offhand and press "Save held dust". Nothing is consumed.
- **Sharing (user, 2026-11-16):** paper export and design sheets are scrapped. Sharing = handing over the dust or
  armor, which the other player saves from their offhand. An entry the player lacks the knowledge for is saved but
  shown locked until they reach that level. Open: also a text share code (`tg1:`) for out-of-game sharing?
- **Crafting tree (user):** a dust made the traditional way (mortar parts, additive) shows how to reproduce it:
  parts -> mortar -> dust, + additive -> mortar -> styled dust. Tuner-made dusts show their palette instead.
  So saved entries keep their mortar parts when they have them.
- **Loading at the tuner (user, 2026-11-16; mocked v120):** a book tab on the tuner's left edge opens a
  recipe-book-style panel (the screen shifts right) with the saved dusts. Designs are player data, so no journal item
  is needed. Click = load palette + style into Design mode (Tune armor: style only); Needs updates and Craft still
  pays. Entries above the player's knowledge show red and don't load. Hover shows name, palette, style, origin.
- Echoing dust previews show no footstep blooms (no one is walking); only worn armor walks.

## Open questions
- Entry cap: 32, or unlimited within the item size limit?
- Save from worn armor only, or also from dust items?
- Station and tuner: open the journal as a side panel, or as a list on its own page?

## Depends on
- The Dust Tuner (`dust-tuner.md`) for dust entries; the station's design format (`TrimDesign`) for patterns.
