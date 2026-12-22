# A1b: add the `common` subproject (one class, compiled into the Fabric jar)
Size: medium

Read: `CLAUDE.md`, `docs/claude/architecture.md` (Platform, Testing notes), `docs/plans/multiloader-backports.md`
("Where code lives", "Services"). Baseline: `main` at df68246 (A1a merged: the Fabric build is in `fabric/`).

## Background
Second multiloader step (user, 2026-12-21: template split, no Architectury). `common` is built as in
jaredlll08/MultiLoader-Template branch `26.1.1`: ModDevGradle in NeoForm-only mode (vanilla classes, no loader),
and each loader compiles common's *sources* into its own jar (no jar-in-jar, no runtime dependency). A1b adds one
class, `Services` (A2 uses it), to check that wiring. Nothing moves out of `fabric/` yet.
Pins checked by the coordinator 2026-12-21: `net.neoforged.moddev` 2.0.151 is on the Gradle plugin portal (HTTP
200); NeoForm `26.3-2` (the NeoForm build for MC 26.3) is on `https://maven.neoforged.net/releases`, which
ModDevGradle adds itself.

## Files
| Path | Change |
|---|---|
| `gradle.properties` | two keys |
| `settings.gradle` | `include 'common'` |
| `common/build.gradle` | new |
| `common/src/main/java/io/github/mackle449/trimsgalore/platform/Services.java` | new |
| `fabric/build.gradle` | wiring below |
| `fabric/src/test/java/io/github/mackle449/trimsgalore/platform/ServicesTest.java` | new |
| `docs/claude/architecture.md` | one line |

## Implementation Plan
0. **Baseline** on df68246: `./gradlew build`; save the `<testcase` counts of `fabric/build/test-results/test/*.xml`
   (JUnit) and of the server GameTest results (the other folder under `fabric/build/test-results/`, as A1a counted:
   484 / 166), plus `jar tf` of `fabric/build/libs/trimsgalore-0.1.0.jar` and `trimsgalore-0.1.0-sources.jar`,
   file entries only (`grep -v '/$'`), sorted.
1. **`gradle.properties`**, after the `# Fabric` block:
   ```
   # common (NeoForm-only ModDevGradle; https://projects.neoforged.net/neoforged/neoform)
   neo_form_version=26.3-2
   moddev_version=2.0.151
   ```
2. **`settings.gradle`**: `include 'common'` on the line before `include 'fabric'`. `pluginManagement` unchanged.
3. **`common/build.gradle`** (new, tabs like the other build files):
   ```groovy
   plugins {
   	id 'java-library'
   	id 'net.neoforged.moddev' version "${moddev_version}"
   }

   neoForge {
   	// NeoForm only: vanilla 26.3 classes, no loader on the classpath.
   	neoFormVersion = neo_form_version
   }

   java {
   	sourceCompatibility = JavaVersion.VERSION_25
   	targetCompatibility = JavaVersion.VERSION_25
   }

   tasks.withType(JavaCompile).configureEach {
   	it.options.release = 25
   }

   // Each loader compiles these sources into its own jar (MultiLoader-Template pattern).
   configurations {
   	commonJava {
   		canBeResolved = false
   		canBeConsumed = true
   	}
   }

   artifacts {
   	commonJava sourceSets.main.java.sourceDirectories.singleFile
   }
   ```
   No resources wiring (A2 adds `commonResources` with the first resource), no access transformer, no mixin deps,
   no `maven-publish`, no loader attributes.
4. **`Services.java`** (imports `java.util.ServiceLoader` only):
   ```java
   package io.github.mackle449.trimsgalore.platform;

   import java.util.ServiceLoader;

   /** Loads a loader-specific implementation registered in that loader's {@code META-INF/services}. */
   public final class Services {
   	private Services() {
   	}

   	public static <T> T load(Class<T> type) {
   		return ServiceLoader.load(type, Services.class.getClassLoader()).findFirst()
   				.orElseThrow(() -> new IllegalStateException("No service implementation for " + type.getName()));
   	}
   }
   ```
5. **`fabric/build.gradle`**:
   - new block right after `base { ... }`:
     ```groovy
     // common's sources compile into this jar (MultiLoader-Template's multiloader-loader.gradle, inline until A3).
     configurations {
     	commonJava {
     		canBeResolved = true
     	}
     }
     ```
   - first line inside the existing `dependencies {}`: `commonJava project(path: ':common', configuration: 'commonJava')`
   - new blocks right after the existing `processResources { ... }` (leave that block unchanged):
     ```groovy
     tasks.named('compileJava', JavaCompile) {
     	dependsOn(configurations.commonJava)
     	source(configurations.commonJava)
     }

     tasks.named('sourcesJar', Jar) {
     	dependsOn(configurations.commonJava)
     	from(configurations.commonJava)
     }
     ```
   - No `compileOnly(project(':common'))`: compiling the sources is enough and keeps common's NeoForm Minecraft off
     Loom's classpaths.
6. **`ServicesTest.java`** (JUnit 5): a nested `interface NoProvider {}`; one test:
   `assertThrows(IllegalStateException.class, () -> Services.load(NoProvider.class))` and the message contains
   `NoProvider.class.getName()`. Positive loading is A2's (first real service).
7. **`docs/claude/architecture.md`**, new bullet at the end of `## Platform`:
   `- Multiloader (A1b): \`common/\` is a NeoForm-only ModDevGradle project whose sources compile into each loader's jar; only \`java.*\` and vanilla classes there. Loader glue stays in \`fabric/\`.`

**If the build fails to configure** (Loom and ModDevGradle clash on the plugin classpath, or the configuration cache
is not reused): move both plugin versions to a new root `build.gradle` with `apply false`, as the template does
(`id 'net.fabricmc.fabric-loom' version "${loom_version}" apply false`, same for moddev), drop the versions from the
subprojects, and rebuild once. Still failing: stop and report the error; don't try other routes.

## Acceptance
- `./gradlew build` green; a second `./gradlew build` prints "Reusing configuration cache".
- `./gradlew :common:compileJava` alone succeeds.
- Counts vs baseline: JUnit = baseline + 1, server GameTests = baseline. Report both pairs.
- Sorted file-entry `jar tf` diffs vs baseline: main jar adds only `io/github/mackle449/trimsgalore/platform/Services.class`;
  sources jar adds only `io/github/mackle449/trimsgalore/platform/Services.java`. Report both diffs.
- `timeout 300 ./gradlew runClient`; afterwards `fabric/run/logs/latest.log` contains "Sound engine started"
  (the client reached the title screen); no Gradle or Java process left running.

## Out of scope
- Moving any existing code, resources, mixins or the access widener into `common` (A2); the no-import build check
  (A2); `buildSrc` conventions, loader attributes, `neoforge` (A3).
- No change to the jar name, mod version or release process. `HANDOFF.md` and other `docs/plans/*` stay untouched.
- `runClientGameTest` is not run (no client code changes).
