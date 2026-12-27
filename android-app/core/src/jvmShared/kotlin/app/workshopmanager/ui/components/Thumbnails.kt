package app.workshopmanager.ui.components

import coil3.disk.DiskCache
import okhttp3.Interceptor
import okhttp3.Response
import okio.ByteString.Companion.encodeUtf8

/** Widths for list rows, cards and banners. */
const val THUMB_ROW = 256
const val THUMB_CARD = 512
const val THUMB_BANNER = 1024

private const val RESIZABLE = "https://images.steamusercontent.com/"
private const val RESIZE_MARK = "letterbox"

/** Asks Steam's image CDN for a copy about [width] wide; other addresses are returned unchanged. */
fun thumbnailUrl(url: String, width: Int): String =
    if (!url.startsWith(RESIZABLE) || '?' in url) {
        url
    } else {
        "$url?imw=$width&ima=fit&impolicy=Letterbox&$RESIZE_MARK=false"
    }

/** The CDN re-encodes animated GIFs, often into bigger files, so those are fetched untouched. */
object OriginalGifInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (request.url.queryParameter(RESIZE_MARK) == null || response.body.contentType()?.subtype != "gif") {
            return response
        }
        response.close()
        return chain.proceed(request.newBuilder().url(request.url.newBuilder().query(null).build()).build())
    }
}

/** What to load for a full-size preview: a GIF already cached by a thumbnail is the original, so reuse it. */
fun fullPreviewModel(cache: DiskCache?, url: String): String {
    if (cache == null) return url
    val gif = "GIF8".encodeUtf8()
    return listOf(THUMB_BANNER, THUMB_CARD, THUMB_ROW).map { thumbnailUrl(url, it) }.firstOrNull { candidate ->
        cache.openSnapshot(candidate)?.use { snapshot ->
            cache.fileSystem.read(snapshot.data) { rangeEquals(0, gif) }
        } == true
    } ?: url
}
