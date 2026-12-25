plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

group = "app.workshopmanager"
version = "0.1.0"

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("net.java.dev.jna:jna-platform:5.17.0")
    implementation("me.saket.telephoto:zoomable:0.19.0")
    implementation("org.json:json:20250517")
    // Plays with the system's decoders: Media Foundation on Windows, GStreamer on Linux.
    implementation("io.github.kdroidfilter:composemediaplayer:0.11.4")
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(25)
}

compose.desktop {
    application {
        mainClass = "app.workshopmanager.desktop.MainKt"
        nativeDistributions {
            packageName = "Workshop Manager"
            packageVersion = "1.0.0"
            // From suggestRuntimeModules, plus what the libraries load by name: the Windows certificate store
            // and DNS through JNDI.
            modules("java.instrument", "java.management", "jdk.unsupported", "java.naming", "jdk.crypto.mscapi", "jdk.httpserver")
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Rpm,
            )
            windows {
                menu = true
                perUserInstall = true
                upgradeUuid = "8f1c9a4e-3d52-4b7a-9c61-2e0d5a7b4f13"
            }
        }
    }
}

// Finished packages are collected in build/ at the top of the repository.
val dist = rootDir.parentFile.resolve("build")
val collectPortable = tasks.register<Sync>("collectPortable") {
    from(layout.buildDirectory.dir("compose/binaries/main/app/Workshop Manager"))
    into(dist.resolve("Workshop Manager"))
}
val collectInstaller = tasks.register<Copy>("collectInstaller") {
    from(layout.buildDirectory.dir("compose/binaries/main")) { include("msi/*.msi", "deb/*.deb", "rpm/*.rpm") }
    into(dist)
    eachFile { path = name }
    includeEmptyDirs = false
}
collectPortable { dependsOn("createDistributable") }
collectInstaller { mustRunAfter("packageMsi", "packageDeb", "packageRpm") }
tasks.matching { it.name == "createDistributable" }.configureEach { finalizedBy(collectPortable) }
tasks.matching { it.name in setOf("packageMsi", "packageDeb", "packageRpm") }.configureEach { finalizedBy(collectInstaller) }
