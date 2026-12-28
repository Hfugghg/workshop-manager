# Only the icon library is shrunk: the app uses a few dozen of its thousands of icons. Everything else is
# kept, because JavaSteam, protobuf, JNA and others look classes up by reflection.
-keep class !androidx.compose.material.icons.**, ** { *; }
-dontwarn **
-dontnote **
