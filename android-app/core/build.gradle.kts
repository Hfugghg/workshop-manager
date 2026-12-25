plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
}

group = "app.workshopmanager"
version = "0.1.0"

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
