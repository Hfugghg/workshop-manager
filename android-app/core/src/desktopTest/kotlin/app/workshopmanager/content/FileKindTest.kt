package app.workshopmanager.content

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileKindTest {
    @get:Rule val folder = TemporaryFolder()

    private fun detect(name: String, vararg bytes: Int) =
        FileKind.detect(folder.newFile(name).apply { writeBytes(ByteArray(bytes.size) { bytes[it].toByte() }) })

    @Test
    fun usesTheExtensionIgnoringCase() {
        assertEquals(FileKind.Video, FileKind.of("dir/Movie.MP4"))
        assertEquals(FileKind.Other, FileKind.of("noextension"))
    }

    @Test
    fun savedFileNamesStayDistinctAndKeepTheirExtension() {
        val long = "n".repeat(80)
        assertEquals("${long}_01.vpk", safeFileName("${long}_01.vpk"))
        val cut = safeFileName("图".repeat(100) + ".png")
        assertEquals("图".repeat(78) + ".png", cut)
    }

    @Test
    fun looksAtTheContentWhenTheExtensionIsUnknown() {
        assertEquals(FileKind.Image, detect("a.dat", 0x89, 0x50, 0x4E, 0x47, 0x0D))
        assertEquals(FileKind.Archive, detect("b.bin", 0x50, 0x4B, 0x03, 0x04))
        assertEquals(FileKind.Audio, detect("c.bin", 0x4F, 0x67, 0x67, 0x53))
        assertEquals(FileKind.Text, detect("d", 'h'.code, 'i'.code))
        assertEquals(FileKind.Other, detect("e.bin", 1, 0, 2))
        assertEquals(FileKind.Other, detect("empty"))
    }
}
