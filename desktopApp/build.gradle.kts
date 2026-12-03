import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_11) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

dependencies {
    implementation(project(":presentation"))
    implementation(project(":domain"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1")
}

compose.desktop {
    application {
        mainClass = "tarneeb.desktop.MainKt"
    }
}

val screenshotsDir = layout.buildDirectory.dir("screenshots").get().asFile.apply { mkdirs() }

/** Renders the home and game screens to PNG files under desktopApp/build/screenshots (headless). */
tasks.register<JavaExec>("screenshot") {
    group = "verification"
    description = "Renders the app screens to PNG images without opening a window."
    dependsOn("classes")
    classpath = files("build/classes/kotlin/main", "build/resources/main") + configurations.getByName("runtimeClasspath")
    mainClass.set("tarneeb.desktop.ScreenshotMainKt")
    workingDir = screenshotsDir
}
