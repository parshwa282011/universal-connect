import org.gradle.api.JavaVersion
import org.gradle.api.Project

/** Helpers shared by build.fabric.gradle.kts and build.neoforge.gradle.kts. */
object UcBuild {
    /** Minecraft 26.1+ requires Java 25; 1.20.5 – 1.21.11 require Java 21. */
    fun javaFor(isUnobfuscatedEra: Boolean): JavaVersion =
        if (isUnobfuscatedEra) JavaVersion.VERSION_25 else JavaVersion.VERSION_21

    /**
     * Mod version with an optional release-channel suffix, e.g. `0.1.0`, `0.1.0-alpha.42`, `0.1.0-beta.7`.
     *
     * Controlled by Gradle properties (CI sets them from the branch):
     *  - `uc.channel` = release | alpha | beta   (default: release)
     *  - `uc.build`   = build number appended to pre-release channels (optional)
     */
    fun modVersion(project: Project, base: String): String {
        val channel = project.providers.gradleProperty("uc.channel").orNull?.trim().orEmpty()
        if (channel.isEmpty() || channel == "release") return base
        require(channel == "alpha" || channel == "beta") { "uc.channel must be release, alpha or beta (got '$channel')" }
        val build = project.providers.gradleProperty("uc.build").orNull?.trim()?.takeIf { it.isNotEmpty() }
        return if (build != null) "$base-$channel.$build" else "$base-$channel"
    }
}
