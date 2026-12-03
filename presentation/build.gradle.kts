plugins { kotlin("multiplatform") }

kotlin {
    jvm()
    iosX64(); iosArm64(); iosSimulatorArm64()
    sourceSets {
        commonMain.dependencies { implementation(project(":domain")); implementation(project(":data")) }
        commonTest.dependencies { implementation(kotlin("test")) }
    }
}
