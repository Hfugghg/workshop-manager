package app.workshopmanager.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.AnnotatedString
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.formatBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.ArchiveEntry
import org.apache.commons.compress.archivers.ArchiveInputStream
import org.apache.commons.compress.archivers.ArchiveStreamFactory
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.compressors.CompressorStreamFactory
import java.io.File

private const val MAX_ENTRIES = 2000

/** Lists what an archive contains (zip, 7z, tar and compressed tar). */
@Composable
internal fun ArchivePreview(file: File) {
    val lines by produceState(emptyList<AnnotatedString>(), file) {
        value = withContext(Dispatchers.IO) {
            // A damaged archive is an ordinary failure; an OutOfMemoryError must not be swallowed.
            val listing = try {
                val entries = entries(file)
                val header = if (entries.size == MAX_ENTRIES) {
                    t("压缩包内的文件（{0}，只列出前 {1} 个）", entries.size, MAX_ENTRIES)
                } else {
                    t("压缩包内的文件（{0}）", entries.size)
                }
                listOf(header, "") +
                    entries.map { "${it.name}  ${formatBytes(it.size.coerceAtLeast(0))}" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                listOf(t("无法读取压缩包：{0}", e.message ?: e.javaClass.simpleName))
            }
            listing.map { AnnotatedString(it) }
        }
    }
    MonospaceLines(lines)
}

private fun entries(file: File): List<ArchiveEntry> {
    val name = file.name.lowercase()
    fun Sequence<ArchiveEntry>.files() = filterNot { it.isDirectory }.take(MAX_ENTRIES).toList()
    return when {
        // Read the central directory or header rather than streaming through the data.
        name.endsWith(".7z") -> SevenZFile.builder().setFile(file).get().use { it.entries.asSequence().files() }
        name.endsWith(".zip") || name.endsWith(".jar") || name.endsWith(".apk") ->
            ZipFile.builder().setFile(file).get().use { it.entries.asSequence().files() }
        else -> openStream(file).use { stream -> generateSequence { stream.nextEntry }.files() }
    }
}

/** For tar, optionally compressed, and archives whose extension says nothing. */
private fun openStream(file: File): ArchiveInputStream<out ArchiveEntry> {
    var input = file.inputStream().buffered()
    runCatching { CompressorStreamFactory.detect(input) }.onSuccess {
        input = CompressorStreamFactory().createCompressorInputStream(it, input).buffered()
    }
    return ArchiveStreamFactory().createArchiveInputStream(input)
}
