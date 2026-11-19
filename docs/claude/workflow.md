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
safety_rules = [
  "Never commit untouched copies of Mojang/vanilla assets; textures edited from vanilla ones are allowed (user, 2026-11-17)",
  "Prefer data-driven registries and JSON over mixins; any mixin needs a one-line comment saying why",
  "Gradle runs and GameTests have timeouts; never leave a runClient/runServer process running",
]
```

## Checkouts
- Real checkout: `C:\Users\dowellmw\Desktop\trims-galore` (branch `main`, tracks `origin/main`). Pull-only.
- Coordinator: Orca worktree "trims-galore (coordinator)" at `C:\Users\dowellmw\orca\workspaces\trims-galore\moonfish`,
  parked detached at `origin/main`. Never `git worktree remove` it.

## After merge
`.\gradlew.bat build` (unit tests + GameTests) runs in the real checkout after each code merge; docs-only merges skip it.
Verified passing there on 2026-11-08.
