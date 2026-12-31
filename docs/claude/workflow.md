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
worker_model = "claude-sonnet-5-6"     # Orca workers always run Claude Code
worker_effort = "medium"
release_cmd = '.\gradlew.bat clean build -Pversion=%LEAN_VERSION:~1%'
release_assets = ["fabric/build/libs/trimsgalore-*[0-9].jar", "neoforge/build/libs/trimsgalore-neoforge-*[0-9].jar"]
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
- Files from that build (never `-sources`): `fabric/build/libs/trimsgalore-<version>.jar` and
  `neoforge/build/libs/trimsgalore-neoforge-<version>.jar`; one upload per loader, the same file on every platform.
- Modrinth and CurseForge, every release (recheck against `gradle.properties`, `fabric.mod.json` and `neoforge.mods.toml`):
  - Minecraft version: 26.3 (`minecraft_version`; `depends` allows exactly 26.3). Java 25.
  - Loaders: Fabric (loader 0.20.1+) and NeoForge (`neoforge_version`), each file for its own loader only.
  - Sides: required on both client and server (`environment: "*"`; adds items, blocks, menus and play packets).
  - Dependencies: Fabric API required on the Fabric file only; LambDynamicLights optional (4.13.0+).
  - Changelog: player-facing (what changed in game), not the generated PR list.
- First release only: create both pages (description, icon, gallery, license MIT, trailer link).
- User: creates the pages and approves publishing. Claude: writes the changelog (user, 2026-12-31), outlines only for other text (2026-12-30); checks the jars
  (name, version inside `fabric.mod.json` / `neoforge.mods.toml`, not the sources jar).

## Plugins and skills
Members: none beyond the lean-project ones. Searched 2026-12-25 (Anthropic Directory + skills registry); look again only for a new kind of work.
Looked at, not taken (vetted only, none was run):
- `minecraft-dev-mcp` (MCDxAI; decompile and compare Minecraft versions): fits the costliest job (lookups were 23-41% of calls in the
  new-version ports), but downloads and runs jars at run time and ships prebuilt ones.
- `minecraft-modding` (wyatt-redmond): clean, but unverified, 2 stars, and its method is the `javap` loop workers already use.
- `minecraft-modding` skill (jahrome907, 1.4K installs): beginner registration patterns; little on 26.x differences.
- `jdtls-lsp` (official): needs a separate jdtls install and one Java server per worker; at most ~6 builds per session failed on API errors.
- Video (Remotion, ffmpeg skills): `trailer/shorts/RELEASE-PROTOCOL.md` and its scripts already do this.
