import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing material lives outside git: keystore.properties is gitignored along with the
// keystore itself. Without it, assembleRelease still runs but produces an unsigned APK.
// Both the properties file and the storeFile path in it are relative to the repository root.
val repoRoot = rootDir.parentFile
val signingProperties = Properties().apply {
    val file = repoRoot.resolve("keystore.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}

// One place to bump: gradle.properties (wm.versionCode / wm.versionName).
val wmVersionCode = providers.gradleProperty("wm.versionCode").getOrElse("2").toInt()
val wmVersionName = providers.gradleProperty("wm.versionName").getOrElse("0.1.0")

android {
    namespace = "app.workshopmanager"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "app.workshopmanager"
        minSdk = 26
        targetSdk = 37
        versionCode = wmVersionCode
        versionName = wmVersionName
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    signingConfigs {
        if (signingProperties.isNotEmpty()) {
            create("release") {
                // file() would resolve against android-app/app, not the repository root.
                storeFile = repoRoot.resolve(
                    requireNotNull(signingProperties.getProperty("storeFile")) {
                        "keystore.properties: storeFile is missing"
                    },
                )
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    sourceSets {
        // License texts travel with the APK; the copyLicenses task writes this folder. AGP 9
        // rejects Providers here, so resolve the path at configuration time.
        getByName("main").assets.directories.add(
            layout.buildDirectory.dir("generated/licenses").get().asFile.absolutePath
        )
    }

    lint {
        // Dependencies are pinned to the versions JavaSteam was built and tested against;
        // update them deliberately rather than chasing every "newer version available" notice.
        disable += setOf("NewerVersionAvailable", "GradleDependency")
    }

    packaging {
        jniLibs {
            // No NDK strip tool installed; package these prebuilt libraries as-is.
            keepDebugSymbols += setOf("**/libzstd-jni-*.so", "**/libandroidx.graphics.path.so")
        }
        resources {
            excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1", "META-INF/*.kotlin_module")
        }
    }
}

configurations.configureEach {
    // okhttp-jvm comes from JavaSteam's POM; on Android Gradle already picks okhttp-android, so drop the JVM jar.
    exclude(group = "com.squareup.okhttp3", module = "okhttp-jvm")
}

// Finished packages are collected in build/ at the top of the repository.
val collectDebugApk = tasks.register<Copy>("collectDebugApk") {
    dependsOn("assembleDebug")
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
    into(rootDir.parentFile.resolve("build"))
    rename { "WorkshopManager-debug.apk" }
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(collectDebugApk) }

// License and third-party notices, inside the APK so a distributed build carries them.
val copyLicenses = tasks.register<Sync>("copyLicenses") {
    into(layout.buildDirectory.dir("generated/licenses"))
    from(rootDir.parentFile.resolve("LICENSE")) { rename { "LICENSE.txt" } }
    from(rootDir.parentFile.resolve("THIRD_PARTY_NOTICES.md"))
    from(rootDir.parentFile.resolve("licenses")) { into("licenses") }
}
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(copyLicenses) }

// Same for the release build; it is only signed when keystore.properties is present.
val collectReleaseApk = tasks.register<Copy>("collectReleaseApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootDir.parentFile.resolve("build"))
    rename { "WorkshopManager-release.apk" }
}
tasks.matching { it.name == "assembleRelease" }.configureEach { finalizedBy(collectReleaseApk) }

dependencies {
    implementation(project(":core"))

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.palette:palette-ktx:1.1.0")
    implementation("io.coil-kt.coil3:coil-gif:3.7.0")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")
    implementation("me.saket.telephoto:zoomable-image-coil3:0.19.0")
}
