package app.workshopmanager.content

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class ContentSourceTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun listsFoldersBeforeFilesAndSumsTheirContents() {
        val files = listOf(
            ContentFile("b.txt", 1), ContentFile("A.txt", 2),
            ContentFile("sub/x", 3), ContentFile("sub/deep/y", 4),
        )

        val (folders, direct) = listChildren(files, "")

        assertEquals(listOf(ContentFolder("sub", 2, 7)), folders)
        assertEquals(listOf("A.txt", "b.txt"), direct.map { it.name })
        assertEquals(listOf("sub/deep"), listChildren(files, "sub").first.map { it.path })
    }

    @Test
    fun refusesPathsThatEscapeTheRoot() {
        val root = folder.newFolder("item")

        assertThrows(IllegalArgumentException::class.java) { safeChild(root, "../other") }
        assertThrows(IllegalArgumentException::class.java) { safeChild(root, "a/../../item2/x") }
        assertEquals(File(root, "a/b"), safeChild(root, "a/b"))
    }

    @Test
    fun localSourceHidesDownloaderMetadata() {
        val root = folder.newFolder("item")
        File(root, ".DepotDownloader").mkdirs()
        File(root, ".DepotDownloader/depot.config").writeText("{}")
        File(root, "sub").mkdirs()
        File(root, "sub/a.txt").writeText("abc")

        assertEquals(listOf(ContentFile("sub/a.txt", 3)), LocalSource(root, false).files)
    }

    private class FakeSource(dir: File, private val content: () -> ByteArray) : CachedSource(dir) {
        override val files = emptyList<ContentFile>()
        var downloads = 0

        override suspend fun download(file: ContentFile, into: File, onProgress: (Float) -> Unit) {
            downloads++
            into.writeBytes(content())
        }
    }

    @Test
    fun fetchesOnceThenServesTheCache() = runBlocking {
        val source = FakeSource(folder.newFolder("cache")) { byteArrayOf(1, 2, 3) }
        val file = ContentFile("sub/a.bin", 3)

        assertNull(source.cached(file))
        source.fetch(file)
        val cached = source.fetch(file)

        assertEquals(1, source.downloads)
        assertNotNull(source.cached(file))
        assertArrayEquals(byteArrayOf(1, 2, 3), cached.readBytes())
    }

    @Test
    fun aFailedFetchLeavesNothingBehind() {
        val dir = folder.newFolder("cache")
        val source = FakeSource(dir) { throw IOException("offline") }

        assertThrows(IOException::class.java) { runBlocking { source.fetch(ContentFile("a", 3)) } }

        assertEquals(emptyList<String>(), dir.list()!!.toList())
    }
}
