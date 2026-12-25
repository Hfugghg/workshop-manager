package app.workshopmanager.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DownloadStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private fun task(id: Long, status: DownloadStatus) = DownloadTask(
        id, 100000, "item $id", "url", 100, 5, status, progress = 0.5f, bytes = 50,
    )

    @Test
    fun restoresTasksAndRequeuesTheInterruptedOne() {
        val store = DownloadStore(File(folder.root, "downloads.json"))
        store.save(listOf(task(1, DownloadStatus.Queued)))
        store.save(
            listOf(
                task(1, DownloadStatus.Running),
                task(2, DownloadStatus.Paused).copy(folder = "item [2] (2)"),
                task(3, DownloadStatus.Done),
            )
        )

        val loaded = store.load()

        assertEquals(
            listOf(DownloadStatus.Queued, DownloadStatus.Paused, DownloadStatus.Done),
            loaded.map { it.status },
        )
        assertEquals(listOf(0.5f, 0.5f, 1f), loaded.map { it.progress })
        assertEquals(listOf(null, "item [2] (2)", null), loaded.map { it.folder })
        assertEquals(50L, loaded[1].bytes)
    }

    @Test
    fun aMissingOrDamagedFileGivesAnEmptyList() {
        val file = File(folder.root, "downloads.json")

        assertEquals(emptyList<DownloadTask>(), DownloadStore(file).load())
        file.writeText("not json")
        assertEquals(emptyList<DownloadTask>(), DownloadStore(file).load())
    }

    @Test
    fun onlyPermissionProblemsCountAsAccessErrors() {
        assertTrue(isAccessError(RuntimeException(IOException("open failed: EACCES (Permission denied)"))))
        assertFalse(isAccessError(IOException("write failed: ENOSPC (No space left), Permission denied")))
        assertFalse(isAccessError(IOException("Connection reset")))
    }
}
