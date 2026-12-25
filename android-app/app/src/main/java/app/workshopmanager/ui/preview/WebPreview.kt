package app.workshopmanager.ui.preview

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.FileKind
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream

private const val HOST = "item.invalid"

/**
 * Runs a page from the item in a sandbox: requests are answered from the item's own files
 * (fetched on demand) and everything else, including the internet, is refused.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun AndroidWebPreview(source: ContentSource, page: ContentFile) {
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.blockNetworkLoads = false
                settings.mediaPlaybackRequiresUserGesture = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                webViewClient = SandboxClient(source)
                loadUrl("https://$HOST/${Uri.encode(page.path, "/")}")
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { it.destroy() },
    )
}

private class SandboxClient(source: ContentSource) : WebViewClient() {
    private val source = source
    private val files = source.files.associateBy { it.path.lowercase() }

    /** Called on a WebView worker thread, so blocking on the fetch is fine. */
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
        val url = request.url
        val file = url.takeIf { it.host == HOST }?.path?.removePrefix("/")?.let { files[it.lowercase()] }
            ?: return missing()
        return runCatching {
            val onDisk = runBlocking { source.fetch(file) }
            WebResourceResponse(FileKind.mimeType(file.name), null, onDisk.inputStream())
        }.getOrElse { missing() }
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.url.host != HOST

    private fun missing() =
        WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}
