# Handoff
_Updated: 2026-11-10 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 4 (trim designer: trimming station, freeform designs) spec approved 2026-11-09
(`docs/plans/phase-4-designer.md`, all Defaults accepted). Steps 1-3 merged (data, render, station + flat editor); step 4 (3D viewer) is next.

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests only at milestones, never as a
  debug loop (each run opens a client + world; both rules in CLAUDE.md).
- Pulsing depth stays 7 (user, 2026-11-09): at peak the trim goes flat near-black, designs included; intended.
- Twinkling at 60% strength (user, 2026-11-09): HALO_SCALE 0.54 (was 0.9); centre peaks 0/69/138/69.
- Phase 4 (user, 2026-11-09): station as in design.md; per-piece editor, 3D viewer if feasible; player draws the
  shape, shades are procedural, advanced mode pins palette shades; written template consumed per use but copyable;
  some limit (spec: inline storage + validation + per-player write cooldown). Blank = netherite upgrade
  template + 4 crying obsidian + 4 popped chorus fruit; copy = vanilla duplication shape with a blank as the material block.
- Design shading (user, 2026-11-10, tuned by eye vs vanilla): local only (disjoint regions never interact); ramps
  along strokes, top-left lit thick areas, lit-cylinder face light, smooth noise + glints. Constants are tuned
  together: change one, re-render the vanilla comparison. A CNN was rejected (no learnable signal; asset risk).
- Pulse floor (user, 2026-11-10): palettes whose index 7 is lighter than OKLab L 0.25 darken toward it, so flat
  palettes pulse; vanilla gold/iron/diamond etc. peak a bit darker.

## Done (newest first, keep the last few)
- 2026-11-10 #39 station draws the vanilla armor sheet under net + preview (armor button), trim in preview colors;
  `PieceSurface` (folded-cube neighbours), pulse floor. #41 (replaced #40, closed when its base branch was deleted)
  DesignShader = ramp + structured noise. Workbench v27 matches.
- 2026-11-10 #38 phase 4 step 3: station block/menu, DesignWriter (open menu, blank in, empty out, 1/s cooldown,
  validate, log once per player+reason), WriteDesignPayload, flat TrimmingStationScreen on pure DesignEditor
  (strokes = undo steps, 64 max); recipe A A / T / C C; help text drawn in the right column (coordinator fix)
- 2026-11-10 #34 phase 4 step 2: DesignTextureCache (synthetic ids trimsgalore:design/N, 32 MiB LRU);
  `ArmorTrimTextures.baseTexture(ResolvedTrim, LayerType)` is the one base lookup; DesignClientGameTest

## Next
1. Client GameTest run (milestone): first in-game look at the station (armor backdrop, new shading, block art);
   then spec/dispatch step 4 (3D viewer). Minor: lang key `station.status.invalid` is unused.
2. Shading prototype + vanilla comparison renderer live in `<git dir>/lean/specs/design-shading-*.py` (scratch,
   not committed); a sample-design test belongs in step 5.
3. After phase 4: portal styles (`docs/plans/portal-styles.md`; nether = portal texture recolor, nether star;
   end = exact vanilla end_portal render type on a per-texel trim mesh, dragon's breath; user, 2026-11-10).
4. Then dust separator (`docs/plans/dust-separator.md`; exact return via 840ths buffer, 1 ghast tear per
   item out, partial buffers lost on break; user, 2026-11-10).
5. Workbench artifact (mixer, styles, station replica of #38, crafting, data; keep the Station tab in sync): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- None.

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Stacked PRs: `ship merge` deletes the base branch, which closes the stacked PR; reopen it against main.
- GitHub: push/gh need `GH_TOKEN=$(gh auth token -u Mackle449)` (account mismatch).
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge; for a visual check, run
  the client GameTest in the real checkout.
