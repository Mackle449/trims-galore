# Handoff
_Updated: 2026-11-09 - at most 45 lines; update in place, don't append._

## Goal right now
Phase 3 (styles) closed 2026-11-09 (#22-#31); its decisions are in `docs/claude/architecture.md`. Next: pick
phase 4 scope with the user (no spec yet).

## Decisions for this phase (and why)
- Tests (user): workers run few JUnit + one `./gradlew build`; client GameTests only at milestones (now in CLAUDE.md).
- Pulsing depth stays 7 (user, 2026-11-09): at peak the trim goes flat near-black; that is intended.

## Done (newest first, keep the last few)
- 2026-11-09 #31 phase 3 closed: architecture.md graduated (80 lines), test policy in CLAUDE.md, pulsing client
  GameTest (shift 0 = unstyled, half period differs, trim-only); full client GameTest run passed, screenshots reviewed
- 2026-11-09 #30 pulsing = palette shift (StyleRenderer.shift/shiftPalette, 29 palettes) on armor, icons, dust icon
- 2026-11-09 #29 uncolored magma dust (PaletteSource.None id 3, style JSON uncolored:true)
- 2026-11-09 #27 magmatic = per-frame lava recolor (client/render/lava, source flow|still, speed), full-bright
- 2026-11-09 #28 overlay pass, 32 MiB byte cache, twinkling asset (generated loop, sin^2, halo, interp x4, near-white)
- 2026-11-09 #25 dust blends in OKLab (50/50 gold+lapis = mockup's #9DB59D...)
- 2026-11-09 #24 step 2: pulsing + glowing (3rd wrap on trim submitModel; icon quad variants, GUI is always full-bright)
- 2026-11-09 #23 step 1: `trimsgalore:trim_style` registry (data/trimsgalore/trimsgalore/trim_style), `trimsgalore:style`
  component, mortar additive rules (assemble reuses matches() result per thread), smithing carries style

## Next
1. Pick phase 4 scope with the user (misc trim functionality), then write `docs/plans/phase-4-*.md`.
2. Project workbench artifact (mixer, styles, crafting, data): https://claude.ai/artifact/GYzpwdBMmn2zx4cJGn34gx

## Open questions (for the user)
- Phase 4 scope.

## Gotchas / don'ts
- See `docs/claude/architecture.md` (data formats, fixed wire ids, mixins, test notes).
- Client GameTest screenshots are wiped by the next run; review them before re-running.
- Worker build dirs: screenshots live in the worker's worktree, which is removed at merge.
