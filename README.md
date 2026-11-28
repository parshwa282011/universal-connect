# Universal Connect

Client-side Minecraft mod that brings Discord, Spotify, Reddit, Telegram, Twitch and YouTube into the game through one customizable interface, plus a rolling-buffer clip recorder.

- **Spec:** [docs/CONCEPT.md](docs/CONCEPT.md)
- **Feasibility analysis and revised roadmap:** [docs/ANALYSIS.md](docs/ANALYSIS.md)
- **Status:** build infrastructure only. No feature code yet.

## Targets

One source tree builds every combination below through [Stonecutter](https://stonecutter.kikugie.dev/).

| Minecraft node | Covers            | Java | Fabric | NeoForge |
| -------------- | ----------------- | ---- | ------ | -------- |
| `1.21.1`       | 1.21 – 1.21.1     | 21   | ✔      | ✔ (primary) |
| `1.21.3`       | 1.21.2 – 1.21.3   | 21   | ✔      | ✔        |
| `1.21.4`       | 1.21.4            | 21   | ✔      | ✔        |
| `1.21.5`       | 1.21.5            | 21   | ✔      | ✔        |
| `1.21.8`       | 1.21.6 – 1.21.8   | 21   | ✔      | ✔        |
| `1.21.10`      | 1.21.9 – 1.21.10  | 21   | ✔      | ✔        |
| `1.21.11`      | 1.21.11           | 21   | ✔      | ✔        |
| `26.1.2`       | 26.1 – 26.1.2     | 25   | ✔      | ✔        |
| `26.2`         | 26.2              | 25   | ✔      | ✔        |
| `26.3`         | 26.3              | 25   | ✔      | ✔        |

Quilt users can run the Fabric jar. A node is named `<version>-<loader>`, for example `1.21.1-neoforge`.

## Requirements

- A JDK of version 17 or newer to start `./gradlew`. The Gradle daemon runs on Java 25 (`gradle/gradle-daemon-jvm.properties`), and Java 21/25 compile toolchains are downloaded automatically when they're missing.
- Git and Bash (on Windows, use Git Bash or WSL for `scripts/`).

## Building

```bash
scripts/build.sh 1.21.1-neoforge     # one node
scripts/build.sh 26.3                # both loaders for one version
scripts/build.sh fabric              # every Fabric node
scripts/build.sh beta                # a branch preset (oldest + latest)
scripts/build.sh                     # everything (20 jars)

scripts/build.sh --channel beta --build 7 26.3-fabric   # -> 0.1.0-beta.7+26.3
scripts/build.sh --clean 1.21.1-neoforge
```

Jars are written to `build/libs/<mod version>/`. Only the selected nodes (plus the primary node, which Stonecutter always needs) are configured, so a single-node build doesn't download or set up the other 19.

The raw Gradle equivalent is `./gradlew -Puc.targets=<tokens> buildTargets`, where tokens are comma-separated: `all`, `latest`, `oldest`, a preset, a version, a loader, or a node.

### Running the game

```bash
scripts/run.sh 1.21.1-neoforge       # game directory: run/1.21.1-neoforge/
scripts/run.sh 26.3-fabric
```

### Editing version-specific code

`src/` is always committed in the **primary** state (`1.21.1-neoforge`). Code for other versions and loaders lives in Stonecutter comments:

```java
//? if fabric {
/*fabric-only code*/
//?} else {
neoforgeOnlyCode();
//?}

//? if >=1.21.6 {
/*newGuiApi();*/
//?} else
oldGuiApi();
```

To see or edit the code as another node sees it, run `scripts/switch.sh 26.3-fabric`. Run `scripts/switch.sh` with no argument to switch back **before committing**. Keep conditionals inside `platform/` wherever you can.

## Branches and CI

| Branch  | Audience                 | CI builds                   | Version format             |
| ------- | ------------------------ | --------------------------- | -------------------------- |
| `main`  | Public releases          | all 20 nodes                | `0.1.0+1.21.1`             |
| `alpha` | Testing with players     | all 20 nodes                | `0.1.0-alpha.<run>+1.21.1` |
| `beta`  | Internal testing only    | oldest + latest (4 nodes)   | `0.1.0-beta.<run>+1.21.1`  |

Changes flow `beta → alpha → main`. Pull requests build with the preset of the branch they target. Every node is its own CI job, and its jars are uploaded as an artifact named `universalconnect-<node>`. You can also run the workflow manually from the Actions tab with custom targets.

To change what a branch builds, edit `preset.<branch>` in [build-targets.properties](build-targets.properties).

## Adding a Minecraft version

1. Append the version to `versions=` in [build-targets.properties](build-targets.properties).
2. Add its `["x"]`, `[fabric."x"]` and `[neoforge."x"]` tables to [stonecutter.properties.toml](stonecutter.properties.toml). Fabric API versions are listed on [maven.fabricmc.net](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/) and NeoForge versions on [maven.neoforged.net](https://maven.neoforged.net/releases/net/neoforged/neoforge/).
3. Run `scripts/build.sh <version>` and fix any API breaks with Stonecutter conditionals.

## Layout

```
build-targets.properties      version × loader matrix, primary node, branch presets
stonecutter.properties.toml   mod metadata + per-version dependency versions
settings.gradle.kts           target selection (-Puc.targets), Stonecutter nodes
stonecutter.gradle.kts        active node, conditionals/swaps/replacements, buildTargets task
build.fabric.gradle.kts       per-node Fabric build (Loom; remap ≤1.21.11, no-remap 26.x)
build.neoforge.gradle.kts     per-node NeoForge build (ModDevGradle)
buildSrc/                     shared build logic (Java version, channel versioning)
scripts/                      build.sh, run.sh, switch.sh, targets.sh
src/main/java/com/parshwa/universalconnect/
  UniversalConnect.java       loader-independent bootstrap
  loader/{fabric,neoforge}/   thin loader entrypoints
  platform/                   loader/version abstraction (all conditionals go here)
  core/ ui/ auth/ notify/ record/
  integration/{discord,spotify,reddit,telegram,twitch,youtube}/
  mixin/
```
