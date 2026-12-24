plugins { kotlin("multiplatform") }

kotlin {
    jvm()
    wasmJs { browser() }
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies { api(project(":domain")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
