import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21"
    id("com.android.kotlin.multiplatform.library") version "9.5.3"
}

group = "app.workshopmanager"
version = "0.1.0"

kotlin {
    jvmToolchain(25)
    androidLibrary {
        namespace = "app.workshopmanager.core"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
    }
}
