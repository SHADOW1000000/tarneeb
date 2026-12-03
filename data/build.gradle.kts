plugins { kotlin("multiplatform") }

kotlin {
    jvm()
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies { api(project(":domain")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
