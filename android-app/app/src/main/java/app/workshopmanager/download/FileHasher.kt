package app.workshopmanager.download

import java.io.File
import java.security.MessageDigest
import java.util.Locale

/** Builds a size + SHA-256 report for downloaded files (excluding .DepotDownloader metadata). */
object FileHasher {
    fun report(dir: File): String {
        if (!dir.isDirectory) return "output dir missing: $dir"
        val files = dir.walkTopDown()
            .filter { it.isFile }
            .filter { !it.path.replace('\\', '/').contains("/.DepotDownloader/") }
            .sortedBy { it.path }
            .toList()
        val sb = StringBuilder()
        var total = 0L
        for (f in files) {
            val size = f.length()
            total += size
            sb.append(String.format(Locale.ROOT, "%12d  %s  %s%n", size, sha256(f), f.relativeTo(dir).path))
        }
        sb.append("total bytes = ").append(total).append(", files = ").append(files.size)
        return sb.toString()
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
