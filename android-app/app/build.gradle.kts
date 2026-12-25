plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.workshopmanager"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "app.workshopmanager"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.1.0"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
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
