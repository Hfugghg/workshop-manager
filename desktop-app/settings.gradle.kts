// Standalone build so IDEs (VS Code's Gradle extension) can import desktop-app on its own.
// The canonical build root remains android-app/settings.gradle.kts, which adds this folder as :desktop;
// keep the plugin versions below in sync with android-app/build.gradle.kts.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("com.android.kotlin.multiplatform.library") version "9.5.3"
        id("org.jetbrains.kotlin.multiplatform") version "2.4.21"
        id("org.jetbrains.kotlin.jvm") version "2.4.21"
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
        id("org.jetbrains.compose") version "1.13.0"
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        mavenLocal()
    }
}

rootProject.name = "WorkshopManagerDesktop"

// The shared KMP module lives under android-app/, which is the canonical Gradle root.
include(":core")
project(":core").projectDir = file("../android-app/core")
