import org.gradle.api.JavaVersion
import org.gradle.api.Project

/** Helpers shared by build.fabric.gradle.kts and build.neoforge.gradle.kts. */
object UcBuild {
    /** Minecraft 26.1+ requires Java 25; 1.20.5 – 1.21.11 require Java 21. */
    fun javaFor(isUnobfuscatedEra: Boolean): JavaVersion =
        if (isUnobfuscatedEra) JavaVersion.VERSION_25 else JavaVersion.VERSION_21

    /**
     * The mod version, passed in with `-Puc.version=...` (CI computes it with scripts/version.sh):
     * `1.0.0` (main), `alpha-0.2.0-1a2b3c4`, `beta-0.1.3-1a2b3c4`, or `dev-1a2b3c4` (local).
     * Falls back to `dev` when the property is not set.
     */
    fun modVersion(project: Project): String =
        project.providers.gradleProperty("uc.version").orNull?.trim()?.takeIf { it.isNotEmpty() } ?: "dev"
}
