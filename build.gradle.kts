import com.diffplug.gradle.spotless.SpotlessExtension

plugins {
    alias(libs.plugins.versions)
    alias(libs.plugins.spotless) apply false
}

allprojects {
    plugins.withId("java") {
        configurations.all {
            resolutionStrategy {
                force("org.jetbrains:annotations:26.0.2-1")
            }
        }
    }
}

// Apply Google Java formatting to every Java module, including addons and compatibility modules.
subprojects {
    pluginManager.withPlugin("java") {
        pluginManager.apply("com.diffplug.spotless")

        extensions.configure<SpotlessExtension> {
            java {
                target("src/**/*.java")
                targetExclude("**/build/**", "**/generated/**")
                googleJavaFormat("1.28.0")
                trimTrailingWhitespace()
                endWithNewline()
            }
        }
    }
}

tasks.register("printVersion") {
    val printedVersion = project.version.toString()
    doLast { println(printedVersion) }
}

tasks.register<Copy>("collectReleaseArtifacts") {
    dependsOn(
        subprojects.map { subproject ->
            subproject.tasks.matching { it.name == "build" }
        }
    )

    into(layout.buildDirectory.dir("release"))

    subprojects.forEach { subproject ->
        from(subproject.layout.buildDirectory.dir("libs")) {
            include("QuickShop-Hikari-*.jar")
            include("Addon-*.jar")
            include("Compat-*.jar")

            exclude("*-sources.jar")
            exclude("*-javadoc.jar")
        }
    }

    duplicatesStrategy = DuplicatesStrategy.FAIL
}
