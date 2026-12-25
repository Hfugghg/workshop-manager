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
        buildTypes.release.proguard {
            version.set("7.10.0")
            optimize.set(false)
            obfuscate.set(false)
            configurationFiles.from(file("packaging/proguard-rules.pro"))
        }
        nativeDistributions {
            packageName = "Workshop Manager"
            packageVersion = project.version.toString()
            // From suggestRuntimeModules, plus what the libraries load by name: the Windows certificate store
            // and DNS through JNDI.
            modules("java.instrument", "java.management", "jdk.unsupported", "java.naming", "jdk.crypto.mscapi", "jdk.httpserver")
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Rpm,
            )
            windows {
                iconFile.set(file("packaging/app.ico"))
            }
        }
    }
}

// Finished packages are collected in build/ at the top of the repository.
val dist = rootDir.parentFile.resolve("build")
val portableDir = layout.buildDirectory.dir("compose/binaries/main-release/app/Workshop Manager")
val collectPortable = tasks.register<Sync>("collectPortable") {
    from(portableDir)
    into(dist.resolve("Workshop Manager"))
}
val collectLinuxPackages = tasks.register<Copy>("collectLinuxPackages") {
    from(layout.buildDirectory.dir("compose/binaries/main-release")) { include("deb/*.deb", "rpm/*.rpm") }
    into(dist)
    eachFile { path = name }
    includeEmptyDirs = false
}
collectPortable { dependsOn("createReleaseDistributable") }
collectLinuxPackages { mustRunAfter("packageReleaseDeb", "packageReleaseRpm") }
tasks.matching { it.name == "createReleaseDistributable" }.configureEach { finalizedBy(collectPortable) }
tasks.matching { it.name in setOf("packageReleaseDeb", "packageReleaseRpm") }.configureEach { finalizedBy(collectLinuxPackages) }

// The Windows installer. Needs Inno Setup 6 or later: set ISCC to its compiler, or unpack it into tools/.
tasks.register<Exec>("packageInstaller") {
    dependsOn("createReleaseDistributable")
    val compiler = System.getenv("ISCC")
        ?: rootDir.parentFile.resolve("tools/innosetup/ISCC.exe").takeIf { it.exists() }?.path
        ?: "ISCC.exe"
    commandLine(
        compiler,
        "/Qp",
        "/DAppVersion=${project.version}",
        "/DSourceDir=${portableDir.get().asFile}",
        "/DOutputDir=$dist",
        file("packaging/installer.iss").path,
    )
}
