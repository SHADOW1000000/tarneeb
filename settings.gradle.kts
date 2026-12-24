rootProject.name = "tarneeb"
pluginManagement { repositories { gradlePluginPortal(); google(); mavenCentral() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
include(":domain", ":data", ":presentation", ":androidApp", ":desktopApp", ":webApp")
