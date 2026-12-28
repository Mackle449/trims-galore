# Trims Galore

A Minecraft: Java Edition mod that overhauls armor trims: new patterns and materials, a visual overhaul of
how trims render, and more trim functionality (see HANDOFF.md).

## Run & test
- Setup: JDK 25, nothing else (the Gradle wrapper fetches the rest; first run is slow).
- Build: `./gradlew build` (also runs unit tests and GameTests).
- Tests: `./gradlew test` (JUnit); GameTests: `./gradlew runGameTest` (headless).
- Test policy: workers run few JUnit + one `./gradlew build`; client GameTests (`./gradlew runClientGameTest`) only
  at milestones/phase end, under a timeout. Never debug by rerunning client GameTests (each opens a client and
  a world): debug with JUnit/server GameTests, then one client run; if it fails, report instead of rerunning.
- Run: `./gradlew :fabric:runClient` or `:neoforge:runClient` (one at a time, under a timeout; never leave it
  running).

## Non-negotiables
- **Same mod on every version** (user, 2026-12-27; check this at every change): a feature, fix, text or look goes to
  every version branch (main and all the mc/ ones, listed in HANDOFF.md) and both loaders in the
  same round. It isn't done until all have it; the only exception is what a version can't do, and then say so.
- Data-driven first: new patterns/materials go through vanilla registries and datapack/resource-pack JSON
  where possible; mixins only when no data or API route exists, and each mixin is minimal and documented.
- No special dust: a stylish-gem dust is an ordinary tuned dust (palette + params); no flag, branch or rule may
  single it out (user).
- Never ship untouched copies of Mojang assets or textures. Textures edited from vanilla ones are allowed
  (user, 2026-11-17: common modding practice); runtime reads of vanilla assets stay preferred where they fit.
- Workflow (HANDOFF, delegation, shipping): lean-project skill; this project's values are in
  `docs/claude/workflow.md`.

## Compact instructions
When summarizing, keep: decisions and their reasons, files changed, commands that verified the work, the next
step. Drop: file contents, full logs, superseded attempts. Then refresh HANDOFF.md from the summary.

## Map (read a branch only when the task touches it)
- `HANDOFF.md` - current goal, decisions, what's next (loaded at session start)
- `docs/claude/architecture.md` - permanent decisions: data model, render pipeline, mixins, test notes
- `docs/claude/workflow.md` - workflow values: checkouts, branches, after-merge command, safety rules
- `docs/plans/` - future plans and phase specs; open only the one the task names
