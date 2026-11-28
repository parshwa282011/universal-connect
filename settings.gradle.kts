import java.util.Properties

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/") { name = "FabricMC" }
        maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
    }
}

plugins {
    // Multi-version / multi-loader preprocessor: https://stonecutter.kikugie.dev/
    id("dev.kikugie.stonecutter") version "0.10"
    // Picks the right Fabric Loom flavour: remapping (<=1.21.11) vs. no-remap (26.1+, unobfuscated)
    id("dev.kikugie.loom-back-compat") version "0.4.3"
    // Lets Gradle auto-download the Java 21 / Java 25 toolchains
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// ── Target matrix ────────────────────────────────────────────────────────────
// Defined in build-targets.properties. Narrow it with -Puc.targets=<tokens>, e.g.
//   ./gradlew -Puc.targets=1.21.1-neoforge ...      (one node)
//   ./gradlew -Puc.targets=26.3 ...                 (both loaders for 26.3)
//   ./gradlew -Puc.targets=beta ...                 (a preset)
// Only the selected nodes are configured, so single-target builds stay fast.
val targets = Properties().apply { file("build-targets.properties").reader().use(::load) }
fun csv(key: String) = targets.getProperty(key).orEmpty().split(',').map(String::trim).filter(String::isNotEmpty)

val mcVersions = csv("versions")
val loaders = csv("loaders")
val primary = targets.getProperty("primary").trim()
val allNodes = mcVersions.flatMap { v -> loaders.map { l -> "$v-$l" } }

fun resolve(token: String): List<String> = when {
    token == "all" -> allNodes
    token == "latest" -> allNodes.filter { it.startsWith("${mcVersions.last()}-") }
    token == "oldest" -> allNodes.filter { it.startsWith("${mcVersions.first()}-") }
    targets.containsKey("preset.$token") -> csv("preset.$token").flatMap(::resolve)
    token in allNodes -> listOf(token)
    token in mcVersions -> allNodes.filter { it.startsWith("$token-") }
    token in loaders -> allNodes.filter { it.endsWith("-$token") }
    else -> error("Unknown build target '$token'. Valid: all, latest, oldest, presets, $mcVersions, $loaders, or <version>-<loader>.")
}

val requested = providers.gradleProperty("uc.targets").orNull
    ?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
val selected: List<String> = requested?.flatMap(::resolve)?.distinct() ?: allNodes
// The primary node holds the committed source state, so Stonecutter always needs it.
val configured = (listOf(primary) + selected).distinct().sortedBy(allNodes::indexOf)

// Exposed to stonecutter.gradle.kts for the `buildTargets` / `listTargets` tasks.
gradle.extensions.extraProperties["uc.selectedNodes"] = selected.sortedBy(allNodes::indexOf)

stonecutter {
    create(rootProject) {
        for (node in configured) {
            val (version, loader) = node.split('-', limit = 2)
            version(node, version).buildscript("build.$loader.gradle.kts")
        }
        vcsVersion = primary
    }
}

rootProject.name = "universal-connect"
