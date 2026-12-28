# Only the icon library is shrunk: the app uses a few dozen of its thousands of icons. Everything else is
# kept, because JavaSteam, protobuf, JNA and others look classes up by reflection.
-keep class !androidx.compose.material.icons.**, ** { *; }
-dontwarn **
-dontnote **
# Shrink-only; nothing is optimized or obfuscated, so stack maps do not need to be recomputed.
# Without this ProGuard 7.10's preverifier fails on some JDK 25 builds (seen with Temurin 25.0.5
# on GitHub Actions) with IncompleteClassHierarchyException while resolving java.lang.Object.
-dontpreverify
