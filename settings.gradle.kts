rootProject.name = "tarneeb"
pluginManagement { repositories { gradlePluginPortal(); google(); mavenCentral() } }
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
include(":domain", ":data", ":presentation")
