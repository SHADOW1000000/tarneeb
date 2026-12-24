plugins { kotlin("multiplatform") }

kotlin {
    jvm()                 // used by Android apps and by the tests here
    wasmJs { browser() }              // the web build (webApp)
    iosX64(); iosArm64(); iosSimulatorArm64()   // built only on a Mac
    sourceSets {
        commonMain.dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1") }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
