plugins {
    id("dev.kikugie.stonecutter")
}

// The node whose source state is currently in src/. Change it with the
// "Set active project to ..." tasks (or ./scripts/switch.sh) — never by hand.
// Switch back to the primary node (build-targets.properties) before committing.
stonecutter active "1.21.1-neoforge"

// See https://stonecutter.kikugie.dev/wiki/config/params
stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)

    // Lets [fabric."26.3"]-style tables in stonecutter.properties.toml apply.
    properties {
        tags(version, loader)
    }

    // Enables `//? if fabric {` / `//? if neoforge {` in source files.
    constants {
        match(loader, "fabric", "neoforge")
    }

    // `/*$ name*/ "value";` in source gets the rest of the line replaced per node.
    // (Not for the mod version: the primary node compiles src/ as-is. Read it from loader metadata.)
    swaps["minecraft"] = "\"${current.version}\";"
    swaps["loader"] = "\"$loader\";"

    replacements {
        // 1.21.11 renamed ResourceLocation -> Identifier.
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }
    }
}

// ── Aggregate tasks ─────────────────────────────────────────────────────────
// Respect -Puc.targets (see settings.gradle.kts). The primary node is always
// configured but only built when it was actually selected.
@Suppress("UNCHECKED_CAST")
val selectedNodes = gradle.extensions.extraProperties["uc.selectedNodes"] as List<String>

tasks.register("buildTargets") {
    group = "universal connect"
    description = "Builds every selected node and collects jars into build/libs/<version>/"
    dependsOn(selectedNodes.map { ":$it:buildAndCollect" })
}

tasks.register("listTargets") {
    group = "universal connect"
    description = "Prints the nodes selected by -Puc.targets"
    val nodes = selectedNodes
    doLast { nodes.forEach { println(it) } }
}
