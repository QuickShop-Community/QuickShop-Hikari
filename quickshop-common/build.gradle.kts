import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.kotlin.dsl.withType

plugins {
    id("quickshop.core-conventions")
    id("quickshop.shadow-conventions")
    `maven-publish`
}

dependencies {
    api(libs.commons.lang3)
    api(libs.slf4j.jdk14)
    api(libs.gson)
    api(libs.simple.reload.lib)
    api(libs.easysql.api)
    api(libs.semver4j)

    compileOnly(libs.adventure.api)
}

tasks.withType<ShadowJar>().configureEach {
    archiveBaseName.set("QuickShop-Common")
}

publishing {
    publications {
        create<MavenPublication>("shadow") {
            from(components["shadow"])
            groupId = property("group") as String
            version = property("version") as String
            artifactId = "quickshop-hikari"
        }
    }
    repositories {
        maven {
            url = uri("https://repo.codemc.io/repository/ghost-chu/")

            val mavenUsername = System.getenv("GRADLE_PROJECT_MAVEN_USERNAME")
            val mavenPassword = System.getenv("GRADLE_PROJECT_MAVEN_PASSWORD")
            if (mavenUsername != null && mavenPassword != null) {
                credentials {
                    username = mavenUsername
                    password = mavenPassword
                }
            }
        }
    }
}