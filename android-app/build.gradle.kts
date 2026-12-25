plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.kotlin.multiplatform.library") version "9.5.3" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.4.21" apply false
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
}

// Compose unpacks WiX even when no MSI is built. Some security software (360) refuses to let the build write
// this copy of a Windows system DLL, which fails packaging; WiX only needs it for patch (.msp) files.
tasks.withType<Copy>().matching { it.name == "unzipWix" }.configureEach {
    exclude("mspatchc.dll")
}
