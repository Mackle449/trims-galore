# Workflow values
Procedures live in the lean-project skill. This file holds only this project's values; `lean.py` reads the toml
block, so keep it valid.

```toml
workflow_version = 2
default_branch = "main"
remote = "origin"
branch_prefix = "Mackle449/"
real_checkout = 'C:\Users\dowellmw\Desktop\trims-galore'
after_merge = '.\gradlew.bat build'      # one shell command run in the real checkout (cmd.exe); "" = none
after_merge_skip = ["*.md", "docs/**"] # skip after_merge when every changed file matches
worker_model = "claude-sonnet-5-5"     # Orca workers always run Claude Code
worker_effort = "medium"
release_cmd = '.\gradlew.bat clean build -Pversion=%LEAN_VERSION:~1%'
release_assets = ["fabric/build/libs/trimsgalore-*[0-9].jar"]
safety_rules = [
  "Same mod on every version (user): every change goes to all six version branches and both loaders in the same round; report any branch still without it",
  "Never commit untouched copies of Mojang/vanilla assets; textures edited from vanilla ones are allowed (user, 2026-11-17)",
  "Prefer data-driven registries and JSON over mixins; any mixin needs a one-line comment saying why",
  "Gradle runs and GameTests have timeouts; never leave a runClient/runServer process running",
  "Never weaken, skip or delete a failing test to get green; report it",
]
```

## Checkouts
- Real checkout: `C:\Users\dowellmw\Desktop\trims-galore` (branch `main`, tracks `origin/main`). Pull-only.
- Coordinator: Orca worktree "trims-galore (coordinator)" at `C:\Users\dowellmw\orca\workspaces\trims-galore\moonfish`,
  parked detached at `origin/main`. Never `git worktree remove` it.

## After merge
`.\gradlew.bat build` (unit tests + GameTests) runs in the real checkout after each code merge; docs-only merges skip it.
Verified passing there on 2026-11-08.

## Release
`ship release` (lean-project skill, `ship.md`) tags, builds and creates the GitHub release; the mod sites are by hand.
The rows below are for the 1.21.1 line (branch `mc/1.21.1`, mod version `X.Y.Z+1.21.1`); 26.3 releases from `main`.
`ship release` builds `main`, so 1.21.1 is built by hand on its branch:
`.\gradlew.bat clean build -Pversion=X.Y.Z+1.21.1` (without the suffix the jar loses it). Upload to Modrinth and CurseForge:

| File | Loader | Minecraft | Java | Required | Optional |
|---|---|---|---|---|---|
| `fabric/build/libs/trimsgalore-X.Y.Z+1.21.1.jar` | Fabric (loader 0.20.1+) | 1.21.1 | 21+ | Fabric API | LambDynamicLights 4.8.12+, Mod Menu, JEI, REI, EMI, Jade, WTHIT |
| `neoforge/build/libs/trimsgalore-neoforge-X.Y.Z+1.21.1.jar` | NeoForge 21.1.268+ | 1.21.1 | 21+ | none | LambDynamicLights 4.8.12+, JEI, REI, EMI, Jade, WTHIT |

The rows for 1.20.1 (branch `mc/1.20.1`, mod version `X.Y.Z+1.20.1`), built by hand on that branch:
`.\gradlew.bat clean build -Pversion=X.Y.Z+1.20.1`. Optional versions are the ones we compile against.

| File | Loader | Minecraft | Java | Required | Optional |
|---|---|---|---|---|---|
| `fabric/build/libs/trimsgalore-X.Y.Z+1.20.1.jar` | Fabric (loader 0.20.1+) | 1.20.1 | 17+ | Fabric API 0.92.0+ (built with 0.92.13) | LambDynamicLights 4.4.0+, Mod Menu 7.2.2, JEI 15.75.0.244, REI 12.1.785, EMI 1.1.24, Jade 11.13.3, WTHIT 8.22.0 |
| `forge/build/libs/trimsgalore-forge-X.Y.Z+1.20.1.jar` | Forge 47.0.18+ (built with 47.4.32) | 1.20.1 | 17+ | none | JEI 15.75.0.244, REI 12.1.785, EMI 1.1.24, Jade 11.13.4, WTHIT 8.22.0 |

- One version per file (never the `-sources` jar): the file's game version, that loader only.
- Environment: required on both client and server (adds items, blocks, menus and play packets). CurseForge: tick Client
  and Server.
- Optional mods go in as "optional dependency" relations; Fabric API as "required" on the Fabric file only.
- Changelog: player-facing (what changed in game), not the generated PR list.
- First release only: create both pages (description, icon, gallery, license MIT, trailer link).
- User: creates the pages and approves publishing. Claude: drafts the text and changelog, checks the jar
  (name, version inside `fabric.mod.json` / `neoforge.mods.toml` / `mods.toml`, not the sources jar).
