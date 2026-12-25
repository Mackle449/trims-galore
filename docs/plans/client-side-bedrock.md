# Client-side version, Bedrock, and a switch for drawn trims
_Choices settled by the user 2026-12-24. No detailed specs yet. Data/resource packs are scrapped._

## Client-side version (after the ports)
- **Two downloads, one code base:** it is part of the main mod, which switches to client-side mode when the server doesn't have Trims Galore, and also a separate client-only download.
- **The client-only download** adds no items, blocks or recipes. If both are installed, the main mod takes over.
- **What you do:** pick a vanilla trim, such as gold Sentry, and choose how it looks: colors, style, glow or your own drawing.
- **No items or costs:** no dust, mortar or crafting. You design in simplified Dust Tuner and Trimming Station screens.
- **Who it affects:** each rule covers only your armor or everyone's; new rules start with everyone's. It changes only your screen.
- **Sharing:** dust codes work, so friends can copy your colors and style. Drawings would need their own code later.
- **How:** the renderer already looks up trims in one shared place, so your rules plug in there. Styles must load from the mod, not the server.
- **Main risk:** joining servers without the mod, especially from NeoForge. Test this first, before any screens.

## Paper companion plugin (approved by the user 2026-12-24, after client-side)
- A small plugin that stores and passes on designs, so players with the client-side version see each other's trims on Paper servers.
- Players without the mod would still see normal trims. No looks for them (that needs a resource pack).

## Bedrock (a separate add-on, "Trims Galore Lite")
- **Full restructure:** Bedrock add-ons can't run our Java code. We'd reuse the ideas, palettes and our own art, and rebuild the rest.
- **Likely to work:** a wide set of ready-made colors, new patterns, and the Mortar as a block with simple menus. Another add-on already offers 100+ trim colors, custom color codes and glowing trims, though its page doesn't say how.
- **Needs a test:** any color you mix, glow, and simple motion such as Pulsing or Oozing.
- **Workaround to try for any color:** Bedrock can already tint dyed armor, so a trim layer might use that same tint.
- **Probably missing:** Voided's starfield, Echoing's reactions, Twinkling's random sparkles, eight separate shades per dust, and 3D previews.
- **Drawing your own:** I found nothing that supports it in game. The fallback is a web page where you draw a trim and download it as a pack.
- **Test before promising:** one chestplate with one mixed color, glow and movement, on Windows and in multiplayer. If mixed colors fail, we ship ready-made colors.
- **Live checks:** by the user, on Bedrock for Windows. Phone and console stay unchecked.
- **How we work:** small test versions, one feature at a time, each checked by the user before the next. A smaller version without in-game drawing is worth releasing if mixed colors work. Don't announce it before the test passes.

## Switch for drawn trims (small, do now on 26.3 and 1.21.1)
- **Server setting:** turns off making and applying drawings. Existing ones are hidden, not deleted, and return if it's switched back on.
- **Player setting:** hides drawn trims on your own screen, for servers that allow them.

## Order
1. Drawn-trims switch, then finish 1.21.1.
2. Ports: 26.4, then 1.20.1, then 1.21.11.
3. Client-side: server-joining test, rules and saving, screens, then checks on both loaders.
4. Bedrock: run its test between ports, then iterate. Build the full add-on after client-side if the test goes well.
