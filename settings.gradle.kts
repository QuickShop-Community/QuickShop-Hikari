rootProject.name = "quickshop-hikari"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    includeBuild("build-logic")
}

dependencyResolutionManagement {
   repositories {
        // Maven Central remains the general fallback.
        mavenCentral()

        exclusiveContent {
            forRepository {
                maven("https://repo.momirealms.net/releases")
            }
            filter {
                includeGroup("net.momirealms")
            }
        }

        maven("https://repo.papermc.io/repository/maven-public/") {
            content {
                includeGroup("io.papermc")
                includeGroup("io.papermc.paper")
                includeGroup("com.velocitypowered")
                includeGroup("org.bukkit")
                includeGroup("com.mojang")
                includeGroup("net.md-5")
            }
        }

        maven("https://repo.faststats.dev/releases") {
            content {
                includeGroup("dev.faststats.metrics")
            }
        }

        maven("https://api.modrinth.com/maven") {
            content {
                includeGroup("maven.modrinth")
            }
        }

        maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/") {
            content {
                includeGroup("org.spigotmc")
                includeGroup("net.md-5")
                includeGroup("net.dmulloy2")
            }
        }

        maven("https://jitpack.io") {
            content {
                includeGroupByRegex("com\\.github\\..*")
            }
            metadataSources {
                mavenPom()
                artifact()
            }
        }

        maven("https://m2.dv8tion.net/releases") {
            content {
                includeGroup("net.dv8tion")
            }
        }

        maven("https://oss.sonatype.org/content/groups/public/") {
            content {
                includeGroupByRegex("(net\\.tnemc|cc\\.carm\\.lib)")
            }
        }

        maven("https://repo.spaceio.xyz/repository/maven-public/") {
            content {
                includeGroup("xyz.spaceio")
            }
        }

        maven("https://maven.enginehub.org/repo/") {
            content {
                includeGroupByRegex("com\\.sk89q(\\..*)?")
            }
        }

        maven("https://maven.mohistmc.com/") {
            content {
                includeGroupByRegex("com\\.mohistmc(\\..*)?")
            }
        }

        maven("https://nexus.scarsz.me/content/groups/public/") {
            content {
                includeGroup("com.discordsrv")
                includeGroup("com.scarsz")
            }
        }

        maven("https://oss.sonatype.org/content/repositories/snapshots") {
            content {
                includeGroupByRegex("(net\\.tnemc|cc\\.carm\\.lib)")
            }
        }

        maven("https://repo.auxilor.io/repository/maven-public/") {
            content {
                includeGroup("com.willfp")
            }
        }

        maven("https://repo.bg-software.com/repository/api/") {
            content {
                includeGroup("com.bgsoftware")
            }
        }

        maven("https://repo.bluecolored.de/releases") {
            content {
                includeGroup("de.bluecolored")
                includeGroup("de.bluecolored.bluemap")
            }
        }

        maven("https://repo.codemc.io/repository/creatorfromhell/") {
            content {
                includeGroup("com.creatorfromhell")
                includeGroup("net.milkbowl.vault")
                includeGroup("net.tnemc")
            }
        }

        maven("https://repo.codemc.io/repository/maven-public/") {
            content {
                includeGroup("de.tr7zw")
                includeGroup("net.tnemc")
                includeGroup("me.pikamug.localelib")
                includeGroup("me.pikamug.quests")
                includeGroup("org.popcraft")
                includeGroup("org.maxgamer")
                includeGroup("world.bentobox")
                includeGroup("com.github.Slimefun")
                includeGroup("com.github.retrooper")
                includeGroup("net.dmulloy2")
                includeGroup("xyz.jpenilla")
            }
        }

        maven("https://repo.codemc.io/repository/maven-releases/") {
            content {
                includeGroup("net.tnemc")
                includeGroup("com.github.Slimefun")
                includeGroup("com.github.retrooper")
            }
        }

        maven("https://repo.codemc.io/repository/maven-snapshots/") {
            content {
                includeGroup("net.tnemc")
                includeGroup("com.ghostchu.thirdparty")
                includeGroup("com.ghostchu.lib.unofficial.com.alessiodp.libby")
                includeGroup("org.geysermc.geyser")
                includeGroup("org.geysermc.floodgate")
            }
        }

        maven("https://repo.codemc.org/repository/maven-public/") {
            content {
                includeGroup("me.pikamug.quests")
                includeGroup("org.popcraft")
            }
        }

        maven("https://repo.codemc.org/repository/maven-snapshots") {
            content {
                includeGroup("org.geysermc.geyser")
                includeGroup("org.geysermc.floodgate")
            }
        }

        maven("https://repo.crazycrew.us/releases") {
            content {
                includeGroup("com.badbones69.crazycrates")
            }
        }

        maven("https://repo.essentialsx.net/releases/") {
            content {
                includeGroup("net.essentialsx")
            }
        }

        maven("https://repo.extendedclip.com/content/repositories/placeholderapi/") {
            content {
                includeGroup("me.clip")
            }
        }

        maven("https://repo.shulkerlabs.com/releases") {
            content {
                includeGroup("com.georgev22.voidchest")
            }
        }

        maven("https://repo.glaremasters.me/repository/towny/") {
            content {
                includeGroup("com.palmergames.bukkit.towny")
            }
        }

        maven("https://repo.jsinco.dev/releases") {
            content {
                includeGroup("com.dre.brewery")
            }
        }

        maven("https://repo.magmaguy.com/releases") {
            content {
                includeGroup("com.magmaguy")
            }
        }

        maven("https://repo.mikeprimm.com/") {
            content {
                includeGroup("org.dynmap")
            }
        }

        maven("https://repo.minebench.de/") {
            content {
                includeGroup("com.songoda")
                includeGroup("de.themoep")
            }
        }

        maven("https://repo.nexomc.com/releases") {
            content {
                includeGroup("com.nexomc")
            }
        }

        maven("https://repo.nightexpressdev.com/releases") {
            content {
                includeGroupByRegex("su\\.nightexpress(\\..*)?")
            }
        }

        maven("https://repo.opencollab.dev/main") {
            content {
                includeGroupByRegex("org\\.geysermc(\\..*)?")
            }
        }

        maven("https://repo.opencollab.dev/maven-snapshots") {
            content {
                includeGroupByRegex("org\\.geysermc(\\..*)?")
            }
        }

        maven("https://repo.oraxen.com/releases") {
            content {
                includeGroup("io.th0rgal")
            }
        }

        maven("https://repo.songoda.com/repository/minecraft-plugins/") {
            content {
                includeGroup("com.songoda")
            }
        }

        maven("https://repo.tcoded.com/releases") {
            content {
                includeGroup("com.tcoded")
            }
        }

        maven("https://repo.thenextlvl.net/releases") {
            content {
                includeGroup("net.thenextlvl")
                includeGroup("net.tnemc")
            }
        }

        maven("https://repo.william278.net/releases") {
            content {
                includeGroupByRegex("net\\.william278(\\..*)?")
            }
        }

        maven("https://repo.xenondevs.xyz/releases") {
            content {
                includeGroupByRegex("xyz\\.xenondevs(\\..*)?")
            }
        }

        maven("https://s01.oss.sonatype.org/content/repositories/snapshots/") {
            content {
                includeGroupByRegex("(net\\.tnemc|cc\\.carm\\.lib)")
            }
        }

        maven("https://repo.georgev22.com/releases") {
            content {
                includeGroup("com.georgev22")
            }
        }

        maven("https://nexus.liggesmeyer.net/repository/maven-releases/") {
            content {
                includeGroup("net.alex9849.advancedregionmarket")
            }
        }

        maven("https://nexus.liggesmeyer.net/repository/maven-snapshots/") {
            content {
                includeGroup("net.alex9849.advancedregionmarket")
            }
        }
    }
}

include(
    "quickshop-common",
    "quickshop-api",
    "quickshop-bukkit",
)

include("platform:quickshop-platform-interface")
project(":platform:quickshop-platform-interface").projectDir = file("platform/quickshop-platform-interface")
include("platform:quickshop-platform-paper")
project(":platform:quickshop-platform-paper").projectDir = file("platform/quickshop-platform-paper")

include("compatibility:common")
project(":compatibility:common").projectDir = file("compatibility/common")

listOf(
    /*"advancedregionmarket", */"bentobox", "bolt", "bungeecord", "bungeecord-geyser",
    "chestprotect", "clearlag", "craftengine", "dominion", "ecoenchants", "elitemobs", "griefprevention",
    "husktowns", "itemsadder", "lands", "matcherplus", "openinv", "plotsquared", "reforges",
    "residence", "simpleclaimsystem", "slimefun", "superiorskyblock", "towny",
    /*"ultimateclaims",*/ "velocity", "worldguard",
).forEach {
    include("compatibility:$it")
    project(":compatibility:$it").projectDir = file("compatibility/$it")
}

listOf(
    "bluemap", "chargetp", "discordsrv", "discount", "displaycontrol", "dyesigns", "dynmap", "limited",
    "list", "pl3xmap", "plan", "quests", "reremake-migrator", "shopitemonly", "squaremap",
).forEach {
    include("addon:$it")
    project(":addon:$it").projectDir = file("addon/$it")
}
