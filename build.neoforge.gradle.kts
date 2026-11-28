// Build script for every <version>-neoforge node. Shared logic lives in buildSrc (uc-common).
import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
    id("net.neoforged.moddev") version "2.0.149"
    id("uc-common")
}

version = "${UcBuild.modVersion(project, sc.properties["mod.version"])}+${sc.current.version}"
base.archivesName = "${sc.properties["mod.id"]}-neoforge"

val requiredJava = UcBuild.javaFor(sc.current.parsed >= "26.1")

repositories {
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }
    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
}

dependencies {
    // Third-party libraries (HTTP/WebSocket are in the JDK, Gson ships with Minecraft).
    // Bundle any extra library with both lines:
    //   implementation("group:artifact:version"); jarJar("group:artifact:version")
}

neoForge {
    version = sc.properties["deps.neo_loader"]

    mods {
        register(sc.properties["mod.id"]) {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        register("client") {
            gameDirectory = rootProject.file("run/${sc.current.project}")
            client()
        }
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
        )
        inputs.properties(props)
        filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
        val mixinJava = "JAVA_${requiredJava.majorVersion}" // local copy: lambdas must not capture script objects (config cache)
        filesMatching("*.mixins.json") { expand("java" to mixinJava) }
        exclude("fabric.mod.json")
    }

    // Only one NeoForge node may decompile/patch Minecraft at a time.
    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
        usesService(StonecutterTaskMutexService.create(gradle, name))
    }

    withType<Jar> {
        val id = sc.properties["mod.id"]
        inputs.property("mod_id", id)
        from(rootProject.file("LICENSE")) { rename { "${it}_$id" } }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds this node's jars and copies them to build/libs/<mod version>/"
        from(jar.flatMap { it.archiveFile }, named<Jar>("sourcesJar").flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
    }
}
