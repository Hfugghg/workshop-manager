package app.workshopmanager.content

import app.workshopmanager.i18n.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Older Workshop items are a single file behind a plain URL. */
class WebSource(
    cacheDir: File,
    private val http: OkHttpClient,
    private val url: String,
    file: ContentFile,
) : CachedSource(cacheDir) {
    override val files = listOf(file)

    override suspend fun download(file: ContentFile, into: File, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                check(response.isSuccessful) { t("下载失败：HTTP {0}", response.code) }
                into.outputStream().use { output ->
                    val input = response.body.byteStream()
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (file.size > 0) onProgress(done.toFloat() / file.size)
                    }
                }
            }
        }
}
