package app.workshopmanager.desktop

import app.workshopmanager.i18n.t
import java.awt.Desktop
import java.io.File

/**
 * Workshop content comes from strangers, so only formats that are merely displayed are handed to
 * their default program; everything else could run code and is only shown in the file manager.
 */
private val SAFE_TO_OPEN = setOf(
    "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "avif",
    "mp4", "webm", "mkv", "mov", "m4v", "3gp", "avi",
    "mp3", "ogg", "wav", "flac", "m4a", "aac", "opus", "mid",
    "txt", "json", "xml", "md", "csv", "log", "ini", "cfg", "yaml", "yml", "toml", "pdf",
    "zip", "7z",
)

fun canOpen(file: File) = file.extension.lowercase() in SAFE_TO_OPEN

fun open(file: File) {
    check(canOpen(file)) { t("出于安全考虑，这类文件请在文件夹中自行查看") }
    Desktop.getDesktop().open(file)
}

fun reveal(file: File, os: DesktopOs = DesktopOs.current) {
    when (os) {
        // Windows file names cannot contain quotes, so quoting the path is enough.
        DesktopOs.Windows -> ProcessBuilder("explorer.exe", "/select,", "\"${file.absolutePath}\"").start()
        DesktopOs.Linux -> ProcessBuilder("xdg-open", file.absoluteFile.parent).start()
    }
}
