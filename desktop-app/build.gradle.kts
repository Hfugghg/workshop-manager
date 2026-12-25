plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
    application
}

group = "app.workshopmanager"
version = "0.1.0"

dependencies {
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("app.workshopmanager:core")
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass = "app.workshopmanager.desktop.MainKt"
}

compose.desktop {
    application {
        mainClass = "app.workshopmanager.desktop.MainKt"
        nativeDistributions {
            packageName = "Workshop Manager"
            packageVersion = project.version.toString()
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Deb,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Rpm,
            )
        }
    }
}
