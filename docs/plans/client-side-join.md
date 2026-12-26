# Client-side version: joining a server without the mod (1.21.1, slice S0)

## Results (normal clients, separate servers, offline)
| | Before (release jar) | After |
|---|---|---|
| Fabric → vanilla | Joins. Taking one of our 8 creative items disconnects (`Failed to decode packet 'serverbound/minecraft:set_creative_mode_slot'`); the grindstone promises "+1 trim shard" | Joins; none of our items offered, no hint |
| NeoForge → vanilla | Client disconnects itself: "You are trying to connect to a server that is not running NeoForge, but you have mods that require it." | Joins |
| Same loader, server without the mod | not run | Joins |
| Server with the mod | Joins | Joins; tuner and station open, journal save reaches the server |

After: 60 s, walking, inventory, config screen, a vanilla-trimmed armor stand drawn as usual, no WARN/ERROR of ours.

**Refusals by a server with the mod** (scripted client; same before and after):
- NeoForge dedicated: refuses vanilla, NeoForge without the mod, and payload version 2.
- Fabric: a vanilla client is **not** refused at login (Fabric API only syncs clients that ask). To a Fabric client without
  the mod the server sends a registry sync naming our entries; the client disconnecting on it is Fabric API's job (not
  run). No version check of ours exists on Fabric.
- NeoForge LAN host: refuses vanilla and version 2 (measured there). No-mod NeoForge client: same check, measured on a
  dedicated server with payloads temporarily optional.

## What changed
- `client/ServerPresence.serverLacksTrimsGalore()`: asks the live connection for one of our channels. False in
  singleplayer, outside a world and on servers with the mod.
- NeoForge payloads are optional on a physical client only; a LAN host refuses in a configuration task.
  **Bump `NeoForgeNetworkHooks.VERSION` whenever a payload is added**: a newer client no longer refuses an older server.
- Off while the server lacks the mod: our creative entries, the grindstone hint, JEI/REI/EMI dusts, recipes and info
  pages. The journal, tuner and station screens only open from items and menus such a server can't send.

## Styles and palettes without the server's data
- **Resolve:** tuned colors (self-contained); vanilla materials (their registry is synced; textures are local); a
  `Ref` to coal (our texture); vanilla patterns; drawn designs (carry their cells, `trim/PatternSource.java:22`).
- **Missing:** every style (the registry exists with 0 entries, `trim/TrimStyles.java:24`), so also the gem palettes;
  coal as a *material*, so a blend silently drops its coal share (`client/render/BlendPaletteResolver.java:139`).
- **Smallest load from the mod:** read the 7 `data/trimsgalore/trimsgalore/trim_style/<name>.json` with
  `PlatformInfo.readModResource` (`platform/PlatformInfo.java:21`), decode with `TrimStyle.DIRECT_CODEC`
  (`trim/TrimStyle.java:44`), wrap in `Holder.direct`. Drawing only reads the value
  (`client/render/StyleSettings.java:45`). A direct holder has no id and `TrimStyle.CODEC` can't encode it, so rules
  store the id and build the `ResolvedTrim` themselves.

## Open risks (from source, not run)
- **Proxies:** detection is asked live, but synced server switches (`allowGlow`, `allowDrawnTrims`) reset only on
  disconnect, so a backend switch from a server with the mod keeps them.
- **Paper:** vanilla to both loaders. A plugin listening on `trimsgalore:journal_save` would read as "has the mod": the
  companion plugin must use other channel ids.
- **Forge 1.20.1:** no code yet. Its channels take separate client and server version predicates; the client's must
  accept a missing server (unchecked against Forge).
- **26.x (`main`):** NeoForge payloads are registered required too, so the same fix is needed; client handlers register
  separately and the creative hook differs.
- **Not run:** REI, EMI, JEI on NeoForge (19.76 needs 21.1.238), modded trim materials. JEI on Fabric loaded without
  errors; its item list and recipes were not inspected.
