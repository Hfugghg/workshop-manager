import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

group = "app.workshopmanager"
version = providers.gradleProperty("wm.versionName").get()

kotlin {
    jvmToolchain(25)
    android {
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

    applyDefaultHierarchyTemplate()

    // For the expect interface that stands in for java.io.Serializable in common code.
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    sourceSets {
        commonMain.dependencies {
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }

        // Android, Windows and Linux all run on a JVM, so everything that is not a platform
        // capability (Steam, downloads, content and the UI) lives here.
        val jvmShared = create("jvmShared") {
            dependsOn(commonMain.get())
            dependencies {
                // Workshop Manager fork of JavaSteam 1.8.0 (see third_party/JavaSteam, published to mavenLocal).
                api("in.dragonbra:javasteam:1.8.0-wm3")
                api("in.dragonbra:javasteam-depotdownloader:1.8.0-wm3")

                // Explicit transitives (the locally installed fork POM has no dependency list).
                implementation("org.bouncycastle:bcprov-jdk18on:1.86")
                implementation("org.tukaani:xz:1.12")
                api("com.squareup.okhttp3:okhttp:5.3.2")
                implementation("com.google.protobuf:protobuf-java:4.31.1")
                implementation("org.apache.commons:commons-lang3:3.20.0")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
                implementation("com.squareup.okio:okio:3.16.0")
                implementation("io.ktor:ktor-client-core:3.3.3")
                implementation("io.ktor:ktor-client-cio:3.3.3")
                implementation("io.ktor:ktor-client-websockets:3.3.3")

                implementation("com.google.zxing:core:3.5.3")

                api("org.jetbrains.compose.runtime:runtime:1.13.0")
                api("org.jetbrains.compose.foundation:foundation:1.13.0")
                api("org.jetbrains.compose.ui:ui:1.13.0")
                api("org.jetbrains.compose.animation:animation:1.13.0")
                api("org.jetbrains.compose.material3:material3:1.13.0")
                api("org.jetbrains.compose.material:material-icons-extended:1.7.3")
                api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
                api("io.coil-kt.coil3:coil-compose:3.7.0")
                api("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
                implementation("dev.chrisbanes.haze:haze:1.6.10")
                implementation("dev.chrisbanes.haze:haze-materials:1.6.10")


                // File previews.
                implementation("dev.snipme:highlights:1.2.0")
                implementation("org.apache.commons:commons-compress:1.28.0")

                // Release notes in the update prompt.
                implementation("org.jetbrains:markdown:0.7.18")
            }
        }
        androidMain {
            dependsOn(jvmShared)
            dependencies {
                implementation("com.github.luben:zstd-jni:1.6.0-3@aar")
            }
        }
        getByName("desktopMain") {
            dependsOn(jvmShared)
            dependencies {
                implementation("com.github.luben:zstd-jni:1.6.0-3")
                // Android ships org.json; other platforms need it.
                // 20261213 fixes GHSA-ghc9-756g-vrcv (OOM/DoS on deeply nested input).
                implementation("org.json:json:20261213")
            }
        }
        getByName("desktopTest") {
            dependencies {
                implementation("junit:junit:4.13.2")
                // Decoding and drawing pictures needs the native Skia of the host.
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

configurations.matching { it.name.startsWith("android") }.configureEach {
    // okhttp-jvm comes from JavaSteam's POM; on Android Gradle already picks okhttp-android, so drop the JVM jar.
    exclude(group = "com.squareup.okhttp3", module = "okhttp-jvm")
}
