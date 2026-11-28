// Build script for every <version>-fabric node. Shared logic lives in buildSrc (uc-common).
plugins {
    // Applies remapping Loom on <=1.21.11 and no-remap Loom on 26.1+ (unobfuscated).
    id("dev.kikugie.loom-back-compat")
    id("uc-common")
}

// DO NOT set `group` here (breaks Loom).
version = "${UcBuild.modVersion(project, sc.properties["mod.version"])}+${sc.current.version}"
base.archivesName = "${sc.properties["mod.id"]}-fabric"

val requiredJava = UcBuild.javaFor(sc.current.parsed >= "26.1")

repositories {
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }
    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
    strictMaven("https://maven.terraformersmc.com/releases", "TerraformersMC", "com.terraformersmc")
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Mojang mappings on obfuscated versions; no-op on 26.1+.
    loomx.applyMojangMappings()

    // Keep `mod*` configurations even on 26.1+ — loom-back-compat converts them.
    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")

    // Third-party libraries (HTTP/WebSocket are in the JDK, Gson ships with Minecraft).
    // Bundle any extra library with both lines:
    //   implementation("group:artifact:version"); include("group:artifact:version")
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1")
    }

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run/${sc.current.project}")
        jvmArguments.add("-Dmixin.debug.export=true")
    }
}

java {
    withSourcesJar()
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain {
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    processResources {
        val props = mapOf(
            "id" to sc.properties["mod.id"],
            "name" to sc.properties["mod.name"],
            "version" to UcBuild.modVersion(project, sc.properties["mod.version"]),
            "description" to sc.properties["mod.description"],
            "authors" to sc.properties["mod.authors"],
            "license" to sc.properties["mod.license"],
            "minecraft" to sc.properties["mod.mc_compat"],
            "loader" to Regex("\\d+\\.\\d+").find(sc.properties["deps.fabric_loader"])!!.value,
            "java" to requiredJava.majorVersion,
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }
        val mixinJava = "JAVA_${requiredJava.majorVersion}" // local copy: lambdas must not capture script objects (config cache)
        filesMatching("*.mixins.json") { expand("java" to mixinJava) }
        exclude("META-INF/neoforge.mods.toml")
    }

    withType<Jar> {
        val id = sc.properties["mod.id"]
        inputs.property("mod_id", id)
        from(rootProject.file("LICENSE")) { rename { "${it}_$id" } }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds this node's jars and copies them to build/libs/<mod version>/"
        from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
    }
}
