package app.workshopmanager.download

import app.workshopmanager.i18n.t
import `in`.dragonbra.javasteam.enums.EDepotFileFlag
import `in`.dragonbra.javasteam.types.DepotManifest
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Compares downloaded files with the SHA-1 values in the depot manifests the downloader saved. */
object ContentVerifier {
    private const val CONFIG_DIR = ".DepotDownloader"

    data class Result(val checked: Int, val mismatched: List<String>)

    private fun config(dir: File) = File(dir, "$CONFIG_DIR/depot.config")

    /** Makes the next download re-check every chunk on disk instead of trusting the installed manifest. */
    fun forgetInstalled(dir: File) {
        config(dir).delete()
    }

    /** Returns null for legacy single-file items, which come without a manifest. */
    fun verify(dir: File, checkCancelled: () -> Unit): Result? {
        val config = config(dir)
        if (!config.isFile) return null
        val installed = JSONObject(config.readText()).optJSONObject("installedManifestIDs") ?: return null
        var checked = 0
        val mismatched = mutableListOf<String>()
        for (depot in installed.keys()) {
            val manifestFile = File(dir, "$CONFIG_DIR/${depot}_${installed.getLong(depot)}.manifest")
            // The downloader only records a real manifest ID once a depot has completed.
            val manifest = DepotManifest.loadFromFile(manifestFile.path) ?: error(t("下载不完整，缺少内容清单"))
            for (file in manifest.files) {
                if (EDepotFileFlag.Directory in file.flags || EDepotFileFlag.Symlink in file.flags) continue
                checkCancelled()
                val path = file.fileName.replace('\\', '/')
                val local = File(dir, path)
                if (local.length() != file.totalSize || !sha1(local, checkCancelled).contentEquals(file.fileHash)) {
                    mismatched += path
                }
                checked++
            }
        }
        return Result(checked, mismatched)
    }

    private fun sha1(file: File, checkCancelled: () -> Unit): ByteArray {
        val digest = MessageDigest.getInstance("SHA-1")
        if (!file.isFile) return ByteArray(0)
        file.inputStream().use { input ->
            val buffer = ByteArray(1 shl 16)
            while (true) {
                checkCancelled()
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest()
    }
}
