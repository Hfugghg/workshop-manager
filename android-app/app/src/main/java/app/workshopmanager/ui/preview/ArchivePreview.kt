package app.workshopmanager.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.text.AnnotatedString
import app.workshopmanager.ui.components.formatBytes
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
            runCatching {
                val entries = entries(file)
                val more = if (entries.size == MAX_ENTRIES) "，只列出前 $MAX_ENTRIES 个" else ""
                listOf("压缩包内的文件（${entries.size}$more）", "") +
                    entries.map { "${it.name}  ${formatBytes(it.size.coerceAtLeast(0))}" }
            }.getOrElse { listOf("无法读取压缩包：${it.message}") }.map { AnnotatedString(it) }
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
