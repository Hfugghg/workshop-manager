package app.workshopmanager.content

import java.io.File

/** The files of one Workshop item, either already on the device or fetched one at a time. */
interface ContentSource {
    val files: List<ContentFile>

    /** True when every file is already on the device. */
    val local: Boolean

    /** The file on disk if it can be read without the network. */
    fun cached(file: ContentFile): File?

    /** Returns the file on disk, downloading it first if needed. */
    suspend fun fetch(file: ContentFile, onProgress: (Float) -> Unit = {}): File

    /** Lets a file be read before it has fully arrived; null if this source cannot do that. */
    fun stream(file: ContentFile): StreamingFile? = null
}

/** @param public whether the files are already visible in the phone's Download folder. */
class LocalSource(private val root: File, val public: Boolean) : ContentSource {
    override val files: List<ContentFile> = root.walkTopDown()
        .onEnter { it.name != ".DepotDownloader" }
        .filter { it.isFile }
        .map { ContentFile(it.relativeTo(root).invariantSeparatorsPath, it.length()) }
        .toList()

    override val local = true

    override fun cached(file: ContentFile): File = safeChild(root, file.path)

    override suspend fun fetch(file: ContentFile, onProgress: (Float) -> Unit): File = cached(file)
}

/** A source that downloads single files into [cacheDir]. */
abstract class CachedSource(private val cacheDir: File) : ContentSource {
    override val local = false

    override fun cached(file: ContentFile): File? =
        safeChild(cacheDir, file.path).takeIf { it.isFile && it.length() == file.size }

    override suspend fun fetch(file: ContentFile, onProgress: (Float) -> Unit): File {
        cached(file)?.let { return it }
        val target = safeChild(cacheDir, file.path)
        target.parentFile?.mkdirs()
        // Unique per call so that concurrent fetches of one file cannot corrupt each other.
        val part = File.createTempFile("fetch", ".part", target.parentFile)
        try {
            download(file, part, onProgress)
            check(part.renameTo(target) || cached(file) != null) { "无法写入缓存文件" }
        } finally {
            part.delete()
        }
        return target
    }

    protected abstract suspend fun download(file: ContentFile, into: File, onProgress: (Float) -> Unit)
}
