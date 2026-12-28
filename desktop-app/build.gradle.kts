plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    // Declared here (without applying) so the standalone build puts the Android Gradle plugin on the
    // same classpath as Compose: when :core is configured, Compose looks up AGP's KMP extension by name.
    // android-app/build.gradle.kts declares the whole set the same way, so both builds share it.
    id("org.jetbrains.kotlin.multiplatform") apply false
    id("com.android.kotlin.multiplatform.library") apply false
}

group = "app.workshopmanager"
version = providers.gradleProperty("wm.versionName").getOrElse("0.1.0")

// The running app compares its own version against GitHub release tags, so the version travels in
// a small resource. Gradle properties are not available inside the packaged distribution.
val generatedVersionDir = layout.buildDirectory.dir("generated/version-resources")
val writeVersionResource = tasks.register("writeVersionResource") {
    val dir = generatedVersionDir
    val value = project.version.toString()
    inputs.property("version", value)
    outputs.dir(dir)
    doLast {
        val file = dir.get().asFile.resolve("wm-version.txt")
        file.parentFile.mkdirs()
        file.writeText(value)
    }
}
sourceSets["main"].resources.srcDir(generatedVersionDir)
tasks.named("processResources") { dependsOn(writeVersionResource) }

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("net.java.dev.jna:jna-platform:5.17.0")
    implementation("me.saket.telephoto:zoomable:0.19.0")
    // 20261213 fixes GHSA-ghc9-756g-vrcv (OOM/DoS on deeply nested input).
    implementation("org.json:json:20261213")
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
            appResourcesRootDir.set(layout.buildDirectory.dir("appResources"))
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

// The player on Windows is libmpv: set LIBMPV to libmpv-2.dll, or unpack an LGPL mpv-dev build into tools/libmpv.
// Linux uses the distribution's package (libmpv2).
if (System.getProperty("os.name").startsWith("Windows")) {
    val libmpv = System.getenv("LIBMPV")?.let(::file) ?: rootDir.parentFile.resolve("tools/libmpv/libmpv-2.dll")
    val bundleMpv = tasks.register<Sync>("bundleMpv") {
        doFirst { require(libmpv.isFile) { "找不到 $libmpv，见 README 的桌面端构建说明" } }
        from(libmpv)
        into(layout.buildDirectory.dir("appResources/windows-x64"))
    }
    tasks.matching { it.name.startsWith("prepareAppResources") }.configureEach { dependsOn(bundleMpv) }
    tasks.withType<Test>().configureEach {
        dependsOn(bundleMpv)
        systemProperty("compose.application.resources.dir", layout.buildDirectory.dir("appResources/windows-x64").get().asFile)
    }
}

// ProGuard rewrites every jar, which breaks the signature of BouncyCastle's: the classes then fail to load
// with a digest error. Put the original back over ProGuard's copy.
val runtimeJars: FileCollection = configurations.runtimeClasspath.get()
tasks.matching { it.name == "proguardReleaseJars" }.configureEach {
    val output = layout.buildDirectory.dir("compose/tmp/main-release/proguard")
    doLast {
        runtimeJars.filter { it.name.startsWith("bcprov-") }.forEach { original ->
            val processed = output.get().asFile.listFiles().orEmpty()
                .single { it.name.startsWith(original.nameWithoutExtension + "-") }
            original.copyTo(processed, overwrite = true)
        }
    }
}

// Finished packages are collected in build/ at the top of the repository.
val dist = rootDir.parentFile.resolve("build")
val portableDir = layout.buildDirectory.dir("compose/binaries/main-release/app/Workshop Manager")
val collectPortable = tasks.register<Sync>("collectPortable") {
    from(portableDir)
    // License and third-party notices travel with the portable folder too.
    from(rootDir.parentFile.resolve("LICENSE")) { into("licenses"); rename { "LICENSE.txt" } }
    from(rootDir.parentFile.resolve("THIRD_PARTY_NOTICES.md")) { into("licenses") }
    from(rootDir.parentFile.resolve("licenses")) { into("licenses") }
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
        "/DRepoRoot=${rootDir.parentFile.path}",
        "/DSourceDir=${portableDir.get().asFile}",
        "/DOutputDir=$dist",
        file("packaging/installer.iss").path,
    )
}
