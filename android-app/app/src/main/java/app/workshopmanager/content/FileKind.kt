package app.workshopmanager.content

import android.webkit.MimeTypeMap
import java.io.File

/** How a file can be previewed. */
enum class FileKind(val label: String) {
    Image("图片"),
    Video("视频"),
    Audio("音频"),
    Text("文本"),
    Web("网页"),
    Archive("压缩包"),
    Other("其他文件");

    companion object {
        private val byExtension: Map<String, FileKind> = buildMap {
            fun put(kind: FileKind, vararg names: String) = names.forEach { put(it, kind) }
            put(Image, "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "avif")
            put(Video, "mp4", "webm", "mkv", "mov", "3gp", "m4v")
            put(Audio, "mp3", "ogg", "wav", "flac", "m4a", "aac", "opus", "mid")
            put(
                Text,
                "txt", "json", "xml", "lua", "js", "css", "md", "cfg", "ini", "toml", "yaml", "yml", "csv",
                "log", "cs", "py", "sh", "bat", "properties", "vdf", "acf", "lang", "shader", "hlsl", "glsl",
                "frag", "vert", "svg",
            )
            put(Web, "html", "htm")
            put(Archive, "zip", "jar", "apk", "7z", "tar", "gz", "tgz", "xz", "txz", "bz2", "zst")
        }

        fun of(name: String): FileKind = byExtension[extension(name)] ?: Other

        /** Like [of], but looks at the content of files whose extension says nothing. */
        fun detect(file: File): FileKind {
            val named = of(file.name)
            if (named != Other) return named
            val head = file.inputStream().use { input ->
                val buffer = ByteArray(4096)
                buffer.copyOf(input.read(buffer).coerceAtLeast(0))
            }
            fun startsWith(vararg bytes: Int) =
                head.size >= bytes.size && bytes.indices.all { head[it] == bytes[it].toByte() }
            return when {
                startsWith(0x89, 0x50, 0x4E, 0x47) || startsWith(0xFF, 0xD8, 0xFF) || startsWith(0x47, 0x49, 0x46) -> Image
                startsWith(0x50, 0x4B, 0x03, 0x04) || startsWith(0x37, 0x7A, 0xBC, 0xAF) -> Archive
                startsWith(0x4F, 0x67, 0x67, 0x53) || startsWith(0x49, 0x44, 0x33) -> Audio
                head.isNotEmpty() && head.none { it == 0.toByte() } -> Text
                else -> Other
            }
        }

        fun mimeType(name: String): String =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(name))
                ?: when (of(name)) {
                    Text -> "text/plain"
                    else -> "application/octet-stream"
                }

        private fun extension(name: String) = name.substringAfterLast('.', "").lowercase()
    }
}
