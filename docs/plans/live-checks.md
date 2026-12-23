# Live checks + test world (user, 2026-12-23)
User: wants a suite of by-hand checks for every port, and a specialized world built for them "when the time comes".
**When:** 26.3 can go first; 1.21.1 after B3, B4b, B5, B6 (part of B8); 26.4 and 1.20.1 when they exist.

## Checks
**Quick pass, every version x loader, with the real jar in a normal launcher (not the dev run):** start + new world; mortar in survival
(fill, grind, spam-click, sneak-click out, break it full); smithing with a mixed dust (worn third person, inventory, item frame); all 7
styles + glow in motion, worn and as icons; tuner (drag, hex, Load, craft, shift-click, reopen); station (draw, undo, write, 3D
drag/zoom/walk); journal (save, rename, delete, load in the tuner); grindstone strip; quit and rejoin.
**Full pass, once per version on one loader:** dyed leather, enchanted, netherite, iron on iron, trimmed mob; shader pack (glow, Voided; day,
night, third person, toggled mid-game); Echoing from sound, hit, damage; GUI scales 2/3/4 + small window; fresh survival progression;
config switches live, allowGlow off; JEI/REI/EMI/Jade (R, U, special dusts hidden); crowd performance with F3.
**One-offs:** multiplayer with a friend, hosted through Essential (user asked 2026-12-23; its 1.5.3 lists 26.3 and 1.21.1 on Fabric + NeoForge;
untested with us: worn trims with its cosmetics, its menu buttons over our screens, trims and journal synced to the guest); world moved Fabric <-> NeoForge both ways; share code posted and pasted across versions; the
user's usual modpack; 1.21.1 world updated to 26.3.
**Owed on 26.3:** JEI/REI pages (#207), Voided background row click/drag and under a shader pack (#199), config toggles (#200).
**Coordinator checks first (automated):** a 1.21.1 NeoForge save opened on 26.3 NeoForge: 1.21.1 stores attachments bare, 26.3 as
`{v: value}`, so journal and knowledge may be lost. Unproven; needs a test before 1.21.1 is released.

## The world
A datapack like the existing `playtest/` ones (reuse the workshop and shader lab rooms), so ONE source builds the same world on every
version and loader; each delivered as a ready-made world folder to drop into `saves/`. Superflat, cheats on, fixed time and weather, no mobs.
- **Hub** with one room per check above, in checklist order: a sign says what to do and what should happen, buttons do the setup.
- **Each room is ready to use:** right items in chests, right game mode on entering (survival where it matters), a Reset button.
- **Rooms:** mortar; smithing + armor gallery (every armor case); style hall (7 styles x worn / frame / held, glow on and off); tuner; station
  + journal; grindstone; Echoing range (note blocks, a dummy to hit, damage pad); shader lab; crowd room (button adds 10 stands at a
  time); progression room (button resets knowledge, templates handed out one by one); config room (what to switch, what should change).
- **Pass / Fail buttons** per check, with a results board in the hub, and one command that lists the failed ones to copy to the coordinator.
- Not in the world, on the hub's list only: menus, JEI/REI, real-jar start, moving worlds, multiplayer.
- Tested like the other packs (`PlaytestPacksGameTests`); the coordinator opens each built world once before handing it over.
