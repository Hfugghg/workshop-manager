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

dependencies {
    implementation(project(":core"))

    // Workshop Manager fork of JavaSteam 1.8.0 (see third_party/JavaSteam, published to mavenLocal).
    implementation("in.dragonbra:javasteam:1.8.0-wm2")
    implementation("in.dragonbra:javasteam-depotdownloader:1.8.0-wm2")

    // Explicit transitives (the locally installed fork POM has no dependency list).
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")
    implementation("org.tukaani:xz:1.12")
    implementation("com.github.luben:zstd-jni:1.6.0-3@aar")
    implementation("com.squareup.okhttp3:okhttp:5.3.2")
    implementation("com.google.protobuf:protobuf-java:4.31.1")
    implementation("org.apache.commons:commons-lang3:3.20.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("com.squareup.okio:okio:3.16.0")
    implementation("io.ktor:ktor-client-core:3.3.3")
    implementation("io.ktor:ktor-client-cio:3.3.3")
    implementation("io.ktor:ktor-client-websockets:3.3.3")

    implementation("com.google.zxing:core:3.5.3")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")

    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.palette:palette-ktx:1.1.0")
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.7.0")
    implementation("dev.chrisbanes.haze:haze:1.6.10")
    implementation("dev.chrisbanes.haze:haze-materials:1.6.10")

    // File previews.
    implementation("me.saket.telephoto:zoomable-image-coil3:0.19.0")
    implementation("io.coil-kt.coil3:coil-gif:3.7.0")
    implementation("androidx.media3:media3-exoplayer:1.11.2")
    implementation("androidx.media3:media3-ui:1.11.2")
    implementation("dev.snipme:highlights:1.2.0")
    implementation("org.apache.commons:commons-compress:1.28.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    // android.jar only has stubs of org.json.
    testImplementation("org.json:json:20250517")
}
