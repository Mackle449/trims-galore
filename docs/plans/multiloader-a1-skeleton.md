# A1a: move the Fabric build into `fabric/` (no behaviour change)
Size: medium

Read: `CLAUDE.md`, `docs/claude/architecture.md` (Platform, Testing notes). The design doc is not on main yet; this spec is self-contained.

## Background
First multiloader step (user, 2026-12-21). The root becomes a multi-project build with one subproject, `fabric`,
holding today's build. A1b adds `common` next. Baseline: `main` at 9b1a6fa.

## Implementation Plan
0. **Baseline first**, on 9b1a6fa before any move: `./gradlew build`; save the `<testcase` counts of
   `build/test-results/**/*.xml` (JUnit and server GameTests separately) and `jar tf build/libs/trimsgalore-0.1.0.jar | sort`.
   Then delete the root `build/` so it can't be confused with `fabric/build/`.
1. **Move** with `git mv`: `src/` -> `fabric/src/`, `build.gradle` -> `fabric/build.gradle`.
2. **Keep at root, unchanged**: `gradle/`, `gradlew*`, `gradle.properties` (its `version`, `group` and version keys are
   inherited by `fabric`, so the jar stays `trimsgalore-0.1.0.jar`), `LICENSE`, `README.md`, `docs/`, `tools/`,
   `playtest/`, `trailer/`, `.gitignore` (ignores `build/` and `run/` at any depth). Leave the root `run/` as is.
3. **`settings.gradle`**: keep `pluginManagement` and `rootProject.name = 'trimsgalore'`; add `include 'fabric'`.
   No root `build.gradle`.
4. **`fabric/build.gradle`**, these edits only, everything else unchanged:
   - `base { archivesName = 'trimsgalore' }`
   - `file("playtest/datapacks")` -> `rootProject.file("playtest/datapacks")`
   - jar block: `from(rootProject.file("LICENSE"))` and `def projectName = rootProject.name` (entry stays `LICENSE_trimsgalore`)
   - comments naming `build/...` or `run/...` paths get the `fabric/` prefix (lines ~25, 58, 152, 162-163).
   The dev run dir becomes `fabric/run` (the shader pack path follows).
5. Tasks run by name in every subproject that has them, so `./gradlew build`, `runClient`, `runGameTest`,
   `playtestPacks` work from the root. JUnit runs in the project dir: `AdvancementDataTest` and `PigmentGeneratorTest`
   (relative `src/main/resources/...`) need no change; `PlaytestPacksGameTests` walks up to `playtest/`.
6. **Path edits elsewhere**:
   - `tools/pricing-fixtures.mjs`: lines 1, 11, 135 -> `fabric/src/...`.
   - `docs/claude/workflow.md`: toml `release_assets = ["fabric/build/libs/trimsgalore-*[0-9].jar"]` (keep valid TOML;
     `release_cmd`, `after_merge` unchanged) and the "Release" prose `build/libs/...` -> `fabric/build/libs/...`.
   - `docs/claude/architecture.md`: `src/test/resources/design/shading.txt`, `run/shaderpacks/`,
     `build/run/clientGameTest/` -> `fabric/...`; the pigment regen command becomes `./gradlew :fabric:test --tests ...`.
   - `README.md` (`build/libs/`), `playtest/README.md` (`build/playtest/`): `fabric/` prefix.
   - Leave untouched on purpose: `docs/plans/*` (historical), `HANDOFF.md` (coordinator's), doc comments in client GameTests.
7. Add no tests. A failing existing test is reported, never weakened.

## Acceptance
- `./gradlew build` green; run it a second time and it reports the configuration cache reused. JUnit and server
  GameTest counts (`fabric/build/test-results/**/*.xml`) equal the baseline's; report both pairs.
- `jar tf fabric/build/libs/trimsgalore-0.1.0.jar | sort` equals the baseline list exactly (report the empty diff).
- `./gradlew playtestPacks` writes `fabric/build/playtest/*.zip`; `./gradlew runClient -Pshaders --dry-run` and
  `./gradlew clean build -Pversion=0.1.0 --dry-run` configure. No root `build/` exists after the build.
- `./gradlew runClient` (timeout 5 minutes): `fabric/run/logs/latest.log` contains "Sound engine started"; then stop it.
- `git log --follow fabric/src/main/java/io/github/mackle449/trimsgalore/TrimsGalore.java` shows commits before the move.
- `runClientGameTest` is not run (no client code changes).

## Out of scope
- `common`, services, NeoForge (A1b, A2, A3). No change to jar name, mod version or release process.
