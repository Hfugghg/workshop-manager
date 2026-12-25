package app.workshopmanager.download

import `in`.dragonbra.javasteam.enums.EDepotFileFlag
import `in`.dragonbra.javasteam.types.DepotManifest
import `in`.dragonbra.javasteam.types.FileData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest
import java.util.EnumSet

class ContentVerifierTest {
    @get:Rule val folder = TemporaryFolder()

    private fun entry(path: String, text: String, vararg flags: EDepotFileFlag) = FileData(
        fileName = path,
        fileNameHash = sha1(path.toByteArray()),
        flags = EnumSet.noneOf(EDepotFileFlag::class.java).apply { addAll(flags) },
        totalSize = text.length.toLong(),
        fileHash = sha1(text.toByteArray()),
    )

    private fun sha1(bytes: ByteArray) = MessageDigest.getInstance("SHA-1").digest(bytes)

    private fun install(dir: File, vararg entries: FileData) {
        val manifest = DepotManifest().apply {
            depotID = 7
            manifestGID = 99
            files = ArrayList(entries.toList())
        }
        File(dir, ".DepotDownloader").mkdirs()
        manifest.saveToFile(File(dir, ".DepotDownloader/7_99.manifest").path)
        File(dir, ".DepotDownloader/depot.config").writeText("""{"installedManifestIDs":{"7":99}}""")
    }

    @Test
    fun reportsMissingAlteredAndTruncatedFiles() {
        val dir = folder.newFolder("item")
        install(
            dir,
            entry("ok.txt", "hello"), entry("sub\\altered.txt", "abc"), entry("short.txt", "abcdef"),
            entry("missing.txt", "x"), entry("sub", "", EDepotFileFlag.Directory),
        )
        File(dir, "sub").mkdirs()
        File(dir, "ok.txt").writeText("hello")
        File(dir, "sub/altered.txt").writeText("abd")
        File(dir, "short.txt").writeText("abc")

        val result = ContentVerifier.verify(dir) {}!!

        assertEquals(4, result.checked)
        assertEquals(listOf("sub/altered.txt", "short.txt", "missing.txt"), result.mismatched)
    }

    @Test
    fun skipsItemsWithoutAManifest() {
        assertNull(ContentVerifier.verify(folder.newFolder("legacy")) {})
    }

    @Test
    fun failsWhenTheDownloadNeverCompleted() {
        val dir = folder.newFolder("item")
        install(dir)
        File(dir, ".DepotDownloader/depot.config").writeText("""{"installedManifestIDs":{"7":123}}""")

        assertThrows(IllegalStateException::class.java) { ContentVerifier.verify(dir) {} }

        ContentVerifier.forgetInstalled(dir)
        assertNull(ContentVerifier.verify(dir) {})
    }
}
