import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.kotlin.dsl.withType

plugins {
    id("quickshop.core-conventions")
    id("quickshop.shadow-conventions")
    `maven-publish`
}

dependencies {
    compileOnly(libs.paper.api)
    api(project(":quickshop-common"))
    compileOnly(libs.item.nbt.api.plugin) {
        isTransitive = false
    }
}

tasks.withType<ShadowJar>().configureEach {
    archiveBaseName.set("QuickShop-Platform")
}

publishing {
    publications {
        create<MavenPublication>("shadow") {
            from(components["shadow"])
            groupId = property("group") as String
            version = property("version") as String
            artifactId = "quickshop-platform-interface"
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